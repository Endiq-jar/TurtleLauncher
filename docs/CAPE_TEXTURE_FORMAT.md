# Cape texture formats

All bundled static/game cape textures use vanilla Minecraft's **64×32 PNG UV atlas**. Cape imports and gallery applications reject files that are not 64×32, and the local skin server omits invalid legacy cape files instead of advertising them to Minecraft. Wardrobe and the Java/Fabric bridge validate the bundled atlas dimensions.

Open Capes animation strips are a separate format and are never saved as Minecraft's cape texture. Existing 10×16 animations are extracted from the cape front face at `(1, 1)`. The licensed Open Capes GIF collection keeps its original 20×32 or 40×64 face frames in vertically stacked strips, which Open Capes supports for higher-resolution animation. The bridge validates and preserves that scale. Promo art and 1024×1024 previews are presentation-only.

`tests/check_bundled_cape_gallery.py` checks every packaged game cape PNG for 64×32 dimensions and verifies the imported-cape registration. `tests/check_youtube_subscriber_cape.py` checks the 60 subscriber-cape frames separately.
