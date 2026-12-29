#ifndef SENTRIX_PLATFORM_H
#define SENTRIX_PLATFORM_H

#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif

#include <stddef.h>
#include <stdint.h>
#include <limits.h>
#include <stdarg.h>
#include <stdbool.h>

#if defined(__GNUC__) || defined(__clang__)
#define SENTRIX_API __attribute__((visibility("default")))
#define SENTRIX_UNUSED __attribute__((unused))
#else
#define SENTRIX_API
#define SENTRIX_UNUSED
#endif

#ifdef __ANDROID__
/* The renderer only needs a small, stable Bionic ABI. Keeping these declarations
 * here allows the Zig build to use NDK link stubs without a full SDK installation. */
extern void *malloc(size_t);
extern void *calloc(size_t, size_t);
extern void *realloc(void *, size_t);
extern void free(void *);
extern void *memcpy(void *, const void *, size_t);
extern void *memmove(void *, const void *, size_t);
extern void *memset(void *, int, size_t);
extern int memcmp(const void *, const void *, size_t);
extern size_t strlen(const char *);
extern int strcmp(const char *, const char *);
extern int strncmp(const char *, const char *, size_t);
extern char *strchr(const char *, int);
extern char *strrchr(const char *, int);
extern char *strstr(const char *, const char *);
extern int open(const char *, int, ...);
extern intptr_t read(int, void *, size_t);
extern int close(int);
extern long strtol(const char *, char **, int);
extern int snprintf(char *, size_t, const char *, ...);
extern int vsnprintf(char *, size_t, const char *, va_list);
extern char *getenv(const char *);
typedef int pthread_key_t;
extern int pthread_key_create(pthread_key_t *, void (*)(void *));
extern int pthread_setspecific(pthread_key_t, const void *);
extern void *pthread_getspecific(pthread_key_t);
extern void *dlopen(const char *, int);
extern void *dlsym(void *, const char *);
extern int dlclose(void *);
extern char *dlerror(void);
typedef struct { const char *dli_fname; void *dli_fbase; const char *dli_sname; void *dli_saddr; } Dl_info;
extern int dladdr(const void *, Dl_info *);
#define RTLD_LAZY 1
#define RTLD_NOW 2
#define RTLD_LOCAL 0
#define RTLD_GLOBAL 0x100
#define RTLD_DEFAULT ((void *)0)
#else
#include <stdlib.h>
#include <string.h>
#include <stdio.h>
#include <dlfcn.h>
#include <pthread.h>
#include <fcntl.h>
#include <unistd.h>
#endif

#ifndef SENTRIX_VERSION
#define SENTRIX_VERSION "0.1.0"
#endif

void sentrix_log(const char *message);
int sentrix_config_int(const char *name, int fallback, int minimum, int maximum);
const char *sentrix_config_string(const char *name, const char *fallback);
char *sentrix_copy(const char *source, size_t length);
void sentrix_lock(int *state);
void sentrix_unlock(int *state);

#endif
