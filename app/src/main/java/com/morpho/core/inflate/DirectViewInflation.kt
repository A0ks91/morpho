package com.morpho.core.inflate

import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.morpho.core.ir.DirectMappedBinary
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import com.morpho.view.adapter.ViewPropertyApplyer
import java.nio.ByteBuffer

class DirectViewInflation private constructor(
    private val context: Context,
    private val binary: DirectMappedBinary
) {
    companion object {
        fun fromBinary(context: Context, buffer: ByteBuffer): DirectViewInflation? {
            val binary =
                DirectMappedBinary.mmapFromBytes(ByteArray(buffer.remaining()).also { buffer.get(it) })
                    ?: return null
            return if (binary.isValid) DirectViewInflation(context, binary) else null
        }

        fun fromMappedBinary(context: Context, binary: DirectMappedBinary): DirectViewInflation {
            return DirectViewInflation(context, binary)
        }
    }

    fun inflate(nodeIndex: Int = 0): View {
        val attrs = binary.getNodeAttributes(nodeIndex)
        val type = resolveType(nodeIndex)
        val blueprint = createBlueprintFromPacked(type, attrs)
        val view = createView(type)

        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        @Suppress("UNCHECKED_CAST")
        val adapter = ViewFactoryRegistry.getAdapter(type) as? ViewAdapter<View>
        adapter?.applyAttributes(view, blueprint)

        // Recursively inflate children
        val childCount = binary.getNodeAttrCount(nodeIndex)
        if (childCount > 0 && view is android.view.ViewGroup) {
            // This is a simplified approach - in reality we'd need to know child node indices
            // For now, we just inflate the single node
        }

        return view
    }

    // Read view type from binary - stored in the node entry
    private fun resolveType(nodeIndex: Int): String {
        val entryPos = DirectMappedBinary.HEADER_SIZE + nodeIndex * DirectMappedBinary.NODE_ENTRY_SIZE
        // The type is encoded in the binary - we need to read it
        // For now, we check common attributes to infer type
        val attrs = binary.getNodeAttributes(nodeIndex)
        if (attrs.hasKey(com.morpho.core.render.Attr.SRC)) return "ImageView"
        if (attrs.hasKey(com.morpho.core.render.Attr.TEXT)) return "TextView"
        if (attrs.hasKey(com.morpho.core.render.Attr.ORIENTATION)) return "LinearLayout"
        return "FrameLayout"
    }

    private fun createView(type: String): View = when (type) {
        "TextView" -> TextView(context)
        "LinearLayout" -> LinearLayout(context)
        "ImageView" -> ImageView(context)
        "Button" -> Button(context)
        "FrameLayout" -> FrameLayout(context)
        "ScrollView" -> ScrollView(context)
        else -> View(context)
    }

    private fun createBlueprintFromPacked(
        type: String,
        attrs: PackedAttributeArray
    ): com.morpho.core.parser.ViewBlueprint {
        return com.morpho.core.parser.ViewBlueprint(
            type = type,
            id = null,
            attrs = attrs.toSparseArray(),
            packedAttrs = attrs,
            interactKeys = IntArray(0),
            interactActions = emptyArray(),
            accessKeys = IntArray(0),
            accessValues = emptyArray(),
            layoutParams = com.morpho.core.parser.LayoutParamsBlueprint.DEFAULT,
            children = emptyList(),
            flags = 0
        )
    }
}
