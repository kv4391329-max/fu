package com.example.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.MainCharacterApp
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LiquidLightBackground
import com.example.core.designsystem.MainCharacterTheme
import com.example.core.model.AtmosphereConfig
import com.example.core.model.AtmospherePresets
import com.example.data.local.ChallengeEntity
import com.example.data.local.ProjectEntity
import com.example.data.preferences.WidgetInstanceConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as MainCharacterApp
        val prefs = app.container.preferences
        val repo = app.container.repository

        setContent {
            val scope = rememberCoroutineScope()
            var selectedPresetId by remember { mutableStateOf("graphite_lavender") }
            var opacity by remember { mutableFloatStateOf(0.88f) }
            var variant by remember { mutableStateOf("default") }
            var selectedItemId by remember { mutableLongStateOf(-1L) }
            var projects by remember { mutableStateOf<List<ProjectEntity>>(emptyList()) }
            var challenges by remember { mutableStateOf<List<ChallengeEntity>>(emptyList()) }

            LaunchedEffect(appWidgetId) {
                val existing = prefs.getWidgetConfig(appWidgetId)
                selectedPresetId = existing.presetId
                opacity = existing.opacity
                variant = existing.variant
                selectedItemId = existing.selectedItemId
                projects = repo.projects.first().filter { !it.isArchived }
                challenges = repo.challenges.first()
            }

            val atmosphere = AtmosphereConfig(presetId = selectedPresetId)
            MainCharacterTheme(atmosphere = atmosphere) {
                LiquidLightBackground(atmosphere = atmosphere, isFocusMode = false) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 600.dp)
                                .align(Alignment.Center),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                Text(
                                    text = "Настройка виджета",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFFF3F4F8)
                                )
                            }

                            item {
                                GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Пресет оформления (12)", style = MaterialTheme.typography.titleMedium)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(AtmospherePresets.all, key = { it.id }) { p ->
                                                val sel = selectedPresetId == p.id
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = Color.Transparent,
                                                    border = BorderStroke(
                                                        if (sel) 2.dp else 1.dp,
                                                        if (sel) p.accent else Color(0x36FFFFFF)
                                                    ),
                                                    modifier = Modifier
                                                        .size(width = 124.dp, height = 64.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable { selectedPresetId = p.id }
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(
                                                                Brush.linearGradient(listOf(p.baseBg, p.liquid1, p.liquid3))
                                                            )
                                                            .padding(8.dp),
                                                        contentAlignment = Alignment.BottomStart
                                                    ) {
                                                        Text(p.name, style = MaterialTheme.typography.labelMedium, color = Color.White)
                                                    }
                                                }
                                            }
                                        }

                                        Text("Прозрачность стекла: ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                        Slider(
                                            value = opacity,
                                            onValueChange = { opacity = it },
                                            valueRange = 0.45f..0.98f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = atmosphere.effectiveAccent,
                                                activeTrackColor = atmosphere.effectiveAccent
                                            )
                                        )

                                        Text("Вариант отображения", style = MaterialTheme.typography.labelMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            GlassChip("Стандарт", variant == "default", { variant = "default" })
                                            GlassChip("Компактный", variant == "compact", { variant = "compact" })
                                        }
                                    }
                                }
                            }

                            if (projects.isNotEmpty() || challenges.isNotEmpty()) {
                                item {
                                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Конкретный проект / вызов (опционально)", style = MaterialTheme.typography.titleMedium)
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                item {
                                                    GlassChip("Авто", selectedItemId == -1L, { selectedItemId = -1L })
                                                }
                                                items(projects, key = { "p_${it.id}" }) { p ->
                                                    GlassChip(p.title, selectedItemId == p.id, { selectedItemId = p.id })
                                                }
                                                items(challenges, key = { "c_${it.id}" }) { c ->
                                                    GlassChip(c.title, selectedItemId == c.id, { selectedItemId = c.id })
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                GlassButton(
                                    text = "Применить к виджету",
                                    onClick = {
                                        scope.launch {
                                            prefs.saveWidgetConfig(
                                                WidgetInstanceConfig(
                                                    appWidgetId = appWidgetId,
                                                    presetId = selectedPresetId,
                                                    opacity = opacity,
                                                    variant = variant,
                                                    selectedItemId = selectedItemId
                                                )
                                            )
                                            WidgetUpdater.updateAllNow(this@WidgetConfigActivity)
                                            val resultValue = Intent().putExtra(
                                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                appWidgetId
                                            )
                                            setResult(Activity.RESULT_OK, resultValue)
                                            finish()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
