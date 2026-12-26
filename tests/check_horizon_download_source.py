#!/usr/bin/env python3
"""The Horizon catalog is a Rust-only website handoff, never a Java package installer."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher"
platform = (MAIN / "feature/download/enums/Platform.kt").read_text()
fragment = (MAIN / "ui/fragment/download/resource/AbstractResourceDownloadFragment.kt").read_text()
helper = (MAIN / "feature/download/platform/horizon/HorizonWebsiteHelper.kt").read_text()
platform_flat = " ".join(platform.split())
helper_flat = " ".join(helper.split())

assert 'HORIZON("Horizon (Rust Edition)", HorizonWebsiteHelper())' in platform
assert "StarlingUtils.isStarlingVersion(VersionsManager.getCurrentVersion())" in fragment
assert "it != Platform.HORIZON || isRustEdition" in fragment
assert "if (it == Platform.HORIZON)" in fragment
assert "ZHTools.openLink(requireContext(), HorizonWebsiteHelper.HORIZON_MODS_URL)" in fragment
assert 'const val HORIZON_MODS_URL = "https://playhorizon.dev/mods"' in helper
assert "signed Horizon packages" in platform_flat and "Java mod installers" in platform_flat
assert "website-only destination" in helper_flat and "signed" in helper_flat and ".hpack" in helper_flat
# The Horizon entry must return before the generic source switch starts a Java catalog search.
horizon_choice = fragment.index("if (it == Platform.HORIZON)")
assert fragment.index("return@setSpinnerListener", horizon_choice) < fragment.index("mCurrentPlatform = it", horizon_choice)
print("Horizon is a Rust-version-only catalog handoff and cannot reach the Java package installer.")
