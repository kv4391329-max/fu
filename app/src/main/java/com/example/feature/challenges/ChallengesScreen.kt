package com.example.feature.challenges

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.MusicLibraryUiState
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.data.local.ChallengeDayEntity
import com.example.data.local.ChallengeEntity
import com.example.data.music.MusicController
import com.example.data.music.MusicPlayerState
import com.example.feature.music.CompactMusicDrawer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun ChallengesScreen(
    challenges: List<ChallengeEntity>,
    challengeDays: List<ChallengeDayEntity>,
    streakOf: (Long) -> Int,
    playerState: MusicPlayerState,
    musicLibrary: MusicLibraryUiState,
    musicController: MusicController,
    onPlayPlaylist: (Long, String?) -> Unit,
    onPlayAll: (Int) -> Unit,
    onUpsertChallenge: (ChallengeEntity) -> Unit,
    onDeleteChallenge: (ChallengeEntity) -> Unit,
    onToggleDay: (Long, Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showMusicPanel by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ch_header") {
                SectionHeader(
                    title = "Вызовы",
                    subtitle = "Ежедневная серия и календарь дней",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            GlassButton(
                                text = "Музыка",
                                icon = McIcons.Music,
                                onClick = { showMusicPanel = !showMusicPanel },
                                primary = showMusicPanel,
                                modifier = Modifier.testTag("challenges_music_button")
                            )
                            IconButton(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Создать вызов", tint = tokens.accent)
                            }
                        }
                    }
                )
            }

        if (challenges.isEmpty()) {
            item(key = "ch_empty") {
                EmptyStateCard(
                    icon = McIcons.Challenges,
                    title = "Активных вызовов нет",
                    description = "Создайте собственное испытание по дням и отмечайте выполнение каждый день.",
                    actionLabel = "Новый вызов",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(challenges, key = { it.id }) { ch ->
                val completedSet = remember(challengeDays, ch.id) {
                    challengeDays.filter { it.challengeId == ch.id && it.isCompleted }
                        .map { it.epochDay }
                        .toSet()
                }
                val startDay = remember(ch.createdAtMillis) {
                    Instant.ofEpochMilli(ch.createdAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                        .toEpochDay()
                }
                val streak = streakOf(ch.id)
                val todayDone = todayEpoch in completedSet

                GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                                Text(
                                    text = "${completedSet.size}/${ch.totalDays} дн · Серия: $streak · ${ch.dailyTarget}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.accent
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onUpsertChallenge(ch.copy(reminderEnabled = !ch.reminderEnabled)) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = if (ch.reminderEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                        contentDescription = "Напоминание",
                                        tint = if (ch.reminderEnabled) tokens.accent else tokens.textMuted
                                    )
                                }
                                IconButton(onClick = { onDeleteChallenge(ch) }, modifier = Modifier.size(44.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.danger)
                                }
                            }
                        }

                        if (ch.description.isNotBlank()) {
                            Text(ch.description, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                        }

                        // Calendar grid of days (tap any day up to today to toggle — supports retroactive marking!)
                        val displayDays = ch.totalDays.coerceIn(7, 45)
                        val rows = (0 until displayDays).chunked(7)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            rows.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    week.forEach { dayIdx ->
                                        val epoch = startDay + dayIdx
                                        val done = epoch in completedSet
                                        val isFuture = epoch > todayEpoch
                                        val isToday = epoch == todayEpoch
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = when {
                                                done -> tokens.accent.copy(alpha = 0.28f)
                                                isToday -> tokens.glassSurfaceElevated
                                                else -> tokens.glassSurface
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                when {
                                                    done -> tokens.accent
                                                    isToday -> tokens.textSecondary
                                                    else -> tokens.glassBorder
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .clickable(enabled = !isFuture) {
                                                    onToggleDay(ch.id, epoch, done)
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${dayIdx + 1}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                                                    color = when {
                                                        done -> tokens.accent
                                                        isFuture -> tokens.textMuted.copy(alpha = 0.45f)
                                                        else -> tokens.textPrimary
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    repeat(7 - week.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        GlassButton(
                            text = if (todayDone) "Сегодня выполнено (нажмите для отмены)" else "Отметить сегодня",
                            onClick = { onToggleDay(ch.id, todayEpoch, todayDone) },
                            primary = !todayDone,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        }

        AnimatedVisibility(
            visible = showMusicPanel,
            enter = fadeIn(tween(240)) + expandVertically(tween(260)) + slideInVertically(tween(260)) { it / 3 },
            exit = fadeOut(tween(200)) + shrinkVertically(tween(220)) + slideOutVertically(tween(220)) { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            CompactMusicDrawer(
                playerState = playerState,
                musicLibrary = musicLibrary,
                musicController = musicController,
                onPlayPlaylist = onPlayPlaylist,
                onPlayAll = onPlayAll,
                onCloseDrawer = { showMusicPanel = false }
            )
        }
    }

    if (showCreateDialog) {
        var cTitle by remember { mutableStateOf("") }
        var cDesc by remember { mutableStateOf("") }
        var cDays by remember { mutableStateOf("30") }
        var cTarget by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Новый вызов") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cTitle, onValueChange = { cTitle = it }, label = { Text("Название") }, singleLine = true)
                    OutlinedTextField(value = cTarget, onValueChange = { cTarget = it }, label = { Text("Цель дня (напр. 20 раз)") }, singleLine = true)
                    OutlinedTextField(
                        value = cDays,
                        onValueChange = { cDays = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Длительность (дней)") },
                        singleLine = true
                    )
                    OutlinedTextField(value = cDesc, onValueChange = { cDesc = it }, label = { Text("Описание") }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (cTitle.isNotBlank()) {
                        onUpsertChallenge(
                            ChallengeEntity(
                                title = cTitle.trim(),
                                description = cDesc.trim(),
                                totalDays = (cDays.toIntOrNull() ?: 30).coerceIn(1, 365),
                                dailyTarget = cTarget.trim().ifBlank { "Ежедневно" }
                            )
                        )
                        showCreateDialog = false
                    }
                }) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Отмена") } }
        )
    }
}
