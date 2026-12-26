package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Habit
import com.example.data.HabitCategory
import com.example.data.HabitColor
import com.example.data.HabitIcon
import com.example.util.PersianFormatters
import com.example.util.PersianFormatters.toPersian
import kotlin.math.PI
import kotlin.math.sin

fun habitIconVector(icon: HabitIcon): ImageVector = when (icon) {
    HabitIcon.WATER -> Icons.Rounded.WaterDrop
    HabitIcon.WALK -> Icons.Rounded.DirectionsWalk
    HabitIcon.BOOK -> Icons.Rounded.MenuBook
    HabitIcon.MEDITATE -> Icons.Rounded.SelfImprovement
    HabitIcon.RUN -> Icons.Rounded.FitnessCenter
    HabitIcon.SLEEP -> Icons.Rounded.Bedtime
    HabitIcon.LEAF -> Icons.Rounded.Spa
    HabitIcon.STAR -> Icons.Rounded.AutoAwesome
}

/**
 * Dual concentric progress ring:
 * - Outer ring: Habit completion (Secondary / Botanical)
 * - Inner ring: Hydration progress (Primary Turquoise)
 */
@Composable
fun DualStreakRing(
    habitProgress: Float,
    hydrationProgress: Float,
    modifier: Modifier = Modifier,
    ringSize: Dp = 44.dp,
    strokeWidth: Dp = 4.5.dp,
    isFuture: Boolean = false,
    isPerfect: Boolean = false,
    centerContent: (@Composable () -> Unit)? = null,
) {
    val animatedHabit by animateFloatAsState(
        targetValue = if (isFuture) 0f else habitProgress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "habitRing",
    )
    val animatedHydration by animateFloatAsState(
        targetValue = if (isFuture) 0f else hydrationProgress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "hydrationRing",
    )

    val outerColor = if (isPerfect) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
    val innerColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isFuture) 0.25f else 0.45f)

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val gapPx = strokePx * 1.45f

            // Outer ring (Habits)
            val outerInset = strokePx / 2f
            val outerArcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(outerInset, outerInset),
                size = outerArcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (animatedHabit > 0.01f) {
                drawArc(
                    color = outerColor,
                    startAngle = -90f,
                    sweepAngle = animatedHabit * 360f,
                    useCenter = false,
                    topLeft = Offset(outerInset, outerInset),
                    size = outerArcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Inner ring (Hydration)
            val innerInset = outerInset + gapPx
            val innerDiameter = (size.minDimension - innerInset * 2f).coerceAtLeast(4f)
            val innerArcSize = Size(innerDiameter, innerDiameter)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(innerInset, innerInset),
                size = innerArcSize,
                style = Stroke(width = strokePx * 0.85f, cap = StrokeCap.Round),
            )
            if (animatedHydration > 0.01f) {
                drawArc(
                    color = innerColor,
                    startAngle = -90f,
                    sweepAngle = animatedHydration * 360f,
                    useCenter = false,
                    topLeft = Offset(innerInset, innerInset),
                    size = innerArcSize,
                    style = Stroke(width = strokePx * 0.85f, cap = StrokeCap.Round),
                )
            }
        }

        if (centerContent != null) {
            centerContent()
        } else if (isPerfect) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.streaks_day_perfect),
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(ringSize * 0.34f),
            )
        }
    }
}

/**
 * Animated circular Persian fountain water vessel with dual sine waves.
 */
@Composable
fun WaterWaveVessel(
    currentMl: Long,
    goalMl: Long,
    modifier: Modifier = Modifier,
    vesselSize: Dp = 210.dp,
) {
    val fraction = (currentMl.toFloat() / goalMl.coerceAtLeast(500L).toFloat()).coerceIn(0f, 1f)
    val animatedLevel by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "waterLevel",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "waveTransition")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val surfaceLowest = MaterialTheme.colorScheme.surfaceContainerLowest
    val outlineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)

    Box(
        modifier = modifier.size(vesselSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            val circlePath = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = center.x - radius + 6.dp.toPx(),
                        top = center.y - radius + 6.dp.toPx(),
                        right = center.x + radius - 6.dp.toPx(),
                        bottom = center.y + radius - 6.dp.toPx(),
                    )
                )
            }

            // Soft backdrop inside vessel
            drawCircle(
                color = surfaceLowest,
                radius = radius - 6.dp.toPx(),
                center = center,
            )

            // Liquid waves clipped to inner circle
            clipPath(circlePath) {
                val baseWaterY = size.height * (1f - animatedLevel * 0.90f - 0.05f)
                val amplitude = (if (animatedLevel <= 0.01f || animatedLevel >= 0.99f) 3.dp else 8.dp).toPx()

                // Back wave
                val backWave = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(0f, baseWaterY)
                    var x = 0f
                    while (x <= size.width) {
                        val y = baseWaterY + sin((x / size.width) * 2.2f * PI + wavePhase + 1.4f).toFloat() * amplitude
                        lineTo(x, y)
                        x += 6f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(
                    path = backWave,
                    color = primaryContainer.copy(alpha = 0.72f),
                )

                // Front wave
                val frontWave = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(0f, baseWaterY)
                    var x = 0f
                    while (x <= size.width) {
                        val y = baseWaterY + sin((x / size.width) * 2.5f * PI - wavePhase).toFloat() * amplitude
                        lineTo(x, y)
                        x += 6f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(
                    path = frontWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.78f),
                            primaryColor,
                        ),
                        startY = baseWaterY,
                        endY = size.height,
                    ),
                )
            }

            // Outer ring border + subtle progress arc
            drawCircle(
                color = outlineColor,
                radius = radius - 3.dp.toPx(),
                center = center,
                style = Stroke(width = 4.dp.toPx()),
            )
            if (animatedLevel > 0.01f) {
                drawArc(
                    color = primaryColor,
                    startAngle = -90f,
                    sweepAngle = animatedLevel * 360f,
                    useCenter = false,
                    topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                    size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        // High-contrast translucent center pill so numbers stay legible at any water level
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = PersianFormatters.formatPercent(fraction),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${currentMl.toPersian()} / ${goalMl.toPersian()} م‌ل",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitEditorDialog(
    initialHabit: Habit?,
    onDismiss: () -> Unit,
    onSave: (title: String, category: HabitCategory, icon: HabitIcon, color: HabitColor, targetDays: Long) -> Unit,
) {
    var title by remember(initialHabit) { mutableStateOf(initialHabit?.title.orEmpty()) }
    var category by remember(initialHabit) {
        mutableStateOf(HabitCategory.fromRaw(initialHabit?.category.orEmpty()))
    }
    var icon by remember(initialHabit) {
        mutableStateOf(HabitIcon.fromRaw(initialHabit?.iconKey.orEmpty()))
    }
    var color by remember(initialHabit) {
        mutableStateOf(HabitColor.fromRaw(initialHabit?.colorKey.orEmpty()))
    }
    var targetDays by remember(initialHabit) {
        mutableLongStateOf(initialHabit?.targetDaysPerWeek ?: 7L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialHabit == null) R.string.habit_dialog_new_title
                    else R.string.habit_dialog_edit_title
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text(stringResource(R.string.habit_name_label)) },
                    placeholder = { Text(stringResource(R.string.habit_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_title_input"),
                )

                Text(
                    text = stringResource(R.string.habit_category_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HabitCategory.entries.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.persianLabel) },
                        )
                    }
                }

                Text(
                    text = "نماد عادت",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HabitIcon.entries.forEach { item ->
                        val selected = icon == item
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) color.color.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) color.color else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { icon = item },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = habitIconVector(item),
                                contentDescription = item.persianLabel,
                                tint = if (selected) color.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.habit_color_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HabitColor.entries.forEach { swatch ->
                        val selected = color == swatch
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { color = swatch },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color)
                                    .border(
                                        width = if (selected) 3.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = swatch.persianLabel,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.habit_target_days_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (targetDays > 1L) targetDays-- },
                            enabled = targetDays > 1L,
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "کاهش روز")
                        }
                        Text(
                            text = "${targetDays.toPersian()} روز",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                        IconButton(
                            onClick = { if (targetDays < 7L) targetDays++ },
                            enabled = targetDays < 7L,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "افزایش روز")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, category, icon, color, targetDays) },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_habit_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
