package com.smartcalc.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smartcalc.ai.engine.*
import com.smartcalc.ai.ui.components.LtrMathText
import com.smartcalc.ai.ui.components.SolutionCard

@Composable
fun ConverterScreen(
    currencyRates: Map<String, Double>,
    onUpdateCurrencyRates: (Map<String, Double>) -> Unit,
    onSaveConversion: (expression: String, result: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(UnitCategory.CURRENCY) }
    val units = remember(selectedCategory) { UnitConverter.unitsInCategory(selectedCategory) }

    var fromUnit by remember(selectedCategory) {
        mutableStateOf(
            if (selectedCategory == UnitCategory.CURRENCY) {
                units.firstOrNull { it.code == "USD" } ?: units.first()
            } else {
                units.first()
            }
        )
    }
    var toUnit by remember(selectedCategory) {
        mutableStateOf(
            if (selectedCategory == UnitCategory.CURRENCY) {
                units.firstOrNull { it.code == "IQD" } ?: units.last()
            } else {
                units.getOrElse(1) { units.first() }
            }
        )
    }

    var amountText by remember { mutableStateOf("100") }
    var showRatesDialog by remember { mutableStateOf(false) }

    val amount = MathEngine.normalizeDigitsAndSymbols(amountText).toDoubleOrNull()
    val conversion = remember(amount, fromUnit, toUnit, currencyRates) {
        if (amount != null) UnitConverter.convert(amount, fromUnit, toUnit, currencyRates)
        else null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Category chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UnitCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.labelAr) }
                )
            }
        }

        // Main conversion card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تحويل ${selectedCategory.labelAr}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (selectedCategory == UnitCategory.CURRENCY) {
                    TextButton(onClick = { showRatesDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تعديل الصرف")
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("القيمة (${fromUnit.nameAr})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitSelector(
                    label = "من",
                    selected = fromUnit,
                    units = units,
                    onSelect = { fromUnit = it },
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = {
                        val tmp = fromUnit
                        fromUnit = toUnit
                        toUnit = tmp
                    },
                    modifier = Modifier.padding(top = 18.dp)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "تبديل")
                }
                UnitSelector(
                    label = "إلى",
                    selected = toUnit,
                    units = units,
                    onSelect = { toUnit = it },
                    modifier = Modifier.weight(1f)
                )
            }

            if (conversion != null) {
                val precision = if (selectedCategory == UnitCategory.CURRENCY) 2 else 4
                val formatted = "${MathEngine.formatNumber(conversion.value, precision)} ${toUnit.symbol}"
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "النتيجة",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        LtrMathText(
                            text = formatted,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Button(
                    onClick = {
                        onSaveConversion(
                            "${MathEngine.formatPlain(conversion.amount)} ${fromUnit.code} → ${toUnit.code}",
                            formatted
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("حفظ في السجل")
                }
            }
        }

        if (conversion != null) {
            SolutionCard(
                solution = AiSolution(
                    query = "${amountText} ${fromUnit.nameAr} إلى ${toUnit.nameAr}",
                    category = HistoryCategory.CONVERSION,
                    title = "كيف تم الحساب؟",
                    result = "",
                    steps = conversion.steps,
                    summary = conversion.note
                )
            )
        }
    }

    if (showRatesDialog) {
        EditCurrencyRatesDialog(
            currentRates = currencyRates,
            onDismiss = { showRatesDialog = false },
            onSave = { updated ->
                onUpdateCurrencyRates(updated)
                showRatesDialog = false
            }
        )
    }
}

@Composable
private fun UnitSelector(
    label: String,
    selected: UnitDef,
    units: List<UnitDef>,
    onSelect: (UnitDef) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = selected.nameAr,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = selected.symbol,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                units.forEach { unit ->
                    DropdownMenuItem(
                        text = { Text("${unit.nameAr} (${unit.symbol})") },
                        onClick = {
                            onSelect(unit)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditCurrencyRatesDialog(
    currentRates: Map<String, Double>,
    onDismiss: () -> Unit,
    onSave: (Map<String, Double>) -> Unit
) {
    val editableCodes = listOf("IQD", "EUR", "SAR", "AED", "GBP", "TRY", "EGP", "JOD", "KWD")
    val drafts = remember {
        mutableStateMapOf<String, String>().apply {
            editableCodes.forEach { code ->
                put(code, MathEngine.formatPlain(currentRates[code] ?: UnitConverter.defaultCurrencyRatesPerUsd[code] ?: 1.0, 4))
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل أسعار الصرف (مقابل 1 USD)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "بما أن التطبيق يعمل بدون إنترنت، يمكنك ضبط سعر كل عملة مقابل الدولار الأمريكي في أي وقت.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                editableCodes.forEach { code ->
                    OutlinedTextField(
                        value = drafts[code] ?: "",
                        onValueChange = { drafts[code] = it },
                        label = { Text("1 USD = ? $code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = currentRates.toMutableMap()
                    updated["USD"] = 1.0
                    editableCodes.forEach { code ->
                        val parsed = MathEngine.normalizeDigitsAndSymbols(drafts[code] ?: "").toDoubleOrNull()
                        if (parsed != null && parsed > 0) updated[code] = parsed
                    }
                    onSave(updated)
                }
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
