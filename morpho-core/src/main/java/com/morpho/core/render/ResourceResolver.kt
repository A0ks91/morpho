package com.morpho.core.render
import androidx.core.graphics.toColorInt

import android.content.Context
import android.graphics.Color
import android.util.Log
import android.util.TypedValue
import java.util.concurrent.ConcurrentHashMap

@com.morpho.annot.MorphoInternalApi public object ResourceResolver {
    private val resolvedCache = ConcurrentHashMap<String, Any>(128)

    public fun resolve(
        context: Context,
        value: String,
    ): Any? {
        // Tokens depend on the active theme and night mode, so they are never cached.
        if (value.startsWith("@token/")) return MorphoTheme.resolveToken(context, value.substring(7))
        // Theme attributes (?attr/colorPrimary, ?android:attr/textColorPrimary) depend on the theme too.
        if (value.startsWith("?")) return resolveThemeAttr(context, value)
        resolvedCache[value]?.let { return it }

        val result = resolveImpl(context, value)
        if (result != null && resolvedCache.size < 256) {
            resolvedCache[value] = result
        }
        return result
    }

    private fun resolveThemeAttr(
        context: Context,
        value: String,
    ): Any? {
        val id = MorphoResources.attrId(context, value)
        if (id == 0) return null
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(id, tv, true)) return null
        return when (tv.type) {
            TypedValue.TYPE_INT_BOOLEAN -> tv.data != 0
            TypedValue.TYPE_DIMENSION -> tv.getDimension(context.resources.displayMetrics)
            TypedValue.TYPE_FLOAT -> java.lang.Float.intBitsToFloat(tv.data)
            TypedValue.TYPE_STRING -> tv.string?.toString()
            TypedValue.TYPE_REFERENCE -> tv.resourceId
            else -> if (tv.type >= TypedValue.TYPE_FIRST_INT && tv.type <= TypedValue.TYPE_LAST_INT) tv.data else null
        }
    }

    private fun resolveImpl(
        context: Context,
        value: String,
    ): Any? {
        val trimmed = value.trim()

        // Check for resource reference: @type/name
        if (trimmed.startsWith("@")) {
            val ref = MorphoResources.parse(trimmed)
            if (ref != null) {
                val id = MorphoResources.idOf(context, trimmed)
                val res = context.resources
                return when (ref.type) {
                    "string" -> if (id != 0) res.getString(id) else null
                    "dimen" -> if (id != 0) res.getDimension(id) else null
                    "color" -> if (id != 0) res.getColor(id, null) else null
                    "integer" -> if (id != 0) res.getInteger(id) else null
                    "bool" -> if (id != 0) res.getBoolean(id) else null
                    else -> value
                }
            }
        }

        // Check for dimension: number + unit (dp, sp, px, etc.)
        val dimResult = parseDimension(trimmed)
        if (dimResult != null) {
            val (num, unit) = dimResult
            val unitEnum =
                when (unit) {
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
            val expanded =
                when (hex.length) {
                    // #RGB -> #RRGGBB
                    3 -> hex.map { "$it$it" }.joinToString("")
                    // #RGBA -> #AARRGGBB: Color.parseColor wants alpha first
                    // (the old digit-by-digit expansion produced RRGGBBAA).
                    4 -> "" + hex[3] + hex[3] + hex[0] + hex[0] + hex[1] + hex[1] + hex[2] + hex[2]
                    else -> hex
                }
            return try {
                "#$expanded".toColorInt()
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

    public fun clearCache() {
        resolvedCache.clear()
    }

    /**
     * Parses a color literal without a Context: #RRGGBB, #AARRGGBB, #RGB,
     * #RGBA (alpha-first expansion). Returns null when unparseable.
     */
    public fun resolveColorLiteral(value: String): Int? {
        if (!value.startsWith("#")) return null
        val hex = value.substring(1)
        val expanded =
            when (hex.length) {
                3 -> hex.map { "$it$it" }.joinToString("")
                4 -> "" + hex[3] + hex[3] + hex[0] + hex[0] + hex[1] + hex[1] + hex[2] + hex[2]
                6, 8 -> hex
                else -> return null
            }
        return try {
            "#$expanded".toColorInt()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Resolves a dimension string ("16dp", "8sp", ...) to whole pixels using
     * the system display metrics - usable at compile time, no Context needed.
     */
    public fun resolveDimensionPx(value: String): Int? {
        val (num, unit) = parseDimension(value.trim()) ?: return null
        val unitEnum =
            when (unit) {
                "dp", "dip" -> TypedValue.COMPLEX_UNIT_DIP
                "sp" -> TypedValue.COMPLEX_UNIT_SP
                "px" -> return num.toInt()
                "mm" -> TypedValue.COMPLEX_UNIT_MM
                "in" -> TypedValue.COMPLEX_UNIT_IN
                "pt" -> TypedValue.COMPLEX_UNIT_PT
                else -> return null
            }
        return TypedValue
            .applyDimension(
                unitEnum,
                num,
                android.content.res.Resources
                    .getSystem()
                    .displayMetrics,
            ).toInt()
    }
}
