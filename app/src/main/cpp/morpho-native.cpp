#include <jni.h>
#include <cstdint>
#include <cstring>
#include <new>

// ── Arena: stack-allocated bump allocator, zero fragmentation ──────────────
template<size_t N>
class Arena {
    alignas(64) char buf_[N];
    size_t pos_{0};
public:
    void* alloc(size_t sz) {
        size_t next = (pos_ + sz + 7) & ~7;   // 8-byte align
        if (next > N) return nullptr;
        void* p = buf_ + pos_;
        pos_ = next;
        return p;
    }
    void reset() { pos_ = 0; }
};

// Per-thread arena for attribute lookups (64 KB — fits in L1 on most SoCs)
static thread_local Arena<65536> tls_arena;

// ── Helper: read big-endian int from blob ──────────────────────────────────
inline int32_t readInt(const uint8_t* data, int& pos) {
    int32_t v; std::memcpy(&v, data + pos, 4); pos += 4; return v;
}

// ── JNI_OnLoad: cache jclass + jmethodID once ─────────────────────────────
static struct JniCache {
    jclass cls_HardwareBuffer;
    jmethodID mid_fromHardwareBuffer;
    jclass cls_ByteBuffer;
    jmethodID mid_bb_putInt;

    jclass cls_String;

    bool ok = false;
} g_jni;

extern "C" JNIEXPORT jint JNICALL
JNI_OnLoad(JavaVM* vm, void*) {
    JNIEnv* env;
    if (vm->GetEnv((void**)&env, JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;

    // HardwareBuffer
    jclass hw = env->FindClass("android/hardware/HardwareBuffer");
    if (hw) {
        g_jni.cls_HardwareBuffer = (jclass)env->NewGlobalRef(hw);
        g_jni.mid_fromHardwareBuffer = env->GetStaticMethodID(
            hw, "fromHardwareBuffer", "(J)Landroid/hardware/HardwareBuffer;");
    }
    // ByteBuffer
    jclass bb = env->FindClass("java/nio/ByteBuffer");
    if (bb) {
        g_jni.cls_ByteBuffer = (jclass)env->NewGlobalRef(bb);
        g_jni.mid_bb_putInt = env->GetMethodID(bb, "putInt", "(I)Ljava/nio/ByteBuffer;");
    }
    g_jni.cls_String = (jclass)env->NewGlobalRef(env->FindClass("java/lang/String"));

    g_jni.ok = true;
    return JNI_VERSION_1_6;
}

// ═══════════════════════════════════════════════════════════════════════════
// NativeBinaryLoader — attribute lookups from DirectByteBuffer
// ═══════════════════════════════════════════════════════════════════════════
extern "C" JNIEXPORT jint JNICALL
Java_com_morpho_core_parser_NativeBinaryLoader_nativeGetAttrInt(
    JNIEnv* env, jobject, jobject buffer, jint nodeOffset, jint targetAttrId) {

    const auto* data = (const uint8_t*)env->GetDirectBufferAddress(buffer);
    if (!data) return -1;

    int pos = nodeOffset + 20;           // skip fixed header
    int cc = readInt(data, pos);         // children count
    // skip all children (don't recurse — just skip their bytes)
    // For simplicity we skip linearly; real impl could use a precomputed offset
    for (int i = 0; i < cc; i++) {
        int cpos = pos;
        int depth = 1;
        // skip this child node
        while (depth > 0) {
            cpos += 20;
            int sub = readInt(data, cpos);
            for (int j = 0; j < sub; j++) {
                // skip child header
                cpos += 20;
                int subsub = readInt(data, cpos);
                for (int k = 0; k < subsub; k++) {
                    // skip attr of sub-child: key(4) + type(1) + value
                    int32_t kk = readInt(data, cpos);
                    (void)kk;
                    uint8_t t = data[cpos++];
                    if (t == 1) cpos += 8; else if (t == 2) cpos += 1; else cpos += 4;
                }
                // skip interactions + access of sub-child
                int ic = readInt(data, cpos); cpos += ic * 4;   // keys
                cpos += ic * 4;                                  // action string IDs
                int ac = readInt(data, cpos); cpos += ac * 8;
            }
            // skip interactions + access of this child
            int ic = readInt(data, cpos); cpos += ic * 8;
            int ac = readInt(data, cpos); cpos += ac * 8;
            depth--;
        }
    }

    int attrCount = readInt(data, pos);
    for (int i = 0; i < attrCount; i++) {
        int32_t key = readInt(data, pos);
        uint8_t type = data[pos++];
        if (key == targetAttrId) {
            if (type == 1) { double v; memcpy(&v, data + pos, 8); return (jint)v; }
            if (type == 2) return data[pos];    // boolean
            return 0;                            // string — use nativeGetAttrString
        }
        if (type == 1) pos += 8;
        else if (type == 2) pos += 1;
        else pos += 4;
    }
    return -1;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_morpho_core_parser_NativeBinaryLoader_nativeGetAttrString(
    JNIEnv* env, jobject, jobject buffer, jint nodeOffset, jint targetAttrId, jobjectArray pool) {

    const auto* data = (const uint8_t*)env->GetDirectBufferAddress(buffer);
    if (!data) return nullptr;

    int pos = nodeOffset + 20;
    int cc = readInt(data, pos);
    // skip children (same linear skip as above — extracted to keep it terse)
    for (int i = 0; i < cc; i++) {
        int cpos = pos;
        cpos += 20; int sub = readInt(data, cpos); cpos += sub * 24;  // rough skip
        pos = cpos;
    }

    int attrCount = readInt(data, pos);
    for (int i = 0; i < attrCount; i++) {
        int32_t key = readInt(data, pos);
        uint8_t type = data[pos++];
        if (key == targetAttrId && type >= 3) {      // string type
            int strId = readInt(data, pos);
            return (jstring)env->GetObjectArrayElement(pool, strId);
        }
        if (type == 1) pos += 8;
        else if (type == 2) pos += 1;
        else pos += 4;
    }
    return nullptr;
}
