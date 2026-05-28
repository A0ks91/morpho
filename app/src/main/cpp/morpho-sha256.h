#ifndef MORPHO_SHA256_H
#define MORPHO_SHA256_H

#include <cstdint>
#include <cstring>

#define SHA256_ROTR(x, n) (((x) >> (n)) | ((x) << (32 - (n))))
#define SHA256_CH(x, y, z) (((x) & (y)) ^ (~(x) & (z)))
#define SHA256_MAJ(x, y, z) (((x) & (y)) ^ ((x) & (z)) ^ ((y) & (z)))
#define SHA256_S0(x) (SHA256_ROTR(x, 2) ^ SHA256_ROTR(x, 13) ^ SHA256_ROTR(x, 22))
#define SHA256_S1(x) (SHA256_ROTR(x, 6) ^ SHA256_ROTR(x, 11) ^ SHA256_ROTR(x, 25))
#define SHA256_s0(x) (SHA256_ROTR(x, 7) ^ SHA256_ROTR(x, 18) ^ ((x) >> 3))
#define SHA256_s1(x) (SHA256_ROTR(x, 17) ^ SHA256_ROTR(x, 19) ^ ((x) >> 10))

static const uint32_t SHA256_K[64] = {
    0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5,
    0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3,
    0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc,
    0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7,
    0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13,
    0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3,
    0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5,
    0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208,
    0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2
};

struct Sha256Ctx {
    uint64_t count;
    uint32_t state[8];
    uint8_t buf[64];
    uint32_t bufUsed;
};

static inline void sha256_init(Sha256Ctx* ctx) {
    ctx->count = 0;
    ctx->bufUsed = 0;
    ctx->state[0] = 0x6a09e667;
    ctx->state[1] = 0xbb67ae85;
    ctx->state[2] = 0x3c6ef372;
    ctx->state[3] = 0xa54ff53a;
    ctx->state[4] = 0x510e527f;
    ctx->state[5] = 0x9b05688c;
    ctx->state[6] = 0x1f83d9ab;
    ctx->state[7] = 0x5be0cd19;
}

static inline void sha256_transform(Sha256Ctx* ctx, const uint8_t block[64]) {
    uint32_t W[64];
    for (int t = 0; t < 16; t++) {
        W[t] = ((uint32_t)block[t*4] << 24) |
               ((uint32_t)block[t*4+1] << 16) |
               ((uint32_t)block[t*4+2] << 8) |
               ((uint32_t)block[t*4+3]);
    }
    for (int t = 16; t < 64; t++) {
        W[t] = SHA256_s1(W[t-2]) + W[t-7] + SHA256_s0(W[t-15]) + W[t-16];
    }

    uint32_t a = ctx->state[0], b = ctx->state[1];
    uint32_t c = ctx->state[2], d = ctx->state[3];
    uint32_t e = ctx->state[4], f = ctx->state[5];
    uint32_t g = ctx->state[6], h = ctx->state[7];

    for (int t = 0; t < 64; t++) {
        uint32_t T1 = h + SHA256_S1(e) + SHA256_CH(e, f, g) + SHA256_K[t] + W[t];
        uint32_t T2 = SHA256_S0(a) + SHA256_MAJ(a, b, c);
        h = g; g = f; f = e;
        e = d + T1;
        d = c; c = b; b = a;
        a = T1 + T2;
    }

    ctx->state[0] += a; ctx->state[1] += b;
    ctx->state[2] += c; ctx->state[3] += d;
    ctx->state[4] += e; ctx->state[5] += f;
    ctx->state[6] += g; ctx->state[7] += h;
}

static inline void sha256_update(Sha256Ctx* ctx, const void* data, size_t len) {
    const uint8_t* p = (const uint8_t*)data;
    ctx->count += (uint64_t)len * 8;

    if (ctx->bufUsed) {
        size_t fill = 64 - ctx->bufUsed;
        if (len < fill) {
            memcpy(ctx->buf + ctx->bufUsed, p, len);
            ctx->bufUsed += (uint32_t)len;
            return;
        }
        memcpy(ctx->buf + ctx->bufUsed, p, fill);
        sha256_transform(ctx, ctx->buf);
        p += fill; len -= fill;
        ctx->bufUsed = 0;
    }

    while (len >= 64) {
        sha256_transform(ctx, p);
        p += 64; len -= 64;
    }

    if (len) {
        memcpy(ctx->buf, p, len);
        ctx->bufUsed = (uint32_t)len;
    }
}

static inline void sha256_final(Sha256Ctx* ctx, uint8_t hash[32]) {
    ctx->buf[ctx->bufUsed++] = 0x80;

    if (ctx->bufUsed > 56) {
        memset(ctx->buf + ctx->bufUsed, 0, 64 - ctx->bufUsed);
        sha256_transform(ctx, ctx->buf);
        ctx->bufUsed = 0;
    }

    memset(ctx->buf + ctx->bufUsed, 0, 56 - ctx->bufUsed);
    for (int i = 0; i < 8; i++) {
        ctx->buf[56 + i] = (uint8_t)(ctx->count >> (56 - i*8));
    }
    sha256_transform(ctx, ctx->buf);

    for (int i = 0; i < 8; i++) {
        hash[i*4]   = (uint8_t)(ctx->state[i] >> 24);
        hash[i*4+1] = (uint8_t)(ctx->state[i] >> 16);
        hash[i*4+2] = (uint8_t)(ctx->state[i] >> 8);
        hash[i*4+3] = (uint8_t)(ctx->state[i]);
    }
}

#endif // MORPHO_SHA256_H
