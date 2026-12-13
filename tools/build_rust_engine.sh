#!/usr/bin/env bash
# Build the pinned native Rust client as a build-time input for TurtleLauncher.
# The upstream checkout is a submodule; its source tree is never copied into the APK.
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

# The upstream checkout omits its binary Gradle wrapper JAR. Its build script invokes
# ./gradlew after compiling the native client, so fail early if we cannot supply that JAR.
launcher_root="$(cd "$(dirname "$0")/.." && pwd)"
upstream_wrapper="$repo/android/gradle/wrapper/gradle-wrapper.jar"
launcher_wrapper="$launcher_root/TurtleLauncher/gradle/wrapper/gradle-wrapper.jar"
if [[ ! -s "$upstream_wrapper" ]]; then
  if [[ -s "$launcher_wrapper" ]]; then
    mkdir -p "$(dirname "$upstream_wrapper")"
    cp "$launcher_wrapper" "$upstream_wrapper"
  else
    echo "Gradle wrapper JAR is missing from both the launcher and Rust engine checkout." >&2
    exit 4
  fi
fi

bash "$repo/android/build.sh"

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
