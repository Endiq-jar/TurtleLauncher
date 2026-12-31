# Android probe screenshot coverage

The emulator probe writes full-resolution PNG screenshots and a `navigation-result.txt`
progress/error manifest to `probe-screenshots/`. The workflow uploads the whole directory as the
`android-probe-screenshots` GitHub Actions artifact, including partial captures after a later
navigation or assertion fails.

Coverage is the app's reachable primary destinations from the launcher's persistent sidebar:
Home, Versions, Downloads, Library, Friends, Tools, Settings, and About. It also opens each
screen listed on the Settings hub: Launcher, Account, Shizuku, Discord, Video, Game, Java,
HUD, Controls, Mouse & Keyboard, Optimization, Phone, Accessibility, Recording, Emotes,
Experimental, and Settings About. The probe also captures the home screen's Minecraft-version
picker dropdown, including its install action and installed-version entries, but does not install
Minecraft or press Play.

This is a screen-coverage smoke test, not an exhaustive traversal of every dialog or state.

## Minecraft 26.4.1 launch smoke test

Every push runs a slower end-to-end Minecraft launch check on the disposable x86_64 AVD.
When manually dispatching the **Android App Probe** workflow, `test_minecraft_2641` defaults to
on; uncheck it only when you specifically want the faster UI-only smoke test.
The debug-only probe selects the exact `26.4.1` release from Mojang's version manifest, then
 downloads its client/dependencies, uses the bundled Java 25 runtime when required, and launches it
through the normal launcher path.
It passes only after the game log reports SDL app startup, LWJGL renderer initialization, and
vanilla resource reload, then remains alive for another 45 seconds. The workflow allows a longer
first install/startup window (up to 150 minutes to install and 60 minutes to reach resource load).
The probe uses the lower-resolution Pixel 2 AVD profile to keep SwiftShader and system UI
responsive. The result, probe console log, and recent game log are included in the
`android-probe-screenshots` artifact. Pull-request runs remain UI-only by default because the
Minecraft check downloads a full installation and runtime.
On the normal launcher-only path, a clean emulator gets only the app-scoped external-files root.
If SplashActivity or MissingStorageActivity blocks navigation, it starts LauncherActivity directly
and does not run the first-run runtime installer. The Minecraft check uses its own debug-only
activity and offline account. Neither path invokes Help (external link), Run JAR,
Import Modpack, or Share Logs (external/action flows), submits credentials or redemption codes, or
touches personal files.
