//
// Deferred LWJGL hook installation for SDL-era Minecraft.
// Adapted from MojoLauncher native_library_hook.c (GPL-3.0), commit
// 335bc6047edbf40247595bc12ba24c6944723cae: install the LWJGL hooks when
// liblwjgl.so is loaded, not during the earlier JNI_OnLoad phase when LWJGL
// classes may not yet be visible to the game class loader.
//
#include <dlfcn.h>
#include <jni.h>
#include <stdbool.h>
#include <string.h>

#include "logger/logger.h"
#include "utils.h"

static bool lwjgl_hooks_installed = false;

typedef jboolean (*NativeLibrariesLoad)(
    JNIEnv *env, jclass cls, jobject lib, jstring name,
    jboolean isBuiltin, jboolean throwExceptionIfFail);
typedef jboolean (*NativeLibrariesLoadJdk17)(
    JNIEnv *env, jclass cls, jobject lib, jstring name,
    jboolean isBuiltin, jboolean isJNI, jboolean throwExceptionIfFail);
typedef void (*ClassLoaderNativeLibraryLoad)(
    JNIEnv *env, jobject self, jstring name, jboolean isBuiltin);

static union {
    NativeLibrariesLoad jdk21;
    NativeLibrariesLoadJdk17 jdk17;
    ClassLoaderNativeLibraryLoad jdk8;
    void *generic;
} original_load;

static void onNativeLibraryLoading(JNIEnv *env, const char *name) {
    const char *filename = strrchr(name, '/');
    filename = filename == NULL ? name : filename + 1;
    if (!lwjgl_hooks_installed && strcmp(filename, "liblwjgl.so") == 0) {
        // Set the guard before registering natives so any class loading triggered
        // by registration cannot recursively try to install the hooks again.
        lwjgl_hooks_installed = true;
        LOG_TO_I("NativeLibraryHook: liblwjgl.so is loading; installing LWJGL hooks");
        installLwjglDlopenHook(env);
        installEMUIIteratorMititgation(env);
    }
}

#define INTERCEPT_NATIVE_LOAD(declaration, result_return) \
    do { \
        const char *library_name = (*env)->GetStringUTFChars(env, name, NULL); \
        if (library_name != NULL) { \
            onNativeLibraryLoading(env, library_name); \
            (*env)->ReleaseStringUTFChars(env, name, library_name); \
        } \
        declaration \
        result_return \
    } while (0)

static jboolean hookedNativeLibrariesLoad(
    JNIEnv *env, jclass cls, jobject lib, jstring name,
    jboolean isBuiltin, jboolean throwExceptionIfFail) {
    INTERCEPT_NATIVE_LOAD(
        jboolean result = original_load.jdk21(env, cls, lib, name, isBuiltin, throwExceptionIfFail);,
        return result;)
}

static jboolean hookedNativeLibrariesLoadJdk17(
    JNIEnv *env, jclass cls, jobject lib, jstring name,
    jboolean isBuiltin, jboolean isJNI, jboolean throwExceptionIfFail) {
    INTERCEPT_NATIVE_LOAD(
        jboolean result = original_load.jdk17(env, cls, lib, name, isBuiltin, isJNI, throwExceptionIfFail);,
        return result;)
}

static void hookedClassLoaderNativeLibraryLoad(
    JNIEnv *env, jobject self, jstring name, jboolean isBuiltin) {
    INTERCEPT_NATIVE_LOAD(
        original_load.jdk8(env, self, name, isBuiltin);,
        return;)
}

static bool hasMethod(JNIEnv *env, jclass cls, const char *signature, JNINativeMethod *method) {
    jmethodID target = (*env)->GetStaticMethodID(env, cls, method->name, signature);
    if (target != NULL) {
        method->signature = (char *) signature;
        return true;
    }
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    return false;
}

bool installNativeLibraryLoadHook(JNIEnv *env) {
    void *libjava = dlopen("libjava.so", RTLD_NOW | RTLD_NOLOAD);
    if (libjava == NULL) {
        LOG_TO_W("NativeLibraryHook: libjava.so is unavailable; deferred LWJGL hooks not installed");
        return false;
    }

    jclass target_class = (*env)->FindClass(env, "jdk/internal/loader/NativeLibraries");
    if (target_class == NULL) {
        if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
        target_class = (*env)->FindClass(env, "java/lang/ClassLoader$NativeLibrary");
        if (target_class == NULL) {
            if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
            LOG_TO_W("NativeLibraryHook: no supported native library loader class found");
            dlclose(libjava);
            return false;
        }

        JNINativeMethod method = {
            .name = "load",
            .signature = "(Ljava/lang/String;Z)V",
            .fnPtr = (void *) hookedClassLoaderNativeLibraryLoad
        };
        original_load.jdk8 = (ClassLoaderNativeLibraryLoad) dlsym(
            libjava, "Java_java_lang_ClassLoader_00024NativeLibrary_load");
        if (original_load.jdk8 == NULL ||
            (*env)->RegisterNatives(env, target_class, &method, 1) != JNI_OK) {
            if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
            LOG_TO_W("NativeLibraryHook: failed to hook Java 8 native library loading");
            dlclose(libjava);
            return false;
        }
    } else {
        JNINativeMethod method = {
            .name = "load",
            .signature = NULL,
            .fnPtr = NULL
        };
        original_load.generic = dlsym(libjava, "Java_jdk_internal_loader_NativeLibraries_load");
        if (original_load.generic == NULL) {
            LOG_TO_W("NativeLibraryHook: NativeLibraries.load symbol not found");
            dlclose(libjava);
            return false;
        }

        if (hasMethod(env, target_class,
                "(Ljdk/internal/loader/NativeLibraries$NativeLibraryImpl;Ljava/lang/String;ZZZ)Z", &method)) {
            method.fnPtr = (void *) hookedNativeLibrariesLoadJdk17;
            original_load.jdk17 = (NativeLibrariesLoadJdk17) original_load.generic;
        } else if (hasMethod(env, target_class,
                "(Ljdk/internal/loader/NativeLibraries$NativeLibraryImpl;Ljava/lang/String;ZZ)Z", &method)) {
            method.fnPtr = (void *) hookedNativeLibrariesLoad;
            original_load.jdk21 = (NativeLibrariesLoad) original_load.generic;
        } else {
            LOG_TO_W("NativeLibraryHook: unsupported NativeLibraries.load signature");
            dlclose(libjava);
            return false;
        }

        if ((*env)->RegisterNatives(env, target_class, &method, 1) != JNI_OK) {
            if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
            LOG_TO_W("NativeLibraryHook: failed to register NativeLibraries.load hook");
            dlclose(libjava);
            return false;
        }
    }

    dlclose(libjava);
    LOG_TO_I("NativeLibraryHook: installed deferred LWJGL hook trigger");
    return true;
}
