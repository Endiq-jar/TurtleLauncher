# Redeem API

This is a server-authoritative SQLite redeem service, not an Android-only code check. It verifies a Minecraft access token against `api.minecraftservices.com`, binds claims to the verified profile UUID, uses server time in the campaign's configured timezone, and commits ownership under a SQLite write transaction. The app has no local grant/clock fallback.

## Deployment prerequisites

The repository does **not** include a production API URL, secrets, database volume, or HTTPS host. Until an operator deploys this service and sets `REDEEM_API_BASE_URL` at Android build time, the Settings redeem form deliberately fails closed.

Deploy on a host with a DNS name pointed at it and inbound TCP 80/443 open. The included Docker Compose stack runs the stdlib API on a private network, persists SQLite, and uses Caddy for automatic HTTPS. Create strong secrets on the host (never in Git):

```sh
export REDEEM_DOMAIN='redeem.example.com'
export ADMIN_ALLOW_CIDR='203.0.113.12/32' # replace with the operator's real fixed public IP/CIDR
export REDEEM_HMAC_KEY="$(openssl rand -hex 32)"
export REDEEM_ADMIN_TOKEN="$(openssl rand -hex 32)"
docker compose -f backend/compose.yml up --build -d
```

The compose file requires all four environment variables; its API listener is not published to the Internet. Caddy provisions/renews the TLS certificate and restricts `/admin/*` to `ADMIN_ALLOW_CIDR` in addition to the admin token. Keep the HMAC key and admin token out of source control and Android builds. Back up the Docker volume `redeem-data` securely; it contains pseudonymous HMAC account digests and ownership records.

Configure the GitHub repository **variable** `REDEEM_API_BASE_URL` to `https://redeem.example.com` to bake the public service origin into release builds. Local builds can pass `-PREDEEM_API_BASE_URL=https://redeem.example.com` or set the same environment variable. This URL is public configuration, not a secret. When unset, the app fails closed and tells the user the redeem service is not configured.

For a non-Docker deployment, run Python 3.10+ behind a reverse proxy that serves HTTPS, forwards `/v1/*`, and overwrites `X-Forwarded-For`. Configure `REDEEM_TRUSTED_PROXY_CIDRS` to the proxy's precise peer network and never log `Authorization` or request bodies.

## Routes

- `POST /v1/redeem` — `Authorization: Bearer <Minecraft access token>`, JSON `{"code":"..."}`. Checks identity, active campaign window, uniqueness, account/global limits, and returns the reward.
- `GET /v1/collection` — same bearer header; returns permanent ownership records, including acquisition timestamps. Campaign expiration/date changes do not delete claims.
- `GET /admin/campaigns` — requires `X-Admin-Token`; lists campaign configuration without revealing full codes.
- `PUT /admin/campaigns/{rewardId}` — requires the admin header; edits dates/timezone/enablement and metadata. Use this to set verified inclusive start/end dates and enable an event after confirming it with the organizer or authoritative calendar.
- `POST /admin/campaigns/{rewardId}/enabled` — requires the admin header; toggles enablement.
- `POST /admin/campaigns` — adds a campaign after the initial seed. New campaigns default disabled unless the operator explicitly sets `enabled: true`.
- `GET /healthz` — process health only; it does not confirm external Minecraft identity service availability.

Campaign dates are local calendar dates, inclusive at both ends, interpreted in each campaign's IANA timezone. The database uses the trusted server clock. There is no ability to submit a client timestamp.

## Initial catalog status

`redeem_campaigns.json` has 52 unique initial codes and reward IDs: the four original codes followed by 48 distinct 2027 campaigns. The four original entries are enabled (two are not date-limited). The 48 2027 event campaigns are seeded **disabled** until an administrator verifies and configures their dates and activation windows. Their listed dates are proposed dates, not source-verified promises. In particular, lunar/religious/regional and organizer-scheduled dates must be checked before enabling. The timezone is `Asia/Kolkata`. Admin edits do not affect already-earned ownership.

All 52 campaign rewards have a distinct PNG collector badge under `TurtleLauncher/src/main/assets/badges/`. Fifteen of the event rewards are additionally cape entitlements with a `cosmeticId` matching one bundled cape. They remain disabled until their event dates are confirmed. The Settings collection only exposes a claimed cape, and applying it makes a fresh account-bound server collection request before copying the texture. Artwork or local settings alone do not grant ownership. Future theme/background rewards likewise need a server-verified reward-to-feature check before application.

## Tests

From the repository root run:

```sh
python3 -m unittest discover -s tests/backend -v
```

The tests use temporary SQLite databases and a test identity verifier. They do not replace testing against the production Minecraft identity endpoint, HTTPS proxy, deployment secrets, operational backups, or Android runtime.
