// Compatibility shim: turtlesdl (MojoSDL, a git submodule that cannot be
// patched here) includes <mojoexec.h> and calls the upstream MojoLauncher
// exec symbols. Our exec library provides the same API under turtleexec_*
// names (see turtleexec.h), so map the upstream names onto them.
#ifndef MOJOEXEC_H
#define MOJOEXEC_H

#include "turtleexec.h"

#define mojoexec_acq_egl_handle turtleexec_acq_egl_handle
#define mojoexec_acq_vulkan_handle turtleexec_acq_vulkan_handle
#define mojoexec_make_bigcore_affine turtleexec_make_bigcore_affine

#endif // MOJOEXEC_H
