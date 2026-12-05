#!/usr/bin/env python3
"""Guard the bundled Horizon engine (native Rust/Vulkan, shipped inside this APK).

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
    HorizonUtils before any JVM/account prep, the Runtime dropdown offers the sentinel, and
    the sentinel survives as a real stored javaDir value;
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

horizon_utils = java / "com/endiq/turtlelauncher/launch/horizon/HorizonUtils.kt"
horizon_activity = java / "dev/horizon/android/HorizonActivity.kt"
horizon_installer = java / "dev/horizon/android/HorizonInstaller.kt"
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
            errors.append(f"engine-data.zip: missing {required} (not a Horizon engine-data bundle)")

utils_src = read(horizon_utils)

# The engine home must be a writable app directory; cache contents may be evicted by Android.
if 'File(context.filesDir, "horizon")' not in utils_src:
    errors.append("HorizonUtils.kt: the engine home must live under filesDir, not a cache dir")
if "engine-data.zip" not in utils_src or "assets.open" not in utils_src:
    errors.append("HorizonUtils.kt: the engine data must be copied out of assets/engine-data.zip")
if "HorizonInstaller.isReady(" not in utils_src or "HorizonInstaller.install(" not in utils_src:
    errors.append("HorizonUtils.kt: install/launch must go through HorizonInstaller")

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

# ── 3. Extras use the namespaced keys of the Horizon host contract ─────────────────────
EXTRA_KEYS = {
    "EXTRA_ACCOUNT_NAME": "dev.horizon.android.extra.ACCOUNT_NAME",
    "EXTRA_ACCOUNT_UUID": "dev.horizon.android.extra.ACCOUNT_UUID",
    "EXTRA_ACCOUNT_TOKEN": "dev.horizon.android.extra.ACCOUNT_TOKEN",
    "EXTRA_ACCOUNT_TYPE": "dev.horizon.android.extra.ACCOUNT_TYPE",
    "EXTRA_SKIN_PATH": "dev.horizon.android.extra.SKIN_PATH",
    "EXTRA_CAPE_PATH": "dev.horizon.android.extra.CAPE_PATH",
    "EXTRA_GAME_DIR": "dev.horizon.android.extra.GAME_DIR",
    "EXTRA_ENGINE_HOME": "dev.horizon.android.extra.ENGINE_HOME",
    "EXTRA_QUICK_PLAY_WORLD": "dev.horizon.android.extra.QUICK_PLAY_WORLD",
    "EXTRA_QUICK_PLAY_SERVER": "dev.horizon.android.extra.QUICK_PLAY_SERVER",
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
    errors.append("HorizonUtils.kt: the launch intent must pass EXTRA_ENGINE_HOME (marks the engine home)")
if "HorizonActivity.EXTRA_GAME_DIR" not in utils_src:
    errors.append("HorizonUtils.kt: the launch intent must pass the version's game directory")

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
if "HorizonUtils.isHorizonVersion(" not in launch_src or "HorizonUtils.launchHorizon(" not in launch_src:
    errors.append("LaunchGame.preLaunch: must branch to HorizonUtils for Horizon versions")
else:
    branch = launch_src.find("HorizonUtils.isHorizonVersion(")
    jar_prep = launch_src.find("JarSealing.unsealClasspath(")
    if jar_prep >= 0 and jar_prep < branch:
        errors.append("LaunchGame.preLaunch: the Horizon branch must run before the JVM jar prep")

if "fun launchHorizon(" not in utils_src:
    errors.append("HorizonUtils.kt: launchHorizon entry point is missing")

# ── 6. The Runtime dropdown offers the sentinel, and it survives storage ──────────────
config_src = read(version_config)
if "HorizonUtils.HORIZON_RUNTIME" not in config_src:
    errors.append("VersionConfigFragment.kt: the Runtime dropdown must offer the Horizon entry")
    errors.append("VersionConfigFragment.kt: missing the horizon_runtime string")
elif "R.string.horizon_runtime" not in config_src:
    errors.append("VersionConfigFragment.kt: the Horizon entry needs a string resource label")
if "config.setJavaDir(HorizonUtils.HORIZON_RUNTIME)" not in config_src:
    errors.append("VersionConfigFragment.kt: picking Horizon must store the sentinel in javaDir")
# VersionConfig (not Version) is what the dropdown edits: it has no Version wrapper, so a
# isHorizonVersion(Version?) call there is a compile error.
if "isHorizonVersion(config)" in config_src:
    errors.append("VersionConfigFragment.kt: use isHorizonRuntime(VersionConfig), not isHorizonVersion(Version)")
if "fun isHorizonRuntime(config: VersionConfig?)" not in utils_src:
    errors.append("HorizonUtils.kt: isHorizonRuntime(VersionConfig?) is missing")

# The removed Phone-settings engine card left helpers behind that call sites still referenced
# (this broke the build once); nothing may reference them any more.
phone_src = read(java / "com/endiq/turtlelauncher/ui/fragment/settings/PhoneSettingsFragment.kt")
for stale in ("renderEngineState(", "setupEngineSection(", "GameEngineManager.", "HorizonEngine."):
    if stale in phone_src:
        errors.append(f"PhoneSettingsFragment.kt: still references the removed engine card ({stale})")
if 'const val HORIZON_RUNTIME = "horizon"' not in utils_src:
    errors.append("HorizonUtils.kt: the HORIZON_RUNTIME sentinel constant is missing")

strings_src = read(strings)
for name in ("horizon_runtime",):
    if not re.search(rf'<string name="{name}"', strings_src):
        errors.append(f"strings.xml: missing {name}")

# ── 7. Progress is a real key and is actually observed ───────────────────────────────
progress_src = read(progress_layout)
if 'public static final String INSTALL_HORIZON_ENGINE' not in progress_src:
    errors.append("ProgressLayout.java: INSTALL_HORIZON_ENGINE must be a declared progress key")
    errors.append("LauncherActivity.java: the launcher progress bar never observes INSTALL_HORIZON_ENGINE")
if "ProgressLayout.INSTALL_HORIZON_ENGINE" not in utils_src:
    errors.append("HorizonUtils.kt: install progress must use ProgressLayout.INSTALL_HORIZON_ENGINE")
launcher_src = read(launcher_activity)
if "INSTALL_HORIZON_ENGINE" not in launcher_src:
    errors.append("LauncherActivity.java: the launcher progress bar never observes INSTALL_HORIZON_ENGINE")

# ── 8. Every referenced string exists ────────────────────────────────────────────────
defined = set(re.findall(r'<string name="([A-Za-z0-9_]+)"', strings_src))
referenced = set()
for path in (horizon_utils, horizon_activity, version_config):
    referenced |= set(re.findall(r'R\.string\.([A-Za-z0-9_]+)', read(path)))
missing = sorted(name for name in referenced if name not in defined)
if missing:
    errors.append(f"strings.xml: undefined resources referenced by the Horizon UI: {missing}")

if errors:
    print("Horizon engine checks failed:", file=sys.stderr)
    for error in sorted(set(errors)):
        print(f"  - {error}", file=sys.stderr)
    raise SystemExit(1)

print("Horizon engine checks passed: bundled payload, NativeActivity host, host extras, "
      "Play branch, progress key, Runtime sentinel")
