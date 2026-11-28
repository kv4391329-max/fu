package com.example.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.MainCharacterApp
import com.example.core.model.AtmospherePresets
import com.example.data.preferences.WidgetInstanceConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

object WidgetSizes {
    val S2x1 = DpSize(110.dp, 50.dp)
    val S4x1 = DpSize(250.dp, 50.dp)
    val S2x2 = DpSize(110.dp, 110.dp)
    val S4x2 = DpSize(250.dp, 110.dp)
    val S4x4 = DpSize(250.dp, 250.dp)

    val ResponsiveAll = SizeMode.Responsive(setOf(S2x1, S4x1, S2x2, S4x2, S4x4))
}

@Composable
fun GlanceGlassBox(
    config: WidgetInstanceConfig,
    onClick: Action? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val preset = AtmospherePresets.byId(config.presetId)
    val bgColor = preset.surfaceBg.copy(alpha = config.opacity.coerceIn(0.45f, 0.98f))
    val baseMod = GlanceModifier
        .fillMaxSize()
        .cornerRadius(22.dp)
        .background(ColorProvider(bgColor))
        .let { if (onClick != null) it.clickable(onClick) else it }
        .padding(14.dp)

    Box(modifier = baseMod) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start,
            content = content
        )
    }
}

fun widgetDeepLinkAction(context: Context, route: String): Action {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_ROUTE, route)
    }
    return actionStartActivity(intent)
}

fun quickCaptureAction(context: Context, mode: String): Action {
    val intent = Intent(context, QuickCaptureActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(QuickCaptureActivity.EXTRA_MODE, mode)
    }
    return actionStartActivity(intent)
}

@Composable
fun WidgetCaption(text: String, color: Color) {
    Text(
        text = text,
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        ),
        maxLines = 1
    )
}

@Composable
fun WidgetTitle(text: String, color: Color = Color(0xFFF3F4F8), maxLines: Int = 1) {
    Text(
        text = text,
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        ),
        maxLines = maxLines
    )
}

@Composable
fun WidgetBody(text: String, color: Color = Color(0xFFB8BCCB), maxLines: Int = 2) {
    Text(
        text = text,
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal
        ),
        maxLines = maxLines
    )
}

@Composable
fun isCompactHeight(): Boolean = LocalSize.current.height < 90.dp

@Composable
fun isExpandedHeight(): Boolean = LocalSize.current.height >= 190.dp

// Interactive ActionCallbacks
val PARAM_ID = ActionParameters.Key<Long>("item_id")
val PARAM_DONE = ActionParameters.Key<Boolean>("is_done")
val PARAM_PLAYER_CMD = ActionParameters.Key<String>("player_cmd")

class ToggleHabitActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[PARAM_ID] ?: return
        val currentlyDone = parameters[PARAM_DONE] ?: false
        val app = context.applicationContext as MainCharacterApp
        withContext(Dispatchers.IO) {
            app.container.repository.toggleHabitDay(
                habitId = habitId,
                epochDay = LocalDate.now().toEpochDay(),
                currentlyCompleted = currentlyDone
            )
            WidgetUpdater.updateAllNow(context)
        }
    }
}

class ToggleChallengeActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val challengeId = parameters[PARAM_ID] ?: return
        val currentlyDone = parameters[PARAM_DONE] ?: false
        val app = context.applicationContext as MainCharacterApp
        withContext(Dispatchers.IO) {
            app.container.repository.toggleChallengeDay(
                challengeId = challengeId,
                epochDay = LocalDate.now().toEpochDay(),
                currentlyCompleted = currentlyDone
            )
            WidgetUpdater.updateAllNow(context)
        }
    }
}

class MusicCommandActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val cmd = parameters[PARAM_PLAYER_CMD] ?: return
        val app = context.applicationContext as MainCharacterApp
        withContext(Dispatchers.Main.immediate) {
            val ctrl = app.container.musicController
            when (cmd) {
                "toggle" -> ctrl.togglePlayPause()
                "next" -> ctrl.next()
                "prev" -> ctrl.previous()
            }
        }
        WidgetUpdater.updateAllNow(context)
    }
}
