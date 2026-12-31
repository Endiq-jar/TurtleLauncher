cmake_minimum_required(VERSION 3.22.1)
# SFPEW's build uses CMAKE_PROJECT_NAME for its library target.
project(SimpleFPEWrapper LANGUAGES C CXX)
include(FetchContent)
# Pin the renderer and its submodules, never a floating release/nightly.
FetchContent_Declare(sfpew
    GIT_REPOSITORY https://github.com/MobileGL-Dev/SimpleFPEWrapper.git
    GIT_TAG 1b801c18c74f58482992ecf82f746f45d470d572
    GIT_SUBMODULES 3rdparty/glm 3rdparty/glslang 3rdparty/SPIRV-Cross 3rdparty/googletest
)
set(BUILD_TESTING OFF CACHE BOOL "" FORCE)
set(SFPEW_LTO OFF CACHE BOOL "" FORCE)
FetchContent_GetProperties(sfpew)
if(NOT sfpew_POPULATED)
    FetchContent_Populate(sfpew)
endif()
# Upstream builds as a standalone project. Keep its include paths scoped to its source tree.
file(READ "${sfpew_SOURCE_DIR}/CMakeLists.txt" sfpew_build)
string(REPLACE "\${CMAKE_SOURCE_DIR}" "\${CMAKE_CURRENT_SOURCE_DIR}" sfpew_build "${sfpew_build}")
file(WRITE "${sfpew_SOURCE_DIR}/CMakeLists.txt" "${sfpew_build}")
add_subdirectory("${sfpew_SOURCE_DIR}" "${sfpew_BINARY_DIR}" EXCLUDE_FROM_ALL)

# MojoExec is an additive renderer helper, not a replacement for TurtleLauncher's JVM/input
# bridge. Keep the upstream source pinned by the turtleexec git submodule.
set(MOJOEXEC_SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/turtleexec")
if(EXISTS "${MOJOEXEC_SOURCE_DIR}/CMakeLists.txt")
    add_subdirectory("${MOJOEXEC_SOURCE_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/turtleexec")
    # These upstream sources include paths.h, but this revision does not track it and uses
    # no path macros; provide a stable empty compatibility header.
    target_include_directories(mojoexec PRIVATE "${CMAKE_CURRENT_BINARY_DIR}/mojoexec-support")
    # Bionic intentionally omits GNU cpu_set_t/sched affinity declarations from its NDK
    # headers. Replace upstream's glibc-specific affinity implementation with the syscall
    # adapter below; it keeps the same JNI and MojoExec C API while building on Android.
    get_target_property(_mojoexec_sources mojoexec SOURCES)
    list(FILTER _mojoexec_sources EXCLUDE REGEX "affinity\\.c$")
    set_property(TARGET mojoexec PROPERTY SOURCES "${_mojoexec_sources}")
    target_sources(mojoexec PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/turtle_affinity.c")
    # Keep the new linker hook usable by TurtleLauncher's pre-existing Vulkan loader too.
    target_sources(linkerhook PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/turtle_linkerhook_compat.c")
    # Some upstream C files rely on stdio declarations being pulled in indirectly, and
    # fake_dlfcn.c uses bool without including stdbool.h. Pre-include stdio and provide the
    # standard C boolean macros directly for this target (portable to all Android NDK sysroots).
    target_compile_options(mojoexec PRIVATE -include stdio.h)
    target_compile_definitions(mojoexec PRIVATE bool=_Bool true=1 false=0)
    target_link_libraries(mojoexec PRIVATE android dl)
    file(MAKE_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}/mojoexec-support")
    file(WRITE "${CMAKE_CURRENT_BINARY_DIR}/mojoexec-support/paths.h"
        "/* TurtleLauncher compatibility shim for the pinned upstream renderer helper. */")
else()
    message(WARNING "MojoExec submodule is not initialized; launcher falls back to the existing renderer bridge")
    add_custom_target(mojoexec)
    add_custom_target(linkerhook)
endif()
# The MojoExec CMake only defines fopenhook for arm64. Keep Gradle's target list valid on
# other ABIs; the helper only attempts to load it in the arm64-only QGL redirect path.
if(NOT TARGET fopenhook)
    add_custom_target(fopenhook)
endif()

# Build MojoSDL from its pinned source checkout instead of bundling prebuilt SDL3 .so files.
# Its Android renderer intentionally resolves EGL and Vulkan through MojoExec.
set(MOJOSDL_SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/mojosdl")
if(NOT EXISTS "${MOJOSDL_SOURCE_DIR}/CMakeLists.txt" OR
   NOT EXISTS "${MOJOEXEC_SOURCE_DIR}/include/mojoexec.h")
    message(FATAL_ERROR "MojoSDL/MojoExec submodules are missing; initialize submodules recursively")
endif()
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST_LIBRARY OFF CACHE BOOL "" FORCE)
set(SDL_TESTS OFF CACHE BOOL "" FORCE)
set(SDL_INSTALL OFF CACHE BOOL "" FORCE)
set(SDL_ANDROID_JAR OFF CACHE BOOL "" FORCE)
add_subdirectory("${MOJOSDL_SOURCE_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/mojosdl")
target_include_directories(SDL3-shared PRIVATE "${MOJOEXEC_SOURCE_DIR}/include")
target_link_libraries(SDL3-shared PRIVATE mojoexec)

add_library(turtlefiledialogs SHARED file_dialog_bridge.c)
target_link_libraries(turtlefiledialogs dl)
add_library(lwjgl_nfd SHARED nfd_loader.c)
target_link_libraries(lwjgl_nfd turtlefiledialogs)
add_library(lwjgl_nfd_portal SHARED nfd_loader.c)
target_link_libraries(lwjgl_nfd_portal turtlefiledialogs)

# LWJGL 3.4.3's SPV binding requires 15 SPIRV-Tools C API exports missing from
# the legacy Android libshaderc binary. For arm64, ship a small export shim named
# libshaderc.so and delegate the complete core API to the existing libshaderc_shared.so.
# Other ABIs retain their existing library; the reported crash is from the arm64 build.
if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(SHADERC_SHARED_LIBRARY "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/arm64-v8a/libshaderc_shared.so")
    if(NOT EXISTS "${SHADERC_SHARED_LIBRARY}")
        message(FATAL_ERROR "Missing legacy Android SPIRV-Tools library: ${SHADERC_SHARED_LIBRARY}")
    endif()
    add_library(turtle_shaderc_legacy SHARED IMPORTED GLOBAL)
    set_target_properties(turtle_shaderc_legacy PROPERTIES
        IMPORTED_LOCATION "${SHADERC_SHARED_LIBRARY}"
        IMPORTED_SONAME "libshaderc_shared.so")
    add_library(turtle_shaderc_compat SHARED shaderc_symbol_compat.c)
    set_target_properties(turtle_shaderc_compat PROPERTIES
        OUTPUT_NAME shaderc
        C_VISIBILITY_PRESET default)
    target_link_options(turtle_shaderc_compat PRIVATE
        "LINKER:--no-as-needed"
        "LINKER:-u,spvContextCreate")
    target_link_libraries(turtle_shaderc_compat PRIVATE turtle_shaderc_legacy)
else()
    # Gradle requests a uniform target list for every ABI.
    add_custom_target(turtle_shaderc_compat)
endif()

# Sentrix is built into the launcher from the pinned, GPL-3.0 upstream source so
# selecting it never depends on a separately installed renderer APK.
set(SENTRIX_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/sentrix")
set(SENTRIX_NATIVE_DIR "${SENTRIX_ROOT}/native")
set(SENTRIX_GL4ES_DIR "${SENTRIX_ROOT}/third_party/gl4es")
set(SENTRIX_NATIVE_SOURCES
    ${SENTRIX_NATIVE_DIR}/backend.c
    ${SENTRIX_NATIVE_DIR}/egl.c
    ${SENTRIX_NATIVE_DIR}/dispatch.c
    ${SENTRIX_NATIVE_DIR}/gl_forward.c
    ${SENTRIX_NATIVE_DIR}/gl_legacy_forward.c
    ${SENTRIX_NATIVE_DIR}/gl_state.c
    ${SENTRIX_NATIVE_DIR}/gl_compat.c
    ${SENTRIX_NATIVE_DIR}/vertex.c
    ${SENTRIX_NATIVE_DIR}/shader.c
    ${SENTRIX_NATIVE_DIR}/convert.c
    ${SENTRIX_NATIVE_DIR}/index.c
    ${SENTRIX_NATIVE_DIR}/legacy.c
)
add_library(sentrix SHARED ${SENTRIX_NATIVE_SOURCES})
target_include_directories(sentrix PRIVATE "${SENTRIX_NATIVE_DIR}")
target_compile_options(sentrix PRIVATE
    -std=c11 -fPIC -fvisibility=hidden -O3 -fomit-frame-pointer
    -Wall -Wextra -Werror -Wno-unused-parameter -Wno-unused-function
    -Wno-misleading-indentation -fno-stack-protector
)
target_compile_definitions(sentrix PRIVATE SENTRIX_VERSION="1.0.0")
target_link_options(sentrix PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(sentrix PRIVATE dl m log)
set_target_properties(sentrix PROPERTIES OUTPUT_NAME sentrix)

file(GLOB SENTRIX_GL4ES_SOURCES CONFIGURE_DEPENDS
    "${SENTRIX_GL4ES_DIR}/src/gl/*.c"
    "${SENTRIX_GL4ES_DIR}/src/gl/wrap/*.c"
    "${SENTRIX_GL4ES_DIR}/src/gl/math/*.c"
)
list(APPEND SENTRIX_GL4ES_SOURCES "${SENTRIX_GL4ES_DIR}/src/glx/hardext.c")
add_library(sentrix_legacy SHARED ${SENTRIX_GL4ES_SOURCES})
target_include_directories(sentrix_legacy PRIVATE
    "${SENTRIX_GL4ES_DIR}/include"
    "${SENTRIX_GL4ES_DIR}/src"
    "${SENTRIX_GL4ES_DIR}/src/glx"
    "${SENTRIX_GL4ES_DIR}/src/util"
)
target_compile_options(sentrix_legacy PRIVATE
    -std=gnu11 -fPIC -fvisibility=hidden -O3 -fomit-frame-pointer
    -fno-stack-protector -w
)
target_compile_definitions(sentrix_legacy PRIVATE
    SENTRIX_LEGACY ANDROID NO_LOADER NO_INIT_CONSTRUCTOR NOEGL NOX11 NO_GBM DEFAULT_ES=2
)
target_link_options(sentrix_legacy PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(sentrix_legacy PRIVATE dl m log)
set_target_properties(sentrix_legacy PROPERTIES OUTPUT_NAME sentrix_legacy)

# Only the Discord SDK is imported; unrelated Java dependencies' Prefab modules
# must not constrain this native build's STL choice.
if(NOT TURTLE_DISCORD_SDK_DIR)
    message(FATAL_ERROR "TURTLE_DISCORD_SDK_DIR must point at prepareDiscordSdk's output")
endif()
set(discord_module "${TURTLE_DISCORD_SDK_DIR}/prefab/modules/discord_partner_sdk")
add_library(discord_partner_sdk SHARED IMPORTED)
set_target_properties(discord_partner_sdk PROPERTIES
    IMPORTED_LOCATION "${discord_module}/libs/android.${ANDROID_ABI}/libdiscord_partner_sdk.so"
    INTERFACE_INCLUDE_DIRECTORIES "${discord_module}/include")
add_library(turtlediscordrpc SHARED discord/discord_rpc_bridge.cpp)
target_link_libraries(turtlediscordrpc discord_partner_sdk log)
set_target_properties(turtlediscordrpc PROPERTIES CXX_STANDARD 20 CXX_STANDARD_REQUIRED YES)
