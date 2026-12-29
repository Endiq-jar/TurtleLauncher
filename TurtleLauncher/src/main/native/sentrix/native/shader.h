#ifndef SENTRIX_SHADER_H
#define SENTRIX_SHADER_H

#include "platform.h"

typedef struct SentrixBinding {
    char name[64];
    unsigned int location;
} SentrixBinding;

typedef struct SentrixShaderOptions {
    unsigned int stage;
    const SentrixBinding *bindings;
    size_t binding_count;
} SentrixShaderOptions;

char *sentrix_translate_shader(const char *source, size_t length, const SentrixShaderOptions *options);
void sentrix_shader_init(unsigned int shader, unsigned int stage);
void sentrix_shader_delete(unsigned int shader);
void sentrix_shader_source(unsigned int shader, const char *source, size_t length);
const char *sentrix_shader_original(unsigned int shader, size_t *length);
char *sentrix_shader_original_copy(unsigned int shader, size_t *length);
unsigned int sentrix_shader_stage(unsigned int shader);
void sentrix_program_create(unsigned int program);
void sentrix_program_delete(unsigned int program);
void sentrix_program_attach(unsigned int program, unsigned int shader);
void sentrix_program_detach(unsigned int program, unsigned int shader);
void sentrix_program_bind(unsigned int program, unsigned int location, const char *name);
int sentrix_program_binding(unsigned int program, const char *name);
void sentrix_program_link_prepare(unsigned int program);

#endif
