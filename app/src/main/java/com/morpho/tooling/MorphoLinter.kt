package com.morpho.tooling

import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One problem found in a layout. [path] points at the node, e.g. `$.children[1]`. */
data class LintIssue(val severity: Severity, val path: String, val message: String) {
    enum class Severity { ERROR, WARNING }
}

/**
 * Checks a JSON layout without inflating it: syntax, node types, attribute
 * names and duplicate ids. Use it in tests, CI, or before shipping a server
 * layout. Register view adapters first (BuiltinAdapters.registerAll) so type
 * names resolve.
 */
object MorphoLinter {
    private val structural = setOf("type", "children", "id")

    fun lint(json: String): List<LintIssue> {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            return listOf(LintIssue(LintIssue.Severity.ERROR, "$", "Invalid JSON: ${e.message}"))
        }
        val issues = mutableListOf<LintIssue>()
        val ids = HashMap<String, String>()
        visit(root, "$", issues, ids)
        return issues
    }

    private fun visit(node: JSONObject, path: String, out: MutableList<LintIssue>, ids: MutableMap<String, String>) {
        val type = node.optString("type", "")
        if (type.isEmpty()) {
            out += LintIssue(LintIssue.Severity.ERROR, path, "Missing \"type\"")
        } else if (!ViewFactoryRegistry.isRegistered(type)) {
            out += LintIssue(LintIssue.Severity.ERROR, path, "Unknown view type \"$type\"")
        }
        node.optString("id", "").takeIf { it.isNotEmpty() }?.let { id ->
            val first = ids.putIfAbsent(id, path)
            if (first != null) out += LintIssue(LintIssue.Severity.ERROR, path, "Duplicate id \"$id\" (first used at $first)")
        }
        val keys = node.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key in structural) continue
            if (Attr.fromString(key) == 0) {
                out += LintIssue(LintIssue.Severity.WARNING, path, "Unknown attribute \"$key\"")
            }
        }
        if (node.has("children")) {
            val children = node.optJSONArray("children")
            if (children == null) {
                out += LintIssue(LintIssue.Severity.ERROR, path, "\"children\" must be an array")
            } else {
                for (i in 0 until children.length()) {
                    val child = children.optJSONObject(i)
                    val p = "$path.children[$i]"
                    if (child == null) out += LintIssue(LintIssue.Severity.ERROR, p, "Child must be an object")
                    else visit(child, p, out, ids)
                }
            }
        }
    }
}
