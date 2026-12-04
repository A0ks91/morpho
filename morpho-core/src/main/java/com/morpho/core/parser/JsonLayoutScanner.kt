package com.morpho.core.parser

import com.morpho.core.lifecycle.PersistenceMode

/**
 * Maximum node/value nesting any parser accepts. Deeper input fails with a clean
 * parse error instead of a StackOverflowError (review round 4 F1); real layouts
 * nest a few dozen levels at most.
 */
@com.morpho.annot.MorphoInternalApi public const val MAX_LAYOUT_DEPTH: Int = 200

/**
 * Hand-written single-pass scanner for the layout JSON document
 * `{version, data, root}`. It reads a String directly (no okio buffer, no token
 * objects) and builds the same [LayoutNode] tree as the Moshi path did.
 *
 * Numbers keep their type: whole numbers are Int (or Long when they do not fit),
 * everything else is Float, matching what the adapters read.
 */
@com.morpho.annot.MorphoInternalApi public class JsonLayoutScanner(
    private val s: String,
) {
    private var p = 0
    private val n = s.length
    private var depth = 0

    private fun enter() {
        if (depth >= MAX_LAYOUT_DEPTH) fail("Layout nesting too deep (max $MAX_LAYOUT_DEPTH)")
        depth++
    }

    public var dataBlock: MoshiStreamingParser.DataBlock? = null
        private set

    /** The document's top-level `"name"`, when it declares one: the layout's self-chosen update identity. */
    public var layoutName: String? = null
        private set

    public fun parseDocument(): LayoutNode {
        var root: LayoutNode? = null
        expect('{')
        if (!peekIs('}')) {
            do {
                when (readKey()) {
                    "version" -> skipValue()
                    "name" -> layoutName = readValue() as? String ?: fail("'name' must be a string")
                    "data" -> dataBlock = readDataBlock()
                    "root" -> root = readNode()
                    else -> skipValue()
                }
            } while (next(','))
        }
        expect('}')
        ws()
        if (p < n) fail("Unexpected trailing content after the layout document")
        val r = root ?: throw missing("root", "layout")
        return layoutName?.let { r.copy(name = it) } ?: r
    }

    private fun readDataBlock(): MoshiStreamingParser.DataBlock {
        var imports: List<String> = emptyList()
        var variables: Map<String, String> = emptyMap()
        expect('{')
        if (!peekIs('}')) {
            do {
                when (readKey()) {
                    "imports" -> {
                        val list = ArrayList<String>()
                        expect('[')
                        if (!peekIs(']')) {
                            do {
                                list.add(readString())
                            } while (next(','))
                        }
                        expect(']')
                        imports = list
                    }
                    "variables" -> variables = readStringMap()
                    else -> skipValue()
                }
            } while (next(','))
        }
        expect('}')
        return MoshiStreamingParser.DataBlock(imports, variables)
    }

    private fun readNode(): LayoutNode {
        enter()
        try {
            var type: String? = null
            var id: String? = null
            var persistence = PersistenceMode.TRANSIENT
            var attributes: Map<String, Any>? = null
            var layoutParams: Map<String, Any>? = null
            var children: ArrayList<LayoutNode>? = null
            var interaction: Map<String, ActionBinding>? = null
            var accessibility: AccessibilityMetadata? = null
            var focusable: Boolean? = null
            var touchMode: TouchMode? = null
            var bindings: Map<String, String>? = null

            expect('{')
            if (!peekIs('}')) {
                do {
                    when (readKey()) {
                        "type" -> type = readShared()
                        "id" -> id = readString()
                        "persistence" -> persistence = persistenceOf(readString())
                        "attributes" -> attributes = readMap()
                        "layoutParams" -> layoutParams = readMap()
                        "children" -> {
                            val list = ArrayList<LayoutNode>(8)
                            expect('[')
                            if (!peekIs(']')) {
                                do {
                                    list.add(readNode())
                                } while (next(','))
                            }
                            expect(']')
                            children = list
                        }
                        "interaction" -> interaction = readInteraction()
                        "accessibility" -> accessibility = readAccessibility()
                        "focusable" -> focusable = readBool()
                        "touchMode" -> touchMode = touchModeOf(readString())
                        "bindings" -> bindings = readStringMap()
                        else -> skipValue()
                    }
                } while (next(','))
            }
            expect('}')
            return LayoutNode(
                type = type ?: throw missing("type", "ViewNode"),
                id = id,
                persistence = persistence,
                attributes = attributes,
                layoutParams = layoutParams,
                children = children,
                interaction = interaction,
                accessibility = accessibility,
                focusable = focusable,
                touchMode = touchMode,
                bindings = bindings,
            )
        } finally {
            depth--
        }
    }

    private fun readStringMap(): Map<String, String> {
        val map = HashMap<String, String>()
        expect('{')
        if (!peekIs('}')) {
            do {
                val k = readKey()
                map[k] = readString()
            } while (next(','))
        }
        expect('}')
        return map
    }

    private fun readMap(): Map<String, Any> {
        enter()
        try {
            val map = HashMap<String, Any>()
            expect('{')
            if (!peekIs('}')) {
                do {
                    val k = readKey()
                    readValue()?.let { map[k] = it }
                } while (next(','))
            }
            expect('}')
            return map
        } finally {
            depth--
        }
    }

    private fun readValue(): Any? {
        ws()
        if (p >= n) fail("Unexpected end of input")
        return when (val c = s[p]) {
            '"' -> readString()
            '{' -> readMap()
            '[' -> {
                enter()
                try {
                    val list = ArrayList<Any?>()
                    p++
                    if (!peekIs(']')) {
                        do {
                            readValue()?.let { list.add(it) }
                        } while (next(','))
                    }
                    expect(']')
                    list
                } finally {
                    depth--
                }
            }
            't' -> {
                literal("true")
                true
            }
            'f' -> {
                literal("false")
                false
            }
            'n' -> {
                literal("null")
                null
            }
            else -> if (c == '-' || c in '0'..'9') readNumber() else fail("Unexpected character '$c'")
        }
    }

    private fun readNumber(): Any {
        val start = p
        var simple = true
        if (s[p] == '-') p++
        while (p < n) {
            val c = s[p]
            if (c in '0'..'9') {
                p++
            } else if (c == '.') {
                simple = false
                p++
            } else if (c == 'e' || c == 'E') {
                // Sign is only legal immediately after the exponent marker;
                // a '-' elsewhere ends the token instead of poisoning toDouble().
                simple = false
                p++
                if (p < n && (s[p] == '+' || s[p] == '-')) p++
            } else {
                break
            }
        }
        if (simple) {
            val len = p - start
            if (len <= 9) {
                var i = start
                val neg = s[i] == '-'
                if (neg) i++
                if (i == p) fail("Bad number")
                var v = 0
                while (i < p) {
                    v = v * 10 + (s[i] - '0')
                    i++
                }
                return if (neg) -v else v
            }
            val t = s.substring(start, p)
            t.toIntOrNull()?.let { return it }
            t.toLongOrNull()?.let { return it }
        }
        val d = s.substring(start, p).toDouble()
        val i = d.toInt()
        return if (d == i.toDouble() && !d.isInfinite()) i else d.toFloat()
    }

    private fun readInteraction(): Map<String, ActionBinding> {
        val map = HashMap<String, ActionBinding>(4)
        expect('{')
        if (!peekIs('}')) {
            do {
                val k = readKey()
                map[k] = readAction()
            } while (next(','))
        }
        expect('}')
        return map
    }

    private fun readAction(): ActionBinding {
        var action: String? = null
        var target: String? = null
        var debounce: Int? = null
        var prevent: Boolean? = null
        var window: Int? = null
        var validator: String? = null
        expect('{')
        if (!peekIs('}')) {
            do {
                when (readKey()) {
                    "action" -> action = readString()
                    "target" -> target = readString()
                    "debounceMs" -> debounce = (readValue() as? Number)?.toInt()
                    "preventDoubleTap" -> prevent = readBool()
                    "doubleTapWindowMs" -> window = (readValue() as? Number)?.toInt()
                    "validator" -> validator = readString()
                    else -> skipValue()
                }
            } while (next(','))
        }
        expect('}')
        return ActionBinding(
            action = action ?: throw missing("action", "ActionBinding"),
            target = target,
            debounceMs = debounce,
            preventDoubleTap = prevent,
            doubleTapWindowMs = window,
            validator = validator,
        )
    }

    private fun readAccessibility(): AccessibilityMetadata {
        var cd: String? = null
        var d: String? = null
        var u: String? = null
        var l: String? = null
        var r: String? = null
        var f: String? = null
        expect('{')
        if (!peekIs('}')) {
            do {
                when (readKey()) {
                    "contentDescription" -> cd = readString()
                    "nextFocusDown" -> d = readString()
                    "nextFocusUp" -> u = readString()
                    "nextFocusLeft" -> l = readString()
                    "nextFocusRight" -> r = readString()
                    "nextFocusForward" -> f = readString()
                    else -> skipValue()
                }
            } while (next(','))
        }
        expect('}')
        return AccessibilityMetadata(cd, d, u, l, r, f)
    }

    // ---- lexical helpers -------------------------------------------------

    private fun readBool(): Boolean {
        ws()
        return when (if (p < n) s[p] else ' ') {
            't' -> {
                literal("true")
                true
            }
            'f' -> {
                literal("false")
                false
            }
            else -> fail("Expected a boolean")
        }
    }

    private fun literal(word: String) {
        if (!s.startsWith(word, p)) fail("Expected $word")
        p += word.length
    }

    private fun readKey(): String {
        val k = readShared()
        expect(':')
        return k
    }

    // Keys and view types repeat on every node. A small direct-mapped table hands back the same String object
    // (no new allocation, and its hash code is already cached for the map puts and the key switch).
    private val shared = arrayOfNulls<String>(256)

    private fun readShared(): String {
        ws()
        if (p >= n || s[p] != '"') fail("Expected a string")
        val start = p + 1
        var q = start
        var h = 0
        while (q < n) {
            val c = s[q]
            if (c == '"') {
                val len = q - start
                val slot = (h xor (h ushr 8)) and 255
                val hit = shared[slot]
                p = q + 1
                if (hit != null && hit.length == len && s.regionMatches(start, hit, 0, len)) return hit
                val r = s.substring(start, q)
                shared[slot] = r
                return r
            }
            if (c == '\\') return readString()
            h = 31 * h + c.code
            q++
        }
        return readString()
    }

    private fun readString(): String {
        ws()
        if (p >= n || s[p] != '"') fail("Expected a string")
        p++
        val start = p
        while (p < n) {
            val c = s[p]
            if (c == '"') {
                val r = s.substring(start, p)
                p++
                return r
            }
            if (c == '\\') return readEscaped(start)
            p++
        }
        fail("Unterminated string")
    }

    private fun readEscaped(start: Int): String {
        val sb = StringBuilder(p - start + 16).append(s, start, p)
        while (p < n) {
            val c = s[p++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (p >= n) fail("Unterminated string")
                    when (val e = s[p++]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            if (p + 4 > n) fail("Bad unicode escape")
                            sb.append(s.substring(p, p + 4).toInt(16).toChar())
                            p += 4
                        }
                        '"', '\\', '/' -> sb.append(e)
                        else -> fail("Bad escape")
                    }
                }
                else -> sb.append(c)
            }
        }
        fail("Unterminated string")
    }

    private fun skipValue() {
        ws()
        if (p >= n) fail("Unexpected end of input")
        when (s[p]) {
            '"' -> readString()
            '{' -> {
                enter()
                try {
                    p++
                    if (!peekIs('}')) {
                        do {
                            readKey()
                            skipValue()
                        } while (next(','))
                    }
                    expect('}')
                } finally {
                    depth--
                }
            }
            '[' -> {
                enter()
                try {
                    p++
                    if (!peekIs(']')) {
                        do {
                            skipValue()
                        } while (next(','))
                    }
                    expect(']')
                } finally {
                    depth--
                }
            }
            else -> readValue()
        }
    }

    private fun ws() {
        while (p < n) {
            val c = s[p]
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                p++
            } else if (c == '/' && p + 1 < n && s[p + 1] == '/') {
                while (p < n && s[p] != '\n') p++
            } else if (c == '/' && p + 1 < n && s[p + 1] == '*') {
                val end = s.indexOf("*/", p + 2)
                p = if (end < 0) n else end + 2
            } else {
                break
            }
        }
    }

    private fun peekIs(c: Char): Boolean {
        ws()
        return p < n && s[p] == c
    }

    private fun next(c: Char): Boolean {
        ws()
        if (p < n && s[p] == c) {
            p++
            if (c == ',') {
                // A trailing comma before } or ] is a common slip: accept it and end the list.
                ws()
                if (p < n && (s[p] == '}' || s[p] == ']')) return false
            }
            return true
        }
        return false
    }

    private fun expect(c: Char) {
        ws()
        if (p >= n || s[p] != c) fail("Expected '$c'")
        p++
    }

    /**
     * Enum by name, with a clean parse error for anything else. valueOf threw an IllegalArgumentException, so a
     * layout with a misspelled persistence or touchMode crashed with an untyped exception instead of a parse error.
     */
    private fun persistenceOf(raw: String): PersistenceMode {
        val name = raw.uppercase()
        for (v in PersistenceMode.values()) if (v.name == name) return v
        fail("Unknown persistence '$raw'")
    }

    private fun touchModeOf(raw: String): TouchMode {
        val name = raw.uppercase()
        for (v in TouchMode.values()) if (v.name == name) return v
        fail("Unknown touchMode '$raw'")
    }

    private fun fail(msg: String): Nothing =
        throw com.morpho.core.error.MorphoParseException(
            com.morpho.core.error.MorphoException.Code.PARSE_SYNTAX,
            msg,
            null,
            com.morpho.core.error.ErrorContext(source = "JSON layout", offset = p.toLong()),
        )

    private fun missing(
        field: String,
        owner: String,
    ): com.morpho.core.error.MorphoParseException =
        com.morpho.core.error.MorphoParseException(
            com.morpho.core.error.MorphoException.Code.PARSE_MISSING_FIELD,
            "$owner is missing '$field'",
            null,
            com.morpho.core.error.ErrorContext(source = "JSON layout", offset = p.toLong(), expected = "'$field'", actual = "absent"),
        )
}
