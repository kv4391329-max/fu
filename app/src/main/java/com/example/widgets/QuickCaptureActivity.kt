package com.example.widgets

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.MainCharacterApp
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.MainCharacterTheme
import com.example.core.model.AtmosphereConfig
import com.example.core.model.DefaultExpenseCategories
import com.example.core.model.DefaultTimelineCategories
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.IdeaEntity
import kotlinx.coroutines.launch
import java.time.LocalDate

class QuickCaptureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val mode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_IDEA
        val app = application as MainCharacterApp
        val repo = app.container.repository
        val prefs = app.container.preferences

        setContent {
            val atmosphere by prefs.atmosphereFlow.collectAsState(initial = AtmosphereConfig())
            val scope = rememberCoroutineScope()

            MainCharacterTheme(atmosphere = atmosphere) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(
                        elevated = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 500.dp)
                    ) {
                        if (mode == MODE_EXPENSE) {
                            var title by remember { mutableStateOf("") }
                            var amount by remember { mutableStateOf("") }
                            var currency by remember { mutableStateOf("RUB") }
                            var cat by remember { mutableStateOf("Еда") }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Быстрый расход", style = MaterialTheme.typography.titleLarge)
                                    TextButton(onClick = { finish() }) { Text("Закрыть") }
                                }
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("На что") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = amount,
                                    onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                                    label = { Text("Сумма") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassChip("RUB ₽", currency == "RUB", { currency = "RUB" })
                                    GlassChip("USD $", currency == "USD", { currency = "USD" })
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(DefaultExpenseCategories.defaults) { c ->
                                        GlassChip(c, cat == c, { cat = c })
                                    }
                                }
                                GlassButton(
                                    text = "Сохранить трату",
                                    onClick = {
                                        val amt = amount.replace(',', '.').toDoubleOrNull() ?: 0.0
                                        if (title.isNotBlank() && amt > 0.0) {
                                            scope.launch {
                                                repo.upsertTransaction(
                                                    FinanceTransactionEntity(
                                                        title = title.trim(),
                                                        amount = amt,
                                                        currency = currency,
                                                        isIncome = false,
                                                        category = cat
                                                    )
                                                )
                                                WidgetUpdater.updateAllNow(this@QuickCaptureActivity)
                                                finish()
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            val customCategories by repo.ideaCategories.collectAsState(initial = emptyList())
                            val categoryOptions = remember(customCategories) {
                                (DefaultTimelineCategories.builtIn + customCategories.map { it.name })
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinct()
                            }
                            var title by remember { mutableStateOf("") }
                            var body by remember { mutableStateOf("") }
                            var category by remember(categoryOptions) {
                                mutableStateOf(categoryOptions.first())
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Быстрое событие", style = MaterialTheme.typography.titleLarge)
                                    TextButton(onClick = { finish() }) { Text("Закрыть") }
                                }
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("Название события или заметка") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = body,
                                    onValueChange = { body = it },
                                    label = { Text("Детали") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(categoryOptions) { c ->
                                        GlassChip(c, category == c, { category = c })
                                    }
                                }
                                GlassButton(
                                    text = "Сохранить в My Timeline",
                                    onClick = {
                                        if (title.isNotBlank()) {
                                            scope.launch {
                                                val now = System.currentTimeMillis()
                                                repo.upsertIdea(
                                                    IdeaEntity(
                                                        title = title.trim(),
                                                        body = body.trim(),
                                                        category = category,
                                                        eventEpochDay = LocalDate.now().toEpochDay(),
                                                        createdAtMillis = now,
                                                        updatedAtMillis = now
                                                    )
                                                )
                                                WidgetUpdater.updateAllNow(this@QuickCaptureActivity)
                                                finish()
                                            }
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

    companion object {
        const val EXTRA_MODE = "capture_mode"
        const val MODE_IDEA = "idea"
        const val MODE_EXPENSE = "expense"
    }
}
