package com.morpho.core.parser

import android.util.SparseArray
import com.morpho.core.lifecycle.PersistenceMode
import com.squareup.moshi.JsonReader
import okio.buffer
import okio.source
import java.io.InputStream

class StreamingBlueprintReader(stream: InputStream) {
    private val reader = JsonReader.of(stream.source().buffer())
    private val attrIdCache = AttrIdCache()

    fun read(): ViewBlueprint {
        var root: ViewBlueprint? = null
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "root" -> root = readNode()
                "version" -> reader.nextInt()
                "data" -> reader.skipValue()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return root ?: error("No root element")
    }

    private fun readNode(): ViewBlueprint {
        var type = ""
        var id: String? = null
        var persistence = PersistenceMode.TRANSIENT
        var attrs = SparseArray<Any?>(8)
        var lp: LayoutParamsBlueprint? = null
        var children: List<ViewBlueprint> = emptyList()
        var interactKeys = intArrayOf()
        var interactActions = emptyArray<ActionBinding>()
        var focusable: Boolean? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (val name = reader.nextName()) {
                "type" -> type = reader.nextString()
                "id" -> id = reader.nextString()
                "persistence" -> persistence = PersistenceMode.valueOf(reader.nextString().uppercase())
                "attributes" -> attrs = readAttrs()
                "layoutParams" -> lp = readLayoutParams()
                "children" -> children = readChildren()
                "interaction" -> {
                    val (k, a) = readInteraction()
                    interactKeys = k; interactActions = a
                }
                "focusable" -> focusable = reader.nextBoolean()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        val typedAttrs = TypedAttributeArray.fromSparseArray(attrs, attrIdCache)

        var flags = 0
        if (focusable == true) flags = flags or 1
        if (interactKeys.isNotEmpty()) flags = flags or 2

        return ViewBlueprint(
            type = type,
            id = id,
            persistence = persistence,
            attrs = attrs,
            typedAttrs = typedAttrs,
            layoutParams = lp ?: LayoutParamsBlueprint.DEFAULT,
            children = children,
            interactKeys = interactKeys,
            interactActions = interactActions,
            flags = flags
        )
    }

    private fun readAttrs(): SparseArray<Any?> {
        val sparse = SparseArray<Any?>(16)
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            val id = attrIdCache.get(name)
            val value = readTypedValue()
            if (value != null) sparse.put(id, value)
        }
        reader.endObject()
        return sparse
    }

    private fun readTypedValue(): Any? {
        return when (reader.peek()) {
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> {
                val d = reader.nextDouble()
                val i = d.toInt()
                if (d == i.toDouble()) i else d.toFloat()
            }
            JsonReader.Token.BOOLEAN -> reader.nextBoolean()
            JsonReader.Token.NULL -> { reader.nextNull<Unit>(); null }
            JsonReader.Token.BEGIN_ARRAY -> {
                reader.beginArray()
                val list = mutableListOf<Any?>()
                while (reader.hasNext()) list.add(readTypedValue())
                reader.endArray()
                list
            }
            JsonReader.Token.BEGIN_OBJECT -> readMapValue()
            else -> { reader.skipValue(); null }
        }
    }

    private fun readMapValue(): Map<String, Any> {
        val map = HashMap<String, Any>(4)
        reader.beginObject()
        while (reader.hasNext()) {
            val k = reader.nextName()
            val v = readTypedValue()
            if (v != null) map[k] = v
        }
        reader.endObject()
        return map
    }

    private fun readLayoutParams(): LayoutParamsBlueprint {
        var width = LayoutParamsBlueprint.WRAP_CONTENT
        var height = LayoutParamsBlueprint.WRAP_CONTENT
        var margin = 0
        var marginLeft = 0
        var marginTop = 0
        var marginRight = 0
        var marginBottom = 0
        var weight = 0f
        var gravity: Int? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "width" -> width = parseDimension(readTypedValue())
                "height" -> height = parseDimension(readTypedValue())
                "margin" -> margin = (readTypedValue() as? Number)?.toInt() ?: 0
                "marginLeft" -> marginLeft = (readTypedValue() as? Number)?.toInt() ?: 0
                "marginTop" -> marginTop = (readTypedValue() as? Number)?.toInt() ?: 0
                "marginRight" -> marginRight = (readTypedValue() as? Number)?.toInt() ?: 0
                "marginBottom" -> marginBottom = (readTypedValue() as? Number)?.toInt() ?: 0
                "weight" -> weight = (readTypedValue() as? Number)?.toFloat() ?: 0f
                "gravity" -> gravity = (readTypedValue() as? Number)?.toInt()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return LayoutParamsBlueprint(
            width = width,
            height = height,
            margins = Margins(
                left = marginLeft.takeIf { it != 0 } ?: margin,
                top = marginTop.takeIf { it != 0 } ?: margin,
                right = marginRight.takeIf { it != 0 } ?: margin,
                bottom = marginBottom.takeIf { it != 0 } ?: margin
            ),
            weight = weight,
            gravity = gravity ?: -1
        )
    }

    private fun parseDimension(value: Any?): Int {
        return when (value) {
            "match_parent" -> LayoutParamsBlueprint.MATCH_PARENT
            "wrap_content" -> LayoutParamsBlueprint.WRAP_CONTENT
            is Number -> value.toInt()
            else -> LayoutParamsBlueprint.WRAP_CONTENT
        }
    }

    private fun readChildren(): List<ViewBlueprint> {
        reader.beginArray()
        val list = mutableListOf<ViewBlueprint>()
        while (reader.hasNext()) {
            list.add(readNode())
        }
        reader.endArray()
        return list
    }

    private fun readInteraction(): Pair<IntArray, Array<ActionBinding>> {
        val keys = mutableListOf<Int>()
        val actions = mutableListOf<ActionBinding>()
        reader.beginObject()
        while (reader.hasNext()) {
            val event = reader.nextName()
            keys.add(attrIdCache.get(event))
            actions.add(readActionBinding())
        }
        reader.endObject()
        return Pair(keys.toIntArray(), actions.toTypedArray())
    }

    private fun readActionBinding(): ActionBinding {
        var action = ""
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

        return ActionBinding(action, target, debounceMs, preventDoubleTap, doubleTapWindowMs, validator)
    }
}
