package com.smartcalc.ai.engine

/**
 * Offline unit and currency converter.
 * Currency exchange rates are stored as approximate reference values relative to USD
 * and can be customized by the user inside the app (fully offline, zero internet required).
 */
object UnitConverter {

    /** Approximate offline reference rates relative to 1 USD. */
    val defaultCurrencyRatesPerUsd: Map<String, Double> = mapOf(
        "USD" to 1.0,
        "IQD" to 1310.0,   // Official CBI reference rate (editable by user)
        "EUR" to 0.92,
        "SAR" to 3.75,
        "AED" to 3.67,
        "GBP" to 0.79,
        "TRY" to 34.5,
        "EGP" to 49.0,
        "JOD" to 0.71,
        "KWD" to 0.31
    )

    val allUnits: List<UnitDef> = listOf(
        // Currency (toBase = value in USD, overridden dynamically by user rates)
        UnitDef("USD", "دولار أمريكي", "$", listOf("دولار", "دولارات", "usd", "$", "dollar", "dollars"), UnitCategory.CURRENCY, 1.0),
        UnitDef("IQD", "دينار عراقي", "د.ع", listOf("دينار عراقي", "دينار", "دنانير", "iqd", "د.ع", "dinar", "عراقي"), UnitCategory.CURRENCY, 1.0 / 1310.0),
        UnitDef("EUR", "يورو", "€", listOf("يورو", "eur", "€", "euro"), UnitCategory.CURRENCY, 1.0 / 0.92),
        UnitDef("SAR", "ريال سعودي", "ر.س", listOf("ريال سعودي", "ريال", "sar", "ر.س", "riyal"), UnitCategory.CURRENCY, 1.0 / 3.75),
        UnitDef("AED", "درهم إماراتي", "د.إ", listOf("درهم إماراتي", "درهم", "aed", "د.إ", "dirham"), UnitCategory.CURRENCY, 1.0 / 3.67),
        UnitDef("GBP", "جنيه إسترليني", "£", listOf("جنيه إسترليني", "استرليني", "باوند", "gbp", "£", "pound"), UnitCategory.CURRENCY, 1.0 / 0.79),
        UnitDef("TRY", "ليرة تركية", "₺", listOf("ليرة تركية", "ليرة", "try", "₺", "lira"), UnitCategory.CURRENCY, 1.0 / 34.5),
        UnitDef("EGP", "جنيه مصري", "ج.م", listOf("جنيه مصري", "egp", "ج.م"), UnitCategory.CURRENCY, 1.0 / 49.0),
        UnitDef("JOD", "دينار أردني", "د.أ", listOf("دينار أردني", "jod", "د.أ"), UnitCategory.CURRENCY, 1.0 / 0.71),
        UnitDef("KWD", "دينار كويتي", "د.ك", listOf("دينار كويتي", "kwd", "د.ك"), UnitCategory.CURRENCY, 1.0 / 0.31),

        // Length (base = meter)
        UnitDef("m", "متر", "م", listOf("متر", "أمتار", "امتار", "m", "meter", "meters"), UnitCategory.LENGTH, 1.0),
        UnitDef("km", "كيلومتر", "كم", listOf("كيلومتر", "كيلو متر", "كم", "km", "kilometer", "kilometers"), UnitCategory.LENGTH, 1000.0),
        UnitDef("cm", "سنتيمتر", "سم", listOf("سنتيمتر", "سم", "cm", "centimeter"), UnitCategory.LENGTH, 0.01),
        UnitDef("mm", "مليمتر", "مم", listOf("مليمتر", "مم", "mm", "millimeter"), UnitCategory.LENGTH, 0.001),
        UnitDef("mi", "ميل", "mi", listOf("ميل", "ميلا", "mi", "mile", "miles"), UnitCategory.LENGTH, 1609.344),
        UnitDef("ft", "قدم", "ft", listOf("قدم", "أقدام", "اقدام", "ft", "foot", "feet"), UnitCategory.LENGTH, 0.3048),
        UnitDef("in", "إنش (بوصة)", "in", listOf("إنش", "انش", "بوصة", "بوصه", "in", "inch", "inches"), UnitCategory.LENGTH, 0.0254),

        // Weight (base = kilogram)
        UnitDef("kg", "كيلوغرام", "كجم", listOf("كيلوغرام", "كيلوجرام", "كجم", "كغ", "كيلو", "kg", "kilogram"), UnitCategory.WEIGHT, 1.0),
        UnitDef("g", "غرام", "غم", listOf("غرام", "جرام", "غم", "جم", "g", "gram", "grams"), UnitCategory.WEIGHT, 0.001),
        UnitDef("ton", "طن", "طن", listOf("طن", "ton", "tons"), UnitCategory.WEIGHT, 1000.0),
        UnitDef("lb", "باوند (رطل)", "lb", listOf("باوند", "رطل", "lb", "lbs", "pound"), UnitCategory.WEIGHT, 0.45359237),
        UnitDef("oz", "أونصة", "oz", listOf("أونصة", "اونصة", "oz", "ounce"), UnitCategory.WEIGHT, 0.028349523125),

        // Temperature (special conversion)
        UnitDef("C", "مئوي (سلسيوس)", "°C", listOf("مئوي", "مئوية", "سلسيوس", "سيليزي", "celsius", "°c", "c"), UnitCategory.TEMPERATURE, 1.0),
        UnitDef("F", "فهرنهايت", "°F", listOf("فهرنهايت", "fahrenheit", "°f", "f"), UnitCategory.TEMPERATURE, 1.0),
        UnitDef("K", "كلفن", "K", listOf("كلفن", "kelvin", "k"), UnitCategory.TEMPERATURE, 1.0),

        // Area (base = square meter)
        UnitDef("m2", "متر مربع", "م²", listOf("متر مربع", "م²", "m2", "sqm"), UnitCategory.AREA, 1.0),
        UnitDef("km2", "كيلومتر مربع", "كم²", listOf("كيلومتر مربع", "كم²", "km2"), UnitCategory.AREA, 1_000_000.0),
        UnitDef("cm2", "سنتيمتر مربع", "سم²", listOf("سنتيمتر مربع", "سم²", "cm2"), UnitCategory.AREA, 0.0001),
        UnitDef("dunam", "دونم عراقي", "دونم", listOf("دونم", "dunam"), UnitCategory.AREA, 2500.0),
        UnitDef("acre", "فدان (إيكر)", "acre", listOf("فدان", "ايكر", "إيكر", "acre"), UnitCategory.AREA, 4046.8564224),

        // Volume (base = liter)
        UnitDef("L", "لتر", "ل", listOf("لتر", "لترات", "liter", "liters", "l"), UnitCategory.VOLUME, 1.0),
        UnitDef("mL", "مليلتر", "مل", listOf("مليلتر", "مل", "ml", "milliliter"), UnitCategory.VOLUME, 0.001),
        UnitDef("gal", "غالون أمريكي", "gal", listOf("غالون", "جالون", "gal", "gallon"), UnitCategory.VOLUME, 3.785411784),
        UnitDef("m3", "متر مكعب", "م³", listOf("متر مكعب", "م³", "m3"), UnitCategory.VOLUME, 1000.0),

        // Time (base = second)
        UnitDef("s", "ثانية", "ث", listOf("ثانية", "ثواني", "ثانيه", "sec", "second", "seconds", "s"), UnitCategory.TIME, 1.0),
        UnitDef("min", "دقيقة", "د", listOf("دقيقة", "دقائق", "دقيقه", "min", "minute", "minutes"), UnitCategory.TIME, 60.0),
        UnitDef("hr", "ساعة", "س", listOf("ساعة", "ساعات", "ساعه", "hr", "hour", "hours", "h"), UnitCategory.TIME, 3600.0),
        UnitDef("day", "يوم", "يوم", listOf("يوم", "أيام", "ايام", "day", "days"), UnitCategory.TIME, 86400.0),

        // Speed (base = m/s)
        UnitDef("kmh", "كم/ساعة", "كم/س", listOf("كم/س", "كم/ساعة", "km/h", "kmh", "kph"), UnitCategory.SPEED, 1.0 / 3.6),
        UnitDef("ms", "متر/ثانية", "م/ث", listOf("م/ث", "متر/ثانية", "m/s", "ms"), UnitCategory.SPEED, 1.0),
        UnitDef("mph", "ميل/ساعة", "mph", listOf("ميل/ساعة", "mph"), UnitCategory.SPEED, 0.44704),

        // Data (base = MB decimal)
        UnitDef("B", "بايت", "B", listOf("بايت", "byte", "bytes"), UnitCategory.DATA, 1e-6),
        UnitDef("KB", "كيلوبايت", "KB", listOf("كيلوبايت", "kb", "kilobyte"), UnitCategory.DATA, 0.001),
        UnitDef("MB", "ميغابايت", "MB", listOf("ميغابايت", "ميجابايت", "ميغا", "ميجا", "mb", "megabyte"), UnitCategory.DATA, 1.0),
        UnitDef("GB", "غيغابايت", "GB", listOf("غيغابايت", "جيجابايت", "غيغا", "جيجا", "gb", "gigabyte"), UnitCategory.DATA, 1000.0),
        UnitDef("TB", "تيرابايت", "TB", listOf("تيرابايت", "تيرا", "tb", "terabyte"), UnitCategory.DATA, 1_000_000.0)
    )

    fun unitsInCategory(category: UnitCategory): List<UnitDef> =
        allUnits.filter { it.category == category }

    fun convert(
        amount: Double,
        from: UnitDef,
        to: UnitDef,
        currencyRatesPerUsd: Map<String, Double> = defaultCurrencyRatesPerUsd
    ): ConversionResult? {
        if (from.category != to.category) return null
        val steps = mutableListOf<SolutionStep>()
        var note = ""

        val value = when (from.category) {
            UnitCategory.TEMPERATURE -> {
                val celsius = when (from.code) {
                    "C" -> amount
                    "F" -> (amount - 32.0) * 5.0 / 9.0
                    "K" -> amount - 273.15
                    else -> amount
                }
                val result = when (to.code) {
                    "C" -> celsius
                    "F" -> celsius * 9.0 / 5.0 + 32.0
                    "K" -> celsius + 273.15
                    else -> celsius
                }
                steps.add(
                    SolutionStep(
                        title = "تحويل درجة الحرارة",
                        expression = "${MathEngine.formatPlain(amount)} ${from.symbol} → ${MathEngine.formatNumber(result)} ${to.symbol}",
                        explanation = temperatureFormulaText(from.code, to.code)
                    )
                )
                result
            }
            UnitCategory.CURRENCY -> {
                val fromRate = currencyRatesPerUsd[from.code] ?: return null
                val toRate = currencyRatesPerUsd[to.code] ?: return null
                val inUsd = amount / fromRate
                val result = inUsd * toRate
                val directRate = toRate / fromRate
                steps.add(
                    SolutionStep(
                        title = "سعر الصرف المرجعي",
                        expression = "1 ${from.code} = ${MathEngine.formatNumber(directRate, 4)} ${to.code}",
                        explanation = "نعتمد أسعار صرف محلية مرجعية قابلة للتعديل من شاشة التحويلات."
                    )
                )
                steps.add(
                    SolutionStep(
                        title = "الضرب في المبلغ",
                        expression = "${MathEngine.formatPlain(amount)} × ${MathEngine.formatPlain(directRate, 4)} = ${MathEngine.formatNumber(result, 2)}",
                        explanation = "نحوّل عبر الدولار كعملة وسيطة للحصول على القيمة النهائية."
                    )
                )
                note = "أسعار العملات تقريبية وتعمل بدون إنترنت — يمكنك تحديثها يدوياً في تبويب التحويلات."
                result
            }
            else -> {
                val baseVal = amount * from.toBase
                val result = baseVal / to.toBase
                val factor = from.toBase / to.toBase
                steps.add(
                    SolutionStep(
                        title = "معامل التحويل",
                        expression = "1 ${from.symbol} = ${MathEngine.formatNumber(factor, 6)} ${to.symbol}",
                        explanation = "نستخدم وحدة قياسية وسيطة ضمن فئة ${from.category.labelAr}."
                    )
                )
                steps.add(
                    SolutionStep(
                        title = "تطبيق التحويل",
                        expression = "${MathEngine.formatPlain(amount)} × ${MathEngine.formatPlain(factor, 6)} = ${MathEngine.formatNumber(result, 4)}",
                        explanation = "نضرب القيمة الأصلية في معامل التحويل."
                    )
                )
                result
            }
        }

        return ConversionResult(
            amount = amount,
            from = from,
            to = to,
            value = value,
            steps = steps,
            note = note
        )
    }

    private fun temperatureFormulaText(from: String, to: String): String = when ("$from->$to") {
        "C->F" -> "المعادلة: °F = (°C × 9/5) + 32"
        "F->C" -> "المعادلة: °C = (°F − 32) × 5/9"
        "C->K" -> "المعادلة: K = °C + 273.15"
        "K->C" -> "المعادلة: °C = K − 273.15"
        "F->K" -> "نحوّل أولاً إلى مئوي ثم نضيف 273.15"
        "K->F" -> "نحوّل أولاً إلى مئوي ثم نضرب في 9/5 ونضيف 32"
        else -> "نفس وحدة القياس."
    }

    /** Find the best matching unit definition from an Arabic/English token phrase. */
    fun matchUnit(raw: String): UnitDef? {
        val cleaned = raw.trim().lowercase()
            .replace("ال", "")
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
        if (cleaned.isEmpty()) return null

        // Exact alias match first (prefer longer alias matches)
        val normalizedUnits = allUnits.flatMap { unit ->
            unit.aliases.map { alias ->
                val na = alias.lowercase()
                    .replace("ال", "")
                    .replace("أ", "ا")
                    .replace("إ", "ا")
                    .replace("آ", "ا")
                Triple(unit, na, na.length)
            }
        }.sortedByDescending { it.third }

        normalizedUnits.firstOrNull { (_, alias, _) ->
            cleaned == alias
        }?.let { return it.first }

        normalizedUnits.firstOrNull { (_, alias, len) ->
            len >= 2 && cleaned.contains(alias)
        }?.let { return it.first }

        return null
    }
}
