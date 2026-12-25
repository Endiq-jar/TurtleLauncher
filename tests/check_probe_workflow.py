#!/usr/bin/env python3
"""Keep the all-branches Android emulator probe from silently losing coverage."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
workflow = (root / ".github/workflows/probe.yml").read_text()
probe_script = (root / "tests/android_probe.sh").read_text()
workflow_required = (
    "  push:\n    branches: ['**']",
    "  pull_request:",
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
    "profile: pixel_7_pro",
    "script: bash tests/android_probe.sh",
)
for marker in workflow_required:
    assert marker in workflow, f"Android app workflow is missing: {marker}"

probe_required = (
    "adb install -r",
    "com.endiq.turtlelauncher.ui.activity.SplashActivity",
    'pidof "$APP_ID:launcher"',
    "No TurtleLauncher activity remained in the foreground",
    "FATAL EXCEPTION",
    "/tmp/android-probe-logcat.txt",
)
for marker in probe_required:
    assert marker in probe_script, f"Android startup probe is missing: {marker}"
print("Probe workflow runs on every branch push and unit-tests, installs, and launches the app on an emulator.")
