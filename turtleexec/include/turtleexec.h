//
// Created by maks on 30.06.2026.
//

#include <stdbool.h>

#ifndef POJAVLAUNCHER_TURTLEEXEC_H
#define POJAVLAUNCHER_TURTLEEXEC_H


typedef struct {
    int force_gles_context;
    int override_major_version;
    int disp_width;
    int disp_height;
    float disp_hz;
} turtleexec_renderspec_t;

extern turtleexec_renderspec_t turtleexec_renderspec;

extern const char* turtleexec_native_dir;
void* turtleexec_acq_vulkan_handle();
void* turtleexec_acq_egl_handle();
void turtleexec_make_bigcore_affine();

#endif //POJAVLAUNCHER_TURTLEEXEC_H
