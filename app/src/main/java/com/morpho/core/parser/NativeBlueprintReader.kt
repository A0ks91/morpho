package com.morpho.core.parser

import java.io.InputStream
import java.nio.ByteBuffer

class NativeBlueprintReader(stream: InputStream) {
    companion object {
        val isAvailable: Boolean get() = NativeJsonParser.isAvailable
    }

    private val json: String = stream.readBytes().decodeToString()

    fun read(): ViewBlueprint {
        if (!isAvailable) throw UnsupportedOperationException("Native parser not available")
        val buffer = NativeJsonParser.nativeParseJson(json)
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        return MrphBlueprintReader(ByteBuffer.wrap(bytes)).readAll()
}
}
