package com.smartcalc.ai.engine

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Offline algebraic equation solver for linear (ax + b = 0) and quadratic (ax² + bx + c = 0)
 * equations with full Arabic step-by-step explanations. Supports Arabic variable 'س'.
 */
object EquationSolver {

    private val variableRegex = Regex("[xXyYس]")

    fun looksLikeEquation(input: String): Boolean {
        val norm = MathEngine.normalizeDigitsAndSymbols(input)
        return norm.contains("=") && variableRegex.containsMatchIn(norm)
    }

    fun solve(rawEquation: String): AiSolution {
        val normalized = MathEngine.normalizeDigitsAndSymbols(rawEquation)
            .replace("س", "x")
            .replace("ص", "x")
            .replace("X", "x")
            .replace("Y", "x")
            .replace("y", "x")
            .replace(" ", "")

        val parts = normalized.split("=")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            return AiSolution(
                query = rawEquation,
                category = HistoryCategory.EQUATION,
                title = "صيغة معادلة غير صالحة",
                result = "تعذّر الحل",
                summary = "يرجى كتابة معادلة تحتوي على علامة = ومتغير مثل: 2x + 5 = 15 أو x^2 - 5x + 6 = 0",
                isSuccess = false
            )
        }

        val leftPoly = parsePolynomial(parts[0])
            ?: return AiSolution(
                query = rawEquation,
                category = HistoryCategory.EQUATION,
                title = "معادلة غير مدعومة حالياً",
                result = "تعذّر التحليل",
                summary = "يدعم المحرك المحلي المعادلات الخطية والتربيعية مثل: 3x - 6 = 9 أو x^2 - 4 = 0",
                isSuccess = false
            )

        val rightPoly = parsePolynomial(parts[1])
            ?: return AiSolution(
                query = rawEquation,
                category = HistoryCategory.EQUATION,
                title = "معادلة غير مدعومة حالياً",
                result = "تعذّر التحليل",
                summary = "يدعم المحرك المحلي المعادلات الخطية والتربيعية فقط في الطرفين.",
                isSuccess = false
            )

        // Move everything to left side: a*x^2 + b*x + c = 0
        val a = leftPoly[2] - rightPoly[2]
        val b = leftPoly[1] - rightPoly[1]
        val c = leftPoly[0] - rightPoly[0]

        val steps = mutableListOf<SolutionStep>()
        steps.add(
            SolutionStep(
                title = "توحيد المعادلة",
                expression = formatStandardForm(a, b, c),
                explanation = "ننقل جميع الحدود إلى الطرف الأيسر ونساوي بالصفر."
            )
        )

        return if (abs(a) < 1e-12) {
            solveLinear(rawEquation, b, c, steps)
        } else {
            solveQuadratic(rawEquation, a, b, c, steps)
        }
    }

    private fun solveLinear(
        raw: String,
        b: Double,
        c: Double,
        steps: MutableList<SolutionStep>
    ): AiSolution {
        if (abs(b) < 1e-12) {
            return if (abs(c) < 1e-12) {
                AiSolution(
                    query = raw,
                    category = HistoryCategory.EQUATION,
                    title = "معادلة متطابقة",
                    result = "عدد لا نهائي من الحلول",
                    steps = steps,
                    summary = "الطرفان متساويان دائماً لكل قيم x."
                )
            } else {
                AiSolution(
                    query = raw,
                    category = HistoryCategory.EQUATION,
                    title = "لا يوجد حل",
                    result = "لا يوجد حل",
                    steps = steps,
                    summary = "المعادلة متناقضة ولا تتحقق لأي قيمة للمتغير."
                )
            }
        }

        val rhs = -c
        steps.add(
            SolutionStep(
                title = "عزل حد المتغير",
                expression = "${MathEngine.formatPlain(b)}x = ${MathEngine.formatPlain(rhs)}",
                explanation = "ننقل الحد الثابت إلى الطرف الآخر مع عكس الإشارة."
            )
        )

        val x = rhs / b
        steps.add(
            SolutionStep(
                title = "القسمة على معامل x",
                expression = "x = ${MathEngine.formatPlain(rhs)} ÷ ${MathEngine.formatPlain(b)} = ${MathEngine.formatPlain(x)}",
                explanation = "نقسم الطرفين على معامل المتغير لإيجاد قيمة x."
            )
        )

        return AiSolution(
            query = raw,
            category = HistoryCategory.EQUATION,
            title = "حل معادلة خطية",
            result = "x = ${MathEngine.formatNumber(x)}",
            resultFormula = "x = ${MathEngine.formatPlain(x)}",
            steps = steps,
            summary = "تم إيجاد حل وحيد للمعادلة من الدرجة الأولى."
        )
    }

    private fun solveQuadratic(
        raw: String,
        a: Double,
        b: Double,
        c: Double,
        steps: MutableList<SolutionStep>
    ): AiSolution {
        steps.add(
            SolutionStep(
                title = "تحديد المعاملات",
                expression = "a = ${MathEngine.formatPlain(a)},  b = ${MathEngine.formatPlain(b)},  c = ${MathEngine.formatPlain(c)}",
                explanation = "نطابق المعادلة مع الصيغة القياسية ax² + bx + c = 0."
            )
        )

        val delta = b * b - 4.0 * a * c
        steps.add(
            SolutionStep(
                title = "حساب المميّز (Δ)",
                expression = "Δ = (${MathEngine.formatPlain(b)})² - 4(${MathEngine.formatPlain(a)})(${MathEngine.formatPlain(c)}) = ${MathEngine.formatPlain(delta)}",
                explanation = "نستخدم المميّز Δ = b² - 4ac لتحديد عدد ونوع الجذور."
            )
        )

        return when {
            delta > 1e-12 -> {
                val sqrtD = sqrt(delta)
                val x1 = (-b + sqrtD) / (2.0 * a)
                val x2 = (-b - sqrtD) / (2.0 * a)
                steps.add(
                    SolutionStep(
                        title = "تطبيق القانون العام",
                        expression = "x = (-b ± √Δ) / (2a) = (${MathEngine.formatPlain(-b)} ± ${MathEngine.formatPlain(sqrtD)}) / ${MathEngine.formatPlain(2 * a)}",
                        explanation = "بما أن المميّز موجب، يوجد حلّان حقيقيان مختلفان."
                    )
                )
                steps.add(
                    SolutionStep(
                        title = "الحل الأول والثاني",
                        expression = "x₁ = ${MathEngine.formatNumber(x1)}   ,   x₂ = ${MathEngine.formatNumber(x2)}",
                        explanation = "نأخذ مرة إشارة (+) ومرة إشارة (-) للحصول على الجذرين."
                    )
                )
                AiSolution(
                    query = raw,
                    category = HistoryCategory.EQUATION,
                    title = "حل معادلة تربيعية (جذران حقيقيان)",
                    result = "x₁ = ${MathEngine.formatNumber(x1)} , x₂ = ${MathEngine.formatNumber(x2)}",
                    resultFormula = "x = ${MathEngine.formatPlain(x1)}, ${MathEngine.formatPlain(x2)}",
                    steps = steps,
                    summary = "للمعادلة جذران حقيقيان مختلفان لأن المميّز موجب."
                )
            }
            abs(delta) <= 1e-12 -> {
                val x = -b / (2.0 * a)
                steps.add(
                    SolutionStep(
                        title = "جذر حقيقي مكرر",
                        expression = "x = -b / (2a) = ${MathEngine.formatPlain(-b)} / ${MathEngine.formatPlain(2 * a)} = ${MathEngine.formatNumber(x)}",
                        explanation = "بما أن المميّز يساوي صفراً، يوجد حل حقيقي واحد مكرر."
                    )
                )
                AiSolution(
                    query = raw,
                    category = HistoryCategory.EQUATION,
                    title = "حل معادلة تربيعية (جذر مكرر)",
                    result = "x = ${MathEngine.formatNumber(x)}",
                    resultFormula = "x = ${MathEngine.formatPlain(x)}",
                    steps = steps,
                    summary = "للمعادلة جذر حقيقي واحد مكرر."
                )
            }
            else -> {
                val real = -b / (2.0 * a)
                val imag = sqrt(-delta) / abs(2.0 * a)
                val resText = "${MathEngine.formatNumber(real)} ± ${MathEngine.formatNumber(imag)}i"
                steps.add(
                    SolutionStep(
                        title = "جذور مركّبة",
                        expression = "x = ${MathEngine.formatNumber(real)} ± ${MathEngine.formatNumber(imag)}i",
                        explanation = "بما أن المميّز سالب، لا توجد جذور حقيقية بل جذران مركّبان."
                    )
                )
                AiSolution(
                    query = raw,
                    category = HistoryCategory.EQUATION,
                    title = "حل معادلة تربيعية (جذور مركّبة)",
                    result = "x = $resText",
                    resultFormula = resText,
                    steps = steps,
                    summary = "المميّز سالب، لذا الحل في مجموعة الأعداد المركّبة."
                )
            }
        }
    }

    /**
     * Parses a polynomial side of degree <= 2 into DoubleArray(3) = [c, b, a].
     * Supports expressions like "2x^2 - 5x + 3", "-x + 4", "3*x^2", "x^2-4".
     */
    private fun parsePolynomial(sideRaw: String): DoubleArray? {
        val s = sideRaw.replace("*", "").replace("²", "^2")
        if (s.isEmpty()) return null
        val coeffs = DoubleArray(3) { 0.0 }
        // Split into signed terms
        val terms = mutableListOf<String>()
        var start = 0
        for (i in 1 until s.length) {
            if (s[i] == '+' || s[i] == '-') {
                terms.add(s.substring(start, i))
                start = i
            }
        }
        terms.add(s.substring(start))

        for (term in terms) {
            if (term.isBlank()) continue
            val t = term.trim()
            if (t.contains("x")) {
                val xIndex = t.indexOf('x')
                val coeffStr = t.substring(0, xIndex)
                val rest = t.substring(xIndex + 1)
                val coeff = when (coeffStr) {
                    "", "+" -> 1.0
                    "-" -> -1.0
                    else -> coeffStr.toDoubleOrNull() ?: return null
                }
                val degree = when {
                    rest.isEmpty() -> 1
                    rest == "^1" -> 1
                    rest == "^2" -> 2
                    else -> return null
                }
                coeffs[degree] += coeff
            } else {
                val constant = t.toDoubleOrNull() ?: return null
                coeffs[0] += constant
            }
        }
        return coeffs
    }

    private fun formatStandardForm(a: Double, b: Double, c: Double): String {
        val parts = mutableListOf<String>()
        if (abs(a) > 1e-12) parts.add("${MathEngine.formatPlain(a)}x²")
        if (abs(b) > 1e-12) {
            val sign = if (parts.isEmpty()) "" else if (b > 0) " + " else " - "
            val mag = if (parts.isEmpty()) b else abs(b)
            parts.add("$sign${MathEngine.formatPlain(mag)}x")
        }
        if (abs(c) > 1e-12 || parts.isEmpty()) {
            val sign = if (parts.isEmpty()) "" else if (c > 0) " + " else " - "
            val mag = if (parts.isEmpty()) c else abs(c)
            parts.add("$sign${MathEngine.formatPlain(mag)}")
        }
        return "${parts.joinToString("")} = 0"
    }
}
