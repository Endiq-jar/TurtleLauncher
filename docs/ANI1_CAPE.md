# ANI1 Skybound Turtle cape

- Redeem code: `ANI1` (case-insensitive)
- Starts: **2026-07-11**, inclusive, in `Pacific/Auckland`
- Ends: no expiry (`endDate: null`)
- Limit: one redemption per launcher account; unlimited total redemptions
- Reward: cape cosmetic `ani1`, listed in the existing Wardrobe cape gallery after redemption
- YouTube Data API: not required for this code

The art now uses the **head cropped from the official Turtle Launcher logo** (`turtle_launcher_turtle_logo.png`), facing forward on transparency; the shell, legs, and background are excluded. The 1024×1024 Wardrobe previews show the isolated head. The loop moves the eye highlights through a subtle glance pattern.

`tools/generate_ani1_cape.py` generates 60 transparent HD preview frames, a matching standalone preview/master, the redeem badge, and 60 game textures. The actual Minecraft cape assets are standard **64×32 PNG UV atlases**. The head occupies only the cape's front UV island (10×16 texels at x=1, y=1); all other UV islands are transparent. The Java/Fabric Open Capes bridge extracts that 10×16 front-face island for its animation strip, while regular Minecraft cape application uses the full 64×32 atlas. The smaller Open Capes strip is not used as the static Minecraft cape texture.

**Limitation:** the eye loop is a pre-rendered texture animation. A texture animation cannot read another player's position, so it does not actually track or follow a live player. True target tracking would require a separate Minecraft-side runtime renderer/mod that computes the target direction; the current launcher/Open Capes integration does not provide that behavior. The current eye motion is not represented as live target tracking.

The campaign is present in both `TurtleLauncher/src/main/assets/redeem_campaigns.json` and `backend/redeem_campaigns.json`; keep those catalogs synchronized when changing it.
