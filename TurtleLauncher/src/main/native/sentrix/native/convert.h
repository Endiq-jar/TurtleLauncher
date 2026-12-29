#ifndef SENTRIX_CONVERT_H
#define SENTRIX_CONVERT_H
#include <stddef.h>

/* Returns a malloc'd copy of a GLSL source with desktop GLSL's implicit
 * conversions (int -> float, int -> uint) written out, or NULL when nothing
 * had to change or the source could not be processed. */
char *sentrix_explicit_conversions(const char *source);

#endif
