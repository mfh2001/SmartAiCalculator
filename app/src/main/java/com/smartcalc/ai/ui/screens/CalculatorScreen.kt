package com.smartcalc.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartcalc.ai.engine.MathEngine
import com.smartcalc.ai.ui.components.LtrMathText

@Composable
fun CalculatorScreen(
    expression: String,
    onExpressionChange: (String) -> Unit,
    useDegrees: Boolean,
    onToggleDegrees: () -> Unit,
    onSaveCalculation: (expression: String, result: String) -> Unit,
    onExplainWithAi: (expression: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var showScientific by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val livePreview = remember(expression, useDegrees) {
        if (expression.isBlank()) ""
        else MathEngine.evaluate(expression, useDegrees)
            .map { MathEngine.formatNumber(it) }
            .getOrDefault("")
    }

    fun append(token: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        onExpressionChange(expression + token)
    }

    fun backspace() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        if (expression.isNotEmpty()) {
            val funcs = listOf("asin(", "acos(", "atan(", "sqrt(", "sin(", "cos(", "tan(", "log(", "ln(", "abs(")
            val matched = funcs.firstOrNull { expression.endsWith(it) }
            onExpressionChange(
                if (matched != null) expression.dropLast(matched.length)
                else expression.dropLast(1)
            )
        }
    }

    fun clearAll() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        errorMessage = null
        onExpressionChange("")
    }

    fun evaluateNow() {
        if (expression.isBlank()) return
        val res = MathEngine.evaluate(expression, useDegrees)
        res.onSuccess { value ->
            val formatted = MathEngine.formatNumber(value)
            val plain = MathEngine.formatPlain(value)
            onSaveCalculation(expression, formatted)
            onExpressionChange(plain)
            errorMessage = null
        }.onFailure { err ->
            errorMessage = err.message ?: "عبارة رياضية غير صالحة"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Display Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showScientific,
                        onClick = { showScientific = !showScientific },
                        label = { Text("علمية", style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Functions,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = useDegrees,
                        onClick = onToggleDegrees,
                        label = {
                            Text(
                                text = if (useDegrees) "DEG" else "RAD",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }

                // One-tap AI Step-by-Step Explain
                FilledTonalButton(
                    onClick = {
                        val target = expression.ifBlank { "12 + 4 × (5 - 2)" }
                        onExplainWithAi(target)
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("اشرح الحل", style = MaterialTheme.typography.labelMedium)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val exprScroll = rememberScrollState()
                LaunchedEffect(expression) {
                    exprScroll.animateScrollTo(exprScroll.maxValue)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(exprScroll),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    LtrMathText(
                        text = expression.ifEmpty { "0" },
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = when {
                                expression.length > 22 -> 24.sp
                                expression.length > 14 -> 32.sp
                                else -> 42.sp
                            }
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.End
                    )
                } else if (livePreview.isNotBlank()) {
                    LtrMathText(
                        text = "= $livePreview",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Collapsible Scientific Row
        AnimatedVisibility(visible = showScientific) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SciButton("sin", Modifier.weight(1f)) { append("sin(") }
                        SciButton("cos", Modifier.weight(1f)) { append("cos(") }
                        SciButton("tan", Modifier.weight(1f)) { append("tan(") }
                        SciButton("√", Modifier.weight(1f)) { append("sqrt(") }
                        SciButton("^", Modifier.weight(1f)) { append("^") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SciButton("log", Modifier.weight(1f)) { append("log(") }
                        SciButton("ln", Modifier.weight(1f)) { append("ln(") }
                        SciButton("π", Modifier.weight(1f)) { append("π") }
                        SciButton("e", Modifier.weight(1f)) { append("e") }
                        SciButton("!", Modifier.weight(1f)) { append("!") }
                    }
                }
            }
        }

        // Standard Keypad (strictly LTR so 7-8-9 stays in familiar calculator order)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val buttonHeight = if (showScientific) 54.dp else 64.dp
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcKey("C", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.error.copy(alpha = 0.16f), content = MaterialTheme.colorScheme.error) { clearAll() }
                    CalcKey("(", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.surfaceVariant, content = MaterialTheme.colorScheme.primary) { append("(") }
                    CalcKey(")", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.surfaceVariant, content = MaterialTheme.colorScheme.primary) { append(")") }
                    CalcKey("÷", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer) { append("÷") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcKey("7", Modifier.weight(1f).height(buttonHeight)) { append("7") }
                    CalcKey("8", Modifier.weight(1f).height(buttonHeight)) { append("8") }
                    CalcKey("9", Modifier.weight(1f).height(buttonHeight)) { append("9") }
                    CalcKey("×", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer) { append("×") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcKey("4", Modifier.weight(1f).height(buttonHeight)) { append("4") }
                    CalcKey("5", Modifier.weight(1f).height(buttonHeight)) { append("5") }
                    CalcKey("6", Modifier.weight(1f).height(buttonHeight)) { append("6") }
                    CalcKey("−", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer) { append("−") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcKey("1", Modifier.weight(1f).height(buttonHeight)) { append("1") }
                    CalcKey("2", Modifier.weight(1f).height(buttonHeight)) { append("2") }
                    CalcKey("3", Modifier.weight(1f).height(buttonHeight)) { append("3") }
                    CalcKey("+", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer) { append("+") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcKey("%", Modifier.weight(1f).height(buttonHeight), container = MaterialTheme.colorScheme.surfaceVariant, content = MaterialTheme.colorScheme.primary) { append("%") }
                    CalcKey("0", Modifier.weight(1f).height(buttonHeight)) { append("0") }
                    CalcKey(".", Modifier.weight(1f).height(buttonHeight)) { append(".") }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(buttonHeight)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { backspace() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "حذف",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcKey(
                        label = "000",
                        modifier = Modifier.weight(1f).height(buttonHeight - 6.dp),
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 16
                    ) { append("000") }
                    Box(
                        modifier = Modifier
                            .weight(3f)
                            .height(buttonHeight - 6.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { evaluateNow() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "=  احسب الناتج",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SciButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun CalcKey(
    label: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    content: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: Int = 22,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(container)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = fontSize.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = content
        )
    }
}
