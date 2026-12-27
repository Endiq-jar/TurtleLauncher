# Cape texture format

All bundled game cape textures—including static designs and every ANI1/Hollow Violet animation frame—use the vanilla Minecraft **64×32 PNG UV atlas**. The Wardrobe apply path rejects a bundled cape that is not 64×32, and the Java/Fabric animation bridge validates the same atlas dimensions before extracting frames.

The Open Capes integration then copies the cape's 10×16 front-face UV island from `(1, 1)` into Open Capes' vertically stacked frame strip. That 10×16 strip is only the mod's animation input; it is not saved as the cape texture that Minecraft receives. Square 512×512 Hollow Violet promo artwork and 1024×1024 ANI1 previews are presentation assets, not game cape textures.

`tests/check_bundled_cape_gallery.py` checks every packaged game cape PNG for 64×32 dimensions. `tests/check_youtube_subscriber_cape.py` separately verifies all 60 subscriber-cape frames use the same format.
