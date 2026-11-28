package com.example.feature.whatif

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.ModernSlider
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.data.local.WhatIfBranchEntity
import com.example.data.local.WhatIfScenarioEntity

@Composable
fun WhatIfScreen(
    scenarios: List<WhatIfScenarioEntity>,
    branches: List<WhatIfBranchEntity>,
    currentNetRubBalance: Double,
    onUpsertScenario: (WhatIfScenarioEntity, onCreated: ((Long) -> Unit)?) -> Unit,
    onDeleteScenario: (WhatIfScenarioEntity) -> Unit,
    onUpsertBranch: (WhatIfBranchEntity) -> Unit,
    onDeleteBranch: (WhatIfBranchEntity) -> Unit,
    onToggleBranch: (WhatIfBranchEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current

    var selectedScenarioId by remember { mutableLongStateOf(-1L) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Симуляция, 1 = Ветки, 2 = Сравнение

    var showScenarioDialog by remember { mutableStateOf(false) }
    var editingScenario by remember { mutableStateOf<WhatIfScenarioEntity?>(null) }
    var pendingDeleteScenario by remember { mutableStateOf<WhatIfScenarioEntity?>(null) }

    var showBranchDialog by remember { mutableStateOf(false) }
    var editingBranch by remember { mutableStateOf<WhatIfBranchEntity?>(null) }

    // Live interactive sliders (ephemeral sandbox offsets)
    var moneyOffset by remember { mutableFloatStateOf(0f) }
    var hoursOffset by remember { mutableFloatStateOf(0f) }
    var energyOffset by remember { mutableIntStateOf(0) }
    var horizonOverride by remember { mutableIntStateOf(0) }

    LaunchedEffect(scenarios) {
        if (scenarios.isEmpty()) {
            selectedScenarioId = -1L
        } else if (scenarios.none { it.id == selectedScenarioId }) {
            selectedScenarioId = scenarios.first().id
        }
    }

    val activeScenario = remember(scenarios, selectedScenarioId) {
        scenarios.firstOrNull { it.id == selectedScenarioId } ?: scenarios.firstOrNull()
    }

    LaunchedEffect(activeScenario?.id) {
        moneyOffset = 0f
        hoursOffset = 0f
        energyOffset = 0
        horizonOverride = activeScenario?.horizonMonths ?: 12
    }

    val activeBranches = remember(branches, activeScenario?.id) {
        if (activeScenario == null) emptyList()
        else branches.filter { it.scenarioId == activeScenario.id }
            .sortedWith(compareBy<WhatIfBranchEntity> { it.startMonth }.thenBy { it.id })
    }

    val simResult = remember(activeScenario, activeBranches, moneyOffset, hoursOffset, energyOffset, horizonOverride) {
        activeScenario?.let { sc ->
            WhatIfSimulatorEngine.simulate(
                scenario = sc,
                branches = activeBranches,
                tweaks = WhatIfLiveTweaks(
                    horizonMonthsOverride = horizonOverride.takeIf { it > 0 } ?: sc.horizonMonths,
                    monthlyMoneyDeltaOffset = moneyOffset.toDouble(),
                    extraWeeklyHoursOffset = hoursOffset.toDouble(),
                    energyOffsetPercent = energyOffset
                )
            )
        }
    }

    var compareAId by remember(scenarios) { mutableLongStateOf(scenarios.firstOrNull()?.id ?: -1L) }
    var compareBId by remember(scenarios) { mutableLongStateOf(scenarios.getOrNull(1)?.id ?: scenarios.firstOrNull()?.id ?: -1L) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "whatif_header") {
            SectionHeader(
                title = "What If",
                subtitle = "Эксперимент · Детерминированный офлайн-симулятор сценариев",
                trailing = {
                    GlassChip(
                        label = "+ Сценарий",
                        selected = true,
                        onClick = {
                            editingScenario = null
                            showScenarioDialog = true
                        },
                        modifier = Modifier.testTag("whatif_new_scenario_button")
                    )
                }
            )
        }

        if (scenarios.isEmpty()) {
            item(key = "whatif_empty") {
                EmptyStateCard(
                    icon = McIcons.WhatIf,
                    title = "Нет сохранённых сценариев",
                    description = "Создайте сценарий, задайте стартовые ресурсы и события-ветки, чтобы рассчитать будущую траекторию денег, времени и энергии без интернета.",
                    actionLabel = "Создать первый сценарий",
                    onAction = {
                        editingScenario = null
                        showScenarioDialog = true
                    }
                )
            }
        } else if (activeScenario != null && simResult != null) {
            item(key = "whatif_scenarios_bar") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(scenarios, key = { it.id }) { sc ->
                        GlassChip(
                            label = sc.title,
                            selected = sc.id == activeScenario.id,
                            onClick = { selectedScenarioId = sc.id }
                        )
                    }
                }
            }

            item(key = "whatif_subtabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassChip(
                            label = "Симуляция",
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            modifier = Modifier.testTag("whatif_tab_simulation")
                        )
                        GlassChip(
                            label = "Ветки (${activeBranches.size})",
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            modifier = Modifier.testTag("whatif_tab_branches")
                        )
                        GlassChip(
                            label = "Сравнение",
                            selected = activeTab == 2,
                            onClick = { activeTab = 2 },
                            modifier = Modifier.testTag("whatif_tab_compare")
                        )
                    }
                    Row {
                        IconButton(
                            onClick = {
                                editingScenario = activeScenario
                                showScenarioDialog = true
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Редактировать сценарий", tint = tokens.textSecondary)
                        }
                        IconButton(
                            onClick = { pendingDeleteScenario = activeScenario },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить сценарий", tint = tokens.textMuted)
                        }
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    item(key = "whatif_kpis") {
                        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (activeScenario.description.isNotBlank()) {
                                    Text(
                                        text = activeScenario.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WhatIfMetricBadge(
                                        label = "Итог (${simResult.horizonMonths} мес)",
                                        value = WhatIfSimulatorEngine.formatRub(simResult.finalMoney),
                                        valueColor = if (simResult.finalMoney >= 0) tokens.accent else tokens.danger,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WhatIfMetricBadge(
                                        label = "Разница с базой",
                                        value = WhatIfSimulatorEngine.formatSignedRub(simResult.moneyDeltaVsBaseline),
                                        valueColor = if (simResult.moneyDeltaVsBaseline >= 0) tokens.success else tokens.danger,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WhatIfMetricBadge(
                                        label = "Своб. время (ср)",
                                        value = "${"%.1f".format(simResult.avgFreeHours)} ч/нед",
                                        valueColor = if (simResult.minFreeHours < 0) tokens.danger else tokens.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WhatIfMetricBadge(
                                        label = "Энергия (финал / мин)",
                                        value = "${simResult.finalEnergy}% / ${simResult.minEnergy}%",
                                        valueColor = if (simResult.minEnergy <= 20) tokens.danger else tokens.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "whatif_money_chart") {
                        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Траектория капитала (₽)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                WhatIfTrajectoryChart(
                                    pointsA = simResult.points.map { it.monthIndex to it.baselineMoney },
                                    pointsB = simResult.points.map { it.monthIndex to it.scenarioMoney },
                                    labelA = "Базовый путь",
                                    labelB = "What If",
                                    colorA = tokens.textMuted,
                                    colorB = tokens.accent,
                                    formatValue = WhatIfSimulatorEngine::formatRub
                                )
                            }
                        }
                    }

                    item(key = "whatif_energy_chart") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Энергия по месяцам (%)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                WhatIfTrajectoryChart(
                                    pointsA = simResult.points.map { it.monthIndex to it.baselineEnergy.toDouble() },
                                    pointsB = simResult.points.map { it.monthIndex to it.scenarioEnergy.toDouble() },
                                    labelA = "База (%)",
                                    labelB = "С нагрузкой веток",
                                    colorA = tokens.textMuted,
                                    colorB = tokens.success,
                                    formatValue = { "${it.toInt()}%" }
                                )
                            }
                        }
                    }

                    item(key = "whatif_tweaks") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Быстрая подстройка («а что если…»)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                    TextButton(
                                        onClick = {
                                            moneyOffset = 0f
                                            hoursOffset = 0f
                                            energyOffset = 0
                                            horizonOverride = activeScenario.horizonMonths
                                        }
                                    ) { Text("Сбросить", color = tokens.accent) }
                                }
                                Text(
                                    text = "Горизонт: ${horizonOverride.coerceIn(1, 60)} мес",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = horizonOverride.coerceIn(1, 60).toFloat(),
                                    onValueChange = { horizonOverride = it.toInt().coerceIn(1, 60) },
                                    valueRange = 1f..60f
                                )
                                Text(
                                    text = "Сдвиг потока: ${WhatIfSimulatorEngine.formatSignedRub(moneyOffset.toDouble())}/мес",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = moneyOffset,
                                    onValueChange = { moneyOffset = ((it / 1000f).toInt() * 1000).toFloat() },
                                    valueRange = -100000f..100000f
                                )
                                Text(
                                    text = "Сдвиг свободного времени: ${if (hoursOffset >= 0) "+" else ""}${hoursOffset.toInt()} ч/нед",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = hoursOffset,
                                    onValueChange = { hoursOffset = it.toInt().toFloat() },
                                    valueRange = -30f..30f
                                )
                                Text(
                                    text = "Сдвиг энергии: ${if (energyOffset >= 0) "+" else ""}$energyOffset%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = energyOffset.toFloat(),
                                    onValueChange = { energyOffset = it.toInt() },
                                    valueRange = -50f..30f
                                )
                            }
                        }
                    }

                    if (simResult.warnings.isNotEmpty()) {
                        item(key = "whatif_warnings") {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = tokens.danger)
                                        Text(
                                            text = "Узкие места и риски (${simResult.warnings.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.danger
                                        )
                                    }
                                    simResult.warnings.forEach { w ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = tokens.danger.copy(alpha = 0.12f),
                                            border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = w.title,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    color = tokens.danger
                                                )
                                                Text(
                                                    text = w.detail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "whatif_exact_calculations") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Точные расчёты",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.accent
                                )
                                simResult.exactCalculations.forEach { line ->
                                    Text(
                                        text = "• $line",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoTabularFontFamily),
                                        color = tokens.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    item(key = "whatif_user_assumptions") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Допущения пользователя",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textSecondary
                                )
                                simResult.userAssumptions.forEach { line ->
                                    Text(
                                        text = "• $line",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // TAB 1: BRANCHES
                1 -> {
                    item(key = "whatif_add_branch_row") {
                        GlassButton(
                            text = "Добавить ветку событий",
                            icon = Icons.Rounded.Add,
                            onClick = {
                                editingBranch = null
                                showBranchDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("whatif_add_branch_button")
                        )
                    }
                    if (activeBranches.isEmpty()) {
                        item(key = "whatif_no_branches") {
                            EmptyStateCard(
                                icon = McIcons.WhatIf,
                                title = "Веток пока нет",
                                description = "Добавьте решения или события (например: смена работы, переезд, обучение, запуск проекта), чтобы увидеть их влияние на базовую линию."
                            )
                        }
                    } else {
                        items(activeBranches, key = { it.id }) { br ->
                            val status = simResult.branchStatuses[br.id]
                            GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = br.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = tokens.textPrimary
                                            )
                                            val durLabel = if (br.durationMonths <= 0) "до конца горизонта" else "${br.durationMonths} мес"
                                            Text(
                                                text = "Старт: ${br.startMonth} мес · Длительность: $durLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textSecondary
                                            )
                                        }
                                        Switch(
                                            checked = br.isEnabled,
                                            onCheckedChange = { onToggleBranch(br) },
                                            modifier = Modifier.testTag("whatif_branch_switch_${br.id}")
                                        )
                                    }

                                    if (br.notes.isNotBlank()) {
                                        Text(br.notes, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    }

                                    Text(
                                        text = buildString {
                                            append("Разово: ${WhatIfSimulatorEngine.formatSignedRub(br.oneTimeMoneyDelta)}")
                                            append(" · Мес: ${WhatIfSimulatorEngine.formatSignedRub(br.monthlyMoneyDelta)}")
                                            append(" · Время: ${if (br.weeklyTimeHoursDelta >= 0) "+" else ""}${"%.1f".format(br.weeklyTimeHoursDelta)} ч")
                                            append(" · Энергия: ${if (br.energyDeltaPercent >= 0) "+" else ""}${br.energyDeltaPercent}%")
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                                        color = tokens.textPrimary
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val isBlocked = status?.isBlocked == true
                                        Text(
                                            text = status?.statusLabel ?: if (br.isEnabled) "Активна" else "Выключена",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when {
                                                isBlocked -> tokens.danger
                                                !br.isEnabled -> tokens.textMuted
                                                else -> tokens.accent
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingBranch = br
                                                    showBranchDialog = true
                                                },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Редактировать", tint = tokens.textSecondary)
                                            }
                                            IconButton(
                                                onClick = { onDeleteBranch(br) },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 2: COMPARE
                else -> {
                    item(key = "whatif_baseline_compare") {
                        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Базовый курс vs Ветки «${activeScenario.title}»",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "База через ${simResult.horizonMonths} мес: ${WhatIfSimulatorEngine.formatRub(simResult.baselineFinalMoney)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoTabularFontFamily),
                                    color = tokens.textSecondary
                                )
                                Text(
                                    text = "С ветками What If: ${WhatIfSimulatorEngine.formatRub(simResult.finalMoney)} (${WhatIfSimulatorEngine.formatSignedRub(simResult.moneyDeltaVsBaseline)})",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoTabularFontFamily, fontWeight = FontWeight.Bold),
                                    color = if (simResult.moneyDeltaVsBaseline >= 0) tokens.success else tokens.danger
                                )
                            }
                        }
                    }

                    if (scenarios.size >= 2) {
                        item(key = "whatif_ab_compare") {
                            val scA = scenarios.firstOrNull { it.id == compareAId } ?: scenarios[0]
                            val scB = scenarios.firstOrNull { it.id == compareBId } ?: scenarios[1]
                            val comparison = remember(scA, scB, branches) {
                                WhatIfSimulatorEngine.compareScenarios(scA, branches, scB, branches)
                            }
                            GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Сравнение сценариев A и B", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                    Text("Сценарий A:", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(scenarios, key = { "cmpA_${it.id}" }) { sc ->
                                            GlassChip(sc.title, scA.id == sc.id, { compareAId = sc.id })
                                        }
                                    }
                                    Text("Сценарий B:", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(scenarios, key = { "cmpB_${it.id}" }) { sc ->
                                            GlassChip(sc.title, scB.id == sc.id, { compareBId = sc.id })
                                        }
                                    }

                                    WhatIfTrajectoryChart(
                                        pointsA = comparison.resultA.points.map { it.monthIndex to it.scenarioMoney },
                                        pointsB = comparison.resultB.points.map { it.monthIndex to it.scenarioMoney },
                                        labelA = scA.title,
                                        labelB = scB.title,
                                        colorA = tokens.textSecondary,
                                        colorB = tokens.accent,
                                        formatValue = WhatIfSimulatorEngine::formatRub
                                    )

                                    Text(
                                        text = "Разница B − A по капиталу: ${WhatIfSimulatorEngine.formatSignedRub(comparison.finalMoneyDiffBMinusA)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoTabularFontFamily, fontWeight = FontWeight.Bold),
                                        color = if (comparison.finalMoneyDiffBMinusA >= 0) tokens.success else tokens.danger
                                    )
                                    Text(
                                        text = "Разница по ср. времени: ${if (comparison.avgFreeHoursDiffBMinusA >= 0) "+" else ""}${"%.1f".format(comparison.avgFreeHoursDiffBMinusA)} ч/нед · Энергия: ${if (comparison.finalEnergyDiffBMinusA >= 0) "+" else ""}${comparison.finalEnergyDiffBMinusA}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "whatif_need_two") {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Создайте второй сценарий («+ Сценарий»), чтобы сравнивать два разных пути развития на одном графике.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScenarioDialog) {
        WhatIfScenarioEditorDialog(
            initialScenario = editingScenario,
            currentNetRubBalance = currentNetRubBalance,
            onDismiss = { showScenarioDialog = false },
            onSave = { scenario ->
                onUpsertScenario(scenario) { createdId ->
                    if (createdId > 0L) selectedScenarioId = createdId
                }
                showScenarioDialog = false
                editingScenario = null
            }
        )
    }

    pendingDeleteScenario?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteScenario = null },
            title = { Text("Удалить сценарий?") },
            text = { Text("Сценарий «${target.title}» и все его ветки будут удалены.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteScenario(target)
                        pendingDeleteScenario = null
                    }
                ) { Text("Удалить", color = tokens.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteScenario = null }) { Text("Отмена") }
            }
        )
    }

    if (showBranchDialog && activeScenario != null) {
        WhatIfBranchEditorDialog(
            scenarioId = activeScenario.id,
            initialBranch = editingBranch,
            availableDependencies = activeBranches,
            onDismiss = { showBranchDialog = false },
            onSave = { branch ->
                onUpsertBranch(branch)
                showBranchDialog = false
                editingBranch = null
            }
        )
    }
}
