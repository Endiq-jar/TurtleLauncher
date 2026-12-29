#ifndef SENTRIX_INDEX_H
#define SENTRIX_INDEX_H

#include "gl.h"

void sentrix_index_invalidate(unsigned int buffer);
void sentrix_index_invalidate_all(void);
void sentrix_index_invalidate_current(void);
void sentrix_index_draw(unsigned int mode, int count, unsigned int type, const void *indices, int basevertex, int instances, int range, unsigned int start, unsigned int end);
void sentrix_index_multi(unsigned int mode, const int *counts, unsigned int type, const void *const *indices, int drawcount, const int *bases);

#endif
