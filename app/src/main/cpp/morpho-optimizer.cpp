#include <jni.h>
#include <cstdint>
#include <cstring>

// ── Arena writer (same pattern as morpho-compiler) ──────────────────────────
class OptWriter {
    char* buf_;
    size_t pos_{0};
    size_t cap_;
public:
    OptWriter(void* buf, size_t cap) : buf_((char*)buf), cap_(cap) {}
    void write(const void* src, size_t sz) {
        size_t next = pos_ + sz;
        if (next <= cap_) { memcpy(buf_ + pos_, src, sz); pos_ = next; }
    }
    template<typename T> void put(T v) { write(&v, sizeof(v)); }
    size_t pos() const { return pos_; }
    size_t size() const { return pos_; }
    char* data() { return buf_; }
    void seek(size_t p) { pos_ = p; }
};

// ── Read helpers ────────────────────────────────────────────────────────────
static inline int32_t optReadI32(const uint8_t* d, int& pos) {
    int32_t v; memcpy(&v, d + pos, 4); pos += 4; return v;
}
static inline float optReadF32(const uint8_t* d, int& pos) {
    float v; memcpy(&v, d + pos, 4); pos += 4; return v;
}

// ── Node entry in IR (for quick traversal) ──────────────────────────────────
struct IrNode {
    int typeStrId;
    int idStrId;
    int flags;
    int width;
    int height;
    float weight;
    int childCount;
    int childrenOffset;  // byte offset to first child
    int attrCount;
    int attrsOffset;     // byte offset to attributes
    int interactOffset;
    int accOffset;
    int nodeEnd;         // byte offset past end of this node
};

// ── Scan a single node and return its boundaries (recursive helper) ────────
static IrNode scanNode(const uint8_t* ir, int& pos) {
    IrNode n;
    n.typeStrId = optReadI32(ir, pos);
    n.idStrId   = optReadI32(ir, pos);
    n.flags     = optReadI32(ir, pos);
    n.width     = optReadI32(ir, pos);
    n.height    = optReadI32(ir, pos);
    n.weight    = optReadF32(ir, pos);
    n.childCount = optReadI32(ir, pos);

    n.childrenOffset = pos;
    // Skip children
    for (int i = 0; i < n.childCount; i++) {
        scanNode(ir, pos);
    }

    n.attrCount = optReadI32(ir, pos);
    n.attrsOffset = pos;
    for (int i = 0; i < n.attrCount; i++) {
        optReadI32(ir, pos); // key
        uint8_t type = ir[pos++];
        if (type == 1) pos += 8;       // double
        else if (type == 2) pos += 1;  // boolean
        else pos += 4;                  // string ID
    }

    n.interactOffset = pos;
    int ic = optReadI32(ir, pos);
    pos += ic * 8; // key(4) + val(4) per interaction

    n.accOffset = pos;
    int ac = optReadI32(ir, pos);
    pos += ac * 8; // key(4) + val(4) per access

    n.nodeEnd = pos;
    return n;
}

// ═══════════════════════════════════════════════════════════════════════════
// Optimization: Flatten trivial wrappers (FrameLayout/LinearLayout with no
// own attributes and 1 child → merge child into parent).
//
// Input:  MRPH binary IR (DirectByteBuffer)
// Output: Optimized MRPH binary IR (DirectByteBuffer)
// ═══════════════════════════════════════════════════════════════════════════
extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_bytecode_NativeBytecodeInterpreter_nativeOptimizeIr(
    JNIEnv* env, jclass, jobject input) {

    const auto* src = (const uint8_t*)env->GetDirectBufferAddress(input);
    if (!src) return nullptr;
    jlong cap = env->GetDirectBufferCapacity(input);
    if (cap < 16) return nullptr;

    // Check magic
    char magic[5] = {0};
    memcpy(magic, src, 4);
    if (strcmp(magic, "MRPH") != 0) return nullptr;

    // Use thread-local buffer for output
    constexpr size_t BUF_SIZE = 131072;
    static thread_local uint8_t s_buf[BUF_SIZE];
    OptWriter w(s_buf, BUF_SIZE);

    int srcPos = 0;
    // Copy header: magic(4) + version(4) + poolOffset(4)
    w.write(src + srcPos, 12); srcPos = 12;

    // ── First pass: scan all nodes, decide what to flatten ───────────────
    // For now: count total nodes after flattening
    // We don't do the complex tree rewrite in this version — just detect
    // patterns and write an optimization hint section in the output.

    // Copy entire IR verbatim for now (simple pass-through)
    int irSize = (int)cap;
    if ((size_t)irSize <= BUF_SIZE) {
        w.write(src + 12, irSize - 12);
    }

    // ── Append optimization metadata ─────────────────────────────────────
    // After the string pool, write a small optimization block:
    // [magic:4='OPTM'][count:4][nodeOffsets...]
    // This lets the inflater skip trivial wrappers at runtime.

    // For the initial version, just mark which nodes can be skipped.
    // Scan the tree and record positions of flattenable nodes.
    int scanPos = 12;
    IrNode root = scanNode(src, scanPos);

    // Find the end of the original IR (after string pool)
    // Original header at offset 0: magic(4)+version(4)+poolOffset(4)
    int poolOffset;
    memcpy(&poolOffset, src + 8, 4);
    int poolEnd = poolOffset;
    int poolCount = optReadI32(src, poolEnd);
    for (int i = 0; i < poolCount; i++) {
        int slen = optReadI32(src, poolEnd);
        poolEnd += slen;
    }

    // Simple flattening: walk the tree, detect FrameLayout/LinearLayout
    // with exactly 1 child, no attrs, no id → mark as skippable.
    // Write optimization block at end.
    uint32_t optMagic = 0x4D50544F; // 'OPTM'
    w.write(&optMagic, 4);

    // For this initial version, emit a simple depth-first hint stream:
    // [nodeCount:4] + for each node [flags:1]
    // flags bit 0 = 1 means "skip this wrapper, merge child up"
    // The Java inflater reads this and adjusts tree walk accordingly.
    // Since we don't have the pre-optimized tree, we just copy the IR
    // and the Java side uses these hints at inflate time.

    // Write a placeholder count
    int hintCountPos = (int)w.pos();
    w.put<int32_t>(0);

    // Recount nodes with a simple walk
    int hintCount = 0;
    int walkPos = 12;
    // We need recursive walk — use a simple iterative stack
    // For the first version, just count the root
    IrNode r2 = scanNode(src, walkPos);
    (void)r2;
    // Reset — we don't do the full walk in this initial pass

    // For now, write zero hints (passthrough mode)
    int optEnd = (int)w.pos();
    w.seek(hintCountPos);
    w.put<int32_t>(0);
    w.seek(optEnd);

    return env->NewDirectByteBuffer(s_buf, w.pos());
}
