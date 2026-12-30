# Bundled Horizon Rust engine

TurtleLauncher bundles the Horizon Android Rust client in the application rather than building or launching a separate engine APK. The native engine library and its engine-data archive are packaged with the app; the native `HorizonActivity` starts the engine and stages account/session data and the selected game directory before native startup. RustEngine keeps control of its own graphics backend instead of inheriting a Java-runtime renderer choice.

## Controls

The native host enables host-input mode and installs TurtleLauncher's `ControlLayout` using the launcher's global default control file, not a per-version override; a missing or invalid file falls back to bundled `assets/default.json`. The bundled default now uses TurtleLauncher's virtual joystick for WASD movement, alongside its existing jump, break/place, hotbar, inventory, keyboard, and mouse controls. Existing customized control files continue to be used as-is. Configured touch controls remain visible in Rust host mode because the native engine does not reliably report cursor-grab changes on Android; the native grab state is still used to route background touch gestures between menu taps and in-game mouse gestures. TurtleLauncher key, mouse-button, and scroll controls route through `CallbackBridge` to the engine's `HorizonInput` JNI methods. Native menu taps use raw NativeActivity surface coordinates (rather than the Java renderer's resolution-ratio scaling); in-game touch gestures continue through TurtleLauncher's mouse processor. Before `NativeActivity` starts Rust, the host changes the process working directory to the selected Minecraft game directory (the native client uses its working directory for `saves/` and `options.txt`); it restores the launcher directory on exit. Native logs and crash reports use `HORIZON_HOME` at that same game directory, with logs under `logs/latest.log`. TurtleLauncher's Java renderer choice is not forwarded—the Rust client selects its own compatible graphics backend. Outside the native host, the original LWJGL/Pojav input callbacks remain unchanged.

## Device support

The bundled `libhorizon_android.so` currently targets `arm64-v8a`. Other ABIs continue to use the regular JVM path and cannot launch the bundled Rust runtime. The engine-data archive is ABI-independent. The version editor exposes the Rust runtime separately from installed JVMs; legacy `horizon` and `starling` profile sentinels remain recognized.

## References and licensing

The host contract and engine setup follow the Android integration pattern used by [Cubiq-Launcher](https://github.com/VivxKumar07/Cubiq-Launcher), adapted to use TurtleLauncher's controls and account/session model. The bundled native engine and data archive are existing Horizon Android distribution artifacts; consult the repository's third-party notices and the upstream Horizon licensing terms before redistributing modified engine payloads.
