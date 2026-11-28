package com.example.feature.profile

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.ModernSlider
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.model.AiProviderMode
import com.example.core.model.AtmosphereConfig
import com.example.core.model.AtmospherePresets
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.core.model.UserProfile
import com.example.data.local.LocalMediaStorage
import com.example.data.local.WeightEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ProfileSettingsScreen(
    initialTab: Int = 0, // 0 = Профиль, 1 = Здоровье, 2 = Настройки
    profile: UserProfile,
    weightEntries: List<WeightEntryEntity>,
    atmosphere: AtmosphereConfig,
    focusSettings: FocusSettings,
    notificationSettings: NotificationSettings,
    aiProvider: AiProviderMode,
    openAiApiKey: String,
    openAiModel: String,
    appUpdateUrl: String,
    onSaveAppUpdateUrl: (String) -> Unit,
    onUpdateProfile: (UserProfile) -> Unit,
    onUpsertWeightEntry: (WeightEntryEntity) -> Unit,
    onDeleteWeightEntry: (WeightEntryEntity) -> Unit,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit,
    onUpdateFocusSettings: (FocusSettings) -> Unit,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onSetAiProvider: (AiProviderMode) -> Unit,
    onSaveOpenAiConfig: (String, String) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val scope = rememberCoroutineScope()
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    var name by remember(profile.name) { mutableStateOf(profile.name) }
    var weight by remember(profile.weightKg) { mutableStateOf(profile.weightKg) }
    var targetWeight by remember(profile.targetWeightKg) { mutableStateOf(profile.targetWeightKg) }
    var height by remember(profile.heightCm) { mutableStateOf(profile.heightCm) }
    var age by remember(profile.age) { mutableStateOf(profile.age) }
    var gender by remember(profile.gender) { mutableStateOf(profile.gender) }
    var telegramChannel by remember(profile.telegramChannel) { mutableStateOf(profile.telegramChannel) }

    var newWeightInput by remember { mutableStateOf("") }
    var newWeightNote by remember { mutableStateOf("") }

    val bgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    LocalMediaStorage.saveBackgroundPhoto(context, uri, "global")
                } ?: uri.toString()
                onUpdateAtmosphere(atmosphere.copy(backgroundImageUri = saved))
            }
        }
    }

    val musicBgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    LocalMediaStorage.saveBackgroundPhoto(context, uri, "music")
                } ?: uri.toString()
                onUpdateAtmosphere(atmosphere.copy(musicBgImageUri = saved))
            }
        }
    }

    val focusBgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    LocalMediaStorage.saveBackgroundPhoto(context, uri, "focus")
                } ?: uri.toString()
                onUpdateAtmosphere(atmosphere.copy(focusBgImageUri = saved))
            }
        }
    }

    val ringtonePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            onUpdateNotifications(notificationSettings.copy(soundUri = uri?.toString()))
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onUpdateNotifications(notificationSettings.copy(enabled = granted))
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let(onExportBackup)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onImportBackup)
    }

    val latestWeightKg = weightEntries.firstOrNull()?.weightKg
        ?: profile.weightKg.replace(',', '.').toDoubleOrNull()
    val targetWeightVal = profile.targetWeightKg.replace(',', '.').toDoubleOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "prof_header") {
            SectionHeader(
                title = when (activeTab) {
                    0 -> "Профиль"
                    1 -> "Здоровье"
                    else -> "Настройки"
                },
                subtitle = when (activeTab) {
                    0 -> "Личные параметры и канал Telegram"
                    1 -> "Вес, цель и динамика измерений"
                    else -> "Оформление, живой фон, Focus, уведомления и бэкап"
                }
            )
        }

        item(key = "prof_tabs") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(label = "Профиль", selected = activeTab == 0, onClick = { activeTab = 0 })
                GlassChip(label = "Здоровье", selected = activeTab == 1, onClick = { activeTab = 1 })
                GlassChip(label = "Настройки", selected = activeTab == 2, onClick = { activeTab = 2 })
            }
        }

        when (activeTab) {
            // TAB 0: ПРОФИЛЬ
            0 -> {
                item(key = "prof_card") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Данные профиля", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Имя") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = weight,
                                    onValueChange = { weight = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text("Вес (кг)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = height,
                                    onValueChange = { height = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Рост (см)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = age,
                                    onValueChange = { age = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Возраст") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = gender,
                                    onValueChange = { gender = it },
                                    label = { Text("Пол") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = telegramChannel,
                                onValueChange = { telegramChannel = it },
                                label = { Text("Telegram-канал для идей (@username или ссылка)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GlassButton(
                                text = "Сохранить профиль",
                                onClick = {
                                    onUpdateProfile(
                                        profile.copy(
                                            name = name.trim().ifBlank { "Вова" },
                                            weightKg = weight.trim(),
                                            heightCm = height.trim(),
                                            age = age.trim(),
                                            gender = gender.trim(),
                                            telegramChannel = telegramChannel.trim()
                                        )
                                    )
                                    onShowMessage("Профиль обновлён")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // TAB 1: ЗДОРОВЬЕ
            1 -> {
                item(key = "health_weight_hero") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Текущий вес", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                                    Text(
                                        text = if (latestWeightKg != null) "${"%.1f".format(latestWeightKg)} кг" else "Не задан",
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontFamily = MonoTabularFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tokens.textPrimary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = tokens.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("Цель", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                                        Text(
                                            text = if (targetWeightVal != null) "${"%.1f".format(targetWeightVal)} кг" else "—",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = MonoTabularFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = tokens.accent
                                        )
                                    }
                                }
                            }
                            if (latestWeightKg != null && targetWeightVal != null) {
                                val diff = latestWeightKg - targetWeightVal
                                val diffText = when {
                                    kotlin.math.abs(diff) < 0.1 -> "Целевой вес достигнут"
                                    diff > 0 -> "До цели: -${"%.1f".format(diff)} кг"
                                    else -> "До цели: +${"%.1f".format(-diff)} кг"
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = tokens.cardSurface,
                                    border = BorderStroke(1.dp, tokens.cardBorder)
                                ) {
                                    Text(
                                        text = diffText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.accent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = targetWeight,
                                    onValueChange = { targetWeight = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text("Целевой вес (кг)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                GlassButton(
                                    text = "Задать",
                                    onClick = {
                                        onUpdateProfile(profile.copy(targetWeightKg = targetWeight.trim()))
                                        onShowMessage("Целевой вес обновлён")
                                    }
                                )
                            }
                        }
                    }
                }

                item(key = "health_log_weight") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Записать измерение веса", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newWeightInput,
                                    onValueChange = { newWeightInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text("Вес (кг)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newWeightNote,
                                    onValueChange = { newWeightNote = it },
                                    label = { Text("Заметка") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                            GlassButton(
                                text = "Добавить измерение",
                                icon = Icons.Rounded.Add,
                                onClick = {
                                    val wVal = newWeightInput.replace(',', '.').toDoubleOrNull()
                                    if (wVal != null && wVal > 20.0 && wVal < 350.0) {
                                        onUpsertWeightEntry(
                                            WeightEntryEntity(
                                                weightKg = wVal,
                                                note = newWeightNote.trim()
                                            )
                                        )
                                        onUpdateProfile(profile.copy(weightKg = "%.1f".format(wVal).replace(',', '.')))
                                        weight = "%.1f".format(wVal).replace(',', '.')
                                        newWeightInput = ""
                                        newWeightNote = ""
                                        onShowMessage("Вес записан")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (weightEntries.size >= 2) {
                    item(key = "health_weight_chart") {
                        val chronological = remember(weightEntries) { weightEntries.take(14).reversed() }
                        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Динамика веса", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                val minW = (chronological.minOf { it.weightKg } - 1.5)
                                val maxW = (chronological.maxOf { it.weightKg } + 1.5)
                                val range = (maxW - minW).coerceAtLeast(1.0)
                                val lineColor = tokens.accent
                                val gridColor = tokens.cardBorder.copy(alpha = 0.6f)
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                ) {
                                    val pts = chronological.mapIndexed { idx, e ->
                                        val x = if (chronological.size == 1) size.width / 2f
                                        else (idx.toFloat() / (chronological.size - 1)) * (size.width - 24f) + 12f
                                        val normY = ((e.weightKg - minW) / range).toFloat().coerceIn(0f, 1f)
                                        val y = size.height - 14f - normY * (size.height - 28f)
                                        Offset(x, y)
                                    }
                                    if (targetWeightVal != null && targetWeightVal in minW..maxW) {
                                        val tNorm = ((targetWeightVal - minW) / range).toFloat()
                                        val ty = size.height - 14f - tNorm * (size.height - 28f)
                                        drawLine(
                                            color = tokens.success.copy(alpha = 0.6f),
                                            start = Offset(0f, ty),
                                            end = Offset(size.width, ty),
                                            strokeWidth = 2f
                                        )
                                    }
                                    drawLine(color = gridColor, start = Offset(0f, size.height * 0.5f), end = Offset(size.width, size.height * 0.5f), strokeWidth = 1f)
                                    val path = Path().apply {
                                        pts.forEachIndexed { idx, p ->
                                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = lineColor,
                                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                    pts.forEach { p ->
                                        drawCircle(color = lineColor, radius = 7f, center = p)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "health_history_title") {
                    Text(
                        text = "История измерений (${weightEntries.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                }

                if (weightEntries.isEmpty()) {
                    item(key = "health_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.MonitorWeight,
                            title = "Записей веса пока нет",
                            description = "Регулярно добавляйте текущий вес выше, чтобы отслеживать динамику к цели."
                        )
                    }
                } else {
                    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                    items(weightEntries, key = { it.id }) { entry ->
                        val dateStr = Instant.ofEpochMilli(entry.recordedAtMillis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDateTime()
                            .format(fmt)
                        GlassCard(contentPadding = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${"%.1f".format(entry.weightKg)} кг",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = MonoTabularFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = if (entry.note.isNotBlank()) "$dateStr · ${entry.note}" else dateStr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                                IconButton(onClick = { onDeleteWeightEntry(entry) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2: НАСТРОЙКИ
            else -> {
                // 1. Atmosphere presets, custom accent & preset export
                item(key = "atmosphere_card") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Цветовые пресеты (${AtmospherePresets.all.size})", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                TextButton(
                                    onClick = {
                                        val exportJson = JSONObject().apply {
                                            put("presetId", atmosphere.presetId)
                                            put("presetName", atmosphere.preset.name)
                                            put("accentArgb", atmosphere.effectiveAccent.toArgb())
                                            put("amoled", atmosphere.amoledBlackEnabled)
                                            put("animations", atmosphere.animationsEnabled)
                                            put("cardCornerRadiusDp", atmosphere.cardCornerRadiusDp)
                                            put("cardBrightness", atmosphere.cardBrightness)
                                            put("focusGradientBrightness", focusSettings.gradientBrightness)
                                        }.toString(2)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, exportJson)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Экспорт темы"))
                                    }
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Экспорт", color = tokens.accent)
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(AtmospherePresets.all, key = { it.id }) { p ->
                                    val selected = atmosphere.presetId == p.id
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) p.accent else tokens.cardBorder),
                                        modifier = Modifier
                                            .size(width = 132.dp, height = 74.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                onUpdateAtmosphere(atmosphere.copy(presetId = p.id, customAccentArgb = null))
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.linearGradient(listOf(p.baseBg, p.liquid1, p.liquid3.copy(alpha = 0.65f)))
                                                )
                                                .padding(10.dp),
                                            contentAlignment = Alignment.BottomStart
                                        ) {
                                            Text(
                                                text = p.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            Text("Акцентный цвет", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                            val accentSwatches = listOf(
                                null,
                                Color(0xFFB8A9FF),
                                Color(0xFF72F2CE),
                                Color(0xFFFF9B73),
                                Color(0xFF7CC6FF),
                                Color(0xFFF7CE77),
                                Color(0xFFF5B5CE)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(accentSwatches) { swatch ->
                                    val isSelected = (swatch == null && atmosphere.customAccentArgb == null) ||
                                        (swatch != null && atmosphere.customAccentArgb == swatch.toArgb().toLong())
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(swatch ?: atmosphere.preset.accent)
                                            .clickable {
                                                onUpdateAtmosphere(
                                                    atmosphere.copy(customAccentArgb = swatch?.toArgb()?.toLong())
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Card color, brightness & geometry customization
                item(key = "card_appearance_card") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Карточки и поверхности", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)

                            Text("Цвет карточек", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                            val cardSwatches = listOf(
                                null to "Пресет",
                                Color(0xFF000000) to "Чёрный",
                                Color(0xFF131620) to "Графит",
                                Color(0xFF16202C) to "Сталь",
                                Color(0xFF1C172E) to "Индиго",
                                Color(0xFF13221B) to "Хвоя",
                                Color(0xFF241614) to "Янтарь",
                                Color(0xFF24141E) to "Рубин"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(cardSwatches) { (swatch, label) ->
                                    val selected = (swatch == null && atmosphere.cardColorArgb == null) ||
                                        (swatch != null && atmosphere.cardColorArgb == swatch.toArgb().toLong())
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = swatch ?: atmosphere.preset.surfaceBg,
                                            border = BorderStroke(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) tokens.accent else tokens.cardBorder
                                            ),
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    onUpdateAtmosphere(
                                                        atmosphere.copy(cardColorArgb = swatch?.toArgb()?.toLong())
                                                    )
                                                }
                                        ) {
                                            if (selected) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(tokens.accent)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) tokens.accent else tokens.textMuted
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Яркость карточек: ${(atmosphere.cardBrightness.coerceIn(0f, 1f) * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                            ModernSlider(
                                value = atmosphere.cardBrightness.coerceIn(0f, 1f),
                                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardBrightness = it.coerceIn(0f, 1f))) },
                                valueRange = 0f..1f
                            )

                            Text(
                                text = "Контраст рамок карточек: ${(atmosphere.cardBorderIntensity.coerceIn(0f, 1f) * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                            ModernSlider(
                                value = atmosphere.cardBorderIntensity.coerceIn(0f, 1f),
                                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardBorderIntensity = it.coerceIn(0f, 1f))) },
                                valueRange = 0f..1f
                            )

                            Text("Скругление карточек: ${atmosphere.cardCornerRadiusDp} dp", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                            ModernSlider(
                                value = atmosphere.cardCornerRadiusDp.toFloat(),
                                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardCornerRadiusDp = it.toInt())) },
                                valueRange = 12f..32f
                            )

                            SettingSwitchRow("Повышенный контраст карточек", atmosphere.highContrastCards) {
                                onUpdateAtmosphere(atmosphere.copy(highContrastCards = it))
                            }
                            SettingSwitchRow("Мягкие тени карточек", atmosphere.softShadowsEnabled) {
                                onUpdateAtmosphere(atmosphere.copy(softShadowsEnabled = it))
                            }
                        }
                    }
                }

                // 3. Global Live Background & AMOLED toggles
                item(key = "visual_settings_card") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Визуализация и общий фон", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)

                            SettingSwitchRow("AMOLED-режим (чистый чёрный фон)", atmosphere.amoledBlackEnabled) {
                                onUpdateAtmosphere(atmosphere.copy(amoledBlackEnabled = it))
                            }
                            SettingSwitchRow("Плавная анимация фона", atmosphere.animationsEnabled) {
                                onUpdateAtmosphere(atmosphere.copy(animationsEnabled = it))
                            }
                            SettingSwitchRow("Вспышки и волны при касании", atmosphere.touchReactionEnabled) {
                                onUpdateAtmosphere(atmosphere.copy(touchReactionEnabled = it))
                            }
                            if (atmosphere.touchReactionEnabled) {
                                Text(
                                    text = "Яркость вспышек при касании: ${(atmosphere.touchFlashIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = atmosphere.touchFlashIntensity.coerceIn(0.05f, 1.0f),
                                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(touchFlashIntensity = it.coerceIn(0.05f, 1.0f))) },
                                    valueRange = 0.05f..1.0f
                                )
                                SettingSwitchRow("Вспышки в графе связей", atmosphere.graphTouchFlashesEnabled) {
                                    onUpdateAtmosphere(atmosphere.copy(graphTouchFlashesEnabled = it))
                                }
                            }
                            SettingSwitchRow("Параллакс по гироскопу", atmosphere.gyroParallaxEnabled) {
                                onUpdateAtmosphere(atmosphere.copy(gyroParallaxEnabled = it))
                            }

                            Text(
                                text = "Интенсивность подсветки: ${(atmosphere.fluidIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                            ModernSlider(
                                value = atmosphere.fluidIntensity.coerceIn(0.05f, 1.0f),
                                onValueChange = { onUpdateAtmosphere(atmosphere.copy(fluidIntensity = it.coerceIn(0.05f, 1.0f))) },
                                valueRange = 0.05f..1.0f
                            )

                            Text(
                                text = "Скорость переливания градиента: ${"%.1f".format(atmosphere.fluidSpeed)}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                            ModernSlider(
                                value = atmosphere.fluidSpeed.coerceIn(0.1f, 2.5f),
                                onValueChange = { onUpdateAtmosphere(atmosphere.copy(fluidSpeed = it.coerceIn(0.1f, 2.5f))) },
                                valueRange = 0.1f..2.5f
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassButton(
                                    text = "Фоновая картинка",
                                    onClick = {
                                        bgPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    primary = false,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!atmosphere.backgroundImageUri.isNullOrBlank()) {
                                    TextButton(onClick = { onUpdateAtmosphere(atmosphere.copy(backgroundImageUri = null)) }) {
                                        Text("Сбросить", color = tokens.danger)
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Customizable Music Background & Gradient Light
                item(key = "music_bg_settings_card") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Фон и свет в Музыке", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            SettingSwitchRow("Градиентовый свет в Музыке", atmosphere.musicGradientEnabled) {
                                onUpdateAtmosphere(atmosphere.copy(musicGradientEnabled = it))
                            }
                            SettingSwitchRow("Чистый чёрный AMOLED в Музыке", atmosphere.musicAmoledBlack) {
                                onUpdateAtmosphere(atmosphere.copy(musicAmoledBlack = it))
                            }

                            Text("Палитра фона Музыки", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "music_preset_follow") {
                                    GlassChip(
                                        label = "Как в теме",
                                        selected = atmosphere.musicBgPresetId == null,
                                        onClick = { onUpdateAtmosphere(atmosphere.copy(musicBgPresetId = null)) }
                                    )
                                }
                                items(AtmospherePresets.all, key = { "music_${it.id}" }) { p ->
                                    GlassChip(
                                        label = p.name,
                                        selected = atmosphere.musicBgPresetId == p.id,
                                        onClick = { onUpdateAtmosphere(atmosphere.copy(musicBgPresetId = p.id)) }
                                    )
                                }
                            }

                            Text("Цвет градиентового света", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                            val musicAccentSwatches = listOf(
                                null,
                                Color(0xFFB8A9FF),
                                Color(0xFF72F2CE),
                                Color(0xFFFF9B73),
                                Color(0xFF7CC6FF),
                                Color(0xFFF7CE77),
                                Color(0xFFF5B5CE)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(musicAccentSwatches) { swatch ->
                                    val selected = (swatch == null && atmosphere.musicCustomAccentArgb == null) ||
                                        (swatch != null && atmosphere.musicCustomAccentArgb == swatch.toArgb().toLong())
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(swatch ?: atmosphere.musicPreset.accent)
                                            .clickable {
                                                onUpdateAtmosphere(
                                                    atmosphere.copy(musicCustomAccentArgb = swatch?.toArgb()?.toLong())
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black)
                                            )
                                        }
                                    }
                                }
                            }

                            if (atmosphere.musicGradientEnabled) {
                                Text(
                                    text = "Яркость градиента Музыки: ${(atmosphere.musicGradientIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = atmosphere.musicGradientIntensity.coerceIn(0.05f, 1.0f),
                                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientIntensity = it.coerceIn(0.05f, 1.0f))) },
                                    valueRange = 0.05f..1.0f
                                )
                                Text(
                                    text = "Скорость переливания в Музыке: ${"%.1f".format(atmosphere.musicGradientSpeed)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = atmosphere.musicGradientSpeed.coerceIn(0.1f, 2.5f),
                                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientSpeed = it.coerceIn(0.1f, 2.5f))) },
                                    valueRange = 0.1f..2.5f
                                )
                                Text(
                                    text = "Резкость градиента и вспышек: ${(atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f) * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f),
                                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientSharpness = it.coerceIn(0.1f, 1.0f))) },
                                    valueRange = 0.1f..1.0f
                                )
                                Text(
                                    text = "Реакция вспышек на музыку: ${(atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f) * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f),
                                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicAudioReactivity = it.coerceIn(0.0f, 1.5f))) },
                                    valueRange = 0.0f..1.5f
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassButton(
                                    text = "Картинка фона Музыки",
                                    onClick = {
                                        musicBgPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    primary = false,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!atmosphere.musicBgImageUri.isNullOrBlank()) {
                                    TextButton(onClick = { onUpdateAtmosphere(atmosphere.copy(musicBgImageUri = null)) }) {
                                        Text("Сбросить", color = tokens.danger)
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Focus Settings & Focus Gradient Brightness
                item(key = "focus_settings_card") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Настройки Focus", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)

                            SettingSwitchRow("AMOLED чёрный фон в Focus", atmosphere.focusAmoledBlack) {
                                onUpdateAtmosphere(atmosphere.copy(focusAmoledBlack = it))
                            }
                            SettingSwitchRow("Переливающийся градиент в Focus", atmosphere.focusGradientEnabled) {
                                onUpdateAtmosphere(atmosphere.copy(focusGradientEnabled = it))
                            }

                            Text("Палитра градиента Focus", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "focus_preset_follow") {
                                    GlassChip(
                                        label = "Как в теме",
                                        selected = atmosphere.focusBgPresetId == null,
                                        onClick = { onUpdateAtmosphere(atmosphere.copy(focusBgPresetId = null)) }
                                    )
                                }
                                items(AtmospherePresets.all, key = { "focus_${it.id}" }) { p ->
                                    GlassChip(
                                        label = p.name,
                                        selected = atmosphere.focusBgPresetId == p.id,
                                        onClick = { onUpdateAtmosphere(atmosphere.copy(focusBgPresetId = p.id)) }
                                    )
                                }
                            }

                            if (atmosphere.focusGradientEnabled) {
                                Text(
                                    text = "Яркость градиента Focus: ${(focusSettings.gradientBrightness.coerceIn(0.05f, 1.0f) * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accent
                                )
                                Text(
                                    text = "Высокий контраст между чистым чёрным AMOLED и яркими волнами градиента.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = focusSettings.gradientBrightness.coerceIn(0.05f, 1.0f),
                                    onValueChange = {
                                        onUpdateFocusSettings(
                                            focusSettings.copy(gradientBrightness = it.coerceIn(0.05f, 1.0f))
                                        )
                                    },
                                    valueRange = 0.05f..1.0f
                                )

                                Text(
                                    text = "Усиление вспышек под музыку: +${focusSettings.focusFlashBoostPercent.coerceIn(0, 200)}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accent
                                )
                                Text(
                                    text = "Настраивает, насколько сильно вспыхивает свет в режиме Focus в такт громкости музыки.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = focusSettings.focusFlashBoostPercent.coerceIn(0, 200).toFloat(),
                                    onValueChange = {
                                        onUpdateFocusSettings(
                                            focusSettings.copy(focusFlashBoostPercent = it.toInt().coerceIn(0, 200))
                                        )
                                    },
                                    valueRange = 0f..200f,
                                    modifier = Modifier.testTag("focus_flash_boost_slider")
                                )

                                Text(
                                    text = "Скорость переливания в Focus: ${"%.1f".format(atmosphere.focusGradientSpeed)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                ModernSlider(
                                    value = atmosphere.focusGradientSpeed.coerceIn(0.1f, 2.5f),
                                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(focusGradientSpeed = it.coerceIn(0.1f, 2.5f))) },
                                    valueRange = 0.1f..2.5f
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassButton(
                                    text = "Картинка фона Focus",
                                    onClick = {
                                        focusBgPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    primary = false,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!atmosphere.focusBgImageUri.isNullOrBlank()) {
                                    TextButton(onClick = { onUpdateAtmosphere(atmosphere.copy(focusBgImageUri = null)) }) {
                                        Text("Сбросить", color = tokens.danger)
                                    }
                                }
                            }

                            SettingSwitchRow(
                                title = "Завершать фокус при сворачивании (для DeX можно выкл.)",
                                checked = focusSettings.stopOnMinimize
                            ) {
                                onUpdateFocusSettings(focusSettings.copy(stopOnMinimize = it))
                            }
                            Text("Дневная цель: ${focusSettings.dailyGoalMinutes} мин", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                            ModernSlider(
                                value = focusSettings.dailyGoalMinutes.toFloat(),
                                onValueChange = { onUpdateFocusSettings(focusSettings.copy(dailyGoalMinutes = it.toInt())) },
                                valueRange = 15f..360f
                            )
                        }
                    }
                }

                // 5a. AI Assistant configuration (Gemini + ChatGPT)
                item(key = "ai_assistant_settings_card") {
                    var keyDraft by remember(openAiApiKey) { mutableStateOf(openAiApiKey) }
                    var modelDraft by remember(openAiModel) { mutableStateOf(openAiModel) }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent)
                                Text(
                                    text = "ИИ-помощник (Gemini / ChatGPT)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassChip(
                                    label = "Gemini",
                                    selected = aiProvider == AiProviderMode.GEMINI,
                                    onClick = { onSetAiProvider(AiProviderMode.GEMINI) }
                                )
                                GlassChip(
                                    label = "ChatGPT",
                                    selected = aiProvider == AiProviderMode.CHATGPT,
                                    onClick = { onSetAiProvider(AiProviderMode.CHATGPT) }
                                )
                            }
                            Text(
                                text = "Gemini работает автоматически через Firebase AI Logic. Для ChatGPT укажите свой OpenAI API-ключ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                            OutlinedTextField(
                                value = keyDraft,
                                onValueChange = { keyDraft = it },
                                label = { Text("OpenAI API Key (для ChatGPT)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("gpt-4o-mini", "gpt-4o", "o4-mini")) { m ->
                                    GlassChip(
                                        label = m,
                                        selected = modelDraft == m,
                                        onClick = { modelDraft = m }
                                    )
                                }
                            }
                            GlassButton(
                                text = "Сохранить настройки ИИ",
                                primary = false,
                                onClick = {
                                    onSaveOpenAiConfig(keyDraft.trim(), modelDraft.trim())
                                    onShowMessage("Настройки ИИ-помощника сохранены")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 5b. Experimental features (Space Graph Physics & What If Tab)
                item(key = "experimental_features_card") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent)
                                Text(
                                    text = "Экспериментальные функции",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                            }
                            SettingSwitchRow(
                                title = "Космическая физика графа связей",
                                checked = atmosphere.graphSpacePhysicsEnabled,
                                switchModifier = Modifier.testTag("graph_space_physics_switch")
                            ) {
                                onUpdateAtmosphere(atmosphere.copy(graphSpacePhysicsEnabled = it))
                            }
                            Text(
                                text = "Заметки с большим объёмом информации становятся крупнее и сильнее притягивают соседние узлы, выстраиваясь в спокойную космическую систему.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                            SettingSwitchRow(
                                title = "What If (Вкладка)",
                                checked = atmosphere.whatIfEnabled,
                                switchModifier = Modifier.testTag("what_if_enabled_switch")
                            ) {
                                onUpdateAtmosphere(atmosphere.copy(whatIfEnabled = it))
                            }
                            Text(
                                text = "Офлайн-симулятор альтернативных сценариев с ветками решений, расчётом капитала, времени, энергии и детектором узких мест (во «Все разделы» и Ctrl+9 в DeX).",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }

                // 4. Notifications & Quiet Hours
                item(key = "notifications_card") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Уведомления и тихие часы", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            SettingSwitchRow(
                                title = "Ежедневное напоминание",
                                checked = notificationSettings.enabled
                            ) { wantEnable ->
                                if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateNotifications(notificationSettings.copy(enabled = wantEnable))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Время: %02d:%02d".format(notificationSettings.reminderHour, notificationSettings.reminderMinute),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = tokens.textPrimary
                                )
                                Row {
                                    TextButton(onClick = {
                                        val nextH = (notificationSettings.reminderHour + 1) % 24
                                        onUpdateNotifications(notificationSettings.copy(reminderHour = nextH))
                                    }) { Text("+1 час", color = tokens.accent) }
                                    TextButton(onClick = {
                                        val nextM = (notificationSettings.reminderMinute + 15) % 60
                                        onUpdateNotifications(notificationSettings.copy(reminderMinute = nextM))
                                    }) { Text("+15 мин", color = tokens.accent) }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Тихие часы: %02d:00 – %02d:00".format(notificationSettings.quietStartHour, notificationSettings.quietEndHour),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                                TextButton(onClick = {
                                    val nextStart = (notificationSettings.quietStartHour + 1) % 24
                                    onUpdateNotifications(notificationSettings.copy(quietStartHour = nextStart))
                                }) { Text("Сдвинуть", color = tokens.accent) }
                            }
                            GlassButton(
                                text = if (notificationSettings.soundUri == null) "Выбрать звук уведомления" else "Звук выбран · Изменить",
                                primary = false,
                                onClick = {
                                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    }
                                    ringtonePicker.launch(intent)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 5. Backup Export / Import (Widgets removed from settings; system desktop widgets still active)
                item(key = "backup_card") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Резервное копирование", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(
                                text = "Экспортируйте или восстановите все данные и настройки одним ZIP/JSON-файлом.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassButton(
                                    text = "Экспорт ZIP",
                                    onClick = { exportLauncher.launch("main_character_backup.zip") },
                                    primary = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_backup_button")
                                )
                                GlassButton(
                                    text = "Импорт ZIP/JSON",
                                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
                                    primary = false,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("import_backup_button")
                                )
                            }
                        }
                    }
                }

                // 6. Seamless APK Updates without deleting data
                item(key = "app_update_card") {
                    var updateLinkDraft by remember(appUpdateUrl) { mutableStateOf(appUpdateUrl) }
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = tokens.accent)
                                Text(
                                    text = "Обновление приложения",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                            }
                            val signingFingerprint = remember(context) { readAppSigningSha256Prefix(context) }
                            Text(
                                text = "Версия: ${BuildConfig.VERSION_NAME} (код сборки ${BuildConfig.VERSION_CODE}). Пакет: ${BuildConfig.APPLICATION_ID}. Подпись APK (SHA-256): $signingFingerprint. Все новые сборки используют единый ключ и монотонный versionCode — кнопка «Обновить» сохраняет данные и фото.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                            OutlinedTextField(
                                value = updateLinkDraft,
                                onValueChange = { updateLinkDraft = it },
                                label = { Text("Ссылка на GitHub-репозиторий / Releases / APK") },
                                placeholder = { Text("https://github.com/user/repo") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassButton(
                                    text = "Сохранить ссылку",
                                    primary = false,
                                    onClick = {
                                        onSaveAppUpdateUrl(updateLinkDraft)
                                        onShowMessage("Ссылка обновлений сохранена")
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                GlassButton(
                                    text = "Скачать APK",
                                    primary = true,
                                    onClick = {
                                        val raw = updateLinkDraft.trim()
                                        if (raw.isEmpty()) {
                                            onShowMessage("Укажите ссылку на GitHub-репозиторий, Releases или APK")
                                        } else {
                                            val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                                            val normalized = resolveDirectApkOrReleaseUrl(withScheme)
                                            onSaveAppUpdateUrl(raw)
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                                            }.onFailure {
                                                onShowMessage("Не удалось открыть ссылку")
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveDirectApkOrReleaseUrl(url: String): String {
    val clean = url.trim().trimEnd('/')
    val repoOnlyRegex = Regex("^https?://github\\.com/([^/]+)/([^/]+)$", RegexOption.IGNORE_CASE)
    return if (repoOnlyRegex.matches(clean)) {
        "$clean/releases/latest/download/MainCharacter-latest.apk"
    } else {
        url
    }
}

@Suppress("DEPRECATION")
private fun readAppSigningSha256Prefix(context: Context): String {
    return runCatching {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return "недоступен"
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        digest.take(6).joinToString(":") { "%02X".format(it) }
    }.getOrDefault("недоступен")
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    switchModifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalMcTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = switchModifier)
    }
}
