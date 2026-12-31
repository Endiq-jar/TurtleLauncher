#!/usr/bin/env python3
"""Guard the website-only 9Minecraft source entry and safe browser handoff."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "TurtleLauncher/src/main"
platforms = (MAIN / "java/com/endiq/turtlelauncher/feature/download/enums/Platform.kt").read_text()
fragment = (MAIN / "java/com/endiq/turtlelauncher/ui/fragment/download/resource/AbstractResourceDownloadFragment.kt").read_text()
helper = (MAIN / "java/com/endiq/turtlelauncher/feature/download/platform/nineminecraft/NineMinecraftWebsiteHelper.kt").read_text()
info_adapter = (MAIN / "java/com/endiq/turtlelauncher/feature/download/InfoAdapter.kt").read_text()

assert platforms.index('MODRINTH("Modrinth"') < platforms.index('CURSEFORGE("CurseForge"')
assert platforms.index('CURSEFORGE("CurseForge"') < platforms.index('GITHUB("GitHub"')
assert platforms.index('GITHUB("GitHub"') < platforms.index('HORIZON("Horizon')
assert platforms.index('HORIZON("Horizon') < platforms.index('NINE_MINECRAFT("9Minecraft"')
assert 'const val NINE_MINECRAFT_URL = "https://www.9minecraft.net/"' in helper
assert "if (it == Platform.NINE_MINECRAFT)" in fragment
assert "ZHTools.openLink(requireContext(), NineMinecraftWebsiteHelper.NINE_MINECRAFT_URL)" in fragment
assert "Platform.NINE_MINECRAFT -> ContextCompat.getDrawable(mContext, R.drawable.ic_minecraft)" in info_adapter
assert "websiteOnly()" in helper and "website source" in helper
print("9Minecraft is listed as the fifth source and safely opens as a website handoff.")
