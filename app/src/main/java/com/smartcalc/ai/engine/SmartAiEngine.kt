package com.smartcalc.ai.engine

import kotlin.math.*

/**
 * 100% offline Arabic & English Smart Math Assistant.
 * Understands natural language queries for:
 * - Discounts, markups, taxes, percentages, ratios
 * - Bill splitting & monthly installments
 * - Geometry (circle, rectangle, square, triangle, sphere, cube, Pythagoras)
 * - Statistics (mean/average, sum, max, min, median)
 * - Linear & quadratic equations (delegated to EquationSolver)
 * - Natural language unit & currency conversions (delegated to UnitConverter)
 * - Arabic verbal math ("جذر 144", "150 زائد 75", "ثلاثة أس أربعة")
 * - Direct scientific expressions with order-of-operations step breakdown
 */
object SmartAiEngine {

    private val numberRegex = Regex("""-?\d+(?:\.\d+)?""")

    val quickPrompts = listOf(
        "احسب خصم 15% من 250000",
        "2x + 5 = 15",
        "x^2 - 5x + 6 = 0",
        "حول 100 دولار إلى دينار عراقي",
        "مساحة دائرة نصف قطرها 7",
        "متوسط 12, 18, 25, 30",
        "كم 20% من 850",
        "حول 37 مئوي إلى فهرنهايت",
        "قسط مبلغ 600000 على 12 شهر",
        "جذر 144 + 2^3"
    )

    fun solve(
        rawQuery: String,
        useDegrees: Boolean = true,
        currencyRatesPerUsd: Map<String, Double> = UnitConverter.defaultCurrencyRatesPerUsd
    ): AiSolution {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            return AiSolution(
                query = rawQuery,
                category = HistoryCategory.AI,
                title = "اكتب سؤالك أو معادلتك",
                result = "",
                summary = "مثال: «احسب خصم 15% من 250000» أو «2x + 5 = 15» أو «حول 50 دولار إلى دينار».",
                isSuccess = false,
                suggestions = quickPrompts.take(4)
            )
        }

        val normalized = MathEngine.normalizeDigitsAndSymbols(trimmed)
        val lowered = normalizeArabic(normalized.lowercase())

        // 1. Equations (e.g. 2x + 5 = 15 or x^2 - 5x + 6 = 0 or 3س - 6 = 9)
        if (EquationSolver.looksLikeEquation(normalized)) {
            return EquationSolver.solve(trimmed)
        }

        // 2. Natural language unit / currency conversion
        tryConversion(trimmed, normalized, lowered, currencyRatesPerUsd)?.let { return it }

        // 3. Discounts / Tax / Increase
        tryDiscountOrMarkup(trimmed, normalized, lowered)?.let { return it }

        // 4. General percentage ("كم 20% من 500", "ما نسبة 45 من 180")
        tryPercentage(trimmed, normalized, lowered)?.let { return it }

        // 5. Split bill / Installments
        trySplitOrInstallment(trimmed, normalized, lowered)?.let { return it }

        // 6. Geometry formulas
        tryGeometry(trimmed, normalized, lowered)?.let { return it }

        // 7. Statistics (average, sum, min, max, median)
        tryStatistics(trimmed, normalized, lowered)?.let { return it }

        // 8. Verbal Arabic arithmetic ("12 ضرب 8", "جذر 144", "مضروب 5")
        val verbalExpr = translateArabicMathPhrases(normalized, lowered)
        if (verbalExpr != null) {
            val eval = MathEngine.evaluateWithSteps(verbalExpr, useDegrees)
            if (eval.isSuccess) {
                val (value, steps) = eval.getOrThrow()
                return AiSolution(
                    query = trimmed,
                    category = HistoryCategory.AI,
                    title = "حل المسألة اللفظية",
                    result = MathEngine.formatNumber(value),
                    resultFormula = "$verbalExpr = ${MathEngine.formatPlain(value)}",
                    steps = listOf(
                        SolutionStep(
                            title = "تحويل الكلام إلى عبارة رياضية",
                            expression = verbalExpr,
                            explanation = "فهم المحرك المحلي الصيغة العربية وحوّلها إلى عملية رياضية."
                        )
                    ) + steps,
                    summary = "تم الحساب محلياً بدون إنترنت."
                )
            }
        }

        // 9. Direct mathematical expression (strip trailing "=" or "?")
        val exprCandidate = normalized
            .removeSuffix("=")
            .removeSuffix("?")
            .removeSuffix("؟")
            .trim()
        val directEval = MathEngine.evaluateWithSteps(exprCandidate, useDegrees)
        if (directEval.isSuccess) {
            val (value, steps) = directEval.getOrThrow()
            return AiSolution(
                query = trimmed,
                category = HistoryCategory.CALCULATOR,
                title = "شرح خطوات الحساب",
                result = MathEngine.formatNumber(value),
                resultFormula = "$exprCandidate = ${MathEngine.formatPlain(value)}",
                steps = steps.ifEmpty {
                    listOf(
                        SolutionStep(
                            title = "القيمة المباشرة",
                            expression = MathEngine.formatPlain(value),
                            explanation = "العدد لا يحتاج إلى عمليات إضافية."
                        )
                    )
                },
                summary = "تم التحقق من أولوية العمليات الحسابية خطوة بخطوة."
            )
        }

        // 10. Friendly fallback with offline suggestions
        return AiSolution(
            query = trimmed,
            category = HistoryCategory.AI,
            title = "لم أتمكن من فهم الصيغة بالكامل",
            result = "جرّب صياغة أبسط",
            summary = "يعمل المساعد محلياً بالكامل بدون إنترنت. جرّب إحدى الصيغ التالية:",
            isSuccess = false,
            suggestions = listOf(
                "احسب خصم 15% من 250000",
                "2x + 6 = 14",
                "حول 100 دولار إلى دينار عراقي",
                "مساحة دائرة نصف قطرها 7"
            )
        )
    }

    private fun tryConversion(
        raw: String,
        norm: String,
        lower: String,
        rates: Map<String, Double>
    ): AiSolution? {
        val hasConversionCue = listOf("حول", "تحويل", "الي", "الى", "convert", "to", "بالمتر", "بالسنتي", "بالكيلو", "بالدينار", "بالدولار")
            .any { lower.contains(it) }
        if (!hasConversionCue) return null

        val match = Regex("""(\d+(?:\.\d+)?)\s*(.+?)\s*(?:إلى|الى|الي|لـ|ب|to|in)\s*(.+)""", RegexOption.IGNORE_CASE)
            .find(norm) ?: return null

        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val fromUnit = UnitConverter.matchUnit(match.groupValues[2]) ?: return null
        val toUnit = UnitConverter.matchUnit(match.groupValues[3]) ?: return null
        val conv = UnitConverter.convert(amount, fromUnit, toUnit, rates) ?: return null

        val precision = if (fromUnit.category == UnitCategory.CURRENCY) 2 else 4
        return AiSolution(
            query = raw,
            category = HistoryCategory.CONVERSION,
            title = "تحويل ${fromUnit.category.labelAr}",
            result = "${MathEngine.formatNumber(conv.value, precision)} ${toUnit.symbol}",
            resultFormula = "${MathEngine.formatPlain(amount)} ${fromUnit.symbol} = ${MathEngine.formatPlain(conv.value, precision)} ${toUnit.symbol}",
            steps = conv.steps,
            summary = conv.note.ifBlank { "تم التحويل من ${fromUnit.nameAr} إلى ${toUnit.nameAr}." }
        )
    }

    private fun tryDiscountOrMarkup(raw: String, norm: String, lower: String): AiSolution? {
        val isDiscount = listOf("خصم", "تخفيض", "حسم", "discount", "off").any { lower.contains(it) }
        val isMarkup = listOf("زيادة", "اضف", "اضافة", "ضريبة", "ضريبه", "فائدة", "ربح", "tax", "vat", "markup", "increase")
            .any { lower.contains(it) }
        if (!isDiscount && !isMarkup) return null

        val nums = extractNumbers(norm)
        if (nums.size < 2) return null

        // Identify percent (prefer the number followed by %)
        val pctMatch = Regex("""(\d+(?:\.\d+)?)\s*%""").find(norm)
        val pct = pctMatch?.groupValues?.get(1)?.toDoubleOrNull()
            ?: nums.minOf { it }
        val base = nums.firstOrNull { abs(it - pct) > 1e-9 } ?: nums[1]

        val delta = base * (pct / 100.0)
        val finalVal = if (isDiscount) base - delta else base + delta

        val label = if (isDiscount) "الخصم" else "الزيادة / الضريبة"
        val sign = if (isDiscount) "-" else "+"

        return AiSolution(
            query = raw,
            category = HistoryCategory.AI,
            title = if (isDiscount) "حساب الخصم والنسبة المئوية" else "حساب الزيادة / الضريبة",
            result = MathEngine.formatNumber(finalVal, 2),
            resultFormula = "${MathEngine.formatPlain(base)} $sign ${MathEngine.formatPlain(delta, 2)} = ${MathEngine.formatPlain(finalVal, 2)}",
            steps = listOf(
                SolutionStep(
                    title = "تحويل النسبة المئوية",
                    expression = "${MathEngine.formatPlain(pct)}% = ${MathEngine.formatPlain(pct)} ÷ 100 = ${MathEngine.formatPlain(pct / 100.0, 4)}",
                    explanation = "نحوّل النسبة إلى كسر عشري."
                ),
                SolutionStep(
                    title = "حساب قيمة $label",
                    expression = "${MathEngine.formatPlain(base)} × ${MathEngine.formatPlain(pct / 100.0, 4)} = ${MathEngine.formatNumber(delta, 2)}",
                    explanation = "هذه هي قيمة $label وحدها."
                ),
                SolutionStep(
                    title = if (isDiscount) "طرح الخصم من السعر الأصلي" else "إضافة القيمة إلى المبلغ الأصلي",
                    expression = "${MathEngine.formatNumber(base, 2)} $sign ${MathEngine.formatNumber(delta, 2)} = ${MathEngine.formatNumber(finalVal, 2)}",
                    explanation = if (isDiscount) "السعر النهائي بعد الخصم." else "المبلغ الإجمالي بعد الإضافة."
                )
            ),
            summary = "قيمة $label = ${MathEngine.formatNumber(delta, 2)}، والصافي = ${MathEngine.formatNumber(finalVal, 2)}."
        )
    }

    private fun tryPercentage(raw: String, norm: String, lower: String): AiSolution? {
        val nums = extractNumbers(norm)
        // "ما نسبة 45 من 180" or "نسبة X من Y"
        if (lower.contains("ما نسبة") || lower.contains("ما نسبه") || lower.contains("كم نسبة") || lower.contains("percentage of")) {
            if (nums.size >= 2 && abs(nums[1]) > 1e-12 && !norm.contains("%")) {
                val part = nums[0]
                val whole = nums[1]
                val pct = (part / whole) * 100.0
                return AiSolution(
                    query = raw,
                    category = HistoryCategory.AI,
                    title = "حساب النسبة المئوية",
                    result = "${MathEngine.formatNumber(pct, 2)}%",
                    resultFormula = "(${MathEngine.formatPlain(part)} ÷ ${MathEngine.formatPlain(whole)}) × 100 = ${MathEngine.formatPlain(pct, 2)}%",
                    steps = listOf(
                        SolutionStep(
                            title = "قسمة الجزء على الكل",
                            expression = "${MathEngine.formatPlain(part)} ÷ ${MathEngine.formatPlain(whole)} = ${MathEngine.formatPlain(part / whole, 4)}",
                            explanation = "نحسب نسبة الجزء إلى المجموع الكلي."
                        ),
                        SolutionStep(
                            title = "الضرب في 100",
                            expression = "${MathEngine.formatPlain(part / whole, 4)} × 100 = ${MathEngine.formatNumber(pct, 2)}%",
                            explanation = "نحوّل الكسر العشري إلى نسبة مئوية."
                        )
                    ),
                    summary = "${MathEngine.formatNumber(part)} يمثل ${MathEngine.formatNumber(pct, 2)}% من ${MathEngine.formatNumber(whole)}."
                )
            }
        }

        // "20% من 850"
        val pctOfMatch = Regex("""(\d+(?:\.\d+)?)\s*%\s*(?:من|of)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(norm)
        if (pctOfMatch != null) {
            val pct = pctOfMatch.groupValues[1].toDouble()
            val whole = pctOfMatch.groupValues[2].toDouble()
            val res = whole * (pct / 100.0)
            return AiSolution(
                query = raw,
                category = HistoryCategory.AI,
                title = "نسبة من مبلغ أو عدد",
                result = MathEngine.formatNumber(res, 2),
                resultFormula = "(${MathEngine.formatPlain(pct)} ÷ 100) × ${MathEngine.formatPlain(whole)} = ${MathEngine.formatPlain(res, 2)}",
                steps = listOf(
                    SolutionStep(
                        title = "تحويل النسبة",
                        expression = "${MathEngine.formatPlain(pct)}% = ${MathEngine.formatPlain(pct / 100.0, 4)}",
                        explanation = "نقسم النسبة على 100."
                    ),
                    SolutionStep(
                        title = "الضرب في العدد الكلي",
                        expression = "${MathEngine.formatPlain(pct / 100.0, 4)} × ${MathEngine.formatPlain(whole)} = ${MathEngine.formatNumber(res, 2)}",
                        explanation = "نحصل على قيمة النسبة المطلوبة."
                    )
                ),
                summary = "${MathEngine.formatPlain(pct)}% من ${MathEngine.formatNumber(whole)} تساوي ${MathEngine.formatNumber(res, 2)}."
            )
        }
        return null
    }

    private fun trySplitOrInstallment(raw: String, norm: String, lower: String): AiSolution? {
        val isInstallment = listOf("قسط", "اقساط", "أقساط", "شهري", "installment").any { lower.contains(it) }
        val isSplit = listOf("قسم", "تقسيم", "اشخاص", "أشخاص", "شخص", "فاتورة", "فاتوره", "split").any { lower.contains(it) }
        if (!isInstallment && !isSplit) return null

        val nums = extractNumbers(norm)
        if (nums.size < 2) return null
        val total = nums[0]
        val count = nums[1]
        if (abs(count) < 1e-12) return null

        val each = total / count
        return AiSolution(
            query = raw,
            category = HistoryCategory.AI,
            title = if (isInstallment) "حساب القسط الدوري" else "تقسيم المبلغ بالتساوي",
            result = MathEngine.formatNumber(each, 2),
            resultFormula = "${MathEngine.formatPlain(total)} ÷ ${MathEngine.formatPlain(count)} = ${MathEngine.formatPlain(each, 2)}",
            steps = listOf(
                SolutionStep(
                    title = "المبلغ الإجمالي",
                    expression = MathEngine.formatNumber(total, 2),
                    explanation = "نحدد المبلغ المراد تقسيمه."
                ),
                SolutionStep(
                    title = if (isInstallment) "القسمة على عدد الدفعات" else "القسمة على العدد",
                    expression = "${MathEngine.formatNumber(total, 2)} ÷ ${MathEngine.formatPlain(count)} = ${MathEngine.formatNumber(each, 2)}",
                    explanation = if (isInstallment) "قيمة كل قسط شهري بالتساوي." else "حصة كل شخص بالتساوي."
                )
            ),
            summary = if (isInstallment) "كل قسط يساوي ${MathEngine.formatNumber(each, 2)} لمدة ${MathEngine.formatPlain(count)} دفعة."
            else "حصة كل فرد = ${MathEngine.formatNumber(each, 2)}."
        )
    }

    private fun tryGeometry(raw: String, norm: String, lower: String): AiSolution? {
        val nums = extractNumbers(norm)
        if (nums.isEmpty()) return null

        // Circle
        if (lower.contains("دائرة") || lower.contains("دائره") || lower.contains("circle")) {
            val isDiameter = lower.contains("قطر") && !lower.contains("نصف")
            val r = if (isDiameter) nums[0] / 2.0 else nums[0]
            val wantsCircumference = lower.contains("محيط") || lower.contains("circumference")
            return if (wantsCircumference) {
                val c = 2.0 * Math.PI * r
                AiSolution(
                    query = raw,
                    category = HistoryCategory.AI,
                    title = "محيط الدائرة",
                    result = MathEngine.formatNumber(c, 4),
                    resultFormula = "C = 2πr = ${MathEngine.formatPlain(c, 4)}",
                    steps = listOf(
                        SolutionStep("تحديد نصف القطر", "r = ${MathEngine.formatPlain(r)}", if (isDiameter) "قسمنا القطر على 2." else "نصف القطر معطى مباشرة."),
                        SolutionStep("تطبيق القانون", "C = 2 × π × ${MathEngine.formatPlain(r)} = ${MathEngine.formatNumber(c, 4)}", "محيط الدائرة = 2 × ط × نق.")
                    ),
                    summary = "استُخدمت قيمة π ≈ 3.14159."
                )
            } else {
                val area = Math.PI * r * r
                AiSolution(
                    query = raw,
                    category = HistoryCategory.AI,
                    title = "مساحة الدائرة",
                    result = MathEngine.formatNumber(area, 4),
                    resultFormula = "A = πr² = ${MathEngine.formatPlain(area, 4)}",
                    steps = listOf(
                        SolutionStep("تحديد نصف القطر", "r = ${MathEngine.formatPlain(r)}", if (isDiameter) "قسمنا القطر على 2." else "نصف القطر معطى مباشرة."),
                        SolutionStep("تربيع نصف القطر", "r² = ${MathEngine.formatPlain(r)}² = ${MathEngine.formatPlain(r * r)}", "نحسب مربع نصف القطر."),
                        SolutionStep("الضرب في π", "A = π × ${MathEngine.formatPlain(r * r)} = ${MathEngine.formatNumber(area, 4)}", "مساحة الدائرة = ط × نق².")
                    ),
                    summary = "استُخدمت قيمة π ≈ 3.14159."
                )
            }
        }

        // Rectangle
        if ((lower.contains("مستطيل") || lower.contains("rectangle")) && nums.size >= 2) {
            val l = nums[0]
            val w = nums[1]
            val wantsPerimeter = lower.contains("محيط") || lower.contains("perimeter")
            return if (wantsPerimeter) {
                val p = 2 * (l + w)
                AiSolution(
                    query = raw,
                    category = HistoryCategory.AI,
                    title = "محيط المستطيل",
                    result = MathEngine.formatNumber(p, 4),
                    resultFormula = "P = 2(l + w) = ${MathEngine.formatPlain(p)}",
                    steps = listOf(
                        SolutionStep("جمع الطول والعرض", "${MathEngine.formatPlain(l)} + ${MathEngine.formatPlain(w)} = ${MathEngine.formatPlain(l + w)}", "نجمع البعدين أولاً."),
                        SolutionStep("الضرب في 2", "2 × ${MathEngine.formatPlain(l + w)} = ${MathEngine.formatNumber(p)}", "محيط المستطيل = 2 × (الطول + العرض).")
                    ),
                    summary = "تم حساب المحيط بنجاح."
                )
            } else {
                val a = l * w
                AiSolution(
                    query = raw,
                    category = HistoryCategory.AI,
                    title = "مساحة المستطيل",
                    result = MathEngine.formatNumber(a, 4),
                    resultFormula = "A = l × w = ${MathEngine.formatPlain(a)}",
                    steps = listOf(
                        SolutionStep("تطبيق قانون المساحة", "${MathEngine.formatPlain(l)} × ${MathEngine.formatPlain(w)} = ${MathEngine.formatNumber(a)}", "مساحة المستطيل = الطول × العرض.")
                    ),
                    summary = "تم حساب المساحة بنجاح."
                )
            }
        }

        // Triangle
        if ((lower.contains("مثلث") || lower.contains("triangle")) && nums.size >= 2) {
            val base = nums[0]
            val h = nums[1]
            val a = 0.5 * base * h
            return AiSolution(
                query = raw,
                category = HistoryCategory.AI,
                title = "مساحة المثلث",
                result = MathEngine.formatNumber(a, 4),
                resultFormula = "A = ½ × b × h = ${MathEngine.formatPlain(a)}",
                steps = listOf(
                    SolutionStep("ضرب القاعدة في الارتفاع", "${MathEngine.formatPlain(base)} × ${MathEngine.formatPlain(h)} = ${MathEngine.formatPlain(base * h)}", "نضرب طول القاعدة في الارتفاع العمودي."),
                    SolutionStep("القسمة على 2", "${MathEngine.formatPlain(base * h)} ÷ 2 = ${MathEngine.formatNumber(a)}", "مساحة المثلث = نصف حاصل ضرب القاعدة بالارتفاع.")
                ),
                summary = "تم حساب مساحة المثلث."
            )
        }

        // Square
        if (lower.contains("مربع") || lower.contains("square")) {
            val side = nums[0]
            val wantsPerimeter = lower.contains("محيط") || lower.contains("perimeter")
            return if (wantsPerimeter) {
                val p = 4 * side
                AiSolution(
                    query = raw,
                    category = HistoryCategory.AI,
                    title = "محيط المربع",
                    result = MathEngine.formatNumber(p, 4),
                    resultFormula = "P = 4s = ${MathEngine.formatPlain(p)}",
                    steps = listOf(
                        SolutionStep("تطبيق القانون", "4 × ${MathEngine.formatPlain(side)} = ${MathEngine.formatNumber(p)}", "محيط المربع = 4 × طول الضلع.")
                    )
                )
            } else {
                val a = side * side
                AiSolution(
                    query = raw,
                    category = HistoryCategory.AI,
                    title = "مساحة المربع / مربع العدد",
                    result = MathEngine.formatNumber(a, 4),
                    resultFormula = "${MathEngine.formatPlain(side)}² = ${MathEngine.formatPlain(a)}",
                    steps = listOf(
                        SolutionStep("الضرب في نفسه", "${MathEngine.formatPlain(side)} × ${MathEngine.formatPlain(side)} = ${MathEngine.formatNumber(a)}", "المساحة أو التربيع يساوي ضرب العدد في نفسه.")
                    )
                )
            }
        }

        // Pythagoras
        if ((lower.contains("فيثاغورس") || lower.contains("وتر") || lower.contains("pythagor")) && nums.size >= 2) {
            val a = nums[0]
            val b = nums[1]
            val sumSq = a * a + b * b
            val c = sqrt(sumSq)
            return AiSolution(
                query = raw,
                category = HistoryCategory.AI,
                title = "نظرية فيثاغورس",
                result = MathEngine.formatNumber(c, 4),
                resultFormula = "c = √(${MathEngine.formatPlain(a)}² + ${MathEngine.formatPlain(b)}²) = ${MathEngine.formatPlain(c, 4)}",
                steps = listOf(
                    SolutionStep("تربيع الضلعين القائمين", "${MathEngine.formatPlain(a)}² + ${MathEngine.formatPlain(b)}² = ${MathEngine.formatPlain(a * a)} + ${MathEngine.formatPlain(b * b)} = ${MathEngine.formatPlain(sumSq)}", "نربع كل ضلع ثم نجمع الناتجين."),
                    SolutionStep("أخذ الجذر التربيعي", "c = √${MathEngine.formatPlain(sumSq)} = ${MathEngine.formatNumber(c, 4)}", "الوتر يساوي الجذر التربيعي لمجموع المربعين.")
                )
            )
        }

        return null
    }

    private fun tryStatistics(raw: String, norm: String, lower: String): AiSolution? {
        val isAvg = listOf("متوسط", "معدل", "average", "mean").any { lower.contains(it) }
        val isSum = listOf("مجموع", "جمع الارقام", "sum").any { lower.contains(it) }
        val isMedian = listOf("وسيط", "median").any { lower.contains(it) }
        if (!isAvg && !isSum && !isMedian) return null

        val nums = extractNumbers(norm)
        if (nums.size < 2) return null
        val sum = nums.sum()
        val avg = sum / nums.size
        val sorted = nums.sorted()
        val median = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2]
        } else {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        }

        val listStr = nums.joinToString(" + ") { MathEngine.formatPlain(it) }
        return when {
            isAvg -> AiSolution(
                query = raw,
                category = HistoryCategory.AI,
                title = "حساب المتوسط الحسابي",
                result = MathEngine.formatNumber(avg, 4),
                resultFormula = "($listStr) ÷ ${nums.size} = ${MathEngine.formatPlain(avg, 4)}",
                steps = listOf(
                    SolutionStep("جمع القيم", "$listStr = ${MathEngine.formatNumber(sum)}", "عدد القيم = ${nums.size}."),
                    SolutionStep("القسمة على العدد", "${MathEngine.formatNumber(sum)} ÷ ${nums.size} = ${MathEngine.formatNumber(avg, 4)}", "المتوسط = المجموع ÷ عدد القيم.")
                ),
                summary = "أصغر قيمة: ${MathEngine.formatNumber(sorted.first())} | أكبر قيمة: ${MathEngine.formatNumber(sorted.last())} | الوسيط: ${MathEngine.formatNumber(median)}."
            )
            isMedian -> AiSolution(
                query = raw,
                category = HistoryCategory.AI,
                title = "حساب الوسيط",
                result = MathEngine.formatNumber(median, 4),
                resultFormula = "الوسيط = ${MathEngine.formatPlain(median, 4)}",
                steps = listOf(
                    SolutionStep("ترتيب القيم تصاعدياً", sorted.joinToString(" , ") { MathEngine.formatPlain(it) }, "نرتب الأرقام من الأصغر إلى الأكبر."),
                    SolutionStep("اختيار القيمة الوسطى", MathEngine.formatNumber(median, 4), if (sorted.size % 2 == 1) "القيمة التي في المنتصف." else "متوسط القيمتين الوسطيتين.")
                )
            )
            else -> AiSolution(
                query = raw,
                category = HistoryCategory.AI,
                title = "مجموع القيم",
                result = MathEngine.formatNumber(sum, 4),
                resultFormula = "$listStr = ${MathEngine.formatPlain(sum)}",
                steps = listOf(
                    SolutionStep("جمع جميع الأعداد", "$listStr = ${MathEngine.formatNumber(sum)}", "تم جمع ${nums.size} أعداد.")
                ),
                summary = "المتوسط الحسابي = ${MathEngine.formatNumber(avg, 4)}."
            )
        }
    }

    private fun translateArabicMathPhrases(norm: String, lower: String): String? {
        val hasArabicWord = listOf(
            "زائد", "ناقص", "ضرب", "تقسيم", "على", "اس", "جذر", "مضروب", "مكعب"
        ).any { lower.contains(it) }
        if (!hasArabicWord) return null

        var expr = norm
        expr = expr.replace(Regex("الجذر\\s+التربيعي\\s+(لـ|ل|من)?"), "sqrt ")
        expr = expr.replace(Regex("جذر\\s+(لـ|ل)?"), "sqrt ")
        expr = expr.replace(Regex("مكعب\\s+(\\d+(?:\\.\\d+)?)"), "($1^3)")
        expr = expr.replace(Regex("مضروب\\s+(\\d+)"), "($1!)")
        expr = expr.replace(Regex("\\s+زائد\\s+"), " + ")
        expr = expr.replace(Regex("\\s+ناقص\\s+"), " - ")
        expr = expr.replace(Regex("\\s+(?:ضرب|في)\\s+"), " * ")
        expr = expr.replace(Regex("\\s+(?:تقسيم|مقسوم على|على)\\s+"), " / ")
        expr = expr.replace(Regex("\\s+(?:أس|اس)\\s+"), "^")
        expr = expr.replace("sqrt ", "sqrt(")
        // Close sqrt parenthesis if a single number follows
        expr = expr.replace(Regex("sqrt\\((\\d+(?:\\.\\d+)?)"), "sqrt($1)")
        expr = expr.replace(Regex("[\\u0600-\\u06FF]+"), "").trim()
        return expr.ifBlank { null }
    }

    private fun extractNumbers(text: String): List<Double> {
        return numberRegex.findAll(text)
            .mapNotNull { it.value.toDoubleOrNull() }
            .toList()
    }

    private fun normalizeArabic(s: String): String {
        return s
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
    }
}
