package com.smartcalc.ai.engine

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.*

/**
 * Pure-Kotlin offline scientific math expression parser and evaluator.
 * Supports:
 * - Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩) and Extended Arabic-Indic digits (۰۱۲۳۴۵۶۷۸۹)
 * - Operators: +, -, *, /, ^, % (percentage or postfix), ! (factorial)
 * - Grouping: (), []
 * - Constants: pi, π, e
 * - Functions: sin, cos, tan, asin, acos, atan, sqrt, √, abs, log (base 10), ln, exp, floor, ceil, round
 * - Degree mode toggle for trigonometric functions
 * - Step-by-step evaluation trace for educational explanations
 */
object MathEngine {

    private val arabicDigits = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9'
    )

    fun normalizeDigitsAndSymbols(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in arabicDigits -> sb.append(arabicDigits[ch])
                '×', '∙', '·', '∗' -> sb.append('*')
                '÷', '⁄' -> sb.append('/')
                '−', '–', '—' -> sb.append('-')
                '٫' -> sb.append('.')
                '٬' -> { /* Arabic thousands separator ignored */ }
                '٪' -> sb.append('%')
                '[' , '{' -> sb.append('(')
                ']' , '}' -> sb.append(')')
                '²' -> sb.append("^2")
                '³' -> sb.append("^3")
                '√' -> sb.append("sqrt")
                'π' -> sb.append("pi")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace(Regex(",(?=\\d{3}(\\D|$))"), "")
            .replace(" ", " ")
            .trim()
    }

    /** Clean common OCR mistakes from camera-captured printed math text. */
    fun cleanOcrText(raw: String): String {
        var text = normalizeDigitsAndSymbols(raw)
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        // Replace multiplication 'x' between operand-like tokens (including l/I/O confusions)
        text = text.replace(Regex("(?<=[\\dlI|oO])\\s*[xX]\\s*(?=[\\dlI|oO(])"), " * ")
        // Fix common visual confusions inside numeric tokens (e.g. "lO" -> "10", "l5" -> "15", "2O" -> "20")
        text = text.replace(Regex("\\b[0-9lI|oO]+\\b")) { m ->
            val token = m.value
            val looksNumeric = token.any { it.isDigit() } ||
                (token.length >= 2 && token.all { it in "lI|oO" })
            if (looksNumeric) {
                token.replace('o', '0').replace('O', '0')
                    .replace('l', '1').replace('I', '1').replace('|', '1')
            } else {
                token
            }
        }
        // Handle single-char 'O' used as zero next to operators/equals (e.g. "= O")
        text = text.replace(Regex("(?<=^|[+\\-*/=( ])[oO](?=$|[+\\-*/=.) ])"), "0")
        text = text.replace(":", "/")
        text = text.replace("—", "-")
        text = text.replace("–", "-")
        text = text.replace("= =", "=")
        text = text.replace(Regex("\\s+"), " ").trim()
        return text
    }

    fun formatNumber(value: Double, maxDecimals: Int = 8): String {
        if (value.isNaN()) return "غير معرّف"
        if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        if (abs(normalized) >= 1e12 || (abs(normalized) > 0 && abs(normalized) < 1e-7)) {
            val sci = DecimalFormat("0.######E0", DecimalFormatSymbols(Locale.US))
            return sci.format(normalized)
        }
        val rounded = BigDecimal.valueOf(normalized)
            .setScale(maxDecimals, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val plain = rounded.toPlainString()
        val parts = plain.split(".")
        val intPart = parts[0]
        val formattedInt = addThousandsSeparators(intPart)
        return if (parts.size == 2 && parts[1].isNotEmpty()) {
            "$formattedInt.${parts[1]}"
        } else {
            formattedInt
        }
    }

    fun formatPlain(value: Double, maxDecimals: Int = 8): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        return BigDecimal.valueOf(normalized)
            .setScale(maxDecimals, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    private fun addThousandsSeparators(intStr: String): String {
        val negative = intStr.startsWith("-")
        val digits = if (negative) intStr.substring(1) else intStr
        if (digits.length <= 3) return intStr
        val sb = StringBuilder()
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            sb.append(digits[i])
            count++
            if (count % 3 == 0 && i != 0) sb.append(',')
        }
        if (negative) sb.append('-')
        return sb.reverse().toString()
    }

    fun evaluate(expression: String, useDegrees: Boolean = true): Result<Double> {
        val result = evaluateWithSteps(expression, useDegrees)
        return result.map { it.first }
    }

    fun evaluateWithSteps(
        expression: String,
        useDegrees: Boolean = true
    ): Result<Pair<Double, List<SolutionStep>>> {
        return runCatching {
            val cleaned = prepareImplicitMultiplication(normalizeDigitsAndSymbols(expression))
                .replace(Regex("\\s+"), "")
            require(cleaned.isNotEmpty()) { "العبارة فارغة" }
            val steps = mutableListOf<SolutionStep>()
            val parser = Parser(cleaned, useDegrees, steps)
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) {
                throw IllegalArgumentException("رمز غير متوقع: '${parser.peek()}'")
            }
            if (value.isNaN()) {
                throw IllegalArgumentException("الناتج غير معرّف رياضياً")
            }
            if (value.isInfinite()) {
                throw IllegalArgumentException("القيمة لا نهائية (ربما قسمة على صفر)")
            }
            value to steps
        }
    }

    private fun prepareImplicitMultiplication(raw: String): String {
        val s = raw.replace(Regex("\\s+"), "")
        if (s.isEmpty()) return s
        val out = StringBuilder()
        for (i in s.indices) {
            val curr = s[i]
            if (i > 0) {
                val prev = s[i - 1]
                val prevIsVal = prev.isDigit() || prev == ')' || prev == '%' || prev == '!'
                val currIsOpenOrAlpha = curr == '(' || (curr.isLetter() && !prev.isLetter())
                if (prevIsVal && currIsOpenOrAlpha) {
                    out.append('*')
                } else if (prev == ')' && curr.isDigit()) {
                    out.append('*')
                }
            }
            out.append(curr)
        }
        // Fix accidental multiplication inside scientific notation like 1e-5
        return out.toString()
            .replace(Regex("(\\d)\\*e([+-]?\\d)"), "$1e$2")
    }

    private class Parser(
        private val input: String,
        private val useDegrees: Boolean,
        private val steps: MutableList<SolutionStep>
    ) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= input.length
        fun peek(): Char = input[pos]

        private fun consume(): Char = input[pos++]

        private fun match(expected: Char): Boolean {
            if (!isAtEnd() && input[pos] == expected) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var left = parseTerm()
            while (!isAtEnd()) {
                when {
                    match('+') -> {
                        val right = parseTerm()
                        val res = left + right
                        steps.add(
                            SolutionStep(
                                title = "عملية جمع",
                                expression = "${formatPlain(left)} + ${formatPlain(right)} = ${formatPlain(res)}",
                                explanation = "نجمع العددين."
                            )
                        )
                        left = res
                    }
                    match('-') -> {
                        val right = parseTerm()
                        val res = left - right
                        steps.add(
                            SolutionStep(
                                title = "عملية طرح",
                                expression = "${formatPlain(left)} - ${formatPlain(right)} = ${formatPlain(res)}",
                                explanation = "نطرح القيمة الثانية من الأولى."
                            )
                        )
                        left = res
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (!isAtEnd()) {
                when {
                    match('*') -> {
                        val right = parsePower()
                        val res = left * right
                        steps.add(
                            SolutionStep(
                                title = "عملية ضرب",
                                expression = "${formatPlain(left)} × ${formatPlain(right)} = ${formatPlain(res)}",
                                explanation = "للضرب أولوية أعلى من الجمع والطرح."
                            )
                        )
                        left = res
                    }
                    match('/') -> {
                        val right = parsePower()
                        if (abs(right) < 1e-15) {
                            throw ArithmeticException("لا يمكن القسمة على صفر")
                        }
                        val res = left / right
                        steps.add(
                            SolutionStep(
                                title = "عملية قسمة",
                                expression = "${formatPlain(left)} ÷ ${formatPlain(right)} = ${formatPlain(res)}",
                                explanation = "للقسمة أولوية أعلى من الجمع والطرح."
                            )
                        )
                        left = res
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (match('^')) {
                val exp = parsePower() // right-associative
                val res = base.pow(exp)
                steps.add(
                    SolutionStep(
                        title = "حساب الأس",
                        expression = "${formatPlain(base)}^${formatPlain(exp)} = ${formatPlain(res)}",
                        explanation = "للأسس أولوية قبل الضرب والقسمة والجمع."
                    )
                )
                res
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            if (match('+')) return parseUnary()
            if (match('-')) return -parseUnary()
            return parsePostfix()
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (!isAtEnd()) {
                when {
                    match('%') -> {
                        val res = value / 100.0
                        steps.add(
                            SolutionStep(
                                title = "تحويل نسبة مئوية",
                                expression = "${formatPlain(value)}% = ${formatPlain(res)}",
                                explanation = "النسبة المئوية تساوي القسمة على 100."
                            )
                        )
                        value = res
                    }
                    match('!') -> {
                        val res = factorial(value)
                        steps.add(
                            SolutionStep(
                                title = "حساب المضروب",
                                expression = "${formatPlain(value)}! = ${formatPlain(res)}",
                                explanation = "المضروب هو حاصل ضرب الأعداد الصحيحة الموجبة حتى العدد."
                            )
                        )
                        value = res
                    }
                    else -> break
                }
            }
            return value
        }

        private fun parsePrimary(): Double {
            if (isAtEnd()) throw IllegalArgumentException("العبارة غير مكتملة")

            if (match('(')) {
                val valInside = parseExpression()
                if (!match(')')) {
                    throw IllegalArgumentException("قوس غير مغلق ')'")
                }
                return valInside
            }

            if (peek().isDigit() || peek() == '.') {
                return parseNumber()
            }

            if (peek().isLetter()) {
                val name = parseIdentifier().lowercase(Locale.ROOT)
                return when (name) {
                    "pi" -> Math.PI
                    "e" -> Math.E
                    "sin", "cos", "tan", "asin", "acos", "atan",
                    "sqrt", "abs", "log", "ln", "exp", "floor", "ceil", "round" -> {
                        val arg = if (match('(')) {
                            val inner = parseExpression()
                            if (!match(')')) throw IllegalArgumentException("قوس غير مغلق بعد $name")
                            inner
                        } else {
                            parseUnary()
                        }
                        val res = applyFunction(name, arg)
                        steps.add(
                            SolutionStep(
                                title = "حساب الدالة $name",
                                expression = "$name(${formatPlain(arg)}) = ${formatPlain(res)}",
                                explanation = functionExplanation(name)
                            )
                        )
                        res
                    }
                    else -> throw IllegalArgumentException("دالة أو رمز غير معروف: $name")
                }
            }

            throw IllegalArgumentException("رمز غير صالح: '${peek()}'")
        }

        private fun parseNumber(): Double {
            val start = pos
            var dotSeen = false
            while (!isAtEnd() && (peek().isDigit() || peek() == '.')) {
                if (peek() == '.') {
                    if (dotSeen) throw IllegalArgumentException("فاصلة عشرية مكررة")
                    dotSeen = true
                }
                consume()
            }
            return input.substring(start, pos).toDouble()
        }

        private fun parseIdentifier(): String {
            val start = pos
            while (!isAtEnd() && peek().isLetter()) {
                consume()
            }
            return input.substring(start, pos)
        }

        private fun applyFunction(name: String, x: Double): Double {
            val rad = if (useDegrees) Math.toRadians(x) else x
            return when (name) {
                "sin" -> sin(rad)
                "cos" -> cos(rad)
                "tan" -> {
                    val c = cos(rad)
                    if (abs(c) < 1e-12) throw ArithmeticException("ظل الزاوية غير معرّف عند $x")
                    tan(rad)
                }
                "asin" -> {
                    if (x < -1.0 || x > 1.0) throw IllegalArgumentException("مجال asin بين -1 و 1")
                    val r = asin(x)
                    if (useDegrees) Math.toDegrees(r) else r
                }
                "acos" -> {
                    if (x < -1.0 || x > 1.0) throw IllegalArgumentException("مجال acos بين -1 و 1")
                    val r = acos(x)
                    if (useDegrees) Math.toDegrees(r) else r
                }
                "atan" -> {
                    val r = atan(x)
                    if (useDegrees) Math.toDegrees(r) else r
                }
                "sqrt" -> {
                    if (x < 0) throw IllegalArgumentException("لا يوجد جذر تربيعي حقيقي لعدد سالب")
                    sqrt(x)
                }
                "abs" -> abs(x)
                "log" -> {
                    if (x <= 0) throw IllegalArgumentException("اللوغاريتم للأعداد الموجبة فقط")
                    log10(x)
                }
                "ln" -> {
                    if (x <= 0) throw IllegalArgumentException("اللوغاريتم الطبيعي للأعداد الموجبة فقط")
                    ln(x)
                }
                "exp" -> exp(x)
                "floor" -> floor(x)
                "ceil" -> ceil(x)
                "round" -> round(x)
                else -> error("Unsupported function: $name")
            }
        }

        private fun functionExplanation(name: String): String = when (name) {
            "sqrt" -> "نحسب الجذر التربيعي للعدد."
            "sin" -> if (useDegrees) "نحسب جيب الزاوية بالدرجات." else "نحسب جيب الزاوية بالراديان."
            "cos" -> if (useDegrees) "نحسب جيب تمام الزاوية بالدرجات." else "نحسب جيب تمام الزاوية بالراديان."
            "tan" -> if (useDegrees) "نحسب ظل الزاوية بالدرجات." else "نحسب ظل الزاوية بالراديان."
            "log" -> "اللوغاريتم العشري (للأساس 10)."
            "ln" -> "اللوغاريتم الطبيعي (للأساس e)."
            "abs" -> "القيمة المطلقة تزيل الإشارة السالبة."
            else -> "نطبق الدالة الرياضية على القيمة."
        }

        private fun factorial(x: Double): Double {
            if (x < 0 || abs(x - round(x)) > 1e-9) {
                throw IllegalArgumentException("المضروب للأعداد الصحيحة غير السالبة فقط")
            }
            val n = round(x).toInt()
            if (n > 170) throw IllegalArgumentException("العدد كبير جداً لحساب المضروب")
            var acc = 1.0
            for (i in 2..n) acc *= i
            return acc
        }
    }
}
