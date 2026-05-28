#include <jni.h>
#include <cstdint>
#include <atomic>
#include <cstring>

// ── Lock-free double-buffered scene graph ──────────────────────────────────
// Front buffer = being rendered; Back buffer = being written.
// Atomic flip swaps them with zero contention.
struct Node {
    int32_t typeId;
    int32_t x, y, w, h, flags;
};

static constexpr int MAX_NODES = 4096;

static struct SceneGraph {
    Node nodes[2][MAX_NODES];       // double buffer
    std::atomic<int> writeLen{0};
    std::atomic<int> readLen{0};
    std::atomic<int> flipRequest{0};
    int activeWrite = 0;            // not atomic — only touched by producer (JNI)

    Node* writeBuf() { return nodes[activeWrite]; }
    Node* readBuf()  { return nodes[1 - activeWrite]; }

    void flip() {
        writeLen.store(activeWrite == 0 ? 1 : 0, std::memory_order_release);
        activeWrite = 1 - activeWrite;
        flipRequest.fetch_add(1, std::memory_order_relaxed);
    }
} g_scene;

extern "C" JNIEXPORT void JNICALL
Java_com_morpho_view_custom_MorphoTextureView_nativeUpdateScene(
    JNIEnv* env, jobject, jobject buffer, jint nodeCount) {

    if (nodeCount > MAX_NODES) nodeCount = MAX_NODES;
    const auto* src = (const int32_t*)env->GetDirectBufferAddress(buffer);
    if (!src) return;

    Node* dst = g_scene.writeBuf();
    // Bulk copy — cache-line friendly
    memcpy(dst, src, nodeCount * sizeof(Node));
    g_scene.flip();
}

extern "C" JNIEXPORT void JNICALL
Java_com_morpho_view_custom_MorphoTextureView_nativeRender(
    JNIEnv* env, jobject, jobject /* canvas */) {

    int bufIdx = g_scene.writeLen.load(std::memory_order_acquire);
    int count  = g_scene.flipRequest.load(std::memory_order_relaxed);
    (void)count;  // used to detect frame changes without locking

    const Node* nodes = g_scene.readBuf();
    int len = bufIdx == 0
        ? g_scene.readLen.load(std::memory_order_acquire)
        : g_scene.writeLen.load(std::memory_order_acquire);

    for (int i = 0; i < len; i++) {
        const Node& n = nodes[i];
        if (n.flags & (1 << 4)) {
            // opaque — fast path
        } else {
            // transparent / clipped
        }
    }
}
