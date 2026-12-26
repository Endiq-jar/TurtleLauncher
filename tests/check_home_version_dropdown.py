#!/usr/bin/env python3
"""Guard the home-screen Minecraft version picker against regressing to a separate screen."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
main_menu = (root / "TurtleLauncher/src/main/java/net/endiq/launcher/fragments/MainMenuFragment.java").read_text()
picker = (root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/subassembly/version/HomeVersionDropdown.kt").read_text()
popup = (root / "TurtleLauncher/src/main/res/layout/popup_home_version_dropdown.xml").read_text()
item = (root / "TurtleLauncher/src/main/res/layout/item_home_version.xml").read_text()
selector = (root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/fragment/VersionSelectorFragment.kt").read_text()

assert 'refreshAndThen("HomeVersionDropdown:open"' in main_menu
assert "new HomeVersionDropdown(this, this::refreshCurrentVersion).show(binding.version)" in main_menu
assert "fun refreshAndThen" in (root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/feature/version/VersionsManager.kt").read_text()
assert "installedVersionsScroll.isNestedScrollingEnabled = false" in picker
assert "setIsClippedToScreen(true)" in picker
assert "ScrollView" in popup and "installed_versions_scroll" in popup
assert "VersionsListFragment.class" not in main_menu
assert "VersionsManager.getVersions().filter { it.isValid() }" in picker
assert "VersionsManager.saveCurrentVersion(version.getVersionName())" in picker
assert "onVersionSelected: Runnable" in picker and "onVersionSelected.run()" in picker
assert "VersionSelectorFragment::class.java" in picker
assert "@+id/install_new_version" in popup
assert "@+id/installed_versions" in popup
assert "@+id/current_version_mark" in item
assert 'const val TAG: String = "VersionSelectorFragment"' in selector
print("Home version picker offers install, installed versions, and current-version selection without opening the versions list.")
