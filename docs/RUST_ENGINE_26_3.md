# Minecraft 26.3 native engine integration

TurtleLauncher routes supported Minecraft 26.3 launches through its native Rust engine integration. The build uses a pinned Android implementation as a source dependency. Its package names, native-library name, and engine-data archive are still upstream compatibility identifiers; changing them requires a coordinated fork of the Java and Rust interfaces, not a launcher-only rename.

Pinned source revision: `a7e7101547ba5aa778ce791e3ac004584bc7759e` (LGPL-3.0), from `MocLG/horizon-android`.

**Packaging caveat:** the current upstream build creates `assets/horizon.zip`, which includes selected upstream source and notice files, plus its Java runtime archive. This does not meet the requirement to exclude reference-project sources/assets from the APK. Do not treat the integration as release-ready until that payload is replaced with a TurtleLauncher-owned, runtime-compatible build output.

## Build

Initialize the build dependency once:

```sh
git submodule update --init --depth 1 third_party/rust-engine
```

The release APK build invokes `tools/build_rust_engine.sh` automatically. It builds and stages the native client/runtime inputs but skips the upstream project's standalone APK task; TurtleLauncher packages the staged inputs in its own APK. It needs Android SDK, NDK 27.2.12479018, Rust/Cargo, the `aarch64-linux-android` target, `xz`, `zip`, Python 3, and network access for pinned dependencies.

## Runtime selection

Minecraft `26.3` starts the native engine only on Android API 29+, 64-bit `arm64-v8a` devices with Vulkan 1.1 and the packaged engine library. Other devices use TurtleLauncher's regular JVM path. The engine is launched as a separate Android activity/process so its Vulkan/native runtime does not share the JVM launch process.
