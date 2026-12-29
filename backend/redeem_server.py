#!/usr/bin/env python3
"""Small self-hosted, server-authoritative TurtleLauncher redeem service.

Run behind an HTTPS reverse proxy. Minecraft access tokens are accepted only in the
Authorization header and are verified against Mojang's profile endpoint before a claim.
The launcher never decides dates, ownership or limits locally.
"""
from __future__ import annotations

import hashlib
import hmac
import ipaddress
import json
import os
import re
import sqlite3
import threading
import time
import urllib.error
import urllib.request
from datetime import date, datetime, time as day_time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

ROOT = Path(__file__).resolve().parent
CATALOG_PATH = Path(os.environ.get("REDEEM_CATALOG", ROOT / "redeem_campaigns.json"))
DB_PATH = Path(os.environ.get("REDEEM_DB", ROOT / "redeem.sqlite3"))
TIMEZONE = os.environ.get("REDEEM_TIMEZONE", "Pacific/Auckland")
HMAC_KEY = os.environ.get("REDEEM_HMAC_KEY", "")
ADMIN_TOKEN = os.environ.get("REDEEM_ADMIN_TOKEN", "")
PORT = int(os.environ.get("PORT", "8787"))
MAX_BODY = 16 * 1024
CODE_RE = re.compile(r"^[A-Z0-9_-]{3,40}$")
RARITIES = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"}
RATE_WINDOW_SECONDS = 600
RATE_MAX_ATTEMPTS = 20
TEMPORARY_DATE_OVERRIDE_THROUGH = date(2027, 1, 5)
RETIRED_THEME_CAMPAIGNS = {
    "theme_blood_moon", "theme_halloween_king", "theme_christmas", "theme_solar_turtle",
    "theme_nine_powers", "theme_evil_slayer", "theme_festival_of_lights", "theme_sea_guardian",
    "theme_final_countdown",
}


def utc_now() -> datetime:
    """Trusted service time; clients cannot provide a timestamp."""
    return datetime.now(ZoneInfo(TIMEZONE))


def normalize_code(value: Any) -> str:
    if not isinstance(value, str):
        return ""
    return value.strip().upper()


def code_hash(code: str) -> str:
    # HMAC prevents a database-only leak from becoming a cheap code dictionary oracle.
    return hmac.new(HMAC_KEY.encode(), code.encode(), hashlib.sha256).hexdigest()


def identity_hash(profile_id: str) -> str:
    return hmac.new(HMAC_KEY.encode(), ("account:" + profile_id.lower()).encode(), hashlib.sha256).hexdigest()


def date_boundary(value: str | None, end: bool, timezone: str) -> datetime | None:
    if not value:
        return None
    zone = ZoneInfo(timezone)
    parsed = date.fromisoformat(value)
    if end:
        # Inclusive campaign dates through the final representable instant of that local date.
        return datetime.combine(parsed, day_time.max, zone)
    return datetime.combine(parsed, day_time.min, zone)


def connect() -> sqlite3.Connection:
    db = sqlite3.connect(DB_PATH, timeout=10, isolation_level=None)
    db.row_factory = sqlite3.Row
    db.execute("PRAGMA foreign_keys=ON")
    db.execute("PRAGMA busy_timeout=10000")
    return db


def init_database() -> None:
    if len(HMAC_KEY) < 32:
        raise RuntimeError("REDEEM_HMAC_KEY must be a random secret of at least 32 characters")
    try:
        ZoneInfo(TIMEZONE)
    except ZoneInfoNotFoundError as exc:
        raise RuntimeError(f"Unknown campaign timezone: {TIMEZONE}") from exc
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    with connect() as db:
        db.executescript("""
            CREATE TABLE IF NOT EXISTS campaigns (
                id TEXT PRIMARY KEY,
                code_digest TEXT NOT NULL UNIQUE,
                code_hint TEXT NOT NULL,
                reward_id TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                rarity TEXT NOT NULL,
                reward_type TEXT NOT NULL,
                art_id TEXT NOT NULL,
                cosmetic_id TEXT,
                bonus_reward_json TEXT,
                start_date TEXT,
                end_date TEXT,
                timezone TEXT NOT NULL,
                enabled INTEGER NOT NULL CHECK(enabled IN (0,1)),
                disabled_reason TEXT,
                global_limit INTEGER CHECK(global_limit IS NULL OR global_limit > 0),
                per_account_limit INTEGER NOT NULL DEFAULT 1 CHECK(per_account_limit > 0),
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS redemptions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                campaign_id TEXT NOT NULL REFERENCES campaigns(id),
                reward_id TEXT NOT NULL,
                account_digest TEXT NOT NULL,
                acquired_at TEXT NOT NULL,
                UNIQUE(campaign_id, account_digest),
                UNIQUE(reward_id, account_digest)
            );
            CREATE TABLE IF NOT EXISTS attempts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source_digest TEXT NOT NULL,
                created_at REAL NOT NULL
            );
            CREATE INDEX IF NOT EXISTS attempts_recent ON attempts(source_digest, created_at);
            CREATE INDEX IF NOT EXISTS redemptions_account ON redemptions(account_digest, acquired_at);
        """)
        campaign_columns = {row[1] for row in db.execute("PRAGMA table_info(campaigns)")}
        if "cosmetic_id" not in campaign_columns:
            db.execute("ALTER TABLE campaigns ADD COLUMN cosmetic_id TEXT")
            # Migrate a database created by the earlier badge-only scaffold without
            # discarding existing claim rows or administrator-configured campaign dates.
            for item in json.loads(CATALOG_PATH.read_text(encoding="utf-8")):
                if item.get("type") == "cape":
                    db.execute("UPDATE campaigns SET reward_type='cape', cosmetic_id=? WHERE id=? AND reward_type='badge'",
                               (item["cosmeticId"], item["rewardId"]))
        if "bonus_reward_json" not in campaign_columns:
            db.execute("ALTER TABLE campaigns ADD COLUMN bonus_reward_json TEXT")
        count = db.execute("SELECT COUNT(*) FROM campaigns").fetchone()[0]
        if 0 < count < 52:
            raise RuntimeError(f"Expected at least the original 52 seeded campaigns; database contains only {count}. Refusing silent reseed.")
        # Insert newly added catalog campaigns without overwriting campaign dates, enabled
        # state, or limits that an administrator may already have configured in production.
        seed_catalog(db)


def seed_catalog(db: sqlite3.Connection) -> None:
    rows = json.loads(CATALOG_PATH.read_text(encoding="utf-8"))
    if len(rows) < 52:
        raise RuntimeError("Redeem catalog must retain the original 52 campaigns")
    now = utc_now().isoformat()
    seen_codes: set[str] = set()
    seen_rewards: set[str] = set()
    for item in rows:
        code = normalize_code(item.get("code"))
        reward_id = str(item.get("rewardId", ""))
        if not CODE_RE.fullmatch(code) or code in seen_codes:
            raise RuntimeError(f"Invalid or duplicate seed code: {code!r}")
        if not reward_id or reward_id in seen_rewards:
            raise RuntimeError(f"Invalid or duplicate reward id: {reward_id!r}")
        seen_codes.add(code)
        seen_rewards.add(reward_id)
        validate_campaign(item)
        bonus_json = json.dumps(item["bonusReward"], ensure_ascii=False, separators=(",", ":")) \
            if item.get("bonusReward") else None
        if db.execute("SELECT 1 FROM campaigns WHERE id=?", (reward_id,)).fetchone():
            # Keep code renames (for example ANI1 -> ANN1VERSARY) and bonus rewards in
            # sync while preserving campaign windows, enablement, and redemption limits.
            db.execute(
                "UPDATE campaigns SET code_digest=?,code_hint=?,bonus_reward_json=?,updated_at=? WHERE id=?",
                (code_hash(code), code[-2:], bonus_json, now, reward_id),
            )
            continue
        db.execute("""
            INSERT INTO campaigns(id,code_digest,code_hint,reward_id,name,rarity,reward_type,art_id,cosmetic_id,
                                  bonus_reward_json,start_date,end_date,timezone,enabled,disabled_reason,global_limit,
                                  per_account_limit,created_at,updated_at)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        """, (
            reward_id, code_hash(code), code[-2:], reward_id, item["name"], item["rarity"],
            item.get("type", "badge"), item["artId"], item.get("cosmeticId"), bonus_json,
            item.get("startDate"), item.get("endDate"),
            item.get("timezone", TIMEZONE), int(bool(item.get("enabled", True))),
            item.get("disabledReason"), item.get("globalLimit"),
            int(item.get("perAccountLimit", 1)), now, now,
        ))
    for retired_id in RETIRED_THEME_CAMPAIGNS:
        db.execute(
            "UPDATE campaigns SET enabled=0, disabled_reason='Merged into the matching badge code', updated_at=? WHERE id=?",
            (now, retired_id),
        )


def validate_campaign(item: dict[str, Any]) -> None:
    if item.get("rarity") not in RARITIES:
        raise ValueError("Unknown rarity")
    if item.get("type") not in ("badge", "cape", "background", "theme", "customization"):
        raise ValueError("Unknown reward type")
    if not re.fullmatch(r"[a-z0-9_]{2,64}", str(item.get("rewardId", ""))):
        raise ValueError("Invalid reward ID")
    if not re.fullmatch(r"[a-z0-9_]{2,64}", str(item.get("artId", ""))):
        raise ValueError("Invalid artwork ID")
    cosmetic_id = item.get("cosmeticId")
    if item.get("type") in ("cape", "theme"):
        if not isinstance(cosmetic_id, str) or not re.fullmatch(r"[a-z0-9_]{2,64}", cosmetic_id):
            raise ValueError(f"{item['type'].capitalize()} rewards require a valid cosmeticId")
    elif cosmetic_id is not None:
        raise ValueError("cosmeticId is only valid for cape and theme rewards")
    bonus = item.get("bonusReward")
    if bonus is not None:
        if item.get("type") not in ("badge", "cape") or not isinstance(bonus, dict) or bonus.get("type") != "theme":
            raise ValueError("Only badge or cape campaigns can include a theme bonus reward")
        if not re.fullmatch(r"[a-z0-9_]{2,64}", str(bonus.get("rewardId", ""))):
            raise ValueError("Invalid bonus reward ID")
        if not isinstance(bonus.get("name"), str) or not bonus["name"].strip():
            raise ValueError("Bonus reward name is required")
        if bonus.get("rarity") not in RARITIES:
            raise ValueError("Unknown bonus reward rarity")
        if not re.fullmatch(r"[a-z0-9_]{2,64}", str(bonus.get("artId", ""))):
            raise ValueError("Invalid bonus artwork ID")
        if not re.fullmatch(r"[a-z0-9_]{2,64}", str(bonus.get("cosmeticId", ""))):
            raise ValueError("Theme bonus requires a valid cosmeticId")
    start, end = item.get("startDate"), item.get("endDate")
    if start and end and date.fromisoformat(start) > date.fromisoformat(end):
        raise ValueError("Campaign end date is before its start date")
    ZoneInfo(item.get("timezone", TIMEZONE))
    limit = item.get("globalLimit")
    if limit is not None and (not isinstance(limit, int) or limit < 1):
        raise ValueError("Global limit must be a positive integer or null")
    if not isinstance(item.get("perAccountLimit", 1), int) or item.get("perAccountLimit", 1) < 1:
        raise ValueError("Per-account limit must be a positive integer")


def verify_minecraft_token(token: str) -> tuple[str, str]:
    """Validate a token server-side and bind it to Mojang's authoritative profile UUID."""
    if not token or len(token) > 4096:
        raise ApiError(401, "INVALID_ACCOUNT", "Sign in with a Microsoft Minecraft account to redeem codes.")
    request = urllib.request.Request(
        "https://api.minecraftservices.com/minecraft/profile",
        headers={"Authorization": "Bearer " + token, "Accept": "application/json"},
        method="GET",
    )
    try:
        with urllib.request.urlopen(request, timeout=8) as response:
            if response.status != 200:
                raise ApiError(401, "INVALID_ACCOUNT", "Minecraft account verification failed. Sign in again.")
            profile = json.loads(response.read(8192))
    except urllib.error.HTTPError as exc:
        raise ApiError(401, "INVALID_ACCOUNT", "Minecraft account verification failed. Sign in again.") from exc
    except (urllib.error.URLError, TimeoutError) as exc:
        raise ApiError(503, "IDENTITY_UNAVAILABLE", "Minecraft account verification is temporarily unavailable.") from exc
    except (ValueError, json.JSONDecodeError) as exc:
        raise ApiError(503, "IDENTITY_UNAVAILABLE", "Minecraft returned an invalid account response.") from exc
    profile_id, name = profile.get("id"), profile.get("name")
    if not isinstance(profile_id, str) or not re.fullmatch(r"[0-9a-fA-F-]{32,36}", profile_id):
        raise ApiError(401, "INVALID_ACCOUNT", "This token has no valid Minecraft Java profile.")
    return profile_id, str(name or "Player")


class ApiError(Exception):
    def __init__(self, status: int, code: str, message: str):
        super().__init__(message)
        self.status, self.code, self.message = status, code, message


def error_payload(exc: ApiError) -> dict[str, str]:
    return {"ok": "false", "code": exc.code, "message": exc.message}


def campaign_public(row: sqlite3.Row, count: int | None = None) -> dict[str, Any]:
    result = {
        "id": row["id"], "rewardId": row["reward_id"], "name": row["name"],
        "rarity": row["rarity"], "type": row["reward_type"], "artId": row["art_id"],
        "cosmeticId": row["cosmetic_id"],
        "startDate": row["start_date"], "endDate": row["end_date"],
        "timezone": row["timezone"],
    }
    if row["bonus_reward_json"]:
        result["bonusReward"] = json.loads(row["bonus_reward_json"])
    if count is not None:
        result["redemptionCount"] = count
    return result


class RedeemService:
    def __init__(self, account_verifier=verify_minecraft_token, clock=utc_now):
        self.account_verifier, self.clock = account_verifier, clock

    def _rate_limit(self, db: sqlite3.Connection, source: str) -> None:
        now = time.time()
        source_digest = hmac.new(HMAC_KEY.encode(), ("ip:" + source).encode(), hashlib.sha256).hexdigest()
        db.execute("DELETE FROM attempts WHERE created_at < ?", (now - RATE_WINDOW_SECONDS,))
        count = db.execute("SELECT COUNT(*) FROM attempts WHERE source_digest=? AND created_at>=?",
                           (source_digest, now - RATE_WINDOW_SECONDS)).fetchone()[0]
        if count >= RATE_MAX_ATTEMPTS:
            raise ApiError(429, "RATE_LIMITED", "Too many attempts. Wait a few minutes before trying again.")
        db.execute("INSERT INTO attempts(source_digest,created_at) VALUES(?,?)", (source_digest, now))

    def redeem(self, code_value: str, token: str, source: str) -> dict[str, Any]:
        code = normalize_code(code_value)
        if not CODE_RE.fullmatch(code):
            raise ApiError(400, "INVALID_CODE", "That redeem code is not valid.")
        # Persist attempts independently from the claim transaction so invalid-code failures
        # still consume rate-limit budget, and verify identity before taking the write lock.
        with connect() as rate_db:
            self._rate_limit(rate_db, source)
        profile_id, _ = self.account_verifier(token)
        account = identity_hash(profile_id)
        with connect() as db:
            db.execute("BEGIN IMMEDIATE")
            try:
                row = db.execute("SELECT * FROM campaigns WHERE code_digest=?", (code_hash(code),)).fetchone()
                if row is None:
                    raise ApiError(404, "INVALID_CODE", "That redeem code is not valid.")
                if not row["enabled"]:
                    raise ApiError(403, "CAMPAIGN_DISABLED", row["disabled_reason"] or "This campaign is not active.")
                now = self.clock()
                campaign_now = now.astimezone(ZoneInfo(row["timezone"]))
                if campaign_now.date() > TEMPORARY_DATE_OVERRIDE_THROUGH:
                    starts = date_boundary(row["start_date"], False, row["timezone"])
                    ends = date_boundary(row["end_date"], True, row["timezone"])
                    if starts and campaign_now < starts:
                        raise ApiError(403, "NOT_YET_ACTIVE", "This code is not active yet.")
                    if ends and campaign_now > ends:
                        raise ApiError(410, "EXPIRED", "This campaign has ended; earned rewards remain in your collection.")
                if db.execute("SELECT 1 FROM redemptions WHERE campaign_id=? AND account_digest=?",
                              (row["id"], account)).fetchone():
                    raise ApiError(409, "ALREADY_REDEEMED", "This account has already redeemed that code.")
                if db.execute("SELECT 1 FROM redemptions WHERE reward_id=? AND account_digest=?",
                              (row["reward_id"], account)).fetchone():
                    raise ApiError(409, "REWARD_ALREADY_OWNED", "This account already owns that reward.")
                if row["global_limit"] is not None:
                    total = db.execute("SELECT COUNT(*) FROM redemptions WHERE campaign_id=?", (row["id"],)).fetchone()[0]
                    if total >= row["global_limit"]:
                        raise ApiError(410, "EXHAUSTED", "All redemptions for this campaign have been claimed.")
                own_count = db.execute("SELECT COUNT(*) FROM redemptions WHERE campaign_id=? AND account_digest=?",
                                       (row["id"], account)).fetchone()[0]
                if own_count >= row["per_account_limit"]:
                    raise ApiError(409, "ACCOUNT_LIMIT", "This account has reached the campaign limit.")
                acquired = now.astimezone(ZoneInfo("UTC")).isoformat()
                db.execute("INSERT INTO redemptions(campaign_id,reward_id,account_digest,acquired_at) VALUES(?,?,?,?)",
                           (row["id"], row["reward_id"], account, acquired))
                db.commit()
                return {"ok": True, "message": f"{row['name']} unlocked.",
                        "reward": campaign_public(row, 1) | {"acquiredAt": acquired}}
            except ApiError:
                db.rollback()
                raise
            except sqlite3.IntegrityError as exc:
                db.rollback()
                raise ApiError(409, "ALREADY_REDEEMED", "This reward was already claimed by this account.") from exc
            except Exception:
                db.rollback()
                raise

    def collection(self, token: str) -> list[dict[str, Any]]:
        profile_id, _ = self.account_verifier(token)
        account = identity_hash(profile_id)
        with connect() as db:
            rows = db.execute("""
                SELECT c.*, r.acquired_at FROM redemptions r
                JOIN campaigns c ON c.id=r.campaign_id
                WHERE r.account_digest=? ORDER BY r.acquired_at DESC
            """, (account,)).fetchall()
            rewards: list[dict[str, Any]] = []
            seen_reward_ids: set[str] = set()
            for row in rows:
                if row["reward_id"] not in seen_reward_ids:
                    primary = campaign_public(row)
                    primary.pop("bonusReward", None)
                    rewards.append(primary | {"acquiredAt": row["acquired_at"]})
                    seen_reward_ids.add(row["reward_id"])
                if row["bonus_reward_json"]:
                    bonus = json.loads(row["bonus_reward_json"])
                    if bonus["rewardId"] not in seen_reward_ids:
                        rewards.append({
                            "id": bonus["rewardId"], "rewardId": bonus["rewardId"],
                            "name": bonus["name"], "rarity": bonus["rarity"], "type": bonus["type"],
                            "artId": bonus["artId"], "cosmeticId": bonus["cosmeticId"],
                            "acquiredAt": row["acquired_at"], "parentRewardId": row["reward_id"],
                        })
                        seen_reward_ids.add(bonus["rewardId"])
            return rewards


class Handler(BaseHTTPRequestHandler):
    server_version = "TurtleRedeem/1.0"
    service = RedeemService()

    def log_message(self, fmt: str, *args: Any) -> None:
        # Do not log request headers or bodies; bearer tokens never enter logs.
        print(f"{self.client_address[0]} {fmt % args}")

    def _body(self) -> dict[str, Any]:
        length = int(self.headers.get("Content-Length", "0"))
        if length < 1 or length > MAX_BODY:
            raise ApiError(413, "BAD_REQUEST", "Request body is empty or too large.")
        try:
            value = json.loads(self.rfile.read(length))
        except (ValueError, json.JSONDecodeError) as exc:
            raise ApiError(400, "BAD_REQUEST", "Request must be valid JSON.") from exc
        if not isinstance(value, dict):
            raise ApiError(400, "BAD_REQUEST", "Request must be a JSON object.")
        return value

    def _json(self, status: int, value: Any) -> None:
        data = json.dumps(value, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.end_headers()
        self.wfile.write(data)

    def _client_source(self) -> str:
        # This service binds to loopback behind the HTTPS reverse proxy. Trust forwarded
        # addresses only when the direct peer is loopback; otherwise use the socket peer.
        peer = self.client_address[0]
        try:
            peer_ip = ipaddress.ip_address(peer)
            trusted = peer_ip.is_loopback
            if not trusted:
                for raw_network in os.environ.get("REDEEM_TRUSTED_PROXY_CIDRS", "").split(","):
                    raw_network = raw_network.strip()
                    if raw_network and peer_ip in ipaddress.ip_network(raw_network, strict=False):
                        trusted = True
                        break
            if trusted:
                forwarded = self.headers.get("X-Forwarded-For", "").split(",", 1)[0].strip()
                if forwarded:
                    return str(ipaddress.ip_address(forwarded))
        except ValueError:
            pass
        return peer

    def _token(self) -> str:
        header = self.headers.get("Authorization", "")
        if not header.startswith("Bearer "):
            raise ApiError(401, "AUTH_REQUIRED", "Sign in with a Microsoft Minecraft account to redeem.")
        return header[7:].strip()

    def _admin(self) -> None:
        if not ADMIN_TOKEN or not hmac.compare_digest(self.headers.get("X-Admin-Token", ""), ADMIN_TOKEN):
            raise ApiError(403, "ADMIN_REQUIRED", "Administrator authorization is required.")

    def _handle_error(self, exc: ApiError) -> None:
        self._json(exc.status, {"ok": False, "code": exc.code, "message": exc.message})

    def do_POST(self) -> None:
        try:
            data = self._body()
            if self.path == "/v1/redeem":
                result = self.service.redeem(str(data.get("code", "")), self._token(), self._client_source())
                self._json(200, result)
                return
            if self.path == "/admin/campaigns":
                self._admin()
                result = self._create_campaign(data)
                self._json(201, result)
                return
            if self.path.startswith("/admin/campaigns/") and self.path.endswith("/enabled"):
                self._admin()
                cid = self.path.split("/")[3]
                self._set_enabled(cid, data)
                self._json(200, {"ok": True})
                return
            self._json(404, {"ok": False, "code": "NOT_FOUND", "message": "Route not found."})
        except ApiError as exc:
            self._handle_error(exc)
        except (ValueError, KeyError, ZoneInfoNotFoundError) as exc:
            self._handle_error(ApiError(400, "BAD_CAMPAIGN", str(exc)))
        except sqlite3.IntegrityError:
            self._handle_error(ApiError(409, "DUPLICATE", "Code or reward ID already exists."))
        except Exception as exc:
            print(f"request failed: {type(exc).__name__}")
            self._handle_error(ApiError(500, "INTERNAL", "Redeem service encountered an internal error."))

    def do_GET(self) -> None:
        try:
            if self.path == "/v1/collection":
                self._json(200, {"ok": True, "rewards": self.service.collection(self._token())})
                return
            if self.path == "/admin/campaigns":
                self._admin()
                self._json(200, {"campaigns": self._admin_campaigns()})
                return
            if self.path == "/healthz":
                self._json(200, {"ok": True})
                return
            self._json(404, {"ok": False, "code": "NOT_FOUND", "message": "Route not found."})
        except ApiError as exc:
            self._handle_error(exc)
        except Exception as exc:
            print(f"request failed: {type(exc).__name__}")
            self._handle_error(ApiError(500, "INTERNAL", "Redeem service encountered an internal error."))

    def do_PUT(self) -> None:
        try:
            if not self.path.startswith("/admin/campaigns/"):
                self._json(404, {"ok": False, "code": "NOT_FOUND", "message": "Route not found."})
                return
            self._admin()
            cid = self.path.split("/")[3]
            data = self._body()
            self._update_campaign(cid, data)
            self._json(200, {"ok": True})
        except ApiError as exc:
            self._handle_error(exc)
        except (ValueError, KeyError, ZoneInfoNotFoundError) as exc:
            self._handle_error(ApiError(400, "BAD_CAMPAIGN", str(exc)))
        except sqlite3.IntegrityError:
            self._handle_error(ApiError(409, "DUPLICATE", "Code or reward ID already exists."))
        except Exception as exc:
            print(f"request failed: {type(exc).__name__}")
            self._handle_error(ApiError(500, "INTERNAL", "Redeem service encountered an internal error."))

    def _admin_campaigns(self) -> list[dict[str, Any]]:
        with connect() as db:
            rows = db.execute("""
                SELECT c.*, (SELECT COUNT(*) FROM redemptions r WHERE r.campaign_id=c.id) AS redemption_count
                FROM campaigns c ORDER BY c.start_date, c.name
            """).fetchall()
            return [{**campaign_public(r, r["redemption_count"]), "enabled": bool(r["enabled"]),
                     "disabledReason": r["disabled_reason"], "globalLimit": r["global_limit"],
                     "perAccountLimit": r["per_account_limit"], "codeHint": r["code_hint"]} for r in rows]

    def _create_campaign(self, data: dict[str, Any]) -> dict[str, Any]:
        code = normalize_code(data.get("code"))
        if not CODE_RE.fullmatch(code):
            raise ValueError("Code must contain 3-40 letters, digits, hyphens or underscores")
        validate_campaign(data)
        cid, now = data["rewardId"], utc_now().isoformat()
        with connect() as db:
            db.execute("BEGIN IMMEDIATE")
            db.execute("""
                INSERT INTO campaigns(id,code_digest,code_hint,reward_id,name,rarity,reward_type,art_id,cosmetic_id,
                                      bonus_reward_json,start_date,end_date,timezone,enabled,disabled_reason,global_limit,
                                      per_account_limit,created_at,updated_at)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """, (cid, code_hash(code), code[-2:], cid, data["name"], data["rarity"], data["type"], data["artId"],
                  data.get("cosmeticId"), json.dumps(data["bonusReward"], ensure_ascii=False, separators=(",", ":"))
                  if data.get("bonusReward") else None, data.get("startDate"), data.get("endDate"), data.get("timezone", TIMEZONE),
                  int(bool(data.get("enabled", False))), data.get("disabledReason"), data.get("globalLimit"),
                  data.get("perAccountLimit", 1), now, now))
            db.commit()
        return {"ok": True, "id": cid, "codeHint": code[-2:]}

    def _update_campaign(self, cid: str, data: dict[str, Any]) -> None:
        with connect() as db:
            row = db.execute("SELECT * FROM campaigns WHERE id=?", (cid,)).fetchone()
            if not row:
                raise ApiError(404, "NOT_FOUND", "Campaign not found.")
            current = {"rewardId": row["reward_id"], "name": row["name"], "rarity": row["rarity"],
                       "type": row["reward_type"], "artId": row["art_id"], "cosmeticId": row["cosmetic_id"],
                       "bonusReward": json.loads(row["bonus_reward_json"]) if row["bonus_reward_json"] else None,
                       "startDate": row["start_date"],
                       "endDate": row["end_date"], "timezone": row["timezone"], "enabled": bool(row["enabled"]),
                       "disabledReason": row["disabled_reason"], "globalLimit": row["global_limit"],
                       "perAccountLimit": row["per_account_limit"]}
            current.update(data)
            validate_campaign(current)
            with db:
                db.execute("""
                    UPDATE campaigns SET reward_id=?,name=?,rarity=?,reward_type=?,art_id=?,cosmetic_id=?,bonus_reward_json=?,
                        start_date=?,end_date=?,timezone=?,enabled=?,disabled_reason=?,global_limit=?,per_account_limit=?,updated_at=? WHERE id=?
                """, (current["rewardId"], current["name"], current["rarity"], current["type"], current["artId"],
                      current.get("cosmeticId"), json.dumps(current["bonusReward"], ensure_ascii=False, separators=(",", ":"))
                      if current.get("bonusReward") else None, current.get("startDate"), current.get("endDate"), current["timezone"], int(current["enabled"]),
                      current.get("disabledReason"), current.get("globalLimit"), current["perAccountLimit"],
                      utc_now().isoformat(), cid))

    def _set_enabled(self, cid: str, data: dict[str, Any]) -> None:
        if not isinstance(data.get("enabled"), bool):
            raise ValueError("enabled must be boolean")
        with connect() as db:
            cur = db.execute("UPDATE campaigns SET enabled=?,disabled_reason=?,updated_at=? WHERE id=?",
                             (int(data["enabled"]), data.get("disabledReason"), utc_now().isoformat(), cid))
            if cur.rowcount != 1:
                raise ApiError(404, "NOT_FOUND", "Campaign not found.")


def serve() -> None:
    init_database()
    if not ADMIN_TOKEN or len(ADMIN_TOKEN) < 32:
        raise RuntimeError("REDEEM_ADMIN_TOKEN must be a random secret of at least 32 characters")
    server = ThreadingHTTPServer((os.environ.get("HOST", "127.0.0.1"), PORT), Handler)
    print(f"Redeem API listening on {server.server_address}; put it behind HTTPS and restrict /admin")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    serve()
