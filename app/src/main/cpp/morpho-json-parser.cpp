#include <jni.h>
#include <cstdint>
#include <cstring>
#include <cstdlib>
#include "morpho-sha256.h"

// ── Ping-pong buffer (reused, same pattern as morpho-compiler) ──────────────
static struct {
    void* ptr = nullptr;
    size_t cap = 0;
} g_jsonBuf;

static void* acquireJsonBuf(size_t need) {
    if (g_jsonBuf.cap < need) {
        free(g_jsonBuf.ptr);
        g_jsonBuf.ptr = malloc(need);
        g_jsonBuf.cap = need;
    }
    return g_jsonBuf.ptr;
}

// ── Arena writer with optional single-pass SHA256 ───────────────────────────
class JsonWriter {
    char* buf_;
    size_t pos_{0};
    size_t cap_;
    Sha256Ctx* hash_{nullptr};
public:
    JsonWriter(void* buf, size_t cap) : buf_((char*)buf), cap_(cap) {}
    void setHash(Sha256Ctx* h) { hash_ = h; }
    void write(const void* src, size_t sz) {
        size_t next = pos_ + sz;
        if (next <= cap_) { memcpy(buf_ + pos_, src, sz); pos_ = next; }
        if (hash_) sha256_update(hash_, src, sz);
    }
    template<typename T> void put(T v) { write(&v, sizeof(v)); }
    size_t pos() const { return pos_; }
    char* data() { return buf_; }
    void seek(size_t p) { pos_ = p; }
    void skip(size_t n) { pos_ += n; }
};

// ── String interning pool ────────────────────────────────────────────────────
struct JStringRef { uint16_t len; uint16_t offset; };
static JStringRef g_jpool[256];
static int g_jpoolSize = 0;

static int jintern(JsonWriter& w, const char* s, int len) {
    for (int i = 0; i < g_jpoolSize; i++) {
        auto& r = g_jpool[i];
        if (r.len == (uint16_t)len &&
            memcmp((const char*)w.data() + r.offset, s, len) == 0)
            return i;
    }
    int idx = g_jpoolSize++;
    auto& r = g_jpool[idx];
    r.len = (uint16_t)len; r.offset = (uint16_t)w.pos();
    w.write(s, len);
    return idx;
}

static int jinternStr(JsonWriter& w, const char* s) {
    return jintern(w, s, (int)strlen(s));
}

// ── Minimal JSON tokenizer ──────────────────────────────────────────────────
// Operates on a C string. Advances `pos` past the token.

enum JTokenType {
    JTOK_ERR = 0,
    JTOK_OBJECT_BEGIN,   // {
    JTOK_OBJECT_END,     // }
    JTOK_ARRAY_BEGIN,    // [
    JTOK_ARRAY_END,      // ]
    JTOK_COLON,          // :
    JTOK_COMMA,          // ,
    JTOK_STRING,         // "..." (stored in valStr/valLen)
    JTOK_NUMBER,         // number (stored in valNum)
    JTOK_TRUE,           // true
    JTOK_FALSE,          // false
    JTOK_NULL,           // null
    JTOK_EOF
};

struct JToken {
    JTokenType type;
    const char* valStr;
    int valLen;
    double valNum;
};

static void jskipWS(const char* json, int& pos) {
    while (json[pos] == ' ' || json[pos] == '\t' || json[pos] == '\n' || json[pos] == '\r')
        pos++;
}

static JToken jnext(const char* json, int& pos) {
    JToken tok;
    memset(&tok, 0, sizeof(tok));
    jskipWS(json, pos);

    char c = json[pos];
    switch (c) {
        case '{': tok.type = JTOK_OBJECT_BEGIN; pos++; return tok;
        case '}': tok.type = JTOK_OBJECT_END;   pos++; return tok;
        case '[': tok.type = JTOK_ARRAY_BEGIN;  pos++; return tok;
        case ']': tok.type = JTOK_ARRAY_END;    pos++; return tok;
        case ':': tok.type = JTOK_COLON;        pos++; return tok;
        case ',': tok.type = JTOK_COMMA;        pos++; return tok;
        case '\0': tok.type = JTOK_EOF; return tok;

        case '"': {
            pos++; // skip opening quote
            int start = pos;
            while (json[pos] && json[pos] != '"') {
                if (json[pos] == '\\') pos++; // skip escaped char
                pos++;
            }
            tok.type = JTOK_STRING;
            tok.valStr = json + start;
            tok.valLen = pos - start;
            if (json[pos] == '"') pos++; // skip closing quote
            return tok;
        }

        case 't':
            if (strncmp(json + pos, "true", 4) == 0) {
                tok.type = JTOK_TRUE; pos += 4; return tok;
            }
            tok.type = JTOK_ERR; return tok;

        case 'f':
            if (strncmp(json + pos, "false", 5) == 0) {
                tok.type = JTOK_FALSE; pos += 5; return tok;
            }
            tok.type = JTOK_ERR; return tok;

        case 'n':
            if (strncmp(json + pos, "null", 4) == 0) {
                tok.type = JTOK_NULL; pos += 4; return tok;
            }
            tok.type = JTOK_ERR; return tok;

        default:
            if ((c >= '0' && c <= '9') || c == '-') {
                int start = pos;
                if (json[pos] == '-') pos++;
                while (json[pos] >= '0' && json[pos] <= '9') pos++;
                if (json[pos] == '.') {
                    pos++;
                    while (json[pos] >= '0' && json[pos] <= '9') pos++;
                }
                if (json[pos] == 'e' || json[pos] == 'E') {
                    pos++;
                    if (json[pos] == '+' || json[pos] == '-') pos++;
                    while (json[pos] >= '0' && json[pos] <= '9') pos++;
                }
                // Parse number
                char saved = json[pos];
                // We need a null-terminated string for atof; create a temp
                int len = pos - start;
                char buf[64];
                if ((size_t)len < sizeof(buf)) {
                    memcpy(buf, json + start, len);
                    buf[len] = '\0';
                    tok.valNum = atof(buf);
                } else {
                    tok.valNum = 0;
                }
                tok.type = JTOK_NUMBER;
                return tok;
            }
            tok.type = JTOK_ERR;
            return tok;
    }
}

// Forward declarations
static void parseViewNode(const char* json, int& pos, JsonWriter& w, int depth);
static void parseValue(const char* json, int& pos);
static void skipObject(const char* json, int& pos);
static void skipArray(const char* json, int& pos);

// ═══════════════════════════════════════════════════════════════════════════
// JSON → MRPH IR Compiler
// ═══════════════════════════════════════════════════════════════════════════
extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_parser_NativeJsonParser_nativeParseJson(
    JNIEnv* env, jclass, jstring jsonStr) {

    const char* json = env->GetStringUTFChars(jsonStr, nullptr);
    if (!json) return nullptr;
    int jsonLen = (int)env->GetStringUTFLength(jsonStr);

    constexpr size_t BUF_SIZE = 131072;
    void* buf = acquireJsonBuf(BUF_SIZE + 40); // +40 for hash footer
    if (!buf) { env->ReleaseStringUTFChars(jsonStr, json); return nullptr; }

    JsonWriter w(buf, BUF_SIZE + 40);
    g_jpoolSize = 0;

    Sha256Ctx sha;
    sha256_init(&sha);
    w.setHash(&sha);

    // ── Write MRPH header (placeholder) ─────────────────────────────────
    w.write("MRPH", 4);
    w.put<int32_t>(1);           // version
    int poolOffPos = (int)w.pos();
    w.put<int32_t>(0);           // pool offset (filled later)

    // ── Parse JSON ──────────────────────────────────────────────────────
    int pos = 0;
    jskipWS(json, pos);

    if (json[pos] != '{') {
        env->ReleaseStringUTFChars(jsonStr, json);
        return nullptr;
    }

    JToken tok = jnext(json, pos); // skip '{'
    (void)tok;

    bool rootParsed = false;
    while (true) {
        JToken key = jnext(json, pos);
        if (key.type == JTOK_OBJECT_END) break;
        if (key.type != JTOK_STRING) break;

        JToken colon = jnext(json, pos);
        (void)colon;

        // Compare key
        bool isVersion = (strncmp(key.valStr, "version", 7) == 0 && key.valLen == 7);
        bool isRoot    = (strncmp(key.valStr, "root", 4) == 0 && key.valLen == 4);
        bool isData    = (strncmp(key.valStr, "data", 4) == 0 && key.valLen == 4);

        if (isVersion) {
            JToken v = jnext(json, pos);
            (void)v;
        } else if (isData) {
            JToken ob = jnext(json, pos); (void)ob;
            skipObject(json, pos);
        } else if (isRoot) {
            parseViewNode(json, pos, w, 0);
            rootParsed = true;
        } else {
            parseValue(json, pos);
        }

        // Skip comma
        JToken comma = jnext(json, pos);
        if (comma.type == JTOK_OBJECT_END) { pos--; break; } // put back
    }

    // ── Finalize: write string pool at end ───────────────────────────────
    int poolOffset = (int)w.pos();
    // Patch pool offset into header
    *(int32_t*)((char*)buf + poolOffPos) = poolOffset;

    w.put<int32_t>(g_jpoolSize);
    for (int i = 0; i < g_jpoolSize; i++) {
        auto& r = g_jpool[i];
        w.put<int32_t>(r.len);
        w.write((const char*)buf + r.offset, r.len);
    }

    env->ReleaseStringUTFChars(jsonStr, json);

    if (!rootParsed) return nullptr;

    // ── Finalize and append content hash footer ──────────────────────────
    uint8_t hash[32];
    sha256_final(&sha, hash);
    w.write("SHA!", 4);
    w.write(hash, 32);

    return env->NewDirectByteBuffer(buf, w.pos());
}

// ═══════════════════════════════════════════════════════════════════════════
// skipObject / skipArray — skip over a JSON value
// ═══════════════════════════════════════════════════════════════════════════
static void skipObject(const char* json, int& pos) {
    int depth = 1;
    while (depth > 0) {
        JToken t = jnext(json, pos);
        if (t.type == JTOK_OBJECT_BEGIN) depth++;
        else if (t.type == JTOK_OBJECT_END) depth--;
        else if (t.type == JTOK_EOF) return;
    }
}

static void skipArray(const char* json, int& pos) {
    int depth = 1;
    while (depth > 0) {
        JToken t = jnext(json, pos);
        if (t.type == JTOK_ARRAY_BEGIN) depth++;
        else if (t.type == JTOK_ARRAY_END) depth--;
        else if (t.type == JTOK_EOF) return;
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// parseViewNode — parses one JSON object "type":"...", "id":"...", etc.
// and emits one MRPH node record.
//
// MRPH node order (must match BinaryCompiler.kt):
//   typeStrId(4) + idStrId(4) + flags(4) + w(4) + h(4) + weight(4)
//   + childCount(4) + [children...]
//   + attrCount(4) + [attrs...]
//   + interactCount(4) + [interact...]
//   + accCount(4) + [acc...]
//
// JSON fields can appear in any order. We do a two-pass approach:
//   1. Parse all fields into local variables; skip children (just count + record positions)
//   2. Emit header → re-parse children from recorded positions → emit attrs
// ═══════════════════════════════════════════════════════════════════════════
static void parseViewNode(const char* json, int& pos, JsonWriter& w, int depth) {
    if (depth > 32) return;

    // ── Field buffers ────────────────────────────────────────────────────
    char typeBuf[128] = {0};
    int typeLen = 0;
    char idBuf[128] = {0};
    int idLen = 0;
    int flags = 0;
    int width = -2, height = -2;
    float weight = 0;

    struct RawAttr { int key; uint8_t type; double numVal; bool boolVal; int strId; };
    RawAttr attrs[64]; int attrCount = 0;

    struct RawInteract { int key; char actionStr[64]; int actionLen; };
    RawInteract interacts[16]; int interactCount = 0;

    struct RawAcc { int key; char valStr[64]; int valLen; };
    RawAcc accs[8]; int accCount = 0;

    // ── Children: record JSON positions ──────────────────────────────────
    int childJsonPos[32];
    int childCount = 0;

    // ── Step 1: Parse all fields, skip children (record positions) ───────
    JToken tok = jnext(json, pos); // skip '{'
    (void)tok;

    while (true) {
        JToken key = jnext(json, pos);
        if (key.type == JTOK_OBJECT_END) break;
        if (key.type != JTOK_STRING) break;
        jnext(json, pos); // skip ':'

        int kLen = key.valLen;
        const char* kStr = key.valStr;

        if (kLen == 4 && memcmp(kStr, "type", 4) == 0) {
            JToken v = jnext(json, pos);
            if (v.type == JTOK_STRING) {
                typeLen = v.valLen < (int)sizeof(typeBuf) ? v.valLen : (int)sizeof(typeBuf)-1;
                memcpy(typeBuf, v.valStr, typeLen); typeBuf[typeLen] = '\0';
            }
        } else if (kLen == 2 && memcmp(kStr, "id", 2) == 0) {
            JToken v = jnext(json, pos);
            if (v.type == JTOK_STRING) {
                idLen = v.valLen < (int)sizeof(idBuf) ? v.valLen : (int)sizeof(idBuf)-1;
                memcpy(idBuf, v.valStr, idLen); idBuf[idLen] = '\0';
            }
        } else if (kLen == 10 && memcmp(kStr, "attributes", 10) == 0) {
            jnext(json, pos); // skip '{'
            while (true) {
                JToken ak = jnext(json, pos);
                if (ak.type == JTOK_OBJECT_END) break;
                if (ak.type != JTOK_STRING) break;
                jnext(json, pos); // ':'
                JToken av = jnext(json, pos);

                if (attrCount < 64) {
                    auto& a = attrs[attrCount];
                    // Map string attr name → int key
                    if (ak.valLen == 10 && memcmp(ak.valStr, "visibility", 10) == 0) a.key = 1;
                    else if (ak.valLen == 5 && memcmp(ak.valStr, "alpha", 5) == 0) a.key = 2;
                    else if (ak.valLen == 10 && memcmp(ak.valStr, "background", 10) == 0) a.key = 3;
                    else if (ak.valLen == 7 && memcmp(ak.valStr, "padding", 7) == 0) a.key = 4;
                    else if (ak.valLen == 11 && memcmp(ak.valStr, "paddingLeft", 11) == 0) a.key = 5;
                    else if (ak.valLen == 9 && memcmp(ak.valStr, "paddingTop", 9) == 0) a.key = 6;
                    else if (ak.valLen == 12 && memcmp(ak.valStr, "paddingRight", 12) == 0) a.key = 7;
                    else if (ak.valLen == 13 && memcmp(ak.valStr, "paddingBottom", 13) == 0) a.key = 8;
                    else if (ak.valLen == 7 && memcmp(ak.valStr, "enabled", 7) == 0) a.key = 9;
                    else if (ak.valLen == 8 && memcmp(ak.valStr, "clickable", 8) == 0) a.key = 10;
                    else if (ak.valLen == 4 && memcmp(ak.valStr, "text", 4) == 0) a.key = 100;
                    else if (ak.valLen == 8 && memcmp(ak.valStr, "textSize", 8) == 0) a.key = 101;
                    else if (ak.valLen == 9 && memcmp(ak.valStr, "textColor", 9) == 0) a.key = 102;
                    else if (ak.valLen == 11 && memcmp(ak.valStr, "textAllCaps", 11) == 0) a.key = 103;
                    else if (ak.valLen == 4 && memcmp(ak.valStr, "hint", 4) == 0) a.key = 104;
                    else if (ak.valLen == 9 && memcmp(ak.valStr, "scaleType", 9) == 0) a.key = 200;
                    else if (ak.valLen == 3 && memcmp(ak.valStr, "src", 3) == 0) a.key = 201;
                    else if (ak.valLen == 11 && memcmp(ak.valStr, "orientation", 11) == 0) a.key = 300;
                    else if (ak.valLen == 6 && memcmp(ak.valStr, "gravity", 6) == 0) a.key = 301;
                    else a.key = 0;

                    switch (av.type) {
                        case JTOK_STRING:
                            a.type = 0; a.strId = jintern(w, av.valStr, av.valLen); break;
                        case JTOK_NUMBER:
                            a.type = 1; a.numVal = av.valNum; break;
                        case JTOK_TRUE:
                            a.type = 2; a.boolVal = true; break;
                        case JTOK_FALSE:
                            a.type = 2; a.boolVal = false; break;
                        default: attrCount--; break;
                    }
                    attrCount++;
                }
                JToken c = jnext(json, pos);
                if (c.type == JTOK_OBJECT_END) break;
            }
        } else if (kLen == 12 && memcmp(kStr, "layoutParams", 12) == 0) {
            jnext(json, pos); // skip '{'
            while (true) {
                JToken lk = jnext(json, pos);
                if (lk.type == JTOK_OBJECT_END) break;
                if (lk.type != JTOK_STRING) break;
                jnext(json, pos); // ':'
                JToken lv = jnext(json, pos);

                if (lk.valLen == 5 && memcmp(lk.valStr, "width", 5) == 0) {
                    if (lv.type == JTOK_STRING) {
                        if (lv.valLen == 12 && memcmp(lv.valStr, "match_parent", 12) == 0) width = -1;
                        else width = -2;
                    } else if (lv.type == JTOK_NUMBER) width = (int)lv.valNum;
                } else if (lk.valLen == 6 && memcmp(lk.valStr, "height", 6) == 0) {
                    if (lv.type == JTOK_STRING) {
                        if (lv.valLen == 12 && memcmp(lv.valStr, "match_parent", 12) == 0) height = -1;
                        else height = -2;
                    } else if (lv.type == JTOK_NUMBER) height = (int)lv.valNum;
                } else if (lk.valLen == 6 && memcmp(lk.valStr, "weight", 6) == 0) {
                    if (lv.type == JTOK_NUMBER) weight = (float)lv.valNum;
                }
                JToken c = jnext(json, pos);
                if (c.type == JTOK_OBJECT_END) break;
            }
        } else if (kLen == 8 && memcmp(kStr, "children", 8) == 0) {
            // First pass: count children and record their JSON positions
            childCount = 0;
            JToken ab = jnext(json, pos); // skip '['
            (void)ab;
            while (true) {
                JToken item = jnext(json, pos);
                if (item.type == JTOK_ARRAY_END) break;
                if (item.type == JTOK_OBJECT_BEGIN) {
                    if (childCount < 32) {
                        childJsonPos[childCount] = pos - 1; // position of '{'
                    }
                    childCount++;
                    // Skip this child object
                    int d = 1;
                    while (d > 0) {
                        JToken t = jnext(json, pos);
                        if (t.type == JTOK_OBJECT_BEGIN) d++;
                        else if (t.type == JTOK_OBJECT_END) d--;
                        else if (t.type == JTOK_EOF) break;
                    }
                }
                JToken comma = jnext(json, pos);
                if (comma.type == JTOK_ARRAY_END) break;
            }
        } else if (kLen == 11 && memcmp(kStr, "interaction", 11) == 0) {
            jnext(json, pos); // skip '{'
            while (true) {
                JToken ik = jnext(json, pos);
                if (ik.type == JTOK_OBJECT_END) break;
                if (ik.type != JTOK_STRING) break;
                jnext(json, pos); // ':'

                if (interactCount < 16) {
                    auto& ia = interacts[interactCount];
                    if (ik.valLen == 7 && memcmp(ik.valStr, "onClick", 7) == 0) ia.key = 400;
                    else if (ik.valLen == 11 && memcmp(ik.valStr, "onLongClick", 11) == 0) ia.key = 401;
                    else if (ik.valLen == 13 && memcmp(ik.valStr, "onFocusChange", 13) == 0) ia.key = 402;
                    else ia.key = 0;

                    jnext(json, pos); // skip '{'
                    while (true) {
                        JToken abk = jnext(json, pos);
                        if (abk.type == JTOK_OBJECT_END) break;
                        if (abk.type != JTOK_STRING) break;
                        jnext(json, pos); // ':'
                        if (abk.valLen == 6 && memcmp(abk.valStr, "action", 6) == 0) {
                            JToken av = jnext(json, pos);
                            if (av.type == JTOK_STRING) {
                                ia.actionLen = av.valLen < (int)sizeof(ia.actionStr) ? av.valLen : (int)sizeof(ia.actionStr)-1;
                                memcpy(ia.actionStr, av.valStr, ia.actionLen);
                                ia.actionStr[ia.actionLen] = '\0';
                            }
                        } else { JToken sk = jnext(json, pos); (void)sk; }
                        JToken c = jnext(json, pos);
                        if (c.type == JTOK_OBJECT_END) break;
                    }
                    interactCount++;
                }
                JToken c = jnext(json, pos);
                if (c.type == JTOK_OBJECT_END) break;
            }
        } else if (kLen == 13 && memcmp(kStr, "accessibility", 13) == 0) {
            jnext(json, pos); // skip '{'
            while (true) {
                JToken ak = jnext(json, pos);
                if (ak.type == JTOK_OBJECT_END) break;
                if (ak.type != JTOK_STRING) break;
                jnext(json, pos); // ':'

                if (accCount < 8) {
                    auto& aa = accs[accCount];
                    if (ak.valLen == 18 && memcmp(ak.valStr, "contentDescription", 18) == 0) aa.key = 500;
                    else aa.key = 0;
                    JToken av = jnext(json, pos);
                    if (av.type == JTOK_STRING) {
                        aa.valLen = av.valLen < (int)sizeof(aa.valStr) ? av.valLen : (int)sizeof(aa.valStr)-1;
                        memcpy(aa.valStr, av.valStr, aa.valLen);
                        aa.valStr[aa.valLen] = '\0';
                    }
                    accCount++;
                }
                JToken c = jnext(json, pos);
                if (c.type == JTOK_OBJECT_END) break;
            }
        } else if (kLen == 9 && memcmp(kStr, "focusable", 9) == 0) {
            JToken fv = jnext(json, pos);
            if (fv.type == JTOK_TRUE) flags |= 1;
        } else if (kLen == 9 && memcmp(kStr, "touchMode", 9) == 0) {
            JToken tv = jnext(json, pos); (void)tv;
        } else if (kLen == 8 && memcmp(kStr, "bindings", 8) == 0) {
            skipObject(json, pos);
        } else if (kLen == 11 && memcmp(kStr, "persistence", 11) == 0) {
            JToken pv = jnext(json, pos); (void)pv;
        } else {
            // Unknown field — skip its value
            JToken unk = jnext(json, pos);
            switch (unk.type) {
                case JTOK_OBJECT_BEGIN: skipObject(json, pos); break;
                case JTOK_ARRAY_BEGIN: skipArray(json, pos); break;
                default: break;
            }
        }

        // Skip comma
        JToken comma = jnext(json, pos);
        if (comma.type == JTOK_OBJECT_END) { pos--; break; }
    }

    // ── Step 2: Emit MRPH node record ───────────────────────────────────
    // 2a. Header
    int typeStrId = typeLen > 0 ? jintern(w, typeBuf, typeLen) : 0;
    int idStrId   = idLen > 0 ? jintern(w, idBuf, idLen) : jintern(w, "", 0);

    w.put<int32_t>(typeStrId);
    w.put<int32_t>(idStrId);
    w.put<int32_t>(flags);
    w.put<int32_t>(width);
    w.put<int32_t>(height);
    w.put<float>(weight);

    // 2b. Children count + children MRPH data
    w.put<int32_t>(childCount);
    for (int i = 0; i < childCount; i++) {
        int childPos = childJsonPos[i];
        parseViewNode(json, childPos, w, depth + 1);
    }

    // 2c. Attributes
    w.put<int32_t>(attrCount);
    for (int i = 0; i < attrCount; i++) {
        auto& a = attrs[i];
        w.put<int32_t>(a.key);
        switch (a.type) {
            case 0: w.put<uint8_t>(0); w.put<int32_t>(a.strId); break;
            case 1: w.put<uint8_t>(1); w.write(&a.numVal, 8); break;
            case 2: w.put<uint8_t>(2); w.put<uint8_t>(a.boolVal ? 1 : 0); break;
        }
    }

    // 2d. Interactions
    w.put<int32_t>(interactCount);
    for (int i = 0; i < interactCount; i++) {
        auto& ia = interacts[i];
        w.put<int32_t>(ia.key);
        int actionStrId = ia.actionLen > 0 ? jintern(w, ia.actionStr, ia.actionLen) : 0;
        w.put<int32_t>(actionStrId);
    }

    // 2e. Accessibility
    w.put<int32_t>(accCount);
    for (int i = 0; i < accCount; i++) {
        auto& aa = accs[i];
        w.put<int32_t>(aa.key);
        int valStrId = aa.valLen > 0 ? jintern(w, aa.valStr, aa.valLen) : 0;
        w.put<int32_t>(valStrId);
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// parseValue — skip any JSON value (used for unknown keys)
// ═══════════════════════════════════════════════════════════════════════════
static void parseValue(const char* json, int& pos) {
    JToken tok = jnext(json, pos);
    switch (tok.type) {
        case JTOK_OBJECT_BEGIN: skipObject(json, pos); break;
        case JTOK_ARRAY_BEGIN: skipArray(json, pos); break;
        default: break;
    }
}
