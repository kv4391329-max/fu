package com.example.feature.finance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.model.DefaultExpenseCategories
import com.example.core.model.DefaultIncomeCategories
import com.example.data.local.FinanceTransactionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun FinanceScreen(
    transactions: List<FinanceTransactionEntity>,
    customCategories: Set<String>,
    hideBalance: Boolean,
    onToggleHideBalance: () -> Unit,
    onUpsertTransaction: (FinanceTransactionEntity) -> Unit,
    onDeleteTransaction: (FinanceTransactionEntity) -> Unit,
    onAddCustomCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }

    var typeFilter by remember { mutableIntStateOf(0) } // 0 = Все, 1 = Расходы, 2 = Доходы
    var periodFilter by remember { mutableIntStateOf(2) } // 0 = Сегодня, 1 = 7 дней, 2 = Месяц, 3 = Всё
    var currencyFilter by remember { mutableStateOf("RUB") } // "RUB", "USD", "ALL"
    var showAddDialog by remember { mutableStateOf(false) }
    var dialogInitialIncome by remember { mutableStateOf(false) }
    var newCategoryDraft by remember { mutableStateOf("") }

    val allExpenseCategories = remember(customCategories) {
        (DefaultExpenseCategories.defaults + customCategories.sorted()).distinct()
    }
    val allIncomeCategories = remember(customCategories) {
        (DefaultIncomeCategories.defaults + customCategories.sorted()).distinct()
    }

    val rubBalance = remember(transactions) {
        transactions.filter { it.currency == "RUB" }.sumOf { if (it.isIncome) it.amount else -it.amount }
    }
    val usdBalance = remember(transactions) {
        transactions.filter { it.currency == "USD" }.sumOf { if (it.isIncome) it.amount else -it.amount }
    }

    val periodStartMillis = remember(periodFilter, today) {
        when (periodFilter) {
            0 -> today.atStartOfDay(zone).toInstant().toEpochMilli()
            1 -> today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
            2 -> today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
            else -> 0L
        }
    }

    val periodTransactions = remember(transactions, periodStartMillis, currencyFilter) {
        transactions.filter { tx ->
            tx.timestampMillis >= periodStartMillis &&
                (currencyFilter == "ALL" || tx.currency == currencyFilter)
        }
    }

    val activeStatCurrency = if (currencyFilter == "USD") "USD" else "RUB"
    val activeCurrencySymbol = if (activeStatCurrency == "USD") "$" else "₽"

    val periodIncome = remember(periodTransactions, activeStatCurrency) {
        periodTransactions.filter { it.isIncome && it.currency == activeStatCurrency }.sumOf { it.amount }
    }
    val periodExpense = remember(periodTransactions, activeStatCurrency) {
        periodTransactions.filter { !it.isIncome && it.currency == activeStatCurrency }.sumOf { it.amount }
    }

    val categoryStats = remember(periodTransactions, typeFilter, activeStatCurrency) {
        val wantIncome = typeFilter == 2
        val target = periodTransactions.filter { tx ->
            tx.currency == activeStatCurrency && tx.isIncome == wantIncome
        }
        val total = target.sumOf { it.amount }.coerceAtLeast(1.0)
        target.groupBy { it.category.ifBlank { "Без категории" } }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                Triple(cat, sum, (sum / total).toFloat().coerceIn(0f, 1f))
            }
            .sortedByDescending { it.second }
    }

    val displayedTransactions = remember(periodTransactions, typeFilter) {
        when (typeFilter) {
            1 -> periodTransactions.filter { !it.isIncome }
            2 -> periodTransactions.filter { it.isIncome }
            else -> periodTransactions
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "fin_header") {
            SectionHeader(
                title = "Финансы",
                subtitle = "Доходы, расходы, категории и статистика"
            )
        }

        // Balance Hero Card
        item(key = "fin_balance_hero") {
            GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Общий баланс", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                            Text(
                                text = if (hideBalance) "•••••• ₽" else "${"%.0f".format(rubBalance)} ₽",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = MonoTabularFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (hideBalance) "•••• $" else "${"%.0f".format(usdBalance)} $",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoTabularFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = tokens.accent
                            )
                        }
                        IconButton(
                            onClick = onToggleHideBalance,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("finance_hide_balance_button")
                        ) {
                            Icon(
                                imageVector = if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (hideBalance) "Показать баланс" else "Скрыть баланс",
                                tint = tokens.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassButton(
                            text = "Расход",
                            icon = Icons.Rounded.Add,
                            primary = true,
                            onClick = {
                                dialogInitialIncome = false
                                showAddDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("finance_add_expense_button")
                        )
                        GlassButton(
                            text = "Доход",
                            icon = Icons.Rounded.Add,
                            primary = false,
                            onClick = {
                                dialogInitialIncome = true
                                showAddDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("finance_add_income_button")
                        )
                    }
                }
            }
        }

        // Period & Currency Filters
        item(key = "fin_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { GlassChip(label = "Сегодня", selected = periodFilter == 0, onClick = { periodFilter = 0 }) }
                    item { GlassChip(label = "7 дней", selected = periodFilter == 1, onClick = { periodFilter = 1 }) }
                    item { GlassChip(label = "Месяц", selected = periodFilter == 2, onClick = { periodFilter = 2 }) }
                    item { GlassChip(label = "Всё время", selected = periodFilter == 3, onClick = { periodFilter = 3 }) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { GlassChip(label = "Все", selected = typeFilter == 0, onClick = { typeFilter = 0 }) }
                    item { GlassChip(label = "Расходы", selected = typeFilter == 1, onClick = { typeFilter = 1 }) }
                    item { GlassChip(label = "Доходы", selected = typeFilter == 2, onClick = { typeFilter = 2 }) }
                    item { GlassChip(label = "RUB (₽)", selected = currencyFilter == "RUB", onClick = { currencyFilter = "RUB" }) }
                    item { GlassChip(label = "USD ($)", selected = currencyFilter == "USD", onClick = { currencyFilter = "USD" }) }
                    item { GlassChip(label = "Обе валюты", selected = currencyFilter == "ALL", onClick = { currencyFilter = "ALL" }) }
                }
            }
        }

        // Income vs Expense Summary & Category Breakdown Chart
        item(key = "fin_stats_card") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Статистика ($activeStatCurrency)",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        val net = periodIncome - periodExpense
                        Text(
                            text = "${if (net >= 0) "+" else ""}${"%.0f".format(net)} $activeCurrencySymbol",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MonoTabularFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (net >= 0) tokens.success else tokens.danger
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.success.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Доходы", style = MaterialTheme.typography.labelSmall, color = tokens.success)
                                Text(
                                    text = if (hideBalance) "••••" else "+${"%.0f".format(periodIncome)} $activeCurrencySymbol",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.success
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.danger.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Расходы", style = MaterialTheme.typography.labelSmall, color = tokens.danger)
                                Text(
                                    text = if (hideBalance) "••••" else "-${"%.0f".format(periodExpense)} $activeCurrencySymbol",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.danger
                                )
                            }
                        }
                    }

                    // Ratio Bar Canvas
                    val totalFlow = (periodIncome + periodExpense).coerceAtLeast(1.0)
                    val incomeShare = (periodIncome / totalFlow).toFloat().coerceIn(0f, 1f)
                    val incomeColor = tokens.success
                    val expenseColor = tokens.danger
                    val emptyTrackColor = tokens.cardBorder
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                    ) {
                        if (periodIncome + periodExpense <= 0.0) {
                            drawRect(color = emptyTrackColor)
                        } else {
                            val incW = size.width * incomeShare
                            if (incW > 0f) {
                                drawRect(color = incomeColor, topLeft = Offset.Zero, size = Size(incW, size.height))
                            }
                            if (incW < size.width) {
                                drawRect(color = expenseColor, topLeft = Offset(incW, 0f), size = Size(size.width - incW, size.height))
                            }
                        }
                    }

                    if (categoryStats.isNotEmpty()) {
                        Text(
                            text = if (typeFilter == 2) "Категории доходов" else "Категории расходов",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textSecondary
                        )
                        categoryStats.take(6).forEach { (cat, sum, pct) ->
                            val barColor = if (typeFilter == 2) tokens.success else tokens.accent
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(cat, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                                    Text(
                                        text = if (hideBalance) "${(pct * 100).toInt()}%" else "${"%.0f".format(sum)} $activeCurrencySymbol (${(pct * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                                        color = tokens.textSecondary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(tokens.cardBorder.copy(alpha = 0.45f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(pct.coerceAtLeast(0.03f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Category Manager
        item(key = "fin_categories_card") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Категории", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategoryDraft,
                            onValueChange = { newCategoryDraft = it },
                            label = { Text("Новая категория") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("finance_new_category_input")
                        )
                        GlassButton(
                            text = "Создать",
                            onClick = {
                                val trimmed = newCategoryDraft.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddCustomCategory(trimmed)
                                    newCategoryDraft = ""
                                }
                            },
                            modifier = Modifier.testTag("finance_add_category_button")
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allExpenseCategories) { cat ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = tokens.cardSurface,
                                border = BorderStroke(1.dp, tokens.cardBorder)
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "fin_list_header") {
            Text(
                text = "Операции (${displayedTransactions.size})",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary
            )
        }

        if (displayedTransactions.isEmpty()) {
            item(key = "fin_empty") {
                EmptyStateCard(
                    icon = McIcons.Finance,
                    title = "Операций за выбранный период нет",
                    description = "Добавьте доход или расход выше, чтобы вести баланс и статистику по категориям."
                )
            }
        } else {
            val fmt = DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale("ru"))
            items(displayedTransactions, key = { it.id }) { tx ->
                val dateStr = Instant.ofEpochMilli(tx.timestampMillis)
                    .atZone(zone)
                    .toLocalDateTime()
                    .format(fmt)
                val sign = if (tx.isIncome) "+" else "-"
                val currSym = if (tx.currency == "USD") "$" else "₽"
                val amountColor = if (tx.isIncome) tokens.success else tokens.textPrimary

                GlassCard(
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (tx.isIncome) tokens.success.copy(alpha = 0.16f)
                                    else tokens.danger.copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (tx.isIncome) Icons.Rounded.SouthWest else Icons.Rounded.NorthEast,
                                contentDescription = if (tx.isIncome) "Доход" else "Расход",
                                tint = if (tx.isIncome) tokens.success else tokens.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tx.category} · $dateStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (hideBalance) "•••" else "$sign${"%.0f".format(tx.amount)} $currSym",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoTabularFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = amountColor
                        )
                        IconButton(
                            onClick = { onDeleteTransaction(tx) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить операцию",
                                tint = tokens.textMuted
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var isIncome by remember(dialogInitialIncome) { mutableStateOf(dialogInitialIncome) }
        var currency by remember { mutableStateOf(if (currencyFilter == "USD") "USD" else "RUB") }
        var title by remember { mutableStateOf("") }
        var amountStr by remember { mutableStateOf("") }
        val catsForType = if (isIncome) allIncomeCategories else allExpenseCategories
        var selectedCat by remember(isIncome) { mutableStateOf(catsForType.first()) }
        var inlineNewCat by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isIncome) "Новый доход" else "Новый расход") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(label = "Расход", selected = !isIncome, onClick = { isIncome = false })
                        GlassChip(label = "Доход", selected = isIncome, onClick = { isIncome = true })
                        Spacer(modifier = Modifier.width(4.dp))
                        GlassChip(label = "₽", selected = currency == "RUB", onClick = { currency = "RUB" })
                        GlassChip(label = "$", selected = currency == "USD", onClick = { currency = "USD" })
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Название (напр. Кофе или Фриланс)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        label = { Text("Сумма ($currency)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Категория", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(catsForType) { c ->
                            GlassChip(
                                label = c,
                                selected = selectedCat == c,
                                onClick = { selectedCat = c }
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inlineNewCat,
                            onValueChange = { inlineNewCat = it },
                            label = { Text("Своя категория") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val t = inlineNewCat.trim()
                                if (t.isNotEmpty()) {
                                    onAddCustomCategory(t)
                                    selectedCat = t
                                    inlineNewCat = ""
                                }
                            }
                        ) { Text("+ ОK", color = tokens.accent) }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val amt = amountStr.replace(',', '.').toDoubleOrNull()
                        if (amt != null && amt > 0.0) {
                            onUpsertTransaction(
                                FinanceTransactionEntity(
                                    title = title.trim().ifBlank { selectedCat },
                                    amount = amt,
                                    currency = currency,
                                    isIncome = isIncome,
                                    category = selectedCat
                                )
                            )
                            showAddDialog = false
                        }
                    }
                ) { Text("Добавить") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Отмена") }
            }
        )
    }
}
