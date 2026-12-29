#include "backend.h"

static void *egl_handle;
static void *gles_handle;
static void *gles2_handle;
static void *log_handle SENTRIX_UNUSED;
static int backend_lock;
static int backend_ready;
static int log_lock SENTRIX_UNUSED;
static int tls_lock;
static int tls_ready;
static pthread_key_t gl_error_key;
static pthread_key_t current_context_key;

static void initialize_tls(void) {
    if (__atomic_load_n(&tls_ready, __ATOMIC_ACQUIRE)) return;
    sentrix_lock(&tls_lock);
    if (!tls_ready) {
        if (pthread_key_create(&gl_error_key, NULL) == 0 && pthread_key_create(&current_context_key, NULL) == 0) __atomic_store_n(&tls_ready, 1, __ATOMIC_RELEASE);
    }
    sentrix_unlock(&tls_lock);
}

static void *open_library(const char *name) {
    return name && name[0] ? dlopen(name, RTLD_NOW | RTLD_LOCAL) : NULL;
}

static int unsafe_backend_name(const char *name) {
    return name && (strstr(name, "libsentrix") || strstr(name, "Sentrix"));
}

static void initialize_backend(void) {
    const char *egl_name;
    const char *gles_name;
    if (__atomic_load_n(&backend_ready, __ATOMIC_ACQUIRE)) return;
    sentrix_lock(&backend_lock);
    if (!backend_ready) {
        egl_name = sentrix_config_string("SENTRIX_EGL", "libEGL.so");
        if (unsafe_backend_name(egl_name)) egl_name = "libEGL.so";
        egl_handle = open_library(egl_name);
#ifndef __ANDROID__
        if (!egl_handle && strcmp(egl_name, "libEGL.so.1") != 0) egl_handle = open_library("libEGL.so.1");
#endif
        gles_name = sentrix_config_string("SENTRIX_GLES", "libGLESv3.so");
        if (unsafe_backend_name(gles_name)) gles_name = "libGLESv3.so";
        gles_handle = open_library(gles_name);
        if (!gles_handle) gles_handle = open_library("libGLESv3.so");
        if (!gles_handle) gles_handle = open_library("libGLESv2.so");
#ifndef __ANDROID__
        if (!gles_handle) gles_handle = open_library("libGLESv2.so.2");
#endif
        if (gles_handle && strcmp(gles_name, "libGLESv3.so") == 0) gles2_handle = open_library("libGLESv2.so");
        __atomic_store_n(&backend_ready, 1, __ATOMIC_RELEASE);
    }
    sentrix_unlock(&backend_lock);
}

void *sentrix_backend_egl_proc(void) {
    static void *cached;
    void *result = __atomic_load_n(&cached, __ATOMIC_ACQUIRE);
    if (result) return result;
    initialize_backend();
    if (!egl_handle) return NULL;
    result = dlsym(egl_handle, "eglGetProcAddress");
    if (result) __atomic_store_n(&cached, result, __ATOMIC_RELEASE);
    return result;
}

void *sentrix_backend_egl(const char *name) {
    void *result;
    typedef void (*proc_fn)(void);
    typedef proc_fn (*get_proc_fn)(const char *);
    get_proc_fn get_proc;
    if (!name || !name[0]) return NULL;
    initialize_backend();
    if (!egl_handle) return NULL;
    result = dlsym(egl_handle, name);
    if (result) return result;
    get_proc = (get_proc_fn)sentrix_backend_egl_proc();
    return get_proc ? (void *)get_proc(name) : NULL;
}

void *sentrix_backend_host_gl(const char *name) {
    void *result;
    typedef void (*proc_fn)(void);
    typedef proc_fn (*get_proc_fn)(const char *);
    get_proc_fn get_proc;
    if (!name || !name[0]) return NULL;
    initialize_backend();
    if (gles_handle) {
        result = dlsym(gles_handle, name);
        if (result) return result;
    }
    if (gles2_handle) {
        result = dlsym(gles2_handle, name);
        if (result) return result;
    }
    get_proc = (get_proc_fn)sentrix_backend_egl_proc();
    result = get_proc ? (void *)get_proc(name) : NULL;
    if (result && result == sentrix_lookup(name)) return NULL;
    return result;
}

void *sentrix_backend_gl(const char *name) {
    void *legacy;
    if (!name || !name[0]) return NULL;
    if (sentrix_legacy_mode()) { legacy=sentrix_legacy_call(name); if(legacy) return legacy; }
    return sentrix_backend_host_gl(name);
}

void *sentrix_gl_resolve(const char *name, void **slot) {
    void *result;
    if (sentrix_legacy_mode()) return sentrix_backend_gl(name);
    result = __atomic_load_n(slot, __ATOMIC_ACQUIRE);
    if (!result) {
        result = sentrix_backend_gl(name);
        if (result) __atomic_store_n(slot, result, __ATOMIC_RELEASE);
    }
    return result;
}

void *sentrix_egl_resolve(const char *name, void **slot) {
    void *result = __atomic_load_n(slot, __ATOMIC_ACQUIRE);
    if (!result) {
        result = sentrix_backend_egl(name);
        if (result) __atomic_store_n(slot, result, __ATOMIC_RELEASE);
    }
    return result;
}

void sentrix_set_gl_error(unsigned int error) {
    initialize_tls();
    if (tls_ready && !pthread_getspecific(gl_error_key)) pthread_setspecific(gl_error_key, (void *)(uintptr_t)error);
}

unsigned int sentrix_take_gl_error(void) {
    unsigned int error;
    initialize_tls();
    if (!tls_ready) return 0;
    error = (unsigned int)(uintptr_t)pthread_getspecific(gl_error_key);
    pthread_setspecific(gl_error_key, NULL);
    return error;
}

void *sentrix_current_context(void) { initialize_tls(); return tls_ready ? pthread_getspecific(current_context_key) : NULL; }
void sentrix_set_current_context(void *context) { initialize_tls(); if (tls_ready) pthread_setspecific(current_context_key, context); }

void sentrix_lock(int *state) {
    while (__atomic_exchange_n(state, 1, __ATOMIC_ACQUIRE)) {
#if defined(__i386__) || defined(__x86_64__)
        __asm__ __volatile__("pause");
#elif defined(__aarch64__) || defined(__arm__)
        __asm__ __volatile__("yield");
#endif
    }
}

void sentrix_unlock(int *state) { __atomic_store_n(state, 0, __ATOMIC_RELEASE); }

char *sentrix_copy(const char *source, size_t length) {
    char *copy;
    if (!source || length == SIZE_MAX) return NULL;
    copy = (char *)malloc(length + 1);
    if (copy) { memcpy(copy, source, length); copy[length] = '\0'; }
    return copy;
}

const char *sentrix_config_string(const char *name, const char *fallback) {
    const char *value = getenv(name);
    return value && value[0] ? value : fallback;
}

int sentrix_config_int(const char *name, int fallback, int minimum, int maximum) {
    const char *value = getenv(name);
    char *end = NULL;
    long parsed;
    if (!value || !value[0]) return fallback;
    parsed = strtol(value, &end, 10);
    if (end == value || (end && *end != '\0') || parsed < minimum || parsed > maximum) return fallback;
    return (int)parsed;
}

void sentrix_log(const char *message) {
    const char *debug = getenv("SENTRIX_DEBUG");
    if (!debug || strcmp(debug, "1") != 0) return;
#ifdef __ANDROID__
    typedef int (*log_fn)(int, const char *, const char *, ...);
    log_fn print;
    if (!log_handle) {
        sentrix_lock(&log_lock);
        if (!log_handle) log_handle = open_library("liblog.so");
        sentrix_unlock(&log_lock);
    }
    print = log_handle ? (log_fn)dlsym(log_handle, "__android_log_print") : NULL;
    if (print) print(4, "Sentrix", "%s", message);
#else
    fprintf(stderr, "Sentrix: %s\n", message);
#endif
}

SENTRIX_API const char *sentrix_version(void) { return SENTRIX_VERSION; }
SENTRIX_API const char *sentrix_profile(void) { return sentrix_config_string("SENTRIX_PROFILE", "low"); }
