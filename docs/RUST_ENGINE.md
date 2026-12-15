# Bundled Horizon Rust engine

TurtleLauncher bundles the Horizon Android Rust client in the application rather than building or launching a separate engine APK. The native engine library and its engine-data archive are packaged with the app; the native `HorizonActivity` starts the engine and stages account/session, game-directory, and graphics settings before native startup.

## Controls

The native host enables host-input mode and installs TurtleLauncher's `ControlLayout` using the launcher's global default control file, not a per-version override. TurtleLauncher key, mouse-button, and scroll controls route through `CallbackBridge` to the engine's `HorizonInput` JNI methods. Native menu taps use raw NativeActivity surface coordinates (rather than the Java renderer's resolution-ratio scaling); in-game touch gestures continue through TurtleLauncher's mouse processor. The engine's grab state is polled back into `CallbackBridge` so control visibility follows menu/game state. Outside the native host, the original LWJGL/Pojav input callbacks remain unchanged.

## Device support

The bundled `libhorizon_android.so` currently targets `arm64-v8a`. Other ABIs continue to use the regular JVM path and cannot launch the bundled Rust runtime. The engine-data archive is ABI-independent. The version editor exposes the Rust runtime separately from installed JVMs; legacy `horizon` and `starling` profile sentinels remain recognized.

## References and licensing

The host contract and engine setup follow the Android integration pattern used by [Cubiq-Launcher](https://github.com/VivxKumar07/Cubiq-Launcher), adapted to use TurtleLauncher's controls and account/session model. The bundled native engine and data archive are existing Horizon Android distribution artifacts; consult the repository's third-party notices and the upstream Horizon licensing terms before redistributing modified engine payloads.
