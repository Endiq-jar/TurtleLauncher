#!/usr/bin/env python3
"""Guard the SPIRV-Tools compatibility shim for LWJGL 3.4.3 Android launches."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
native = root / "TurtleLauncher/src/main/native"
shim = (native / "shaderc_symbol_compat.c").read_text()
cmake = (native / "CMakeLists.txt").read_text()
gradle = (root / "TurtleLauncher/build.gradle.kts").read_text()
arm64_libs = root / "TurtleLauncher/src/main/jniLibs/arm64-v8a"

required_exports = {
    "spvSoftwareVersionString",
    "spvSoftwareVersionDetailsString",
    "spvReducerOptionsCreate",
    "spvReducerOptionsDestroy",
    "spvReducerOptionsSetStepLimit",
    "spvReducerOptionsSetFailOnValidationError",
    "spvReducerOptionsSetTargetFunction",
    "spvFuzzerOptionsCreate",
    "spvFuzzerOptionsDestroy",
    "spvFuzzerOptionsEnableReplayValidation",
    "spvFuzzerOptionsSetRandomSeed",
    "spvFuzzerOptionsSetReplayRange",
    "spvFuzzerOptionsSetShrinkerStepLimit",
    "spvFuzzerOptionsEnableFuzzerPassValidation",
    "spvFuzzerOptionsEnableAllPasses",
}
for export in required_exports:
    assert f"{export}(" in shim, f"compat shim is missing {export}"

assert "if(ANDROID_ABI STREQUAL \"arm64-v8a\")" in cmake
assert "libshaderc_shared.so" in cmake
assert "OUTPUT_NAME shaderc" in cmake
assert "LINKER:--no-as-needed" in cmake
assert "LINKER:-u,spvContextCreate" in cmake, "retain the legacy core SPIRV-Tools dependency"
assert '"turtle_shaderc_compat"' in gradle
assert not (arm64_libs / "libshaderc.so").exists(), "do not package the outdated ARM64 library over the shim"
assert (arm64_libs / "libshaderc_shared.so").is_file(), "the legacy core SPIRV-Tools dependency must remain bundled"

print("LWJGL SPV API compatibility exports and arm64 native dependency wiring passed")
