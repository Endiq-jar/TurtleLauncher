#!/usr/bin/env python3
"""Regression checks for persisted game-exit logs, crash AI input, and virtualized live logs."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
read = lambda p: (ROOT / p).read_text()

session_log = read("TurtleLauncher/src/main/java/com/endiq/turtlelauncher/feature/log/GameSessionLog.kt")
native_crash = read("TurtleLauncher/src/main/java/com/endiq/turtlelauncher/feature/log/NativeCrashCapture.kt")
jre = read("TurtleLauncher/src/main/java/net/endiq/launcher/utils/JREUtils.java")
error_activity = read("TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/activity/ErrorActivity.kt")
logger_view = read("TurtleLauncher/src/main/java/com/endiq/LoggerView.java")
logger_layout = read("TurtleLauncher/src/main/res/layout/view_logger.xml")

assert 'File(PathManager.DIR_GAME_HOME, "latestlog.txt")' in session_log
assert "fun appendExitSummary(exitCode: Int, diagnosis: String?)" in session_log
assert "GameSessionLog.appendExitSummary(exitCode, diagnosis)" in jre
assert "GameSessionLog.appendExitSummary(exitCode, null)" in jre
assert 'GameSessionLog.appendSection("Recovered native crash report", reportText)' in native_crash
assert 'appendLine("── Crash analysis ──")' in native_crash
assert "LatestLogResolver.resolveLastGameLogFile()" in error_activity
assert "GameLogcat.readSessionTail().ifBlank { GameLogcat.dumpNow() }" in error_activity
assert "aiAnalysisInFlight || aiAnalysisCompleted" in error_activity
assert "RecyclerView.Adapter" in logger_view
assert "MAX_DISPLAY_LINES" in logger_view
assert "binding.logView.scrollToPosition(lastPosition)" in logger_view
assert "<androidx.recyclerview.widget.RecyclerView" in logger_layout
assert "DefocusableScrollView" not in logger_layout

print("Game exit/crash logging, AI log resolution, and RecyclerView virtualization checks passed")
