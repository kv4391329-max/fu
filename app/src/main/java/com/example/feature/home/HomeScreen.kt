package com.example.feature.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FocusProgressRing
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.model.FocusSettings
import com.example.core.model.UserProfile
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ReminderEntity
import com.example.data.repository.DailyThoughtsProvider
import com.example.data.repository.FocusProgressStats
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class QuickHubTile(
    val route: String,
    val title: String,
    val liveStatus: String,
    val icon: ImageVector
)

@Composable
fun HomeScreen(
    profile: UserProfile,
    focusSettings: FocusSettings,
    focusStats: FocusProgressStats,
    projects: List<ProjectEntity>,
    reminders: List<ReminderEntity>,
    transactions: List<FinanceTransactionEntity>,
    hideBalance: Boolean,
    isWideScreen: Boolean,
    onEnterFocus: () -> Unit,
    onNavigate: (String) -> Unit,
    onUpsertReminder: (ReminderEntity) -> Unit,
    onToggleReminderDone: (ReminderEntity) -> Unit,
    onToggleHideBalance: () -> Unit,
    onShowMessage: (String) -> Unit,
    daysRemainingText: (Long?) -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val scope = rememberCoroutineScope()
    val nowTime = remember { LocalTime.now() }
    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()

    val dateLine = remember(today) {
        val formatter = DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale("ru"))
        today.format(formatter).replaceFirstChar { it.uppercase() }
    }
    val greeting = remember(nowTime.hour) { DailyThoughtsProvider.greetingForHour(nowTime.hour) }
    val dailyThought = remember(today) { DailyThoughtsProvider.thoughtForDate(today) }

    val todayMinutes = (focusStats.todaySeconds / 60L).toInt()
    val goalMinutes = focusSettings.dailyGoalMinutes.coerceAtLeast(1)
    val goalProgress = (todayMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)

    val activeProjects = remember(projects) { projects.filter { !it.isArchived } }
    val upcomingDeadlines = remember(activeProjects) {
        activeProjects.filter { it.targetEpochDay != null }
            .sortedBy { it.targetEpochDay }
            .take(3)
    }

    var quickReminderText by remember { mutableStateOf("") }
    val completingReminderIds = remember { mutableStateListOf<Long>() }
    val activeRemindersSorted = remember(reminders) {
        reminders.filter { !it.isDone }
            .sortedWith(
                compareByDescending<ReminderEntity> { it.priority }
                    .thenBy { it.dueEpochDay ?: Long.MAX_VALUE }
                    .thenByDescending { it.createdAtMillis }
            )
    }
    val visiblePendingReminders = remember(reminders, completingReminderIds.toList()) {
        reminders.filter { r ->
            (!r.isDone) || (r.id in completingReminderIds)
        }.sortedWith(
            compareByDescending<ReminderEntity> { it.priority }
                .thenBy { it.dueEpochDay ?: Long.MAX_VALUE }
                .thenByDescending { it.createdAtMillis }
        ).take(4)
    }

    val rubBalance = remember(transactions) {
        transactions.filter { it.currency == "RUB" }.sumOf { if (it.isIncome) it.amount else -it.amount }
    }
    val usdBalance = remember(transactions) {
        transactions.filter { it.currency == "USD" }.sumOf { if (it.isIncome) it.amount else -it.amount }
    }

    val quickTiles = remember(activeProjects.size, focusStats.currentStreakDays) {
        listOf(
            QuickHubTile("projects", "Проекты", "${activeProjects.size} активных", McIcons.Projects),
            QuickHubTile("progress", "Прогресс", "Серия ${focusStats.currentStreakDays} дн.", McIcons.Progress)
        )
    }

    fun openTelegramChannel() {
        val raw = profile.telegramChannel.trim()
        if (raw.isEmpty()) {
            onShowMessage("Укажите ссылку на Telegram-канал в разделе «Профиль»")
            onNavigate("profile")
            return
        }
        val url = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.startsWith("@") -> "https://t.me/${raw.removePrefix("@")}"
            raw.startsWith("t.me/") -> "https://$raw"
            else -> "https://t.me/$raw"
        }
        runCatching {
            val tgIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(tgIntent)
        }.onFailure {
            onShowMessage("Не удалось открыть Telegram-канал")
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Greeting & Large Date/Weekday
        item(key = "greeting") {
            val weekday = remember(today) {
                today.format(DateTimeFormatter.ofPattern("EEEE", Locale("ru")))
                    .replaceFirstChar { it.uppercase() }
            }
            val dateNum = remember(today) {
                today.format(DateTimeFormatter.ofPattern("d MMMM", Locale("ru")))
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = weekday,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = dateNum,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textSecondary
                        )
                    }
                }

                Text(
                    text = "$greeting, ${profile.name.ifBlank { "Вова" }}",
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
            }
        }

        // 2. Focus Hero Card + Mind Telegram button directly underneath
        item(key = "hero_focus") {
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1.3f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FocusHeroCard(
                            todayMinutes = todayMinutes,
                            goalMinutes = goalMinutes,
                            goalProgress = goalProgress,
                            onEnterFocus = onEnterFocus,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MindTelegramButton(
                            channel = profile.telegramChannel,
                            onClick = ::openTelegramChannel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    DailyThoughtCard(
                        thought = dailyThought,
                        dateLine = dateLine,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusHeroCard(
                        todayMinutes = todayMinutes,
                        goalMinutes = goalMinutes,
                        goalProgress = goalProgress,
                        onEnterFocus = onEnterFocus,
                        modifier = Modifier.fillMaxWidth()
                    )
                    MindTelegramButton(
                        channel = profile.telegramChannel,
                        onClick = ::openTelegramChannel,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 3. Finance Balance Card -> navigates directly to standalone Финансы
        item(key = "home_finances") {
            GlassCard(
                onClick = { onNavigate("finance") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_finance_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(tokens.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Финансы",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary
                            )
                            Text(
                                text = if (hideBalance) "•••• ₽" else "${"%.0f".format(rubBalance)} ₽",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoTabularFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = tokens.textPrimary
                            )
                            if (usdBalance != 0.0) {
                                Text(
                                    text = if (hideBalance) "•••• $" else "${"%.0f".format(usdBalance)} $",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = tokens.accent
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleHideBalance,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_balance_visibility_button")
                    ) {
                        Icon(
                            imageVector = if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (hideBalance) "Показать баланс" else "Скрыть баланс",
                            tint = tokens.textSecondary
                        )
                    }
                }
            }
        }

        // 4. Reminders / To-Do List Card (replaces Habits on Home)
        item(key = "home_reminders") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("reminders") },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = McIcons.Reminders,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Напоминания",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                        }
                        Text(
                            text = if (activeRemindersSorted.isEmpty()) "Открыть" else "${activeRemindersSorted.size} активн.",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                            color = tokens.accent
                        )
                    }

                    // Inline quick add task
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickReminderText,
                            onValueChange = { quickReminderText = it },
                            placeholder = { Text("Быстрая задача...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_reminder_input")
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (quickReminderText.isNotBlank()) tokens.accent else tokens.cardSurfaceElevated,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = quickReminderText.isNotBlank()) {
                                    val clean = quickReminderText.trim()
                                    if (clean.isNotEmpty()) {
                                        onUpsertReminder(
                                            ReminderEntity(
                                                title = clean,
                                                dueEpochDay = todayEpoch,
                                                priority = 1
                                            )
                                        )
                                        quickReminderText = ""
                                    }
                                }
                                .testTag("home_reminder_add_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Добавить напоминание",
                                    tint = if (quickReminderText.isNotBlank()) Color(0xFF0A0B10) else tokens.textMuted
                                )
                            }
                        }
                    }

                    when {
                        reminders.isEmpty() -> {
                            Text(
                                text = "Добавьте задачу прямо здесь или откройте список напоминаний.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted,
                                modifier = Modifier.clickable { onNavigate("reminders") }
                            )
                        }
                        visiblePendingReminders.isEmpty() -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.success.copy(alpha = 0.12f))
                                    .clickable { onNavigate("reminders") }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = tokens.success,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Все напоминания выполнены",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.success
                                )
                            }
                        }
                        else -> {
                            visiblePendingReminders.forEach { reminder ->
                                val isAnimatingComplete = reminder.id in completingReminderIds
                                val checked = reminder.isDone || isAnimatingComplete

                                AnimatedVisibility(
                                    visible = !reminder.isDone || isAnimatingComplete,
                                    enter = fadeIn(tween(220)),
                                    exit = fadeOut(tween(220)) +
                                        slideOutHorizontally(tween(260)) { it / 2 } +
                                        shrinkVertically(tween(240))
                                ) {
                                    AnimatedReminderHomeRow(
                                        reminder = reminder,
                                        todayEpoch = todayEpoch,
                                        checked = checked,
                                        onComplete = {
                                            if (!checked) {
                                                completingReminderIds.add(reminder.id)
                                                scope.launch {
                                                    delay(380L)
                                                    onToggleReminderDone(reminder)
                                                    delay(60L)
                                                    completingReminderIds.remove(reminder.id)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            if (activeRemindersSorted.size > 4) {
                                Text(
                                    text = "Показать все (${activeRemindersSorted.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent,
                                    modifier = Modifier
                                        .clickable { onNavigate("reminders") }
                                        .padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. AI Assistant Quick Entry Card
        item(key = "home_ai_assistant") {
            GlassCard(
                onClick = { onNavigate("assistant") },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_ai_assistant_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = McIcons.Assistant,
                            contentDescription = "ИИ-помощник",
                            tint = tokens.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ИИ-помощник",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Анализ целей, баланса, фокуса и плана действий",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 6. Compact Quick Navigation (Projects & Progress)
        item(key = "quick_hub_grid") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                quickTiles.forEach { tile ->
                    GlassCard(
                        onClick = { onNavigate(tile.route) },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_card_${tile.route}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = tile.icon,
                                contentDescription = tile.title,
                                tint = tokens.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tile.liveStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (upcomingDeadlines.isNotEmpty()) {
            item(key = "upcoming_deadlines") {
                GlassCard(
                    onClick = { onNavigate("projects") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ближайшие сроки проектов",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        upcomingDeadlines.forEach { proj ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = proj.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = daysRemainingText(proj.targetEpochDay),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!isWideScreen) {
            item(key = "daily_thought") {
                DailyThoughtCard(
                    thought = dailyThought,
                    dateLine = dateLine,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun AnimatedReminderHomeRow(
    reminder: ReminderEntity,
    todayEpoch: Long,
    checked: Boolean,
    onComplete: () -> Unit
) {
    val tokens = LocalMcTheme.current
    val bgColor by animateColorAsState(
        targetValue = if (checked) tokens.success.copy(alpha = 0.18f) else tokens.cardSurfaceElevated,
        animationSpec = tween(240),
        label = "rem_home_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) tokens.success else tokens.cardBorder,
        animationSpec = tween(240),
        label = "rem_home_border"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "rem_home_scale"
    )
    val prioColor = when (reminder.priority) {
        2 -> tokens.danger
        0 -> tokens.textMuted
        else -> tokens.accent
    }
    val subText = when (val due = reminder.dueEpochDay) {
        null -> "Без срока"
        todayEpoch -> "Сегодня"
        todayEpoch + 1 -> "Завтра"
        else -> LocalDate.ofEpochDay(due).format(DateTimeFormatter.ofPattern("d MMM", Locale("ru")))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onComplete)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = "Выполнить напоминание",
                tint = if (checked) tokens.success else prioColor,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                    }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (checked) tokens.success else tokens.textPrimary,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!checked && reminder.dueEpochDay != null && reminder.dueEpochDay < todayEpoch) tokens.danger else tokens.textMuted,
                    maxLines = 1
                )
            }
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = tokens.success,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MindTelegramButton(
    channel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val telegramAccent = Color(0xFF38A5E8)
    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.testTag("home_telegram_button")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(telegramAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Mind Telegram",
                    tint = telegramAccent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mind Telegram",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary
                )
                Text(
                    text = if (channel.isNotBlank()) channel else "Укажите ссылку на канал в профиле",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (channel.isNotBlank()) telegramAccent else tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FocusHeroCard(
    todayMinutes: Int,
    goalMinutes: Int,
    goalProgress: Float,
    onEnterFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    GlassCard(
        elevated = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FocusProgressRing(
                progress = goalProgress,
                strokeWidth = 7.dp,
                modifier = Modifier.size(62.dp)
            ) {
                Text(
                    text = "${(goalProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoTabularFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Фокус сегодня",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.accent
                )
                Text(
                    text = "$todayMinutes / $goalMinutes мин",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = MonoTabularFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.textPrimary
                )
            }

            GlassButton(
                text = "Старт",
                icon = McIcons.Focus,
                onClick = onEnterFocus,
                primary = true,
                modifier = Modifier.testTag("home_enter_focus_button")
            )
        }
    }
}

@Composable
private fun DailyThoughtCard(
    thought: String,
    dateLine: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "DAILY THOUGHT",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.accent
                )
                Text(
                    text = dateLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textMuted
                )
            }
            Text(
                text = thought,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.textPrimary
            )
        }
    }
}
