import concurrent.futures
import json
import os
from email.message import Message
import tempfile
import unittest
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo

from backend import redeem_server as redeem


ROOT = Path(__file__).resolve().parents[2]


class RedeemServiceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.old_db = redeem.DB_PATH
        self.old_key = redeem.HMAC_KEY
        self.old_catalog = redeem.CATALOG_PATH
        redeem.DB_PATH = Path(self.temp.name) / "redeem.sqlite3"
        redeem.CATALOG_PATH = ROOT / "backend" / "redeem_campaigns.json"
        redeem.HMAC_KEY = "test-only-hmac-key-that-is-long-enough-123"
        redeem.init_database()
        self.code = json.loads(redeem.CATALOG_PATH.read_text())[0]["code"]
        self.service = redeem.RedeemService(
            account_verifier=lambda token: (token, "Tester"),
            clock=lambda: datetime(2027, 1, 1, 12, tzinfo=ZoneInfo("Pacific/Auckland")),
        )

    def tearDown(self):
        redeem.DB_PATH = self.old_db
        redeem.HMAC_KEY = self.old_key
        redeem.CATALOG_PATH = self.old_catalog
        self.temp.cleanup()

    def test_seed_catalog_has_53_codes_and_ten_combined_theme_rewards(self):
        entries = json.loads(redeem.CATALOG_PATH.read_text())
        self.assertEqual(53, len(entries))
        self.assertEqual(53, len({redeem.normalize_code(item["code"]) for item in entries}))
        self.assertEqual(53, len({item["rewardId"] for item in entries}))
        self.assertEqual(53, len({item["artId"] for item in entries}))
        themes = [item["bonusReward"] for item in entries if item.get("bonusReward")]
        self.assertEqual(10, len(themes))
        self.assertEqual({
            "reward_blood_moon", "reward_halloween_king", "reward_christmas",
            "reward_solar_turtle", "reward_nine_powers", "reward_evil_slayer",
            "reward_festival_of_lights", "reward_sea_guardian", "reward_final_countdown",
            "reward_anniversary",
        }, {item["cosmeticId"] for item in themes})
        pairs = {item["code"]: item["bonusReward"]["cosmeticId"] for item in entries if item.get("bonusReward")}
        self.assertEqual({
            "1drop1": "reward_blood_moon", "halloween27": "reward_halloween_king",
            "Xmas": "reward_christmas", "SANKRANTI27": "reward_solar_turtle",
            "NAVRATRI27": "reward_nine_powers", "DUSSEHRA27": "reward_evil_slayer",
            "DIWALI2027": "reward_festival_of_lights", "NAVY27": "reward_sea_guardian",
            "COUNTDOWN27": "reward_final_countdown", "ANN1VERSARY": "reward_anniversary",
        }, pairs)
        self.assertEqual(["1drop1", "halloween27", "Xmas", "NEW2027"], [item["code"] for item in entries[:4]])
        self.assertEqual("Pacific/Auckland", {item["timezone"] for item in entries}.pop())
        self.assertTrue(all(item["enabled"] for item in entries))
        cape_rewards = [item for item in entries if item["type"] == "cape"]
        self.assertEqual(16, len(cape_rewards))
        self.assertEqual(16, len({item["cosmeticId"] for item in cape_rewards}))

    def test_old_badge_database_migrates_capes_and_renamed_anniversary_code(self):
        with redeem.connect() as db:
            db.execute("UPDATE campaigns SET reward_type='badge', cosmetic_id=NULL WHERE reward_type='cape'")
            db.execute("UPDATE campaigns SET code_digest=?,code_hint=? WHERE id='cape_ani1'",
                       (redeem.code_hash("ANI1"), "I1"))
            db.execute("ALTER TABLE campaigns DROP COLUMN cosmetic_id")
        redeem.init_database()
        with redeem.connect() as db:
            self.assertEqual(16, db.execute("SELECT COUNT(*) FROM campaigns WHERE reward_type='cape' AND cosmetic_id IS NOT NULL").fetchone()[0])
            self.assertEqual(53, db.execute("SELECT COUNT(*) FROM campaigns").fetchone()[0])
            anniversary_hash = db.execute("SELECT code_digest FROM campaigns WHERE id='cape_ani1'").fetchone()[0]
        self.assertEqual(redeem.code_hash("ANN1VERSARY"), anniversary_hash)
        self.assertTrue(self.service.redeem("ANN1VERSARY", "anniversary-account", "127.0.0.1")["ok"])
        with self.assertRaises(redeem.ApiError) as caught:
            self.service.redeem("ANI1", "old-code-account", "127.0.0.1")
        self.assertEqual("INVALID_CODE", caught.exception.code)

    def test_every_catalog_reward_has_a_distinct_minecraft_style_png_badge(self):
        entries = json.loads(redeem.CATALOG_PATH.read_text())
        badge_dir = ROOT / "TurtleLauncher" / "src" / "main" / "assets" / "badges"
        artwork_entries = [item for item in entries]
        artwork_entries.extend(item["bonusReward"] for item in entries if item.get("bonusReward"))
        artwork = [(badge_dir / f"{item['artId']}.png").read_bytes() for item in artwork_entries]
        self.assertTrue(all(data.startswith(bytes.fromhex("89504e470d0a1a0a")) for data in artwork))
        self.assertEqual(63, len(set(artwork)))
        self.assertFalse((badge_dir.parent / "badges.zip").exists())

    def test_inclusive_date_end_boundary_uses_campaign_timezone(self):
        end = redeem.date_boundary("2027-01-01", True, "Pacific/Auckland")
        self.assertEqual(datetime(2027, 1, 1, 23, 59, 59, 999999, tzinfo=ZoneInfo("Pacific/Auckland")), end)

    def test_campaign_dates_are_ignored_through_january_fifth_in_campaign_timezone(self):
        with redeem.connect() as db:
            db.execute("UPDATE campaigns SET start_date='2027-01-15',end_date='2027-01-15' WHERE code_digest=?",
                       (redeem.code_hash(redeem.normalize_code(self.code)),))
        current = [datetime(2027, 1, 5, 23, 59, 59, tzinfo=ZoneInfo("Pacific/Auckland"))]
        service = redeem.RedeemService(account_verifier=lambda token: (token, "Tester"), clock=lambda: current[0])
        self.assertTrue(service.redeem(self.code, "account-through-jan-five", "127.0.0.1")["ok"])

    def test_campaign_date_restrictions_resume_january_six_in_campaign_timezone(self):
        with redeem.connect() as db:
            db.execute("UPDATE campaigns SET start_date='2027-01-15',end_date='2027-01-15' WHERE code_digest=?",
                       (redeem.code_hash(redeem.normalize_code(self.code)),))
        current = [datetime(2027, 1, 6, 0, 0, 0, tzinfo=ZoneInfo("Pacific/Auckland"))]
        service = redeem.RedeemService(account_verifier=lambda token: (token, "Tester"), clock=lambda: current[0])
        with self.assertRaises(redeem.ApiError) as caught:
            service.redeem(self.code, "account-after-jan-five", "127.0.0.1")
        self.assertEqual("NOT_YET_ACTIVE", caught.exception.code)

    def test_start_date_is_inclusive_in_campaign_timezone(self):
        with redeem.connect() as db:
            db.execute("UPDATE campaigns SET start_date='2027-01-15' WHERE code_digest=?",
                       (redeem.code_hash(redeem.normalize_code(self.code)),))
        current = [datetime(2027, 1, 14, 23, 59, 59, tzinfo=ZoneInfo("Pacific/Auckland"))]
        service = redeem.RedeemService(account_verifier=lambda token: (token, "Tester"), clock=lambda: current[0])
        with self.assertRaises(redeem.ApiError) as caught:
            service.redeem(self.code, "account-one", "127.0.0.1")
        self.assertEqual("NOT_YET_ACTIVE", caught.exception.code)
        current[0] = datetime(2027, 1, 15, 0, 0, 0, tzinfo=ZoneInfo("Pacific/Auckland"))
        self.assertTrue(service.redeem(self.code, "account-one", "127.0.0.1")["ok"])

    def test_claim_persists_and_duplicate_is_rejected(self):
        result = self.service.redeem(self.code.lower(), "account-one", "127.0.0.1")
        self.assertTrue(result["ok"])
        self.assertEqual(2, len(self.service.collection("account-one")))
        with self.assertRaises(redeem.ApiError) as caught:
            self.service.redeem(self.code, "account-one", "127.0.0.1")
        self.assertEqual("ALREADY_REDEEMED", caught.exception.code)

    def test_cape_entitlement_appears_only_after_server_claim(self):
        cape = next(item for item in json.loads(redeem.CATALOG_PATH.read_text()) if item["type"] == "cape")
        with redeem.connect() as db:
            db.execute("UPDATE campaigns SET enabled=1,start_date=NULL,end_date=NULL WHERE id=?", (cape["rewardId"],))
        result = self.service.redeem(cape["code"], "cape-account", "127.0.0.1")
        self.assertEqual(cape["cosmeticId"], result["reward"]["cosmeticId"])
        self.assertEqual("cape", result["reward"]["type"])
        self.assertTrue(any(item["cosmeticId"] == cape["cosmeticId"] for item in self.service.collection("cape-account")))
        self.assertEqual([], self.service.collection("not-the-owner"))

    def test_single_badge_code_grants_and_returns_its_theme_bonus(self):
        campaign = next(item for item in json.loads(redeem.CATALOG_PATH.read_text()) if item.get("bonusReward"))
        bonus = campaign["bonusReward"]
        result = self.service.redeem(campaign["code"], "theme-account", "127.0.0.1")
        self.assertEqual("badge", result["reward"]["type"])
        self.assertEqual(bonus, result["reward"]["bonusReward"])
        collection = self.service.collection("theme-account")
        self.assertTrue(any(item["id"] == campaign["rewardId"] for item in collection))
        self.assertTrue(any(item["id"] == bonus["rewardId"] and item["type"] == "theme" for item in collection))

    def test_legacy_separate_theme_codes_are_retired_and_badge_rows_gain_bonuses(self):
        with redeem.connect() as db:
            now = datetime(2027, 1, 1, tzinfo=ZoneInfo("UTC")).isoformat()
            for entry in json.loads(redeem.CATALOG_PATH.read_text()):
                bonus = entry.get("bonusReward")
                if not bonus:
                    continue
                old_codes = {
                    "theme_blood_moon": "THEME_BLOOD", "theme_halloween_king": "THEME_HALLOWEEN",
                    "theme_christmas": "THEME_CHRISTMAS", "theme_solar_turtle": "THEME_SOLAR",
                    "theme_nine_powers": "THEME_NINE", "theme_evil_slayer": "THEME_SLAYER",
                    "theme_festival_of_lights": "THEME_DIWALI", "theme_sea_guardian": "THEME_OCEAN",
                    "theme_final_countdown": "THEME_COUNTDOWN",
                }
                old_code = old_codes.get(bonus["rewardId"])
                if old_code is None:
                    continue
                db.execute("""
                    INSERT INTO campaigns(id,code_digest,code_hint,reward_id,name,rarity,reward_type,art_id,cosmetic_id,
                                          start_date,end_date,timezone,enabled,created_at,updated_at)
                    VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, (bonus["rewardId"], redeem.code_hash(old_code), old_code[-2:], bonus["rewardId"],
                      bonus["name"], bonus["rarity"], "theme", bonus["artId"], bonus["cosmeticId"],
                      None, None, "Pacific/Auckland", 1, now, now))
        redeem.init_database()
        with redeem.connect() as db:
            retired = db.execute("SELECT COUNT(*) FROM campaigns WHERE reward_type='theme' AND enabled=0").fetchone()[0]
            merged = db.execute("SELECT COUNT(*) FROM campaigns WHERE bonus_reward_json IS NOT NULL").fetchone()[0]
        self.assertEqual(9, retired)
        self.assertEqual(10, merged)
        with self.assertRaises(redeem.ApiError) as caught:
            self.service.redeem("THEME_BLOOD", "legacy-theme-code-user", "127.0.0.1")
        self.assertEqual("CAMPAIGN_DISABLED", caught.exception.code)

    def test_claim_is_bound_to_verified_profile_and_not_local_account_alias(self):
        self.service.redeem(self.code, "profile-uuid-one", "127.0.0.1")
        self.assertEqual([], self.service.collection("profile-uuid-two"))

    def test_expired_campaign_does_not_remove_earned_rewards(self):
        self.service.redeem(self.code, "account-one", "127.0.0.1")
        with redeem.connect() as db:
            db.execute("UPDATE campaigns SET end_date='2026-12-31' WHERE code_digest=?",
                       (redeem.code_hash(redeem.normalize_code(self.code)),))
        self.assertEqual(2, len(self.service.collection("account-one")))
        after_override = redeem.RedeemService(
            account_verifier=lambda token: (token, "Tester"),
            clock=lambda: datetime(2027, 1, 6, 0, 0, tzinfo=ZoneInfo("Pacific/Auckland")),
        )
        with self.assertRaises(redeem.ApiError) as caught:
            after_override.redeem(self.code, "account-two", "127.0.0.2")
        self.assertEqual("EXPIRED", caught.exception.code)

    def test_concurrent_claims_are_atomic(self):
        def claim(_):
            try:
                return self.service.redeem(self.code, "same-account", "127.0.0.1")["ok"]
            except redeem.ApiError as error:
                return error.code

        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as executor:
            results = list(executor.map(claim, range(2)))
        self.assertEqual(1, sum(result is True for result in results))
        self.assertEqual(2, len(self.service.collection("same-account")))

    def test_forwarded_client_ip_is_trusted_only_from_configured_proxy(self):
        handler = object.__new__(redeem.Handler)
        handler.client_address = ("198.51.100.8", 8080)
        handler.headers = Message()
        handler.headers["X-Forwarded-For"] = "203.0.113.9"
        old = os.environ.get("REDEEM_TRUSTED_PROXY_CIDRS")
        os.environ["REDEEM_TRUSTED_PROXY_CIDRS"] = "172.30.0.0/24"
        try:
            self.assertEqual("198.51.100.8", handler._client_source())
            handler.client_address = ("172.30.0.2", 8080)
            self.assertEqual("203.0.113.9", handler._client_source())
        finally:
            if old is None:
                os.environ.pop("REDEEM_TRUSTED_PROXY_CIDRS", None)
            else:
                os.environ["REDEEM_TRUSTED_PROXY_CIDRS"] = old

    def test_invalid_attempts_remain_rate_limited_after_transaction_rollback(self):
        with self.assertRaises(redeem.ApiError):
            self.service.redeem("not-a-real-campaign", "account-one", "192.0.2.4")
        with redeem.connect() as db:
            count = db.execute("SELECT COUNT(*) FROM attempts").fetchone()[0]
        self.assertEqual(1, count)


if __name__ == "__main__":
    unittest.main()
