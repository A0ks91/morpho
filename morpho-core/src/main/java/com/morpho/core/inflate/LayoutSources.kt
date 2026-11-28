package com.morpho.core.inflate

import android.content.Context
import com.morpho.core.parser.IncludeResolver
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.parser.MoshiStreamingParser
import java.io.InputStream

/**
 * Where `Include` and `ViewStub` layouts come from. The default opens assets by name, trying the
 * name as given, then `.json`, `.mml`, `.xml`. A host can replace it with [opener].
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
        val bytes = open(name)?.use { it.readBytes() } ?: return null
        return try {
            MoshiStreamingParser().parse(bytes.inputStream())
        } catch (
            e: Exception,
        ) {
            MorphoMlParser().parse(String(bytes, Charsets.UTF_8))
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
