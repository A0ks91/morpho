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
    private const val TYPE_SPANNED = 6
    private const val TYPE_IMAGE_RES = 7
    private const val TYPE_IMAGE_BITMAP = 8
    private const val UTF_LIMIT = 0xFFFF

    /**
     * Upper bound on any length read from the stream. It used to be [java.io.InputStream.available], which is exact
     * only for an in-memory stream: on a buffered file it reports the buffer, so a long but valid entry was rejected.
     */
    private const val MAX_ENTRY_BYTES = 32 * 1024 * 1024

    private fun corrupt(): Nothing = throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.STATE, "corrupt state entry")

    private fun writeLongUtf(
        dos: DataOutputStream,
        text: String,
    ) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        dos.writeInt(bytes.size)
        dos.write(bytes)
    }

    private fun readLongUtf(dis: DataInputStream): String {
        // A corrupt length must not allocate blindly (full review F12). A short stream fails in readFully.
        val n = dis.readInt()
        if (n < 0 || n > MAX_ENTRY_BYTES) corrupt()
        val bytes = ByteArray(n)
        dis.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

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
            is SpannedState -> {
                dos.writeByte(TYPE_SPANNED)
                writeLongUtf(dos, state.text)
                dos.writeInt(state.parcel.size)
                dos.write(state.parcel)
            }
            is ImageResState -> {
                dos.writeByte(TYPE_IMAGE_RES)
                dos.writeInt(state.resId)
            }
            is ImageBitmapState -> {
                dos.writeByte(TYPE_IMAGE_BITMAP)
                dos.writeInt(state.width)
                dos.writeInt(state.height)
                dos.writeInt(state.argb.size)
                dos.write(state.argb)
            }
        }
    }

    public fun read(dis: DataInputStream): ViewState? {
        if (dis.available() <= 0) return null
        return when (dis.readByte().toInt()) {
            TYPE_TEXT -> TextState(dis.readUTF())
            TYPE_TEXT_LONG -> {
                // A corrupt length must not allocate blindly (full review F12). A short stream fails in readFully.
                val n = dis.readInt()
                if (n < 0 || n > MAX_ENTRY_BYTES) corrupt()
                val bytes = ByteArray(n)
                dis.readFully(bytes)
                TextState(String(bytes, Charsets.UTF_8))
            }
            TYPE_CHECK -> CheckState(dis.readBoolean())
            TYPE_SCROLL -> ScrollState(dis.readInt(), dis.readInt())
            TYPE_PROGRESS -> ProgressState(dis.readInt())
            TYPE_SPANNED -> {
                val text = readLongUtf(dis)
                val n = dis.readInt()
                if (n < 0 || n > MAX_ENTRY_BYTES) corrupt()
                val parcel = ByteArray(n)
                dis.readFully(parcel)
                SpannedState(text, parcel)
            }
            TYPE_IMAGE_RES -> ImageResState(dis.readInt())
            TYPE_IMAGE_BITMAP -> {
                val w = dis.readInt()
                val h = dis.readInt()
                val n = dis.readInt()
                if (w <= 0 || h <= 0 || n < 0 || n.toLong() != w.toLong() * h * 4 || n > MAX_ENTRY_BYTES) corrupt()
                val argb = ByteArray(n)
                dis.readFully(argb)
                ImageBitmapState(w, h, argb)
            }
            else -> null
        }
    }
}
