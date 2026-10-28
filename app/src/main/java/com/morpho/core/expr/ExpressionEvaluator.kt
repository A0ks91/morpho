package com.morpho.core.expr

import android.util.SparseArray
import java.util.ArrayDeque
import java.util.HashMap
import java.util.concurrent.ConcurrentHashMap

object ExpressionEvaluator {
    private val varCache = SparseArray<Any?>()
    private val exprCache = ConcurrentHashMap<String, CompiledExpression>(32, 0.75f, 4)
    private val numberStack = ArrayDeque<Double>(16)
    private const val MAX_CACHE_SIZE = 100

    fun evaluate(expression: String, context: SparseArray<Any?>): Any? {
        return getCompiled(expression).evalInline(context)
    }

    private fun getCompiled(expression: String): CompiledExpression {
        return exprCache[expression] ?: synchronized(this) {
            exprCache[expression] ?: ExpressionLexer.tokenize(expression).also {
                if (exprCache.size > MAX_CACHE_SIZE) {
                    val firstKey = exprCache.keys.firstOrNull()
                    if (firstKey != null) exprCache.remove(firstKey)
                }
                exprCache[expression] = it
            }
        }
    }

    fun setVariable(name: String, value: Any?) {
        varCache.put(name.hashCode(), value)
    }

    fun getVariable(name: String): Any? = varCache.get(name.hashCode())

    fun clear() = varCache.clear()
    
    fun clearCache() {
        exprCache.clear()
        numberStack.clear()
    }
}

data class CompiledExpression(
    val tokens: Array<Token>,
    val type: ExprType
) {
    private val cachedHash = tokens.contentHashCode()
    
    fun evalInline(context: SparseArray<Any?>): Any? {
        numberStack.clear()
        var i = 0
        val n = tokens.size
        
        while (i < n) {
            val token = tokens[i]
            when (token.type) {
                TokenType.NUMBER -> numberStack.addLast(token.doubleValue)
                TokenType.IDENT -> (context.get(token.intHash) as? Number)?.let { numberStack.addLast(it.toDouble()) }
                TokenType.PLUS -> {
                    val b = numberStack.removeLastOrNull() ?: 0.0
                    val a = numberStack.removeLastOrNull() ?: 0.0
                    numberStack.addLast(a + b)
                }
                TokenType.MINUS -> {
                    val b = numberStack.removeLastOrNull() ?: 0.0
                    val a = numberStack.removeLastOrNull() ?: 0.0
                    numberStack.addLast(a - b)
                }
                TokenType.MULT -> {
                    val b = numberStack.removeLastOrNull() ?: 1.0
                    val a = numberStack.removeLastOrNull() ?: 1.0
                    numberStack.addLast(a * b)
                }
                TokenType.DIV -> {
                    val b = numberStack.removeLastOrNull() ?: 1.0
                    val a = numberStack.removeLastOrNull() ?: 1.0
                    numberStack.addLast(a / b)
                }
                else -> {}
            }
            i++
        }
        
        return numberStack.lastOrNull()
    }
}

enum class TokenType {
    NUMBER, STRING, IDENT, PLUS, MINUS, MULT, DIV, MOD,
    LPAREN, RPAREN, LBRACE, RBRACE, DOT,
    EQ, NEQ, GT, LT, GTE, LTE, AND, OR, 
    VAR_REF, EXPR_REF, EOF
}

data class Token(
    val type: TokenType,
    val value: Any? = null
) {
    @JvmField val intHash: Int = (value?.hashCode() ?: 0)
    @JvmField val doubleValue: Double = (value as? Number)?.toDouble() ?: 0.0
}

enum class ExprType {
    ARITHMETIC, COMPARISON, LOGICAL, PROPERTY, VARIABLE
}

object ExpressionLexer {
    fun tokenize(expr: String): CompiledExpression {
        val tokens = ArrayList<Token>(expr.length / 2)
        val chars = expr.toCharArray() // Single allocation instead of many substring calls
        var i = 0
        val n = chars.size

        while (i < n) {
            val c = chars[i]

            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    var j = i
                    while (j < n && (chars[j].isDigit() || chars[j] == '.')) j++
                    // Parse double directly from char array without substring allocation
                    val num = parseDouble(chars, i, j)
                    tokens.add(Token(TokenType.NUMBER, num))
                    i = j
                }
                c == '"' -> {
                    var j = i + 1
                    while (j < n && chars[j] != '"') j++
                    // String allocation is necessary here for the token value
                    tokens.add(Token(TokenType.STRING, String(chars, i + 1, j - i - 1)))
                    i = j + 1
                }
                c == '+' -> { tokens.add(Token(TokenType.PLUS)); i++ }
                c == '-' -> { tokens.add(Token(TokenType.MINUS)); i++ }
                c == '*' -> { tokens.add(Token(TokenType.MULT)); i++ }
                c == '/' -> { tokens.add(Token(TokenType.DIV)); i++ }
                c == '%' -> { tokens.add(Token(TokenType.MOD)); i++ }
                c == '(' -> { tokens.add(Token(TokenType.LPAREN)); i++ }
                c == ')' -> { tokens.add(Token(TokenType.RPAREN)); i++ }
                c == '{' -> { tokens.add(Token(TokenType.LBRACE)); i++ }
                c == '}' -> { tokens.add(Token(TokenType.RBRACE)); i++ }
                c == '.' -> { tokens.add(Token(TokenType.DOT)); i++ }
                c == '=' && i + 1 < n && chars[i + 1] == '=' -> { tokens.add(Token(TokenType.EQ)); i += 2 }
                c == '!' && i + 1 < n && chars[i + 1] == '=' -> { tokens.add(Token(TokenType.NEQ)); i += 2 }
                c == '>' && i + 1 < n && chars[i + 1] == '=' -> { tokens.add(Token(TokenType.GTE)); i += 2 }
                c == '<' && i + 1 < n && chars[i + 1] == '=' -> { tokens.add(Token(TokenType.LTE)); i += 2 }
                c == '>' -> { tokens.add(Token(TokenType.GT)); i++ }
                c == '<' -> { tokens.add(Token(TokenType.LT)); i++ }
                c.isLetter() || c == '_' -> {
                    var j = i
                    while (j < n && (chars[j].isLetterOrDigit() || chars[j] == '_')) j++
                    // Create string only once for identifier lookup
                    val name = String(chars, i, j - i)
                    when (name) {
                        "and" -> tokens.add(Token(TokenType.AND))
                        "or" -> tokens.add(Token(TokenType.OR))
                        "true" -> tokens.add(Token(TokenType.NUMBER, 1.0))
                        "false" -> tokens.add(Token(TokenType.NUMBER, 0.0))
                        else -> tokens.add(Token(TokenType.IDENT, name))
                    }
                    i = j
                }
                else -> i++
            }
        }

        tokens.add(Token(TokenType.EOF))
        return CompiledExpression(tokens.toTypedArray(), detectExpressionType(tokens))
    }

    /**
     * Parses a double from a char array range without creating substring.
     * Handles integers and decimals.
     */
    private fun parseDouble(chars: CharArray, start: Int, endExclusive: Int): Double {
        var result = 0L
        var divisor = 1L
        var decimalPoint = false
        var i = start

        while (i < endExclusive) {
            val c = chars[i]
            if (c == '.') {
                decimalPoint = true
            } else if (c.isDigit()) {
                val digit = c - '0'
                if (decimalPoint) {
                    divisor *= 10
                }
                result = result * 10 + digit.toLong()
            }
            i++
        }

        return if (decimalPoint) result.toDouble() / divisor else result.toDouble()
    }

    private fun detectExpressionType(tokens: List<Token>): ExprType {
        for (token in tokens) {
            when (token.type) {
                TokenType.VAR_REF, TokenType.EXPR_REF -> return ExprType.PROPERTY
                TokenType.IDENT -> return ExprType.VARIABLE
                TokenType.GT, TokenType.LT, TokenType.EQ -> return ExprType.COMPARISON
                TokenType.AND, TokenType.OR -> return ExprType.LOGICAL
                else -> {}
            }
        }
        return ExprType.ARITHMETIC
    }
}

private val numberStack = ArrayDeque<Double>(16)
private fun <T> ArrayDeque<T>.removeLastOrNull(): T? = if (isEmpty()) null else removeLast()