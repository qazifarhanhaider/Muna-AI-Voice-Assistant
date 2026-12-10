package com.example.tools

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object MathEvaluator {

    fun evaluate(rawExpression: String): Result<Double> {
        val cleaned = rawExpression
            .trim()
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Expression cannot be empty."))
        }
        if (cleaned.length > 160) {
            return Result.failure(IllegalArgumentException("Expression is too long."))
        }

        return try {
            val parser = Parser(cleaned)
            val value = parser.parseExpression()
            parser.skipWhitespace()
            if (!parser.isAtEnd()) {
                return Result.failure(
                    IllegalArgumentException("Unexpected character '${parser.peek()}' at position ${parser.pos}.")
                )
            }
            if (value.isNaN() || value.isInfinite()) {
                return Result.failure(ArithmeticException("Calculation resulted in an undefined or infinite value."))
            }
            Result.success(value)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private class Parser(private val input: String) {
        var pos = 0

        fun isAtEnd(): Boolean = pos >= input.length
        fun peek(): Char = input[pos]

        fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) {
                pos++
            }
        }

        private fun eat(ch: Char): Boolean {
            skipWhitespace()
            if (pos < input.length && input[pos] == ch) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+') -> x += parseTerm()
                    eat('-') -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                when {
                    eat('*') -> x *= parsePower()
                    eat('/') -> {
                        val divisor = parsePower()
                        if (divisor == 0.0) throw ArithmeticException("Division by zero.")
                        x /= divisor
                    }
                    eat('%') -> {
                        val divisor = parsePower()
                        if (divisor == 0.0) throw ArithmeticException("Modulo by zero.")
                        x %= divisor
                    }
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (eat('^')) {
                val exp = parsePower()
                base.pow(exp)
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            return when {
                eat('+') -> parseUnary()
                eat('-') -> -parseUnary()
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            if (eat('(')) {
                val v = parseExpression()
                if (!eat(')')) {
                    throw IllegalArgumentException("Missing closing parenthesis.")
                }
                return v
            }

            if (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                val start = pos
                var seenDot = false
                while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                    if (input[pos] == '.') {
                        if (seenDot) throw IllegalArgumentException("Invalid number format.")
                        seenDot = true
                    }
                    pos++
                }
                val numStr = input.substring(start, pos)
                return numStr.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid number '$numStr'.")
            }

            if (pos < input.length && input[pos].isLetter()) {
                val start = pos
                while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '_')) {
                    pos++
                }
                val ident = input.substring(start, pos).lowercase()
                if (ident == "pi") return PI
                if (ident == "e") return kotlin.math.E

                if (!eat('(')) {
                    throw IllegalArgumentException("Unknown identifier '$ident'.")
                }
                val arg = parseExpression()
                if (!eat(')')) {
                    throw IllegalArgumentException("Missing ')' after $ident argument.")
                }
                return when (ident) {
                    "sqrt" -> {
                        if (arg < 0) throw ArithmeticException("Square root of a negative number.")
                        sqrt(arg)
                    }
                    "abs" -> abs(arg)
                    "sin" -> sin(Math.toRadians(arg))
                    "cos" -> cos(Math.toRadians(arg))
                    "tan" -> tan(Math.toRadians(arg))
                    "log", "log10" -> {
                        if (arg <= 0) throw ArithmeticException("Logarithm of non-positive number.")
                        log10(arg)
                    }
                    "ln" -> {
                        if (arg <= 0) throw ArithmeticException("Natural log of non-positive number.")
                        ln(arg)
                    }
                    else -> throw IllegalArgumentException("Unsupported function '$ident'.")
                }
            }

            throw IllegalArgumentException("Invalid syntax near position $pos.")
        }
    }
}
