#!/usr/bin/env bash
# Opt-in end-to-end probe: install and launch Minecraft 26.4.1 on the disposable AVD.
set -euo pipefail

APP_ID="${1:-com.endiq.turtlelauncher.debug}"
OUTPUT_DIR="${2:-${GITHUB_WORKSPACE:-$PWD}/probe-screenshots}"
TARGET_VERSION="26.4.1"
RESULT="$OUTPUT_DIR/minecraft-26.4.1-result.txt"
APP_FILES="/sdcard/Android/data/$APP_ID/files"
GAME_HOME="$APP_FILES/.minecraft"
# MainActivity/Logger writes the rolling game-session log beside .minecraft, under app files.
GAME_LOG="$APP_FILES/latestlog.txt"
mkdir -p "$OUTPUT_DIR"
: > "$RESULT"

fail_probe() {
  local message="$1"
  printf 'FAILED: %s\n' "$message" | tee -a "$RESULT" >&2
  timeout 20s adb logcat -d -v threadtime > /tmp/android-probe-logcat.txt 2>&1 || true
  if adb shell test -f "$GAME_LOG" >/dev/null 2>&1; then
    adb shell tail -n 250 "$GAME_LOG" > "$OUTPUT_DIR/minecraft-26.4.1-log-tail.txt" 2>&1 || true
    tail -n 35 "$OUTPUT_DIR/minecraft-26.4.1-log-tail.txt" >&2 || true
  fi
  local result_details
  result_details="$(tail -n 8 "$RESULT" 2>/dev/null | tr '\r\n' '  ' | cut -c1-1600)"
  printf '::error title=Minecraft 26.4.1 probe failed::%s; recent probe output: %s\n' "$message" "$result_details" >&2
  exit 1
}

adb logcat -c
START="$(adb shell am start -W -n "$APP_ID/com.endiq.turtlelauncher.probe.MinecraftLatestProbeActivity" 2>&1)"
printf '%s\n' "$START" | tee -a "$RESULT"
grep -q 'Status: ok' <<< "$START" || fail_probe "could not start the debug Minecraft 26.4.1 probe activity"

# A clean x86_64 emulator may need a long first-run asset/library download. Allow up to
# 150 minutes for manifest lookup and install; MainActivity then launches these files as-is.
launch_requested=false
for ((second = 0; second < 9000; second += 5)); do
  PROBE_LOG="$(adb logcat -d -s MinecraftLatestProbe:I MinecraftLatestProbe:E 2>/dev/null || true)"
  if grep -q "PROBE_MC_FAILED=$TARGET_VERSION" <<< "$PROBE_LOG"; then
    printf '%s\n' "$PROBE_LOG" | tail -n 120 >> "$RESULT"
    PROBE_DETAILS="$(printf '%s\n' "$PROBE_LOG" | tail -n 20 | tr '\r\n' '  ' | cut -c1-1600)"
    fail_probe "Minecraft 26.4.1 install/setup failed: $PROBE_DETAILS"
  fi
  if grep -q "PROBE_MC_LAUNCH_REQUESTED=$TARGET_VERSION" <<< "$PROBE_LOG"; then
    launch_requested=true
    printf '%s\n' "$PROBE_LOG" | grep 'PROBE_MC_' | tail -n 6 >> "$RESULT"
    break
  fi
  if (( second % 120 == 0 )); then
    # No version ID is normal while the activity waits for the manifest; grep's no-match
    # status must not trip this script's `set -e -o pipefail` before the download begins.
    version_id="$( (grep -o 'PROBE_MC_VERSION=[^[:space:]]*' <<< "$PROBE_LOG" || true) | tail -n 1 | cut -d= -f2)"
    install_state=""
    if [[ -n "$version_id" && "$version_id" != "$TARGET_VERSION" ]]; then
      fail_probe "probe requested unexpected Minecraft version $version_id"
    fi
    if [[ -n "$version_id" ]]; then
      install_state="$(adb shell "du -sk '$GAME_HOME/versions/$version_id' '$GAME_HOME/assets' 2>/dev/null" | tr '\r\n' '  ' || true)"
    fi
    printf 'Still waiting for Minecraft 26.4.1 download/setup (%ss); %s\n' "$second" "$install_state" | tee -a "$RESULT"
  fi
  sleep 5
done
$launch_requested || fail_probe "Minecraft 26.4.1 did not reach the launch request within 150 minutes"

# The game log marker is emitted only after Minecraft gets past SDL initialization, creates its
# renderer, and begins loading vanilla resources. Allow up to one hour for Java/runtime provisioning.
ready=false
for ((second = 0; second < 3600; second += 5)); do
  if adb shell test -f "$GAME_LOG" >/dev/null 2>&1; then
    adb shell tail -n 700 "$GAME_LOG" > "$OUTPUT_DIR/minecraft-26.4.1-log-tail.txt" 2>/dev/null || true
    if grep -q 'SDL.*App version:' "$OUTPUT_DIR/minecraft-26.4.1-log-tail.txt" \
      && grep -q 'Backend library: LWJGL' "$OUTPUT_DIR/minecraft-26.4.1-log-tail.txt" \
      && grep -q 'Reloading ResourceManager' "$OUTPUT_DIR/minecraft-26.4.1-log-tail.txt"; then
      ready=true
      break
    fi
  fi
  if ! adb shell pidof "$APP_ID:launcher" >/dev/null 2>&1; then
    fail_probe "launcher/game process exited before Minecraft finished SDL and resource startup"
  fi
  if (( second % 60 == 0 )); then
    printf 'Waiting for Minecraft SDL/resource startup (%ss).\n' "$second" >> "$RESULT"
  fi
  sleep 5
done
$ready || fail_probe "Minecraft never reached SDL + renderer + vanilla resource reload"

# Keep the session alive beyond the startup marker to catch late native SDL/JVM aborts.
sleep 45
if ! adb shell pidof "$APP_ID:launcher" >/dev/null 2>&1; then
  fail_probe "Minecraft process died shortly after resource reload"
fi
CRASHES="$(adb logcat -d -b crash -v brief | grep -E 'FATAL EXCEPTION|Fatal signal|SIGSEGV|SIGABRT' || true)"
if [[ -n "$CRASHES" ]]; then
  printf '%s\n' "$CRASHES" >> "$RESULT"
  fail_probe "Android recorded a fatal Java/native crash during the Minecraft smoke test"
fi
printf 'PASSED: Minecraft 26.4.1 reached SDL, LWJGL renderer startup, and vanilla resource reload; process survived 45 seconds.\n' | tee -a "$RESULT"
