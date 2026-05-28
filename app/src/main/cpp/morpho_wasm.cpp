#include <jni.h>
#include "wasm3.h"
#include <android/log.h>

#define LOGT "MorphoWasm"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOGT, __VA_ARGS__)

// ── Reusable Wasm environment (avoids recreate per call) ───────────────────
static struct {
    IM3Environment env   = nullptr;
    IM3Runtime     rt    = nullptr;
    bool           ready = false;
} g_wasm;

static bool ensureWasm() {
    if (g_wasm.ready) return true;
    if (!g_wasm.env) {
        g_wasm.env = m3_NewEnvironment();
        if (!g_wasm.env) { LOGE("m3_NewEnvironment failed"); return false; }
    }
    if (!g_wasm.rt) {
        g_wasm.rt = m3_NewRuntime(g_wasm.env, 64 * 1024, nullptr);
        if (!g_wasm.rt) { LOGE("m3_NewRuntime failed"); return false; }
    }
    g_wasm.ready = true;
    return true;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_morpho_core_runtime_WasmRuntime_executeStateUpdate(
    JNIEnv* env, jobject, jbyteArray wasmBytes) {

    if (!ensureWasm()) return -1;

    jsize len = env->GetArrayLength(wasmBytes);
    jbyte* bytes = env->GetByteArrayElements(wasmBytes, nullptr);
    if (!bytes) return -2;

    IM3Module module;
    M3Result res = m3_ParseModule(g_wasm.env, &module, (uint8_t*)bytes, len);
    env->ReleaseByteArrayElements(wasmBytes, bytes, JNI_ABORT);

    if (res) { LOGE("ParseModule: %s", res); return -3; }

    res = m3_LoadModule(g_wasm.rt, module);
    if (res) { LOGE("LoadModule: %s", res); return -4; }

    IM3Function func;
    res = m3_FindFunction(&func, g_wasm.rt, "update_state");
    if (res) { LOGE("FindFunction: %s", res); return -5; }

    res = m3_CallV(func);
    if (res) { LOGE("CallV: %s", res); return -6; }

    return 0;
}
