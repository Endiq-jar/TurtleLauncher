#!/usr/bin/env python3
"""Regression checks for the YouTube subscriber cape and 60-frame animation."""
from pathlib import Path
import zipfile

root = Path(__file__).resolve().parents[1]
main = root / "TurtleLauncher/src/main/java"
settings = (root / "TurtleLauncher/build.gradle.kts").read_text()
verifier = (main / "com/endiq/turtlelauncher/feature/membership/YouTubeCapeSubscription.kt").read_text()
fragment = (main / "net/endiq/launcher/fragments/MainMenuFragment.java").read_text()
bridge = (main / "com/endiq/turtlelauncher/feature/membership/JavaAnimatedCapeBridge.kt").read_text()

assert 'YOUTUBE_API_KEY' in settings
assert 'https://www.googleapis.com/auth/youtube.readonly' in verifier
assert 'CHANNEL_HANDLE = "@endiq-jar"' in verifier
assert 'mine", "true"' in verifier
assert 'youtubeCapePromoShownThisProcess' in fragment
assert 'verifyYouTubeCape' in fragment
assert 'frameCount = 60' in (main / "com/endiq/turtlelauncher/feature/membership/MembershipCapes.kt").read_text()
assert '0 until cape.frameCount' in bridge

archive = root / "TurtleLauncher/src/main/assets/bundled_capes.zip"
with zipfile.ZipFile(archive) as z:
    names = set(z.namelist())
    cape = ["yt_hollow_violet.png" if i == 0 else f"yt_hollow_violet_frame{i}.png" for i in range(60)]
    promo = [f"promo_yt_hollow_violet_{i:02d}.png" for i in range(60)]
    assert all(name in names for name in cape), "cape animation must contain exactly-addressable 60 frames"
    assert all(name in names for name in promo), "popup animation must contain all 60 frames"

badges = root / "TurtleLauncher/src/main/assets/badges.zip"
with zipfile.ZipFile(badges) as z:
    assert "yt_hollow_violet.png" in z.namelist()

print("YouTube subscriber cape: OAuth scope, popup, entitlement, badge, and 60+60 animation frames passed")
