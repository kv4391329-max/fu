package com.example.feature.ideas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.data.local.IdeaEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ruLocale = Locale("ru")
private val fullDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", ruLocale)
private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMM", ruLocale)
private val monthNamesRu = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

fun resolveIdeaEpochDay(idea: IdeaEntity): Long {
    if (idea.eventEpochDay > 0L) return idea.eventEpochDay
    return Instant.ofEpochMilli(idea.createdAtMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
}

fun formatEpochDayFull(epochDay: Long): String {
    return LocalDate.ofEpochDay(epochDay).format(fullDateFormatter)
}

fun formatEpochDaySpine(epochDay: Long): Pair<String, String> {
    val date = LocalDate.ofEpochDay(epochDay)
    return date.format(dayMonthFormatter).replace(".", "") to date.year.toString()
}

fun formatYearMonthRu(ym: YearMonth): String {
    val idx = (ym.monthValue - 1).coerceIn(0, 11)
    return "${monthNamesRu[idx]} ${ym.year}"
}

@Composable
fun TimelineCalendarPanel(
    currentMonth: YearMonth,
    selectedEpochDay: Long?,
    eventCountByDay: Map<Long, Int>,
    onMonthChange: (YearMonth) -> Unit,
    onSelectDay: (Long?) -> Unit,
    onCreateOnSelectedDay: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val firstDayOfMonth = remember(currentMonth) { currentMonth.atDay(1) }
    val daysInMonth = remember(currentMonth) { currentMonth.lengthOfMonth() }
    val leadingBlanks = remember(firstDayOfMonth) { firstDayOfMonth.dayOfWeek.value - 1 } // Monday = 1 -> 0

    val cells = remember(currentMonth, daysInMonth, leadingBlanks) {
        val list = ArrayList<LocalDate?>(42)
        repeat(leadingBlanks) { list += null }
        for (day in 1..daysInMonth) {
            list += currentMonth.atDay(day)
        }
        while (list.size % 7 != 0) {
            list += null
        }
        list
    }

    GlassCard(
        elevated = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("timeline_calendar_panel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onMonthChange(currentMonth.minusMonths(1)) },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Предыдущий месяц",
                        tint = tokens.textPrimary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatYearMonthRu(currentMonth),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary
                    )
                    val monthEvents = remember(currentMonth, eventCountByDay) {
                        val start = currentMonth.atDay(1).toEpochDay()
                        val end = currentMonth.atEndOfMonth().toEpochDay()
                        eventCountByDay.entries
                            .filter { it.key in start..end }
                            .sumOf { it.value }
                    }
                    Text(
                        text = "Событий за месяц: $monthEvents",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }

                IconButton(
                    onClick = { onMonthChange(currentMonth.plusMonths(1)) },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Следующий месяц",
                        tint = tokens.textPrimary
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { wd ->
                    Text(
                        text = wd,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            )
                        } else {
                            val epoch = date.toEpochDay()
                            val count = eventCountByDay[epoch] ?: 0
                            val isSelected = selectedEpochDay == epoch
                            val isToday = epoch == todayEpoch

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isSelected -> tokens.accent.copy(alpha = 0.24f)
                                    count > 0 -> tokens.cardSurfaceElevated
                                    else -> Color.Transparent
                                },
                                border = when {
                                    isSelected -> BorderStroke(1.5.dp, tokens.accent)
                                    isToday -> BorderStroke(1.dp, tokens.accent.copy(alpha = 0.55f))
                                    count > 0 -> BorderStroke(1.dp, tokens.cardBorder)
                                    else -> null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectDay(if (isSelected) null else epoch)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = MonoTabularFontFamily,
                                                fontWeight = if (isSelected || count > 0) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = when {
                                                isSelected -> tokens.accent
                                                isToday -> tokens.textPrimary
                                                count > 0 -> tokens.textPrimary
                                                else -> tokens.textSecondary
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        if (count > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.accent)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(5.dp))
                                        }
                                    }
                                    if (count > 1) {
                                        Text(
                                            text = "$count",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = tokens.accent,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 2.dp, end = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedEpochDay != null) {
                val count = eventCountByDay[selectedEpochDay] ?: 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatEpochDayFull(selectedEpochDay)} · записей: $count",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onSelectDay(null) }) {
                        Text("Все даты", color = tokens.textMuted)
                    }
                    GlassButton(
                        text = "Добавить",
                        icon = Icons.Rounded.Add,
                        onClick = { onCreateOnSelectedDay(selectedEpochDay) }
                    )
                }
            }
        }
    }
}
