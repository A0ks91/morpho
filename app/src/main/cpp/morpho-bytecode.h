#ifndef MORPHO_BYTECODE_H
#define MORPHO_BYTECODE_H

#include <jni.h>
#include <cstdint>

// ── Instruction format (12 bytes each) ──────────────────────────────────────
// [opcode:1][reserved:1][operand1:2][operand2:4][operand3:4]
//
// String IDs (operand1) reference entries in the embedded string pool.
// The interpreter lazily resolves them to jstring via the pool array.

enum BytecodeOp : uint8_t {
    OP_CREATE      = 0x01,  // op1=typeStrId, op2=idStrId, op3=flags
    OP_ATTR_INT    = 0x02,  // op1=attrKeyId, op2=intValue, op3=0
    OP_ATTR_FLOAT  = 0x03,  // op1=attrKeyId, op2=floatBits, op3=0
    OP_ATTR_BOOL   = 0x04,  // op1=attrKeyId, op2=0/1, op3=0
    OP_ATTR_STR    = 0x05,  // op1=attrKeyId, op2=strId, op3=0
    OP_LAYOUT      = 0x06,  // op1=(w<<16)|(h&0xFFFF), op2=weightBits, op3=packedMargins
    OP_INTERACT    = 0x07,  // op1=eventAttrId, op2=actionStrId, op3=0
    OP_ACCESS      = 0x08,  // op1=accKeyId, op2=strId, op3=0
    OP_FLAGS       = 0x09,  // op1=flags, op2=0, op3=0
    OP_PUSH_PARENT = 0x10,  // flush current view → create via JNI, push as parent
    OP_POP_PARENT  = 0x11,  // pop parent stack
    OP_DONE        = 0xFF   // end
};

#pragma pack(push, 1)
struct BytecodeHeader {
    uint32_t magic;            // 'MB' = 0x4D420000
    uint32_t version;          // 1
    uint32_t instrCount;       // number of instructions
    uint32_t poolByteCount;    // total bytes of string data
    uint32_t poolCount;        // number of strings
    uint32_t flags;            // reserved
};

struct Instruction {
    uint8_t  opcode;
    uint8_t  reserved;
    uint16_t operand1;
    uint32_t operand2;
    uint32_t operand3;
};
#pragma pack(pop)

static_assert(sizeof(BytecodeHeader) == 24, "BytecodeHeader must be 24 bytes");
static_assert(sizeof(Instruction) == 12, "Instruction must be 12 bytes");

// ── Compiler: binary IR → bytecode ─────────────────────────────────────────
// Returns a DirectByteBuffer containing bytecode.
extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_bytecode_NativeBytecodeInterpreter_nativeCompileBytecode(
    JNIEnv* env, jclass, jobject binaryIr);

// ── Interpreter: bytecode → inflated View tree ─────────────────────────────
// Calls JNI methods on NativeBytecodeInterpreter to create views, set attributes.
// Returns the root View or null on failure.
extern "C" JNIEXPORT jobject JNICALL
Java_com_morpho_core_bytecode_NativeBytecodeInterpreter_nativeInflateBytecode(
    JNIEnv* env, jclass, jobject bytecode, jobject context);

#endif // MORPHO_BYTECODE_H
