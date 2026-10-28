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

    private var childArray = arrayOfNulls<LayoutNode>(64)
    private var childCount = 0

    private var valueArray = arrayOfNulls<Any?>(32)
    private var valueCount = 0

    private val mapBuffer = HashMap<String, Any>(32)
    private val actionBuffer = HashMap<String, ActionBinding>(8)
    private var dataBlock: DataBlock? = null

    // Pre-allocated lists for children to avoid allocation per node
    private val childList = ArrayList<LayoutNode>(16)

    private fun resetBuffers() {
        childCount = 0
        valueCount = 0
        mapBuffer.clear()
        actionBuffer.clear()
        dataBlock = null
        childList.clear()
    }

    data class DataBlock(
        val imports: List<String> = emptyList(),
        val variables: Map<String, String> = emptyMap()
    )

    fun getDataBlock(): DataBlock? = dataBlock

    override fun parse(inputStream: InputStream): LayoutNode {
        val reader = JsonReader.of(inputStream.source().buffer())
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
            when (reader.nextName()) {
                "type" -> type = reader.nextString()
                "id" -> id = reader.nextString()
                "persistence" -> persistence = PersistenceMode.valueOf(reader.nextString().uppercase())
                "attributes" -> attributes = readMap(reader)
                "layoutParams" -> layoutParams = readMap(reader)
                "children" -> {
                    childCount = 0
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (childCount >= childArray.size) {
                            val newArray = arrayOfNulls<LayoutNode>(childArray.size * 2)
                            childArray.copyInto(newArray, 0, 0, childCount)
                            childArray = newArray
                        }
                        childArray[childCount++] = readViewNode(reader)
                    }
                    reader.endArray()
                    childList.clear()
                    childList.ensureCapacity(childCount)
                    for (i in 0 until childCount) childList.add(childArray[i]!!)
                    children = childList
                }
                "interaction" -> interaction = readInteraction(reader)
                "accessibility" -> accessibility = readAccessibility(reader)
                "focusable" -> focusable = reader.nextBoolean()
                "touchMode" -> touchMode = TouchMode.valueOf(reader.nextString().uppercase())
                "bindings" -> bindings = readStringMap(reader)
                else -> reader.skipValue()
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
        mapBuffer.clear()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            val value = readValue(reader)
            if (value != null) {
                mapBuffer[key] = value
            }
        }
        reader.endObject()
        // Return a copy to avoid mutation issues
        return HashMap(mapBuffer)
    }

    private fun readValue(reader: JsonReader): Any? {
        return when (reader.peek()) {
            JsonReader.Token.BEGIN_ARRAY -> {
                valueCount = 0
                reader.beginArray()
                while (reader.hasNext()) {
                    if (valueCount >= valueArray.size) {
                        val newArray = arrayOfNulls<Any?>(valueArray.size * 2)
                        valueArray.copyInto(newArray, 0, 0, valueCount)
                        valueArray = newArray
                    }
                    valueArray[valueCount++] = readValue(reader)
                }
                reader.endArray()
                val list = ArrayList<Any?>(valueCount)
                for (i in 0 until valueCount) {
                    val v = valueArray[i]
                    if (v != null) list.add(v)
                }
                list
            }
            JsonReader.Token.BEGIN_OBJECT -> readMap(reader)
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> reader.nextDouble()
            JsonReader.Token.BOOLEAN -> reader.nextBoolean()
            JsonReader.Token.NULL -> reader.nextNull()
            else -> {
                reader.skipValue()
                null
            }
        }
    }

    private fun readInteraction(reader: JsonReader): Map<String, ActionBinding> {
        actionBuffer.clear()
        reader.beginObject()
        while (reader.hasNext()) {
            val event = reader.nextName()
            actionBuffer[event] = readActionBinding(reader)
        }
        reader.endObject()
        return actionBuffer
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
