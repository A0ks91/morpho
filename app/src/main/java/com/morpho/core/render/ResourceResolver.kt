package com.morpho.core.render

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.util.TypedValue
import java.util.concurrent.ConcurrentHashMap

object ResourceResolver {
    private val resolvedCache = ConcurrentHashMap<String, Any>(128)

    private val dimPattern = Regex("""^(\d+(?:\.\d+)?)(dp|sp|px|dip|sip|mm|in|pt)$""", RegexOption.IGNORE_CASE)
    private val resPattern = Regex("""^@(string|dimen|color|drawable|integer|bool)/(.+)$""")

    fun resolve(context: Context, value: String): Any? {
        resolvedCache[value]?.let { return it }

        val result = resolveImpl(context, value)
        if (result != null && resolvedCache.size < 256) {
            resolvedCache[value] = result
        }
        return result
    }

    private fun resolveImpl(context: Context, value: String): Any? {
        val resMatch = resPattern.matchEntire(value.trim())
        if (resMatch != null) {
            val type = resMatch.groupValues[1]
            val name = resMatch.groupValues[2]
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

        val dimMatch = dimPattern.matchEntire(value.trim())
        if (dimMatch != null) {
            val num = dimMatch.groupValues[1].toFloatOrNull() ?: return value
            val unit = dimMatch.groupValues[2].lowercase()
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

        if (value.startsWith("#")) {
            val hex = value.substring(1)
            val expanded = when (hex.length) {
                3 -> hex.map { "$it$it" }.joinToString("")
                4 -> hex.map { "$it$it" }.joinToString("")
                else -> hex
            }
            return try { Color.parseColor("#$expanded") } catch (_: Exception) { null }
        }

        return value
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
}
