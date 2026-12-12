# Minecraft 26.3 native engine integration

TurtleLauncher uses the pinned `MocLG/horizon-android` source as a build-time Git submodule for Minecraft 26.3. The full upstream repository is not copied into the launcher source tree or APK. The release build compiles the native engine and stages the upstream engine data/runtime needed by its Android activity.

Pinned source revision: `a7e7101547ba5aa778ce791e3ac004584bc7759e` (LGPL-3.0).

## Build

Initialize the source dependency once:

```sh
git submodule update --init --depth 1 third_party/horizon-android
```

The release APK build then invokes `tools/build_horizon_android.sh` automatically. It needs JDK 17+, Android SDK, NDK 27.2.12479018, Rust/Cargo, the `aarch64-linux-android` target, and network access for the upstream build's pinned dependencies.

## Runtime selection

Minecraft `26.3` starts the native engine only on Android API 29+, 64-bit `arm64-v8a` devices with Vulkan 1.1 and the packaged engine library. Other devices use TurtleLauncher's regular JVM path. The engine is launched as a separate Android activity/process so its Vulkan/native runtime does not share the JVM launch process.
