package com.example.feature.whatif

import com.example.data.local.WhatIfBranchEntity
import com.example.data.local.WhatIfScenarioEntity
import kotlin.math.roundToInt

enum class WhatIfRiskType {
    CASH_DEFICIT,
    TIME_OVERLOAD,
    ENERGY_BURNOUT,
    BLOCKED_BRANCH
}

data class WhatIfLiveTweaks(
    val horizonMonthsOverride: Int? = null,
    val monthlyMoneyDeltaOffset: Double = 0.0,
    val extraWeeklyHoursOffset: Double = 0.0,
    val energyOffsetPercent: Int = 0
)

data class WhatIfMonthPoint(
    val monthIndex: Int,
    val baselineMoney: Double,
    val scenarioMoney: Double,
    val baselineFreeHours: Double,
    val scenarioFreeHours: Double,
    val baselineEnergy: Int,
    val scenarioEnergy: Int,
    val activeBranchTitles: List<String>,
    val blockedBranchReasons: List<String>
)

data class WhatIfRiskWarning(
    val type: WhatIfRiskType,
    val monthIndex: Int,
    val title: String,
    val detail: String
)

data class WhatIfBranchStatus(
    val branchId: Long,
    val title: String,
    val activatedMonths: Int,
    val blockedMonths: Int,
    val statusLabel: String,
    val isBlocked: Boolean
)

data class WhatIfSimulationResult(
    val horizonMonths: Int,
    val points: List<WhatIfMonthPoint>,
    val baselineFinalMoney: Double,
    val finalMoney: Double,
    val moneyDeltaVsBaseline: Double,
    val minMoney: Double,
    val minMoneyMonth: Int,
    val avgFreeHours: Double,
    val minFreeHours: Double,
    val finalEnergy: Int,
    val minEnergy: Int,
    val branchStatuses: Map<Long, WhatIfBranchStatus>,
    val warnings: List<WhatIfRiskWarning>,
    val exactCalculations: List<String>,
    val userAssumptions: List<String>
)

data class WhatIfScenarioComparison(
    val resultA: WhatIfSimulationResult,
    val resultB: WhatIfSimulationResult,
    val finalMoneyDiffBMinusA: Double,
    val minMoneyDiffBMinusA: Double,
    val avgFreeHoursDiffBMinusA: Double,
    val finalEnergyDiffBMinusA: Int
)

object WhatIfSimulatorEngine {

    fun simulate(
        scenario: WhatIfScenarioEntity,
        branches: List<WhatIfBranchEntity>,
        tweaks: WhatIfLiveTweaks = WhatIfLiveTweaks()
    ): WhatIfSimulationResult {
        val horizon = (tweaks.horizonMonthsOverride ?: scenario.horizonMonths).coerceIn(1, 60)
        val scenarioBranches = branches
            .filter { it.scenarioId == scenario.id }
            .sortedWith(compareBy<WhatIfBranchEntity> { it.startMonth }.thenBy { it.id })
        val branchesById = scenarioBranches.associateBy { it.id }

        var baselineMoney = scenario.initialMoney
        var scenarioMoney = scenario.initialMoney
        val baseFreeHours = scenario.freeTimeHoursPerWeek
        val baseEnergy = scenario.baselineEnergyPercent.coerceIn(0, 100)

        val points = ArrayList<WhatIfMonthPoint>(horizon + 1)
        points += WhatIfMonthPoint(
            monthIndex = 0,
            baselineMoney = baselineMoney,
            scenarioMoney = scenarioMoney,
            baselineFreeHours = baseFreeHours,
            scenarioFreeHours = (baseFreeHours + tweaks.extraWeeklyHoursOffset),
            baselineEnergy = baseEnergy,
            scenarioEnergy = (baseEnergy + tweaks.energyOffsetPercent).coerceIn(0, 100),
            activeBranchTitles = emptyList(),
            blockedBranchReasons = emptyList()
        )

        val oneTimeAppliedIds = HashSet<Long>()
        val everActivatedIds = HashSet<Long>()
        val activatedCounts = HashMap<Long, Int>()
        val blockedCounts = HashMap<Long, Int>()
        val lastBlockReason = HashMap<Long, String>()

        val warnings = mutableListOf<WhatIfRiskWarning>()
        var reportedCashDeficit = false
        var reportedTimeOverload = false
        var reportedBurnout = false
        val reportedBlockedBranchIds = HashSet<Long>()

        var totalScenarioOneTime = 0.0
        var totalScenarioBranchMonthly = 0.0

        for (month in 1..horizon) {
            baselineMoney += scenario.baselineMonthlyMoneyDelta

            var monthMoneyChange = scenario.baselineMonthlyMoneyDelta + tweaks.monthlyMoneyDeltaOffset
            var monthFreeHours = baseFreeHours + tweaks.extraWeeklyHoursOffset
            var monthEnergy = baseEnergy + tweaks.energyOffsetPercent

            val activeTitles = mutableListOf<String>()
            val blockedReasons = mutableListOf<String>()

            // Evaluate in topological/startMonth order; allow multi-pass within same month if dependency starts same month
            val evaluatedThisMonth = HashSet<Long>()
            var progress = true
            while (progress) {
                progress = false
                for (branch in scenarioBranches) {
                    if (!branch.isEnabled || branch.id in evaluatedThisMonth) continue
                    val start = branch.startMonth.coerceAtLeast(1)
                    val end = if (branch.durationMonths <= 0) horizon else (start + branch.durationMonths - 1)
                    if (month !in start..end) continue

                    val depId = branch.dependsOnBranchId
                    if (depId != null && depId !in everActivatedIds) {
                        val depBranch = branchesById[depId]
                        if (depBranch == null || !depBranch.isEnabled) {
                            evaluatedThisMonth += branch.id
                            blockedCounts[branch.id] = (blockedCounts[branch.id] ?: 0) + 1
                            val depTitle = depBranch?.title ?: "#$depId"
                            val reason = "${branch.title}: требуется активная ветка «$depTitle»"
                            lastBlockReason[branch.id] = reason
                            blockedReasons += reason
                            if (branch.id !in reportedBlockedBranchIds) {
                                reportedBlockedBranchIds += branch.id
                                warnings += WhatIfRiskWarning(
                                    type = WhatIfRiskType.BLOCKED_BRANCH,
                                    monthIndex = month,
                                    title = "Ветка «${branch.title}» заблокирована",
                                    detail = "Зависимость «$depTitle» не активна (мес. $month)."
                                )
                            }
                            continue
                        } else {
                            // Parent exists and is enabled — wait if parent starts later or check on next pass
                            val depEnd = if (depBranch.durationMonths <= 0) horizon else (depBranch.startMonth + depBranch.durationMonths - 1)
                            if (depBranch.id in evaluatedThisMonth || month !in depBranch.startMonth..depEnd) {
                                evaluatedThisMonth += branch.id
                                blockedCounts[branch.id] = (blockedCounts[branch.id] ?: 0) + 1
                                val reason = "${branch.title}: зависимость «${depBranch.title}» ещё не наступила"
                                lastBlockReason[branch.id] = reason
                                blockedReasons += reason
                                if (branch.id !in reportedBlockedBranchIds) {
                                    reportedBlockedBranchIds += branch.id
                                    warnings += WhatIfRiskWarning(
                                        type = WhatIfRiskType.BLOCKED_BRANCH,
                                        monthIndex = month,
                                        title = "Ветка «${branch.title}» ожидает «${depBranch.title}»",
                                        detail = "Сработает только после запуска родительской ветки (с ${depBranch.startMonth} мес.)."
                                    )
                                }
                                continue
                            } else {
                                // Parent will be evaluated in another iteration
                                continue
                            }
                        }
                    }

                    val minMoneyReq = branch.requiredMinMoney
                    val availableBeforeMonthEnd = scenarioMoney + if (branch.id !in oneTimeAppliedIds) 0.0 else 0.0
                    if (minMoneyReq != null && availableBeforeMonthEnd < minMoneyReq) {
                        evaluatedThisMonth += branch.id
                        blockedCounts[branch.id] = (blockedCounts[branch.id] ?: 0) + 1
                        val reason = "${branch.title}: нужен баланс >= ${formatRub(minMoneyReq)} (сейчас ${formatRub(availableBeforeMonthEnd)})"
                        lastBlockReason[branch.id] = reason
                        blockedReasons += reason
                        if (branch.id !in reportedBlockedBranchIds) {
                            reportedBlockedBranchIds += branch.id
                            warnings += WhatIfRiskWarning(
                                type = WhatIfRiskType.BLOCKED_BRANCH,
                                monthIndex = month,
                                title = "Нехватка капитала для «${branch.title}»",
                                detail = "Порог ${formatRub(minMoneyReq)}, накоплено ${formatRub(availableBeforeMonthEnd)} на $month мес."
                            )
                        }
                        continue
                    }

                    evaluatedThisMonth += branch.id
                    progress = true
                    everActivatedIds += branch.id
                    activatedCounts[branch.id] = (activatedCounts[branch.id] ?: 0) + 1
                    activeTitles += branch.title

                    if (branch.id !in oneTimeAppliedIds) {
                        oneTimeAppliedIds += branch.id
                        monthMoneyChange += branch.oneTimeMoneyDelta
                        totalScenarioOneTime += branch.oneTimeMoneyDelta
                    }
                    monthMoneyChange += branch.monthlyMoneyDelta
                    totalScenarioBranchMonthly += branch.monthlyMoneyDelta
                    monthFreeHours += branch.weeklyTimeHoursDelta
                    monthEnergy += branch.energyDeltaPercent
                }
            }

            scenarioMoney += monthMoneyChange
            val clampedEnergy = monthEnergy.coerceIn(0, 100)

            if (scenarioMoney < 0.0 && !reportedCashDeficit) {
                reportedCashDeficit = true
                warnings += WhatIfRiskWarning(
                    type = WhatIfRiskType.CASH_DEFICIT,
                    monthIndex = month,
                    title = "Кассовый разрыв на $month мес.",
                    detail = "Суммарный баланс уходит в минус: ${formatRub(scenarioMoney)}."
                )
            }
            if (monthFreeHours < 0.0 && !reportedTimeOverload) {
                reportedTimeOverload = true
                warnings += WhatIfRiskWarning(
                    type = WhatIfRiskType.TIME_OVERLOAD,
                    monthIndex = month,
                    title = "Перегрузка по времени на $month мес.",
                    detail = "Свободного времени не остаётся (${"%.1f".format(monthFreeHours)} ч/нед)."
                )
            }
            if (clampedEnergy <= 20 && !reportedBurnout) {
                reportedBurnout = true
                warnings += WhatIfRiskWarning(
                    type = WhatIfRiskType.ENERGY_BURNOUT,
                    monthIndex = month,
                    title = "Риск истощения энергии на $month мес.",
                    detail = "Расчётная энергия снижается до $clampedEnergy% (критический порог 20%)."
                )
            }

            points += WhatIfMonthPoint(
                monthIndex = month,
                baselineMoney = baselineMoney,
                scenarioMoney = scenarioMoney,
                baselineFreeHours = baseFreeHours,
                scenarioFreeHours = monthFreeHours,
                baselineEnergy = baseEnergy,
                scenarioEnergy = clampedEnergy,
                activeBranchTitles = activeTitles,
                blockedBranchReasons = blockedReasons
            )
        }

        val minMoneyPoint = points.minByOrNull { it.scenarioMoney } ?: points.first()
        val monthlyPoints = points.drop(1)
        val avgFreeHours = if (monthlyPoints.isNotEmpty()) monthlyPoints.map { it.scenarioFreeHours }.average() else baseFreeHours
        val minFreeHours = points.minOf { it.scenarioFreeHours }
        val minEnergy = points.minOf { it.scenarioEnergy }
        val finalPoint = points.last()

        val statuses = scenarioBranches.associate { br ->
            val act = activatedCounts[br.id] ?: 0
            val blk = blockedCounts[br.id] ?: 0
            val label = when {
                !br.isEnabled -> "Выключена"
                act > 0 && blk == 0 -> "Активна ($act мес.)"
                act > 0 && blk > 0 -> "Частично ($act / ${act + blk} мес.)"
                blk > 0 -> lastBlockReason[br.id] ?: "Заблокирована условием"
                br.startMonth > horizon -> "Вне горизонта ($horizon мес.)"
                else -> "Ожидает"
            }
            br.id to WhatIfBranchStatus(
                branchId = br.id,
                title = br.title,
                activatedMonths = act,
                blockedMonths = blk,
                statusLabel = label,
                isBlocked = br.isEnabled && act == 0 && blk > 0
            )
        }

        val baseSumMoney = scenario.initialMoney + scenario.baselineMonthlyMoneyDelta * horizon
        val liveMoneyTotal = tweaks.monthlyMoneyDeltaOffset * horizon
        val exactCalcs = listOf(
            "Базовый итог ($horizon мес.): ${formatRub(scenario.initialMoney)} + (${formatRub(scenario.baselineMonthlyMoneyDelta)} × $horizon) = ${formatRub(baseSumMoney)}",
            "Разовые эффекты активных веток: ${formatSignedRub(totalScenarioOneTime)}",
            "Накопленный ежемесячный эффект веток: ${formatSignedRub(totalScenarioBranchMonthly)}",
            "Ручная поправка слайдером: ${formatSignedRub(tweaks.monthlyMoneyDeltaOffset)}/мес × $horizon = ${formatSignedRub(liveMoneyTotal)}",
            "Итог ветки «What If»: ${formatRub(finalPoint.scenarioMoney)} (разница с базой: ${formatSignedRub(finalPoint.scenarioMoney - finalPoint.baselineMoney)})",
            "Минимум капитала по траектории: ${formatRub(minMoneyPoint.scenarioMoney)} (на ${minMoneyPoint.monthIndex} мес.)",
            "Среднее свободное время: ${"%.1f".format(avgFreeHours)} ч/нед · Минимум энергии: $minEnergy%"
        )

        val enabledCount = scenarioBranches.count { it.isEnabled }
        val assumptions = buildList {
            add("Стартовый капитал задан пользователем: ${formatRub(scenario.initialMoney)}")
            add("Базовый ежемесячный поток (доход − расход): ${formatSignedRub(scenario.baselineMonthlyMoneyDelta)}/мес")
            add("Базовое свободное время: ${"%.1f".format(scenario.freeTimeHoursPerWeek)} ч/нед")
            add("Базовый уровень энергии: ${scenario.baselineEnergyPercent}%")
            add("Горизонт моделирования: $horizon мес. · Включённых веток: $enabledCount из ${scenarioBranches.size}")
            add("Модель детерминирована: случайные вероятности не применяются, все ветки срабатывают строго по заданным вами срокам, суммам и зависимостям.")
        }

        return WhatIfSimulationResult(
            horizonMonths = horizon,
            points = points,
            baselineFinalMoney = finalPoint.baselineMoney,
            finalMoney = finalPoint.scenarioMoney,
            moneyDeltaVsBaseline = finalPoint.scenarioMoney - finalPoint.baselineMoney,
            minMoney = minMoneyPoint.scenarioMoney,
            minMoneyMonth = minMoneyPoint.monthIndex,
            avgFreeHours = avgFreeHours,
            minFreeHours = minFreeHours,
            finalEnergy = finalPoint.scenarioEnergy,
            minEnergy = minEnergy,
            branchStatuses = statuses,
            warnings = warnings,
            exactCalculations = exactCalcs,
            userAssumptions = assumptions
        )
    }

    fun compareScenarios(
        scenarioA: WhatIfScenarioEntity,
        branchesA: List<WhatIfBranchEntity>,
        scenarioB: WhatIfScenarioEntity,
        branchesB: List<WhatIfBranchEntity>
    ): WhatIfScenarioComparison {
        val sharedHorizon = maxOf(scenarioA.horizonMonths, scenarioB.horizonMonths).coerceIn(1, 60)
        val resA = simulate(scenarioA, branchesA, WhatIfLiveTweaks(horizonMonthsOverride = sharedHorizon))
        val resB = simulate(scenarioB, branchesB, WhatIfLiveTweaks(horizonMonthsOverride = sharedHorizon))
        return WhatIfScenarioComparison(
            resultA = resA,
            resultB = resB,
            finalMoneyDiffBMinusA = resB.finalMoney - resA.finalMoney,
            minMoneyDiffBMinusA = resB.minMoney - resA.minMoney,
            avgFreeHoursDiffBMinusA = resB.avgFreeHours - resA.avgFreeHours,
            finalEnergyDiffBMinusA = resB.finalEnergy - resA.finalEnergy
        )
    }

    fun formatRub(value: Double): String {
        val rounded = value.roundToInt()
        return "%,d ₽".format(rounded).replace(',', ' ')
    }

    fun formatSignedRub(value: Double): String {
        val rounded = value.roundToInt()
        val prefix = if (rounded > 0) "+" else ""
        return "$prefix${"%,d".format(rounded).replace(',', ' ')} ₽"
    }
}
