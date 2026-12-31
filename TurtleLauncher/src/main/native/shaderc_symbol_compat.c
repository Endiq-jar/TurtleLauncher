/*
 * Compatibility exports for the Android SPIRV-Tools library currently bundled as
 * libshaderc_shared.so. That library supplies the core SPV C API, but it predates
 * the optional fuzzer/reducer and software-version exports required by LWJGL 3.4.3's
 * generated SPV function table. Keep the old implementation as a DT_NEEDED dependency;
 * this shim only fills those missing entry points.
 *
 * Minecraft's shader pipeline uses the core validation/translation functions from the
 * dependency. Its LWJGL binding resolves the full function table at class initialization,
 * however, so even unused optional exports must exist for SPV to initialize.
 */
#include <stdbool.h>
#include <stdint.h>
#include <stdlib.h>

#if defined(__GNUC__)
#define SPV_EXPORT __attribute__((visibility("default")))
#else
#define SPV_EXPORT
#endif

typedef struct TurtleSpvOptions {
    uint32_t reserved;
} TurtleSpvOptions;

SPV_EXPORT const char *spvSoftwareVersionString(void) {
    return "SPIRV-Tools Android compatibility shim";
}

SPV_EXPORT const char *spvSoftwareVersionDetailsString(void) {
    return "TurtleLauncher exports missing optional LWJGL SPV entry points";
}

SPV_EXPORT void *spvReducerOptionsCreate(void) {
    return calloc(1, sizeof(TurtleSpvOptions));
}

SPV_EXPORT void spvReducerOptionsDestroy(void *options) {
    free(options);
}

SPV_EXPORT void spvReducerOptionsSetStepLimit(void *options, uint32_t step_limit) {
    (void) options;
    (void) step_limit;
}

SPV_EXPORT void spvReducerOptionsSetFailOnValidationError(void *options, bool fail_on_validation_error) {
    (void) options;
    (void) fail_on_validation_error;
}

SPV_EXPORT void spvReducerOptionsSetTargetFunction(void *options, uint32_t target_function) {
    (void) options;
    (void) target_function;
}

SPV_EXPORT void *spvFuzzerOptionsCreate(void) {
    return calloc(1, sizeof(TurtleSpvOptions));
}

SPV_EXPORT void spvFuzzerOptionsDestroy(void *options) {
    free(options);
}

SPV_EXPORT void spvFuzzerOptionsEnableReplayValidation(void *options) {
    (void) options;
}

SPV_EXPORT void spvFuzzerOptionsSetRandomSeed(void *options, uint32_t seed) {
    (void) options;
    (void) seed;
}

SPV_EXPORT void spvFuzzerOptionsSetReplayRange(void *options, int32_t replay_range) {
    (void) options;
    (void) replay_range;
}

SPV_EXPORT void spvFuzzerOptionsSetShrinkerStepLimit(void *options, uint32_t step_limit) {
    (void) options;
    (void) step_limit;
}

SPV_EXPORT void spvFuzzerOptionsEnableFuzzerPassValidation(void *options) {
    (void) options;
}

SPV_EXPORT void spvFuzzerOptionsEnableAllPasses(void *options) {
    (void) options;
}
