#define _GNU_SOURCE

#include <errno.h>
#include <fcntl.h>
#include <jni.h>
#include <linux/limits.h>
#include <stdbool.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/syscall.h>
#include <unistd.h>

#include <mojoexec.h>

#define CPU_LIMIT 256
#define CPU_MASK_WORDS 32
#define FREQ_BUFFER_SIZE 64

static _Thread_local bool big_core_affine;
static bool should_use_affinity;

static unsigned int find_big_core(void) {
    unsigned long max_frequency = 0;
    unsigned int best_core = 0;
    char path[PATH_MAX];
    char value[FREQ_BUFFER_SIZE];

    for (unsigned int core = 0; core < CPU_LIMIT; ++core) {
        snprintf(path, sizeof(path),
                 "/sys/devices/system/cpu/cpu%u/cpufreq/cpuinfo_max_freq", core);
        int fd = open(path, O_RDONLY | O_CLOEXEC);
        if (fd < 0) {
            if (core == 0) return 0;
            break;
        }

        ssize_t count = read(fd, value, sizeof(value) - 1);
        close(fd);
        if (count <= 0) continue;
        value[count] = '\0';

        char *end = NULL;
        unsigned long frequency = strtoul(value, &end, 10);
        if (end != value && frequency > max_frequency) {
            max_frequency = frequency;
            best_core = core;
        }
    }
    return best_core;
}

void mojoexec_make_bigcore_affine(void) {
    if (!should_use_affinity || big_core_affine) return;

    const unsigned int core = find_big_core();
    const unsigned int bits_per_word = (unsigned int)(sizeof(unsigned long) * 8);
    if (core >= CPU_MASK_WORDS * bits_per_word) return;

    unsigned long mask[CPU_MASK_WORDS] = {0};
    mask[core / bits_per_word] |= 1UL << (core % bits_per_word);
    if (syscall(SYS_sched_setaffinity, 0, sizeof(mask), mask) != 0) {
        fprintf(stderr, "Turtle native affinity: sched_setaffinity failed: %s\n", strerror(errno));
        return;
    }
    big_core_affine = true;
}

JNIEXPORT void JNICALL
Java_git_artdeell_mojoexec_MojoExec_setUseBigCoreAffinity(JNIEnv *env, jclass clazz,
                                                           jboolean enable) {
    (void)env;
    (void)clazz;
    should_use_affinity = enable == JNI_TRUE;
}
