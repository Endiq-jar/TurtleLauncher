#!/usr/bin/env python3
"""Guard the version-editor runtime picker against display/raw-list index crashes.

Crash: IndexOutOfBoundsException at VersionConfigFragment.loadValues(...:391).
The dialog displayed Auto select + installed JVMs + Horizon, but its callback indexed
MultiRTUtils.getRuntimes() with that display index. The lists are not interchangeable.
"""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher"
fragment = (java / "ui/fragment/VersionConfigFragment.kt").read_text()
model = (java / "feature/version/RuntimeOptions.kt").read_text()
dialog = (java / "ui/dialog/ChoicePickerDialog.kt").read_text()

assert "val runtime = runtimes[index]" not in fragment, "never index the raw JVM list with a dialog row"
assert "RuntimeOptions(MultiRTUtils.getRuntimes(), Tools.LAUNCHERPROFILES_RTPREFIX)" in fragment
assert "runtimeOptions.optionAt(index) ?: return@showChoiceDialog" in fragment
assert "config.setJavaDir(option.javaDir)" in fragment
assert "if (!option.isSelectable) return@showChoiceDialog" in fragment

assert "fun optionAt(index: Int): RuntimeOption?" in model
assert "options.getOrNull(index)" in model
assert "return autoIndex" in model, "missing saved runtimes must fall back to Auto select"
assert 'RuntimeOption.Kind.STARLING, javaDir = RuntimeOption.STARLING_RUNTIME' in model
assert "options.indexOfFirst" in model

# The dialog owns its row snapshot and rejects stale/out-of-range callbacks.
assert "private val options: List<String> = options.toList()" in dialog
assert "index !in options.indices" in dialog
assert "isEnabled = enabled" in dialog and "isClickable = enabled" in dialog

print("Version config checks passed: runtime rows use one safe, immutable selection model")
