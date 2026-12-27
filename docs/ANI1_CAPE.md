# ANI1 Skybound Turtle cape

- Redeem code: `ANI1` (case-insensitive)
- Starts: **2026-07-11**, inclusive, in `Pacific/Auckland`
- Ends: no expiry (`endDate: null`)
- Limit: one redemption per launcher account; unlimited total redemptions
- Reward: cape cosmetic `ani1`, listed in the existing Wardrobe cape gallery after redemption
- YouTube Data API: not required for this code

The artwork is a transparent-canvas, sky-blue 1024×1024 cape with a smooth, flat front-view Turtle Launcher mark. `tools/generate_ani1_cape.py` builds 60 HD animation frames, a standalone master image, the redeem badge, and 60 standard Minecraft cape atlases in `bundled_capes.zip`. The HD frames drive the smooth animated Wardrobe preview. The in-game Open Capes bridge still consumes 10×16 pixels per frame from the compatibility texture, as required by that renderer; this is a renderer limit, not a limitation of the HD source.

The campaign is present in both `TurtleLauncher/src/main/assets/redeem_campaigns.json` and `backend/redeem_campaigns.json`; keep those catalogs synchronized when changing it.
