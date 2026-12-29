#ifndef SENTRIX_BACKEND_H
#define SENTRIX_BACKEND_H

#include "platform.h"

void *sentrix_backend_egl(const char *name);
void *sentrix_backend_gl(const char *name);
void *sentrix_backend_host_gl(const char *name);
void *sentrix_backend_egl_proc(void);
int sentrix_legacy_mode(void);
int sentrix_mc_version_is_legacy(const char *value);
void sentrix_legacy_note_lookup(const char *name);
void *sentrix_legacy_lookup(const char *name);
void *sentrix_legacy_call(const char *name);
void *sentrix_legacy_forward_lookup(const char *name);
void sentrix_legacy_context_ready(void);
const char *sentrix_version(void);
void *sentrix_gl_resolve(const char *name, void **slot);
void *sentrix_egl_resolve(const char *name, void **slot);
void *sentrix_lookup(const char *name);
void *sentrix_forward_gl_lookup(const char *name);
void *sentrix_forward_egl_lookup(const char *name);
void *sentrix_special_gl_lookup(const char *name);
void *sentrix_special_egl_lookup(const char *name);
void sentrix_set_gl_error(unsigned int error);
unsigned int sentrix_take_gl_error(void);
void sentrix_disable_srgb_encode(void);
void *sentrix_current_context(void);
void sentrix_set_current_context(void *context);

#endif
