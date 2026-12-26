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
picker dropdown, including its install action and installed-version entries.

This is a screen-coverage smoke test, not an exhaustive traversal of every dialog or state.
On a clean, disposable emulator, the probe creates only the app-scoped external-files root and
completes bundled first-run setup if the Start button is enabled; this keeps the primary UI
reachable without credentials or network downloads. The setup applies only to the empty emulator.
It does not invoke Help (external link),
Run JAR, Import Modpack, or Share Logs (external/action flows), and it does not submit credentials,
redeem codes, or touch personal files.
