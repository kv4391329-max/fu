package com.example.feature.focus

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.MusicLibraryUiState
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.data.music.MusicController
import com.example.data.music.MusicPlayerState
import com.example.feature.music.CompactMusicDrawer

/**
 * Pure immersive Focus Screen:
 * - Hides status and navigation bars, keeps screen awake (FLAG_KEEP_SCREEN_ON).
 * - Automatically switches Live Background to pure-black AMOLED mode.
 * - Contains ONLY TWO PRIMARY BUTTONS ("Стоп" and "Музыка") and the large bold tabular stopwatch.
 * - Tapping "Музыка" smoothly toggles a compact floating panel (~1/4 screen height) that expands when opening the track list.
 */
@Composable
fun FocusScreen(
    focusState: FocusUiState,
    playerState: MusicPlayerState,
    musicLibrary: MusicLibraryUiState,
    musicController: MusicController,
    onStopFocus: (StopReason) -> Unit,
    onPlayPlaylist: (Long, String?) -> Unit,
    onPlayAll: (Int) -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    var showMusicPanel by remember { mutableStateOf(false) }

    BackHandler {
        onStopFocus(StopReason.BACK_GESTURE)
    }

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val formattedTimer = remember(focusState.elapsedSeconds) {
        formatStopwatch(focusState.elapsedSeconds)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Unobstructed bold tabular stopwatch
            Text(
                text = formattedTimer,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = MonoTabularFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (focusState.elapsedSeconds >= 3600L) 54.sp else 72.sp,
                    letterSpacing = (-1.5).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = tokens.textPrimary,
                maxLines = 1,
                modifier = Modifier.testTag("focus_stopwatch_text")
            )

            // Bottom zone: compact floating music drawer + ONLY TWO BUTTONS
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedVisibility(
                    visible = showMusicPanel,
                    enter = fadeIn(tween(240)) + expandVertically(tween(260)) + slideInVertically(tween(260)) { it / 3 },
                    exit = fadeOut(tween(200)) + shrinkVertically(tween(220)) + slideOutVertically(tween(220)) { it / 3 }
                ) {
                    CompactMusicDrawer(
                        playerState = playerState,
                        musicLibrary = musicLibrary,
                        musicController = musicController,
                        onPlayPlaylist = onPlayPlaylist,
                        onPlayAll = onPlayAll
                    )
                }

                // ONLY TWO BUTTONS: "Стоп" and "Музыка"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassButton(
                        text = "Стоп",
                        icon = Icons.Rounded.Stop,
                        onClick = { onStopFocus(StopReason.USER_STOP) },
                        primary = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("focus_stop_button")
                    )

                    GlassButton(
                        text = "Музыка",
                        icon = McIcons.Music,
                        onClick = { showMusicPanel = !showMusicPanel },
                        primary = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("focus_music_button")
                    )
                }
            }
        }
    }
}

fun formatStopwatch(totalSeconds: Long): String {
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return if (h > 0L) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatShortTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%02d:%02d".format(m, s)
}
