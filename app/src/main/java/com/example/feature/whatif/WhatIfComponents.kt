package com.example.feature.whatif

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.data.local.WhatIfBranchEntity
import com.example.data.local.WhatIfScenarioEntity

@Composable
fun WhatIfTrajectoryChart(
    pointsA: List<Pair<Int, Double>>,
    pointsB: List<Pair<Int, Double>>,
    labelA: String,
    labelB: String,
    colorA: Color,
    colorB: Color,
    formatValue: (Double) -> String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val allValues = (pointsA.map { it.second } + pointsB.map { it.second }).ifEmpty { listOf(0.0) }
    val minVal = allValues.min()
    val maxVal = allValues.max()
    val pad = ((maxVal - minVal) * 0.1).coerceAtLeast(1.0)
    val lo = minVal - pad
    val hi = maxVal + pad
    val span = (hi - lo).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(colorA))
                    Text(labelA, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(colorB))
                    Text(labelB, style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                }
            }
            Text(
                text = "${formatValue(minVal)} .. ${formatValue(maxVal)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                color = tokens.textMuted
            )
        }

        val gridColor = tokens.cardBorder.copy(alpha = 0.55f)
        val dangerZero = tokens.danger.copy(alpha = 0.5f)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp)
        ) {
            val leftPad = 10.dp.toPx()
            val rightPad = 10.dp.toPx()
            val topPad = 10.dp.toPx()
            val bottomPad = 10.dp.toPx()
            val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            fun toY(v: Double): Float {
                val norm = ((v - lo) / span).toFloat().coerceIn(0f, 1f)
                return size.height - bottomPad - norm * usableH
            }

            // Grid lines
            drawLine(gridColor, Offset(leftPad, topPad + usableH * 0.25f), Offset(size.width - rightPad, topPad + usableH * 0.25f), 1f)
            drawLine(gridColor, Offset(leftPad, topPad + usableH * 0.5f), Offset(size.width - rightPad, topPad + usableH * 0.5f), 1f)
            drawLine(gridColor, Offset(leftPad, topPad + usableH * 0.75f), Offset(size.width - rightPad, topPad + usableH * 0.75f), 1f)

            if (0.0 in lo..hi) {
                val zeroY = toY(0.0)
                drawLine(
                    color = dangerZero,
                    start = Offset(leftPad, zeroY),
                    end = Offset(size.width - rightPad, zeroY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }

            val maxIdx = maxOf(pointsA.maxOfOrNull { it.first } ?: 1, pointsB.maxOfOrNull { it.first } ?: 1, 1)

            fun buildPath(pts: List<Pair<Int, Double>>): Path {
                return Path().apply {
                    pts.forEachIndexed { idx, (m, v) ->
                        val x = leftPad + (m.toFloat() / maxIdx.toFloat()) * usableW
                        val y = toY(v)
                        if (idx == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
            }

            if (pointsA.size >= 2) {
                drawPath(
                    path = buildPath(pointsA),
                    color = colorA,
                    style = Stroke(
                        width = 3.5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    )
                )
            }
            if (pointsB.size >= 2) {
                drawPath(
                    path = buildPath(pointsB),
                    color = colorB,
                    style = Stroke(
                        width = 5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                val last = pointsB.last()
                val lx = leftPad + (last.first.toFloat() / maxIdx.toFloat()) * usableW
                val ly = toY(last.second)
                drawCircle(color = colorB.copy(alpha = 0.25f), radius = 12f, center = Offset(lx, ly))
                drawCircle(color = colorB, radius = 6f, center = Offset(lx, ly))
            }
        }
    }
}

@Composable
fun WhatIfMetricBadge(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.cardSurfaceElevated,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoTabularFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun WhatIfScenarioEditorDialog(
    initialScenario: WhatIfScenarioEntity?,
    currentNetRubBalance: Double,
    onDismiss: () -> Unit,
    onSave: (WhatIfScenarioEntity) -> Unit
) {
    val tokens = LocalMcTheme.current
    val isEditing = initialScenario != null

    var title by remember(initialScenario) { mutableStateOf(initialScenario?.title.orEmpty()) }
    var description by remember(initialScenario) { mutableStateOf(initialScenario?.description.orEmpty()) }
    var horizonText by remember(initialScenario) { mutableStateOf((initialScenario?.horizonMonths ?: 12).toString()) }
    var initialMoneyText by remember(initialScenario) {
        mutableStateOf((initialScenario?.initialMoney?.toInt() ?: 0).toString())
    }
    var monthlyDeltaText by remember(initialScenario) {
        mutableStateOf((initialScenario?.baselineMonthlyMoneyDelta?.toInt() ?: 20000).toString())
    }
    var freeTimeText by remember(initialScenario) {
        mutableStateOf((initialScenario?.freeTimeHoursPerWeek?.toInt() ?: 24).toString())
    }
    var energyText by remember(initialScenario) {
        mutableStateOf((initialScenario?.baselineEnergyPercent ?: 70).toString())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEditing) "Редактировать сценарий" else "Новый сценарий What If")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название сценария") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatif_scenario_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Контекст или гипотеза") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = initialMoneyText,
                        onValueChange = { initialMoneyText = filterSignedNumber(it) },
                        label = { Text("Старт. баланс ₽") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = horizonText,
                        onValueChange = { horizonText = it.filter(Char::isDigit) },
                        label = { Text("Горизонт (мес)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                GlassChip(
                    label = "Подставить текущий ₽ баланс (${WhatIfSimulatorEngine.formatRub(currentNetRubBalance)})",
                    selected = false,
                    onClick = { initialMoneyText = currentNetRubBalance.toInt().toString() }
                )
                OutlinedTextField(
                    value = monthlyDeltaText,
                    onValueChange = { monthlyDeltaText = filterSignedNumber(it) },
                    label = { Text("Базовый поток в мес (доход − расход) ₽") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = freeTimeText,
                        onValueChange = { freeTimeText = filterUnsignedDecimal(it) },
                        label = { Text("Своб. время ч/нед") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = energyText,
                        onValueChange = { energyText = it.filter(Char::isDigit) },
                        label = { Text("Энергия (%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Эти числа используются как «Допущения пользователя» для детерминированного расчёта без случайных коэффициентов.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val horizon = (horizonText.toIntOrNull() ?: 12).coerceIn(1, 60)
                    val initMoney = initialMoneyText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val monthly = monthlyDeltaText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val freeH = (freeTimeText.replace(',', '.').toDoubleOrNull() ?: 24.0).coerceIn(0.0, 112.0)
                    val energy = (energyText.toIntOrNull() ?: 70).coerceIn(5, 100)

                    val entity = if (initialScenario != null) {
                        initialScenario.copy(
                            title = title.trim(),
                            description = description.trim(),
                            horizonMonths = horizon,
                            initialMoney = initMoney,
                            baselineMonthlyMoneyDelta = monthly,
                            freeTimeHoursPerWeek = freeH,
                            baselineEnergyPercent = energy,
                            updatedAtMillis = now
                        )
                    } else {
                        WhatIfScenarioEntity(
                            title = title.trim(),
                            description = description.trim(),
                            horizonMonths = horizon,
                            initialMoney = initMoney,
                            baselineMonthlyMoneyDelta = monthly,
                            freeTimeHoursPerWeek = freeH,
                            baselineEnergyPercent = energy,
                            createdAtMillis = now,
                            updatedAtMillis = now
                        )
                    }
                    onSave(entity)
                },
                modifier = Modifier.testTag("whatif_scenario_save_button")
            ) {
                Text(if (isEditing) "Сохранить" else "Создать")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
fun WhatIfBranchEditorDialog(
    scenarioId: Long,
    initialBranch: WhatIfBranchEntity?,
    availableDependencies: List<WhatIfBranchEntity>,
    onDismiss: () -> Unit,
    onSave: (WhatIfBranchEntity) -> Unit
) {
    val isEditing = initialBranch != null
    var title by remember(initialBranch) { mutableStateOf(initialBranch?.title.orEmpty()) }
    var notes by remember(initialBranch) { mutableStateOf(initialBranch?.notes.orEmpty()) }
    var startMonthText by remember(initialBranch) { mutableStateOf((initialBranch?.startMonth ?: 1).toString()) }
    var durationText by remember(initialBranch) { mutableStateOf((initialBranch?.durationMonths ?: 6).toString()) }
    var oneTimeText by remember(initialBranch) { mutableStateOf((initialBranch?.oneTimeMoneyDelta?.toInt() ?: 0).toString()) }
    var monthlyText by remember(initialBranch) { mutableStateOf((initialBranch?.monthlyMoneyDelta?.toInt() ?: 0).toString()) }
    var hoursText by remember(initialBranch) { mutableStateOf((initialBranch?.weeklyTimeHoursDelta?.toInt() ?: 0).toString()) }
    var energyText by remember(initialBranch) { mutableStateOf((initialBranch?.energyDeltaPercent ?: 0).toString()) }
    var minMoneyText by remember(initialBranch) {
        mutableStateOf(initialBranch?.requiredMinMoney?.toInt()?.toString().orEmpty())
    }
    var dependsOnId by remember(initialBranch) { mutableStateOf(initialBranch?.dependsOnBranchId) }

    val depCandidates = remember(availableDependencies, initialBranch) {
        availableDependencies.filter { it.scenarioId == scenarioId && it.id != initialBranch?.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEditing) "Редактировать ветку" else "Новое событие-ветка")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название решения / события") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatif_branch_title_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Условия и детали (необязательно)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startMonthText,
                        onValueChange = { startMonthText = it.filter(Char::isDigit) },
                        label = { Text("Старт (мес)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter(Char::isDigit) },
                        label = { Text("Длит. (0 = пост.)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = oneTimeText,
                        onValueChange = { oneTimeText = filterSignedNumber(it) },
                        label = { Text("Разовый сдвиг ₽") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = monthlyText,
                        onValueChange = { monthlyText = filterSignedNumber(it) },
                        label = { Text("В месяц ± ₽") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = filterSignedNumber(it) },
                        label = { Text("Время ± ч/нед") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = energyText,
                        onValueChange = { energyText = filterSignedNumber(it) },
                        label = { Text("Энергия ± %") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = minMoneyText,
                    onValueChange = { minMoneyText = filterSignedNumber(it) },
                    label = { Text("Порог капитала для старта ₽ (опционально)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (depCandidates.isNotEmpty()) {
                    Text(
                        text = "Зависимость (после какой ветки возможна):",
                        style = MaterialTheme.typography.labelMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "dep_none") {
                            GlassChip(
                                label = "Нет",
                                selected = dependsOnId == null,
                                onClick = { dependsOnId = null }
                            )
                        }
                        items(depCandidates, key = { it.id }) { dep ->
                            GlassChip(
                                label = dep.title,
                                selected = dependsOnId == dep.id,
                                onClick = { dependsOnId = dep.id }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val branch = WhatIfBranchEntity(
                        id = initialBranch?.id ?: 0L,
                        scenarioId = scenarioId,
                        title = title.trim(),
                        notes = notes.trim(),
                        isEnabled = initialBranch?.isEnabled ?: true,
                        startMonth = (startMonthText.toIntOrNull() ?: 1).coerceIn(1, 60),
                        durationMonths = (durationText.toIntOrNull() ?: 6).coerceIn(0, 60),
                        oneTimeMoneyDelta = oneTimeText.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        monthlyMoneyDelta = monthlyText.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        weeklyTimeHoursDelta = hoursText.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        energyDeltaPercent = (energyText.toIntOrNull() ?: 0).coerceIn(-100, 100),
                        dependsOnBranchId = dependsOnId,
                        requiredMinMoney = minMoneyText.trim().takeIf { it.isNotEmpty() }
                            ?.replace(',', '.')
                            ?.toDoubleOrNull()
                    )
                    onSave(branch)
                },
                modifier = Modifier.testTag("whatif_branch_save_button")
            ) {
                Text(if (isEditing) "Сохранить" else "Добавить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

private fun filterSignedNumber(raw: String): String {
    return raw.filterIndexed { idx, c ->
        c.isDigit() || c == '.' || c == ',' || (c == '-' && idx == 0)
    }
}

private fun filterUnsignedDecimal(raw: String): String {
    return raw.filter { c -> c.isDigit() || c == '.' || c == ',' }
}
