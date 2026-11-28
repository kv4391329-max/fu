package com.example.core.ai

import com.example.core.model.FocusSettings
import com.example.core.model.UserProfile
import com.example.data.local.BookEntity
import com.example.data.local.ChallengeDayEntity
import com.example.data.local.ChallengeEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.KnowledgeNoteEntity
import com.example.data.local.ProjectActionEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectMilestoneEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.local.WhatIfScenarioEntity
import com.example.data.local.WishlistItemEntity
import com.example.data.repository.FocusProgressStats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class AiContextSnapshot(
    val promptContext: String,
    val activeProjectsCount: Int,
    val pendingRemindersCount: Int,
    val rubBalance: Double,
    val usdBalance: Double,
    val focusMinutesToday: Int,
    val focusGoalMinutes: Int
)

object AiContextBuilder {

    fun build(
        profile: UserProfile,
        focusSettings: FocusSettings,
        focusStats: FocusProgressStats,
        projects: List<ProjectEntity>,
        milestones: List<ProjectMilestoneEntity>,
        actions: List<ProjectActionEntity>,
        reminders: List<ReminderEntity>,
        transactions: List<FinanceTransactionEntity>,
        challenges: List<ChallengeEntity>,
        challengeDays: List<ChallengeDayEntity>,
        weightEntries: List<WeightEntryEntity>,
        ideas: List<IdeaEntity>,
        knowledgeNotes: List<KnowledgeNoteEntity>,
        books: List<BookEntity>,
        wishlist: List<WishlistItemEntity>,
        whatIfScenarios: List<WhatIfScenarioEntity>
    ): AiContextSnapshot {
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val zone = ZoneId.systemDefault()
        val monthStartMillis = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val activeProjects = projects.filter { !it.isArchived }
        val pendingReminders = reminders.filter { !it.isDone }
            .sortedWith(compareByDescending<ReminderEntity> { it.priority }.thenBy { it.dueEpochDay ?: Long.MAX_VALUE })

        val rubBalance = transactions.filter { it.currency == "RUB" }
            .sumOf { if (it.isIncome) it.amount else -it.amount }
        val usdBalance = transactions.filter { it.currency == "USD" }
            .sumOf { if (it.isIncome) it.amount else -it.amount }

        val monthTxRub = transactions.filter { it.currency == "RUB" && it.timestampMillis >= monthStartMillis }
        val monthIncomeRub = monthTxRub.filter { it.isIncome }.sumOf { it.amount }
        val monthExpenseRub = monthTxRub.filter { !it.isIncome }.sumOf { it.amount }
        val topExpenseCats = monthTxRub.filter { !it.isIncome }
            .groupBy { it.category.ifBlank { "Без категории" } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .take(5)

        val focusMinToday = (focusStats.todaySeconds / 60L).toInt()
        val latestWeight = weightEntries.firstOrNull()?.weightKg
            ?: profile.weightKg.replace(',', '.').toDoubleOrNull()

        val sb = StringBuilder()
        sb.appendLine("Дата: $today")
        sb.appendLine("Пользователь: ${profile.name.ifBlank { "Вова" }}, возраст: ${profile.age.ifBlank { "—" }}, рост: ${profile.heightCm.ifBlank { "—" }} см, вес: ${latestWeight?.let { "%.1f кг".format(it) } ?: "—"}, цель по весу: ${profile.targetWeightKg.ifBlank { "—" }} кг.")
        sb.appendLine()
        sb.appendLine("ФОКУС:")
        sb.appendLine("- Сегодня: $focusMinToday / ${focusSettings.dailyGoalMinutes} мин, серия: ${focusStats.currentStreakDays} дн., за неделю: ${focusStats.weekSeconds / 60L} мин, всего сессий: ${focusStats.totalSessions}.")
        sb.appendLine()
        sb.appendLine("ФИНАНСЫ:")
        sb.appendLine("- Баланс: ${"%.0f".format(rubBalance)} RUB, ${"%.0f".format(usdBalance)} USD.")
        sb.appendLine("- За текущий месяц (RUB): доход +${"%.0f".format(monthIncomeRub)} ₽, расход -${"%.0f".format(monthExpenseRub)} ₽.")
        if (topExpenseCats.isNotEmpty()) {
            sb.appendLine("- Топ категорий расходов месяца (RUB): " + topExpenseCats.joinToString { "${it.key}: ${"%.0f".format(it.value)} ₽" })
        }
        val recentTx = transactions.take(5)
        if (recentTx.isNotEmpty()) {
            sb.appendLine("- Последние операции: " + recentTx.joinToString("; ") { tx ->
                val sign = if (tx.isIncome) "+" else "-"
                val date = Instant.ofEpochMilli(tx.timestampMillis).atZone(zone).toLocalDate()
                "$date ${tx.title} ($sign${"%.0f".format(tx.amount)} ${tx.currency}, ${tx.category})"
            })
        }
        sb.appendLine()
        sb.appendLine("НАПОМИНАНИЯ / TO-DO (активных ${pendingReminders.size}, выполнено ${reminders.size - pendingReminders.size}):")
        if (pendingReminders.isEmpty()) {
            sb.appendLine("- Активных задач нет.")
        } else {
            pendingReminders.take(10).forEach { r ->
                val prio = when (r.priority) {
                    2 -> "высокий"
                    0 -> "низкий"
                    else -> "обычный"
                }
                val due = r.dueEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: "без срока"
                sb.appendLine("- [${prio}, $due] ${r.title}${if (r.notes.isNotBlank()) " (${r.notes})" else ""}")
            }
        }
        sb.appendLine()
        sb.appendLine("ПРОЕКТЫ И ЦЕЛИ (активных ${activeProjects.size}, завершённых ${projects.size - activeProjects.size}):")
        if (activeProjects.isEmpty()) {
            sb.appendLine("- Активных проектов нет.")
        } else {
            activeProjects.take(8).forEach { p ->
                val pMilestones = milestones.filter { it.projectId == p.id }
                val doneM = pMilestones.count { it.isDone }
                val pActions = actions.filter { it.projectId == p.id && !it.isDone }
                val deadline = p.targetEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: "без дедлайна"
                val budgetInfo = if (p.budgetNeeded > 0) ", бюджет ${"%.0f".format(p.budgetInvested)}/${"%.0f".format(p.budgetNeeded)} ${p.currency}" else ""
                sb.appendLine("- ${p.title} (${p.category}, срок: $deadline, вехи: $doneM/${pMilestones.size}, задач: ${pActions.size}$budgetInfo)")
                if (pActions.isNotEmpty()) {
                    sb.appendLine("  Ближайшие шаги: " + pActions.take(3).joinToString { it.title })
                }
            }
        }
        sb.appendLine()
        sb.appendLine("ВЫЗОВЫ (${challenges.size}):")
        if (challenges.isEmpty()) {
            sb.appendLine("- Активных вызовов нет.")
        } else {
            challenges.take(5).forEach { ch ->
                val doneTotal = challengeDays.count { it.challengeId == ch.id && it.isCompleted }
                val todayDone = challengeDays.any { it.challengeId == ch.id && it.epochDay == todayEpoch && it.isCompleted }
                sb.appendLine("- ${ch.title}: выполнено $doneTotal/${ch.totalDays} дн. (сегодня: ${if (todayDone) "да" else "нет"})")
            }
        }
        sb.appendLine()
        sb.appendLine("ПРОЧЕЕ:")
        sb.appendLine("- Записей в My Timeline: ${ideas.size}; заметок в Базе знаний: ${knowledgeNotes.size}; книг: ${books.size}; желаний в Wishlist: ${wishlist.count { !it.isFulfilled }} (исполнено ${wishlist.count { it.isFulfilled }}); сценариев What If: ${whatIfScenarios.size}.")

        return AiContextSnapshot(
            promptContext = sb.toString().trim(),
            activeProjectsCount = activeProjects.size,
            pendingRemindersCount = pendingReminders.size,
            rubBalance = rubBalance,
            usdBalance = usdBalance,
            focusMinutesToday = focusMinToday,
            focusGoalMinutes = focusSettings.dailyGoalMinutes
        )
    }
}
