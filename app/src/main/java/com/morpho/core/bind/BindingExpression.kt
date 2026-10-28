package com.morpho.core.bind

import com.morpho.core.render.Attr
import java.util.LinkedHashMap

interface Bindable {
    fun get(propId: Int): Any?
    fun set(propId: Int, value: Any?)
}

data class BindingDeclaration(
    val attrId: Int,
    val expression: IntArray,
    val isTwoWay: Boolean = false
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
private const val VAL_PROP = 110
private const val VAL_METHOD = 120

object ExpressionParser {
    // Pre-compiled patterns - Regex is compiled lazily on first use
    private val exprPattern = Regex("""@\{(.+?)\}""")
    private val twoWayPattern = Regex("""@=\{(.+?)\}""")
    private val cache = object : LinkedHashMap<String, IntArray>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, IntArray>): Boolean {
            return size > 256
        }
    }

    fun hasExpression(value: String): Boolean = exprPattern.containsMatchIn(value)

    fun hasTwoWayExpression(value: String): Boolean = twoWayPattern.containsMatchIn(value)

    fun isTwoWay(value: String): Boolean = value.startsWith("@={")

    fun stripTwoWay(value: String): String {
        return if (isTwoWay(value)) "@{" + value.substring(3) else value
    }

    fun extractExpressions(value: String): List<IntArray> {
        return exprPattern.findAll(value).map {
            getOrParse(it.groupValues[1])
        }.toList()
    }

    fun extractDeclarations(value: String): List<Pair<IntArray, Boolean>> {
        val oneWay = exprPattern.findAll(value).map {
            getOrParse(it.groupValues[1]) to false
        }
        val twoWay = twoWayPattern.findAll(value).map {
            getOrParse(it.groupValues[1]) to true
        }
        return (oneWay + twoWay).toList()
    }

    fun extractPropertyId(expr: IntArray): Int {
        if (expr.size >= 2 && expr[0] == VAL_PROP) return expr[1]
        return -1
    }

    fun getOrParse(source: String): IntArray {
        synchronized(cache) {
            cache[source]?.let { return it }
        }
        val result = parse(source)
        synchronized(cache) {
            cache[source] = result
        }
        return result
    }

    fun parse(source: String): IntArray {
        val trimmed = source.trim()
        val methodIdx = trimmed.indexOf("::")
        if (methodIdx > 0 && methodIdx < trimmed.length - 2) {
            val path = trimmed.substring(0, methodIdx)
            val method = trimmed.substring(methodIdx + 2).trim()
            val ids = mutableListOf<Int>()
            var p = 0
            val s = path.trim()
            while (p < s.length) {
                val start = p
                while (p < s.length && s[p] != '.') p++
                if (p > start) ids.add(Attr.fromString(s.substring(start, p)))
                if (p < s.length && s[p] == '.') p++
            }
            return intArrayOf(VAL_METHOD, ids.size) + ids + Attr.fromString(method)
        }
        val out = ExprOutput()
        compile(SourceCursor(trimmed), out)
        return out.toArray()
    }

    fun evaluate(expr: IntArray, start: Int, len: Int, scope: Bindable, stack: IntArray, sp: Int = 0): Int {
        val end = start + len
        var p = start
        var s = sp
        while (p < end) {
            val op = expr[p]
            when (op) {
                VAL_NUM -> { stack[s++] = expr[++p]; p++ }
                VAL_STR -> { stack[s++] = expr[++p]; p++ }
                VAL_TRUE -> { stack[s++] = 1; p++ }
                VAL_FALSE -> { stack[s++] = 0; p++ }
                VAL_NULL -> { stack[s++] = 0; p++ }
                VAL_PROP -> {
                    val propId = expr[++p]; p++
                    val v = scope.get(propId)
                    stack[s++] = when (v) {
                        is Boolean -> if (v) 1 else 0
                        is Number -> floatToBits(v.toFloat())
                        is String -> Attr.fromString(v)
                        else -> 0
                    }
                }
                VAL_METHOD -> {
                    val count = expr[++p]; p++
                    val objId = expr[p]; p += count
                    val methodId = expr[p]; p++
                    val method = Attr.nameFor(methodId) ?: ""
                    val targets = scope.get(objId)
                    stack[s++] = hashTarget(targets, method)
                }
                OP_NEG -> { stack[s - 1] = floatToBits(-bitsToFloat(stack[s - 1])); p++ }
                OP_NOT -> { stack[s - 1] = if (stack[s - 1] == 0) 1 else 0; p++ }
                OP_ADD -> { s--; stack[s - 1] = floatToBits(bitsToFloat(stack[s - 1]) + bitsToFloat(stack[s])); p++ }
                OP_SUB -> { s--; stack[s - 1] = floatToBits(bitsToFloat(stack[s - 1]) - bitsToFloat(stack[s])); p++ }
                OP_MUL -> { s--; stack[s - 1] = floatToBits(bitsToFloat(stack[s - 1]) * bitsToFloat(stack[s])); p++ }
                OP_DIV -> { 
                    s--
                    val b = bitsToFloat(stack[s])
                    stack[s - 1] = floatToBits(if (b != 0f) bitsToFloat(stack[s - 1]) / b else 0f)
                    p++ 
                }
                OP_EQ -> { s--; stack[s - 1] = if (stack[s - 1] == stack[s]) 1 else 0; p++ }
                OP_NEQ -> { s--; stack[s - 1] = if (stack[s - 1] != stack[s]) 1 else 0; p++ }
                OP_GT -> { s--; stack[s - 1] = if (bitsToFloat(stack[s - 1]) > bitsToFloat(stack[s])) 1 else 0; p++ }
                OP_LT -> { s--; stack[s - 1] = if (bitsToFloat(stack[s - 1]) < bitsToFloat(stack[s])) 1 else 0; p++ }
                OP_GTE -> { s--; stack[s - 1] = if (bitsToFloat(stack[s - 1]) >= bitsToFloat(stack[s])) 1 else 0; p++ }
                OP_LTE -> { s--; stack[s - 1] = if (bitsToFloat(stack[s - 1]) <= bitsToFloat(stack[s])) 1 else 0; p++ }
                OP_AND -> { s--; stack[s - 1] = if (stack[s - 1] != 0 && stack[s] != 0) 1 else 0; p++ }
                OP_OR -> { s--; stack[s - 1] = if (stack[s - 1] != 0 || stack[s] != 0) 1 else 0; p++ }
                OP_TERNARY -> {
                    val falseVal = expr[++p]; val trueVal = expr[++p]; p++
                    stack[s++] = if (stack[--s] != 0) trueVal else falseVal
                }
                else -> p++
            }
        }
        return s - sp
    }

    fun evaluate(expr: IntArray, scope: Bindable, stack: IntArray, sp: Int = 0): Int {
        return evaluate(expr, 0, expr.size, scope, stack, sp)
    }

    private fun compile(cur: SourceCursor, out: ExprOutput) {
        compileTernary(cur, out)
    }

    private fun compileTernary(cur: SourceCursor, out: ExprOutput) {
        val cp1 = out.size
        compileOr(cur, out)
        cur.skipWs()
        if (cur.match("?")) {
            cur.advance()
            val falseMarker = out.size
            out.write(0)
            compileTernary(cur, out)
            val trueMarker = out.size
            out.write(0)
            cur.skipWs()
            if (cur.match(":")) {
                cur.advance()
                compileTernary(cur, out)
                out.writeAt(falseMarker, out.size)
                out.write(OP_TERNARY)
                out.writeAt(trueMarker, out.size)
                return
            }
        }
    }

    private fun compileOr(cur: SourceCursor, out: ExprOutput) {
        compileAnd(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.match("||") && !cur.matchKeyword("or")) break
            cur.advance(if (cur.match("||")) 2 else 2)
            compileAnd(cur, out)
            out.write(OP_OR)
        }
    }

    private fun compileAnd(cur: SourceCursor, out: ExprOutput) {
        compileComparison(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.match("&&") && !cur.matchKeyword("and")) break
            cur.advance(if (cur.match("&&")) 2 else 3)
            compileComparison(cur, out)
            out.write(OP_AND)
        }
    }

    private fun compileComparison(cur: SourceCursor, out: ExprOutput) {
        compileAddSub(cur, out)
        cur.skipWs()
        if (cur.hasMore) {
            val op = when {
                cur.match("==") -> { cur.advance(2); OP_EQ }
                cur.match("!=") -> { cur.advance(2); OP_NEQ }
                cur.match(">=") -> { cur.advance(2); OP_GTE }
                cur.match("<=") -> { cur.advance(2); OP_LTE }
                cur.match(">") -> { cur.advance(); OP_GT }
                cur.match("<") -> { cur.advance(); OP_LT }
                else -> -1
            }
            if (op > 0) {
                compileAddSub(cur, out)
                out.write(op)
            }
        }
    }

    private fun compileAddSub(cur: SourceCursor, out: ExprOutput) {
        compileMulDiv(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.hasMore) break
            val op = when {
                cur.match("+") -> { cur.advance(); OP_ADD }
                cur.match("-") -> { cur.advance(); OP_SUB }
                else -> -1
            }
            if (op < 0) break
            compileMulDiv(cur, out)
            out.write(op)
        }
    }

    private fun compileMulDiv(cur: SourceCursor, out: ExprOutput) {
        compileUnary(cur, out)
        while (true) {
            cur.skipWs()
            if (!cur.hasMore) break
            val op = when {
                cur.match("*") -> { cur.advance(); OP_MUL }
                cur.match("/") -> { cur.advance(); OP_DIV }
                else -> -1
            }
            if (op < 0) break
            compileUnary(cur, out)
            out.write(op)
        }
    }

    private fun compileUnary(cur: SourceCursor, out: ExprOutput) {
        cur.skipWs()
        when {
            cur.match("-") -> { cur.advance(); compilePrimary(cur, out); out.write(OP_NEG) }
            cur.match("!") -> { cur.advance(); compilePrimary(cur, out); out.write(OP_NOT) }
            cur.matchKeyword("not") -> { cur.advance(3); compilePrimary(cur, out); out.write(OP_NOT) }
            else -> compilePrimary(cur, out)
        }
    }

    private fun compilePrimary(cur: SourceCursor, out: ExprOutput) {
        cur.skipWs()
        if (!cur.hasMore) return
        val c = cur.peek()
        when {
            c == '(' -> {
                cur.advance()
                compile(cur, out)
                cur.skipWs()
                if (cur.match(")")) cur.advance()
            }
            c == '\'' || c == '"' -> {
                cur.advance()
                val sb = StringBuilder()
                while (cur.hasMore && cur.peek() != c) {
                    if (cur.peek() == '\\' && cur.peek(1) != '\u0000') {
                        cur.advance()
                        sb.append(when (cur.peek()) { 'n' -> '\n'; 't' -> '\t'; 'r' -> '\r'; else -> cur.peek() })
                        cur.advance()
                    } else { sb.append(cur.peek()); cur.advance() }
                }
                if (cur.match(c.toString())) cur.advance()
                out.write(VAL_STR)
                out.write(Attr.fromString(sb.toString()))
            }
            c.isDigit() || (c == '.' && cur.peek(1).isDigit()) -> {
                val start = cur.pos
                if (c == '.') cur.advance()
                while (cur.hasMore && (cur.peek().isDigit() || cur.peek() == '.' || cur.peek() == 'e' || cur.peek() == 'E')) cur.advance()
                val numStr = cur.source.substring(start, cur.pos)
                out.write(VAL_NUM)
                out.write(floatToBits(numStr.toFloatOrNull() ?: 0f))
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
                        out.write(VAL_PROP)
                        var propId = Attr.fromString(word)
                        while (true) {
                            cur.skipWs()
                            if (!cur.match(".")) break
                            cur.advance()
                            cur.skipWs()
                            val s2 = cur.pos
                            while (cur.hasMore && (cur.peek().isLetterOrDigit() || cur.peek() == '_')) cur.advance()
                            if (cur.pos > s2) propId = Attr.fromString(cur.source.substring(s2, cur.pos))
                        }
                        out.write(propId)
                    }
                }
            }
            else -> cur.advance()
        }
    }

    private fun floatToBits(v: Float): Int = java.lang.Float.floatToRawIntBits(v)
    private fun bitsToFloat(v: Int): Float = java.lang.Float.intBitsToFloat(v)
    private fun hashTarget(obj: Any?, method: String): Int = (obj.hashCode() * 31 + method.hashCode())

    private class SourceCursor(val source: String) {
        var pos = 0
        val hasMore: Boolean get() = pos < source.length
        fun peek(): Char = source.getOrElse(pos) { '\u0000' }
        fun peek(offset: Int): Char = source.getOrElse(pos + offset) { '\u0000' }
        fun advance() { pos++ }
        fun advance(n: Int) { pos += n }
        fun match(s: String): Boolean = source.regionMatches(pos, s, 0, s.length)
        fun matchKeyword(word: String): Boolean {
            if (!source.regionMatches(pos, word, 0, word.length)) return false
            val next = source.getOrElse(pos + word.length) { ' ' }
            return !next.isLetterOrDigit() && next != '_'
        }
        fun skipWs() { while (pos < source.length && source[pos].isWhitespace()) pos++ }
    }

    private class ExprOutput {
        var buf = IntArray(64)
        var size = 0
        fun write(v: Int) {
            if (size >= buf.size) buf = buf.copyOf(buf.size * 2)
            buf[size++] = v
        }
        fun writeAt(index: Int, v: Int) { buf[index] = v }
        fun toArray(): IntArray = buf.copyOf(size)
    }
}
