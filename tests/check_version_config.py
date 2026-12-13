#!/usr/bin/env python3
"""Guard Java runtime selection and fallback of legacy native-engine settings.

The picker has Auto select plus installed JVMs. Removed Horizon/Starling sentinel values
must resolve to Auto so existing profiles continue through the launcher's Java path.
"""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher"
fragment = (java / "ui/fragment/VersionConfigFragment.kt").read_text()
model = (java / "feature/version/RuntimeOptions.kt").read_text()
dialog = (java / "ui/dialog/ChoicePickerDialog.kt").read_text()

assert "val runtime = runtimes[index]" not in fragment, "never index the raw JVM list with a dialog row"
assert "RuntimeOptions(" in fragment and "MultiRTUtils.getRuntimes()" in fragment
assert "runtimeOptions.optionAt(index) ?: return@showChoiceDialog" in fragment
assert "config.setJavaDir(option.javaDir)" in fragment
assert "if (!option.isSelectable) return@showChoiceDialog" in fragment

assert "fun optionAt(index: Int): RuntimeOption?" in model
assert "options.getOrNull(index)" in model
assert "return autoIndex" in model, "missing and retired runtime sentinels must fall back to Auto select"
assert "RuntimeOption.Kind.RUST" in model
assert "RUST_RUNTIME_VALUE = \"rust\"" in model
assert "includeRustRuntime" in model
assert "options.indexOfFirst" in model
assert 'currentVersion.getVersionName() == "26.3"' in fragment
assert "includeRustRuntime = isMinecraft263" in fragment
assert "RuntimeOption.Kind.RUST -> getString(R.string.rust_runtime)" in fragment
strings = (root / "TurtleLauncher/src/main/res/values/strings.xml").read_text()
assert 'name="rust_runtime">Rust Runtime<' in strings

launcher_activity = (root / "TurtleLauncher/src/main/java/net/endiq/launcher/LauncherActivity.java").read_text()
assert "TurtleRustEngineLauncher.launchIfSelected(" in launcher_activity
assert "version.getVersionConfig().getJavaDir()" in launcher_activity
version = (java / "feature/version/Version.kt").read_text()
assert "configured == RuntimeOption.RUST_RUNTIME_VALUE" in version
assert 'configured.equals("starling", ignoreCase = true)' in version
assert 'configured.equals("horizon", ignoreCase = true)' in version

launch_game = (java / "launch/LaunchGame.kt").read_text()
assert "StarlingUtils" not in launch_game, "game versions must launch through the JVM/component path"
assert "isStarlingVersion" not in launch_game
compat_tests = (root / "TurtleLauncher/src/test/java/com/endiq/turtlelauncher/launch/LegacyMinecraftCompatTest.kt").read_text()
for version in ("26.3", "26.2", "1.21.11", "1.21.4", "1.21.1", "1.9", "1.8", "1.8.9"):
    assert f'"{version}"' in compat_tests, f"missing Java-runtime coverage for Minecraft {version}"

# The dialog owns its row snapshot and rejects stale/out-of-range callbacks.
assert "private val options: List<String> = options.toList()" in dialog
assert "index !in options.indices" in dialog
assert "isEnabled = enabled" in dialog and "isClickable = enabled" in dialog

print("Version config checks passed: runtime rows use one safe, immutable selection model")
