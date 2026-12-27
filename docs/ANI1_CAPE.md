# ANI1 Open Capes collection

- Redeem code: `ANN1VERSARY` (case-insensitive)
- Starts: **2026-07-11**, inclusive, in `Pacific/Auckland`
- Ends: no expiry (`endDate: null`)
- Limit: one redemption per launcher account; unlimited total redemptions
- Reward: the ANN1VERSARY unlock exposes 14 animated cape designs in Wardrobe and the `Anniversary Celebration` launcher theme

The hand-built turtle-head artwork has been removed. The ANI1 collection now uses the ready-made animated cape GIFs from [Adhrit-x2/open-capes](https://github.com/Adhrit-x2/open-capes), pinned to commit `c40ed2054085cb221c7d234ebfc22af41236f254`. The upstream project is MIT-licensed; original GIF sources and license are included in `tools/open_capes_sources/`, and the app packages the MIT notice as `open_capes_license.txt`.

`tools/generate_open_capes_capes.py` converts the GIFs into two outputs per frame: a standard **64×32 Minecraft cape UV atlas** for static cape application and an HD Wardrobe preview. It also preserves each upstream GIF's 20×32 or 40×64 face pixels in a vertically stacked Open Capes strip, so Java/Fabric animation keeps the internet source's higher resolution instead of reducing it to the vanilla 10×16 face. Source speeds are mapped to Open Capes-supported FPS values.

The capes are pre-rendered animations; they do not dynamically track a player's position. Animated in-game rendering currently uses Open Capes on compatible Java/Fabric profiles. Vanilla Minecraft and profiles using Forge, NeoForge, Quilt, or other loaders receive the standard static 64×32 cape texture; animated cape support is not universal across these runtimes. The previous `ANI1` code has been renamed to `ANN1VERSARY`; that single code grants both the 14-cape collection and the Anniversary Celebration theme. The cape cosmetic ID, start date, and no-expiry setting are unchanged. The launcher and backend catalogs must remain synchronized.

For the shared redeem catalog, campaign start/end dates are temporarily ignored through **January 5, 2027 inclusive**, using each campaign's timezone (currently `Pacific/Auckland`). Existing date restrictions resume on January 6, 2027.
