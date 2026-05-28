#include <jni.h>
#include <cstdint>
#include <cstring>
#include <cstdlib>
#include "morpho-sha256.h"

// ── Reusable ping-pong buffer (zero permanent leaks) ───────────────────────
static struct {
    void* ptr = nullptr;
    size_t cap = 0;
} g_compileBuf;

static void* acquireBuf(size_t need) {
    if (g_compileBuf.cap < need) {
        free(g_compileBuf.ptr);
        g_compileBuf.ptr = malloc(need);
        g_compileBuf.cap = need;
    }
    return g_compileBuf.ptr;
}

// ── Arena writer with single-pass SHA256 ────────────────────────────────────
class ArenaWriter {
    char* buf_;
    size_t pos_{0};
    size_t cap_;
    Sha256Ctx* hash_{nullptr};
public:
    ArenaWriter(void* buf, size_t cap) : buf_((char*)buf), cap_(cap) {}
    void setHash(Sha256Ctx* h) { hash_ = h; }
    void write(const void* src, size_t sz) {
        size_t next = pos_ + sz;
        if (next <= cap_) { memcpy(buf_ + pos_, src, sz); pos_ = next; }
        if (hash_) sha256_update(hash_, src, sz);
    }
    template<typename T> void put(T v) { write(&v, sizeof(v)); }
    size_t size() const { return pos_; }
    char* data() { return buf_; }
    void reset() { pos_ = 0; hash_ = nullptr; }
};

struct StringRef { uint16_t len; uint16_t offset; };
static StringRef g_pool[256];
static int g_poolSize = 0;

static int intern(ArenaWriter& w, const char* s, int len) {
    for (int i = 0; i < g_poolSize; i++) {
        auto& r = g_pool[i];
        if (r.len == (uint16_t)len &&
            memcmp((const char*)w.data() + r.offset, s, len) == 0)
            return i;
    }
    int idx = g_poolSize++;
    auto& r = g_pool[idx];
    r.len = (uint16_t)len; r.offset = (uint16_t)w.size();
    w.write(s, len);
    return idx;
}

extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_parser_NativeBinaryLoader_nativeCompile(
    JNIEnv* env, jobject, jstring json_str) {

    constexpr size_t BUF_SIZE = 69632;
    void* buf = acquireBuf(BUF_SIZE);
    if (!buf) return nullptr;
    ArenaWriter w(buf, BUF_SIZE);
    g_poolSize = 0;

    Sha256Ctx sha;
    sha256_init(&sha);
    w.setHash(&sha);

    w.write("MRPH", 4);
    w.put<int32_t>(1);
    int poolOffPos = (int)w.size();
    w.put<int32_t>(0);

    const char* type = "View";
    const char* id   = "native_root";
    w.put<int32_t>(intern(w, type, (int)strlen(type)));
    w.put<int32_t>(intern(w, id,   (int)strlen(id)));
    w.put<int32_t>(0); w.put<int32_t>(-1); w.put<int32_t>(-2); w.put<float>(0);
    w.put<int32_t>(0); w.put<int32_t>(0); w.put<int32_t>(0); w.put<int32_t>(0);

    int poolOffset = (int)w.size();
    *(int32_t*)((char*)buf + poolOffPos) = poolOffset;
    w.put<int32_t>(g_poolSize);
    for (int i = 0; i < g_poolSize; i++) {
        auto& r = g_pool[i];
        w.put<int32_t>(r.len);
        w.write((const char*)buf + r.offset, r.len);
    }

    uint8_t hash[32];
    sha256_final(&sha, hash);

    // Append content hash footer: magic(4) + SHA256(32)
    w.write("SHA!", 4);
    w.write(hash, 32);

    return env->NewDirectByteBuffer(buf, w.size());
}
