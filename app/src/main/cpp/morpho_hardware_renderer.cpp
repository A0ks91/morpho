#include <jni.h>
#include <android/hardware_buffer.h>

// ── Cached JNI IDs (set from JNI_OnLoad in morpho-native.cpp) ─────────────
extern struct JniCache {
    jclass cls_HardwareBuffer;
    jmethodID mid_fromHardwareBuffer;
    bool ok;
} g_jni;

extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_render_HardwareBufferRenderer_createHardwareBuffer(
    JNIEnv* env, jobject, jint width, jint height) {

#if __ANDROID_API__ >= 26
    const AHardwareBuffer_Desc desc = {
        .width  = (uint32_t)width,
        .height = (uint32_t)height,
        .layers = 1,
        .format = AHARDWAREBUFFER_FORMAT_R8G8B8A8_UNORM,
        .usage  = AHARDWAREBUFFER_USAGE_CPU_WRITE_OFTEN |
                  AHARDWAREBUFFER_USAGE_GPU_SAMPLED_IMAGE,
        .stride = 0, .rfu0 = 0, .rfu1 = 0
    };

    AHardwareBuffer* nativeBuf = nullptr;
    if (AHardwareBuffer_allocate(&desc, &nativeBuf) != 0 || !nativeBuf)
        return nullptr;

    if (!g_jni.ok) return nullptr;
    return env->CallStaticObjectMethod(
        g_jni.cls_HardwareBuffer,
        g_jni.mid_fromHardwareBuffer,
        (jlong)nativeBuf);
#else
    (void)width; (void)height;
    return nullptr;
#endif
}
