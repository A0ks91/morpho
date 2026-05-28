#include <jni.h>
#include <pthread.h>
#include <sched.h>
#include <unistd.h>
#include <sys/types.h>
#include <sys/sysinfo.h>
#include <fstream>
#include <algorithm>

// ── Detect big cores on heterogeneous ARM SoCs ─────────────────────────────
// Reads CPU capacity from sysfs; higher capacity = performance core.
static int findPerformanceCore() {
    int bestCore = 0;
    unsigned long maxCap = 0;
    int ncpu = get_nprocs();
    for (int i = 0; i < ncpu; i++) {
        char path[64];
        snprintf(path, sizeof(path),
                 "/sys/devices/system/cpu/cpu%d/cpu_capacity", i);
        std::ifstream f(path);
        unsigned long cap = 0;
        if (f >> cap) {
            if (cap > maxCap) { maxCap = cap; bestCore = i; }
        }
    }
    // Fallback: assume last CPU(s) are big on typical ARM big.LITTLE
    if (maxCap == 0) bestCore = ncpu - 1;
    return bestCore;
}

static int s_perfCore = findPerformanceCore();

extern "C" JNIEXPORT void JNICALL
Java_com_morpho_core_render_NativeEngineBridge_pinToPerformanceCores(
    JNIEnv* env, jobject) {

    cpu_set_t cpuset;
    CPU_ZERO(&cpuset);
    CPU_SET(s_perfCore, &cpuset);

    // Also try to include adjacent cores of the same cluster
    int ncpu = get_nprocs();
    for (int i = s_perfCore - 1; i >= 0; i--) {
        CPU_SET(i, &cpuset);
        // Limit to 2 cores (more can hurt due to migration overhead)
        if (s_perfCore - i >= 2) break;
    }

    sched_setaffinity(gettid(), sizeof(cpu_set_t), &cpuset);
}

extern "C" JNIEXPORT void JNICALL
Java_com_morpho_core_render_NativeEngineBridge_nativeInitEngine(
    JNIEnv* env, jobject) {
    // Pre-touch any global state if needed
}

extern "C" JNIEXPORT void JNICALL
Java_com_morpho_core_render_NativeEngineBridge_nativePushBlueprint(
    JNIEnv* env, jobject, jint typeId, jint x, jint y, jint w, jint h, jint flags) {
    // Push node to native engine's scene graph
    // (implementation depends on render backend)
}
