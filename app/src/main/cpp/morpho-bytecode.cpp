#include "morpho-bytecode.h"
#include <cstring>
#include <cstdlib>

// ── Arena (stack bump, zero fragmentation) ──────────────────────────────────
template<size_t N>
class BcArena {
    alignas(64) char buf_[N];
    size_t pos_{0};
public:
    void* alloc(size_t sz) {
        size_t next = (pos_ + sz + 7) & ~7;
        if (next > N) return nullptr;
        void* p = buf_ + pos_;
        pos_ = next;
        return p;
    }
    void reset() { pos_ = 0; }
};

// ── Fixed-size writer (same pattern as morpho-compiler) ─────────────────────
class BcWriter {
    char* buf_;
    size_t pos_{0};
    size_t cap_;
public:
    BcWriter(void* buf, size_t cap) : buf_((char*)buf), cap_(cap) {}
    void write(const void* src, size_t sz) {
        size_t next = pos_ + sz;
        if (next <= cap_) { memcpy(buf_ + pos_, src, sz); pos_ = next; }
    }
    template<typename T> void put(T v) { write(&v, sizeof(v)); }
    void putStr(const char* s, uint16_t len) { write(s, len); }
    size_t pos() const { return pos_; }
    char* data() { return buf_; }
    void seek(size_t p) { pos_ = p; }
    void skip(size_t n) { pos_ += n; }
};

// ── Inline helpers for binary IR reading ────────────────────────────────────
static inline int32_t bcReadI32(const uint8_t* d, int& pos) {
    int32_t v; memcpy(&v, d + pos, 4); pos += 4; return v;
}
static inline float bcReadF32(const uint8_t* d, int& pos) {
    float v; memcpy(&v, d + pos, 4); pos += 4; return v;
}
static inline uint8_t bcReadU8(const uint8_t* d, int& pos) {
    return d[pos++];
}
static inline int32_t bcReadVarint(const uint8_t* d, int& pos) {
    uint8_t first = d[pos++];
    switch (first & 0x03) {
        case 0: return first >> 1;
        case 1: {
            int b1 = d[pos++];
            return (first >> 2) | ((b1 & 0x3F) << 6);
        }
        case 2: {
            int b1 = d[pos++];
            int b2 = d[pos++];
            return (first >> 4) | ((b1 & 0x0F) << 12) | (b2 << 4);
        }
        default: return -(first >> 1);
    }
}
static inline int32_t bcReadVarintBE(const uint8_t* d, int& pos) {
    uint8_t first = d[pos++];
    if ((first & 0x80) == 0) return first;
    int32_t v = first & 0x7F;
    int shift = 7;
    while (true) {
        uint8_t b = d[pos++];
        v |= (b & 0x7F) << shift;
        shift += 7;
        if ((b & 0x80) == 0) break;
    }
    return v;
}

// ═══════════════════════════════════════════════════════════════════════════
// COMPILER: binary IR → bytecode
// ═══════════════════════════════════════════════════════════════════════════
// Input: MRPH-format binary IR (from BinaryCompiler.kt)
//   Header: magic(4) + version(4) + poolOffset(4)
//   Nodes: typeStrId(4) + idStrId(4) + flags(4) + w(4) + h(4) + weight(4)
//           + childCount(4) + children... + attrCount(4) + attrs...
//           + interactCount(4) + interact... + accCount(4) + acc...
//   String pool at end.

// Output: Bytecode
//   Header(24) + Instructions(12×N) + String pool
struct BcStringPool {
    int count;
    int totalBytes;
};

// Forward declaration
static int compileNode(const uint8_t* ir, int& pos, BcWriter& w,
                       int& stringBytes, const uint8_t* poolBase);

extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_bytecode_NativeBytecodeInterpreter_nativeCompileBytecode(
    JNIEnv* env, jclass, jobject binaryIr) {

    const auto* data = (const uint8_t*)env->GetDirectBufferAddress(binaryIr);
    if (!data) return nullptr;
    jlong cap = env->GetDirectBufferCapacity(binaryIr);
    if (cap < 16) return nullptr;

    int pos = 0;
    // Verify MRPH magic
    char magic[5] = {0};
    memcpy(magic, data, 4);
    if (strcmp(magic, "MRPH") != 0) return nullptr;

    bcReadI32(data, pos); // skip magic
    int version = bcReadI32(data, pos);
    (void)version;
    int poolOffPos = bcReadI32(data, pos); // offset to string pool

    // We need to count instructions before writing them.
    // First pass: count instructions and string references
    int irSize = (int)cap;
    // String pool starts at poolOffPos
    int poolPos = poolOffPos;
    int poolCount = bcReadI32(data, poolPos);
    int stringBytes = 0;
    for (int i = 0; i < poolCount; i++) {
        int len = bcReadI32(data, poolPos);
        poolPos += len;
        stringBytes += 2 + len; // 2-byte length prefix for our bytecode pool
    }

    // Estimate: each node → 1 instruction + attrs + children
    // Max output is roughly same as input, with 12-byte instructions
    // Use a generous arena
    constexpr size_t BUF_SIZE = 131072;
    static thread_local uint8_t s_buf[BUF_SIZE]; // thread-local ping-pong
    BcWriter w(s_buf, BUF_SIZE);

    // Write header placeholder
    BytecodeHeader hdr;
    memset(&hdr, 0, sizeof(hdr));
    hdr.magic = 0x4D420000; // 'MB'
    hdr.version = 1;
    hdr.poolByteCount = (uint32_t)stringBytes;
    hdr.poolCount = (uint32_t)poolCount;
    w.write(&hdr, sizeof(hdr));

    int instrStart = (int)w.pos();

    // Compile nodes (starting after header: magic(4)+version(4)+poolOffset(4)=12)
    pos = 12;
    int totalStringBytes = 0;
    compileNode(data, pos, w, totalStringBytes, data);

    int instrEnd = (int)w.pos();
    int instrCount = (instrEnd - instrStart) / 12;

    // Write string pool
    int poolOffset = (int)w.pos();
    poolPos = poolOffPos;
    bcReadI32(data, poolPos); // skip pool count (already read above)
    for (int i = 0; i < poolCount; i++) {
        int len = bcReadI32(data, poolPos);
        w.put<uint16_t>((uint16_t)len);
        w.write(data + poolPos, len);
        poolPos += len;
    }

    // Go back and fill header
    hdr.instrCount = (uint32_t)instrCount;
    hdr.poolByteCount = (uint32_t)(w.pos() - poolOffset);
    hdr.poolCount = (uint32_t)poolCount;
    memcpy(s_buf, &hdr, sizeof(hdr));

    return env->NewDirectByteBuffer(s_buf, w.pos());
}

// ── Node compilation (recursive) ────────────────────────────────────────────
// Reads one MRPH node from `ir` at `pos`, writes bytecode instructions to `w`.
static int compileNode(const uint8_t* ir, int& pos, BcWriter& w,
                       int& stringBytes, const uint8_t* poolBase) {
    int base = (int)w.pos();

    int typeId = bcReadI32(ir, pos);
    int idId   = bcReadI32(ir, pos);
    int flags  = bcReadI32(ir, pos);
    int width  = bcReadI32(ir, pos);
    int height = bcReadI32(ir, pos);
    float weight = bcReadF32(ir, pos);

    int childCount = bcReadI32(ir, pos);
    // Children follow immediately
    int childrenStart = pos;
    for (int i = 0; i < childCount; i++) {
        compileNode(ir, pos, w, stringBytes, poolBase);
    }

    int attrCount = bcReadI32(ir, pos);
    // Read attributes into temp arrays for OP_NODE packing
    int attrKeys[64];
    uint32_t attrVals[64];
    uint8_t attrTypes[64];
    int actualAttrs = 0;
    for (int i = 0; i < attrCount; i++) {
        int key = bcReadI32(ir, pos);
        uint8_t type = bcReadU8(ir, pos);
        switch (type) {
            case 1: { // double (store as float bits)
                double dv; memcpy(&dv, ir + pos, 8); pos += 8;
                if (actualAttrs < 64) {
                    attrKeys[actualAttrs] = key;
                    float fv = (float)dv;
                    uint32_t fb; memcpy(&fb, &fv, 4);
                    attrVals[actualAttrs] = fb;
                    attrTypes[actualAttrs] = 3; // float
                    actualAttrs++;
                }
                break;
            }
            case 2: { // boolean
                uint8_t bv = bcReadU8(ir, pos);
                if (actualAttrs < 64) {
                    attrKeys[actualAttrs] = key;
                    attrVals[actualAttrs] = bv;
                    attrTypes[actualAttrs] = 2; // bool
                    actualAttrs++;
                }
                break;
            }
            case 0: { // string
                int strId = bcReadI32(ir, pos);
                if (actualAttrs < 64) {
                    attrKeys[actualAttrs] = key;
                    attrVals[actualAttrs] = (uint32_t)strId;
                    attrTypes[actualAttrs] = 1; // str
                    actualAttrs++;
                }
                break;
            }
            default: break;
        }
    }

    int interactCount = bcReadI32(ir, pos);
    int interactKeys[16];
    int interactVals[16];
    int actualInteracts = 0;
    for (int i = 0; i < interactCount; i++) {
        int k = bcReadI32(ir, pos);
        int v = bcReadI32(ir, pos);
        if (actualInteracts < 16) {
            interactKeys[actualInteracts] = k;
            interactVals[actualInteracts] = v;
            actualInteracts++;
        }
    }

    int accCount = bcReadI32(ir, pos);
    int accKeys[8];
    int accVals[8];
    int actualAcc = 0;
    for (int i = 0; i < accCount; i++) {
        int k = bcReadI32(ir, pos);
        int v = bcReadI32(ir, pos);
        if (actualAcc < 8) {
            accKeys[actualAcc] = k;
            accVals[actualAcc] = v;
            actualAcc++;
        }
    }

    // ── Write OP_NODE ───────────────────────────────────────────────────
    Instruction instr;
    instr.opcode   = OP_CREATE;
    instr.reserved = 0;
    instr.operand1 = (uint16_t)(uint32_t)typeId;
    instr.operand2 = (uint32_t)(uint32_t)idId;
    // operand3: packed flags|childCount|attrCount|interactCount|accCount
    // bits 0-7: flags, bits 8-15: childCount, bits 16-23: attrCount
    // bits 24-27: interactCount, bits 28-31: accCount
    instr.operand3 = ((uint32_t)(uint8_t)flags) |
                     (((uint32_t)(uint8_t)childCount) << 8) |
                     (((uint32_t)(uint8_t)actualAttrs) << 16) |
                     (((uint32_t)(uint8_t)actualInteracts) << 24) |
                     (((uint32_t)(uint8_t)actualAcc) << 28);
    w.write(&instr, sizeof(instr));

    // ── Write attribute instructions ─────────────────────────────────────
    for (int i = 0; i < actualAttrs; i++) {
        Instruction ai;
        ai.reserved = 0;
        ai.operand3 = 0;
        switch (attrTypes[i]) {
            case 1: // str
                ai.opcode = OP_ATTR_STR;
                ai.operand1 = (uint16_t)(uint32_t)attrKeys[i];
                ai.operand2 = attrVals[i];
                break;
            case 2: // bool
                ai.opcode = OP_ATTR_BOOL;
                ai.operand1 = (uint16_t)(uint32_t)attrKeys[i];
                ai.operand2 = attrVals[i];
                break;
            case 3: // float
                ai.opcode = OP_ATTR_FLOAT;
                ai.operand1 = (uint16_t)(uint32_t)attrKeys[i];
                ai.operand2 = attrVals[i];
                break;
            default: // int
                ai.opcode = OP_ATTR_INT;
                ai.operand1 = (uint16_t)(uint32_t)attrKeys[i];
                ai.operand2 = attrVals[i];
                break;
        }
        w.write(&ai, sizeof(ai));
    }

    // ── Write OP_LAYOUT ─────────────────────────────────────────────────
    {
        Instruction li;
        li.opcode   = OP_LAYOUT;
        li.reserved = 0;
        li.operand1 = (uint16_t)(((uint32_t)(uint16_t)width) << 16) |
                      (uint16_t)(uint16_t)height;
        uint32_t wb; memcpy(&wb, &weight, 4);
        li.operand2 = wb;
        li.operand3 = 0; // margins packed (simplified — not in MRPH)
        w.write(&li, sizeof(li));
    }

    // ── Write interaction instructions ───────────────────────────────────
    for (int i = 0; i < actualInteracts; i++) {
        Instruction ii;
        ii.opcode   = OP_INTERACT;
        ii.reserved = 0;
        ii.operand1 = (uint16_t)(uint32_t)interactKeys[i];
        ii.operand2 = (uint32_t)(uint32_t)interactVals[i];
        ii.operand3 = 0;
        w.write(&ii, sizeof(ii));
    }

    // ── Write accessibility instructions ─────────────────────────────────
    for (int i = 0; i < actualAcc; i++) {
        Instruction ai;
        ai.opcode   = OP_ACCESS;
        ai.reserved = 0;
        ai.operand1 = (uint16_t)(uint32_t)accKeys[i];
        ai.operand2 = (uint32_t)(uint32_t)accVals[i];
        ai.operand3 = 0;
        w.write(&ai, sizeof(ai));
    }

    return (int)w.pos() - base;
}

// ═══════════════════════════════════════════════════════════════════════════
// INTERPRETER: bytecode → inflated View tree
// ═══════════════════════════════════════════════════════════════════════════
// Calls back into Java's NativeBytecodeInterpreter via cached JNI IDs.

// ── Cached JNI IDs (populated once) ────────────────────────────────────────
static struct BcJni {
    jclass cls;
    jmethodID mid_createView;
    jmethodID mid_addChild;
    jmethodID mid_setInteraction;
    jmethodID mid_setAccessibility;
    jmethodID mid_setFlags;
    bool ok = false;
} g_bcjni;

static bool ensureBcJni(JNIEnv* env) {
    if (g_bcjni.ok) return true;
    jclass c = env->FindClass("com/morpho/core/bytecode/NativeBytecodeInterpreter");
    if (!c) return false;
    g_bcjni.cls = (jclass)env->NewGlobalRef(c);

    g_bcjni.mid_createView = env->GetStaticMethodID(
        c, "createView",
        "(Landroid/content/Context;IIII[I[I[B)Landroid/view/View;");
    g_bcjni.mid_addChild = env->GetStaticMethodID(
        c, "addChild",
        "(Landroid/view/ViewGroup;Landroid/view/View;IIFI)V");
    g_bcjni.mid_setInteraction = env->GetStaticMethodID(
        c, "setInteraction",
        "(Landroid/view/View;ILjava/lang/String;)V");
    g_bcjni.mid_setAccessibility = env->GetStaticMethodID(
        c, "setAccessibility",
        "(Landroid/view/View;ILjava/lang/String;)V");
    g_bcjni.mid_setFlags = env->GetStaticMethodID(
        c, "setFlags",
        "(Landroid/view/View;I)V");

    g_bcjni.ok = g_bcjni.mid_createView && g_bcjni.mid_addChild;
    return g_bcjni.ok;
}

// ── Max supported values (stack-allocated, no heap) ────────────────────────
static constexpr int MAX_DEPTH = 48;
static constexpr int MAX_ATTRS = 64;

// ── Resolve string from pool (called per string ID by interpreter) ─────────
// Returns a local-ref jstring. Caller must not delete.
static jstring resolveString(JNIEnv* env, int strId,
                             const uint8_t* poolBytes, int poolCount) {
    if (strId < 0 || strId >= poolCount) return nullptr;
    int pos = 0;
    for (int i = 0; i < strId; i++) {
        uint16_t len; memcpy(&len, poolBytes + pos, 2); pos += 2 + len;
    }
    uint16_t len; memcpy(&len, poolBytes + pos, 2); pos += 2;
    return env->NewStringUTF((const char*)(poolBytes + pos));
}

// ── Recursive node interpreter ─────────────────────────────────────────────
// Returns a local-ref View.
static jobject interpretNode(JNIEnv* env, const uint8_t* bc, int& pos,
                             jobject context,
                             const uint8_t* poolBytes, int poolCount) {
    if (!ensureBcJni(env)) return nullptr;

    // Read OP_NODE
    Instruction instr;
    memcpy(&instr, bc + pos, sizeof(instr)); pos += sizeof(instr);
    if (instr.opcode != OP_CREATE) return nullptr;

    int typeStrId   = instr.operand1;
    int idStrId     = (int)instr.operand2;
    int flags       = instr.operand3 & 0xFF;
    int childCount  = (instr.operand3 >> 8) & 0xFF;
    int attrCount   = (instr.operand3 >> 16) & 0xFF;
    int interactCnt = (instr.operand3 >> 24) & 0x0F;
    int accCnt      = (instr.operand3 >> 28) & 0x0F;

    // Collect attributes into C arrays
    int aKeys[MAX_ATTRS];
    int aVals[MAX_ATTRS];
    uint8_t aTypes[MAX_ATTRS];
    int aCount = 0;

    for (int i = 0; i < attrCount && aCount < MAX_ATTRS; i++) {
        Instruction ai;
        memcpy(&ai, bc + pos, sizeof(ai)); pos += sizeof(ai);
        aKeys[aCount] = ai.operand1;
        aVals[aCount] = (int)ai.operand2;
        switch (ai.opcode) {
            case OP_ATTR_INT:   aTypes[aCount] = 0; break;
            case OP_ATTR_STR:   aTypes[aCount] = 1; break;
            case OP_ATTR_BOOL:  aTypes[aCount] = 2; break;
            case OP_ATTR_FLOAT: aTypes[aCount] = 3; break;
            default: continue; // skip unknown
        }
        aCount++;
    }

    // Read layout instruction
    int layoutW = -2, layoutH = -2;
    float layoutWeight = 0;
    int layoutMargins = 0;
    {
        Instruction li;
        memcpy(&li, bc + pos, sizeof(li)); pos += sizeof(li);
        if (li.opcode == OP_LAYOUT) {
            layoutW = (int)(int16_t)(li.operand1 >> 16);
            layoutH = (int)(int16_t)(li.operand1 & 0xFFFF);
            memcpy(&layoutWeight, &li.operand2, 4);
            layoutMargins = (int)li.operand3;
        } else {
            // Not a layout instruction — rewind
            pos -= sizeof(li);
        }
    }

    // Read interactions
    int iKeys[16];
    int iVals[16];
    for (int i = 0; i < interactCnt && i < 16; i++) {
        Instruction ii;
        memcpy(&ii, bc + pos, sizeof(ii)); pos += sizeof(ii);
        iKeys[i] = ii.operand1;
        iVals[i] = (int)ii.operand2;
    }

    // Read accessibility
    int aAccKeys[8];
    int aAccVals[8];
    for (int i = 0; i < accCnt && i < 8; i++) {
        Instruction ai;
        memcpy(&ai, bc + pos, sizeof(ai)); pos += sizeof(ai);
        aAccKeys[i] = ai.operand1;
        aAccVals[i] = (int)ai.operand2;
    }

    // ── Build JNI arrays for the createView call ────────────────────────
    jintArray jKeys = env->NewIntArray(aCount);
    jintArray jVals = env->NewIntArray(aCount);
    jbyteArray jTypes = env->NewByteArray(aCount);
    if (aCount > 0) {
        env->SetIntArrayRegion(jKeys, 0, aCount, (const jint*)aKeys);
        env->SetIntArrayRegion(jVals, 0, aCount, (const jint*)aVals);
        env->SetByteArrayRegion(jTypes, 0, aCount, (const jbyte*)aTypes);
    }

    jstring jType = resolveString(env, typeStrId, poolBytes, poolCount);
    jstring jId   = resolveString(env, idStrId, poolBytes, poolCount);

    jobject view = env->CallStaticObjectMethod(
        g_bcjni.cls, g_bcjni.mid_createView,
        context, jType, jId, flags, layoutW, layoutH, jKeys, jVals, jTypes);

    env->DeleteLocalRef(jKeys);
    env->DeleteLocalRef(jVals);
    env->DeleteLocalRef(jTypes);
    env->DeleteLocalRef(jType);
    env->DeleteLocalRef(jId);

    if (!view) return nullptr;

    // Apply flags
    env->CallStaticVoidMethod(g_bcjni.cls, g_bcjni.mid_setFlags, view, flags);

    // Apply interactions (resolve action string IDs to jstring)
    for (int i = 0; i < interactCnt && i < 16; i++) {
        jstring actionStr = resolveString(env, iVals[i], poolBytes, poolCount);
        env->CallStaticVoidMethod(
            g_bcjni.cls, g_bcjni.mid_setInteraction, view, iKeys[i], actionStr);
        env->DeleteLocalRef(actionStr);
    }

    // Apply accessibility (resolve value string IDs to jstring)
    for (int i = 0; i < accCnt && i < 8; i++) {
        jstring accStr = resolveString(env, aAccVals[i], poolBytes, poolCount);
        env->CallStaticVoidMethod(
            g_bcjni.cls, g_bcjni.mid_setAccessibility, view, aAccKeys[i], accStr);
        env->DeleteLocalRef(accStr);
    }

    // Process children (recursive)
    for (int i = 0; i < childCount; i++) {
        jobject childView = interpretNode(env, bc, pos, context, poolBytes, poolCount);
        if (childView) {
            env->CallStaticVoidMethod(
                g_bcjni.cls, g_bcjni.mid_addChild,
                view, childView, layoutW, layoutH, layoutWeight, layoutMargins);
            env->DeleteLocalRef(childView);
        }
    }

    return view;
}

// ── Main interpreter entry point ───────────────────────────────────────────
extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_bytecode_NativeBytecodeInterpreter_nativeInflateBytecode(
    JNIEnv* env, jclass, jobject bytecode, jobject context) {

    const auto* data = (const uint8_t*)env->GetDirectBufferAddress(bytecode);
    if (!data) return nullptr;
    jlong cap = env->GetDirectBufferCapacity(bytecode);
    if ((unsigned long long)cap < sizeof(BytecodeHeader)) return nullptr;

    // Parse header
    BytecodeHeader hdr;
    memcpy(&hdr, data, sizeof(hdr));
    if (hdr.magic != 0x4D420000) return nullptr;

    const uint8_t* poolBase = data + sizeof(hdr) + hdr.instrCount * sizeof(Instruction);
    int poolCount = (int)hdr.poolCount;

    // Interpret starting at first instruction after header
    int pos = sizeof(BytecodeHeader);
    jobject root = interpretNode(env, data, pos, context, poolBase, poolCount);
    return root;
}
