#!/usr/bin/env python3
"""Guard MobileGlues' MC 26.3+ shader workaround and its required preload ordering."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
prep = (
    ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/launch/SdlAndroidJniPrep.kt"
).read_text()
jre = (ROOT / "TurtleLauncher/src/main/java/net/endiq/launcher/utils/JREUtils.java").read_text()

assert "ensureMobileGluesShaderErrorIgnore(mcVersionId: String?)" in prep
assert "LaunchArgs.isMinecraftVersionAtLeast(mcVersionId, 26, 3, 0)" in prep
assert 'json.put("enableNoError", 2)' in prep
assert 'json.optInt("enableNoError", 0)' in prep
assert "configuredMode in 1..3" in prep, "preserve explicit user-selected modes"
call = "SdlAndroidJniPrep.ensureMobileGluesShaderErrorIgnore(resolvedMcId)"
assert jre.count(call) == 1, "apply the setting exactly once"
assert jre.index("setRendererEnv(envMap, resolvedMcId)") < jre.index(call)
assert jre.index(call) < jre.index("private static void initGraphicAndSoundEngine"), (
    "MobileGlues config must be finalized before its native library is preloaded"
)

print("MC 26.3+ MobileGlues shader setting is merged before native renderer preload")
