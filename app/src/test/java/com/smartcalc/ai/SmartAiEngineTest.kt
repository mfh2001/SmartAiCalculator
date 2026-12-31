package com.smartcalc.ai

import com.smartcalc.ai.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI

class SmartAiEngineTest {

    @Test
    fun mathEngine_evaluatesPrecedenceAndFunctions() {
        assertEquals(14.0, MathEngine.evaluate("2 + 3 * 4").getOrThrow(), 1e-9)
        assertEquals(20.0, MathEngine.evaluate("(2 + 3) * 4").getOrThrow(), 1e-9)
        assertEquals(8.0, MathEngine.evaluate("2^3").getOrThrow(), 1e-9)
        assertEquals(12.0, MathEngine.evaluate("√144").getOrThrow(), 1e-9)
        assertEquals(120.0, MathEngine.evaluate("5!").getOrThrow(), 1e-9)
        assertEquals(0.5, MathEngine.evaluate("sin(30)", useDegrees = true).getOrThrow(), 1e-9)
        assertEquals(2.0, MathEngine.evaluate("log(100)").getOrThrow(), 1e-9)
    }

    @Test
    fun mathEngine_normalizesArabicDigitsAndSymbols() {
        assertEquals(24.0, MathEngine.evaluate("١٢ × ٢").getOrThrow(), 1e-9)
        assertEquals(15.0, MathEngine.evaluate("٤٥ ÷ ٣").getOrThrow(), 1e-9)
        assertEquals(20.0, MathEngine.evaluate("25 − 5").getOrThrow(), 1e-9)
    }

    @Test
    fun mathEngine_cleansOcrText() {
        assertEquals("10 * 20", MathEngine.cleanOcrText("lO x 2O"))
        assertEquals("2x + 5 = 15", MathEngine.cleanOcrText("2x + 5 = l5"))
    }

    @Test
    fun equationSolver_solvesLinearAndArabicVariable() {
        val linear = EquationSolver.solve("2x + 5 = 15")
        assertTrue(linear.isSuccess)
        assertEquals("x = 5", linear.result)
        assertTrue(linear.steps.isNotEmpty())

        val arabicVar = EquationSolver.solve("3س - 6 = 9")
        assertTrue(arabicVar.isSuccess)
        assertEquals("x = 5", arabicVar.result)
    }

    @Test
    fun equationSolver_solvesQuadraticEquations() {
        val q = EquationSolver.solve("x^2 - 5x + 6 = 0")
        assertTrue(q.isSuccess)
        assertTrue(q.result.contains("3"))
        assertTrue(q.result.contains("2"))
        assertTrue(q.steps.size >= 4)

        val repeated = EquationSolver.solve("x^2 - 4x + 4 = 0")
        assertTrue(repeated.isSuccess)
        assertEquals("x = 2", repeated.result)

        val complex = EquationSolver.solve("x^2 + 4 = 0")
        assertTrue(complex.isSuccess)
        assertTrue(complex.result.contains("i"))
    }

    @Test
    fun smartAi_solvesArabicDiscountsAndPercentages() {
        val discount = SmartAiEngine.solve("احسب خصم 15% من 250000")
        assertTrue(discount.isSuccess)
        assertEquals("212,500", discount.result)
        assertEquals(3, discount.steps.size)

        val pctOf = SmartAiEngine.solve("كم 20% من 850")
        assertTrue(pctOf.isSuccess)
        assertEquals("170", pctOf.result)

        val ratio = SmartAiEngine.solve("ما نسبة 45 من 180")
        assertTrue(ratio.isSuccess)
        assertEquals("25%", ratio.result)
    }

    @Test
    fun smartAi_solvesGeometryAndStatistics() {
        val circle = SmartAiEngine.solve("مساحة دائرة نصف قطرها 7")
        assertTrue(circle.isSuccess)
        val expected = MathEngine.formatNumber(PI * 49.0, 4)
        assertEquals(expected, circle.result)

        val avg = SmartAiEngine.solve("متوسط 10, 20, 30, 40")
        assertTrue(avg.isSuccess)
        assertEquals("25", avg.result)

        val install = SmartAiEngine.solve("قسط مبلغ 600000 على 12 شهر")
        assertTrue(install.isSuccess)
        assertEquals("50,000", install.result)
    }

    @Test
    fun smartAi_solvesNaturalLanguageConversions() {
        val currency = SmartAiEngine.solve("حول 100 دولار إلى دينار عراقي")
        assertTrue(currency.isSuccess)
        assertEquals(HistoryCategory.CONVERSION, currency.category)
        assertTrue(currency.result.contains("131,000"))

        val temp = SmartAiEngine.solve("حول 37 مئوي إلى فهرنهايت")
        assertTrue(temp.isSuccess)
        assertTrue(temp.result.contains("98.6"))

        val length = SmartAiEngine.solve("حول 5 كم إلى متر")
        assertTrue(length.isSuccess)
        assertTrue(length.result.contains("5,000"))
    }

    @Test
    fun smartAi_solvesVerbalArabicMath() {
        val expr = SmartAiEngine.solve("جذر 144 + 2^3")
        assertTrue(expr.isSuccess)
        assertEquals("20", expr.result)

        val mul = SmartAiEngine.solve("12 ضرب 8")
        assertTrue(mul.isSuccess)
        assertEquals("96", mul.result)
    }
}
