package com.smartcalc.ai.engine

enum class HistoryCategory(val labelAr: String) {
    CALCULATOR("حاسبة"),
    AI("مساعد ذكي"),
    EQUATION("معادلة"),
    CONVERSION("تحويل"),
    CAMERA("كاميرا")
}

data class SolutionStep(
    val title: String,
    val expression: String,
    val explanation: String
)

data class AiSolution(
    val query: String,
    val category: HistoryCategory,
    val title: String,
    val result: String,
    val resultFormula: String = "",
    val steps: List<SolutionStep> = emptyList(),
    val summary: String = "",
    val isSuccess: Boolean = true,
    val suggestions: List<String> = emptyList()
)

data class HistoryItem(
    val id: String,
    val expression: String,
    val result: String,
    val category: HistoryCategory,
    val timestamp: Long,
    val summary: String = ""
)

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val solution: AiSolution? = null,
    val timestamp: Long = System.currentTimeMillis()
)

enum class UnitCategory(val labelAr: String) {
    CURRENCY("العملات"),
    LENGTH("الطول"),
    WEIGHT("الوزن"),
    TEMPERATURE("الحرارة"),
    AREA("المساحة"),
    VOLUME("الحجم"),
    TIME("الزمن"),
    SPEED("السرعة"),
    DATA("البيانات")
}

data class UnitDef(
    val code: String,
    val nameAr: String,
    val symbol: String,
    val aliases: List<String>,
    val category: UnitCategory,
    /** Factor to convert 1 unit into category base unit (ignored for temperature). */
    val toBase: Double
)

data class ConversionResult(
    val amount: Double,
    val from: UnitDef,
    val to: UnitDef,
    val value: Double,
    val steps: List<SolutionStep>,
    val note: String = ""
)
