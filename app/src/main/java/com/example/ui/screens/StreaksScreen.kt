package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HabitColor
import com.example.data.HabitIcon
import com.example.ui.DashboardData
import com.example.ui.DayRingStatus
import com.example.ui.HabitWeeklySummary
import com.example.ui.components.DualStreakRing
import com.example.ui.components.habitIconVector
import com.example.util.PersianFormatters
import com.example.util.PersianFormatters.toPersian

@Composable
fun StreaksScreen(
    data: DashboardData,
    modifier: Modifier = Modifier,
) {
    val todayIndex = remember(data.weeklyRings) {
        data.weeklyRings.indexOfFirst { it.dayInfo.isToday }.coerceAtLeast(0)
    }
    var selectedDayIndex by remember(todayIndex) { mutableIntStateOf(todayIndex) }
    val selectedDay = data.weeklyRings.getOrNull(selectedDayIndex) ?: data.weeklyRings.firstOrNull()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "streaks_header") {
                Column {
                    Text(
                        text = stringResource(R.string.streaks_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = data.todayJalaliLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Three KPI Cards
            item(key = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StreakKpiCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        value = "${data.currentStreakDays.toPersian()} ${stringResource(R.string.streaks_days_unit)}",
                        label = stringResource(R.string.streaks_current_streak),
                        tint = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f),
                    )
                    StreakKpiCard(
                        icon = Icons.Rounded.EmojiEvents,
                        value = "${data.bestStreakDays.toPersian()} ${stringResource(R.string.streaks_days_unit)}",
                        label = stringResource(R.string.streaks_best_streak),
                        tint = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f),
                    )
                    StreakKpiCard(
                        icon = Icons.Rounded.Insights,
                        value = PersianFormatters.formatPercent(data.weeklyOverallPercent),
                        label = stringResource(R.string.streaks_weekly_score),
                        tint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Interactive Weekly Streak Rings Card
            item(key = "interactive_rings") {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Selected Day Spotlight
                        selectedDay?.let { ring ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                DualStreakRing(
                                    habitProgress = ring.habitProgress,
                                    hydrationProgress = ring.hydrationProgress,
                                    ringSize = 96.dp,
                                    strokeWidth = 8.5.dp,
                                    isFuture = ring.dayInfo.isFuture,
                                    isPerfect = ring.isPerfectDay,
                                    centerContent = {
                                        Text(
                                            text = ring.dayInfo.jalaliDayNumber,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    },
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (ring.dayInfo.isToday) {
                                            "${ring.dayInfo.fullLabel} (امروز)"
                                        } else {
                                            ring.dayInfo.fullLabel
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    RingLegendRow(
                                        dotColor = MaterialTheme.colorScheme.secondary,
                                        text = "عادت‌ها: ${ring.completedHabitsCount.toPersian()} از ${ring.totalHabitsCount.toPersian()}",
                                    )
                                    RingLegendRow(
                                        dotColor = MaterialTheme.colorScheme.primary,
                                        text = "آبرسانی: ${ring.hydrationMl.toPersian()} از ${ring.hydrationGoalMl.toPersian()} م‌ل",
                                    )
                                }
                            }
                        }

                        // Selectable 7-day strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            data.weeklyRings.forEachIndexed { index, ring ->
                                val isSelected = index == selectedDayIndex
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(16.dp),
                                        )
                                        .clickable { selectedDayIndex = index }
                                        .padding(horizontal = 4.dp, vertical = 8.dp)
                                        .testTag("streak_day_$index"),
                                ) {
                                    DualStreakRing(
                                        habitProgress = ring.habitProgress,
                                        hydrationProgress = ring.hydrationProgress,
                                        ringSize = 36.dp,
                                        strokeWidth = 3.6.dp,
                                        isFuture = ring.dayInfo.isFuture,
                                        isPerfect = ring.isPerfectDay,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = ring.dayInfo.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }

                        // Legend Footer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            RingLegendRow(
                                dotColor = MaterialTheme.colorScheme.secondary,
                                text = stringResource(R.string.streaks_ring_legend_habits),
                            )
                            RingLegendRow(
                                dotColor = MaterialTheme.colorScheme.primary,
                                text = stringResource(R.string.streaks_ring_legend_hydration),
                            )
                        }
                    }
                }
            }

            // 7-Day Hydration Bar Chart
            item(key = "hydration_week_chart") {
                HydrationWeekChartCard(weeklyRings = data.weeklyRings)
            }

            // Per-Habit Weekly Consistency
            if (data.habitSummaries.isNotEmpty()) {
                item(key = "per_habit_header") {
                    Text(
                        text = stringResource(R.string.streaks_per_habit_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                items(data.habitSummaries, key = { it.habit.id }) { summary ->
                    HabitConsistencyCard(
                        summary = summary,
                        weekLabels = data.weeklyRings.map { it.dayInfo.shortLabel },
                    )
                }
            }
        }
    }
}

@Composable
private fun StreakKpiCard(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RingLegendRow(
    dotColor: Color,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HydrationWeekChartCard(
    weeklyRings: List<DayRingStatus>,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val goalReachedColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val goalLineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.streaks_hydration_week_title),
                style = MaterialTheme.typography.titleMedium,
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
            ) {
                val count = weeklyRings.size.coerceAtLeast(1)
                val maxGoal = weeklyRings.maxOfOrNull { it.hydrationGoalMl }?.coerceAtLeast(1000L) ?: 2000L
                val maxValue = maxOf(
                    maxGoal,
                    weeklyRings.maxOfOrNull { it.hydrationMl } ?: 0L,
                ).toFloat()

                val topPad = 12.dp.toPx()
                val chartHeight = size.height - topPad

                // Dashed goal line
                val goalY = topPad + chartHeight * (1f - (maxGoal.toFloat() / maxValue))
                drawLine(
                    color = goalLineColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                )

                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceAtMost(28.dp.toPx())

                weeklyRings.forEachIndexed { idx, ring ->
                    // Draw RTL visually: index 0 (Saturday) on right, index 6 (Friday) on left
                    val visualIndex = (count - 1) - idx
                    val left = visualIndex * slotWidth + (slotWidth - barWidth) / 2f

                    // Track bar
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, topPad),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )

                    if (!ring.dayInfo.isFuture && ring.hydrationMl > 0L) {
                        val h = (chartHeight * (ring.hydrationMl.toFloat() / maxValue)).coerceAtLeast(8.dp.toPx())
                        drawRoundRect(
                            color = if (ring.hydrationProgress >= 1f) goalReachedColor else barColor,
                            topLeft = Offset(left, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                weeklyRings.forEach { ring ->
                    Text(
                        text = ring.dayInfo.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ring.dayInfo.isToday) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitConsistencyCard(
    summary: HabitWeeklySummary,
    weekLabels: List<String>,
) {
    val accent = HabitColor.fromRaw(summary.habit.colorKey).color
    val icon = HabitIcon.fromRaw(summary.habit.iconKey)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = habitIconVector(icon),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = summary.habit.title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    text = "${summary.completedThisWeek.toPersian()} / ${summary.habit.targetDaysPerWeek.toPersian()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                summary.weekChecks.forEachIndexed { idx, done ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (done) accent else MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = weekLabels.getOrElse(idx) { "" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
