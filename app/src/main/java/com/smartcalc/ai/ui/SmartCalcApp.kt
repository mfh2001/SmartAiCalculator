package com.smartcalc.ai.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.smartcalc.ai.data.HistoryStore
import com.smartcalc.ai.engine.*
import com.smartcalc.ai.ui.screens.*
import com.smartcalc.ai.ui.theme.SmartCalcTheme
import java.util.UUID

private enum class AppTab(val label: String, val icon: ImageVector) {
    CALC("الحاسبة", Icons.Rounded.Calculate),
    AI("الذكي", Icons.Rounded.AutoAwesome),
    CAMERA("الكاميرا", Icons.Rounded.CameraAlt),
    CONVERT("تحويل", Icons.Rounded.SwapHoriz),
    HISTORY("السجل", Icons.Rounded.History)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartCalcApp() {
    val context = LocalContext.current
    val store = remember { HistoryStore(context) }

    var darkTheme by remember { mutableStateOf(store.loadDarkTheme()) }
    var useDegrees by remember { mutableStateOf(store.loadUseDegrees()) }
    var selectedTab by remember { mutableStateOf(AppTab.CALC) }
    var calcExpression by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(store.loadHistory()) }
    var currencyRates by remember { mutableStateOf(store.loadCurrencyRates()) }

    val welcomeMessage = remember {
        ChatMessage(
            id = "welcome",
            isUser = false,
            text = "مرحباً بك في المساعد الرياضي الذكي!\nأعمل محلياً بالكامل بدون إنترنت. اكتب أي مسألة بالعربية مثل:\n• احسب خصم 15% من 250000\n• 2x + 5 = 15 أو x^2 - 5x + 6 = 0\n• حول 100 دولار إلى دينار عراقي\n• مساحة دائرة نصف قطرها 7"
        )
    }

    var chatMessages by remember { mutableStateOf(listOf(welcomeMessage)) }

    fun addHistory(expression: String, result: String, category: HistoryCategory, summary: String = "") {
        val entry = HistoryItem(
            id = UUID.randomUUID().toString(),
            expression = expression,
            result = result,
            category = category,
            timestamp = System.currentTimeMillis(),
            summary = summary
        )
        val updated = listOf(entry) + history
        history = updated
        store.saveHistory(updated)
    }

    fun sendAiPrompt(prompt: String) {
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            text = prompt,
            isUser = true
        )
        val solution = SmartAiEngine.solve(prompt, useDegrees, currencyRates)
        val botMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            text = solution.result,
            isUser = false,
            solution = solution
        )
        chatMessages = chatMessages + userMsg + botMsg
        if (solution.isSuccess && solution.result.isNotBlank()) {
            addHistory(prompt, solution.result, solution.category, solution.summary)
        }
    }

    SmartCalcTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = { Text("حاسبتي الذكية") },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        actions = {
                            IconButton(
                                onClick = {
                                    darkTheme = !darkTheme
                                    store.saveDarkTheme(darkTheme)
                                }
                            ) {
                                Icon(
                                    imageVector = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = "تبديل المظهر"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        AppTab.CALC -> CalculatorScreen(
                            expression = calcExpression,
                            onExpressionChange = { calcExpression = it },
                            useDegrees = useDegrees,
                            onToggleDegrees = {
                                useDegrees = !useDegrees
                                store.saveUseDegrees(useDegrees)
                            },
                            onSaveCalculation = { expr, res ->
                                addHistory(expr, res, HistoryCategory.CALCULATOR)
                            },
                            onExplainWithAi = { expr ->
                                selectedTab = AppTab.AI
                                sendAiPrompt(expr)
                            }
                        )
                        AppTab.AI -> AiAssistantScreen(
                            messages = chatMessages,
                            onSendPrompt = { sendAiPrompt(it) },
                            onClearChat = { chatMessages = listOf(welcomeMessage) }
                        )
                        AppTab.CAMERA -> CameraOcrScreen(
                            useDegrees = useDegrees,
                            currencyRates = currencyRates,
                            onSaveScanResult = { q, r ->
                                addHistory(q, r, HistoryCategory.CAMERA)
                            }
                        )
                        AppTab.CONVERT -> ConverterScreen(
                            currencyRates = currencyRates,
                            onUpdateCurrencyRates = { updated ->
                                currencyRates = updated
                                store.saveCurrencyRates(updated)
                            },
                            onSaveConversion = { expr, res ->
                                addHistory(expr, res, HistoryCategory.CONVERSION)
                            }
                        )
                        AppTab.HISTORY -> HistoryScreen(
                            history = history,
                            onSelectItem = { item ->
                                when (item.category) {
                                    HistoryCategory.CALCULATOR -> {
                                        calcExpression = item.expression
                                        selectedTab = AppTab.CALC
                                    }
                                    HistoryCategory.CONVERSION -> {
                                        selectedTab = AppTab.CONVERT
                                    }
                                    else -> {
                                        selectedTab = AppTab.AI
                                        sendAiPrompt(item.expression)
                                    }
                                }
                            },
                            onDeleteItem = { id ->
                                val updated = history.filterNot { it.id == id }
                                history = updated
                                store.saveHistory(updated)
                            },
                            onClearAll = {
                                history = emptyList()
                                store.saveHistory(emptyList())
                            }
                        )
                    }
                }
            }
        }
    }
}
