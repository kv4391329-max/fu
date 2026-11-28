package com.example.feature.knowledge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.data.local.KnowledgeNoteEntity
import com.example.data.repository.KnowledgeLinkGraph
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun KnowledgeBaseScreen(
    graph: KnowledgeLinkGraph,
    onUpsertNote: (KnowledgeNoteEntity) -> Unit,
    onDeleteNote: (KnowledgeNoteEntity) -> Unit,
    graphTouchFlashesEnabled: Boolean = true,
    onToggleGraphTouchFlashes: (Boolean) -> Unit = {},
    graphSpacePhysicsEnabled: Boolean = true,
    onToggleGraphSpacePhysics: (Boolean) -> Unit = {},
    onGraphVisibilityChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedNoteId by remember { mutableStateOf<Long?>(null) }
    var showGraphScreen by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var prefillTitle by remember { mutableStateOf("") }

    if (showGraphScreen) {
        BackHandler { showGraphScreen = false }
        DisposableEffect(Unit) {
            onGraphVisibilityChanged(true)
            onDispose { onGraphVisibilityChanged(false) }
        }
        KnowledgeGraphScreen(
            graph = graph,
            graphTouchFlashesEnabled = graphTouchFlashesEnabled,
            onToggleGraphTouchFlashes = onToggleGraphTouchFlashes,
            graphSpacePhysicsEnabled = graphSpacePhysicsEnabled,
            onToggleGraphSpacePhysics = onToggleGraphSpacePhysics,
            onBack = { showGraphScreen = false },
            onSelectNote = {
                selectedNoteId = it.id
                showGraphScreen = false
            },
            modifier = modifier
        )
        return
    }

    val selectedNote = remember(graph.notes, selectedNoteId) {
        graph.notes.find { it.id == selectedNoteId }
    }

    if (selectedNote != null) {
        BackHandler { selectedNoteId = null }
        KnowledgeNoteDetailScreen(
            note = selectedNote,
            graph = graph,
            onBack = { selectedNoteId = null },
            onSave = onUpsertNote,
            onDelete = {
                onDeleteNote(selectedNote)
                selectedNoteId = null
            },
            onNavigateOrCreateByTitle = { title ->
                val existing = graph.notes.find { it.title.equals(title.trim(), ignoreCase = true) }
                if (existing != null) {
                    selectedNoteId = existing.id
                } else {
                    prefillTitle = title.trim()
                    showCreateDialog = true
                }
            },
            modifier = modifier
        )
        return
    }

    val filteredNotes = remember(graph.notes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) graph.notes
        else graph.notes.filter {
            it.title.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.sources.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "kb_header") {
            SectionHeader(
                title = "База знаний",
                subtitle = "Синтаксис [[Название]], обратные ссылки и граф",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { showGraphScreen = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Hub, contentDescription = "Граф связей", tint = tokens.accent)
                        }
                        IconButton(
                            onClick = {
                                prefillTitle = ""
                                showCreateDialog = true
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Новая заметка", tint = tokens.textPrimary)
                        }
                    }
                }
            )
        }

        item(key = "kb_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Поиск заметок и источников") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredNotes.isEmpty()) {
            item(key = "kb_empty") {
                EmptyStateCard(
                    icon = McIcons.Knowledge,
                    title = "База знаний пуста",
                    description = "Создавайте заметки и связывайте их через [[Название заметки]] как в Obsidian.",
                    actionLabel = "Создать заметку",
                    onAction = {
                        prefillTitle = ""
                        showCreateDialog = true
                    }
                )
            }
        } else {
            items(filteredNotes, key = { it.id }) { note ->
                val outgoing = graph.outgoingLinks[note.id].orEmpty().size
                val incoming = graph.backlinks[note.id].orEmpty().size
                GlassCard(
                    onClick = { selectedNoteId = note.id },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        if (note.content.isNotBlank()) {
                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary,
                                maxLines = 3
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Исходящие: $outgoing · Обратные: $incoming",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.accent
                            )
                            if (note.sources.isNotBlank()) {
                                Text(
                                    text = "Источники указаны",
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
        NoteEditorDialog(
            initialTitle = prefillTitle,
            initialContent = "",
            initialSources = "",
            onDismiss = { showCreateDialog = false },
            onSave = { title, content, sources ->
                onUpsertNote(KnowledgeNoteEntity(title = title, content = content, sources = sources))
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun KnowledgeNoteDetailScreen(
    note: KnowledgeNoteEntity,
    graph: KnowledgeLinkGraph,
    onBack: () -> Unit,
    onSave: (KnowledgeNoteEntity) -> Unit,
    onDelete: () -> Unit,
    onNavigateOrCreateByTitle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var title by remember(note.id) { mutableStateOf(note.title) }
    var content by remember(note.id) { mutableStateOf(note.content) }
    var sources by remember(note.id) { mutableStateOf(note.sources) }

    val wikiTokens = remember(content) {
        Regex("\\[\\[([^\\]]+)]]").findAll(content).map { it.groupValues[1].trim() }.distinct().toList()
    }
    val backlinks = graph.backlinks[note.id].orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "note_top") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = tokens.textPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(
                        text = "Сохранить",
                        onClick = {
                            if (title.isNotBlank()) {
                                onSave(
                                    note.copy(
                                        title = title.trim(),
                                        content = content,
                                        sources = sources,
                                        updatedAtMillis = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                    )
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.danger)
                    }
                }
            }
        }

        item(key = "note_editor") {
            GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Название заметки") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Текст (используйте [[Название]] для связей)") },
                        minLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sources,
                        onValueChange = { sources = it },
                        label = { Text("Источники") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (wikiTokens.isNotEmpty()) {
            item(key = "note_outgoing") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ссылки [[...]] из этой заметки",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(wikiTokens, key = { it }) { targetTitle ->
                                GlassChip(
                                    label = "[[$targetTitle]]",
                                    selected = true,
                                    onClick = { onNavigateOrCreateByTitle(targetTitle) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "note_backlinks") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Обратные ссылки (${backlinks.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    if (backlinks.isEmpty()) {
                        Text(
                            text = "Пока ни одна заметка не ссылается на эту через [[${note.title}]].",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textMuted
                        )
                    } else {
                        backlinks.forEach { src ->
                            GlassChip(
                                label = src.title,
                                selected = false,
                                onClick = { onNavigateOrCreateByTitle(src.title) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun computeNodeMass(note: KnowledgeNoteEntity, degree: Int): Float {
    val infoChars = note.title.length + note.content.length + note.sources.length
    val textMass = (sqrt(infoChars.toFloat()) / 11f).coerceIn(0f, 3.6f)
    val linkMass = (degree * 0.42f).coerceIn(0f, 2.6f)
    return (1.0f + textMass + linkMass).coerceIn(1.0f, 7.2f)
}

private fun computeNodeBaseRadius(mass: Float, physicsEnabled: Boolean): Float {
    return if (physicsEnabled) {
        (16f + (mass - 1f) * 7.2f).coerceIn(16f, 54f)
    } else {
        18f
    }
}

@Composable
private fun KnowledgeGraphScreen(
    graph: KnowledgeLinkGraph,
    graphTouchFlashesEnabled: Boolean,
    onToggleGraphTouchFlashes: (Boolean) -> Unit,
    graphSpacePhysicsEnabled: Boolean,
    onToggleGraphSpacePhysics: (Boolean) -> Unit,
    onBack: () -> Unit,
    onSelectNote: (KnowledgeNoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val worldNodes = remember { mutableStateMapOf<Long, Offset>() }
    val velocities = remember { mutableMapOf<Long, Offset>() }
    var draggingNodeId by remember { mutableStateOf<Long?>(null) }
    var physicsTick by remember { mutableIntStateOf(0) }

    val nodeMassMap = remember(graph, graphSpacePhysicsEnabled) {
        graph.notes.associate { note ->
            val degree = (graph.outgoingLinks[note.id]?.size ?: 0) + (graph.backlinks[note.id]?.size ?: 0)
            note.id to computeNodeMass(note, degree)
        }
    }

    LaunchedEffect(graph.notes) {
        val count = graph.notes.size.coerceAtLeast(1)
        val baseRadius = 250f
        graph.notes.forEachIndexed { idx, note ->
            if (note.id !in worldNodes) {
                val angle = (2.0 * PI * idx / count) - PI / 2.0
                val ringRadius = if (count > 8 && idx % 2 == 1) baseRadius * 0.65f else baseRadius
                worldNodes[note.id] = Offset(
                    (ringRadius * cos(angle)).toFloat(),
                    (ringRadius * sin(angle)).toFloat()
                )
                velocities[note.id] = Offset.Zero
            }
        }
        val activeIds = graph.notes.map { it.id }.toSet()
        worldNodes.keys.toList().forEach { id ->
            if (id !in activeIds) {
                worldNodes.remove(id)
                velocities.remove(id)
            }
        }
    }

    // Cosmic mass-gravity & separation physics: notes with more information are physically
    // larger/heavier and exert stronger gravitational attraction, settling calmly into orbit.
    LaunchedEffect(graph, graphSpacePhysicsEnabled) {
        if (!graphSpacePhysicsEnabled) {
            velocities.keys.forEach { velocities[it] = Offset.Zero }
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                lastNanos = frameNanos

                val notes = graph.notes
                if (notes.size >= 2) {
                    val forces = HashMap<Long, Offset>(notes.size)
                    notes.forEach { forces[it.id] = Offset.Zero }

                    // 1. Pairwise Cosmic Gravity + Planetary Non-Overlap Barrier
                    for (i in 0 until notes.size) {
                        val a = notes[i]
                        val posA = worldNodes[a.id] ?: Offset.Zero
                        val massA = nodeMassMap[a.id] ?: 1f
                        val radA = computeNodeBaseRadius(massA, true)
                        for (j in i + 1 until notes.size) {
                            val b = notes[j]
                            val posB = worldNodes[b.id] ?: Offset.Zero
                            val massB = nodeMassMap[b.id] ?: 1f
                            val radB = computeNodeBaseRadius(massB, true)

                            var dx = posB.x - posA.x
                            var dy = posB.y - posA.y
                            var dist = hypot(dx, dy)
                            if (dist < 1f) {
                                val angle = (i * 1.7f + j * 2.3f)
                                dx = cos(angle)
                                dy = sin(angle)
                                dist = 1f
                            }
                            val nx = dx / dist
                            val ny = dy / dist

                            // Newtonian mutual pull (F ~ mA * mB / r^2): heavier planets stay steady while pulling moons
                            val gravPull = (4800f * massA * massB) / (dist * dist + 18000f)

                            // Core separation so planets never overlap
                            val minSeparation = (radA + radB) * 2.75f + 130f
                            var push = (26000f * ((massA + massB) * 0.35f + 0.30f)) / (dist * dist + 1400f)
                            if (dist < minSeparation) {
                                push += (minSeparation - dist) * (24f + (massA + massB) * 2.2f)
                            }

                            val netPullOnA = gravPull - push
                            val fx = nx * netPullOnA
                            val fy = ny * netPullOnA
                            forces[a.id] = (forces[a.id] ?: Offset.Zero) + Offset(fx, fy)
                            forces[b.id] = (forces[b.id] ?: Offset.Zero) - Offset(fx, fy)
                        }
                    }

                    // 2. Wikilink springs scaled by orbital radius of linked bodies
                    val springK = 2.6f
                    graph.outgoingLinks.forEach { (fromId, targets) ->
                        val p1 = worldNodes[fromId] ?: return@forEach
                        val m1 = nodeMassMap[fromId] ?: 1f
                        val r1 = computeNodeBaseRadius(m1, true)
                        targets.forEach { t ->
                            val p2 = worldNodes[t.id] ?: return@forEach
                            val m2 = nodeMassMap[t.id] ?: 1f
                            val r2 = computeNodeBaseRadius(m2, true)
                            val idealEdgeLen = 195f + (r1 + r2) * 1.85f
                            val dx = p2.x - p1.x
                            val dy = p2.y - p1.y
                            val dist = hypot(dx, dy).coerceAtLeast(1f)
                            val stretch = dist - idealEdgeLen
                            val linkForce = stretch * springK * (1f + 0.14f * min(m1, m2))
                            val fx = (dx / dist) * linkForce
                            val fy = (dy / dist) * linkForce
                            forces[fromId] = (forces[fromId] ?: Offset.Zero) + Offset(fx, fy)
                            forces[t.id] = (forces[t.id] ?: Offset.Zero) - Offset(fx, fy)
                        }
                    }

                    // 3. Calm barycenter gravity + mass-weighted inertia & viscous damping -> static equilibrium
                    val damping = 0.84f
                    val maxSpeed = 620f
                    var anyMoved = false
                    notes.forEach { n ->
                        val id = n.id
                        if (id == draggingNodeId) {
                            velocities[id] = Offset.Zero
                            return@forEach
                        }
                        val mass = (nodeMassMap[id] ?: 1f).coerceAtLeast(1f)
                        val pos = worldNodes[id] ?: Offset.Zero
                        val barycenterGravity = pos * (0.42f * mass)
                        val totalF = (forces[id] ?: Offset.Zero) - barycenterGravity
                        val accel = totalF / mass
                        var vel = ((velocities[id] ?: Offset.Zero) + accel * dt) * damping
                        val speed = hypot(vel.x, vel.y)
                        if (speed > maxSpeed) {
                            vel = Offset(vel.x / speed * maxSpeed, vel.y / speed * maxSpeed)
                        }
                        if (speed > 0.14f) {
                            worldNodes[id] = pos + vel * dt
                            velocities[id] = vel
                            anyMoved = true
                        } else {
                            velocities[id] = Offset.Zero
                        }
                    }
                    if (anyMoved) {
                        physicsTick = (physicsTick + 1) % 100000
                    }
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = tokens.textPrimary)
                }
                Column {
                    Text(
                        text = "Граф связей (${graph.notes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Колесо мыши / щипок — зум, тяните узлы и карту",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.40f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            panOffset = Offset.Zero
                            zoomScale = 1f
                        }
                        .testTag("graph_zoom_reset_chip")
                ) {
                    Text(
                        text = "${(zoomScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoTabularFontFamily),
                        color = tokens.accent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                IconButton(
                    onClick = { onToggleGraphSpacePhysics(!graphSpacePhysicsEnabled) },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("graph_physics_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = if (graphSpacePhysicsEnabled) "Отключить космическую физику" else "Включить космическую физику",
                        tint = if (graphSpacePhysicsEnabled) tokens.accent else tokens.textMuted
                    )
                }
                IconButton(
                    onClick = { onToggleGraphTouchFlashes(!graphTouchFlashesEnabled) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (graphTouchFlashesEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (graphTouchFlashesEnabled) "Отключить вспышки в графе" else "Включить вспышки в графе",
                        tint = if (graphTouchFlashesEnabled) tokens.accent else tokens.textMuted
                    )
                }
                IconButton(
                    onClick = { zoomScale = (zoomScale * 0.82f).coerceIn(0.25f, 4.5f) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Отдалить", tint = tokens.textPrimary)
                }
                IconButton(
                    onClick = { zoomScale = (zoomScale * 1.22f).coerceIn(0.25f, 4.5f) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Приблизить", tint = tokens.textPrimary)
                }
                IconButton(
                    onClick = {
                        panOffset = Offset.Zero
                        zoomScale = 1f
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Сбросить вид", tint = tokens.accent)
                }
            }
        }

        if (graph.notes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = McIcons.Knowledge,
                    title = "Нет узлов для графа",
                    description = "Добавьте заметки со ссылками [[Название]], чтобы увидеть сеть знаний."
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it }
                    // DeX mouse wheel zoom centered directly at pointer position
                    .pointerInput(canvasSize) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Scroll) {
                                    val scrollChange = event.changes.firstOrNull()
                                    val dy = scrollChange?.scrollDelta?.y ?: 0f
                                    if (dy != 0f) {
                                        val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                                        val oldZoom = zoomScale
                                        val zoomFactor = exp(-dy * 0.14f).coerceIn(0.70f, 1.45f)
                                        val newZoom = (oldZoom * zoomFactor).coerceIn(0.25f, 4.5f)
                                        val pointerPos = scrollChange?.position ?: center
                                        val rel = pointerPos - center
                                        val ratio = newZoom / oldZoom
                                        panOffset = (panOffset - rel) * ratio + rel
                                        zoomScale = newZoom
                                        scrollChange?.consume()
                                    }
                                }
                            }
                        }
                    }
                    // Pinch zoom, pan canvas, drag planet nodes, or tap node to open
                    .pointerInput(graph.notes, canvasSize, graphSpacePhysicsEnabled) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                            val hitNote = graph.notes.firstOrNull { note ->
                                val world = worldNodes[note.id] ?: Offset.Zero
                                val screenPos = center + panOffset + world * zoomScale
                                val mass = nodeMassMap[note.id] ?: 1f
                                val baseR = computeNodeBaseRadius(mass, graphSpacePhysicsEnabled)
                                val hitR = (baseR * zoomScale + 22f).coerceIn(36f, 118f)
                                hypot(firstDown.position.x - screenPos.x, firstDown.position.y - screenPos.y) <= hitR
                            }

                            var localDraggedId: Long? = hitNote?.id
                            draggingNodeId = localDraggedId
                            var totalMovement = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (pressedChanges.isEmpty()) break

                                if (pressedChanges.size >= 2) {
                                    localDraggedId = null
                                    draggingNodeId = null
                                    val zoomDelta = event.calculateZoom()
                                    val panDelta = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    val oldZoom = zoomScale
                                    val newZoom = (oldZoom * zoomDelta).coerceIn(0.25f, 4.5f)
                                    if (centroid != Offset.Unspecified) {
                                        val zoomRatio = newZoom / oldZoom
                                        val relCentroid = centroid - center
                                        panOffset = (panOffset - relCentroid) * zoomRatio + relCentroid + panDelta
                                    } else {
                                        panOffset += panDelta
                                    }
                                    zoomScale = newZoom
                                    totalMovement += 20f
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else {
                                    val change = pressedChanges.first()
                                    val delta = change.position - change.previousPosition
                                    totalMovement += hypot(delta.x, delta.y)
                                    if (delta != Offset.Zero) {
                                        if (localDraggedId != null) {
                                            val cur = worldNodes[localDraggedId] ?: Offset.Zero
                                            worldNodes[localDraggedId] = cur + (delta / zoomScale)
                                        } else {
                                            panOffset += delta
                                        }
                                        change.consume()
                                    }
                                }
                            }
                            draggingNodeId = null

                            if (totalMovement < 14f && hitNote != null) {
                                onSelectNote(hitNote)
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_VARIABLE")
                    val tickRead = physicsTick
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun toScreen(world: Offset): Offset = center + panOffset + world * zoomScale

                    // Subtle cosmic coordinate grid dots
                    val gridStep = (110f * zoomScale).coerceIn(28f, 220f)
                    val gridColor = tokens.cardBorder.copy(alpha = 0.42f)
                    val offsetX = ((panOffset.x % gridStep) + gridStep) % gridStep
                    val offsetY = ((panOffset.y % gridStep) + gridStep) % gridStep
                    var gx = offsetX
                    while (gx < size.width) {
                        var gy = offsetY
                        while (gy < size.height) {
                            drawCircle(color = gridColor, radius = 2.0f, center = Offset(gx, gy))
                            gy += gridStep
                        }
                        gx += gridStep
                    }

                    // Draw gravitational/wikilink edges
                    graph.outgoingLinks.forEach { (fromId, targets) ->
                        val fromWorld = worldNodes[fromId] ?: return@forEach
                        val fromPos = toScreen(fromWorld)
                        val m1 = nodeMassMap[fromId] ?: 1f
                        targets.forEach { target ->
                            val toWorld = worldNodes[target.id] ?: return@forEach
                            val toPos = toScreen(toWorld)
                            val m2 = nodeMassMap[target.id] ?: 1f
                            val weightBoost = if (graphSpacePhysicsEnabled) ((m1 + m2) * 0.16f).coerceIn(0f, 1.5f) else 0f
                            drawLine(
                                color = tokens.accent.copy(alpha = if (graphSpacePhysicsEnabled) 0.58f else 0.48f),
                                start = fromPos,
                                end = toPos,
                                strokeWidth = ((2.2f + weightBoost) * zoomScale).coerceIn(1.3f, 5.5f)
                            )
                        }
                    }

                    // Draw nodes scaled by cosmic information mass (or uniform if physics disabled)
                    val textPaint = android.graphics.Paint().apply {
                        color = tokens.textPrimary.toArgb()
                        textSize = (28f * zoomScale).coerceIn(16f, 44f)
                        textAlign = android.graphics.Paint.Align.CENTER
                        isAntiAlias = true
                    }
                    graph.notes.forEach { note ->
                        val world = worldNodes[note.id] ?: Offset.Zero
                        val pos = toScreen(world)
                        val mass = nodeMassMap[note.id] ?: 1f
                        val baseR = computeNodeBaseRadius(mass, graphSpacePhysicsEnabled)
                        val nodeR = (baseR * zoomScale).coerceIn(8f, 92f)

                        if (graphSpacePhysicsEnabled && mass > 1.8f) {
                            // Subtle orbital gravity aura for large information hubs
                            drawCircle(
                                color = tokens.accent.copy(alpha = 0.08f),
                                radius = nodeR + (18f + (mass - 1.8f) * 3.5f) * zoomScale.coerceIn(0.45f, 1.6f),
                                center = pos
                            )
                        }
                        drawCircle(
                            color = tokens.accent.copy(alpha = 0.22f),
                            radius = nodeR + 9f * zoomScale.coerceIn(0.45f, 1.5f),
                            center = pos
                        )
                        drawCircle(
                            color = tokens.accent,
                            radius = nodeR,
                            center = pos
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            note.title.take(22),
                            pos.x,
                            pos.y + nodeR + 28f * zoomScale.coerceIn(0.65f, 1.35f),
                            textPaint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    initialTitle: String,
    initialContent: String,
    initialSources: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var content by remember { mutableStateOf(initialContent) }
    var sources by remember { mutableStateOf(initialSources) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая заметка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название") }, singleLine = true)
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Текст ([[ссылка]])") }, minLines = 3)
                OutlinedTextField(value = sources, onValueChange = { sources = it }, label = { Text("Источники") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isNotBlank()) onSave(title.trim(), content, sources.trim())
            }) { Text("Создать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
