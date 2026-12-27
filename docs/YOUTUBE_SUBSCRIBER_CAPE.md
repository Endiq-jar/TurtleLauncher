# YouTube subscriber cape setup

The launcher promotes the free **Hollow Violet** 60-frame cape on the Home screen until the user unlocks it. Its character-free Minecraft-style voxel sequence awakens blue/red block particles, forms and releases a purple vortex, then reveals an isolated, transparent 3D voxel Turtle Launcher turtle emblem as the vortex collapses and the cape settles. Users tap **Subscribe on YouTube**, then authorize the YouTube read-only scope in Google Play services. The launcher resolves `@endiq-jar` with YouTube Data API v3 and checks the signed-in user's own subscription list. The access token is held only in memory for that check and is not logged or saved.

## Build configuration required for live verification

1. In a Google Cloud project, enable **YouTube Data API v3**.
2. Create an API key and restrict it to YouTube Data API v3 plus this Android application ID/signing certificate. Keep the key out of source control.
3. Configure Google's OAuth consent screen for the app and request the `youtube.readonly` scope. Google may require verification before production users can grant this sensitive scope.
4. Supply the restricted API key at build time using `YOUTUBE_API_KEY` (environment variable, Gradle property, or an ignored `local.properties` entry).

Without that API key, the app still shows the announcement and cape preview, but the verification action reports that this build is not configured. Google account authorization can also be unavailable on devices without Google Play services.

## Trust boundary

The launcher checks subscription status with YouTube before recording a device-local cape unlock. This is convenient for a cosmetic distributed by a client app, but device-local storage can be modified by a device owner. A server-authoritative entitlement would require a deployed service that verifies Google tokens and issues signed reward claims; this feature does not claim to prevent a modified client from bypassing a cosmetic unlock.

## Animation assets

`tools/generate_subscribe_cape.py` rebuilds the 60 HD promo frames and 60 Open Capes-compatible 10×16 frames in `TurtleLauncher/src/main/assets/bundled_capes.zip`, and adds the matching collection badge to `badges.zip`. The character-free animated violet background source is kept under `tools/source_artwork/subscribe_cape_turtle_vortex.png` so it is not packaged as a loose app asset; the flat, front-facing transparent turtle mark is generated in memory and written into `badges.zip`, not stored as a separate PNG in app assets. Re-run the script with Pillow installed after editing the source plate or turtle drawing.
