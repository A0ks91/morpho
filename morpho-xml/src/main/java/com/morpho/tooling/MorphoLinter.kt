package com.morpho.tooling

import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlException
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One problem found in a layout. [path] points at the node, e.g. `$.children[1]`. */
public data class LintIssue(
    val severity: Severity,
    val path: String,
    val message: String,
) {
    public enum class Severity { ERROR, WARNING }
}

/**
 * Checks a JSON layout without inflating it: syntax, node types, attribute
 * names and duplicate ids. Use it in tests, CI, or before shipping a server
 * layout. Register view adapters first (BuiltinAdapters.registerAll) so type
 * names resolve.
 */
public object MorphoLinter {
    private val nodeKeys =
        setOf(
            "type",
            "id",
            "persistence",
            "children",
            "attributes",
            "layoutParams",
            "interaction",
            "accessibility",
            "focusable",
            "touchMode",
            "bindings",
        )

    /** Lints JSON (starts with `{`) or MorphoML source. Binary layouts use [lint] with bytes. */
    public fun lint(source: String): List<LintIssue> {
        if (nestingTooDeep(source)) {
            return listOf(LintIssue(LintIssue.Severity.ERROR, "$", "Nesting is deeper than $MAX_NESTING levels"))
        }
        if (source.trimStart().startsWith("{")) return lintJson(source)
        val node =
            try {
                MorphoMlParser().parse(source)
            } catch (e: MorphoMlException) {
                return listOf(LintIssue(LintIssue.Severity.ERROR, "line ${e.line}, column ${e.column}", e.message ?: "Syntax error"))
            }
        return lintJson(JSONObject().put("version", 1).put("root", toJson(node)).toString())
    }

    /** Lints an MRPH binary layout. Same checks as [lint] for JSON and MorphoML. */
    public fun lint(bytes: ByteArray): List<LintIssue> {
        val node =
            try {
                MorphoBinary.decode(bytes)
            } catch (e: Exception) {
                return listOf(LintIssue(LintIssue.Severity.ERROR, "$", "Binary layout is corrupt: ${e.message ?: e::class.java.simpleName}"))
            }
        return lintJson(JSONObject().put("version", 1).put("root", toJson(node)).toString())
    }

    /** Deeper than any real layout: stops the recursive JSON reader and visitor before they overflow the stack. */
    private const val MAX_NESTING = 1000

    /** Counts { and [ nesting outside of strings. */
    private fun nestingTooDeep(source: String): Boolean {
        var depth = 0
        var inString = false
        var i = 0
        while (i < source.length) {
            val c = source[i]
            if (inString) {
                if (c == '\\') i++ else if (c == '"') inString = false
            } else if (c == '"') {
                inString = true
            } else if (c == '{' || c == '[') {
                if (++depth > MAX_NESTING) return true
            } else if (c == '}' || c == ']') {
                depth--
            }
            i++
        }
        return false
    }

    private fun toJson(n: LayoutNode): JSONObject {
        val o = JSONObject().put("type", n.type)
        n.id?.let { o.put("id", it) }
        n.attributes?.let { o.put("attributes", JSONObject(it)) }
        n.layoutParams?.let { o.put("layoutParams", JSONObject(it)) }
        n.bindings?.let { o.put("bindings", JSONObject(it)) }
        n.children?.let { c -> o.put("children", JSONArray().also { a -> c.forEach { k -> a.put(toJson(k)) } }) }
        return o
    }

    private fun lintJson(json: String): List<LintIssue> {
        val root =
            try {
                JSONObject(json)
            } catch (e: JSONException) {
                return listOf(LintIssue(LintIssue.Severity.ERROR, "$", "Invalid JSON: ${e.message}"))
            }
        val issues = mutableListOf<LintIssue>()
        val ids = HashMap<String, String>()
        val hashes = HashMap<Int, String>()
        val rootNode = root.optJSONObject("root")
        if (rootNode == null) {
            issues +=
                LintIssue(LintIssue.Severity.ERROR, "$", "Missing \"root\" object (layout files look like {\"version\":1,\"root\":{...}})")
        } else {
            val envelope = root.keys()
            while (envelope.hasNext()) {
                val k = envelope.next()
                if (k != "root" && k != "version" && k != "data") {
                    issues += LintIssue(LintIssue.Severity.WARNING, "$", "Unknown top-level key \"$k\"")
                }
            }
            visit(rootNode, "$.root", issues, ids, hashes)
        }
        return issues
    }

    private fun visit(
        node: JSONObject,
        path: String,
        out: MutableList<LintIssue>,
        ids: MutableMap<String, String>,
        hashes: MutableMap<Int, String>,
    ) {
        val type = node.optString("type", "")
        if (type.isEmpty()) {
            out += LintIssue(LintIssue.Severity.ERROR, path, "Missing \"type\"")
        } else if (!ViewFactoryRegistry.isRegistered(type)) {
            out += LintIssue(LintIssue.Severity.ERROR, path, "Unknown view type \"$type\"")
        }
        node.optString("id", "").takeIf { it.isNotEmpty() }?.let { id ->
            val first = ids.putIfAbsent(id, path)
            if (first != null) out += LintIssue(LintIssue.Severity.ERROR, path, "Duplicate id \"$id\" (first used at $first)")
            else {
                // View ids are a 31-bit hash of the id string (they must stay the same between runs so saved state matches).
                // Two different ids with the same hash would share one View id, so catch that at lint time.
                val vid = com.morpho.core.inflate.ViewInflator.stableViewId(id)
                val other = hashes.putIfAbsent(vid, id)
                if (other != null && other != id) {
                    out += LintIssue(LintIssue.Severity.ERROR, path, "Id \"$id\" has the same view id hash as \"$other\"; rename one")
                }
            }
        }
        val keys = node.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key !in nodeKeys) {
                out += LintIssue(LintIssue.Severity.WARNING, path, "Unknown node key \"$key\" (attributes go inside \"attributes\")")
            }
        }
        if (node.has("attributes")) {
            val attrs = node.optJSONObject("attributes")
            if (attrs == null) {
                out += LintIssue(LintIssue.Severity.ERROR, path, "\"attributes\" must be an object")
            } else {
                val names = attrs.keys()
                while (names.hasNext()) {
                    val name = names.next()
                    if (Attr.fromString(name) == 0) {
                        out += LintIssue(LintIssue.Severity.WARNING, "$path.attributes", "Unknown attribute \"$name\"")
                    }
                }
            }
        }
        if (node.has("layoutParams")) {
            val lp = node.optJSONObject("layoutParams")
            if (lp == null) {
                out += LintIssue(LintIssue.Severity.ERROR, path, "\"layoutParams\" must be an object")
            } else {
                val names = lp.keys()
                while (names.hasNext()) {
                    val name = names.next()
                    if (com.morpho.core.parser.LayoutKeys.normalize(name) !in com.morpho.core.parser.LayoutKeys.KNOWN) {
                        out += LintIssue(LintIssue.Severity.WARNING, "$path.layoutParams", "Unknown layout param \"$name\"")
                    }
                }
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
                    if (child == null) {
                        out += LintIssue(LintIssue.Severity.ERROR, p, "Child must be an object")
                    } else {
                        visit(child, p, out, ids, hashes)
                    }
                }
            }
        }
    }
}
