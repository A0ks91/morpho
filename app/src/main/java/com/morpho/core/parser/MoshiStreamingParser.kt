package com.morpho.core.parser

import com.squareup.moshi.JsonReader
import com.squareup.moshi.Moshi
import okio.buffer
import okio.source
import java.io.InputStream

import com.morpho.core.lifecycle.PersistenceMode
import java.util.HashMap

class MoshiStreamingParser : LayoutParser {
    private val moshi = Moshi.Builder().build()

    // No instance-level parse buffers: readViewNode recurses, so shared
    // buffers corrupt every tree deeper than two levels and make the parser
    // unsafe for the parallel prefetch path (review round 1 #1). Every node
    // builds its own local lists and maps.
    @Volatile
    private var dataBlock: DataBlock? = null

    data class DataBlock(
        val imports: List<String> = emptyList(),
        val variables: Map<String, String> = emptyMap()
    )

    private companion object {
        val NODE_KEYS: JsonReader.Options = JsonReader.Options.of(
            "type", "id", "persistence", "attributes", "layoutParams", "children",
            "interaction", "accessibility", "focusable", "touchMode", "bindings"
        )
    }

    fun getDataBlock(): DataBlock? = dataBlock

    override fun parse(inputStream: InputStream): LayoutNode {
        // Format detection: MRPH binary by its magic, JSON documents start with '{', anything else is MorphoML.
        val input = if (inputStream.markSupported()) inputStream else java.io.BufferedInputStream(inputStream)
        input.mark(8192)
        val head = ByteArray(5)
        val got = input.read(head)
        input.reset()
        if (MorphoBinary.isBinary(head, got)) {
            val (node, data) = MorphoBinary.decodeWithData(input.readBytes())
            dataBlock = data
            return node
        }
        input.mark(8192)
        var first = input.read()
        while (first == ' '.code || first == '\n'.code || first == '\r'.code || first == '\t'.code) first = input.read()
        input.reset()
        if (first == '<'.code) {
            // Android layout XML: imported on the fly (one streaming pass).
            dataBlock = null
            return com.morpho.tooling.AndroidXmlImporter.import(input).root
        }
        if (first != '{'.code) {
            dataBlock = null
            return MorphoMlParser().parse(input)
        }
        val reader = JsonReader.of(input.source().buffer())
        var root: LayoutNode? = null
        var version: Int = 1

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "version" -> version = reader.nextInt()
                "data" -> dataBlock = readDataBlock(reader)
                "root" -> root = readViewNode(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return root ?: throw IllegalArgumentException("Layout missing 'root' element")
    }

    private fun readDataBlock(reader: JsonReader): DataBlock {
        var imports: List<String> = emptyList()
        var variables: Map<String, String> = emptyMap()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "imports" -> {
                    val list = mutableListOf<String>()
                    reader.beginArray()
                    while (reader.hasNext()) list.add(reader.nextString())
                    reader.endArray()
                    imports = list
                }
                "variables" -> {
                    val map = HashMap<String, String>()
                    reader.beginObject()
                    while (reader.hasNext()) map[reader.nextName()] = reader.nextString()
                    reader.endObject()
                    variables = map
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return DataBlock(imports, variables)
    }

    private fun readViewNode(reader: JsonReader): LayoutNode {
        var type: String? = null
        var id: String? = null
        var persistence: PersistenceMode = PersistenceMode.TRANSIENT
        var attributes: Map<String, Any>? = null
        var layoutParams: Map<String, Any>? = null
        var children: MutableList<LayoutNode>? = null
        var interaction: Map<String, ActionBinding>? = null
        var accessibility: AccessibilityMetadata? = null
        var focusable: Boolean? = null
        var touchMode: TouchMode? = null
        var bindings: Map<String, String>? = null

        reader.beginObject()
        while (reader.hasNext()) {
            // selectName matches the key against pre-built options without allocating a String per key.
            when (reader.selectName(NODE_KEYS)) {
                0 -> type = reader.nextString()
                1 -> id = reader.nextString()
                2 -> persistence = PersistenceMode.valueOf(reader.nextString().uppercase())
                3 -> attributes = readMap(reader)
                4 -> layoutParams = readMap(reader)
                5 -> {
                    reader.beginArray()
                    val list = ArrayList<LayoutNode>(8)
                    while (reader.hasNext()) list.add(readViewNode(reader))
                    reader.endArray()
                    children = list
                }
                6 -> interaction = readInteraction(reader)
                7 -> accessibility = readAccessibility(reader)
                8 -> focusable = reader.nextBoolean()
                9 -> touchMode = TouchMode.valueOf(reader.nextString().uppercase())
                10 -> bindings = readStringMap(reader)
                else -> { reader.nextName(); reader.skipValue() }
            }
        }
        reader.endObject()

        return LayoutNode(
            type = type ?: throw IllegalArgumentException("ViewNode missing 'type'"),
            id = id,
            persistence = persistence,
            attributes = attributes,
            layoutParams = layoutParams,
            children = children,
            interaction = interaction,
            accessibility = accessibility,
            focusable = focusable,
            touchMode = touchMode,
            bindings = bindings
        )
    }

    private fun readStringMap(reader: JsonReader): Map<String, String> {
        val map = HashMap<String, String>()
        reader.beginObject()
        while (reader.hasNext()) {
            map[reader.nextName()] = reader.nextString()
        }
        reader.endObject()
        return map
    }

    private fun readMap(reader: JsonReader): Map<String, Any> {
        val map = HashMap<String, Any>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            val value = readValue(reader)
            if (value != null) {
                map[key] = value
            }
        }
        reader.endObject()
        return map
    }

    private fun readValue(reader: JsonReader): Any? {
        return when (reader.peek()) {
            JsonReader.Token.BEGIN_ARRAY -> {
                reader.beginArray()
                val list = ArrayList<Any?>()
                while (reader.hasNext()) {
                    val v = readValue(reader)
                    if (v != null) list.add(v)
                }
                reader.endArray()
                list
            }
            JsonReader.Token.BEGIN_OBJECT -> readMap(reader)
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> {
                // Ints stay ints: reading everything as Double turned
                // padding:16 into the float bits of 16.0 downstream
                // (review round 1 #2).
                // Plain integers (the common case) skip double parsing.
                val t = reader.nextString()
                t.toIntOrNull() ?: t.toDouble().let { d -> val i = d.toInt(); if (d == i.toDouble()) i else d.toFloat() }
            }
            JsonReader.Token.BOOLEAN -> reader.nextBoolean()
            JsonReader.Token.NULL -> reader.nextNull()
            else -> {
                reader.skipValue()
                null
            }
        }
    }

    private fun readInteraction(reader: JsonReader): Map<String, ActionBinding> {
        val map = HashMap<String, ActionBinding>(4)
        reader.beginObject()
        while (reader.hasNext()) {
            map[reader.nextName()] = readActionBinding(reader)
        }
        reader.endObject()
        return map
    }

    private fun readActionBinding(reader: JsonReader): ActionBinding {
        var action: String? = null
        var target: String? = null
        var debounceMs: Int? = null
        var preventDoubleTap: Boolean? = null
        var doubleTapWindowMs: Int? = null
        var validator: String? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "action" -> action = reader.nextString()
                "target" -> target = reader.nextString()
                "debounceMs" -> debounceMs = reader.nextInt()
                "preventDoubleTap" -> preventDoubleTap = reader.nextBoolean()
                "doubleTapWindowMs" -> doubleTapWindowMs = reader.nextInt()
                "validator" -> validator = reader.nextString()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return ActionBinding(
            action = action ?: throw IllegalArgumentException("ActionBinding missing 'action'"),
            target = target,
            debounceMs = debounceMs,
            preventDoubleTap = preventDoubleTap,
            doubleTapWindowMs = doubleTapWindowMs,
            validator = validator
        )
    }

    private fun readAccessibility(reader: JsonReader): AccessibilityMetadata {
        var contentDescription: String? = null
        var nextFocusDown: String? = null
        var nextFocusUp: String? = null
        var nextFocusLeft: String? = null
        var nextFocusRight: String? = null
        var nextFocusForward: String? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "contentDescription" -> contentDescription = reader.nextString()
                "nextFocusDown" -> nextFocusDown = reader.nextString()
                "nextFocusUp" -> nextFocusUp = reader.nextString()
                "nextFocusLeft" -> nextFocusLeft = reader.nextString()
                "nextFocusRight" -> nextFocusRight = reader.nextString()
                "nextFocusForward" -> nextFocusForward = reader.nextString()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return AccessibilityMetadata(
            contentDescription = contentDescription,
            nextFocusDown = nextFocusDown,
            nextFocusUp = nextFocusUp,
            nextFocusLeft = nextFocusLeft,
            nextFocusRight = nextFocusRight,
            nextFocusForward = nextFocusForward
        )
    }
}
