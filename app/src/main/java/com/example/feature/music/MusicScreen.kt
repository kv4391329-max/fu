package com.example.feature.music

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.MusicLibraryUiState
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.ModernSlider
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.model.RepeatMode
import com.example.data.local.AudioTrackEntity
import com.example.data.local.PlaylistEntity
import com.example.data.music.AudioReactiveMonitor
import com.example.data.music.MusicController
import com.example.data.music.MusicPlayerState
import com.example.feature.focus.formatShortTime
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class LibraryFilterMode {
    ALL, PLAYLIST, HIDDEN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(
    library: MusicLibraryUiState,
    playerState: MusicPlayerState,
    musicController: MusicController,
    onRefreshScan: () -> Unit,
    onAddSafFolder: (Uri) -> Unit,
    onPermissionResult: () -> Unit,
    onHideTrack: (String) -> Unit,
    onUnhideTrack: (String) -> Unit,
    onUnhideAllTracks: () -> Unit,
    onPlayAll: (Int) -> Unit,
    onPlayPlaylist: (Long, String?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onAddTrackToPlaylist: (Long, String) -> Unit,
    onRemovePlaylistTrack: (Long) -> Unit,
    onMovePlaylistTrack: (Long, Int, Int) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val density = LocalDensity.current

    var showLibrarySheet by remember { mutableStateOf(false) }
    var filterMode by remember { mutableStateOf(LibraryFilterMode.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var trackForPlaylistPicker by remember { mutableStateOf<AudioTrackEntity?>(null) }
    var showMultiAddSheet by remember { mutableStateOf(false) }
    var multiAddSearchQuery by remember { mutableStateOf("") }

    BackHandler(enabled = onClose != null) {
        onClose?.invoke()
    }

    // Smooth swipe-down-to-dismiss overlay state
    var rawDragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDraggingDown by remember { mutableStateOf(false) }
    val dismissThresholdPx = with(density) { 125.dp.toPx() }
    val animatedOffsetY by animateFloatAsState(
        targetValue = rawDragOffsetY,
        animationSpec = tween(if (isDraggingDown) 0 else 220),
        label = "music_overlay_drag_y"
    )
    val dragProgress = (animatedOffsetY / (dismissThresholdPx * 2f)).coerceIn(0f, 0.65f)

    // Real-time beat & volume state for pulsing substance visualizer
    var beatPulse by remember { mutableFloatStateOf(0f) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var audioBass by remember { mutableFloatStateOf(0f) }
    var substancePhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playerState.isPlaying, playerState.volume) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val sample = AudioReactiveMonitor.sample(playerState.isPlaying, playerState.volume)
                    audioLevel = sample.level
                    audioBass = sample.bass
                    beatPulse = sample.beatPulse
                    substancePhase += dt * (1.10f + audioLevel * 2.4f + beatPulse * 1.8f)
                }
                lastNanos = frameNanos
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onPermissionResult()
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onAddSafFolder(uri)
        }
    }

    val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val filteredTracks = remember(library.tracks, searchQuery) {
        if (searchQuery.isBlank()) library.tracks
        else {
            val q = searchQuery.trim().lowercase()
            library.tracks.filter {
                it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
            }
        }
    }

    val activePlaylist = remember(library.playlists, selectedPlaylistId) {
        library.playlists.find { it.id == selectedPlaylistId }
    }

    val trackLookup = remember(library.tracks) {
        library.tracks.associateBy { it.uri }
    }

    val activePlaylistEntries = remember(library.playlistTracks, selectedPlaylistId, trackLookup) {
        if (selectedPlaylistId == null) emptyList()
        else library.playlistTracks
            .filter { it.playlistId == selectedPlaylistId && trackLookup.containsKey(it.trackUri) }
            .sortedBy { it.orderIndex }
    }

    val activeContextLabel = remember(library.playlists, library.activePlaylistId, library.tracks.size) {
        val activePl = library.playlists.find { it.id == library.activePlaylistId }
        activePl?.name ?: "Все треки (${library.tracks.size})"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedOffsetY.roundToInt()) }
            .alpha(1f - dragProgress * 0.45f)
            .pointerInput(onClose) {
                detectVerticalDragGestures(
                    onDragStart = { isDraggingDown = true },
                    onDragEnd = {
                        isDraggingDown = false
                        if (rawDragOffsetY >= dismissThresholdPx && onClose != null) {
                            rawDragOffsetY = 0f
                            onClose()
                        } else {
                            rawDragOffsetY = 0f
                        }
                    },
                    onDragCancel = {
                        isDraggingDown = false
                        rawDragOffsetY = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount > 0f || rawDragOffsetY > 0f) {
                            change.consume()
                            rawDragOffsetY = (rawDragOffsetY + dragAmount).coerceAtLeast(0f)
                        }
                    }
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            val compactArtSize = (maxHeight * 0.28f).coerceIn(156.dp, 240.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Drag Pill + Minimal Header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onClose?.invoke() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Свернуть музыку",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.cardSurface.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.clickable { showLibrarySheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = McIcons.Music,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = activeContextLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { showLibrarySheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_library_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = "Медиатека и плейлисты",
                                tint = tokens.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Center Stage: Dynamic Pulsing Substance + Cover Art / Stylish Placeholder + Track Info
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.size(compactArtSize + 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Clean centered, sharp gradient light & beat flashes behind the cover
                        if (tokens.atmosphere.musicGradientEnabled) {
                            MusicGradientLightHalo(
                                intensity = tokens.atmosphere.musicGradientIntensity,
                                sharpness = tokens.atmosphere.musicGradientSharpness,
                                reactivity = tokens.atmosphere.musicAudioReactivity,
                                amoled = tokens.atmosphere.musicAmoledBlack || tokens.atmosphere.amoledBlackEnabled,
                                isPlaying = playerState.isPlaying,
                                level = audioLevel,
                                bass = audioBass,
                                beat = beatPulse,
                                accent = tokens.atmosphere.effectiveMusicAccent,
                                secondary = tokens.atmosphere.musicPreset.liquid1,
                                tertiary = tokens.atmosphere.musicPreset.liquid3,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        HeroArtworkOrPlaceholder(
                            artPath = playerState.artPath,
                            accent = tokens.atmosphere.effectiveMusicAccent,
                            liquid1 = tokens.atmosphere.musicPreset.liquid1,
                            liquid2 = tokens.atmosphere.musicPreset.liquid2,
                            isPlaying = playerState.isPlaying,
                            modifier = Modifier.size(compactArtSize)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = playerState.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = playerState.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    if (!library.scanStatus.hasMediaPermission && library.scanStatus.safFolderCount == 0 && library.tracks.isEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(0.9f)
                        ) {
                            GlassButton(
                                text = "Разрешить аудио",
                                onClick = { audioPermLauncher.launch(audioPerm) },
                                primary = true,
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                text = "Папка SAF",
                                onClick = { safFolderLauncher.launch(null) },
                                primary = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Bottom Compact Dock: Timeline, Transport Controls, Volume Slider
                GlassCard(
                    elevated = true,
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val dur = playerState.durationMs.coerceAtLeast(1L).toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            ModernSlider(
                                value = playerState.positionMs.toFloat().coerceIn(0f, dur),
                                onValueChange = { musicController.seekTo(it.toLong()) },
                                valueRange = 0f..dur,
                                trackHeight = 6.dp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatShortTime(playerState.positionMs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                                    color = tokens.textSecondary
                                )
                                Text(
                                    text = formatShortTime(playerState.durationMs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                                    color = tokens.textMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { musicController.toggleShuffle() }, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Перемешать",
                                    tint = if (playerState.shuffleEnabled) tokens.accent else tokens.textMuted
                                )
                            }
                            IconButton(onClick = { musicController.previous() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущая", tint = tokens.textPrimary)
                            }
                            Surface(
                                shape = CircleShape,
                                color = tokens.accent,
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .size(58.dp)
                                    .testTag("music_play_pause_button")
                                    .clickable {
                                        if (playerState.queueCount == 0 && library.tracks.isNotEmpty()) {
                                            onPlayAll(0)
                                        } else {
                                            musicController.togglePlayPause()
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Пауза / Старт",
                                        tint = Color(0xFF0A0B10),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { musicController.next() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Следующая", tint = tokens.textPrimary)
                            }
                            IconButton(onClick = { musicController.cycleRepeatMode() }, modifier = Modifier.size(48.dp)) {
                                val (icon, tint) = when (playerState.repeatMode) {
                                    RepeatMode.ONE -> Icons.Rounded.RepeatOne to tokens.accent
                                    RepeatMode.ALL -> Icons.Rounded.Repeat to tokens.accent
                                    RepeatMode.OFF -> Icons.Rounded.Repeat to tokens.textMuted
                                }
                                Icon(icon, contentDescription = "Повтор", tint = tint)
                            }
                        }

                        // Volume control at the bottom
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Громкость",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            ModernSlider(
                                value = playerState.volume,
                                onValueChange = { musicController.setVolume(it) },
                                valueRange = 0f..1f,
                                trackHeight = 5.dp,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.accent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.35f)),
                                modifier = Modifier.clickable { showLibrarySheet = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QueueMusic,
                                        contentDescription = "Треки",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${library.tracks.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Library, Playlists & Hidden Tracks Bottom Sheet
    if (showLibrarySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLibrarySheet = false },
            sheetState = sheetState,
            containerColor = tokens.cardSurfaceElevated
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "lib_top") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Медиатека", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                            Text(
                                text = "Треки, плейлисты и скрытие локальных файлов",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { safFolderLauncher.launch(null) }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = "Выбрать папку SAF", tint = tokens.accent)
                            }
                            IconButton(onClick = onRefreshScan, modifier = Modifier.size(44.dp)) {
                                if (library.isScanning) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = tokens.accent)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Сканировать", tint = tokens.textPrimary)
                                }
                            }
                        }
                    }
                }

                item(key = "lib_chips") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "chip_all") {
                                GlassChip(
                                    label = "Все (${library.tracks.size})",
                                    selected = filterMode == LibraryFilterMode.ALL,
                                    onClick = {
                                        filterMode = LibraryFilterMode.ALL
                                        selectedPlaylistId = null
                                    }
                                )
                            }
                            items(library.playlists, key = { it.id }) { pl ->
                                GlassChip(
                                    label = pl.name,
                                    selected = filterMode == LibraryFilterMode.PLAYLIST && selectedPlaylistId == pl.id,
                                    onClick = {
                                        filterMode = LibraryFilterMode.PLAYLIST
                                        selectedPlaylistId = pl.id
                                    }
                                )
                            }
                            item(key = "chip_hidden") {
                                GlassChip(
                                    label = "Скрытые (${library.hiddenTracks.size})",
                                    selected = filterMode == LibraryFilterMode.HIDDEN,
                                    onClick = {
                                        filterMode = LibraryFilterMode.HIDDEN
                                        selectedPlaylistId = null
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        GlassChip(
                            label = "+ Плейлист",
                            selected = false,
                            onClick = { showCreatePlaylistDialog = true }
                        )
                    }
                }

                when (filterMode) {
                    LibraryFilterMode.HIDDEN -> {
                        if (library.hiddenTracks.isEmpty()) {
                            item(key = "hidden_empty") {
                                EmptyStateCard(
                                    icon = Icons.Rounded.VisibilityOff,
                                    title = "Нет скрытых файлов",
                                    description = "Скрытые с устройства аудиофайлы не попадают в список треков. Нажмите значок глаза на любом треке, чтобы скрыть его."
                                )
                            }
                        } else {
                            item(key = "restore_all") {
                                GlassButton(
                                    text = "Показать все скрытые (${library.hiddenTracks.size})",
                                    icon = Icons.Rounded.Visibility,
                                    onClick = onUnhideAllTracks,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            items(library.hiddenTracks, key = { it.uri }) { track ->
                                GlassCard(
                                    contentPadding = PaddingValues(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TrackArtworkThumb(artPath = track.artCachePath)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = tokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${track.artist} · ${formatShortTime(track.durationMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onUnhideTrack(track.uri) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Visibility,
                                                contentDescription = "Вернуть в библиотеку",
                                                tint = tokens.accent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibraryFilterMode.PLAYLIST -> {
                        if (activePlaylist != null) {
                            item(key = "pl_actions_${activePlaylist.id}") {
                                GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(activePlaylist.name, style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                                                Text(
                                                    "${activePlaylistEntries.size} треков",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                            Row {
                                                IconButton(onClick = {
                                                    onPlayPlaylist(activePlaylist.id, null)
                                                    showLibrarySheet = false
                                                }, modifier = Modifier.size(44.dp)) {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Играть плейлист", tint = tokens.accent)
                                                }
                                                IconButton(onClick = {
                                                    onDeletePlaylist(activePlaylist)
                                                    selectedPlaylistId = null
                                                    filterMode = LibraryFilterMode.ALL
                                                }, modifier = Modifier.size(44.dp)) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить плейлист", tint = tokens.danger)
                                                }
                                            }
                                        }
                                        GlassButton(
                                            text = "Добавить треки в плейлист",
                                            icon = Icons.Rounded.PlaylistAdd,
                                            onClick = {
                                                multiAddSearchQuery = ""
                                                showMultiAddSheet = true
                                            },
                                            primary = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("playlist_add_tracks_button")
                                        )
                                    }
                                }
                            }

                            if (activePlaylistEntries.isEmpty()) {
                                item(key = "pl_empty") {
                                    EmptyStateCard(
                                        icon = McIcons.Music,
                                        title = "Плейлист пока пуст",
                                        description = "Нажмите «Добавить треки в плейлист», чтобы отметить нужные композиции.",
                                        actionLabel = "Добавить",
                                        onAction = {
                                            multiAddSearchQuery = ""
                                            showMultiAddSheet = true
                                        }
                                    )
                                }
                            } else {
                                itemsIndexed(activePlaylistEntries, key = { _, e -> e.id }) { index, entry ->
                                    val track = trackLookup[entry.trackUri]
                                    if (track != null) {
                                        var dragDeltaY by remember { mutableFloatStateOf(0f) }
                                        GlassCard(
                                            onClick = {
                                                onPlayPlaylist(activePlaylist.id, track.uri)
                                                showLibrarySheet = false
                                            },
                                            contentPadding = PaddingValues(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .pointerInput(entry.id, index, activePlaylistEntries.size) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragEnd = { dragDeltaY = 0f },
                                                        onDragCancel = { dragDeltaY = 0f }
                                                    ) { change, dragAmount ->
                                                        change.consume()
                                                        dragDeltaY += dragAmount.y
                                                        if (dragDeltaY > 90f && index < activePlaylistEntries.lastIndex) {
                                                            dragDeltaY = 0f
                                                            onMovePlaylistTrack(activePlaylist.id, index, index + 1)
                                                        } else if (dragDeltaY < -90f && index > 0) {
                                                            dragDeltaY = 0f
                                                            onMovePlaylistTrack(activePlaylist.id, index, index - 1)
                                                        }
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.DragHandle, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                TrackArtworkThumb(artPath = track.artCachePath, sizeDp = 40)
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = if (playerState.currentUri == track.uri) tokens.accent else tokens.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = track.artist,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = tokens.textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (index > 0) {
                                                    IconButton(onClick = { onMovePlaylistTrack(activePlaylist.id, index, index - 1) }, modifier = Modifier.size(36.dp)) {
                                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Вверх", tint = tokens.textSecondary)
                                                    }
                                                }
                                                if (index < activePlaylistEntries.lastIndex) {
                                                    IconButton(onClick = { onMovePlaylistTrack(activePlaylist.id, index, index + 1) }, modifier = Modifier.size(36.dp)) {
                                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Вниз", tint = tokens.textSecondary)
                                                    }
                                                }
                                                IconButton(onClick = { onRemovePlaylistTrack(entry.id) }, modifier = Modifier.size(36.dp)) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Убрать", tint = tokens.danger)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibraryFilterMode.ALL -> {
                        item(key = "music_search") {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("Поиск по названию или исполнителю") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (filteredTracks.isEmpty()) {
                            item(key = "tracks_empty") {
                                EmptyStateCard(
                                    icon = McIcons.Music,
                                    title = "Треки не найдены",
                                    description = "Выдайте разрешение на аудио или выберите папку с музыкой через SAF.",
                                    actionLabel = "Выбрать папку",
                                    onAction = { safFolderLauncher.launch(null) }
                                )
                            }
                        } else {
                            itemsIndexed(filteredTracks, key = { _, t -> t.uri }) { _, track ->
                                val realIndex = library.tracks.indexOfFirst { it.uri == track.uri }.coerceAtLeast(0)
                                GlassCard(
                                    onClick = {
                                        onPlayAll(realIndex)
                                        showLibrarySheet = false
                                    },
                                    contentPadding = PaddingValues(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TrackArtworkThumb(artPath = track.artCachePath, sizeDp = 42)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (playerState.currentUri == track.uri) tokens.accent else tokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${track.artist} · ${formatShortTime(track.durationMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (library.playlists.isNotEmpty()) {
                                            IconButton(
                                                onClick = { trackForPlaylistPicker = track },
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlaylistAdd,
                                                    contentDescription = "В плейлист",
                                                    tint = tokens.textSecondary
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onHideTrack(track.uri) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("hide_track_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.VisibilityOff,
                                                contentDescription = "Скрыть аудиофайл",
                                                tint = tokens.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMultiAddSheet && activePlaylist != null) {
        val addedByUri = remember(activePlaylistEntries) {
            activePlaylistEntries.associateBy { it.trackUri }
        }
        val sheetTracks = remember(library.tracks, multiAddSearchQuery) {
            val q = multiAddSearchQuery.trim().lowercase()
            if (q.isEmpty()) library.tracks
            else library.tracks.filter {
                it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showMultiAddSheet = false },
            containerColor = tokens.cardSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Треки в «${activePlaylist.name}»",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Выбрано: ${addedByUri.size} из ${library.tracks.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent
                        )
                    }
                    GlassButton(
                        text = "Готово",
                        onClick = { showMultiAddSheet = false },
                        primary = true
                    )
                }

                OutlinedTextField(
                    value = multiAddSearchQuery,
                    onValueChange = { multiAddSearchQuery = it },
                    label = { Text("Поиск трека") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (sheetTracks.isEmpty()) {
                    Text(
                        text = "Треки не найдены",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textMuted,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sheetTracks, key = { it.uri }) { track ->
                            val existingEntry = addedByUri[track.uri]
                            val isAdded = existingEntry != null
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isAdded) tokens.accent.copy(alpha = 0.16f) else tokens.cardSurface,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isAdded) tokens.accent else tokens.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (existingEntry != null) {
                                            onRemovePlaylistTrack(existingEntry.id)
                                        } else {
                                            onAddTrackToPlaylist(activePlaylist.id, track.uri)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    TrackArtworkThumb(artPath = track.artCachePath, sizeDp = 42)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isAdded) tokens.accent else tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${track.artist} · ${formatShortTime(track.durationMs)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isAdded) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (isAdded) "В плейлисте" else "Добавить",
                                        tint = if (isAdded) tokens.accent else tokens.textMuted,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Новый плейлист") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Название плейлиста") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName)
                            newPlaylistName = ""
                            showCreatePlaylistDialog = false
                        }
                    }
                ) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Отмена") }
            }
        )
    }

    trackForPlaylistPicker?.let { selectedTrack ->
        val trackPlaylistIds = remember(library.playlistTracks, selectedTrack.uri) {
            library.playlistTracks.filter { it.trackUri == selectedTrack.uri }.associateBy { it.playlistId }
        }
        AlertDialog(
            onDismissRequest = { trackForPlaylistPicker = null },
            title = { Text("Добавить в плейлист") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    library.playlists.forEach { pl ->
                        val existing = trackPlaylistIds[pl.id]
                        GlassChip(
                            label = if (existing != null) "${pl.name} (добавлен)" else pl.name,
                            selected = existing != null,
                            onClick = {
                                if (existing != null) onRemovePlaylistTrack(existing.id)
                                else onAddTrackToPlaylist(pl.id, selectedTrack.uri)
                                trackForPlaylistPicker = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { trackForPlaylistPicker = null }) { Text("Закрыть") }
            }
        )
    }
}

/**
 * Concentrated centered gradient light & sharp beat flashes behind the artwork, adapted to bright/dark theme.
 */
@Composable
private fun MusicGradientLightHalo(
    intensity: Float,
    sharpness: Float,
    reactivity: Float,
    amoled: Boolean,
    isPlaying: Boolean,
    level: Float,
    bass: Float,
    beat: Float,
    accent: Color,
    secondary: Color,
    tertiary: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val react = if (isPlaying) reactivity.coerceIn(0f, 1.5f) else 0f
        val beatEnergy = (beat * react).coerceIn(0f, 1.5f)
        val bassEnergy = (bass * react).coerceIn(0f, 1.5f)
        val levelEnergy = (level * react).coerceIn(0f, 1.5f)
        val vuPulse = (levelEnergy * 0.65f + bassEnergy * 0.35f).coerceIn(0f, 1.5f)

        val baseR = size.minDimension * (0.42f + vuPulse * 0.12f + beatEnergy * 0.06f)
        val brightness = (0.24f + intensity * 0.62f + vuPulse * 0.48f + beatEnergy * 0.52f).coerceIn(0.12f, 1.45f)
        val sharpStop1 = (0.32f + (1f - sharpness) * 0.22f).coerceIn(0.22f, 0.58f)
        val sharpStop2 = (0.64f + (1f - sharpness) * 0.22f).coerceIn(0.55f, 0.88f)

        // Bright themes get vivid white-tinted flashes; dark/AMOLED themes keep deep saturated contrast flashes
        val flashCoreColor = if (amoled) {
            accent
        } else {
            Color(
                red = (accent.red * 0.68f + 0.32f).coerceIn(0f, 1f),
                green = (accent.green * 0.68f + 0.32f).coerceIn(0f, 1f),
                blue = (accent.blue * 0.68f + 0.32f).coerceIn(0f, 1f),
                alpha = 1f
            )
        }

        drawCircle(
            brush = Brush.radialGradient(
                0.0f to flashCoreColor.copy(alpha = ((0.38f + beatEnergy * 0.48f) * brightness).coerceIn(0f, 0.96f)),
                sharpStop1 to tertiary.copy(alpha = ((0.32f + bassEnergy * 0.32f) * brightness).coerceIn(0f, 0.82f)),
                sharpStop2 to secondary.copy(alpha = (0.16f * brightness).coerceIn(0f, 0.45f)),
                1.0f to Color.Transparent,
                center = Offset(cx, cy),
                radius = baseR.coerceAtLeast(1f)
            ),
            center = Offset(cx, cy),
            radius = baseR.coerceAtLeast(1f)
        )

        // Sharp centered beat flash ring expanding gently around the cover
        if (beatEnergy > 0.04f) {
            val ringR = size.minDimension * (0.35f + (1f - beat.coerceIn(0f, 1f)) * 0.14f + bassEnergy * 0.04f)
            val strokeW = (14f * (1f - sharpness * 0.55f) + 3.5f)
            drawCircle(
                color = flashCoreColor.copy(alpha = (beatEnergy * 0.62f * intensity).coerceIn(0f, 0.90f)),
                radius = ringR.coerceAtLeast(1f),
                center = Offset(cx, cy),
                style = Stroke(width = strokeW)
            )
        }
    }
}

@Composable
private fun HeroArtworkOrPlaceholder(
    artPath: String?,
    accent: Color,
    liquid1: Color,
    liquid2: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val hasArt = !artPath.isNullOrBlank() && File(artPath).exists()

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = tokens.cardSurfaceElevated,
        border = BorderStroke(
            width = 1.5.dp,
            color = accent.copy(alpha = if (isPlaying) 0.55f else 0.25f)
        ),
        shadowElevation = 14.dp,
        modifier = modifier
    ) {
        if (hasArt) {
            AsyncImage(
                model = File(artPath!!),
                contentDescription = "Обложка трека",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                liquid2,
                                Color(0xFF0A0B10),
                                liquid1.copy(alpha = 0.85f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = McIcons.Music,
                            contentDescription = "Обложка трека",
                            tint = accent,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared modern compact music drawer for Focus Mode and Challenges screen.
 */
@Composable
fun CompactMusicDrawer(
    playerState: MusicPlayerState,
    musicLibrary: MusicLibraryUiState,
    musicController: MusicController,
    onPlayPlaylist: (Long, String?) -> Unit,
    onPlayAll: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onCloseDrawer: (() -> Unit)? = null
) {
    val tokens = LocalMcTheme.current
    var trackListExpanded by remember { mutableStateOf(false) }

    val displayedTracks = remember(
        musicLibrary.tracks,
        musicLibrary.playlistTracks,
        musicLibrary.activePlaylistId
    ) {
        if (musicLibrary.activePlaylistId == -1L) {
            musicLibrary.tracks
        } else {
            val byUri = musicLibrary.tracks.associateBy { it.uri }
            musicLibrary.playlistTracks
                .filter { it.playlistId == musicLibrary.activePlaylistId }
                .sortedBy { it.orderIndex }
                .mapNotNull { byUri[it.trackUri] }
        }
    }

    GlassCard(
        elevated = true,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(260))
            .testTag("compact_music_drawer")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrackArtworkThumb(artPath = playerState.artPath, sizeDp = 40)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playerState.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = playerState.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.cardSurface,
                    border = BorderStroke(
                        1.dp,
                        if (trackListExpanded) tokens.accent else tokens.cardBorder
                    ),
                    modifier = Modifier.clickable { trackListExpanded = !trackListExpanded }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueueMusic,
                            contentDescription = "Список треков",
                            tint = if (trackListExpanded) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${displayedTracks.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (trackListExpanded) tokens.accent else tokens.textPrimary
                        )
                        Icon(
                            imageVector = if (trackListExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (onCloseDrawer != null) {
                    IconButton(onClick = onCloseDrawer, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Скрыть плеер", tint = tokens.textMuted)
                    }
                }
            }

            val duration = playerState.durationMs.coerceAtLeast(1L).toFloat()
            ModernSlider(
                value = playerState.positionMs.toFloat().coerceIn(0f, duration),
                onValueChange = { musicController.seekTo(it.toLong()) },
                valueRange = 0f..duration,
                trackHeight = 5.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { musicController.toggleShuffle() }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Перемешать",
                        tint = if (playerState.shuffleEnabled) tokens.accent else tokens.textMuted
                    )
                }
                IconButton(onClick = { musicController.previous() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущая", tint = tokens.textPrimary)
                }
                Surface(
                    shape = CircleShape,
                    color = tokens.accent,
                    modifier = Modifier
                        .size(46.dp)
                        .clickable {
                            if (playerState.queueCount == 0) {
                                if (musicLibrary.activePlaylistId != -1L && displayedTracks.isNotEmpty()) {
                                    onPlayPlaylist(musicLibrary.activePlaylistId, null)
                                } else if (musicLibrary.tracks.isNotEmpty()) {
                                    onPlayAll(0)
                                }
                            } else {
                                musicController.togglePlayPause()
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Пауза / Воспроизведение",
                            tint = Color(0xFF0A0B10)
                        )
                    }
                }
                IconButton(onClick = { musicController.next() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Следующая", tint = tokens.textPrimary)
                }
                IconButton(onClick = { musicController.cycleRepeatMode() }, modifier = Modifier.size(44.dp)) {
                    val (icon, tint) = when (playerState.repeatMode) {
                        RepeatMode.ONE -> Icons.Rounded.RepeatOne to tokens.accent
                        RepeatMode.ALL -> Icons.Rounded.Repeat to tokens.accent
                        RepeatMode.OFF -> Icons.Rounded.Repeat to tokens.textMuted
                    }
                    Icon(icon, contentDescription = "Режим повтора", tint = tint)
                }
            }

            AnimatedVisibility(visible = trackListExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = "Громкость",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        ModernSlider(
                            value = playerState.volume,
                            onValueChange = { musicController.setVolume(it) },
                            valueRange = 0f..1f,
                            trackHeight = 4.5.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "all_tracks") {
                            GlassChip(
                                label = "Все (${musicLibrary.tracks.size})",
                                selected = musicLibrary.activePlaylistId == -1L,
                                onClick = { onPlayAll(0) }
                            )
                        }
                        items(musicLibrary.playlists, key = { it.id }) { pl ->
                            GlassChip(
                                label = pl.name,
                                selected = musicLibrary.activePlaylistId == pl.id,
                                onClick = { onPlayPlaylist(pl.id, null) }
                            )
                        }
                    }

                    if (displayedTracks.isEmpty()) {
                        Text(
                            text = if (musicLibrary.activePlaylistId != -1L) {
                                "В этом плейлисте пока нет треков."
                            } else {
                                "Медиатека пуста. Добавьте музыку во вкладке «Музыка»."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 210.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(displayedTracks, key = { _, t -> t.uri }) { idx, track ->
                                val isCurrent = playerState.currentUri == track.uri
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isCurrent) tokens.accent.copy(alpha = 0.16f) else tokens.cardSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isCurrent) tokens.accent.copy(alpha = 0.7f) else tokens.cardBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (musicLibrary.activePlaylistId != -1L) {
                                                onPlayPlaylist(musicLibrary.activePlaylistId, track.uri)
                                            } else {
                                                onPlayAll(idx)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TrackArtworkThumb(artPath = track.artCachePath, sizeDp = 34)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isCurrent) tokens.accent else tokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.artist,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatShortTime(track.durationMs),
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
        }
    }
}

@Composable
fun TrackArtworkThumb(artPath: String?, sizeDp: Int = 46) {
    val tokens = LocalMcTheme.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(tokens.glassSurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        if (!artPath.isNullOrBlank() && File(artPath).exists()) {
            AsyncImage(
                model = File(artPath),
                contentDescription = "Обложка трека",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = McIcons.Music,
                contentDescription = null,
                tint = tokens.accent.copy(alpha = 0.75f),
                modifier = Modifier.size((sizeDp * 0.45f).dp)
            )
        }
    }
}

@Composable
fun MiniPlayerBar(
    playerState: MusicPlayerState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenMusic: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val progress = if (playerState.durationMs > 0L) {
        (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    GlassCard(
        elevated = true,
        cornerRadius = 18.dp,
        onClick = onOpenMusic,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mini_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtworkThumb(artPath = playerState.artPath, sizeDp = 40)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playerState.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = playerState.artist,
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(42.dp)) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Пауза / Воспроизведение",
                        tint = tokens.accent
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(42.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Следующий трек",
                        tint = tokens.textPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("mini_player_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Скрыть плеер",
                        tint = tokens.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(tokens.accent, tokens.atmosphere.preset.liquid3)
                            )
                        )
                )
            }
        }
    }
}
