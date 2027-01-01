
cmake_minimum_required(VERSION 3.22.1)

# Will be useful to speedup builds on Github Actions
find_program(CCACHE_PROGRAM ccache NO_CACHE)
if(CCACHE_PROGRAM)
	set(CMAKE_C_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
	set(CMAKE_CXX_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
	message(STATUS "Using ccache: ${CCACHE_PROGRAM}")
endif()

# ------ TurtleExec ------

add_subdirectory(turtleexec)

# turtlesdl (MojoSDL) unconditionally exports a target named "mojoexec" (the
# upstream MojoLauncher name for the exec library) in its SDL3sharedTargets.cmake.
# Our exec target is "turtleexec" (which SDL3-shared links below), so provide a
# name-only INTERFACE target with the upstream name to satisfy that export().
# An ALIAS cannot be used here: ALIAS targets are not exportable before CMake 4.5.
if(NOT TARGET mojoexec)
    add_library(mojoexec INTERFACE)
endif()

# ------   GLFW   ------

set(GLFW_BUILD_WAYLAND  OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_X11      OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_ANDROID  ON  CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL        OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS   ON  CACHE BOOL "" FORCE)

add_subdirectory(glfw)

target_compile_options(glfw PRIVATE -Wno-nullability-completeness)

# ------   SDL   ------

set(SDL_SHARED       ON CACHE BOOL "" FORCE)
set(SDL_VIDEO        ON CACHE BOOL "" FORCE)
set(SDL_AUDIO		 ON CACHE BOOL "" FORCE)
set(SDL_STATIC       OFF CACHE BOOL "" FORCE)
set(SDL_CAMERA		 OFF CACHE BOOL "" FORCE)
set(SDL_TESTS		 OFF CACHE BOOL "" FORCE)
set(SDL_EXAMPLES	 OFF CACHE BOOL "" FORCE)
set(SDL3_MAINPROJECT OFF CACHE BOOL "" FORCE)
add_subdirectory(turtlesdl)
target_link_libraries(SDL3-shared PRIVATE turtleexec)

# ----------------------

project("TurtleLauncher")

add_library(turtlert SHARED
        jvm_hooks/emui_iterator_fix_hook.c
        jvm_hooks/java_exec_hooks.c
        jvm_hooks/lwjgl_dlopen_hook.c
        jre_launcher/jre_launcher.c
        jre_launcher/native_library_hook.c
        jre_launcher/elf_hinter.c
        jre_launcher/abort_wait.c
        utils.c
        stdio_is.c
        minibridge.c
)

target_include_directories(turtlert PRIVATE .)
target_link_libraries(turtlert PRIVATE log turtleexec)

add_library(turtleawt SHARED
		awt/awt.c
		awt/awt_window.c
		awt/awt_util.c
		awt/awt_input.c
		awt/awt_clipboard.c
        awt/awt_mapper.c
)

target_link_libraries(turtleawt PRIVATE android log)

add_library(awt_headless SHARED 
	awt_xawt/dummy.c
)

add_library(awt_xawt SHARED
        awt_xawt/xawt_fake.c
)
target_link_libraries(awt_xawt PRIVATE awt_headless)
# ------ Discord Social SDK (token-free Rich Presence) ------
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
