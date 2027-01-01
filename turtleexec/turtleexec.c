//
// Created by maks on 30.06.2026.
//

#include <turtleexec.h>
#include <jni.h>
#include <string.h>
#include <stdlib.h>
#include <driver_helper/nsbypass.h>
#include <dlfcn.h>

#include "utils.h"
#include "paths.h"

turtleexec_renderspec_t turtleexec_renderspec;

const char* turtleexec_native_dir = NULL;
char* native_egl_path = NULL;
bool egl_use_bypass = false;

JNIEXPORT jboolean JNICALL
Java_app_endiq_turtlelauncher_exec_TurtleExec_prepareEgl(JNIEnv *env, jclass clazz, jstring egl_path,
                                               jboolean use_bypass, jboolean use_gles,
                                               jint gles_version) {
    save_jvm_string(env, &native_egl_path, egl_path);
    if(native_egl_path == NULL) return false;
    if(use_bypass && !get_primary_namespace()) return false;
    egl_use_bypass = use_bypass;
    void* preload_handle = turtleexec_acq_egl_handle();
    if(!preload_handle) {
        printf("TurtleExec: Failed to load EGL: %s\n", dlerror());
        return false;
    }
    printf("TurtleExec: Loaded EGL %s (turtleexec namespace: %b)\n", native_egl_path, egl_use_bypass);
    turtleexec_renderspec.force_gles_context = use_gles;
    turtleexec_renderspec.override_major_version = gles_version;
    return true;
}

JNIEXPORT void JNICALL
Java_app_endiq_turtlelauncher_exec_TurtleExec_setNativeLibraryDir(JNIEnv *env, jclass clazz, jstring dir) {
    save_jvm_string(env, (char **) &turtleexec_native_dir, dir);
    return;
}

JNIEXPORT void JNICALL
Java_app_endiq_turtlelauncher_exec_TurtleExec_setDisplayParams(JNIEnv *env, jclass clazz, jint width,
                                                     jint height, jfloat hz) {
    // TODO: implement setDisplayParams()
    turtleexec_renderspec.disp_width = width;
    turtleexec_renderspec.disp_height = height;
    turtleexec_renderspec.disp_hz = hz;
}

void* turtleexec_acq_egl_handle() {
    int flags = RTLD_LOCAL | RTLD_NOW;
    if(egl_use_bypass) {
        struct android_namespace_t* ns = get_primary_namespace();
        if(ns == NULL) return NULL;
        return linker_ns_dlopen(ns, native_egl_path, flags);
    }
    else return dlopen(native_egl_path, flags);
}

