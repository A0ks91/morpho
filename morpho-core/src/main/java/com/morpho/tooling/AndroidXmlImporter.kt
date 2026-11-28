package com.morpho.tooling

import com.morpho.core.parser.AccessibilityMetadata
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlWriter
import java.io.InputStream

/**
 * Converts an Android layout XML file into a Morpho [LayoutNode] tree, which can then be
 * written as MorphoML or the MRPH binary format.
 *
 * One streaming pass over the XML (a hand-written scanner, no pull-parser objects), no intermediate DOM.
 *
 * Mapping:
 * - the tag's package is dropped (`android.widget.TextView` is `TextView`)
 * - `android:id="@+id/title"` becomes the node id `title`
 * - `layout_width`, `layout_height`, `layout_weight`, `layout_margin*` go to layout params
 *   (`fill_parent` becomes `match_parent`, `Start`/`End` margins become left/right)
 * - `onClick` becomes a click action with the method name as its action
 * - `contentDescription` goes to accessibility
 * - a value containing `@{...}` is a binding expression
 * - every other `android:` or `app:` attribute becomes a view attribute of the same name;
 *   `true`/`false` and whole numbers become Boolean and Int, everything else stays a string
 * - `tools:` attributes and `xmlns` declarations are design-time only and are skipped
 * - `merge` becomes a FrameLayout; `include`, `fragment` and `ViewStub` become `Include`, `Fragment` and
 *   `ViewStub` nodes that the engine expands when it inflates (see IncludeResolver)
 *
 * Warnings are collected in [Result.warnings] instead of failing, so a mostly convertible file
 * still converts.
 */
public object AndroidXmlImporter {
    public class Result(
        public val root: LayoutNode,
        public val warnings: List<String>,
    )

    public fun import(xml: String): Result = run(xml)

    public fun import(stream: InputStream): Result = run(String(stream.readBytes(), Charsets.UTF_8))

    public fun toMorphoMl(xml: String): String = MorphoMlWriter.write(import(xml).root)

    public fun toBinary(xml: String): ByteArray = MorphoBinary.encode(import(xml).root)

    private class Frame(
        val builder: NodeBuilder,
        val tag: String,
    ) {
        val children = ArrayList<LayoutNode>(4)
    }

    private fun fail(
        msg: String,
        s: String,
        pos: Int,
    ): Nothing {
        var line = 1
        for (i in 0 until minOf(pos, s.length)) if (s[i] == '\n') line++
        throw IllegalArgumentException("Invalid layout XML: $msg (line $line)")
    }

    // ASCII first: the Unicode tables are only consulted for non-ASCII characters.
    private fun isNameChar(c: Char): Boolean =
        if (c.code < 128) (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') || c == '_' || c == ':' || c == '.' || c == '-' else c.isLetterOrDigit()

    private fun isSpace(c: Char): Boolean =
        if (c.code < 128) c == ' ' || c == '\n' || c == '\t' || c == '\r' || c == '\u000B' || c == '\u000C' || (c in '\u001C'..'\u001F') else c.isWhitespace()

    /** Hand-written single-pass scanner: no pull-parser objects, names and values are cut straight from the text. */
    private fun run(s: String): Result {
        val warnings = ArrayList<String>()
        val stack = ArrayList<Frame>()
        val n = s.length
        var root: LayoutNode? = null
        var skipDepth = 0
        var toolsPrefixes: ArrayList<String>? = null
        var i = 0
        while (i < n) {
            val lt = s.indexOf('<', i)
            if (lt < 0) break
            i = lt + 1
            if (i >= n) fail("unexpected end of document", s, i)
            val c = s[i]
            if (c == '?') {
                val e = s.indexOf("?>", i)
                if (e < 0) fail("unterminated <? ?>", s, i)
                i = e + 2
                continue
            }
            if (c == '!') {
                if (s.startsWith("!--", i)) {
                    val e = s.indexOf("-->", i + 3)
                    if (e < 0) fail("unterminated comment", s, i)
                    i = e + 3
                } else if (s.startsWith("![CDATA[", i)) {
                    val e = s.indexOf("]]>", i)
                    if (e <
                        0
                    ) {
                        fail("unterminated CDATA", s, i)
                    }
                    i = e + 3
                } else {
                    var d = 0
                    while (i < n) {
                        val ch = s[i++]
                        if (ch == '<') {
                            d++
                        } else if (ch == '>') {
                            if (d == 0) break else d--
                        }
                    }
                }
                continue
            }
            if (c == '/') {
                val e = s.indexOf('>', i)
                if (e < 0) fail("unterminated end tag", s, i)
                val name = s.substring(i + 1, e).trim()
                i = e + 1
                if (skipDepth > 0) {
                    skipDepth--
                    continue
                }
                if (stack.isEmpty()) fail("unexpected end tag </$name>", s, i)
                val top = stack.removeAt(stack.size - 1)
                if (top.tag != name) fail("end tag </$name> does not match <${top.tag}>", s, i)
                val node = top.builder.build(top.children)
                if (stack.isEmpty()) root = node else stack[stack.size - 1].children.add(node)
                continue
            }
            // start tag
            val nameStart = i
            while (i < n && isNameChar(s[i])) i++
            if (i == nameStart) fail("bad tag name", s, i)
            val tag = s.substring(nameStart, i)
            val simple = simpleName(tag)
            val skipThis = skipDepth > 0 || simple == "requestFocus"
            val builder =
                if (skipThis) {
                    null
                } else {
                    NodeBuilder(
                        when (simple) {
                            "merge" -> "FrameLayout"
                            "include" -> "Include"
                            "fragment" -> "Fragment"
                            else -> simple
                        },
                    )
                }
            var selfClose = false
            while (true) {
                while (i < n && isSpace(s[i])) i++
                if (i >= n) fail("unterminated tag <$tag>", s, i)
                val ch = s[i]
                if (ch == '>') {
                    i++
                    break
                }
                if (ch == '/') {
                    if (i + 1 < n && s[i + 1] == '>') {
                        selfClose = true
                        i += 2
                        break
                    } else {
                        fail("bad tag <$tag>", s, i)
                    }
                }
                val an = i
                while (i < n && isNameChar(s[i])) i++
                if (i == an) fail("bad attribute in <$tag>", s, i)
                val rawName = s.substring(an, i)
                while (i < n && isSpace(s[i])) i++
                if (i >= n || s[i] != '=') fail("attribute $rawName has no value", s, i)
                i++
                while (i < n && isSpace(s[i])) i++
                if (i >= n || (s[i] != '"' && s[i] != '\'')) fail("attribute $rawName is not quoted", s, i)
                val q = s[i]
                val vs = i + 1
                val ve = s.indexOf(q, vs)
                if (ve < 0) fail("unterminated attribute value", s, i)
                i = ve + 1
                if (rawName.startsWith("xmlns:")) {
                    if (s.regionMatches(vs, TOOLS_NS, 0, TOOLS_NS.length) && ve - vs == TOOLS_NS.length) {
                        (toolsPrefixes ?: ArrayList<String>(1).also { toolsPrefixes = it }).add(rawName.substring(6))
                    }
                    continue
                }
                if (builder == null) continue
                var value = s.substring(vs, ve)
                if (value.indexOf('&') >= 0) value = unescape(value)
                builder.put(rawName, value, warnings, s, an, toolsPrefixes)
            }
            if (skipThis) {
                if (!selfClose) skipDepth++
            } else if (selfClose) {
                val node = builder!!.build(emptyList())
                if (stack.isEmpty()) root = node else stack[stack.size - 1].children.add(node)
            } else {
                if (stack.size >= com.morpho.core.parser.MAX_LAYOUT_DEPTH) fail("Layout nesting too deep (max ${com.morpho.core.parser.MAX_LAYOUT_DEPTH})", s, i)
                stack.add(Frame(builder!!, tag))
            }
        }
        if (stack.isNotEmpty()) fail("unclosed element <${stack[stack.size - 1].tag}>", s, n)
        return Result(root ?: throw IllegalArgumentException("Layout XML has no root element"), warnings)
    }

    private fun unescape(v: String): String {
        val sb = StringBuilder(v.length)
        var i = 0
        while (i < v.length) {
            val c = v[i]
            if (c != '&') {
                sb.append(c)
                i++
                continue
            }
            val e = v.indexOf(';', i)
            if (e < 0) {
                sb.append(c)
                i++
                continue
            }
            when (val ent = v.substring(i + 1, e)) {
                "amp" -> sb.append('&')
                "lt" -> sb.append('<')
                "gt" -> sb.append('>')
                "quot" -> sb.append('"')
                "apos" -> sb.append('\'')
                else -> {
                    val cp =
                        if (ent.startsWith("#x")) {
                            ent.substring(2).toIntOrNull(16)
                        } else if (ent.startsWith("#")) {
                            ent.substring(1).toIntOrNull()
                        } else {
                            null
                        }
                    if (cp != null && Character.isValidCodePoint(cp)) sb.appendCodePoint(cp) else sb.append('&').append(ent).append(';')
                }
            }
            i = e + 1
        }
        return sb.toString()
    }

    private const val TOOLS_NS = "http://schemas.android.com/tools"

    private fun simpleName(tag: String): String {
        val dot = tag.lastIndexOf('.')
        return if (dot < 0) tag else tag.substring(dot + 1)
    }

    private class NodeBuilder(
        val type: String,
    ) {
        private val attributes = HashMap<String, Any>(8)
        private var layoutParams: HashMap<String, Any>? = null
        private var bindings: HashMap<String, String>? = null
        private var interaction: HashMap<String, ActionBinding>? = null
        private var description: String? = null
        private var id: String? = null

        fun put(
            rawName: String,
            value: String,
            warnings: MutableList<String>,
            src: String,
            pos: Int,
            toolsPrefixes: List<String>?,
        ) {
            if (rawName == "xmlns") return
            val colon = rawName.indexOf(':')
            if (colon >= 0) {
                val prefix = rawName.substring(0, colon)
                if (prefix == "tools" || (toolsPrefixes != null && prefix in toolsPrefixes)) return
            }
            val name = if (colon < 0) rawName else rawName.substring(colon + 1)
            when (name) {
                "id" -> id = value.substringAfterLast('/')
                "contentDescription" -> description = value
                "layout_width" -> lp()["width"] = dimension(value)
                "layout_height" -> lp()["height"] = dimension(value)
                "layout_weight" -> value.toFloatOrNull()?.let { lp()["weight"] = it }
                "layout_margin" -> lp()["margin"] = value
                "layout_marginLeft" -> lp()["marginLeft"] = value
                "layout_marginRight" -> lp()["marginRight"] = value
                "layout_marginStart" -> lp()["marginStart"] = value
                "layout_marginEnd" -> lp()["marginEnd"] = value
                "layout_marginHorizontal" -> lp()["marginHorizontal"] = value
                "layout_marginVertical" -> lp()["marginVertical"] = value
                "layout_gravity" -> lp()["layoutGravity"] = value
                "layout_marginTop" -> lp()["marginTop"] = value
                "layout_marginBottom" -> lp()["marginBottom"] = value
                "onClick" -> (interaction ?: HashMap<String, ActionBinding>().also { interaction = it })["onClick"] = ActionBinding(value)
                else ->
                    // Other layout_* attributes (constraints, relative rules, grid cells) go to the
                    // parent-specific layout params; LayoutParamsFactory ignores the ones its parent does not use.
                    if (name.startsWith("layout_")) {
                        lp()[name.removePrefix("layout_")] = typed(value)
                    } else if (value.contains("@{")) {
                        (bindings ?: HashMap<String, String>().also { bindings = it })[name] = value
                    } else {
                        attributes[name] = typed(value)
                    }
            }
        }

        private fun lp(): HashMap<String, Any> = layoutParams ?: HashMap<String, Any>().also { layoutParams = it }

        private fun dimension(v: String): Any = if (v == "fill_parent") "match_parent" else v

        // Same typing as the JSON scanner: whole numbers are Int, decimals are
        // Float, so a layout compiles to the same tree whether it came from
        // XML or JSON (the old version left decimals as strings).
        private fun typed(v: String): Any {
            if (v == "true") return true
            if (v == "false") return false
            val c = if (v.isEmpty()) ' ' else v[0]
            if (c.isDigit() || c == '-' || c == '.') {
                v.toIntOrNull()?.let { return it }
                if (v.any { it == '.' || it == 'e' || it == 'E' }) {
                    v.toDoubleOrNull()?.let { d ->
                        val i = d.toInt()
                        return if (d == i.toDouble() && !d.isInfinite()) i else d.toFloat()
                    }
                }
            }
            return v
        }

        fun build(children: List<LayoutNode>) =
            LayoutNode(
                type = type,
                id = id,
                attributes = attributes.takeIf { it.isNotEmpty() },
                layoutParams = layoutParams,
                children = children.takeIf { it.isNotEmpty() },
                interaction = interaction,
                accessibility = description?.let { AccessibilityMetadata(contentDescription = it) },
                bindings = bindings,
            )
    }
}
