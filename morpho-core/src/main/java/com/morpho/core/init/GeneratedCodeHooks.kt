package com.morpho.core.init

import android.util.Log
import com.morpho.core.parser.ViewBlueprint
import java.lang.reflect.Method

/**
 * Optional bridge to `com.morpho.generated` classes produced by the Morpho KSP
 * processor in the consuming module (app or sample).
 *
 * The library never depends on generated code at compile time: a consumer that
 * applies the processor gets its build-time registrations and precompiled
 * layouts picked up reflectively, and a consumer without the processor sees no
 * cost beyond one failed Class.forName per class, cached on first use.
 */
@com.morpho.annot.MorphoInternalApi public object GeneratedCodeHooks {
    private const val TAG = "GeneratedCodeHooks"
    private const val PKG = "com.morpho.generated"

    private val getBlueprint: Method? by lazy { staticMethod("$PKG.PrecompiledBlueprints", "getBlueprint") }

    /**
     * Returns the build-time compiled blueprint for [name], or null when the
     * consumer has no generated blueprints or none under that name.
     */
    public fun precompiledBlueprint(name: String): ViewBlueprint? {
        val method = getBlueprint ?: return null
        return try {
            method.invoke(null, name) as? ViewBlueprint
        } catch (e: Exception) {
            Log.w(TAG, "Precompiled blueprint lookup failed for $name", e)
            null
        }
    }

    private val getBindingTable: Method? by lazy { staticMethod("$PKG.PrecompiledBlueprints", "getBindingTable") }
    private val getDocumentName: Method? by lazy { staticMethod("$PKG.PrecompiledBlueprints", "getDocumentName") }

    /**
     * The document `"name"` the precompiled layout [name] declared at build time, or null when it
     * declared none (or the consumer's generated code predates document names). This is how a view
     * patch registered under a layout's own `"name"` still finds a layout that is inflated by its
     * precompiled cache key.
     */
    public fun precompiledDocumentName(name: String): String? {
        val method = getDocumentName ?: return null
        return try {
            method.invoke(null, name) as? String
        } catch (e: Exception) {
            Log.w(TAG, "Precompiled document-name lookup failed for $name", e)
            null
        }
    }
    private val getDataVariables: Method? by lazy { staticMethod("$PKG.PrecompiledBlueprints", "getDataVariables") }
    private val layouts = java.util.concurrent.ConcurrentHashMap<String, com.morpho.core.parser.CompiledLayout>()

    /**
     * The precompiled layout for [name] with its binding table and data-variable defaults,
     * so precompiled layouts bind like runtime-compiled ones. Built once per name.
     */
    @Suppress("UNCHECKED_CAST")
    public fun precompiledLayout(name: String): com.morpho.core.parser.CompiledLayout? {
        layouts[name]?.let { return it }
        val blueprint = precompiledBlueprint(name) ?: return null
        return try {
            val table = getBindingTable?.invoke(null, name) as? Map<String, List<Array<String>>>
            val vars = getDataVariables?.invoke(null, name) as? Map<String, String>
            com.morpho.core.parser.PrecompiledSupport
                .compiled(blueprint, table, vars)
                .also { layouts[name] = it }
        } catch (e: Exception) {
            Log.w(TAG, "Precompiled binding table failed for $name; using blueprint only", e)
            com.morpho.core.parser
                .CompiledLayout(blueprint)
        }
    }

    /**
     * Runs generated registrations (adapters, direct attribute setters) when
     * the consuming module produced them. Called once from initialization.
     */
    public fun registerAll() {
        // Ids first: adapters and setters resolve custom attribute names to these ids.
        invokeStatic("$PKG.MorphoAttrIds", "register")
        invokeStatic("$PKG.CompiledAdapters", "registerAll")
        invokeStatic("$PKG.CompiledAttributeSetters", "registerAll")
    }

    private fun invokeStatic(
        className: String,
        method: String,
    ) {
        try {
            Class.forName(className).getMethod(method).invoke(null)
            Log.i(TAG, "Registered $className")
        } catch (e: ClassNotFoundException) {
            // Normal when the consumer does not apply the KSP processor.
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register $className", e)
        }
    }

    private fun staticMethod(
        className: String,
        method: String,
    ): Method? =
        try {
            Class.forName(className).getMethod(method, String::class.java)
        } catch (e: Exception) {
            null
        }
}
