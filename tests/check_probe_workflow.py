#!/usr/bin/env python3
"""Keep the all-branches Android emulator probe from silently losing coverage."""
from pathlib import Path

workflow = (Path(__file__).resolve().parents[1] / ".github/workflows/probe.yml").read_text()
required = (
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
    "adb install -r",
    "SplashActivity",
    "No TurtleLauncher activity remained in the foreground",
    "pidof",
    "FATAL EXCEPTION",
)
for marker in required:
    assert marker in workflow, f"Android app probe is missing: {marker}"
print("Probe workflow runs on every branch push and unit-tests, installs, and launches the app on an emulator.")
