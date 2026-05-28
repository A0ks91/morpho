package com.morpho.core.parser

import java.nio.ByteBuffer

object NativeJsonParser {
    val isAvailable: Boolean

    init {
        var ok = false
        try {
            System.loadLibrary("morpho")
            ok = true
        } catch (_: UnsatisfiedLinkError) { }
        isAvailable = ok
    }

    @JvmStatic
    external fun nativeParseJson(json: String): ByteBuffer
}
