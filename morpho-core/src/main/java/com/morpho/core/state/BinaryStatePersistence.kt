package com.morpho.core.state

import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * Optimized Binary State Serializer.
 * Writes raw primitives to a stream instead of using slow Java Serialization.
 */
@com.morpho.annot.MorphoInternalApi public object BinaryStatePersistence {
    private const val TYPE_TEXT = 1
    private const val TYPE_CHECK = 2
    private const val TYPE_SCROLL = 3
    private const val TYPE_PROGRESS = 4

    /** Text over the 65535-byte writeUTF limit: int length plus UTF-8 bytes. */
    private const val TYPE_TEXT_LONG = 5
    private const val UTF_LIMIT = 0xFFFF

    public fun write(
        dos: DataOutputStream,
        state: ViewState,
    ) {
        when (state) {
            is TextState -> {
                // writeUTF throws past 65535 encoded bytes, which long EditText content can reach.
                val bytes = state.text.toByteArray(Charsets.UTF_8)
                if (bytes.size <= UTF_LIMIT) {
                    dos.writeByte(TYPE_TEXT)
                    dos.writeUTF(state.text)
                } else {
                    dos.writeByte(TYPE_TEXT_LONG)
                    dos.writeInt(bytes.size)
                    dos.write(bytes)
                }
            }
            is CheckState -> {
                dos.writeByte(TYPE_CHECK)
                dos.writeBoolean(state.isChecked)
            }
            is ScrollState -> {
                dos.writeByte(TYPE_SCROLL)
                dos.writeInt(state.scrollX)
                dos.writeInt(state.scrollY)
            }
            is ProgressState -> {
                dos.writeByte(TYPE_PROGRESS)
                dos.writeInt(state.progress)
            }
        }
    }

    public fun read(dis: DataInputStream): ViewState? {
        if (dis.available() <= 0) return null
        return when (dis.readByte().toInt()) {
            TYPE_TEXT -> TextState(dis.readUTF())
            TYPE_TEXT_LONG -> {
                // A corrupt length must not allocate blindly (full review F12).
                val n = dis.readInt()
                if (n < 0 || n > dis.available()) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.STATE, "corrupt state entry")
                val bytes = ByteArray(n)
                dis.readFully(bytes)
                TextState(String(bytes, Charsets.UTF_8))
            }
            TYPE_CHECK -> CheckState(dis.readBoolean())
            TYPE_SCROLL -> ScrollState(dis.readInt(), dis.readInt())
            TYPE_PROGRESS -> ProgressState(dis.readInt())
            else -> null
        }
    }
}
