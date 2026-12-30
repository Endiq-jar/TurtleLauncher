#!/usr/bin/env bash
# Executed as one bash script by android-emulator-runner; its inline script input is
# split into individual /bin/sh commands and cannot safely contain shell control flow.
set -euo pipefail

APP_ID=com.endiq.turtlelauncher.debug
SCREENSHOT_DIR="${GITHUB_WORKSPACE:-$PWD}/probe-screenshots"
mkdir -p "$SCREENSHOT_DIR"
APK="$(find TurtleLauncher/build/outputs/apk/debug -maxdepth 2 -type f -name '*.apk' -print -quit)"
if [[ -z "$APK" ]]; then
  echo "No debug APK was produced for the x86_64 emulator." >&2
  exit 1
fi

# Preserve full emulator diagnostics before android-emulator-runner tears the AVD down.
trap 'if [[ $? -ne 0 ]]; then timeout 20s adb logcat -d -v threadtime > /tmp/android-probe-logcat.txt 2>&1 || true; fi' EXIT

adb install -r "$APK"
# A pristine AVD may not have created the app-scoped external-files directory yet. Creating this
# empty directory is safe on the disposable emulator and lets SplashActivity pass its mount check.
adb shell mkdir -p "/sdcard/Android/data/$APP_ID/files"
# The launcher requests Android 13+ notification permission during home startup. Grant it on the
# disposable emulator first so the system permission sheet does not block screenshot navigation.
adb shell pm grant "$APP_ID" android.permission.POST_NOTIFICATIONS || true
# Mark the one-time Android immersive-mode education as acknowledged so it cannot cover Home.
adb shell settings put secure immersive_mode_confirmations confirmed || true
# The hosted Pixel 7 Pro profile boots at 3120x1440. SwiftShader plus Pixel Launcher at
# that size regularly produces system ANRs during long UI traversal. This disposable AVD can
# use a smaller landscape display without changing the app or its navigation coverage.
adb shell wm size 1600x900 || true
adb shell wm density 200 || true
adb logcat -c
adb shell am force-stop "$APP_ID" || true
START_RESULT="$(adb shell am start -W -n "$APP_ID/com.endiq.turtlelauncher.ui.activity.SplashActivity" 2>&1)"
printf '%s\n' "$START_RESULT"
if ! grep -q 'Status: ok' <<< "$START_RESULT"; then
  echo "Android did not report a successful activity launch." >&2
  exit 1
fi

# Let first-run setup finish. SplashActivity unpacks bundled runtime files asynchronously before
# launching LauncherActivity, so package foreground alone does not mean sidebar navigation exists.
sleep 15
if ! adb shell pidof "$APP_ID:launcher" >/dev/null; then
  echo "Launcher process exited before the startup probe completed." >&2
  adb logcat -d -b crash -v brief | tail -200
  exit 1
fi

FOREGROUND_ACTIVITY="$(adb shell dumpsys activity activities \
  | grep -E 'mResumedActivity|topResumedActivity' \
  | grep -F "$APP_ID" || true)"
if [[ -z "$FOREGROUND_ACTIVITY" ]]; then
  echo "No TurtleLauncher activity remained in the foreground after startup." >&2
  adb logcat -d -b crash -v brief | tail -200
  exit 1
fi
printf '%s\n' "$FOREGROUND_ACTIVITY"

# Capture all reachable primary sidebar destinations and settings sub-pages. This deliberately
# avoids external Help, credential-dependent account flows, and destructive import/launch actions.
SCREEN_CAPTURE_STATUS=0
python3 tests/capture_ui_screens.py "$SCREENSHOT_DIR" "$APP_ID" || SCREEN_CAPTURE_STATUS=$?

CRASH_LOG="$(adb logcat -d -b crash -v brief || true)"
if grep -E -A12 'FATAL EXCEPTION|Fatal signal' <<< "$CRASH_LOG" | grep -F "$APP_ID"; then
  echo "A fatal app crash was recorded during the Android probe." >&2
  printf '%s\n' "$CRASH_LOG" | tail -200
  exit 1
fi

if ! adb shell pidof "$APP_ID:launcher" >/dev/null; then
  echo "Launcher process exited during screenshot navigation." >&2
  exit 1
fi
if [[ "$SCREEN_CAPTURE_STATUS" -ne 0 ]]; then
  echo "Screenshot navigation failed with status $SCREEN_CAPTURE_STATUS; see the navigation-result artifact." >&2
  if [[ -s "$SCREENSHOT_DIR/navigation-result.txt" ]]; then
    FAILURE_DETAILS="$(tail -n 10 "$SCREENSHOT_DIR/navigation-result.txt" | tr '\n' ' ')"
    printf '%s\n' "$FAILURE_DETAILS" >&2
    echo "::error title=Screenshot navigation details::$FAILURE_DETAILS"
  fi
  exit "$SCREEN_CAPTURE_STATUS"
fi

if [[ "${RUN_MINECRAFT_LATEST_PROBE:-false}" == "true" ]]; then
  bash tests/android_probe_minecraft_latest.sh "$APP_ID" "$SCREENSHOT_DIR"
  echo "Android emulator probe passed: launcher UI and latest Minecraft release startup succeeded."
else
  echo "Android emulator probe passed: launcher startup and UI screenshot navigation succeeded; latest Minecraft launch was not requested."
fi
