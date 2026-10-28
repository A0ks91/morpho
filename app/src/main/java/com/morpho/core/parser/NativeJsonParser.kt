package com.morpho.core.parser

import android.util.Log
import java.nio.ByteBuffer

object NativeJsonParser {
    val isAvailable: Boolean

    init {
        var ok = false
        try {
            System.loadLibrary("morpho")
            ok = true
        } catch (e: UnsatisfiedLinkError) {
            Log.d("NativeJsonParser", "Native library not available, falling back to JVM parser", e)
        }
        isAvailable = ok
    }

    @JvmStatic
    external fun nativeParseJson(json: String): ByteBuffer
}
