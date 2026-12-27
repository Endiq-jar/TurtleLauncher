#!/usr/bin/env python3
"""Regression checks for the YouTube subscriber cape and 60-frame animation."""
from pathlib import Path
import struct
import zipfile

root = Path(__file__).resolve().parents[1]
main = root / "TurtleLauncher/src/main/java"
settings = (root / "TurtleLauncher/build.gradle.kts").read_text()
verifier = (main / "com/endiq/turtlelauncher/feature/membership/YouTubeCapeSubscription.kt").read_text()
fragment = (main / "net/endiq/launcher/fragments/MainMenuFragment.java").read_text()
bridge = (main / "com/endiq/turtlelauncher/feature/membership/JavaAnimatedCapeBridge.kt").read_text()
generator = (root / "tools/generate_subscribe_cape.py").read_text()

assert 'YOUTUBE_API_KEY' in settings
assert 'https://www.googleapis.com/auth/youtube.readonly' in verifier
assert 'CHANNEL_HANDLE = "@endiq-jar"' in verifier
assert 'mine", "true"' in verifier
assert 'youtubeCapePromoShownThisProcess' in fragment
assert 'verifyYouTubeCape' in fragment
assert 'frameCount = 60' in (main / "com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
assert 'cape.frameCount.coerceIn(1, 64)' in bridge
wardrobe = (main / "com/endiq/turtlelauncher/ui/dialog/SkinCapeDialog.kt").read_text()
assert "YouTubeCapeEntitlement.owns(context)" in wardrobe
assert "MembershipCapes.available(ownedCosmeticIds)" in wardrobe and "RedeemApi.collection(context, account)" in wardrobe
assert "def build_front_turtle_logo()" in generator and "turtle_logo_overlay" in generator
assert "Image.new(\"RGBA\",(64,32)" in generator
assert "standard 64x32 Minecraft cape UV atlas" in generator
assert "3D crest" not in generator and "voxel turtle logo" not in generator
art = root / "tools/source_artwork/subscribe_cape_turtle_vortex.png"
assert art.is_file() and not (root / "TurtleLauncher/src/main/assets/subscribe_cape_turtle_vortex.png").exists()
assert not (root / "TurtleLauncher/src/main/assets/turtle_launcher_turtle_logo.png").exists()
assert not (art.parent / "subscribe_cape_sorcerer.png").exists()
art_png = art.read_bytes()
assert struct.unpack(">II", art_png[16:24]) == (1024, 1024), "character-free voxel source plate must remain HD"

archive = root / "TurtleLauncher/src/main/assets/bundled_capes.zip"
with zipfile.ZipFile(archive) as z:
    names = set(z.namelist())
    cape = ["yt_hollow_violet.png" if i == 0 else f"yt_hollow_violet_frame{i}.png" for i in range(60)]
    promo = [f"promo_yt_hollow_violet_{i:02d}.png" for i in range(60)]
    assert all(name in names for name in cape), "cape animation must contain exactly-addressable 60 frames"
    assert all(name in names for name in promo), "popup animation must contain all 60 frames"
    for name in (promo[0], promo[34], promo[59]):
        frame = z.read(name)
        assert struct.unpack(">II", frame[16:24]) == (512, 512), "promo frames must remain HD 512x512"
    for name in cape:
        assert struct.unpack(">II", z.read(name)[16:24]) == (64, 32), f"{name} must use Minecraft's 64x32 cape atlas"

badges = root / "TurtleLauncher/src/main/assets/badges.zip"
with zipfile.ZipFile(badges) as z:
    assert "yt_hollow_violet.png" in z.namelist()
    logo_png = z.read("turtle_launcher_turtle_logo.png")
    assert struct.unpack(">II", logo_png[16:24]) == (512, 512) and logo_png[25] == 6

print("YouTube subscriber cape: OAuth scope, popup, entitlement, badge, and 60+60 animation frames passed")
