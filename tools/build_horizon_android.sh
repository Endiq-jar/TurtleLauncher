#!/usr/bin/env bash
# Build the pinned, LGPL-3.0 Horizon Android engine as a build-time input for TurtleLauncher.
# The upstream source stays in a git submodule; only its native libraries and runtime data are
# staged into the APK. The upstream build also produces its own APK as a side effect.
set -euo pipefail

repo="${1:-$(cd "$(dirname "$0")/.." && pwd)/third_party/horizon-android}"
if [[ ! -d "$repo" ]]; then
  echo "Horizon Android source is missing. Run: git submodule update --init --depth 1 third_party/horizon-android" >&2
  exit 2
fi
repo="$(cd "$repo" && pwd)"

if [[ ! -f "$repo/android/build.sh" || ! -f "$repo/crates/horizon-client/Cargo.toml" ]]; then
  echo "Horizon Android source is missing. Run: git submodule update --init --depth 1 third_party/horizon-android" >&2
  exit 2
fi

# This is a native client build, not an Android-hosted JVM launch. The APK stage is shared with
# the upstream android/build.sh so its pinned source/license bundle and JNI libraries stay in sync.
export HORIZON_ANDROID_PROFILE="${HORIZON_ANDROID_PROFILE:-android}"
export HORIZON_ANDROID_JOBS="${HORIZON_ANDROID_JOBS:-2}"
export HORIZON_ANDROID_TEST=0

bash "$repo/android/build.sh"

stage="$repo/android/build/stage"
for required in \
  "$stage/jniLibs/arm64-v8a/libhorizon.so" \
  "$stage/assets/horizon.zip"; do
  if [[ ! -s "$required" ]]; then
    echo "Horizon Android build did not produce required engine input: $required" >&2
    exit 3
  fi
done

echo "Horizon Android 26.3 engine staged at $stage"
