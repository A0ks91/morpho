package com.morpho.core.parser

import android.util.AndroidException
import java.io.InputStream

object LayoutErrorRecovery {
    data class RecoveryConfig(
        val maxRetries: Int = 3,
        val fallbackOnError: Boolean = true,
        val logErrors: Boolean = true
    )

    fun withRecovery(
        config: RecoveryConfig = RecoveryConfig(),
        parseBlock: () -> LayoutNode,
        fallback: (Throwable) -> LayoutNode?
    ): LayoutNode {
        var lastError: Throwable? = null
        
        repeat(config.maxRetries) { attempt ->
            try {
                return parseBlock()
            } catch (e: Exception) {
                lastError = e
                if (config.logErrors) {
                    android.util.Log.w("LayoutErrorRecovery", 
                        "Parse attempt ${attempt + 1} failed: ${e.message}")
                }
            }
        }
        
        if (config.fallbackOnError) {
            return fallback(lastError!!) ?: createEmptyLayout()
        }
        
        throw lastError!!
    }

    fun parseWithFallback(input: InputStream): LayoutNode {
        return try {
            MoshiStreamingParser().parse(input)
        } catch (e: Exception) {
            android.util.Log.e("LayoutErrorRecovery", "Parse failed: ${e.message}")
            createEmptyLayout()
        }
    }

    private fun createEmptyLayout() = LayoutNode(
        type = "LinearLayout",
        id = null,
        persistence = com.morpho.core.lifecycle.PersistenceMode.TRANSIENT,
        attributes = null,
        layoutParams = null,
        children = null,
        interaction = null,
        accessibility = null,
        focusable = false,
        touchMode = TouchMode.CONSUME
    )
}