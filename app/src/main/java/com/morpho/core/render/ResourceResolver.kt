package com.morpho.core.render

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.util.Log
import android.util.TypedValue
import java.util.concurrent.ConcurrentHashMap

internal object ResourceResolver {
    private val resolvedCache = ConcurrentHashMap<String, Any>(128)

    fun resolve(context: Context, value: String): Any? {
        // Tokens depend on the active theme and night mode, so they are never cached.
        if (value.startsWith("@token/")) return MorphoTheme.resolveToken(context, value.substring(7))
        resolvedCache[value]?.let { return it }

        val result = resolveImpl(context, value)
        if (result != null && resolvedCache.size < 256) {
            resolvedCache[value] = result
        }
        return result
    }

    private fun resolveImpl(context: Context, value: String): Any? {
        val trimmed = value.trim()

        // Check for resource reference: @type/name
        if (trimmed.startsWith("@")) {
            val slashIndex = trimmed.indexOf('/', 1)
            if (slashIndex > 1) {
                val type = trimmed.substring(1, slashIndex)
                val name = trimmed.substring(slashIndex + 1)
                val res = context.resources
                val pkg = context.packageName
                return when (type) {
                    "string" -> resolveString(res, pkg, name)
                    "dimen" -> resolveDimen(res, pkg, name)
                    "color" -> resolveColorRes(res, pkg, name)
                    "integer" -> resolveInteger(res, pkg, name)
                    "bool" -> resolveBool(res, pkg, name)
                    else -> value
                }
            }
        }

        // Check for dimension: number + unit (dp, sp, px, etc.)
        val dimResult = parseDimension(trimmed)
        if (dimResult != null) {
            val (num, unit) = dimResult
            val unitEnum = when (unit) {
                "dp", "dip" -> TypedValue.COMPLEX_UNIT_DIP
                "sp" -> TypedValue.COMPLEX_UNIT_SP
                "px" -> TypedValue.COMPLEX_UNIT_PX
                "mm" -> TypedValue.COMPLEX_UNIT_MM
                "in" -> TypedValue.COMPLEX_UNIT_IN
                "pt" -> TypedValue.COMPLEX_UNIT_PT
                else -> return value
            }
            return TypedValue.applyDimension(unitEnum, num, context.resources.displayMetrics)
        }

        if (trimmed.startsWith("#")) {
            val hex = trimmed.substring(1)
            val expanded = when (hex.length) {
                // #RGB -> #RRGGBB
                3 -> hex.map { "$it$it" }.joinToString("")
                // #RGBA -> #AARRGGBB: Color.parseColor wants alpha first
                // (the old digit-by-digit expansion produced RRGGBBAA).
                4 -> "" + hex[3] + hex[3] + hex[0] + hex[0] + hex[1] + hex[1] + hex[2] + hex[2]
                else -> hex
            }
            return try {
                Color.parseColor("#$expanded")
            } catch (e: Exception) {
                Log.d("ResourceResolver", "Failed to parse color: $value", e)
                null
            }
        }

        return value
    }

    // Manual dimension parsing - avoids Regex allocation
    private fun parseDimension(value: String): Pair<Float, String>? {
        val len = value.length
        if (len < 3) return null // Minimum: "1dp"

        // Find where the unit starts (last non-digit, non-dot, non-minus char)
        var i = len - 1
        while (i >= 0) {
            val c = value[i]
            if (c.isDigit() || c == '.' || c == '-') break
            i--
        }

        if (i < 0 || i == len - 1) return null

        val numStr = value.substring(0, i + 1)
        val unit = value.substring(i + 1).lowercase()
        val num = numStr.toFloatOrNull() ?: return null
        return Pair(num, unit)
    }

    private fun resolveString(res: Resources, pkg: String, name: String): String? {
        val id = res.getIdentifier(name, "string", pkg)
        return if (id != 0) res.getString(id) else null
    }

    private fun resolveDimen(res: Resources, pkg: String, name: String): Float? {
        val id = res.getIdentifier(name, "dimen", pkg)
        return if (id != 0) res.getDimension(id) else null
    }

    private fun resolveColorRes(res: Resources, pkg: String, name: String): Int? {
        val id = res.getIdentifier(name, "color", pkg)
        return if (id != 0) {
            res.getColor(id, null)
        } else null
    }

    private fun resolveInteger(res: Resources, pkg: String, name: String): Int? {
        val id = res.getIdentifier(name, "integer", pkg)
        return if (id != 0) res.getInteger(id) else null
    }

    private fun resolveBool(res: Resources, pkg: String, name: String): Boolean? {
        val id = res.getIdentifier(name, "bool", pkg)
        return if (id != 0) res.getBoolean(id) else null
    }

    fun clearCache() { resolvedCache.clear() }

    /**
     * Parses a color literal without a Context: #RRGGBB, #AARRGGBB, #RGB,
     * #RGBA (alpha-first expansion). Returns null when unparseable.
     */
    fun resolveColorLiteral(value: String): Int? {
        if (!value.startsWith("#")) return null
        val hex = value.substring(1)
        val expanded = when (hex.length) {
            3 -> hex.map { "$it$it" }.joinToString("")
            4 -> "" + hex[3] + hex[3] + hex[0] + hex[0] + hex[1] + hex[1] + hex[2] + hex[2]
            6, 8 -> hex
            else -> return null
        }
        return try { Color.parseColor("#$expanded") } catch (e: Exception) { null }
    }

    /**
     * Resolves a dimension string ("16dp", "8sp", ...) to whole pixels using
     * the system display metrics - usable at compile time, no Context needed.
     */
    fun resolveDimensionPx(value: String): Int? {
        val (num, unit) = parseDimension(value.trim()) ?: return null
        val unitEnum = when (unit) {
            "dp", "dip" -> TypedValue.COMPLEX_UNIT_DIP
            "sp" -> TypedValue.COMPLEX_UNIT_SP
            "px" -> return num.toInt()
            "mm" -> TypedValue.COMPLEX_UNIT_MM
            "in" -> TypedValue.COMPLEX_UNIT_IN
            "pt" -> TypedValue.COMPLEX_UNIT_PT
            else -> return null
        }
        return TypedValue.applyDimension(unitEnum, num, android.content.res.Resources.getSystem().displayMetrics).toInt()
    }
}
