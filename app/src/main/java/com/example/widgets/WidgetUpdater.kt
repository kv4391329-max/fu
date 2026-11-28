package com.example.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.glance.appwidget.updateAll
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun enqueueImmediateUpdate(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            updateAllNow(appCtx)
        }
    }

    suspend fun updateAllNow(context: Context) {
        val appCtx = context.applicationContext
        runCatching { FocusWidget().updateAll(appCtx) }
        runCatching { QuickIdeaWidget().updateAll(appCtx) }
        runCatching { TodayHabitsWidget().updateAll(appCtx) }
        runCatching { ActiveChallengeWidget().updateAll(appCtx) }
        runCatching { MiniPlayerWidget().updateAll(appCtx) }
        runCatching { ProjectsWidget().updateAll(appCtx) }
        runCatching { QuickExpenseWidget().updateAll(appCtx) }
        runCatching { DailyThoughtWidget().updateAll(appCtx) }
        runCatching { WeeklyActivityWidget().updateAll(appCtx) }

        if (Build.VERSION.SDK_INT >= 35) {
            registerAndroid15Previews(appCtx)
        }
    }

    private fun registerAndroid15Previews(context: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val mgr = context.getSystemService(AppWidgetManager::class.java) ?: return
        val entries = listOf(
            FocusWidgetReceiver::class.java to Pair("FOCUS СЕГОДНЯ", "Войти в фокус"),
            QuickIdeaWidgetReceiver::class.java to Pair("MY TIMELINE", "Mind Telegram"),
            TodayHabitsWidgetReceiver::class.java to Pair("НАПОМИНАНИЯ", "Задачи и ритм"),
            ActiveChallengeWidgetReceiver::class.java to Pair("ВЫЗОВ ДНЯ", "День N из M"),
            MiniPlayerWidgetReceiver::class.java to Pair("МУЗЫКА", "Мини-плеер Media3"),
            ProjectsWidgetReceiver::class.java to Pair("ПРОЕКТЫ", "Сроки и прогресс"),
            QuickExpenseWidgetReceiver::class.java to Pair("БАЛАНС", "Быстрый расход"),
            DailyThoughtWidgetReceiver::class.java to Pair("DAILY THOUGHT", "Мысль дня"),
            WeeklyActivityWidgetReceiver::class.java to Pair("АКТИВНОСТЬ", "7 дней фокуса")
        )
        entries.forEach { (cls, labels) ->
            runCatching {
                val rv = RemoteViews(context.packageName, R.layout.widget_preview_card).apply {
                    setTextViewText(R.id.preview_kicker, labels.first)
                    setTextViewText(R.id.preview_title, labels.second)
                }
                mgr.setWidgetPreview(
                    ComponentName(context, cls),
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                    rv
                )
            }
        }
    }
}
