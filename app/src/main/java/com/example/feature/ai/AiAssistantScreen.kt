package com.example.feature.ai

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ai.AiChatMessage
import com.example.core.ai.AiContextSnapshot
import com.example.core.ai.AiGenerationState
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.model.AiProviderMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AiAssistantScreen(
    provider: AiProviderMode,
    openAiApiKey: String,
    openAiModel: String,
    contextSnapshot: AiContextSnapshot,
    messages: List<AiChatMessage>,
    generationState: AiGenerationState,
    onSendPrompt: (String) -> Unit,
    onSelectProvider: (AiProviderMode) -> Unit,
    onSaveOpenAiConfig: (apiKey: String, model: String) -> Unit,
    onClearChat: () -> Unit,
    onCreateReminderFromText: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showContextPreview by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val quickPrompts = remember {
        listOf(
            "Разбери мои текущие цели и что делать сегодня",
            "Проанализируй мои финансы и расходы за месяц",
            "Какие напоминания и проекты сейчас горят?",
            "Как улучшить фокус и дойти до цели быстрее?"
        )
    }

    LaunchedEffect(messages.size, generationState) {
        val targetIndex = (messages.size + if (generationState is AiGenerationState.Streaming) 1 else 0)
            .coerceAtLeast(0)
        if (targetIndex > 0) {
            runCatching { listState.animateScrollToItem(targetIndex) }
        }
    }

    val isStreaming = generationState is AiGenerationState.Streaming

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "ИИ-помощник",
                subtitle = "Знает ваши цели, финансы, фокус и задачи",
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Очистить чат",
                        tint = tokens.textSecondary
                    )
                }
                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Настройки ИИ",
                        tint = tokens.accent
                    )
                }
            }
        }

        // Provider Switcher + Live Context Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassChip(
                label = "Gemini",
                selected = provider == AiProviderMode.GEMINI,
                onClick = { onSelectProvider(AiProviderMode.GEMINI) },
                modifier = Modifier.testTag("ai_provider_gemini")
            )
            GlassChip(
                label = if (openAiApiKey.isBlank()) "ChatGPT (нужен ключ)" else "ChatGPT",
                selected = provider == AiProviderMode.CHATGPT,
                onClick = {
                    onSelectProvider(AiProviderMode.CHATGPT)
                    if (openAiApiKey.isBlank()) showSettingsDialog = true
                },
                modifier = Modifier.testTag("ai_provider_chatgpt")
            )
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = tokens.cardSurface,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier.clickable { showContextPreview = !showContextPreview }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Контекст",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accent
                    )
                    Icon(
                        imageVector = if (showContextPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Показать данные контекста",
                        tint = tokens.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = showContextPreview) {
            GlassCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Актуальная сводка передаётся ассистенту локально при запросе:",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accent
                    )
                    Text(
                        text = "Проектов: ${contextSnapshot.activeProjectsCount} · Напоминаний: ${contextSnapshot.pendingRemindersCount} · Фокус: ${contextSnapshot.focusMinutesToday}/${contextSnapshot.focusGoalMinutes} мин · Баланс: ${"%.0f".format(contextSnapshot.rubBalance)} ₽",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = contextSnapshot.promptContext.lineSequence().take(8).joinToString("\n"),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (generationState is AiGenerationState.Error) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = tokens.danger.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = generationState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.danger,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        // Conversation List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            if (messages.isEmpty() && !isStreaming) {
                item(key = "ai_welcome") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = tokens.accent
                                )
                                Text(
                                    text = "Персональный стратег",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                            }
                            Text(
                                text = "Спросите про бюджет, приоритеты по проектам, прогресс в фокусе или попросите составить план действий на сегодня — ассистент уже видит все ваши актуальные записи.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                AiMessageBubble(
                    message = msg,
                    onCopy = {
                        clipboard.setText(AnnotatedString(msg.text))
                        onShowMessage("Текст скопирован")
                    },
                    onSaveAsReminder = {
                        val line = msg.text.lineSequence()
                            .map { it.trim().trimStart('-', '*', '•', '1', '2', '3', '.', ' ') }
                            .firstOrNull { it.length >= 4 }
                            ?.take(120)
                            ?: msg.text.take(120)
                        onCreateReminderFromText(line)
                        onShowMessage("Добавлено в «Напоминания»")
                    }
                )
            }

            if (generationState is AiGenerationState.Streaming) {
                item(key = "ai_streaming") {
                    GlassCard(
                        elevated = true,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = tokens.accent
                                )
                                Text(
                                    text = "${provider.label} печатает...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.accent
                                )
                            }
                            if (generationState.partialText.isNotEmpty()) {
                                Text(
                                    text = generationState.partialText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick prompts
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickPrompts) { qp ->
                GlassChip(
                    label = qp,
                    selected = false,
                    onClick = {
                        if (!isStreaming) onSendPrompt(qp)
                    }
                )
            }
        }

        // Input Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Спросить про цели, финансы, план...") },
                maxLines = 4,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            Surface(
                shape = CircleShape,
                color = if (inputText.isNotBlank() && !isStreaming) tokens.accent else tokens.cardSurfaceElevated,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .clickable(enabled = inputText.isNotBlank() && !isStreaming) {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            inputText = ""
                            onSendPrompt(trimmed)
                        }
                    }
                    .testTag("ai_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Отправить запрос",
                        tint = if (inputText.isNotBlank() && !isStreaming) Color(0xFF0A0B10) else tokens.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showSettingsDialog) {
        var keyDraft by remember(openAiApiKey) { mutableStateOf(openAiApiKey) }
        var modelDraft by remember(openAiModel) { mutableStateOf(openAiModel) }
        val openAiModels = listOf("gpt-4o-mini", "gpt-4o", "o4-mini")

        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Подключение ИИ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Gemini работает через Firebase AI Logic без ключа. Для ChatGPT (OpenAI) укажите ваш личный API-ключ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(
                            label = "Gemini",
                            selected = provider == AiProviderMode.GEMINI,
                            onClick = { onSelectProvider(AiProviderMode.GEMINI) }
                        )
                        GlassChip(
                            label = "ChatGPT",
                            selected = provider == AiProviderMode.CHATGPT,
                            onClick = { onSelectProvider(AiProviderMode.CHATGPT) }
                        )
                    }
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("OpenAI API Key (sk-...)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Модель ChatGPT", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(openAiModels) { m ->
                            GlassChip(
                                label = m,
                                selected = modelDraft == m,
                                onClick = { modelDraft = m }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveOpenAiConfig(keyDraft.trim(), modelDraft.trim())
                        showSettingsDialog = false
                        onShowMessage("Настройки ИИ сохранены")
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Закрыть") }
            }
        )
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    onCopy: () -> Unit,
    onSaveAsReminder: () -> Unit
) {
    val tokens = LocalMcTheme.current
    val timeText = remember(message.timestampMillis) {
        Instant.ofEpochMilli(message.timestampMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (message.isUser) tokens.accent.copy(alpha = 0.18f) else tokens.cardSurfaceElevated,
            border = BorderStroke(
                1.dp,
                if (message.isUser) tokens.accent.copy(alpha = 0.45f) else tokens.cardBorder
            ),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (message.isUser) "Вы" else message.providerLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (message.isUser) tokens.accent else tokens.textSecondary
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                        color = tokens.textMuted
                    )
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary
                )

                if (!message.isUser) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.cardSurface,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.clickable(onClick = onCopy)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Копировать",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("Копия", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.clickable(onClick = onSaveAsReminder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddTask,
                                    contentDescription = "Создать напоминание",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("В напоминания", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}
