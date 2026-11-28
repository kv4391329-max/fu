package com.example.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.SectionHeader
import com.example.core.model.WishlistType
import com.example.data.local.BookEntity
import com.example.data.local.WishlistItemEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun LibraryWishlistScreen(
    books: List<BookEntity>,
    wishlist: List<WishlistItemEntity>,
    onUpsertBook: (BookEntity) -> Unit,
    onDeleteBook: (BookEntity) -> Unit,
    onUpsertWishlist: (WishlistItemEntity) -> Unit,
    onDeleteWishlist: (WishlistItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Library, 1 = Wishlist
    var selectedWishlistFilter by remember { mutableStateOf<WishlistType?>(null) }
    var showAddBookDialog by remember { mutableStateOf(false) }
    var editingWish by remember { mutableStateOf<WishlistItemEntity?>(null) }
    var showWishDialog by remember { mutableStateOf(false) }

    val filteredWishlist = remember(wishlist, selectedWishlistFilter) {
        if (selectedWishlistFilter == null) wishlist
        else wishlist.filter { it.type == selectedWishlistFilter?.name }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "lib_header") {
            SectionHeader(
                title = "Library & Wishlist",
                subtitle = "Прочитанные книги, цели, места и желания",
                trailing = {
                    GlassButton(
                        text = if (activeTab == 0) "Книга" else "Желание",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            if (activeTab == 0) {
                                showAddBookDialog = true
                            } else {
                                editingWish = null
                                showWishDialog = true
                            }
                        }
                    )
                }
            )
        }

        item(key = "lib_tabs") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(
                    label = "Книги (${books.size})",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 }
                )
                GlassChip(
                    label = "Wishlist (${wishlist.size})",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 }
                )
            }
        }

        if (activeTab == 0) {
            if (books.isEmpty()) {
                item(key = "books_empty") {
                    EmptyStateCard(
                        icon = McIcons.Library,
                        title = "Библиотека пуста",
                        description = "Записывайте прочитанные книги с автором, оценкой, датой и главными мыслями.",
                        actionLabel = "Добавить книгу",
                        onAction = { showAddBookDialog = true }
                    )
                }
            } else {
                items(books, key = { it.id }) { book ->
                    val dateStr = LocalDate.ofEpochDay(book.finishedEpochDay)
                        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent
                                )
                                IconButton(onClick = { onDeleteBook(book) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                                }
                            }
                            Text(book.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(book.author, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                repeat(5) { idx ->
                                    Icon(
                                        imageVector = if (idx < book.rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (book.notes.isNotBlank()) {
                                Text(book.notes, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "wish_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "wish_all") {
                        GlassChip(
                            label = "Все",
                            selected = selectedWishlistFilter == null,
                            onClick = { selectedWishlistFilter = null }
                        )
                    }
                    items(WishlistType.entries, key = { it.name }) { type ->
                        GlassChip(
                            label = type.label,
                            selected = selectedWishlistFilter == type,
                            onClick = { selectedWishlistFilter = type }
                        )
                    }
                }
            }

            if (filteredWishlist.isEmpty()) {
                item(key = "wish_empty") {
                    EmptyStateCard(
                        icon = McIcons.Idea,
                        title = "Список желаний пуст",
                        description = "Добавляйте путешествия, покупки, события, места и достижения.",
                        actionLabel = "Добавить",
                        onAction = {
                            editingWish = null
                            showWishDialog = true
                        }
                    )
                }
            } else {
                items(filteredWishlist, key = { it.id }) { item ->
                    val typeLabel = WishlistType.entries.find { it.name == item.type }?.label ?: item.type
                    GlassCard(
                        onClick = {
                            editingWish = item
                            showWishDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    val nowFulfilled = !item.isFulfilled
                                    onUpsertWishlist(
                                        item.copy(
                                            isFulfilled = nowFulfilled,
                                            fulfilledAtMillis = if (nowFulfilled) System.currentTimeMillis() else null
                                        )
                                    )
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isFulfilled) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Отметить сбылось",
                                    tint = if (item.isFulfilled) tokens.success else tokens.accent
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (item.isFulfilled) "$typeLabel · Сбылось" else typeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isFulfilled) tokens.success else tokens.accent
                                )
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                if (item.notes.isNotBlank()) {
                                    Text(item.notes, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                                }
                            }
                            IconButton(
                                onClick = {
                                    editingWish = item
                                    showWishDialog = true
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Редактировать", tint = tokens.accent)
                            }
                            IconButton(onClick = { onDeleteWishlist(item) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBookDialog) {
        var bTitle by remember { mutableStateOf("") }
        var bAuthor by remember { mutableStateOf("") }
        var bRating by remember { mutableIntStateOf(5) }
        var bNotes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBookDialog = false },
            title = { Text("Прочитанная книга") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bTitle, onValueChange = { bTitle = it }, label = { Text("Название") }, singleLine = true)
                    OutlinedTextField(value = bAuthor, onValueChange = { bAuthor = it }, label = { Text("Автор") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Оценка: ", style = MaterialTheme.typography.labelLarge)
                        (1..5).forEach { r ->
                            IconButton(onClick = { bRating = r }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = if (r <= bRating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "$r",
                                    tint = tokens.accent
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = bNotes, onValueChange = { bNotes = it }, label = { Text("Заметка") }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (bTitle.isNotBlank()) {
                        onUpsertBook(
                            BookEntity(
                                title = bTitle.trim(),
                                author = bAuthor.trim().ifBlank { "Не указан" },
                                rating = bRating,
                                finishedEpochDay = LocalDate.now().toEpochDay(),
                                notes = bNotes.trim()
                            )
                        )
                        showAddBookDialog = false
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showAddBookDialog = false }) { Text("Отмена") } }
        )
    }

    if (showWishDialog) {
        val current = editingWish
        var wTitle by remember(current?.id) { mutableStateOf(current?.title ?: "") }
        var wType by remember(current?.id) {
            mutableStateOf(
                WishlistType.entries.find { it.name == current?.type } ?: WishlistType.TRAVEL
            )
        }
        var wNotes by remember(current?.id) { mutableStateOf(current?.notes ?: "") }
        AlertDialog(
            onDismissRequest = {
                showWishDialog = false
                editingWish = null
            },
            title = { Text(if (current == null) "Новое желание / цель" else "Редактировать желание") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wTitle, onValueChange = { wTitle = it }, label = { Text("Название") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(WishlistType.entries) { t ->
                            GlassChip(label = t.label, selected = wType == t, onClick = { wType = t })
                        }
                    }
                    OutlinedTextField(value = wNotes, onValueChange = { wNotes = it }, label = { Text("Заметка") }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (wTitle.isNotBlank()) {
                        val updated = current?.copy(
                            title = wTitle.trim(),
                            type = wType.name,
                            notes = wNotes.trim()
                        ) ?: WishlistItemEntity(
                            title = wTitle.trim(),
                            type = wType.name,
                            notes = wNotes.trim()
                        )
                        onUpsertWishlist(updated)
                        showWishDialog = false
                        editingWish = null
                    }
                }) { Text(if (current == null) "Добавить" else "Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showWishDialog = false
                    editingWish = null
                }) { Text("Отмена") }
            }
        )
    }
}
