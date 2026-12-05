package com.morpho.tooling

import com.morpho.core.parser.AccessibilityMetadata
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlVocabulary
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
 *   (`fill_parent` becomes `match_parent`, `Start`/`End` margins stay `marginStart`/`marginEnd` and follow RTL when rendered)
 * - `onClick` becomes a click action with the method name as its action; every other Morpho event name
 *   (`app:onCloseIconClick`, `app:onLongClick`, ...) is accepted the same way, since Android XML has no attribute for them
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
 *
 * ## Verification
 *
 * [import] refuses a document instead of converting part of it. It checks, each with the line:
 * the document is well-formed (tags balance, one root, quoted values), the root and element names are
 * XML names, namespace declarations are one of `android`, `app`, `tools`, `morpho` and every used
 * prefix is declared, an `id` is `@+id/name` or `@id/name` and is not declared twice, a value starting
 * with `@` or `?` is a resource or theme reference, a size or margin is a dimension, the document is
 * under [MAX_XML_CHARS] and nesting under [MAX_LAYOUT_DEPTH]. Document type declarations, entities and
 * processing instructions other than the XML declaration are refused: they can point at something
 * outside the document. [verify] returns the same problems without converting.
 *
 * ## Typed XML
 *
 * Android XML leaves the type of every value to the reader, which is why the importer has to guess
 * that `true` is a Boolean and `16` an Int. Typed XML writes the same markers the MorphoML format
 * writes, so a document says where each value goes and what it is:
 *
 * ```
 * <TextView
 *     android:id="is:title"
 *     android:text="as:Hello"
 *     android:textSize="as:16sp"
 *     android:maxLines="ai:2"
 *     android:enabled="ab:true"
 *     app:visible="bs:@{loading}"
 *     android:onClick="es:onSubmit"
 *     app:layout_constraintTop_toTopOf="ps:parent"
 *     android:layout_width="ps:match_parent" />
 * ```
 *
 * The first letter is the destination (`a` attribute, `p` layout param, `e` event, `b` binding,
 * `i` id, `d` content description) and the second the type (`s` string, `i` int, `f` float,
 * `b` boolean). The destination has to agree with the attribute name, so a marked value can never
 * land in the wrong place. [import] with `typed = true` refuses a value without a marker, and
 * `android:id="@+id/title"` is still accepted because that form already says both.
 *
 * Plain Android XML stays the default: every value is read by its text, and [Result.inferred] says
 * what the importer decided for each attribute so the guess is visible instead of silent.
 */
public object AndroidXmlImporter {
    public class Result(
        public val root: LayoutNode,
        public val warnings: List<String>,
        /**
         * Plain XML only: one line per attribute saying where its value went and what it was read as,
         * such as `android:text -> attribute string`. Typed XML infers nothing, so this is empty.
         */
        public val inferred: List<String> = emptyList(),
    )

    public fun import(
        xml: String,
        typed: Boolean = false,
    ): Result = run(xml, typed)

    public fun import(
        stream: InputStream,
        typed: Boolean = false,
    ): Result = run(String(stream.readBytes(), Charsets.UTF_8), typed)

    /**
     * True when [xml] is written in typed form: it has at least one `android:` or `app:` value (ids and
     * `@`/`?` references aside) and every such value starts with a type marker (`as:`, `ps:`, `pf:`, `es:`...).
     * A plain layout always has a value without one (`match_parent` has no marker), so the two forms never
     * mix up. Used by the engine to pick the mode for a file it is handed, since the file does not say.
     */
    public fun looksTyped(xml: String): Boolean {
        var markers = 0
        for (m in ATTRIBUTE_VALUE.findAll(xml)) {
            val name = m.groupValues[1]
            val value = m.groupValues[2]
            if (name == "id" || value.startsWith("@") || value.startsWith("?")) continue
            if (!MARKER.containsMatchIn(value)) return false
            markers++
        }
        return markers > 0
    }

    private val ATTRIBUTE_VALUE = Regex("""\b(?:android|app):([A-Za-z_][\w]*)\s*=\s*"([^"]*)"""")

    public fun toMorphoMl(xml: String): String = MorphoMlWriter.write(import(xml).root)

    /**
     * Every problem the importer can see in [xml], each with its line, or an empty list when the
     * document is valid. [import] refuses a document that has any of them.
     */
    public fun verify(
        xml: String,
        typed: Boolean = false,
    ): List<String> =
        try {
            import(xml, typed)
            emptyList()
        } catch (e: com.morpho.core.error.MorphoParseException) {
            val message = e.reason
            when {
                message.startsWith("Invalid layout XML:\n") ->
                    message.substringAfter('\n').lineSequence().filter { it.isNotBlank() }.toList()
                message.startsWith("Invalid layout XML: ") -> listOf(message.removePrefix("Invalid layout XML: "))
                else -> listOf(message)
            }
        }

    public fun toBinary(xml: String): ByteArray = MorphoBinary.encode(import(xml).root)

    private class Frame(
        val builder: NodeBuilder,
        val tag: String,
    ) {
        val children = ArrayList<LayoutNode>(4)
    }

    private fun fail(
        msg: String,
        lines: LineIndex,
        pos: Int,
    ): Nothing =
        throw com.morpho.core.error.MorphoParseException(
            com.morpho.core.error.MorphoException.Code.XML_INVALID,
            "Invalid layout XML: $msg",
            null,
            com.morpho.core.error.ErrorContext(source = "Android XML", line = lines.lineOf(pos)),
        )

    /**
     * Line numbers for one document, built once. Counting newlines from the start of the text on every
     * lookup is quadratic in the document size: on a 2000-node layout that alone was 5.9 seconds of the
     * import. The offsets are collected in one pass and each lookup binary searches them.
     */
    private class LineIndex(private val text: String) {
        private val newlines: IntArray =
            run {
                var count = 0
                for (c in text) if (c == '\n') count++
                val offsets = IntArray(count)
                var k = 0
                for (idx in text.indices) if (text[idx] == '\n') offsets[k++] = idx
                offsets
            }

        fun lineOf(pos: Int): Int {
            val at = pos.coerceIn(0, text.length)
            var lo = 0
            var hi = newlines.size
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (newlines[mid] < at) lo = mid + 1 else hi = mid
            }
            return lo + 1
        }
    }

    // ASCII first: the Unicode tables are only consulted for non-ASCII characters.
    private fun isNameChar(c: Char): Boolean =
        if (c.code < 128) (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') || c == '_' || c == ':' || c == '.' || c == '-' else c.isLetterOrDigit()

    private fun isSpace(c: Char): Boolean =
        if (c.code < 128) c == ' ' || c == '\n' || c == '\t' || c == '\r' || c == '\u000B' || c == '\u000C' || (c in '\u001C'..'\u001F') else c.isWhitespace()

    /** Hand-written single-pass scanner: no pull-parser objects, names and values are cut straight from the text. */
    private fun run(
        s: String,
        typed: Boolean,
    ): Result {
        if (s.length > MAX_XML_CHARS) fail("document is larger than $MAX_XML_CHARS characters", LineIndex(s), 0)
        val lines = LineIndex(s)
        val warnings = ArrayList<String>()
        // Verification collects every problem it can see and refuses the document at the end, so one
        // run reports all of them instead of the first.
        val problems = ArrayList<String>()
        val namespaces = HashMap<String, String>(4)
        val idLines = HashMap<String, Int>()
        val inferred = LinkedHashSet<String>()
        val stack = ArrayList<Frame>()
        val n = s.length
        var root: LayoutNode? = null
        var docName: String? = null
        var skipDepth = 0
        var toolsPrefixes: ArrayList<String>? = null
        var i = 0
        while (i < n) {
            val lt = s.indexOf('<', i)
            if (lt < 0) break
            i = lt + 1
            if (i >= n) fail("unexpected end of document", lines, i)
            val c = s[i]
            if (c == '?') {
                val e = s.indexOf("?>", i)
                if (e < 0) fail("unterminated <? ?>", lines, i)
                // Only the XML declaration is allowed: a stylesheet or any other instruction can pull
                // in something from outside the document.
                val isDeclaration = s.startsWith("?xml", i) && i + 4 < n && isSpace(s[i + 4])
                if (!isDeclaration) problems += "line ${lines.lineOf(i)}: processing instruction <?${s.substring(minOf(i + 1, n), minOf(e, i + 24))}?> is not allowed"
                i = e + 2
                continue
            }
            if (c == '!') {
                if (s.startsWith("!--", i)) {
                    val e = s.indexOf("-->", i + 3)
                    if (e < 0) fail("unterminated comment", lines, i)
                    i = e + 3
                } else if (s.startsWith("![CDATA[", i)) {
                    val e = s.indexOf("]]>", i)
                    if (e <
                        0
                    ) {
                        fail("unterminated CDATA", lines, i)
                    }
                    i = e + 3
                } else {
                    // A document type declaration can define entities and point at external files, so
                    // it is refused instead of skipped.
                    val decl = s.substring(i + 1, minOf(n, i + 10)).uppercase()
                    if (decl.startsWith("DOCTYPE") || decl.startsWith("ENTITY") || decl.startsWith("ELEMENT") || decl.startsWith("ATTLIST")) {
                        problems += "line ${lines.lineOf(i)}: document type declarations and entities are not allowed"
                    }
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
                if (e < 0) fail("unterminated end tag", lines, i)
                val name = s.substring(i + 1, e).trim()
                i = e + 1
                if (skipDepth > 0) {
                    skipDepth--
                    continue
                }
                if (stack.isEmpty()) fail("unexpected end tag </$name>", lines, i)
                val top = stack.removeAt(stack.size - 1)
                if (top.tag != name) fail("end tag </$name> does not match <${top.tag}>", lines, i)
                val node = top.builder.build(top.children)
                if (stack.isEmpty()) {
                    if (root != null) problems += "line ${lines.lineOf(i)}: a second root element <$name>; a layout has one root"
                    root = node
                } else {
                    stack[stack.size - 1].children.add(node)
                }
                continue
            }
            // start tag
            val nameStart = i
            while (i < n && isNameChar(s[i])) i++
            if (i == nameStart) fail("bad tag name", lines, i)
            val tag = s.substring(nameStart, i)
            val first = tag[0]
            if (!first.isLetter() && first != '_') {
                problems += "line ${lines.lineOf(nameStart)}: '$tag' is not a valid element name"
            }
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
            var attrNames: ArrayList<String>? = null
            while (true) {
                while (i < n && isSpace(s[i])) i++
                if (i >= n) fail("unterminated tag <$tag>", lines, i)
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
                        fail("bad tag <$tag>", lines, i)
                    }
                }
                val an = i
                while (i < n && isNameChar(s[i])) i++
                if (i == an) fail("bad attribute in <$tag>", lines, i)
                val rawName = s.substring(an, i)
                while (i < n && isSpace(s[i])) i++
                if (i >= n || s[i] != '=') fail("attribute $rawName has no value", lines, i)
                i++
                while (i < n && isSpace(s[i])) i++
                if (i >= n || (s[i] != '"' && s[i] != '\'')) fail("attribute $rawName is not quoted", lines, i)
                val q = s[i]
                val vs = i + 1
                val ve = s.indexOf(q, vs)
                if (ve < 0) fail("unterminated attribute value", lines, i)
                i = ve + 1
                // XML forbids a repeated attribute and a raw '<' inside a value; Android's own parser refuses both.
                val seenNames = attrNames ?: ArrayList<String>(8).also { attrNames = it }
                if (seenNames.contains(rawName)) problems += "line ${lines.lineOf(an)}: <$tag> has the attribute $rawName twice" else seenNames.add(rawName)
                for (k in vs until ve) {
                    if (s[k] == '<') {
                        problems += "line ${lines.lineOf(an)}: $rawName contains '<', which XML only allows as &lt;"
                        break
                    }
                }
                if (rawName.startsWith("xmlns:")) {
                    val prefix = rawName.substring(6)
                    val uri = s.substring(vs, ve)
                    if (uri !in KNOWN_NAMESPACES) {
                        problems += "line ${lines.lineOf(an)}: unknown namespace \"$uri\" for prefix '$prefix' (known: ${KNOWN_NAMESPACES.values.joinToString(", ")})"
                    }
                    namespaces[prefix] = uri
                    if (uri == TOOLS_NS) (toolsPrefixes ?: ArrayList<String>(1).also { toolsPrefixes = it }).add(prefix)
                    continue
                }
                // morpho:name on the root names the document: the layout's own update identity for
                // view patches, the Android-XML form of the JSON document's top-level "name".
                val colonAt = rawName.indexOf(':')
                if (colonAt > 0 && rawName.substring(colonAt + 1) == "name" && namespaces[rawName.substring(0, colonAt)] == MORPHO_NS) {
                    val nameLine = lines.lineOf(an)
                    if (stack.isNotEmpty()) {
                        problems += "line $nameLine: morpho:name is only allowed on the root element"
                    } else if (docName != null) {
                        problems += "line $nameLine: morpho:name is declared twice"
                    } else {
                        var v = s.substring(vs, ve)
                        if (v.indexOf('&') >= 0) v = unescape(v)
                        if (v.isEmpty()) problems += "line $nameLine: morpho:name is empty" else docName = v
                    }
                    continue
                }
                if (builder == null) continue
                var value = s.substring(vs, ve)
                if (value.indexOf('&') >= 0) value = unescape(value)
                val marked = checkAttribute(rawName, value, an, lines, namespaces, toolsPrefixes, problems, idLines, inferred, typed)
                builder.put(rawName, value, warnings, marked, problems, lines, an, toolsPrefixes)
            }
            if (skipThis) {
                if (!selfClose) skipDepth++
            } else if (selfClose) {
                val node = builder!!.build(emptyList())
                if (stack.isEmpty()) {
                    if (root != null) problems += "line ${lines.lineOf(nameStart)}: a second root element <$tag>; a layout has one root"
                    root = node
                } else {
                    stack[stack.size - 1].children.add(node)
                }
            } else {
                if (stack.size >= com.morpho.core.parser.MAX_LAYOUT_DEPTH) fail("Layout nesting too deep (max ${com.morpho.core.parser.MAX_LAYOUT_DEPTH})", lines, i)
                stack.add(Frame(builder!!, tag))
            }
        }
        if (stack.isNotEmpty()) fail("unclosed element <${stack[stack.size - 1].tag}>", lines, n)
        if (problems.isNotEmpty()) {
            throw com.morpho.core.error.MorphoParseException(com.morpho.core.error.MorphoException.Code.XML_INVALID, "Invalid layout XML:\n" + problems.take(MAX_PROBLEMS).joinToString("\n"))
        }
        val rootNode =
            root ?: throw com.morpho.core.error.MorphoParseException(com.morpho.core.error.MorphoException.Code.PARSE_MISSING_FIELD, "Layout XML has no root element", null, com.morpho.core.error.ErrorContext(source = "Android XML", expected = "one root element", actual = "none"))
        return Result(
            docName?.let { rootNode.copy(name = it) } ?: rootNode,
            warnings,
            if (typed) emptyList() else inferred.toList(),
        )
    }

    /** A value written with a MorphoML marker: where it goes, what it is, and the value itself. */
    private class Marked(
        val dest: Char,
        val type: Char,
        val body: String,
    )

    /**
     * What an attribute can be checked against without guessing: a typed document has a marker on
     * every value and the marker agrees with the attribute name, the namespace prefix is declared and
     * known, a resource reference has the form `@type/name`, `@+id/name` or `?attr/name`, an id is one
     * of those and is not declared twice, and the layout sizes and margins are dimensions.
     *
     * Returns the marker of a typed value, or null in plain mode where [NodeBuilder.put] reads the
     * value from its text.
     */
    private fun checkAttribute(
        rawName: String,
        value: String,
        pos: Int,
        lines: LineIndex,
        namespaces: Map<String, String>,
        toolsPrefixes: List<String>?,
        problems: MutableList<String>,
        idLines: MutableMap<String, Int>,
        inferred: MutableSet<String>,
        typed: Boolean,
    ): Marked? {
        val line = lines.lineOf(pos)
        val colon = rawName.indexOf(':')
        val prefix = if (colon > 0) rawName.substring(0, colon) else ""
        if (prefix in (toolsPrefixes ?: emptyList()) || prefix == "tools") return null
        if (prefix.isNotEmpty() && prefix !in namespaces && prefix !in KNOWN_PREFIXES) {
            problems += "line $line: $rawName uses the prefix '$prefix', which the document does not declare"
            return null
        }
        val name = if (colon > 0) rawName.substring(colon + 1) else rawName
        // One identity per view: plain android:id only. The prefix is stripped everywhere else so
        // app:id or morpho:id would silently act as the id; refuse them instead.
        if (name == "id" && rawName != "android:id") {
            problems += "line $line: $rawName sets a view id; android:id is the only id attribute"
            return null
        }
        val isId = name == "id"
        val idForm = isId && (ID_REFERENCE.matches(value) || value.startsWith("@android:id/"))
        var marked: Marked? = null
        var body = value
        if (typed && !idForm) {
            val m = MARKER.find(value)
            if (m == null) {
                problems += "line $line: $rawName=\"$value\" has no type marker; typed XML writes the value as " +
                    "as:text, ai:2, pi:match_parent, es:onClick, bs:@{x}, ds:description"
                return null
            }
            marked = Marked(m.groupValues[1][0], m.groupValues[2][0], value.substring(m.value.length))
            body = marked.body
            val expected = routeOf(name, body)
            if (marked.dest != expected) {
                problems += "line $line: $rawName=\"$value\" is marked '${marked.dest}' but $rawName is a " +
                    "${destinationName(expected)}, so the value would land in the wrong place"
            }
        } else if (!typed) {
            inferred += "$rawName -> ${destinationName(routeOf(name, body))} ${typeName(body)}"
        }
        if (isId) {
            val id = body.substringAfterLast('/')
            if (!idForm && marked == null) problems += "line $line: $rawName=\"$value\" is not an id reference (@+id/name or @id/name)"
            val first = idLines.put(id, line)
            if (first != null) problems += "line $line: duplicate id '$id', already declared on line $first"
            return marked
        }
        if (body.startsWith("@{") || body.startsWith("morpho:")) return marked
        if (body.startsWith("@") && !REFERENCE.matches(body)) {
            problems += "line $line: $rawName=\"$value\" is not a resource reference (@type/name or @+id/name)"
            return marked
        }
        if (body.startsWith("?") && !THEME_REFERENCE.matches(body)) {
            problems += "line $line: $rawName=\"$value\" is not a theme attribute reference (?attr/name)"
            return marked
        }
        if (name in DIMENSION_ATTRS || name.startsWith("layout_margin")) {
            if (!body.startsWith("@") && !body.startsWith("?") && !DIMENSION.matches(body)) {
                problems += "line $line: $rawName=\"$value\" is not a dimension (16dp, 0dp, match_parent, wrap_content)"
            }
        }
        return marked
    }

    /** Where a value goes, from the attribute name and, for a binding, from the value itself. */
    private fun routeOf(
        name: String,
        body: String,
    ): Char = when {
        name == "id" -> 'i'
        name == "contentDescription" -> 'd'
        name in MorphoMlVocabulary.EVENTS -> 'e'
        name.startsWith("layout_") -> 'p'
        body.contains("@{") -> 'b'
        else -> 'a'
    }

    private fun destinationName(dest: Char): String = when (dest) {
        'i' -> "id"
        'd' -> "content description"
        'e' -> "event"
        'p' -> "layout param"
        'b' -> "binding"
        else -> "attribute"
    }

    /** The type the importer would read from [v] in plain mode, for [Result.inferred]. */
    private fun typeName(v: String): String {
        if (v.contains("@{")) return "binding expression"
        if (v == "true" || v == "false") return "boolean"
        if (hasLeadingZero(v)) return "string"
        if (v.toIntOrNull() != null) return "int"
        if (v.any { it == '.' || it == 'e' || it == 'E' } && v.toDoubleOrNull() != null) return "number"
        return "string"
    }

    /** `007` or `02134` is text (a code, a zip), not the number 7: reading it as an int would drop the zeros. */
    private fun hasLeadingZero(v: String): Boolean {
        val d = if (v.startsWith("-")) 1 else 0
        return v.length > d + 1 && v[d] == '0' && v[d + 1].isDigit()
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
    private const val MORPHO_NS = "http://schemas.android.com/apk/morpho"

    /** Layouts are a few hundred KB; this only stops a document that is not a layout at all. */
    private const val MAX_XML_CHARS = 8 * 1024 * 1024

    /** At most this many problems are listed in one error. */
    private const val MAX_PROBLEMS = 20

    private val KNOWN_NAMESPACES =
        mapOf(
            "http://schemas.android.com/apk/res/android" to "android",
            "http://schemas.android.com/apk/res-auto" to "app",
            "http://schemas.android.com/tools" to "tools",
            "http://schemas.android.com/apk/morpho" to "morpho",
        )
    private val KNOWN_PREFIXES = setOf("android", "app", "tools", "morpho")

    private val REFERENCE = Regex("""^@(\+)?([A-Za-z0-9_.]+:)?[A-Za-z0-9_]+/[A-Za-z0-9_.]+$""")
    private val ID_REFERENCE = Regex("""^@(\+)?([A-Za-z0-9_.]+:)?id/[A-Za-z0-9_.]+$""")
    private val THEME_REFERENCE = Regex("""^\?([A-Za-z0-9_.]+:)?([A-Za-z0-9_.]+/)?[A-Za-z0-9_.]+$""")
    private val DIMENSION = Regex("""^(match_parent|fill_parent|wrap_content|-?\d+(\.\d+)?(dp|dip|sp|px|pt|in|mm)?)$""")
    private val DIMENSION_ATTRS = setOf("layout_width", "layout_height", "padding", "textSize")

    /** A typed value's marker: destination letter, type letter, colon. */
    private val MARKER = Regex("""^([apebid])([sifb]):""")

    private fun simpleName(tag: String): String {
        val dot = tag.lastIndexOf('.')
        if (dot < 0) return tag
        val simple = tag.substring(dot + 1)
        // A bare Toolbar means the Material one; the fully qualified AppCompat Toolbar keeps its own type name.
        return if (simple == "Toolbar" && tag == "androidx.appcompat.widget.Toolbar") "AppCompatToolbar" else simple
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
            marked: Marked?,
            problems: MutableList<String>,
            lines: LineIndex,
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
            // A typed value has already said what it is; without a marker the text decides.
            val text = marked?.body ?: value
            val v: Any = if (marked != null) coerce(marked.type, text, problems, lines, pos) else typed(text)
            when (name) {
                "id" -> id = text.substringAfterLast('/')
                "contentDescription" -> description = text
                "layout_width" -> lp()["width"] = dimension(text)
                "layout_height" -> lp()["height"] = dimension(text)
                "layout_weight" -> text.toFloatOrNull()?.let { lp()["weight"] = it }
                "layout_margin" -> lp()["margin"] = text
                "layout_marginLeft" -> lp()["marginLeft"] = text
                "layout_marginRight" -> lp()["marginRight"] = text
                "layout_marginStart" -> lp()["marginStart"] = text
                "layout_marginEnd" -> lp()["marginEnd"] = text
                "layout_marginHorizontal" -> lp()["marginHorizontal"] = text
                "layout_marginVertical" -> lp()["marginVertical"] = text
                "layout_gravity" -> lp()["layoutGravity"] = text
                "layout_marginTop" -> lp()["marginTop"] = text
                "layout_marginBottom" -> lp()["marginBottom"] = text
                // `onClick` is a real Android attribute; the other events (`app:onCloseIconClick`, `app:onLongClick`, ...) have no XML
                // attribute in Android, so a layout declares them with the same name and they become the same actions.
                in MorphoMlVocabulary.EVENTS -> (interaction ?: HashMap<String, ActionBinding>().also { interaction = it })[name] = ActionBinding(text)
                else ->
                    // Other layout_* attributes (constraints, relative rules, grid cells) go to the
                    // parent-specific layout params; LayoutParamsFactory ignores the ones its parent does not use.
                    if (name.startsWith("layout_")) {
                        lp()[name.removePrefix("layout_")] = v
                    } else if (marked?.dest == 'b' || (marked == null && text.contains("@{"))) {
                        (bindings ?: HashMap<String, String>().also { bindings = it })[name] = text
                    } else {
                        attributes[name] = v
                    }
            }
        }

        private fun lp(): HashMap<String, Any> = layoutParams ?: HashMap<String, Any>().also { layoutParams = it }

        private fun dimension(v: String): Any = if (v == "fill_parent") "match_parent" else v

        // Same typing as the JSON scanner: whole numbers are Int, decimals are
        // Float, so a layout compiles to the same tree whether it came from
        // XML or JSON (the old version left decimals as strings).
        /** A typed value is taken as written: a marker that does not fit its value is a problem, not a guess. */
        private fun coerce(
            type: Char,
            v: String,
            problems: MutableList<String>,
            lines: LineIndex,
            pos: Int,
        ): Any = when (type) {
            'i' ->
                v.toIntOrNull() ?: run {
                    problems += "line ${lines.lineOf(pos)}: '$v' is marked as an int but is not one"
                    v
                }
            'f' ->
                v.toFloatOrNull() ?: run {
                    problems += "line ${lines.lineOf(pos)}: '$v' is marked as a float but is not one"
                    v
                }
            'b' ->
                when (v) {
                    "true" -> true
                    "false" -> false
                    else -> {
                        problems += "line ${lines.lineOf(pos)}: '$v' is marked as a boolean but is not true or false"
                        v
                    }
                }
            else -> v
        }

        private fun typed(v: String): Any {
            if (v == "true") return true
            if (v == "false") return false
            val c = if (v.isEmpty()) ' ' else v[0]
            if (c.isDigit() || c == '-' || c == '.') {
                if (hasLeadingZero(v)) return v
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
