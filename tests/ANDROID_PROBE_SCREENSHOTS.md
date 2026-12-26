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
On a clean emulator, the probe creates only the app-scoped external-files root. If SplashActivity
or MissingStorageActivity blocks navigation, it starts LauncherActivity directly and does not run
the optional first-run runtime installer. It does not invoke Help (external link),
Run JAR, Import Modpack, or Share Logs (external/action flows), and it does not submit credentials,
redeem codes, or touch personal files.
