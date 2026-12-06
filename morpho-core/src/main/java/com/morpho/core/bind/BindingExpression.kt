package com.morpho.core.bind

import com.morpho.core.render.Attr
import java.util.LinkedHashMap

@com.morpho.annot.MorphoInternalApi public interface Bindable {
    public fun get(propId: Int): Any?

    public fun set(
        propId: Int,
        value: Any?,
    )
}

/** A [Bindable] that tells its observers when any property changes. */
@com.morpho.annot.MorphoInternalApi public interface ObservableBindable : Bindable {
    /** Registers [listener]; returns a function that removes it. */
    public fun addObserver(listener: () -> Unit): () -> Unit
}

public data class BindingDeclaration(
    val attrId: Int,
    val expression: IntArray,
    val isTwoWay: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as BindingDeclaration

        if (attrId != other.attrId) return false
        if (isTwoWay != other.isTwoWay) return false
        if (!expression.contentEquals(other.expression)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = attrId
        result = 31 * result + isTwoWay.hashCode()
        result = 31 * result + expression.contentHashCode()
        return result
    }
}

private const val OP_EQ = 1
private const val OP_NEQ = 2
private const val OP_GT = 3
private const val OP_LT = 4
private const val OP_GTE = 5
private const val OP_LTE = 6
private const val OP_ADD = 10
private const val OP_SUB = 11
private const val OP_MUL = 12
private const val OP_DIV = 13
private const val OP_AND = 20
private const val OP_OR = 21
private const val OP_NEG = 30
private const val OP_NOT = 31
private const val OP_TERNARY = 40
private const val VAL_NUM = 100
private const val VAL_STR = 101
private const val VAL_TRUE = 102
private const val VAL_FALSE = 103
private const val VAL_NULL = 104
private const val VAL_INT = 105
private const val VAL_PROP = 110

/** [count, id1..idN]: property path (user.address.city); resolves each segment through maps/getters/fields. */
private const val VAL_PATH = 111
private const val VAL_METHOD = 120
private const val MAX_NESTING = 32

@com.morpho.annot.MorphoInternalApi public object ExpressionParser {
    /**
     * Id for a name in a binding path. A name that is also an attribute keeps the attribute id, so a
     * bound attribute and its binding agree. Anything else is a variable of the app's own state
     * (`@{user.name}`), which is not an attribute at all, so it gets an id from this parser's own
     * table, below the attribute bands and never written into them.
     */
    public fun idFor(name: String): Int {
        val attribute = Attr.fromString(name)
        if (attribute != 0) return attribute
        varIds[name]?.let { return it }
        synchronized(varIds) {
            varIds[name]?.let { return it }
            val id = varIds.size + VAR_ID_BASE
            varIds[name] = id
            varNames[id] = name
            return id
        }
    }

    /** The name a binding id stands for, attribute or variable, or null when neither knows it. */
    public fun nameFor(id: Int): String? = Attr.nameFor(id) ?: varNames[id]

    /** Binding variables by name and back; private to this parser and separate from the attribute ids. */
    private val varIds = HashMap<String, Int>(64)
    private val varNames = HashMap<Int, String>(64)

    /** Above every attribute band, so a binding variable id can never be mistaken for one. */
    private const val VAR_ID_BASE = 1 shl 24

    // Pre-compiled patterns - Regex is compiled lazily on first use
    private val exprPattern = Regex("""@\{(.+?)\}""")
    private val twoWayPattern = Regex("""@=\{(.+?)\}""")
    private val cache =
        object : LinkedHashMap<String, IntArray>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, IntArray>): Boolean = size > 256
        }

    /**
     * True for one-way (@{...}) and two-way (@={...}) expressions. Both patterns start with '@', so a value
     * without one skips the regex engine: this runs on every string attribute of every node.
     */
    public fun hasExpression(value: String): Boolean =
        value.indexOf('@') >= 0 && (exprPattern.containsMatchIn(value) || twoWayPattern.containsMatchIn(value))

    public fun hasTwoWayExpression(value: String): Boolean = value.indexOf('@') >= 0 && twoWayPattern.containsMatchIn(value)

    public fun isTwoWay(value: String): Boolean = value.startsWith("@={")

    public fun stripTwoWay(value: String): String = if (isTwoWay(value)) "@{" + value.substring(3) else value

    public fun extractExpressions(value: String): List<IntArray> {
        concatenation(value)?.let { return listOf(it) }
        return exprPattern
            .findAll(value)
            .map {
                getOrParse(it.groupValues[1])
            }.toList()
    }

    /**
     * Text that mixes literals with expressions ("Hi @{name}", "@{a} of @{b}") becomes one concatenation program,
     * so the literal parts are kept. A value that is exactly one `@{...}` returns null and keeps its plain form,
     * so its type is preserved (a number stays a number).
     */
    public fun concatenation(value: String): IntArray? {
        val matches = exprPattern.findAll(value).toList()
        if (matches.isEmpty()) return null
        if (matches.size == 1 && matches[0].range.first == 0 && matches[0].range.last == value.length - 1) return null
        val sb = StringBuilder()
        var last = 0

        fun lit(t: String) {
            if (t.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append(" + ")
                sb.append('\'').append(t.replace("\\", "\\\\").replace("'", "\\'")).append('\'')
            }
        }
        if (matches[0].range.first != 0) { // starts with a literal, so + concatenates
        } else {
            sb.append("'' + ")
        }
        for (m in matches) {
            lit(value.substring(last, m.range.first))
            if (sb.isNotEmpty() && !sb.endsWith("+ ")) sb.append(" + ")
            sb.append('(').append(m.groupValues[1]).append(')')
            last = m.range.last + 1
        }
        lit(value.substring(last))
        return try {
            getOrParse(sb.toString())
        } catch (e: Exception) {
            null
        }
    }

    public fun extractDeclarations(value: String): List<Pair<IntArray, Boolean>> {
        val oneWay =
            concatenation(value)?.let { sequenceOf(it to false) } ?: exprPattern.findAll(value).map {
                getOrParse(it.groupValues[1]) to false
            }
        val twoWay =
            twoWayPattern.findAll(value).map {
                getOrParse(it.groupValues[1]) to true
            }
        return (oneWay + twoWay).toList()
    }

    public fun extractPropertyId(expr: IntArray): Int {
        if (expr.size >= 2 && expr[0] == VAL_PROP) return expr[1]
        return -1
    }

    public fun getOrParse(source: String): IntArray {
        synchronized(cache) {
            cache[source]?.let { return it }
        }
        val result = parse(source)
        synchronized(cache) {
            cache[source] = result
        }
        return result
    }

    public fun parse(source: String): IntArray {
        val trimmed = source.trim()
        val methodIdx = trimmed.indexOf("::")
        if (methodIdx > 0 && methodIdx < trimmed.length - 2) {
            // Full review #9: `foo::bar` used to compile to VAL_METHOD, which evaluated to an
            // opaque hash - never an invocation, never an error. There is no documented use of
            // method references in value bindings, so reject them clearly instead. The VAL_METHOD
            // opcode and its evaluator stay so older compiled layouts keep loading.
            throw com.morpho.core.error.MorphoException(
                com.morpho.core.error.MorphoException.Code.BIND,
                "Method references ('::') are not supported in binding expressions",
                null,
                com.morpho.core.error.ErrorContext(source = trimmed, expected = "a value expression", actual = "a '::' method reference", hint = "Use an action binding to call code, and a value expression only for values."),
            )
        }
        val out = ExprOutput()
        compile(SourceCursor(trimmed), out)
        return out.toArray()
    }

    /**
     * Evaluates a compiled expression on a typed stack. Values keep their real
     * types (Int, Float, Boolean, String, null) from the scope to the result.
     * Returns the number of values left on the stack above [sp].
     */
    public fun evaluate(
        expr: IntArray,
        start: Int,
        len: Int,
        scope: Bindable,
        stack: Array<Any?>,
        sp: Int = 0,
    ): Int {
        val end = start + len
        var p = start
        var s = sp
        while (p < end) {
            when (val op = expr[p]) {
                VAL_NUM -> {
                    stack[s++] = bitsToFloat(expr[++p])
                    p++
                }
                VAL_INT -> {
                    stack[s++] = expr[++p]
                    p++
                }
                VAL_STR -> {
                    stack[s++] = ExpressionStrings.get(expr[++p])
                    p++
                }
                VAL_TRUE -> {
                    stack[s++] = true
                    p++
                }
                VAL_FALSE -> {
                    stack[s++] = false
                    p++
                }
                VAL_NULL -> {
                    stack[s++] = null
                    p++
                }
                VAL_PROP -> {
                    val propId = expr[++p]
                    p++
                    stack[s++] = scope.get(propId)
                }
                VAL_PATH -> {
                    val count = expr[++p]
                    p++
                    var v = scope.get(expr[p])
                    p++
                    for (i in 1 until count) {
                        v = readMember(v, expr[p])
                        p++
                    }
                    stack[s++] = v
                }
                VAL_METHOD -> {
                    val count = expr[++p]
                    p++
                    var obj = scope.get(expr[p])
                    p++
                    for (i in 1 until count) {
                        obj = readMember(obj, expr[p])
                        p++
                    }
                    val methodId = expr[p]
                    p++
                    val method = nameFor(methodId) ?: ""
                    stack[s++] = hashTarget(obj, method)
                }
                OP_NEG -> {
                    stack[s - 1] = arith(0, stack[s - 1], OP_NEG)
                    p++
                }
                OP_NOT -> {
                    stack[s - 1] = !truthy(stack[s - 1])
                    p++
                }
                OP_ADD, OP_SUB, OP_MUL, OP_DIV -> {
                    s--
                    stack[s - 1] = arith(stack[s - 1], stack[s], op)
                    p++
                }
                OP_EQ -> {
                    s--
                    stack[s - 1] = valuesEqual(stack[s - 1], stack[s])
                    p++
                }
                OP_NEQ -> {
                    s--
                    stack[s - 1] = !valuesEqual(stack[s - 1], stack[s])
                    p++
                }
                OP_GT, OP_LT, OP_GTE, OP_LTE -> {
                    s--
                    stack[s - 1] = compare(stack[s - 1], stack[s], op)
                    p++
                }
                OP_AND -> {
                    s--
                    stack[s - 1] = truthy(stack[s - 1]) && truthy(stack[s])
                    p++
                }
                OP_OR -> {
                    s--
                    stack[s - 1] = truthy(stack[s - 1]) || truthy(stack[s])
                    p++
                }
                OP_TERNARY -> {
                    s -= 2
                    stack[s - 1] = if (truthy(stack[s - 1])) stack[s] else stack[s + 1]
                    p++
                }
                else -> p++
            }
        }
        return s - sp
    }

    /** Evaluates [expr] and returns its single result value, or null. */
    public fun evaluateValue(
        expr: IntArray,
        scope: Bindable,
    ): Any? {
        val stack = arrayOfNulls<Any?>(64)
        val n = evaluate(expr, 0, expr.size, scope, stack, 0)
        return if (n > 0) stack[n - 1] else null
    }

    public fun truthy(v: Any?): Boolean =
        when (v) {
            null -> false
            is Boolean -> v
            is Number -> v.toDouble() != 0.0
            is CharSequence -> v.isNotEmpty()
            else -> true
        }

    private fun isIntegral(v: Any?) = v is Int || v is Short || v is Byte || v is Long

    private fun arith(
        a: Any?,
        b: Any?,
        op: Int,
    ): Any? {
        if (op == OP_ADD && (a is CharSequence || b is CharSequence)) return "${a ?: ""}${b ?: ""}"
        val x = (a as? Number) ?: 0
        val y = (b as? Number) ?: 0
        if (op == OP_NEG) return if (isIntegral(y)) -y.toInt() else -y.toFloat()
        if (isIntegral(x) && isIntegral(y)) {
            val i = x.toInt()
            val j = y.toInt()
            return when (op) {
                OP_ADD -> i + j
                OP_SUB -> i - j
                OP_MUL -> i * j
                else -> if (j != 0) i / j else 0
            }
        }
        val f = x.toFloat()
        val g = y.toFloat()
        return when (op) {
            OP_ADD -> f + g
            OP_SUB -> f - g
            OP_MUL -> f * g
            else -> if (g != 0f) f / g else 0f
        }
    }

    private fun valuesEqual(
        a: Any?,
        b: Any?,
    ): Boolean = if (a is Number && b is Number) a.toDouble() == b.toDouble() else a == b

    private fun compare(
        a: Any?,
        b: Any?,
        op: Int,
    ): Boolean {
        val c =
            when {
                a is Number && b is Number -> a.toDouble().compareTo(b.toDouble())
                a is CharSequence && b is CharSequence -> a.toString().compareTo(b.toString())
                else -> return false
            }
        return when (op) {
            OP_GT -> c > 0
            OP_LT -> c < 0
            OP_GTE -> c >= 0
            else -> c <= 0
        }
    }

    private fun compile(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        compileTernary(cur, out)
    }

    private fun compileTernary(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        compileOr(cur, out)
        cur.skipWs()
        if (cur.match("?")) {
            cur.advance()
            compileTernary(cur, out)
            cur.skipWs()
            if (cur.match(":")) {
                cur.advance()
                compileTernary(cur, out)
                out.write(OP_TERNARY)
            }
        }
    }

    private fun compileOr(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        compileAnd(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.match("||") && !cur.matchKeyword("or")) break
            cur.advance(if (cur.match("||")) 2 else 2)
            compileAnd(cur, out)
            out.write(OP_OR)
        }
    }

    private fun compileAnd(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        compileComparison(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.match("&&") && !cur.matchKeyword("and")) break
            cur.advance(if (cur.match("&&")) 2 else 3)
            compileComparison(cur, out)
            out.write(OP_AND)
        }
    }

    private fun compileComparison(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        compileAddSub(cur, out)
        cur.skipWs()
        if (cur.hasMore) {
            val op =
                when {
                    cur.match("==") -> {
                        cur.advance(2)
                        OP_EQ
                    }
                    cur.match("!=") -> {
                        cur.advance(2)
                        OP_NEQ
                    }
                    cur.match(">=") -> {
                        cur.advance(2)
                        OP_GTE
                    }
                    cur.match("<=") -> {
                        cur.advance(2)
                        OP_LTE
                    }
                    cur.match(">") -> {
                        cur.advance()
                        OP_GT
                    }
                    cur.match("<") -> {
                        cur.advance()
                        OP_LT
                    }
                    else -> -1
                }
            if (op > 0) {
                compileAddSub(cur, out)
                out.write(op)
            }
        }
    }

    private fun compileAddSub(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        compileMulDiv(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.hasMore) break
            val op =
                when {
                    cur.match("+") -> {
                        cur.advance()
                        OP_ADD
                    }
                    cur.match("-") -> {
                        cur.advance()
                        OP_SUB
                    }
                    else -> -1
                }
            if (op < 0) break
            compileMulDiv(cur, out)
            out.write(op)
        }
    }

    private fun compileMulDiv(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        compileUnary(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.hasMore) break
            val op =
                when {
                    cur.match("*") -> {
                        cur.advance()
                        OP_MUL
                    }
                    cur.match("/") -> {
                        cur.advance()
                        OP_DIV
                    }
                    else -> -1
                }
            if (op < 0) break
            compileUnary(cur, out)
            out.write(op)
        }
    }

    private fun compileUnary(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        cur.skipWs()
        when {
            cur.match("-") -> {
                cur.advance()
                compilePrimary(cur, out)
                out.write(OP_NEG)
            }
            cur.match("!") -> {
                cur.advance()
                compilePrimary(cur, out)
                out.write(OP_NOT)
            }
            cur.matchKeyword("not") -> {
                cur.advance(3)
                compilePrimary(cur, out)
                out.write(OP_NOT)
            }
            else -> compilePrimary(cur, out)
        }
    }

    private fun compilePrimary(
        cur: SourceCursor,
        out: ExprOutput,
    ) {
        cur.skipWs()
        if (!cur.hasMore) return
        val c = cur.peek()
        when {
            c == '(' -> {
                // Layouts come from a server: unbounded nesting would overflow the compiler stack
                // (and the 64-slot evaluation stack), so it is rejected.
                if (++out.depth > MAX_NESTING) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.BIND_LIMIT, "Binding expression is nested too deeply", null, com.morpho.core.error.ErrorContext(source = "binding expression", expected = "at most $MAX_NESTING levels", actual = "${out.depth} levels"))
                cur.advance()
                compile(cur, out)
                cur.skipWs()
                if (cur.match(")")) cur.advance()
                out.depth--
            }
            c == '\'' || c == '"' -> {
                cur.advance()
                val sb = StringBuilder()
                while (cur.hasMore && cur.peek() != c) {
                    if (cur.peek() == '\\' && cur.peek(1) != '\u0000') {
                        cur.advance()
                        sb.append(
                            when (cur.peek()) {
                                'n' -> '\n'
                                't' -> '\t'
                                'r' -> '\r'
                                else -> cur.peek()
                            },
                        )
                        cur.advance()
                    } else {
                        sb.append(cur.peek())
                        cur.advance()
                    }
                }
                if (cur.match(c.toString())) cur.advance()
                out.write(VAL_STR)
                out.write(ExpressionStrings.intern(sb.toString()))
            }
            c.isDigit() || (c == '.' && cur.peek(1).isDigit()) -> {
                val start = cur.pos
                if (c == '.') cur.advance()
                while (cur.hasMore && (cur.peek().isDigit() || cur.peek() == '.' || cur.peek() == 'e' || cur.peek() == 'E')) cur.advance()
                val numStr = cur.source.substring(start, cur.pos)
                val asInt = if (numStr.any { it == '.' || it == 'e' || it == 'E' }) null else numStr.toIntOrNull()
                if (asInt != null) {
                    out.write(VAL_INT)
                    out.write(asInt)
                } else {
                    out.write(VAL_NUM)
                    out.write(floatToBits(numStr.toFloatOrNull() ?: 0f))
                }
            }
            c.isLetter() || c == '_' -> {
                val start = cur.pos
                while (cur.hasMore && (cur.peek().isLetterOrDigit() || cur.peek() == '_')) cur.advance()
                when (val word = cur.source.substring(start, cur.pos)) {
                    "true" -> out.write(VAL_TRUE)
                    "false" -> out.write(VAL_FALSE)
                    "null" -> out.write(VAL_NULL)
                    "and", "or", "not" -> {
                        // these keywords are handled by operator precedence methods
                        // rewind and let compileUnary/etc handle them
                        cur.pos = start
                        // but we should never get here since compileOr/compileAnd/compileUnary check first
                    }
                    else -> {
                        val segments = ArrayList<Int>(2)
                        segments.add(idFor(word))
                        while (true) {
                            cur.skipWs()
                            if (!cur.match(".")) break
                            cur.advance()
                            cur.skipWs()
                            val s2 = cur.pos
                            while (cur.hasMore && (cur.peek().isLetterOrDigit() || cur.peek() == '_')) cur.advance()
                            if (cur.pos > s2) segments.add(idFor(cur.source.substring(s2, cur.pos)))
                        }
                        if (segments.size == 1) {
                            out.write(VAL_PROP)
                            out.write(segments[0])
                        } else {
                            out.write(VAL_PATH)
                            out.write(segments.size)
                            for (id in segments) out.write(id)
                        }
                    }
                }
            }
            else -> cur.advance()
        }
    }

    private fun floatToBits(v: Float): Int = java.lang.Float.floatToRawIntBits(v)

    private fun bitsToFloat(v: Int): Float = java.lang.Float.intBitsToFloat(v)

    private fun hashTarget(
        obj: Any?,
        method: String,
    ): Int = (obj.hashCode() * 31 + method.hashCode())

    /**
     * Reads one path segment: a map key, a getter (`getX`/`isX`), or a field.
     * Lookups are cached per (class, name); a miss is cached too, so unknown
     * members cost one reflection attempt ever.
     */
    private val memberCache = java.util.concurrent.ConcurrentHashMap<String, (Any) -> Any?>()

    private fun readMember(
        obj: Any?,
        nameId: Int,
    ): Any? {
        if (obj == null) return null
        val name = nameFor(nameId) ?: return null
        if (obj is Map<*, *>) return obj[name]
        val key = obj.javaClass.name + '#' + name
        val accessor = memberCache.getOrPut(key) { findAccessor(obj.javaClass, name) ?: NULL_ACCESSOR }
        return if (accessor === NULL_ACCESSOR) null else accessor(obj)
    }

    private val NULL_ACCESSOR: (Any) -> Any? = { null }

    /**
     * Only property-style reads: a public getter (`getX`/`isX`) or a public field. A method that merely shares the
     * name is not called (it could have side effects), and private state is never reached by reflection.
     * Java record components (accessor named exactly like the property) are allowed.
     */
    private fun findAccessor(
        cls: Class<*>,
        name: String,
    ): ((Any) -> Any?)? {
        val suffix = name.replaceFirstChar { it.uppercase() }
        val isRecord = cls.superclass?.name == "java.lang.Record"
        for (m in cls.methods) {
            if (m.parameterCount != 0 || m.returnType == Void.TYPE) continue
            if (m.name == "get$suffix" || m.name == "is$suffix" || (isRecord && m.name == name)) {
                return { target -> runCatching { m.invoke(target) }.getOrNull() }
            }
        }
        val field = runCatching { cls.getField(name) }.getOrNull() ?: return null
        return { target -> runCatching { field.get(target) }.getOrNull() }
    }

    private class SourceCursor(
        val source: String,
    ) {
        var pos = 0
        val hasMore: Boolean get() = pos < source.length

        fun peek(): Char = source.getOrElse(pos) { '\u0000' }

        fun peek(offset: Int): Char = source.getOrElse(pos + offset) { '\u0000' }

        fun advance() {
            pos++
        }

        fun advance(n: Int) {
            pos += n
        }

        fun match(s: String): Boolean = source.regionMatches(pos, s, 0, s.length)

        fun matchKeyword(word: String): Boolean {
            if (!source.regionMatches(pos, word, 0, word.length)) return false
            val next = source.getOrElse(pos + word.length) { ' ' }
            return !next.isLetterOrDigit() && next != '_'
        }

        fun skipWs() {
            while (pos < source.length && source[pos].isWhitespace()) pos++
        }
    }

    private class ExprOutput {
        var buf = IntArray(64)
        var size = 0
        var depth = 0

        fun write(v: Int) {
            if (size >= buf.size) buf = buf.copyOf(buf.size * 2)
            buf[size++] = v
        }

        fun writeAt(
            index: Int,
            v: Int,
        ) {
            buf[index] = v
        }

        fun toArray(): IntArray = buf.copyOf(size)
    }
}

/** String literals used in expressions. The program holds an index, never an attribute id. */
@com.morpho.annot.MorphoInternalApi public object ExpressionStrings {
    /** Hard cap so a hostile/buggy layout stream cannot grow this table without bound. */
    private const val MAX_ENTRIES = 4096

    private val EMPTY = emptyArray<String>()
    private val list = ArrayList<String>()
    private val index = HashMap<String, Int>()

    /**
     * A published copy of [list]. Reading a literal happens on every evaluation, so it must not take the lock that
     * interning takes; interning is rare (once per distinct literal) and copies the table when it does.
     */
    @Volatile
    private var snapshot: Array<String> = EMPTY

    @Synchronized
    public fun intern(value: String): Int =
        index.getOrPut(value) {
            if (list.size >= MAX_ENTRIES) {
                throw com.morpho.core.error.MorphoException(
                    com.morpho.core.error.MorphoException.Code.BIND_LIMIT,
                    "Expression string table is full ($MAX_ENTRIES unique strings); too many distinct expression literals",
                )
            }
            list.add(value)
            snapshot = list.toTypedArray()
            list.size - 1
        }

    public fun get(id: Int): String {
        val table = snapshot
        return if (id >= 0 && id < table.size) table[id] else ""
    }

    @Synchronized
    @com.morpho.annot.MorphoInternalApi public fun resetForTests() {
        list.clear()
        index.clear()
        snapshot = EMPTY
    }

}
