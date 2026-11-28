package com.example.feature.ideas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.model.DefaultTimelineCategories
import com.example.data.local.IdeaCategoryEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.LocalMediaStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineEditorDialog(
    initialEntry: IdeaEntity?,
    initialEpochDay: Long,
    customCategories: List<IdeaCategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (IdeaEntity) -> Unit,
    onOpenCategories: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val scope = rememberCoroutineScope()

    val isEditing = initialEntry != null
    var title by remember(initialEntry) { mutableStateOf(initialEntry?.title.orEmpty()) }
    var body by remember(initialEntry) { mutableStateOf(initialEntry?.body.orEmpty()) }
    var location by remember(initialEntry) { mutableStateOf(initialEntry?.location.orEmpty()) }
    var linkUrl by remember(initialEntry) { mutableStateOf(initialEntry?.linkUrl.orEmpty()) }
    var eventEpochDay by remember(initialEntry, initialEpochDay) {
        mutableLongStateOf(
            if (initialEntry != null) resolveIdeaEpochDay(initialEntry) else initialEpochDay
        )
    }

    val categoryOptions = remember(customCategories, initialEntry) {
        (DefaultTimelineCategories.builtIn + customCategories.map { it.name } + listOfNotNull(initialEntry?.category))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    var category by remember(initialEntry, categoryOptions) {
        mutableStateOf(
            initialEntry?.category?.takeIf { it.isNotBlank() }
                ?: DefaultTimelineCategories.builtIn.firstOrNull()
                ?: "Важные события"
        )
    }

    var photoRefs by remember(initialEntry) {
        mutableStateOf(
            if (initialEntry != null) {
                LocalMediaStorage.parsePhotoRefs(initialEntry.photoPathsJson, initialEntry.imageUri)
            } else {
                emptyList()
            }
        )
    }
    var isImportingPhotos by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var previewPhotoIndex by remember { mutableIntStateOf(-1) }

    val multiPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isImportingPhotos = true
                val added = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        LocalMediaStorage.saveTimelinePhoto(context, uri)
                    }
                }
                photoRefs = (photoRefs + added).distinct()
                isImportingPhotos = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Редактировать запись" else "Новое событие",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название события") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timeline_title_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.cardSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDatePicker = true }
                        .testTag("timeline_date_picker_trigger")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Дата события",
                                tint = tokens.accent
                            )
                            Column {
                                Text(
                                    text = "Дата события",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                                Text(
                                    text = formatEpochDayFull(eventEpochDay),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = tokens.textPrimary
                                )
                            }
                        }
                        Text(
                            text = "Изменить",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent
                        )
                    }
                }

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Описание, детали, заметка") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timeline_body_input")
                )

                Text(
                    text = "Категория",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(categoryOptions, key = { it }) { cat ->
                            GlassChip(
                                label = cat,
                                selected = category == cat,
                                onClick = { category = cat }
                            )
                        }
                    }
                    GlassChip(
                        label = "+ Своя",
                        selected = false,
                        onClick = onOpenCategories
                    )
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Место (необязательно)") },
                    leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it },
                    label = { Text("Ссылка (необязательно)") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Фотографии (${photoRefs.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary
                    )
                    GlassChip(
                        label = if (photoRefs.isEmpty()) "+ Выбрать фото" else "+ Ещё фото",
                        selected = true,
                        onClick = {
                            multiPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("timeline_pick_photos_button")
                    )
                }

                if (isImportingPhotos) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (photoRefs.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                multiPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = tokens.accent
                            )
                            Text(
                                text = "Можно добавить одно или несколько фото — они сохранятся локально в приложении",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        itemsIndexed(photoRefs, key = { idx, ref -> "${idx}_$ref" }) { idx, ref ->
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { previewPhotoIndex = idx }
                            ) {
                                AsyncImage(
                                    model = LocalMediaStorage.toCoilModel(context, ref),
                                    contentDescription = "Фото ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.68f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            photoRefs = photoRefs.filterIndexed { i, _ -> i != idx }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Убрать фото",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && !isImportingPhotos,
                onClick = {
                    val now = System.currentTimeMillis()
                    val encoded = LocalMediaStorage.encodePhotoRefs(photoRefs)
                    val entity = if (initialEntry != null) {
                        initialEntry.copy(
                            title = title.trim(),
                            body = body.trim(),
                            category = category.ifBlank { "Важные события" },
                            imageUri = photoRefs.firstOrNull(),
                            photoPathsJson = encoded,
                            linkUrl = linkUrl.trim(),
                            location = location.trim(),
                            eventEpochDay = eventEpochDay,
                            updatedAtMillis = now
                        )
                    } else {
                        IdeaEntity(
                            title = title.trim(),
                            body = body.trim(),
                            category = category.ifBlank { "Важные события" },
                            imageUri = photoRefs.firstOrNull(),
                            photoPathsJson = encoded,
                            linkUrl = linkUrl.trim(),
                            location = location.trim(),
                            eventEpochDay = eventEpochDay,
                            createdAtMillis = now,
                            updatedAtMillis = now
                        )
                    }
                    onSave(entity)
                },
                modifier = Modifier.testTag("timeline_save_button")
            ) {
                Text(if (isEditing) "Сохранить" else "Добавить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )

    if (showDatePicker) {
        val initialMillis = remember(eventEpochDay) {
            LocalDate.ofEpochDay(eventEpochDay)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            eventEpochDay = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showDatePicker = false
                    }
                ) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (previewPhotoIndex in photoRefs.indices) {
        TimelinePhotoViewerDialog(
            title = title.ifBlank { "Предпросмотр" },
            dateText = formatEpochDayFull(eventEpochDay),
            photoRefs = photoRefs,
            initialIndex = previewPhotoIndex,
            onDismiss = { previewPhotoIndex = -1 }
        )
    }
}

@Composable
fun TimelinePhotoViewerDialog(
    title: String,
    dateText: String,
    photoRefs: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit
) {
    if (photoRefs.isEmpty()) return
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    var currentIndex by remember(photoRefs, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, photoRefs.lastIndex))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xEE05060A),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = "$dateText · ${currentIndex + 1} / ${photoRefs.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = LocalMediaStorage.toCoilModel(context, photoRefs[currentIndex]),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (photoRefs.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassButton(
                            text = "Назад",
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            primary = false,
                            enabled = currentIndex > 0,
                            onClick = { if (currentIndex > 0) currentIndex -= 1 },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        GlassButton(
                            text = "Далее",
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            primary = true,
                            enabled = currentIndex < photoRefs.lastIndex,
                            onClick = { if (currentIndex < photoRefs.lastIndex) currentIndex += 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TimelineCategoriesDialog(
    customCategories: List<IdeaCategoryEntity>,
    onDismiss: () -> Unit,
    onUpsertCategory: (IdeaCategoryEntity) -> Unit,
    onRenameCategory: (IdeaCategoryEntity, String) -> Unit,
    onDeleteCategory: (IdeaCategoryEntity) -> Unit,
    onCategoryDeleted: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    var newCatName by remember { mutableStateOf("") }
    var editingCat by remember { mutableStateOf<IdeaCategoryEntity?>(null) }
    var editingCatText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Категории My Timeline") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Базовые: ${DefaultTimelineCategories.builtIn.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        label = { Text("Своя категория") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newCatName.isNotBlank()) {
                                onUpsertCategory(IdeaCategoryEntity(name = newCatName.trim()))
                                newCatName = ""
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Добавить", tint = tokens.accent)
                    }
                }

                if (customCategories.isEmpty()) {
                    Text(
                        text = "Своих категорий пока нет — можете добавить любую выше.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textMuted
                    )
                } else {
                    customCategories.forEach { cat ->
                        if (editingCat?.id == cat.id) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = editingCatText,
                                    onValueChange = { editingCatText = it },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        if (editingCatText.isNotBlank()) {
                                            onRenameCategory(cat, editingCatText)
                                            editingCat = null
                                        }
                                    }
                                ) { Text("Ок") }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingCat = cat
                                            editingCatText = cat.name
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Переименовать", tint = tokens.textSecondary)
                                    }
                                    IconButton(
                                        onClick = {
                                            onDeleteCategory(cat)
                                            onCategoryDeleted(cat.name)
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Готово") }
        }
    )
}

@Composable
fun TimelineTelegramDialog(
    telegramChannel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    var channelDraft by remember(telegramChannel) { mutableStateOf(telegramChannel) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Личный Telegram-канал") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Укажите @username или ссылку t.me/... — при отправке события откроется Telegram с датой, текстом, ссылкой и фотографиями.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                OutlinedTextField(
                    value = channelDraft,
                    onValueChange = { channelDraft = it },
                    label = { Text("@channel или ссылка") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(channelDraft.trim()) }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
