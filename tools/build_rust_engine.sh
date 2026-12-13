#!/usr/bin/env bash
# Build the pinned native Rust client as a build-time input for TurtleLauncher.
# The upstream checkout is a build dependency; its native outputs and selected data files are staged by its script.
set -euo pipefail

repo="${1:-$(cd "$(dirname "$0")/.." && pwd)/third_party/rust-engine}"
if [[ ! -d "$repo" ]]; then
  echo "Rust engine source is missing. Run: git submodule update --init --depth 1 third_party/rust-engine" >&2
  exit 2
fi
repo="$(cd "$repo" && pwd)"

if [[ ! -f "$repo/android/build.sh" || ! -f "$repo/crates/horizon-client/Cargo.toml" ]]; then
  echo "Rust engine source is incomplete at $repo" >&2
  exit 2
fi

# These variables are translated to the upstream build interface. Its JNI and data filenames
# remain upstream ABI details consumed by its NativeActivity and bootstrap code.
export HORIZON_ANDROID_PROFILE="${RUST_ENGINE_PROFILE:-android}"
export HORIZON_ANDROID_JOBS="${RUST_ENGINE_JOBS:-2}"
export HORIZON_ANDROID_TEST=0

# Build only the native/runtime staging outputs. The upstream script's final step builds a
# standalone APK we do not ship; it redundantly resolves a second Android Gradle project and
# has been failing on Maven Central rate limits. Keep its staging logic and omit that APK step.
stage_builder="$(mktemp "$repo/android/.build-rust-engine-stage.XXXXXX.sh")"
trap 'rm -f "$stage_builder"' EXIT
awk '/^echo "== The APK"/ { exit } { print }' "$repo/android/build.sh" > "$stage_builder"
chmod +x "$stage_builder"
bash "$stage_builder"

stage="$repo/android/build/stage"
for required in \
  "$stage/jniLibs/arm64-v8a/libhorizon.so" \
  "$stage/assets/horizon.zip"; do
  if [[ ! -s "$required" ]]; then
    echo "Rust engine build did not produce required input: $required" >&2
    exit 3
  fi
done

echo "Rust 26.3 engine staged at $stage"
