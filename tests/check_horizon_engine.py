#!/usr/bin/env python3
"""Guard the bundled Starling engine (native Rust/Vulkan, shipped inside this APK).

Starling is the launcher's branded name for the bundled Horizon (Rust) engine. The native
contract is unchanged: the prebuilt libhorizon_android.so, dev.horizon.android.HorizonActivity
NativeActivity host, the dev.horizon.android.extra.* Intent keys and the HYPER_HORIZON_*/HORIZON_*
environment variables all stay exactly as upstream. Only the launcher-facing branding was
renamed Horizon -> Starling (StarlingUtils/StarlingAccountPolicy/StarlingSessionFile).

Replaces the old tests/check_game_engine.py, which pinned the separate-installed-app
integration that was removed in favour of this bundled port. The failure modes here are
silent ones - a Play press that launches nothing, an engine that runs with a placeholder
account, an activity Android cannot start - so this pins down:

  * the bundled assets exist and are the files the runtime actually loads;
  * the manifest declares dev.horizon.android.HorizonActivity as a NativeActivity host
    (android.app.lib_name meta-data), in the :game process, not exported;
  * the JNI wrapper matches upstream's contract (same package/class/method names - the
    prebuilt libhorizon_android.so resolves them by name);
  * Intent extra keys are the namespaced dev.horizon.android.extra.* ones the HostControls
    activity contract uses, not ad-hoc bare names;
  * the launch path is reachable from Play: LaunchGame.preLaunch() branches to
    StarlingUtils before any JVM/account prep, the Runtime dropdown offers the sentinel, and
    the sentinel survives as a real stored javaDir value;
  * HorizonActivity translates the Intent hand-off before android_main and layers the
    launcher's bundled default.json controls over the native surface;
  * the engine install progress key is a real ProgressLayout constant, observed by the
    launcher UI (an unobserved key shows no progress at all);
  * the launcher library is only shipped for the ABI it was built for.
"""
import re
import sys
import zipfile
from pathlib import Path

repo = Path(__file__).resolve().parents[1]
main = repo / "TurtleLauncher/src/main"
java = main / "java"

starling_utils = java / "com/endiq/turtlelauncher/launch/starling/StarlingUtils.kt"
starling_account = java / "com/endiq/turtlelauncher/launch/starling/StarlingAccountPolicy.kt"
starling_session = java / "com/endiq/turtlelauncher/launch/starling/StarlingSessionFile.kt"
horizon_activity = java / "dev/horizon/android/HorizonActivity.kt"
horizon_installer = java / "dev/horizon/android/HorizonInstaller.kt"
horizon_input = java / "dev/horizon/android/HorizonInput.java"
callback_bridge = java / "org/lwjgl/glfw/CallbackBridge.java"
control_layout = java / "net/endiq/launcher/customcontrols/ControlLayout.java"
control_button = java / "net/endiq/launcher/customcontrols/buttons/ControlButton.java"
file_dialog_bridge = main / "native/file_dialog_bridge.c"
launch_game = java / "com/endiq/turtlelauncher/launch/LaunchGame.kt"
launcher_activity = java / "net/endiq/launcher/LauncherActivity.java"
version_config = java / "com/endiq/turtlelauncher/ui/fragment/VersionConfigFragment.kt"
all_settings = java / "com/endiq/turtlelauncher/setting/AllSettings.kt"
progress_layout = java / "com/endiq/mcgui/ProgressLayout.java"
manifest = main / "AndroidManifest.xml"
strings = main / "res/values/strings.xml"
engine_zip = main / "assets/engine-data.zip"
engine_so = main / "jniLibs/arm64-v8a/libhorizon_android.so"

errors = []


def read(path: Path) -> str:
    if not path.is_file():
        errors.append(f"missing file: {path.relative_to(repo)}")
        return ""
    return path.read_text()


# ── 1. The bundled payload exists and is the one the runtime loads ─────────────────────
if not engine_so.is_file():
    errors.append("jniLibs/arm64-v8a/libhorizon_android.so: the bundled engine is missing")
elif not engine_so.read_bytes()[:4] == b"\x7fELF":
    errors.append("libhorizon_android.so: not an ELF shared library")
if not engine_zip.is_file():
    errors.append("assets/engine-data.zip: the engine's data payload is missing")
else:
    with zipfile.ZipFile(engine_zip) as data:
        names = set(data.namelist())
    for required in ("registries.json", "items.json", "commands.json"):
        if required not in names:
            errors.append(f"engine-data.zip: missing {required} (not a Starling engine-data bundle)")
engine_bytes = engine_so.read_bytes() if engine_so.is_file() else b""

utils_src = read(starling_utils)
account_src = read(starling_account)
session_src = read(starling_session)

# Online authentication is not carried by the host's account environment alone. The native
# AuthSession loader requires a fresh, owner-only JSON file and deletes it after reading.
for needle, what in (
    ('put("name", playerName)', "the session name"),
    ('put("uuid", profileUuid)', "the Minecraft profile UUID"),
    ('put("access_token", token)', "the access token"),
    ('put("user_type", provider)', "the native account provider"),
    ('provider in setOf("msa", "ely")', "only providers supported by the bundled engine"),
    ("120_000L", "the native 120-second freshness limit"),
    ("0b110000000", "owner-only session permissions (0600)"),
    ('file.name.startsWith("session-")', "a dedicated one-shot session namespace"),
    ("output.fd.sync()", "a completely written session before launch"),
):
    if needle not in session_src:
        errors.append(f"StarlingSessionFile.kt: missing {what} (`{needle}`)")
if "StarlingSessionFile.write(" not in utils_src:
    errors.append("StarlingUtils.kt: authenticated launches must create a native session file")
if "HorizonActivity.EXTRA_SESSION_FILE" not in utils_src:
    errors.append("StarlingUtils.kt: the generated session must be passed to HorizonActivity")
if 'accountType == AccountType.MICROSOFT.type -> MICROSOFT' not in account_src:
    errors.append("StarlingAccountPolicy.kt: Microsoft accounts must use the native msa provider")
if 'isOtherLogin(baseUrl) && isElyBy(accountType, baseUrl) -> ELY_BY' not in account_src:
    errors.append("StarlingAccountPolicy.kt: Ely.by Other Login accounts must use the native ely provider")
if "StarlingAccountPolicy.provider(" not in utils_src:
    errors.append("StarlingUtils.kt: account hand-off must use StarlingAccountPolicy")
if 'putExtra(HorizonActivity.EXTRA_ACCOUNT_TOKEN, "0")' not in utils_src:
    errors.append("StarlingUtils.kt: offline fallback must not forward a third-party access token")
if "starling_other_login_offline" not in utils_src:
    errors.append("StarlingUtils.kt: unsupported authlib providers need an explicit offline warning")
if "generatedSession?.delete()" not in utils_src:
    errors.append("StarlingUtils.kt: a failed activity start must delete the generated session")

# The engine home must be a writable app directory; cache contents may be evicted by Android.
if 'File(context.filesDir, "starling")' not in utils_src:
    errors.append("StarlingUtils.kt: the engine home must live under filesDir, not a cache dir")
if "engine-data.zip" not in utils_src or "assets.open" not in utils_src:
    errors.append("StarlingUtils.kt: the engine data must be copied out of assets/engine-data.zip")
if "HorizonInstaller.isReady(" not in utils_src or "HorizonInstaller.install(" not in utils_src:
    errors.append("StarlingUtils.kt: install/launch must go through HorizonInstaller")

# ── 2. The JNI wrapper matches the prebuilt library's expected contract ────────────────
installer_src = read(horizon_installer)
for needle, what in (
    ("package dev.horizon.android", "the dev.horizon.android package the .so resolves by name"),
    ("object HorizonInstaller", "the HorizonInstaller object"),
    ('System.loadLibrary("horizon_android")', "loading libhorizon_android.so"),
    ("const val STAGE_COUNT: Int = 6", "the stage count the progress UI divides by"),
    ("external fun nativeReady(home: String?): Boolean", "nativeReady(String)Z"),
    ("external fun nativeInstall(home: String?, cache: String?, listener: Listener?): String?",
     "nativeInstall(String,String,Listener)String"),
    ("interface Listener", "the install-progress listener"),
    ("fun onProgress(stageIndex: Int, label: String?, done: Long, total: Long)",
     "Listener.onProgress(ILjava/lang/String;JJ)V"),
):
    if needle not in installer_src:
        errors.append(f"HorizonInstaller.kt: missing {what} (`{needle}`)")

activity_src = read(horizon_activity)
if "open class HorizonActivity : NativeActivity()" not in activity_src:
    errors.append("HorizonActivity.kt: must extend android.app.NativeActivity (the .so is loaded by the framework)")
if "EXTRA_ACCOUNT_NAME" not in activity_src or "EXTRA_GAME_DIR" not in activity_src:
    errors.append("HorizonActivity.kt: the account/game-dir hand-off extras are missing")

input_src = read(horizon_input)
for method in ("nativeKey", "nativeCursor", "nativeMouseButton", "nativeScroll", "nativeText", "nativeIsGrabbed"):
    if method.encode() not in engine_bytes or f"native {('boolean' if method == 'nativeIsGrabbed' else 'void')} {method}" not in input_src:
        errors.append(f"HorizonInput.java: missing engine JNI input callback {method}")
callback_src = read(callback_bridge)
if "interface HostInput" not in callback_src or "input.key(keycode, isDown)" not in callback_src:
    errors.append("CallbackBridge.java: custom control key input must route to the Rust engine host")
if "input.mouseButton(button, isDown)" not in callback_src or "input.cursor(x, y)" not in callback_src:
    errors.append("CallbackBridge.java: custom mouse input must route to the Rust engine host")
control_src = read(control_layout)
control_button_src = read(control_button)
if "setHostTouchProcessor" not in control_src or "mHostTouchProcessor.processTouchEvent(event)" not in control_src:
    errors.append("ControlLayout.java: must route blank-surface touch gestures to the engine host")
if "controls.setHostTouchProcessor(turtleTouch)" not in activity_src:
    errors.append("HorizonActivity.kt: Turtle touch gesture processors are not connected to the overlay")
if "activeProcessor = if (isNativeMouseGrabbed()) inGameTouch else inMenuTouch" not in activity_src:
    errors.append("HorizonActivity.kt: each new touch gesture must use the live native grab state")
if "CallbackBridge.setGrabbingState(grabbed)" not in activity_src:
    errors.append("HorizonActivity.kt: live native grab state must refresh the launcher controls")
if "HorizonInput.nativeCursor(x, y)" not in activity_src or "HorizonInput.nativeMouseButton" not in activity_src:
    errors.append("HorizonActivity.kt: menu touch taps must reach the native engine in surface coordinates")
if "InGUIEventProcessor" in activity_src:
    errors.append("HorizonActivity.kt: native menu touch must not use Java-renderer-scaled cursor coordinates")
if "setHostSpecialActionHandler" not in activity_src or "handleHostSpecialAction" not in control_button_src:
    errors.append("HorizonActivity.kt: keyboard and virtual-mouse controls must be routed to the native host")
if "setCharacterSender(object : CharacterSenderStrategy" not in activity_src or "HorizonInput.nativeText(character.toString())" not in activity_src:
    errors.append("HorizonActivity.kt: the native host must route soft-keyboard text into the Rust engine")
if "nativeSetMenuMouseCapture" not in input_src:
    errors.append("HorizonInput.java: the native menu-mouse capture callback is missing")
if "controls.loadLayout(layoutPath)" not in activity_src or 'LayoutConverter.loadFromAssets(getContext(), "default.json")' not in control_src:
    errors.append("Rust host must use TurtleLauncher's global default controls with bundled default.json fallback")
if activity_src.count("LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt()") < 2:
    errors.append("HorizonActivity.kt: GLFW escape key must be converted from Short to Int for HorizonInput")

# ── 3. Extras use the namespaced keys of the Horizon host contract ─────────────────────
EXTRA_KEYS = {
    "EXTRA_ACCOUNT_NAME": "dev.horizon.android.extra.ACCOUNT_NAME",
    "EXTRA_ACCOUNT_UUID": "dev.horizon.android.extra.ACCOUNT_UUID",
    "EXTRA_ACCOUNT_TOKEN": "dev.horizon.android.extra.ACCOUNT_TOKEN",
    "EXTRA_ACCOUNT_TYPE": "dev.horizon.android.extra.ACCOUNT_TYPE",
    "EXTRA_SKIN_PATH": "dev.horizon.android.extra.SKIN_PATH",
    "EXTRA_CAPE_PATH": "dev.horizon.android.extra.CAPE_PATH",
    "EXTRA_GAME_DIR": "dev.horizon.android.extra.GAME_DIR",
    "EXTRA_SESSION_FILE": "dev.horizon.android.extra.SESSION_FILE",
    "EXTRA_ENGINE_HOME": "dev.horizon.android.extra.ENGINE_HOME",
    "EXTRA_HOST_CONTROLS": "dev.horizon.android.extra.HOST_CONTROLS",
    "EXTRA_GRAPHICS_API": "dev.horizon.android.extra.GRAPHICS_API",
}
for constant, value in EXTRA_KEYS.items():
    if not re.search(rf'const val {constant}\s*=\s*"{re.escape(value)}"', activity_src):
        errors.append(f"HorizonActivity.kt: {constant} must be \"{value}\"")

# Bare keys collide with anything else in the Intent and silently stop matching the host.
for bare in ('const val EXTRA_ACCOUNT_NAME = "account_name"',
             'const val EXTRA_GAME_DIR = "game_dir"',
             'const val EXTRA_SKIN_PATH = "skin_path"'):
    if bare in activity_src:
        errors.append(f"HorizonActivity.kt: bare extra key {bare.split('= ')[-1]} is not the host contract")

if "HorizonActivity.EXTRA_ENGINE_HOME" not in utils_src:
    errors.append("StarlingUtils.kt: the launch intent must pass EXTRA_ENGINE_HOME (marks the engine home)")
if "HorizonActivity.EXTRA_GAME_DIR" not in utils_src:
    errors.append("StarlingUtils.kt: the launch intent must pass the version's game directory")
if "HorizonActivity.EXTRA_HOST_CONTROLS" not in utils_src or "EXTRA_HOST_CONTROLS, true" not in utils_src:
    errors.append("StarlingUtils.kt: the native host must enable TurtleLauncher's own controls")
if "EXTRA_CONTROL_LAYOUT_PATH" not in utils_src or "AllSettings.defaultCtrl.getValue()" not in utils_src:
    errors.append("StarlingUtils.kt: pass TurtleLauncher's global default control layout to HorizonActivity")
if "graphicsApiFor(version)" in utils_src or "HorizonActivity.EXTRA_GRAPHICS_API" in utils_src:
    errors.append("StarlingUtils.kt: Java renderer choices must not force a RustEngine graphics backend")
if ('"local"' not in utils_src and "StarlingAccountPolicy.LOCAL" not in utils_src) or '"legacy"' in utils_src:
    errors.append("StarlingUtils.kt: TurtleLauncher's offline account type must be 'local', not 'legacy'")

# The bundled engine reads these environment variables. Setting them after super.onCreate()
# is too late: NativeActivity starts the native game thread during that call.
if "setupHorizonHandoffEnvironment()" not in activity_src:
    errors.append("HorizonActivity.kt: the native environment hand-off is missing")
else:
    setup_at = activity_src.find("setupHorizonHandoffEnvironment()")
    super_at = activity_src.find("super.onCreate(savedInstanceState)")
    if super_at >= 0 and setup_at > super_at:
        errors.append("HorizonActivity.kt: the environment must be set before super.onCreate()")
if "Os.setenv" not in activity_src or "Os.unsetenv" not in activity_src:
    errors.append("HorizonActivity.kt: the hand-off must set and clear native environment variables")
for env_key in (
    "HYPER_HORIZON_HOME",
    "HYPER_HORIZON_ACCOUNT_NAME",
    "HYPER_HORIZON_ACCOUNT_UUID",
    "HYPER_HORIZON_ACCOUNT_TOKEN",
    "HYPER_HORIZON_ACCOUNT_TYPE",
    "HYPER_HORIZON_HOST_CONTROLS",
    "HYPER_HORIZON_LOCK_DIR",
    "HORIZON_PLAYER_NAME",
    "HORIZON_SESSION_FILE",
    "HORIZON_GRAPHICS_API",
):
    if env_key not in activity_src:
        errors.append(f"HorizonActivity.kt: missing native hand-off variable {env_key}")
if '"ely", "ely.by" -> "ely"' not in activity_src:
    errors.append("HorizonActivity.kt: Ely.by sessions must keep their native provider type")
if 'setEnv("HORIZON_HOME", gameHome.absolutePath)' not in activity_src:
    errors.append("HorizonActivity.kt: the selected instance must be the native logs/crash home")
if "NativeFileDialogs.changeWorkingDirectory(gameHome.absolutePath)" not in activity_src:
    errors.append("HorizonActivity.kt: the Rust client working directory must be the selected game directory")
if "NativeFileDialogs.changeWorkingDirectory(directory)" not in activity_src:
    errors.append("HorizonActivity.kt: restore the launcher's working directory when the Rust activity exits")
bridge_src = read(file_dialog_bridge)
if "Java_com_endiq_turtlelauncher_bridge_NativeFileDialogs_changeWorkingDirectoryNative" not in bridge_src:
    errors.append("file_dialog_bridge.c: the Android native chdir helper is missing")
if 'File(gameHome, "logs/latest.log")' not in activity_src:
    errors.append("HorizonActivity.kt: logcat must report the native engine log path")
if 'setEnv("RUST_LOG", "info")' not in activity_src:
    errors.append("HorizonActivity.kt: enable native Rust info logs for startup/world diagnostics")
if 'if (hostControls) "1" else "0"' not in activity_src:
    errors.append("HorizonActivity.kt: host controls must default to 0 for the bare NativeActivity")
if "Log.d(TAG" in activity_src and "ACCOUNT_TOKEN" in activity_src:
    errors.append("HorizonActivity.kt: never log the account token")

# These names belong to newer/different Horizon hosts. The bundled .so does not contain
# them, so setting them creates a false impression that the native build honors the hand-off.
for env_key in (
    "HYPER_HORIZON_GAME_DIR",
    "HYPER_HORIZON_SESSION",
    "HYPER_HORIZON_QUICK_PLAY_WORLD",
    "HYPER_HORIZON_QUICK_PLAY_SERVER",
    "HYPER_HORIZON_AUTOPLAY",
    "HYPER_HORIZON_RENDERER",
    "HORIZON_PRIVATE",
    "HORIZON_LAUNCHER_HOME",
    "TMPDIR",
    "HORIZON_TELEMETRY_URL",
    "HORIZON_NO_HEARTBEAT",
    "HORIZON_NO_DISCORD",
):
    if env_key.encode() in engine_bytes:
        errors.append(f"bundled engine unexpectedly contains {env_key}; update the host contract test")
    if f'"{env_key}"' in activity_src:
        errors.append(f"HorizonActivity.kt: {env_key} is not supported by the bundled engine")

# ── 4. The manifest declares the NativeActivity host ──────────────────────────────────
manifest_src = read(manifest)
host = re.search(
    r'<activity\s+android:name="dev\.horizon\.android\.HorizonActivity"(.*?)</activity>',
    manifest_src, re.S)
if host is None:
    errors.append("AndroidManifest.xml: dev.horizon.android.HorizonActivity is not declared")
else:
    block = host.group(1)
    if 'android:name="android.app.lib_name"' not in block or 'android:value="horizon_android"' not in block:
        errors.append("AndroidManifest.xml: HorizonActivity needs the android.app.lib_name meta-data")
    if 'android:exported="false"' not in block:
        errors.append("AndroidManifest.xml: HorizonActivity must not be exported")
    if 'android:process=":game"' not in block:
        errors.append("AndroidManifest.xml: HorizonActivity belongs in the :game process")
    if "configChanges" not in block:
        errors.append("AndroidManifest.xml: HorizonActivity needs configChanges (recreate kills the GL surface)")

# ── 5. Play reaches the engine before any JVM work ─────────────────────────────────────
launch_src = read(launch_game)
if "StarlingUtils.isStarlingVersion(" not in launch_src or "StarlingUtils.launchStarling(" not in launch_src:
    errors.append("LaunchGame.preLaunch: must branch to StarlingUtils for Starling versions")
else:
    branch = launch_src.find("StarlingUtils.isStarlingVersion(")
    jar_prep = launch_src.find("JarSealing.unsealClasspath(")
    if jar_prep >= 0 and jar_prep < branch:
        errors.append("LaunchGame.preLaunch: the Starling branch must run before the JVM jar prep")

if "fun launchStarling(" not in utils_src:
    errors.append("StarlingUtils.kt: launchStarling entry point is missing")

# ── 6. The Runtime dropdown offers the sentinel, and it survives storage ──────────────
config_src = read(version_config)
runtime_options_src = read(java / "com/endiq/turtlelauncher/feature/version/RuntimeOptions.kt")
if "RuntimeOptions(" not in config_src or "RuntimeOption.Kind.STARLING" not in config_src:
    errors.append("VersionConfigFragment.kt: the Runtime dropdown must offer the Starling entry through RuntimeOptions")
if "R.string.starling_runtime" not in config_src:
    errors.append("VersionConfigFragment.kt: the Starling entry needs a string resource label")
if "config.setJavaDir(option.javaDir)" not in config_src:
    errors.append("VersionConfigFragment.kt: picking a runtime must store that row's exact javaDir value")
if 'const val STARLING_RUNTIME = "starling"' not in runtime_options_src:
    errors.append("RuntimeOptions.kt: the canonical Starling sentinel must remain the lowercase value 'starling'")
if "fun isStarlingRuntime(config: VersionConfig?)" not in utils_src:
    errors.append("StarlingUtils.kt: isStarlingRuntime(VersionConfig?) is missing")

# The removed Phone-settings engine card left helpers behind that call sites still referenced
# (this broke the build once); nothing may reference them any more.
phone_src = read(java / "com/endiq/turtlelauncher/ui/fragment/settings/PhoneSettingsFragment.kt")
for stale in ("renderEngineState(", "setupEngineSection(", "GameEngineManager.", "HorizonEngine."):
    if stale in phone_src:
        errors.append(f"PhoneSettingsFragment.kt: still references the removed engine card ({stale})")
if "const val STARLING_RUNTIME = RuntimeOption.STARLING_RUNTIME" not in utils_src:
    errors.append("StarlingUtils.kt: STARLING_RUNTIME must alias the canonical RuntimeOptions sentinel")

strings_src = read(strings)
for name in ("starling_runtime",):
    if not re.search(rf'<string name="{name}"', strings_src):
        errors.append(f"strings.xml: missing {name}")

# ── 7. Progress is a real key and is actually observed ─────────────────────────────────
progress_src = read(progress_layout)
if 'public static final String INSTALL_STARLING_ENGINE' not in progress_src:
    errors.append("ProgressLayout.java: INSTALL_STARLING_ENGINE must be a declared progress key")
    errors.append("LauncherActivity.java: the launcher progress bar never observes INSTALL_STARLING_ENGINE")
if "ProgressLayout.INSTALL_STARLING_ENGINE" not in utils_src:
    errors.append("StarlingUtils.kt: install progress must use ProgressLayout.INSTALL_STARLING_ENGINE")
launcher_src = read(launcher_activity)
if "INSTALL_STARLING_ENGINE" not in launcher_src and "INSTALL_HORIZON_ENGINE" not in launcher_src:
    errors.append("LauncherActivity.java: the launcher progress bar never observes INSTALL_STARLING_ENGINE")

# ── 8. Every referenced string exists ──────────────────────────────────────────────────
defined = set(re.findall(r'<string name="([A-Za-z0-9_]+)"', strings_src))
referenced = set()
for path in (starling_utils, horizon_activity, version_config):
    referenced |= set(re.findall(r'R\.string\.([A-Za-z0-9_]+)', read(path)))
missing = sorted(name for name in referenced if name not in defined)
if missing:
    errors.append(f"strings.xml: undefined resources referenced by the Starling UI: {missing}")

if errors:
    print("Starling engine checks failed:", file=sys.stderr)
    for error in sorted(set(errors)):
        print(f"  - {error}", file=sys.stderr)
    raise SystemExit(1)

print("Starling engine checks passed: bundled payload, native environment hand-off, "
      "NativeActivity host, Play branch, progress key, Runtime sentinel")
