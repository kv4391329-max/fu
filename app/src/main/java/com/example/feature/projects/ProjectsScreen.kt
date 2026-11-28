package com.example.feature.projects

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.data.local.ProjectActionEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectExpenseEntity
import com.example.data.local.ProjectMilestoneEntity
import com.example.data.local.ProjectNoteEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    milestones: List<ProjectMilestoneEntity>,
    actions: List<ProjectActionEntity>,
    notes: List<ProjectNoteEntity>,
    expenses: List<ProjectExpenseEntity>,
    daysRemainingText: (Long?) -> String,
    onUpsertProject: (ProjectEntity) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onUpsertMilestone: (ProjectMilestoneEntity) -> Unit,
    onDeleteMilestone: (ProjectMilestoneEntity) -> Unit,
    onUpsertAction: (ProjectActionEntity) -> Unit,
    onDeleteAction: (ProjectActionEntity) -> Unit,
    onUpsertNote: (ProjectNoteEntity) -> Unit,
    onDeleteNote: (ProjectNoteEntity) -> Unit,
    onUpsertExpense: (ProjectExpenseEntity) -> Unit,
    onDeleteExpense: (ProjectExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var selectedProjectId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }

    val selectedProject = remember(projects, selectedProjectId) {
        projects.find { it.id == selectedProjectId }
    }

    if (selectedProject != null) {
        BackHandler { selectedProjectId = null }
        ProjectDetailScreen(
            project = selectedProject,
            milestones = milestones.filter { it.projectId == selectedProject.id },
            actions = actions.filter { it.projectId == selectedProject.id },
            notes = notes.filter { it.projectId == selectedProject.id },
            expenses = expenses.filter { it.projectId == selectedProject.id },
            daysRemainingText = daysRemainingText,
            onBack = { selectedProjectId = null },
            onUpsertProject = onUpsertProject,
            onDeleteProject = {
                onDeleteProject(selectedProject)
                selectedProjectId = null
            },
            onUpsertMilestone = onUpsertMilestone,
            onDeleteMilestone = onDeleteMilestone,
            onUpsertAction = onUpsertAction,
            onDeleteAction = onDeleteAction,
            onUpsertNote = onUpsertNote,
            onDeleteNote = onDeleteNote,
            onUpsertExpense = onUpsertExpense,
            onDeleteExpense = onDeleteExpense,
            modifier = modifier
        )
        return
    }

    val visibleProjects = remember(projects, showArchived) {
        projects.filter { it.isArchived == showArchived }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "proj_header") {
            SectionHeader(
                title = "Projects",
                subtitle = "Цели, этапы, сроки и финансы проектов",
                trailing = {
                    GlassButton(
                        text = "Создать",
                        icon = Icons.Rounded.Add,
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("create_project_button")
                    )
                }
            )
        }

        item(key = "proj_filter") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(
                    label = "Активные (${projects.count { !it.isArchived }})",
                    selected = !showArchived,
                    onClick = { showArchived = false }
                )
                GlassChip(
                    label = "Архив (${projects.count { it.isArchived }})",
                    selected = showArchived,
                    onClick = { showArchived = true }
                )
            }
        }

        if (visibleProjects.isEmpty()) {
            item(key = "proj_empty") {
                EmptyStateCard(
                    icon = McIcons.Projects,
                    title = if (showArchived) "Архив проектов пуст" else "Нет активных проектов",
                    description = "Создайте проект с этапами, дедлайнами, материалами и бюджетом.",
                    actionLabel = if (showArchived) null else "Новый проект",
                    onAction = if (showArchived) null else ({ showCreateDialog = true })
                )
            }
        } else {
            items(visibleProjects, key = { it.id }) { proj ->
                val pMilestones = milestones.filter { it.projectId == proj.id }
                val pActions = actions.filter { it.projectId == proj.id }
                val totalTasks = pMilestones.size + pActions.size
                val doneTasks = pMilestones.count { it.isDone } + pActions.count { it.isDone }
                val progress = if (totalTasks > 0) doneTasks.toFloat() / totalTasks.toFloat() else 0f

                GlassCard(
                    onClick = { selectedProjectId = proj.id },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = proj.category,
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.accent
                            )
                            Text(
                                text = daysRemainingText(proj.targetEpochDay),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        Text(
                            text = proj.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        if (proj.description.isNotBlank()) {
                            Text(
                                text = proj.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary,
                                maxLines = 2
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = tokens.accent,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Прогресс: ${(progress * 100).toInt()}% ($doneTasks/$totalTasks)",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                            if (proj.budgetNeeded > 0) {
                                Text(
                                    text = "${proj.budgetInvested.toInt()} / ${proj.budgetNeeded.toInt()} ${proj.currency}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ProjectEditorDialog(
            initial = null,
            onDismiss = { showCreateDialog = false },
            onSave = {
                onUpsertProject(it)
                showCreateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectDetailScreen(
    project: ProjectEntity,
    milestones: List<ProjectMilestoneEntity>,
    actions: List<ProjectActionEntity>,
    notes: List<ProjectNoteEntity>,
    expenses: List<ProjectExpenseEntity>,
    daysRemainingText: (Long?) -> String,
    onBack: () -> Unit,
    onUpsertProject: (ProjectEntity) -> Unit,
    onDeleteProject: () -> Unit,
    onUpsertMilestone: (ProjectMilestoneEntity) -> Unit,
    onDeleteMilestone: (ProjectMilestoneEntity) -> Unit,
    onUpsertAction: (ProjectActionEntity) -> Unit,
    onDeleteAction: (ProjectActionEntity) -> Unit,
    onUpsertNote: (ProjectNoteEntity) -> Unit,
    onDeleteNote: (ProjectNoteEntity) -> Unit,
    onUpsertExpense: (ProjectExpenseEntity) -> Unit,
    onDeleteExpense: (ProjectExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var newMilestoneTitle by remember { mutableStateOf("") }
    var newActionTitle by remember { mutableStateOf("") }
    var newActionDueEpochDay by remember { mutableStateOf<Long?>(null) }
    var showActionDatePicker by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showEditProjectDialog by remember { mutableStateOf(false) }

    val totalCount = milestones.size + actions.size
    val doneCount = milestones.count { it.isDone } + actions.count { it.isDone }
    val progress = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f
    val totalExpenses = expenses.sumOf { it.amount }
    val totalInvested = project.budgetInvested + totalExpenses
    val financeRatio = if (project.budgetNeeded > 0.0) {
        (totalInvested / project.budgetNeeded).toFloat().coerceIn(0f, 1f)
    } else 0f

    val createdDate = remember(project.createdAtMillis) {
        Instant.ofEpochMilli(project.createdAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "detail_top") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = tokens.textPrimary)
                    }
                    Text(
                        text = project.category,
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.accent
                    )
                }
                Row {
                    IconButton(
                        onClick = { onUpsertProject(project.copy(isArchived = !project.isArchived)) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Archive, contentDescription = "В архив", tint = tokens.textSecondary)
                    }
                    IconButton(onClick = onDeleteProject, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить проект", tint = tokens.danger)
                    }
                }
            }
        }

        item(key = "detail_overview") {
            GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = tokens.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showEditProjectDialog = true }) {
                            Text("Изменить", color = tokens.accent)
                        }
                    }
                    if (project.description.isNotBlank()) {
                        Text(
                            text = project.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.textSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Создан: $createdDate",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted
                        )
                        Text(
                            text = daysRemainingText(project.targetEpochDay),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = tokens.accent,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "Общий прогресс: ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textPrimary
                    )
                }
            }
        }

        // Milestones
        item(key = "milestones_section") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Этапы к цели",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    milestones.forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = m.isDone,
                                onCheckedChange = { onUpsertMilestone(m.copy(isDone = it)) }
                            )
                            Text(
                                text = m.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (m.isDone) tokens.textMuted else tokens.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteMilestone(m) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newMilestoneTitle,
                            onValueChange = { newMilestoneTitle = it },
                            label = { Text("Новый этап") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            text = "+",
                            onClick = {
                                if (newMilestoneTitle.isNotBlank()) {
                                    onUpsertMilestone(
                                        ProjectMilestoneEntity(
                                            projectId = project.id,
                                            title = newMilestoneTitle.trim(),
                                            orderIndex = milestones.size
                                        )
                                    )
                                    newMilestoneTitle = ""
                                }
                            }
                        )
                    }
                }
            }
        }

        // Scheduled Actions
        item(key = "actions_section") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Запланированные действия со сроками",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    actions.forEach { act ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = act.isDone,
                                onCheckedChange = { onUpsertAction(act.copy(isDone = it)) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = act.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (act.isDone) tokens.textMuted else tokens.textPrimary
                                )
                                Text(
                                    text = daysRemainingText(act.dueEpochDay),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent
                                )
                            }
                            IconButton(onClick = { onDeleteAction(act) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newActionTitle,
                            onValueChange = { newActionTitle = it },
                            label = { Text("Действие") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        GlassChip(
                            label = formatEpochDateOrEmpty(newActionDueEpochDay, "Срок"),
                            selected = newActionDueEpochDay != null,
                            onClick = { showActionDatePicker = true }
                        )
                        GlassButton(
                            text = "+",
                            onClick = {
                                if (newActionTitle.isNotBlank()) {
                                    onUpsertAction(
                                        ProjectActionEntity(
                                            projectId = project.id,
                                            title = newActionTitle.trim(),
                                            dueEpochDay = newActionDueEpochDay
                                        )
                                    )
                                    newActionTitle = ""
                                    newActionDueEpochDay = null
                                }
                            }
                        )
                    }
                }
            }
        }

        // Finances of project
        item(key = "finances_section") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Финансы проекта",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        TextButton(onClick = { showExpenseDialog = true }) {
                            Text("+ Расход", color = tokens.accent)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Нужно: ${project.budgetNeeded.toInt()} ${project.currency}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                        Text(
                            text = "Вложено: ${totalInvested.toInt()} ${project.currency}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoTabularFontFamily),
                            color = tokens.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { financeRatio },
                        color = tokens.accent,
                        trackColor = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    expenses.forEach { exp ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                                Text(exp.category, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                            }
                            Text(
                                text = "${exp.amount.toInt()} ${project.currency}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoTabularFontFamily),
                                color = tokens.textPrimary
                            )
                            IconButton(onClick = { onDeleteExpense(exp) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                            }
                        }
                    }
                }
            }
        }

        // Notes & Materials
        item(key = "notes_section") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Заметки и материалы",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        TextButton(onClick = { showNoteDialog = true }) {
                            Text("+ Заметка", color = tokens.accent)
                        }
                    }
                    if (notes.isEmpty()) {
                        Text(
                            text = "Добавляйте заметки, ссылки и материалы по проекту.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textMuted
                        )
                    } else {
                        notes.forEach { n ->
                            GlassCard(
                                elevated = true,
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(n.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                        if (n.content.isNotBlank()) {
                                            Text(n.content, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                                        }
                                        if (n.materialLink.isNotBlank()) {
                                            Text(n.materialLink, style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                                        }
                                    }
                                    IconButton(onClick = { onDeleteNote(n) }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditProjectDialog) {
        ProjectEditorDialog(
            initial = project,
            onDismiss = { showEditProjectDialog = false },
            onSave = {
                onUpsertProject(it)
                showEditProjectDialog = false
            }
        )
    }

    if (showNoteDialog) {
        var nTitle by remember { mutableStateOf("") }
        var nBody by remember { mutableStateOf("") }
        var nLink by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Материал проекта") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nTitle, onValueChange = { nTitle = it }, label = { Text("Заголовок") }, singleLine = true)
                    OutlinedTextField(value = nBody, onValueChange = { nBody = it }, label = { Text("Текст") }, minLines = 2)
                    OutlinedTextField(value = nLink, onValueChange = { nLink = it }, label = { Text("Ссылка / источник") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (nTitle.isNotBlank()) {
                        onUpsertNote(ProjectNoteEntity(projectId = project.id, title = nTitle.trim(), content = nBody.trim(), materialLink = nLink.trim()))
                        showNoteDialog = false
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Отмена") } }
        )
    }

    if (showExpenseDialog) {
        var eTitle by remember { mutableStateOf("") }
        var eAmount by remember { mutableStateOf("") }
        var eCat by remember { mutableStateOf("Материалы") }
        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text("Статья расхода") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = eTitle, onValueChange = { eTitle = it }, label = { Text("Название") }, singleLine = true)
                    OutlinedTextField(value = eAmount, onValueChange = { eAmount = it }, label = { Text("Сумма") }, singleLine = true)
                    OutlinedTextField(value = eCat, onValueChange = { eCat = it }, label = { Text("Статья") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amt = eAmount.replace(',', '.').toDoubleOrNull() ?: 0.0
                    if (eTitle.isNotBlank() && amt > 0.0) {
                        onUpsertExpense(ProjectExpenseEntity(projectId = project.id, title = eTitle.trim(), amount = amt, category = eCat.trim()))
                        showExpenseDialog = false
                    }
                }) { Text("Добавить") }
            },
            dismissButton = { TextButton(onClick = { showExpenseDialog = false }) { Text("Отмена") } }
        )
    }
    if (showActionDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = newActionDueEpochDay?.let {
                LocalDate.ofEpochDay(it).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showActionDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        newActionDueEpochDay = datePickerState.selectedDateMillis?.let { millis ->
                            Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                        }
                        showActionDatePicker = false
                    }
                ) { Text("Выбрать") }
            },
            dismissButton = {
                Row {
                    if (newActionDueEpochDay != null) {
                        TextButton(
                            onClick = {
                                newActionDueEpochDay = null
                                showActionDatePicker = false
                            }
                        ) { Text("Сбросить") }
                    }
                    TextButton(onClick = { showActionDatePicker = false }) { Text("Отмена") }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectEditorDialog(
    initial: ProjectEntity?,
    onDismiss: () -> Unit,
    onSave: (ProjectEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Личный") }
    var targetEpochDay by remember { mutableStateOf(initial?.targetEpochDay) }
    var showDeadlinePicker by remember { mutableStateOf(false) }
    var budgetNeeded by remember { mutableStateOf(initial?.budgetNeeded?.takeIf { it > 0 }?.toInt()?.toString() ?: "") }
    var budgetInvested by remember { mutableStateOf(initial?.budgetInvested?.takeIf { it > 0 }?.toInt()?.toString() ?: "") }
    var currency by remember { mutableStateOf(initial?.currency ?: "RUB") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый проект" else "Редактировать проект") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Описание") }, minLines = 2)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Категория") }, singleLine = true)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassChip(
                        label = formatEpochDateOrEmpty(targetEpochDay, "Задать дедлайн"),
                        selected = targetEpochDay != null,
                        onClick = { showDeadlinePicker = true }
                    )
                    if (targetEpochDay != null) {
                        TextButton(onClick = { targetEpochDay = null }) {
                            Text("Без срока")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = budgetNeeded,
                        onValueChange = { budgetNeeded = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Бюджет нужен") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = budgetInvested,
                        onValueChange = { budgetInvested = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Вложено") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("RUB", "USD")) { cur ->
                        GlassChip(label = cur, selected = currency == cur, onClick = { currency = cur })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isNotBlank()) {
                    onSave(
                        (initial ?: ProjectEntity(title = title.trim())).copy(
                            title = title.trim(),
                            description = desc.trim(),
                            category = category.trim().ifBlank { "Основной" },
                            targetEpochDay = targetEpochDay,
                            budgetNeeded = budgetNeeded.toDoubleOrNull() ?: 0.0,
                            budgetInvested = budgetInvested.toDoubleOrNull() ?: 0.0,
                            currency = currency
                        )
                    )
                }
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showDeadlinePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = targetEpochDay?.let {
                LocalDate.ofEpochDay(it).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDeadlinePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        targetEpochDay = datePickerState.selectedDateMillis?.let { millis ->
                            Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                        }
                        showDeadlinePicker = false
                    }
                ) { Text("Готово") }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlinePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun formatEpochDateOrEmpty(epochDay: Long?, fallback: String): String {
    if (epochDay == null) return fallback
    return LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
}
