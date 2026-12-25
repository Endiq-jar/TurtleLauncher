# Android probe screenshot coverage

The emulator probe writes full-resolution PNG screenshots to `probe-screenshots/` and uploads
that directory as the `android-probe-screenshots` GitHub Actions artifact (including partial
captures if a later navigation or assertion fails).

Coverage is the app's reachable primary destinations from the launcher's persistent sidebar:
Home, Versions, Downloads, Library, Friends, Tools, Settings, and About. It also opens each
screen listed on the Settings hub: Launcher, Account, Shizuku, Discord, Video, Game, Java,
HUD, Controls, Mouse & Keyboard, Optimization, Phone, Accessibility, Recording, Emotes,
Experimental, and Settings About.

This is a screen-coverage smoke test, not an exhaustive traversal of every dialog or state.
On a clean, disposable emulator only, it completes the app's bundled first-run setup when the
Start button is enabled so that the main launcher can be reached; this can unpack bundled
runtime files into the emulator's app-specific storage. It does not invoke Help (external link),
Run JAR, Import Modpack, or Share Logs (external/action flows), and it does not submit credentials,
redeem codes, or touch personal files.
