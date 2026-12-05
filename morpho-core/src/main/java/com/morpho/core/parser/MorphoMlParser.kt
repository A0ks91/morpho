package com.morpho.core.parser

import com.morpho.core.error.MorphoParseException
import java.io.InputStream

/** Syntax error in a MorphoML document, with a 1-based position. */
public class MorphoMlException(
    message: String,
    public val line: Int,
    public val column: Int,
) : MorphoParseException(
    com.morpho.core.error.MorphoException.Code.PARSE_SYNTAX,
    message,
    null,
    com.morpho.core.error.ErrorContext(source = "MorphoML", line = line, column = column),
)

/**
 * Parser for MorphoML, Morpho's own layout language (see docs/LANGUAGE.md).
 *
 * ```
 * Column(padding=16, width=match_parent) {
 *   Text("Hello @{user.name}", size=18sp, color=#333333)
 *   Button("Go", onClick=navigate:detail)
 * }
 * ```
 *
 * One forward pass over the characters: no regex, no backtracking, no token
 * objects. The only allocations are the nodes and their small maps.
 *
 * A value may also be marked, which is what [MorphoMlWriter] writes: three
 * characters state where the value goes and what type it is, so the parser
 * neither infers the type nor looks up the destination by name.
 * `a` attribute, `p` layout param, `e` event, `b` binding, `i` id,
 * `d` content description; then `s` string, `i` int, `f` float, `b` bool.
 * `Text(as:Hello, ai:16)` is the text "Hello" and the int attribute 16.
 * Unmarked values keep the inference below, so older documents load unchanged.
 */
public class MorphoMlParser : LayoutParser {
    override fun parse(inputStream: InputStream): LayoutNode = parse(String(inputStream.readBytes(), Charsets.UTF_8))

    public fun parse(source: String): LayoutNode = Cursor(source).document()

    private class Cursor(
        private val s: String,
    ) {
        private var i = 0

        // Set by value(): the destination and type letters of a marked value, EOF when unmarked.
        private var valueDest = EOF
        private var valueType = EOF

        // Only a source containing "@{" can produce a binding, so the search per value is skipped when it does not.
        private val bindingsPossible = s.indexOf("@{") >= 0

        // One lookup per distinct argument name instead of five set and map checks per argument.
        private val routes = HashMap<String, Route>(32)

        fun document(): LayoutNode {
            skipTrivia()
            // Document directives come before the root; only @name exists: the layout's own update
            // identity, the MorphoML form of the JSON document's top-level "name".
            var docName: String? = null
            while (peek() == '@') {
                i++
                val directive = identifier() ?: fail("Expected a directive after '@'")
                if (directive != "name") fail("Unknown directive '@$directive' (only @name exists)")
                if (docName != null) fail("@name is declared twice")
                while (i < s.length && isSpace(s[i])) i++
                docName =
                    if (peek() == '"') {
                        quoted()
                    } else {
                        val start = i
                        while (i < s.length && !isSpace(s[i]) && s[i] != '/') i++
                        if (i == start) fail("@name needs a value")
                        s.substring(start, i)
                    }
                if (docName!!.isEmpty()) fail("@name needs a value")
                skipTrivia()
            }
            val node = node()
            skipTrivia()
            if (i < s.length) fail("Unexpected '${s[i]}' after the root node")
            return docName?.let { node.copy(name = it) } ?: node
        }

        private var depth = 0

        private fun node(): LayoutNode {
            if (depth >= MAX_LAYOUT_DEPTH) fail("Layout nesting too deep (max $MAX_LAYOUT_DEPTH)")
            depth++
            try {
                val name = identifier() ?: fail("Expected a view type such as Column or Text")
                val b = NodeBuilder(MorphoMlVocabulary.typeFor(name), routes, bindingsPossible)
                MorphoMlVocabulary.defaultsFor(name)?.let { (k, v) -> b.attributes[k] = v }
                skipTrivia()
                if (peek() == '(') {
                    i++
                    args(b)
                }
                skipTrivia()
                if (peek() == '{') {
                    i++
                    val kids = ArrayList<LayoutNode>(4)
                    while (true) {
                        skipTrivia()
                        when (peek()) {
                            '}' -> {
                                i++
                                break
                            }
                            EOF -> fail("Missing '}' for the block opened by $name")
                            else -> kids += node()
                        }
                    }
                    b.children = kids
                }
                return b.build()
            } finally {
                depth--
            }
        }

        private fun args(b: NodeBuilder) {
            var first = true
            while (true) {
                skipTrivia()
                when (peek()) {
                    ')' -> {
                        i++
                        return
                    }
                    EOF -> fail("Missing ')'")
                    ',' -> {
                        i++
                        continue
                    }
                }
                val start = i
                val maybeName = if (peek() != '"') identifier() else null
                skipSpaces()
                if (maybeName != null && peek() == '=') {
                    i++
                    skipSpaces()
                    b.put(maybeName, value(), valueDest)
                } else {
                    // Positional argument: only the first one is allowed, it is the text.
                    i = start
                    if (!first) fail("Only the first argument can be unnamed")
                    b.put("text", value(), valueDest)
                }
                first = false
            }
        }

        private fun value(): Any {
            valueDest = EOF
            valueType = EOF
            if (peek() == '"') return quoted()
            if (i + 2 < s.length && s[i + 2] == ':' && s[i] in DESTINATIONS && s[i + 1] in TYPES) {
                // Marked value: destination, type, colon, then the value itself.
                valueDest = s[i]
                valueType = s[i + 1]
                val body = i + 3
                i = body
                if (peek() == '"') {
                    if (valueType != 's') fail("A quoted value is a string, so type '$valueType' does not fit")
                    return quoted()
                }
                var depth = 0
                var h = 0
                while (i < s.length) {
                    val ch = s[i]
                    if (ch == '{' && i > body && s[i - 1] == '@') {
                        depth++
                    } else if (ch == '}' && depth > 0) {
                        depth--
                    } else if (depth == 0 && (ch == ',' || ch == ')' || ch == '(' || ch == '"' || isSpace(ch))) {
                        break
                    }
                    h = 31 * h + ch.code
                    i++
                }
                if (depth != 0) fail("Missing '}' in binding expression")
                if (i == body) fail("Expected a value after the type marker")
                return when (valueType) {
                    's' -> shared(body, i, h)
                    'i' -> intAt(body, i)
                    'f' -> s.substring(body, i).toFloatOrNull() ?: fail("'${s.substring(body, i)}' is not a valid float")
                    else -> boolAt(body, i)
                }
            }
            // Unmarked value: the original two scans, so hand-written documents read exactly as before.
            val start = i
            var depth = 0
            while (i < s.length) {
                val ch = s[i]
                if (ch == '{' && i > start && s[i - 1] == '@') {
                    depth++
                } else if (ch == '}' && depth > 0) {
                    depth--
                } else if (depth == 0 && (ch == ',' || ch == ')' || ch == '(' || ch == '"' || isSpace(ch))) {
                    break
                }
                i++
            }
            if (depth != 0) fail("Missing '}' in binding expression")
            if (i == start) fail("Expected a value")
            return word(start, i)
        }

        private fun intAt(
            from: Int,
            end: Int,
        ): Int {
            val len = end - from
            if (len > 10) return s.substring(from, end).toIntOrNull() ?: fail("'${s.substring(from, end)}' is not a valid int")
            var k = from
            val neg = s[k] == '-'
            if (neg) k++
            val digits = k
            var v = 0
            while (k < end) {
                val d = s[k] - '0'
                if (d < 0 || d > 9) break
                v = v * 10 + d
                k++
            }
            if (k != end || k == digits) fail("'${s.substring(from, end)}' is not a valid int")
            return if (neg) -v else v
        }

        private fun boolAt(
            from: Int,
            end: Int,
        ): Boolean {
            if (end - from == 4 && s.regionMatches(from, "true", 0, 4)) return true
            if (end - from == 5 && s.regionMatches(from, "false", 0, 5)) return false
            fail("'${s.substring(from, end)}' is not a valid bool")
        }

        private fun quoted(): String {
            i++ // opening quote
            // Fast path: no escapes, so the value is one slice of the source (no StringBuilder).
            var j = i
            while (j < s.length) {
                val ch = s[j]
                if (ch == '"') {
                    val out = s.substring(i, j)
                    i = j + 1
                    return out
                }
                if (ch == '\\') break
                j++
            }
            val sb = StringBuilder()
            while (i < s.length) {
                val ch = s[i++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) break
                        when (val e = s[i++]) {
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            '"', '\\' -> sb.append(e)
                            else -> fail("Unknown escape \\$e")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            fail("Unterminated string")
        }

        private fun literal(
            w: String,
            colon: Int,
        ): Any {
            // Optional explicit types: str:12, int:7, float:2, bool:true. Untyped words keep the coercion below.
            if (colon in 3..5) {
                val body = w.substring(colon + 1)
                when (w.substring(0, colon)) {
                    "str" -> return body
                    "int" -> return body.toIntOrNull() ?: fail("'$body' is not a valid int")
                    "float" -> return body.toFloatOrNull() ?: fail("'$body' is not a valid float")
                    "bool" -> return when (body) {
                        "true" -> true
                        "false" -> false
                        else -> fail("'$body' is not a valid bool")
                    }
                }
            }
            if (w == "true") return true
            if (w == "false") return false
            if (w == "null") return w
            val c = w[0]
            if (c.isDigit() || c == '-' || c == '.') {
                w.toIntOrNull()?.let { return it }
                if (w.indexOf('.') >= 0) w.toFloatOrNull()?.let { return it }
            }
            return w
        }

        private fun identifier(): String? {
            val start = i
            var h = 0
            while (i < s.length) {
                val c = s[i]
                if (!isIdentChar(c)) break
                h = 31 * h + c.code
                i++
            }
            return if (i > start) shared(start, i, h) else null
        }

        // Names and short words repeat on every node: a direct-mapped table hands back the same String
        // (no allocation, and its hash code is already cached for the map puts and the route lookup).
        private val table = arrayOfNulls<String>(512)

        private fun shared(
            start: Int,
            end: Int,
            h: Int,
        ): String {
            val len = end - start
            if (len > 40) return s.substring(start, end)
            val slot = (h xor (h ushr 9)) and 511
            val hit = table[slot]
            if (hit != null && hit.length == len && s.regionMatches(start, hit, 0, len)) return hit
            val r = s.substring(start, end)
            table[slot] = r
            return r
        }

        /** The unquoted word in [start, end) as a typed value, without a substring for numbers and keywords. */
        private fun word(
            start: Int,
            end: Int,
        ): Any {
            val len = end - start
            var h = 0
            var colon = -1
            for (k in start until end) {
                val c = s[k]
                if (c == ':' && colon < 0) colon = k - start
                h = 31 * h + c.code
            }
            if (colon in 3..5) return literal(s.substring(start, end), colon)
            val c0 = s[start]
            if (c0 in '0'..'9' || c0 == '-' || c0 == '.') {
                if (len <= 9) {
                    var k = start
                    val neg = c0 == '-'
                    if (neg) k++
                    if (k < end) {
                        var v = 0
                        while (k < end) {
                            val d = s[k] - '0'
                            if (d < 0 || d > 9) break
                            v = v * 10 + d
                            k++
                        }
                        if (k == end) return if (neg) -v else v
                    }
                }
                return literal(s.substring(start, end), colon)
            }
            if (len == 4 && s.regionMatches(start, "true", 0, 4)) return true
            if (len == 5 && s.regionMatches(start, "false", 0, 5)) return false
            return shared(start, end, h)
        }

        // ASCII first: the Unicode tables are only consulted for non-ASCII characters.
        private fun isIdentChar(c: Char): Boolean =
            if (c.code < 128) (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') || c == '_' || c == '.' else c.isLetterOrDigit()

        private fun isSpace(c: Char): Boolean = if (c.code < 128) c == ' ' || c == '\n' || c == '\t' || c == '\r' || c == '\u000B' || c == '\u000C' || (c in '\u001C'..'\u001F') else c.isWhitespace()

        private fun peek(): Char = if (i < s.length) s[i] else EOF

        private fun skipSpaces() {
            while (i < s.length && (s[i] == ' ' || s[i] == '\t')) i++
        }

        /** Whitespace and // comments. */
        private fun skipTrivia() {
            while (i < s.length) {
                val ch = s[i]
                if (isSpace(ch)) {
                    i++
                } else if (ch == '/' && i + 1 < s.length && s[i + 1] == '/') {
                    while (i < s.length && s[i] != '\n') i++
                } else {
                    break
                }
            }
        }

        private fun fail(msg: String): Nothing {
            var line = 1
            var col = 1
            val end = minOf(i, s.length)
            for (k in 0 until end) {
                if (s[k] == '\n') {
                    line++
                    col = 1
                } else {
                    col++
                }
            }
            throw MorphoMlException(msg, line, col)
        }
    }

    /** Where one argument name goes, decided once per distinct name. */
    private class Route(
        val name: String,
        val kind: Int,
    )

    /** Routes each named argument to the right part of the node. */
    private class NodeBuilder(
        val type: String,
        private val routes: HashMap<String, Route>,
        private val bindingsPossible: Boolean,
    ) {
        val attributes = HashMap<String, Any>(8)
        var layoutParams: HashMap<String, Any>? = null
        var bindings: HashMap<String, String>? = null
        var interaction: HashMap<String, ActionBinding>? = null
        var desc: String? = null
        var focusDown: String? = null
        var focusUp: String? = null
        var focusLeft: String? = null
        var focusRight: String? = null
        var focusForward: String? = null
        var id: String? = null
        var children: List<LayoutNode>? = null

        fun put(
            rawName: String,
            v: Any,
            dest: Char,
        ) {
            if (dest != EOF) {
                // Marked value: the value itself said where it goes, so there is nothing to look up.
                val marked = MorphoMlVocabulary.attrFor(rawName)
                when (dest) {
                    'a' -> attributes[marked] = v
                    'p' -> (layoutParams ?: HashMap<String, Any>().also { layoutParams = it })[marked] = v
                    'b' -> (bindings ?: HashMap<String, String>().also { bindings = it })[marked] = v.toString()
                    'i' -> id = v.toString()
                    'd' -> accessibilityField(marked, v.toString())
                    else -> (interaction ?: HashMap<String, ActionBinding>().also { interaction = it })[marked] = bindingOf(v.toString())
                }
                return
            }
            val route = routes[rawName] ?: routeFor(rawName).also { routes[rawName] = it }
            val name = route.name
            when (route.kind) {
                K_ID -> id = v.toString()
                K_DESC -> accessibilityField(name, v.toString())
                K_PARAM ->
                    (
                        layoutParams
                            ?: HashMap<String, Any>().also { layoutParams = it }
                    )[name] =
                        v
                K_EVENT -> (interaction ?: HashMap<String, ActionBinding>().also { interaction = it })[name] = bindingOf(v.toString())
                else ->
                    if (bindingsPossible && v is String && v.contains("@{")) {
                        (bindings ?: HashMap<String, String>().also { bindings = it })[name] = v
                    } else {
                        attributes[name] = v
                    }
            }
        }

        /**
         * One event value: `action[:target]` then any options as `;name=value`. The options are the ones the JSON form
         * carries (debounceMs, preventDoubleTap, doubleTapWindowMs, validator), so a written layout round trips.
         */
        private fun bindingOf(text: String): ActionBinding {
            var head = text
            var options = ""
            val semi = text.indexOf(';')
            if (semi >= 0) {
                head = text.substring(0, semi)
                options = text.substring(semi + 1)
            }
            val colon = head.indexOf(':')
            val action = if (colon < 0) head else head.substring(0, colon)
            val target = if (colon < 0) null else head.substring(colon + 1)
            var debounce: Int? = null
            var prevent: Boolean? = null
            var window: Int? = null
            var validator: String? = null
            if (options.isNotEmpty()) {
                for (opt in options.split(';')) {
                    val eq = opt.indexOf('=')
                    if (eq <= 0) continue
                    val value = opt.substring(eq + 1)
                    when (opt.substring(0, eq)) {
                        "debounceMs" -> debounce = value.toIntOrNull()
                        "preventDoubleTap" -> prevent = value.toBooleanStrictOrNull()
                        "doubleTapWindowMs" -> window = value.toIntOrNull()
                        "validator" -> validator = value
                    }
                }
            }
            return ActionBinding(action, target, debounce, prevent, window, validator)
        }

        private fun accessibilityField(
            name: String,
            value: String,
        ) {
            when (name) {
                "contentDescription" -> desc = value
                "nextFocusDown" -> focusDown = value
                "nextFocusUp" -> focusUp = value
                "nextFocusLeft" -> focusLeft = value
                "nextFocusRight" -> focusRight = value
                "nextFocusForward" -> focusForward = value
                else -> desc = value
            }
        }

        private fun accessibility(): AccessibilityMetadata? =
            if (desc == null && focusDown == null && focusUp == null && focusLeft == null && focusRight == null && focusForward == null) {
                null
            } else {
                AccessibilityMetadata(desc, focusDown, focusUp, focusLeft, focusRight, focusForward)
            }

        fun build() =
            LayoutNode(
                type = type,
                id = id,
                attributes = attributes.takeIf { it.isNotEmpty() },
                layoutParams = layoutParams,
                children = children,
                interaction = interaction,
                accessibility = accessibility(),
                bindings = bindings,
            )
    }

    private companion object {
        const val EOF = '\u0000'

        fun routeFor(rawName: String): Route {
            val name = MorphoMlVocabulary.attrFor(rawName)
            val kind =
                when {
                    name == "id" -> K_ID
                    name == "contentDescription" || name in ACCESSIBILITY_FOCUS -> K_DESC
                    name in MorphoMlVocabulary.LAYOUT_PARAMS || MorphoMlVocabulary.isParentParam(name) -> K_PARAM
                    name in MorphoMlVocabulary.EVENTS -> K_EVENT
                    else -> K_ATTR
                }
            return Route(name, kind)
        }
        /** Where a marked value goes: attribute, layout param, event, binding, id, content description. */
        const val DESTINATIONS = MorphoMlVocabulary.MARKER_DESTINATIONS

        /** What a marked value is: string, int, float, bool. */
        const val TYPES = MorphoMlVocabulary.MARKER_TYPES
        const val K_ID = 0
        const val K_DESC = 1
        const val K_PARAM = 2
        const val K_EVENT = 3
        const val K_ATTR = 4

        /** Accessibility fields that are not the description; they route to the accessibility map, not attributes. */
        val ACCESSIBILITY_FOCUS = setOf("nextFocusDown", "nextFocusUp", "nextFocusLeft", "nextFocusRight", "nextFocusForward")
    }
}

/** Names the language adds on top of the JSON format. */
public object MorphoMlVocabulary {
    /** First letters of a typed marker: attribute, layout param, event, binding, id, content description. */
    public const val MARKER_DESTINATIONS: String = "apebid"

    /** Second letters of a typed marker: string, int, float, bool. */
    public const val MARKER_TYPES: String = "sifb"

    private val TYPES =
        mapOf(
            "Column" to "LinearLayout",
            "Row" to "LinearLayout",
            "Box" to "FrameLayout",
            "Text" to "TextView",
            "Image" to "ImageView",
            "Scroll" to "ScrollView",
        )
    private val ATTR_ALIASES = mapOf("size" to "textSize", "color" to "textColor")

    public val LAYOUT_PARAMS: Set<String> =
        setOf(
            "width",
            "height",
            "margin",
            "marginLeft",
            "marginTop",
            "marginRight",
            "marginBottom",
            "weight",
            "marginStart",
            "marginEnd",
            "marginHorizontal",
            "marginVertical",
            "layoutGravity",
        )
    public val EVENTS: Set<String> =
        setOf(
            "onClick",
            "onLongClick",
            "onFocusChange",
            "onTextChanged",
            "onTouch",
            "onKey",
            "onScrollChanged",
            "onDoubleClick",
            "onDrag",
            "onHover",
            "onGenericMotion",
            "onCheckedChanged",
            "onEditorAction",
            "onProgressChanged",
            "onItemSelected",
            "onBlur",
            "onFocusGained",
            "onAttach",
            "onDetach",
            "onLayoutChange",
            "onContextClick",
            "onRefresh",
            "onCloseIconClick",
        )

    private val PARENT_PARAM_PREFIXES = listOf("constraint", "constrain", "layout_")
    private val PARENT_PARAMS =
        setOf(
            "below",
            "above",
            "toLeftOf",
            "toRightOf",
            "toStartOf",
            "toEndOf",
            "alignParentTop",
            "alignParentBottom",
            "alignParentLeft",
            "alignParentRight",
            "alignParentStart",
            "alignParentEnd",
            "centerInParent",
            "centerHorizontal",
            "centerVertical",
            "alignTop",
            "alignBottom",
            "alignLeft",
            "alignRight",
            "alignBaseline",
            "row",
            "column",
            "rowSpan",
            "columnSpan",
        )

    /** Parent-specific layout params: constraints, relative rules, grid cells. */
    public fun isParentParam(name: String): Boolean = name in PARENT_PARAMS || PARENT_PARAM_PREFIXES.any { name.startsWith(it) }

    public fun typeFor(name: String): String = TYPES[name] ?: name

    public fun attrFor(name: String): String = ATTR_ALIASES[name] ?: name

    private val COLUMN_DEFAULT = "orientation" to "vertical"
    private val ROW_DEFAULT = "orientation" to "horizontal"

    public fun defaultsFor(name: String): Pair<String, Any>? =
        when (name) {
            "Column" -> COLUMN_DEFAULT
            "Row" -> ROW_DEFAULT
            else -> null
        }
}
