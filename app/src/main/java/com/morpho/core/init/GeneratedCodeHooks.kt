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
internal object GeneratedCodeHooks {

    private const val TAG = "GeneratedCodeHooks"
    private const val PKG = "com.morpho.generated"

    private val getBlueprint: Method? by lazy { staticMethod("$PKG.PrecompiledBlueprints", "getBlueprint") }

    /**
     * Returns the build-time compiled blueprint for [name], or null when the
     * consumer has no generated blueprints or none under that name.
     */
    fun precompiledBlueprint(name: String): ViewBlueprint? {
        val method = getBlueprint ?: return null
        return try {
            method.invoke(null, name) as? ViewBlueprint
        } catch (e: Exception) {
            Log.w(TAG, "Precompiled blueprint lookup failed for $name", e)
            null
        }
    }

    /**
     * Runs generated registrations (adapters, direct attribute setters) when
     * the consuming module produced them. Called once from initialization.
     */
    fun registerAll() {
        invokeStatic("$PKG.CompiledAdapters", "registerAll")
        invokeStatic("$PKG.CompiledAttributeSetters", "registerAll")
    }

    private fun invokeStatic(className: String, method: String) {
        try {
            Class.forName(className).getMethod(method).invoke(null)
            Log.i(TAG, "Registered $className")
        } catch (e: ClassNotFoundException) {
            // Normal when the consumer does not apply the KSP processor.
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register $className", e)
        }
    }

    private fun staticMethod(className: String, method: String): Method? = try {
        Class.forName(className).getMethod(method, String::class.java)
    } catch (e: Exception) {
        null
    }
}
