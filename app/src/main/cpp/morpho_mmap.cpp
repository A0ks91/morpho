#include <jni.h>
#include <sys/mman.h>
#include <fcntl.h>
#include <unistd.h>
#include <sys/stat.h>

// ── Tiny registry of mmap'd regions for automatic cleanup ──────────────────
static struct {
    void* addr[16];
    size_t len[16];
    int count = 0;
} g_mmaps;

static void track(void* addr, size_t len) {
    if (g_mmaps.count < 16) {
        g_mmaps.addr[g_mmaps.count] = addr;
        g_mmaps.len[g_mmaps.count]  = len;
        g_mmaps.count++;
    }
}
static void untrack(void* addr) {
    for (int i = 0; i < g_mmaps.count; i++) {
        if (g_mmaps.addr[i] == addr) {
            g_mmaps.addr[i] = g_mmaps.addr[--g_mmaps.count];
            return;
        }
    }
}

extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_parser_BinaryLoader_mmapBinary(JNIEnv* env, jclass, jstring path) {
    const char* nativePath = env->GetStringUTFChars(path, nullptr);
    if (!nativePath) return nullptr;

    int fd = open(nativePath, O_RDONLY);
    if (fd < 0) { env->ReleaseStringUTFChars(path, nativePath); return nullptr; }

    struct stat st{};
    fstat(fd, &st);
    size_t sz = (size_t)st.st_size;

    void* addr = mmap(nullptr, sz, PROT_READ, MAP_SHARED, fd, 0);
    close(fd);
    env->ReleaseStringUTFChars(path, nativePath);

    if (addr == MAP_FAILED) return nullptr;

    // Hint the kernel to page in the entire file asynchronously
    madvise(addr, sz, MADV_SEQUENTIAL | MADV_WILLNEED);
    track(addr, sz);

    return env->NewDirectByteBuffer(addr, (jlong)sz);
}
