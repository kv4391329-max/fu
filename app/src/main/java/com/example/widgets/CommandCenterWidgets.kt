package com.example.widgets

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainCharacterApp
import com.example.core.model.AtmospherePresets
import com.example.data.preferences.WidgetInstanceConfig
import com.example.data.repository.DailyThoughtsProvider
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private suspend fun loadWidgetConfig(context: Context, glanceId: GlanceId): WidgetInstanceConfig {
    val app = context.applicationContext as MainCharacterApp
    val appWidgetId = runCatching {
        GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
    }.getOrDefault(-1)
    return app.container.preferences.getWidgetConfig(appWidgetId)
}

// 1. Focus Widget
class FocusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val sessions = app.container.repository.focusSessions.first()
        val stats = app.container.repository.computeFocusStats(sessions)
        val todayMin = stats.todaySeconds / 60L

        provideContent {
            val compact = isCompactHeight()
            GlanceGlassBox(config = cfg, onClick = widgetDeepLinkAction(context, "enter_focus")) {
                WidgetCaption("FOCUS СЕГОДНЯ", preset.accent)
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = "$todayMin мин",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF3F4F8)),
                        fontSize = if (compact) 18.sp else 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                if (!compact) {
                    Spacer(GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .cornerRadius(12.dp)
                            .background(ColorProvider(preset.accent.copy(alpha = 0.24f)))
                            .clickable(widgetDeepLinkAction(context, "enter_focus"))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Войти в фокус",
                            style = TextStyle(
                                color = ColorProvider(preset.accent),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}
class FocusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FocusWidget()
}

// 2. Quick Idea Widget
class QuickIdeaWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val ideasCount = app.container.repository.ideas.first().size

        provideContent {
            GlanceGlassBox(
                config = cfg,
                onClick = quickCaptureAction(context, QuickCaptureActivity.MODE_IDEA)
            ) {
                WidgetCaption("MY TIMELINE", preset.accent)
                Spacer(GlanceModifier.height(4.dp))
                WidgetTitle("Быстрое событие")
                if (!isCompactHeight()) {
                    Spacer(GlanceModifier.height(4.dp))
                    WidgetBody("Нажмите для записи · всего $ideasCount")
                }
            }
        }
    }
}
class QuickIdeaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickIdeaWidget()
}

// 3. Today Habits Widget (interactive check-off inside widget)
class TodayHabitsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val habits = app.container.repository.habits.first()
        val logs = app.container.repository.habitLogs.first()
        val today = LocalDate.now().toEpochDay()
        val doneSet = logs.filter { it.epochDay == today && it.isCompleted }.map { it.habitId }.toSet()

        provideContent {
            val maxItems = if (isExpandedHeight()) 5 else if (isCompactHeight()) 1 else 3
            GlanceGlassBox(config = cfg, onClick = widgetDeepLinkAction(context, "home")) {
                WidgetCaption("ПРИВЫЧКИ · ${doneSet.size}/${habits.size}", preset.accent)
                Spacer(GlanceModifier.height(6.dp))
                if (habits.isEmpty()) {
                    WidgetBody("Добавьте привычки в приложении")
                } else {
                    habits.take(maxItems).forEach { h ->
                        val done = h.id in doneSet
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .clickable(
                                    actionRunCallback<ToggleHabitActionCallback>(
                                        actionParametersOf(PARAM_ID to h.id, PARAM_DONE to done)
                                    )
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (done) "[+]" else "[ ]",
                                style = TextStyle(
                                    color = ColorProvider(if (done) Color(0xFF6EE7B7) else preset.accent),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Text(
                                text = h.title,
                                style = TextStyle(
                                    color = ColorProvider(if (done) Color(0xFF83889B) else Color(0xFFF3F4F8)),
                                    fontSize = 13.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
class TodayHabitsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayHabitsWidget()
}

// 4. Active Challenge Widget (Day N of M + interactive check-off)
class ActiveChallengeWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val challenges = app.container.repository.challenges.first()
        val days = app.container.repository.challengeDays.first()
        val chosen = challenges.find { it.id == cfg.selectedItemId } ?: challenges.firstOrNull()
        val today = LocalDate.now().toEpochDay()
        val doneCount = chosen?.let { ch -> days.count { it.challengeId == ch.id && it.isCompleted } } ?: 0
        val todayDone = chosen?.let { ch -> days.any { it.challengeId == ch.id && it.epochDay == today && it.isCompleted } } ?: false

        provideContent {
            GlanceGlassBox(config = cfg, onClick = widgetDeepLinkAction(context, "challenges")) {
                WidgetCaption("ВЫЗОВ ДНЯ", preset.accent)
                Spacer(GlanceModifier.height(4.dp))
                if (chosen == null) {
                    WidgetBody("Нет активного вызова")
                } else {
                    WidgetTitle(chosen.title)
                    WidgetBody("День $doneCount из ${chosen.totalDays}")
                    if (!isCompactHeight()) {
                        Spacer(GlanceModifier.defaultWeight())
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .cornerRadius(12.dp)
                                .background(
                                    ColorProvider(
                                        if (todayDone) Color(0x336EE7B7) else preset.accent.copy(alpha = 0.24f)
                                    )
                                )
                                .clickable(
                                    actionRunCallback<ToggleChallengeActionCallback>(
                                        actionParametersOf(PARAM_ID to chosen.id, PARAM_DONE to todayDone)
                                    )
                                )
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (todayDone) "Выполнено" else "Отметить сегодня",
                                style = TextStyle(
                                    color = ColorProvider(if (todayDone) Color(0xFF6EE7B7) else preset.accent),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
class ActiveChallengeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ActiveChallengeWidget()
}

// 5. Mini-Player Widget (Media3 control)
class MiniPlayerWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val playerState = app.container.musicController.state.value

        provideContent {
            GlanceGlassBox(config = cfg, onClick = widgetDeepLinkAction(context, "music")) {
                WidgetCaption("МУЗЫКА", preset.accent)
                Spacer(GlanceModifier.height(4.dp))
                WidgetTitle(playerState.title)
                if (!isCompactHeight()) {
                    WidgetBody(playerState.artist, maxLines = 1)
                    Spacer(GlanceModifier.defaultWeight())
                }
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "<<",
                        style = TextStyle(color = ColorProvider(Color(0xFFF3F4F8)), fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .clickable(actionRunCallback<MusicCommandActionCallback>(actionParametersOf(PARAM_PLAYER_CMD to "prev")))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    Text(
                        text = if (playerState.isPlaying) "II" else ">",
                        style = TextStyle(color = ColorProvider(preset.accent), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .clickable(actionRunCallback<MusicCommandActionCallback>(actionParametersOf(PARAM_PLAYER_CMD to "toggle")))
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    Text(
                        text = ">>",
                        style = TextStyle(color = ColorProvider(Color(0xFFF3F4F8)), fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .clickable(actionRunCallback<MusicCommandActionCallback>(actionParametersOf(PARAM_PLAYER_CMD to "next")))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
class MiniPlayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MiniPlayerWidget()
}

// 6. Projects Widget
class ProjectsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val projects = app.container.repository.projects.first().filter { !it.isArchived }
        val milestones = app.container.repository.projectMilestones.first()
        val chosenList = if (cfg.selectedItemId > 0) {
            projects.filter { it.id == cfg.selectedItemId }.ifEmpty { projects }
        } else projects

        provideContent {
            val maxItems = if (isExpandedHeight()) 4 else if (isCompactHeight()) 1 else 2
            GlanceGlassBox(config = cfg, onClick = widgetDeepLinkAction(context, "projects")) {
                WidgetCaption("ПРОЕКТЫ (${projects.size})", preset.accent)
                Spacer(GlanceModifier.height(6.dp))
                if (chosenList.isEmpty()) {
                    WidgetBody("Нет активных проектов")
                } else {
                    chosenList.take(maxItems).forEach { p ->
                        val pM = milestones.filter { it.projectId == p.id }
                        val pct = if (pM.isNotEmpty()) (pM.count { it.isDone } * 100) / pM.size else 0
                        val rem = app.container.repository.daysRemainingText(p.targetEpochDay)
                        Column(modifier = GlanceModifier.padding(bottom = 6.dp)) {
                            WidgetTitle(p.title)
                            WidgetBody("$pct% · $rem", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
class ProjectsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ProjectsWidget()
}

// 7. Quick Expense Widget
class QuickExpenseWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val txs = app.container.repository.transactions.first()
        val rub = txs.filter { it.currency == "RUB" }.sumOf { if (it.isIncome) it.amount else -it.amount }
        val usd = txs.filter { it.currency == "USD" }.sumOf { if (it.isIncome) it.amount else -it.amount }

        provideContent {
            GlanceGlassBox(
                config = cfg,
                onClick = quickCaptureAction(context, QuickCaptureActivity.MODE_EXPENSE)
            ) {
                WidgetCaption("БАЛАНС", preset.accent)
                Spacer(GlanceModifier.height(4.dp))
                WidgetTitle("${rub.toInt()} ₽ · $${usd.toInt()}")
                if (!isCompactHeight()) {
                    Spacer(GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .cornerRadius(12.dp)
                            .background(ColorProvider(preset.accent.copy(alpha = 0.24f)))
                            .clickable(quickCaptureAction(context, QuickCaptureActivity.MODE_EXPENSE))
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Добавить трату",
                            style = TextStyle(color = ColorProvider(preset.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}
class QuickExpenseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickExpenseWidget()
}

// 8. Daily Thought Widget
class DailyThoughtWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val today = LocalDate.now()
        val dateText = today.format(DateTimeFormatter.ofPattern("d MMM", Locale("ru")))
        val thought = DailyThoughtsProvider.thoughtForDate(today)

        provideContent {
            GlanceGlassBox(config = cfg, onClick = widgetDeepLinkAction(context, "home")) {
                WidgetCaption("DAILY THOUGHT · $dateText", preset.accent)
                Spacer(GlanceModifier.height(6.dp))
                WidgetBody(
                    text = thought,
                    color = Color(0xFFF3F4F8),
                    maxLines = if (isExpandedHeight()) 6 else if (isCompactHeight()) 2 else 4
                )
            }
        }
    }
}
class DailyThoughtWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyThoughtWidget()
}

// 9. Weekly Activity Widget (7 days focus bars)
class WeeklyActivityWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = WidgetSizes.ResponsiveAll
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MainCharacterApp
        val cfg = loadWidgetConfig(context, id)
        val preset = AtmospherePresets.byId(cfg.presetId)
        val sessions = app.container.repository.focusSessions.first()
        val stats = app.container.repository.computeFocusStats(sessions)
        val weekTotalMin = stats.weekSeconds / 60L

        provideContent {
            GlanceGlassBox(config = cfg, onClick = widgetDeepLinkAction(context, "progress")) {
                WidgetCaption("7 ДНЕЙ · $weekTotalMin мин", preset.accent)
                Spacer(GlanceModifier.height(6.dp))
                val bars = stats.last7DaysMinutes
                val maxMin = (bars.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(10L)
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    bars.forEach { (date, mins) ->
                        val ratio = (mins.toFloat() / maxMin.toFloat()).coerceIn(0.12f, 1f)
                        val barH = (44f * ratio).dp
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .width(12.dp)
                                    .height(barH)
                                    .cornerRadius(4.dp)
                                    .background(
                                        ColorProvider(
                                            if (mins > 0L) preset.accent else Color(0x33FFFFFF)
                                        )
                                    )
                            ) {}
                            if (!isCompactHeight()) {
                                Spacer(GlanceModifier.height(3.dp))
                                Text(
                                    text = "${date.dayOfMonth}",
                                    style = TextStyle(color = ColorProvider(Color(0xFF83889B)), fontSize = 10.sp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
class WeeklyActivityWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeeklyActivityWidget()
}
