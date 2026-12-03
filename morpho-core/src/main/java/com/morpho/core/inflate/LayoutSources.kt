package com.morpho.core.inflate

import android.content.Context
import com.morpho.core.parser.IncludeResolver
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.parser.MoshiStreamingParser
import java.io.InputStream

/**
 * Where `Include` and `ViewStub` layouts come from. The default opens assets by name, trying the
 * name as given, then `.json`, `.mml`, `.xml`. A host can replace it with [opener].
 *
 * A precompiled `<name>.mrph` is asked for first and decoded as MRPH binary: on the 601-node screen
 * that is 143.9 us against about 800 us to parse the same layout from text. A missing, unreadable
 * or corrupt binary falls back to the text layout, so shipping one is never required.
 */
@com.morpho.annot.MorphoInternalApi public object LayoutSources {
    /** Opens the layout called `name`, or returns null. */
    @Volatile public var opener: ((String) -> InputStream?)? = null

    public fun installAssets(context: Context) {
        if (opener != null) return
        val assets = context.applicationContext.assets
        opener = { name ->
            listOf(name, "$name.json", "$name.mml", "$name.xml").firstNotNullOfOrNull { n ->
                try {
                    assets.open(n)
                } catch (e: java.io.IOException) {
                    null
                }
            }
        }
    }

    public fun load(name: String): LayoutNode? {
        val open = opener ?: return null
        try {
            open("$name.mrph")?.use { return ViewPatches.apply(name, MorphoBinary.decode(it.readBytes())) }
        } catch (e: Exception) {
            android.util.Log.w("Morpho", "Precompiled layout $name.mrph failed, using the text layout", e)
        }
        val bytes = open(name)?.use { it.readBytes() } ?: return null
        return try {
            ViewPatches.apply(name, MoshiStreamingParser().parse(bytes.inputStream()))
        } catch (
            e: Exception,
        ) {
            ViewPatches.apply(name, MorphoMlParser().parse(String(bytes, Charsets.UTF_8)))
        }
    }

    /** Expands include, ViewStub and fragment nodes. Returns [node] itself when it has none. */
    public fun expand(node: LayoutNode): LayoutNode {
        if (!IncludeResolver.needsExpansion(node)) return node
        val r = IncludeResolver.expand(node, ::load)
        r.warnings.forEach { android.util.Log.w("Morpho", it) }
        return r.root
    }
}
