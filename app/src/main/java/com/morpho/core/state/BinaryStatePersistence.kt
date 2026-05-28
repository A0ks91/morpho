package com.morpho.core.state

import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * Optimized Binary State Serializer.
 * Writes raw primitives to a stream instead of using slow Java Serialization.
 */
object BinaryStatePersistence {
    private const val TYPE_TEXT = 1
    private const val TYPE_CHECK = 2
    private const val TYPE_SCROLL = 3
    private const val TYPE_PROGRESS = 4

    fun write(dos: DataOutputStream, state: ViewState) {
        when (state) {
            is TextState -> {
                dos.writeByte(TYPE_TEXT)
                dos.writeUTF(state.text)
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

    fun read(dis: DataInputStream): ViewState? {
        if (dis.available() <= 0) return null
        return when (dis.readByte().toInt()) {
            TYPE_TEXT -> TextState(dis.readUTF())
            TYPE_CHECK -> CheckState(dis.readBoolean())
            TYPE_SCROLL -> ScrollState(dis.readInt(), dis.readInt())
            TYPE_PROGRESS -> ProgressState(dis.readInt())
            else -> null
        }
    }
}
