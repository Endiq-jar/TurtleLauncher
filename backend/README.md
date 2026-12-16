# Optional hosted redemption service (not used by the current app)

The Android launcher currently redeems codes offline from `TurtleLauncher/src/main/assets/redeem_campaigns.json`. Ownership is stored in local app preferences, by the selected launcher account. This works without hosting, but is **not secure/account-synced**: the codes and catalogue are public, device time can be changed, and local ownership can be edited or lost. The UI displays this limitation.

`redeem_server.py`, the Dockerfile, Compose file, and Caddy configuration are retained as an optional server-authoritative alternative for a future migration. The current Android client does not call that API, and there is no `REDEEM_API_BASE_URL` build setting. Deploying these files alone will not change the app's offline behavior.

The 52-code catalog is mirrored at `backend/redeem_campaigns.json` for the optional server and in the Android assets. Keep both files identical; `tests/check_redeem_ui.py` checks this. All 52 campaigns are enabled in the catalog, with their date windows inclusive in `Pacific/Auckland`. The dates are proposed 2027 campaign dates, not independently source-verified. The app uses the device's current date/time in the configured timezone, not trusted server time.

All campaign codes are stored in plain text in these public repository files and therefore discoverable. Do not use them as private or single-recipient codes. For a future server-authoritative release, issue new codes and configure them server-side rather than shipping them in a public repository or APK.
