#!/usr/bin/env python3
"""Guard runtime selection for JVM profiles and the bundled native engine."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher"
fragment = (java / "ui/fragment/VersionConfigFragment.kt").read_text()
model = (java / "feature/version/RuntimeOptions.kt").read_text()
dialog = (java / "ui/dialog/ChoicePickerDialog.kt").read_text()
launch_game = (java / "launch/LaunchGame.kt").read_text()

assert "val runtime = runtimes[index]" not in fragment
assert "RuntimeOptions(" in fragment and "MultiRTUtils.getRuntimes()" in fragment
assert "runtimeOptions.optionAt(index) ?: return@showChoiceDialog" in fragment
assert "config.setJavaDir(option.javaDir)" in fragment
assert "if (!option.isSelectable) return@showChoiceDialog" in fragment
assert "RuntimeOption.Kind.STARLING -> getString(R.string.starling_runtime)" in fragment
assert 'name="starling_runtime">RustEngine<' in (root / "TurtleLauncher/src/main/res/values/strings.xml").read_text()
assert 'const val STARLING_RUNTIME = "starling"' in model
assert 'add(RuntimeOption(RuntimeOption.Kind.STARLING, javaDir = RuntimeOption.STARLING_RUNTIME))' in model
assert "fun optionAt(index: Int): RuntimeOption?" in model
assert "options.getOrNull(index)" in model
assert "options.indexOfFirst" in model
assert 'saved.equals("rust", ignoreCase = true)' in model
assert "StarlingUtils.isStarlingVersion(version)" in launch_game

# The dialog owns its row snapshot and rejects stale/out-of-range callbacks.
assert "private val options: List<String> = options.toList()" in dialog
assert "index !in options.indices" in dialog
assert "isEnabled = enabled" in dialog and "isClickable = enabled" in dialog

print("Version config checks passed: JVM runtimes and the bundled Rust engine use safe picker rows")
