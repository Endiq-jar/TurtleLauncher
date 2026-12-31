#!/usr/bin/env python3
"""Keep the all-branches Android emulator probe from silently losing coverage."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
workflow = (root / ".github/workflows/probe.yml").read_text()
probe_script = (root / "tests/android_probe.sh").read_text()
screenshot_script = (root / "tests/capture_ui_screens.py").read_text()
screenshot_docs = (root / "tests/ANDROID_PROBE_SCREENSHOTS.md").read_text()
workflow_required = (
    "  push:\n    branches: ['**']",
    "  pull_request:",
    "test_minecraft_2641:",
    "github.event.inputs.test_minecraft_2641 == 'true'",
    "github.event_name == 'push' || (github.event_name == 'workflow_dispatch'",
    "default: true",
    "Minecraft Java Edition 26.4.1",
    '--sdk_root="$SDK_ROOT" --install',
    "platforms;android-35",
    "Remove Termux-only AAPT2 override",
    "android.aapt2FromMavenOverride/d",
    "org.gradle.jvmargs=-Xmx4g",
    "testDebugUnitTest",
    "assembleDebug",
    "Enable KVM for Android emulator",
    'OPTIONS+="static_node=kvm"',
    "reactivecircus/android-emulator-runner@v2",
    "timeout-minutes: 270",
    "profile: pixel_2",
    "Report emulator probe trace on failure",
    "android-probe-console.log",
    "script: bash tests/android_probe.sh",
    "Upload launcher screenshots",
    "name: android-probe-screenshots",
    "path: probe-screenshots/",
    "if: always()",
    '>> /tmp/android-probe-logcat.txt 2>&1',
    'elif [ ! -s /tmp/android-probe-logcat.txt ]; then',
)
for marker in workflow_required:
    assert marker in workflow, f"Android app workflow is missing: {marker}"

probe_required = (
    "adb install -r",
    'android.permission.POST_NOTIFICATIONS',
    'settings put secure immersive_mode_confirmations confirmed',
    'android-probe-console.log',
    'tee -a "$SCREENSHOT_DIR/android-probe-console.log"',
    'mkdir -p "/sdcard/Android/data/$APP_ID/files"',
    'navigation-result.txt',
    '::error title=Screenshot navigation details::',
    "com.endiq.turtlelauncher.ui.activity.SplashActivity",
    'pidof "$APP_ID:launcher"',
    "FATAL EXCEPTION",
    "/tmp/android-probe-logcat.txt",
    "capture_ui_screens.py",
    '"$SCREENSHOT_DIR"',
    'RUN_MINECRAFT_2641_PROBE:-false',
    'tests/android_probe_minecraft_2641.sh',
)
for marker in probe_required:
    assert marker in probe_script, f"Android startup probe is missing: {marker}"
assert probe_script.index("capture_ui_screens.py") < probe_script.index('CRASH_LOG="$(adb logcat')
assert "SCREEN_CAPTURE_STATUS" in probe_script

screenshot_screens = (
    "sidebar_home_button", "sidebar_downloads_button",
    "sidebar_library_button", "sidebar_friends_button", "sidebar_tools_button",
    "sidebar_settings_button", "sidebar_about_button", "launcher_settings_row",
    "account_settings_row", "shizuku_settings_row", "discord_settings_row",
    "video_settings_row", "game_settings_row", "java_settings_row", "hud_settings_row",
    "controls_settings_row", "mouse_keyboard_settings_row", "optimization_settings_row",
    "phone_settings_row", "accessibility_settings_row", "recording_settings_row",
    "emotes_settings_row", "experimental_settings_row", "about_settings_row",
)
for screen in screenshot_screens:
    assert screen in screenshot_script, f"Screenshot coverage is missing: {screen}"
for marker in ("wait_for_launcher()", "MissingStorageActivity", "LauncherActivity did not reach the foreground after safe startup fallback", "dismiss_immersive_cling()", 'find_node("ok")', "got it", "def recover_system_anr()", 'find_node("aerr_wait")', 'find_node("aerr_close")', "com.google.android.googlesdksetup", "com.google.android.apps.nexuslauncher", '"force-stop"', "am", "start", "APP_ID", "home-version-dropdown", 'tap_resource("version"', "struct.unpack", "screencap", "timeout=20", "def search_settings_card(", '"settings-emotes": "Emotes"', 'tap_resource(resource_id, scroll_x=.99)', '"settings-experimental": "Advanced Settings"', '"settings-about": "About"', "clear_settings_search()"):
    assert marker in screenshot_script, f"Screenshot preflight is missing: {marker}"
tap_resource = screenshot_script.split("def tap_resource(", 1)[1].split("\ndef ", 1)[0]
assert "width, height = screen_size()" in tap_resource, "Tap coordinates must follow live display rotation"
assert "WIDTH" not in tap_resource and "HEIGHT" not in tap_resource, "Tap/swipe coordinates cannot use stale display dimensions"
assert "attempt dimensions/bounds={attempts}" in tap_resource, "Failed taps must report display and node geometry"
assert "-?\\d+" in screenshot_script, "Hierarchy bounds must support negative coordinates"
find_node = screenshot_script.split("def find_node(", 1)[1].split("\ndef ", 1)[0]
assert 'full_id.endswith(f":id/{resource_id}")' in find_node, "Resource matching must account for Android's package:id/name syntax"
assert "first_match" in find_node and "bounds[2] > bounds[0]" in find_node, "Duplicate IDs must prefer a non-empty UI hit target"
main_screenshot_flow = screenshot_script.split("def main() -> None:", 1)[1]
assert main_screenshot_flow.index('capture("home")') < main_screenshot_flow.index("capture_sidebar_pages()")
for excluded_flow in ("sidebar_help_button", "sidebar_run_jar_button", "sidebar_import_modpack_button", "sidebar_share_logs_button"):
    assert excluded_flow not in screenshot_script, f"Unsafe external/action flow was added to screenshot navigation: {excluded_flow}"
assert "external/action flows" in screenshot_docs
assert "run_latest_minecraft.py" not in probe_script
minecraft_script = (root / "tests/android_probe_minecraft_2641.sh").read_text()
minecraft_activity = (root / "TurtleLauncher/src/debug/java/com/endiq/turtlelauncher/probe/MinecraftLatestProbeActivity.java").read_text()
minecraft_manifest = (root / "TurtleLauncher/src/debug/AndroidManifest.xml").read_text()
assert "MinecraftLatestProbeActivity" in minecraft_manifest, "Minecraft 26.4.1 probe activity is not registered in the debug manifest"
for marker in (
    'AsyncMinecraftDownloader.getListedVersion(TARGET_VERSION)', 'TARGET_VERSION = "26.4.1"',
    "MinecraftDownloader", "MainActivity.INTENT_VERSION", "PROBE_MC_LAUNCH_REQUESTED=",
    'PROBE_MC_VERSION=', 'PROBE_MC_FAILED=', '"PROBE_MC_LAUNCH_REQUESTED=$TARGET_VERSION"',
    "runOnUiThread", "SDL.*App version:", "Backend library: LWJGL", "Reloading ResourceManager",
    'GAME_LOG="$APP_FILES/latestlog.txt"', "|| true) | tail -n 1", "sleep 45",
):
    assert marker in minecraft_script + minecraft_activity, f"Minecraft 26.4.1 launch probe is missing: {marker}"
assert "Minecraft 26.4.1 launch was not requested" in probe_script
assert "minecraft-26.4.1-result.txt" in minecraft_script
assert "26.4.1" in screenshot_docs and "Every push runs a slower end-to-end Minecraft launch check" in screenshot_docs
print("Probe workflow captures launcher UI and runs Minecraft 26.4.1 on pushes.")
