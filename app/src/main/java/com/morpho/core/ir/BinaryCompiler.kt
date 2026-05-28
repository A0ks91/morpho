package com.morpho.core.ir

import com.morpho.core.render.Attr
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.AccessibilityMetadata
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import java.util.HashMap

/**
 * Optimized Morpho Binary IR Compiler.
 * Uses integer Attribute IDs for ultra-fast lookup.
 */
class BinaryCompiler {
    
    private val stringPool = ArrayDeque<String>(256)
    private val stringIndex = HashMap<String, Int>(256)

    fun compile(node: LayoutNode, version: Int): ByteBuffer {
        val buffer = ByteBuffer.allocate(1024 * 128) // 128KB
        
        buffer.put("MRPH".toByteArray(StandardCharsets.US_ASCII))
        buffer.putInt(version)

        val stringPoolOffsetPos = buffer.position()
        buffer.putInt(0)

        compileNode(node, buffer)

        val poolOffset = buffer.position()
        buffer.putInt(stringPoolOffsetPos, poolOffset)
        
        buffer.putInt(stringPool.size)
        stringPool.forEachIndexed { index, str ->
            val bytes = str.toByteArray(StandardCharsets.UTF_8)
            buffer.putInt(bytes.size)
            buffer.put(bytes)
        }

        buffer.flip()
        val result = ByteBuffer.allocate(buffer.limit())
        result.put(buffer)
        result.flip()
        return result
    }

    private fun compileNode(node: LayoutNode, buffer: ByteBuffer) {
        buffer.putInt(getStringId(node.type))
        buffer.putInt(getStringId(node.id ?: ""))
        
        // Calculate Flags (Binary 2.0)
        var flags = 0
        if (node.focusable == true) flags = flags or 1
        if (!node.interaction.isNullOrEmpty()) flags = flags or 2
        val visibility = when (node.attributes?.get("visibility")) {
            "invisible" -> 1
            "gone" -> 2
            else -> 0
        }
        flags = flags or (visibility shl 2)
        buffer.putInt(flags) // Store bit-packed flags

        // LayoutParams
        buffer.putInt(parseDim(node.layoutParams?.get("width")))
        buffer.putInt(parseDim(node.layoutParams?.get("height")))
        buffer.putFloat((node.layoutParams?.get("weight") as? Number)?.toFloat() ?: 0f)

        // Children
        val children = node.children ?: emptyList()
        buffer.putInt(children.size)
        children.forEach { compileNode(it, buffer) }
        
        // Attributes: Map String Keys to Int Attr IDs
        // Attributes
        val attrs = node.attributes ?: emptyMap()
        buffer.putInt(attrs.size)
        attrs.forEach { (k, v) ->
            buffer.putInt(Attr.fromString(k)) // MORPHO STYLE: Integer ID

            // Encode value based on type to avoid String overhead where possible
            when (v) {
                is Number -> {
                    buffer.put(1.toByte()) // Type Number
                    buffer.putDouble(v.toDouble())
                }
                is Boolean -> {
                    buffer.put(2.toByte()) // Type Boolean
                    buffer.put(if (v) 1.toByte() else 0.toByte())
                }
                else -> {
                    buffer.put(0.toByte()) // Type String
                    buffer.putInt(getStringId(v.toString()))
                }
            }
        }

        // Interactions: Write count, keys, and actions
        val interactions = node.interaction ?: emptyMap()
        buffer.putInt(interactions.size)
        interactions.forEach { (key, binding) ->
            buffer.putInt(Attr.fromString(key)) 
            buffer.putInt(getStringId(binding.action))
        }

        // Accessibility: Write count, keys, and values
        val accessibility = node.accessibility
        if (accessibility != null) {
            @Suppress("UNCHECKED_CAST")
            // Simplification: Write 1 entry for contentDescription
            buffer.putInt(1)
            buffer.putInt(0) // Access Key ID for contentDescription
            buffer.putInt(getStringId(accessibility.contentDescription ?: ""))
        } else {
            buffer.putInt(0)
        }
    }
    
    private fun getStringId(str: String): Int {
        stringIndex[str]?.let { return it }
        val id = stringPool.size
        stringPool.addLast(str)
        stringIndex[str] = id
        return id
    }

    private fun parseDim(value: Any?): Int {
        return when (value) {
            "match_parent" -> -1
            "wrap_content" -> -2
            is Number -> value.toInt()
            else -> -2
        }
    }
}
