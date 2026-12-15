package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DailySeriesPoint
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowStatsSummary
import com.example.domain.StatsPeriod
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    statsSummary: FlowStatsSummary,
    selectedPeriod: StatsPeriod,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onNavigateToTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = stringResource(R.string.stats_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Period Selector Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatsPeriod.entries.forEach { period ->
                    val selected = period == selectedPeriod
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPeriod(period) }
                            .testTag("stats_period_${period.name}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (statsSummary.sessionCount == 0 && statsSummary.dailySeries.all { it.totalMinutes == 0 }) {
                EmptyStatsCard(onNavigateToTimer = onNavigateToTimer)
            } else {
                // Hero Metric Cards (2x2 Bento Grid)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        title = "Tiempo en flujo",
                        value = FlowCalculator.formatDurationHuman(statsSummary.totalFocusSeconds),
                        subtitle = "${statsSummary.sessionCount} sesiones",
                        icon = Icons.Filled.AccessTime,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        title = "Span real promedio",
                        value = FlowCalculator.formatDurationHuman(statsSummary.avgSessionFocusSeconds),
                        subtitle = "Máx: ${FlowCalculator.formatDurationHuman(statsSummary.longestSessionSeconds)}",
                        icon = Icons.Filled.Bolt,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        title = "Descanso tomado",
                        value = FlowCalculator.formatDurationHuman(statsSummary.totalBreakSeconds),
                        subtitle = "${statsSummary.totalDistractions} distracciones",
                        icon = Icons.Filled.Coffee,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        title = "Calidad y racha",
                        value = if (statsSummary.avgFocusQuality > 0f) {
                            "%.1f / 5".format(statsSummary.avgFocusQuality)
                        } else "—",
                        subtitle = "Racha: ${statsSummary.currentStreakDays} días",
                        icon = if (statsSummary.currentStreakDays > 0) Icons.Filled.LocalFireDepartment else Icons.Filled.Star,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Study vs Work Split Card
                StudyVsWorkCard(statsSummary = statsSummary)

                // Weekly Stacked Bar Chart (Canvas)
                WeeklyFlowChartCard(dailySeries = statsSummary.dailySeries)

                // Stage distribution (% Deep Flow)
                StageDistributionCard(statsSummary = statsSummary)

                // Break discipline & distraction rate
                BreakDisciplineAndDistractionsCard(statsSummary = statsSummary)

                // Fatigue curve (Quality vs Duration)
                FatigueCurveCard(statsSummary = statsSummary)

                // 28-day consistency & daily goal heatmap
                ConsistencyHeatmapCard(statsSummary = statsSummary)

                // Time-of-Day Attention Span Card
                TimeOfDayCard(statsSummary = statsSummary)

                // Top Tags Breakdown
                if (statsSummary.topTags.isNotEmpty()) {
                    TopTagsCard(statsSummary = statsSummary)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun EmptyStatsCard(onNavigateToTimer: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_flow_hero_1797283125581),
                contentDescription = "Espacio de estudio y trabajo tranquilo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.stats_empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.stats_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onNavigateToTimer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(48.dp).testTag("empty_stats_start_button"),
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Comenzar mi primer flujo")
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StudyVsWorkCard(statsSummary: FlowStatsSummary) {
    val total = statsSummary.totalFocusSeconds.coerceAtLeast(1L).toFloat()
    val studyFrac = (statsSummary.studyFocusSeconds / total).coerceIn(0f, 1f)
    val studyPct = (studyFrac * 100f).roundToInt()
    val workPct = if (statsSummary.totalFocusSeconds > 0L) 100 - studyPct else 0

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Estudio vs. Trabajo",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Split bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (statsSummary.studyFocusSeconds > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(statsSummary.studyFocusSeconds.toFloat())
                            .height(14.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                if (statsSummary.workFocusSeconds > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(statsSummary.workFocusSeconds.toFloat())
                            .height(14.dp)
                            .background(MaterialTheme.colorScheme.secondary),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategorySplitStat(
                    icon = Icons.Filled.School,
                    label = "Estudio ($studyPct%)",
                    duration = FlowCalculator.formatDurationHuman(statsSummary.studyFocusSeconds),
                    sessions = "${statsSummary.studySessionCount} bloques",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                CategorySplitStat(
                    icon = Icons.Filled.Work,
                    label = "Trabajo ($workPct%)",
                    duration = FlowCalculator.formatDurationHuman(statsSummary.workFocusSeconds),
                    sessions = "${statsSummary.workSessionCount} bloques",
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CategorySplitStat(
    icon: ImageVector,
    label: String,
    duration: String,
    sessions: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = color.copy(alpha = 0.14f),
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = duration, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(text = sessions, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeeklyFlowChartCard(dailySeries: List<DailySeriesPoint>) {
    var selectedIdx by remember(dailySeries) {
        mutableIntStateOf((dailySeries.size - 1).coerceAtLeast(0))
    }
    val maxMinutes = (dailySeries.maxOfOrNull { it.totalMinutes } ?: 0).coerceAtLeast(30)
    val studyColor = MaterialTheme.colorScheme.primary
    val workColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.outline

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Actividad últimos 7 días",
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = studyColor, label = "Estudio")
                    LegendDot(color = workColor, label = "Trabajo")
                }
            }

            if (dailySeries.isNotEmpty() && selectedIdx in dailySeries.indices) {
                val active = dailySeries[selectedIdx]
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${active.dayLabel}: ${active.totalMinutes}m (${active.studyMinutes}m estudio · ${active.workMinutes}m trabajo)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .pointerInput(dailySeries) {
                        detectTapGestures { offset ->
                            if (dailySeries.isNotEmpty()) {
                                val slotWidth = size.width / dailySeries.size.toFloat()
                                val tapped = (offset.x / slotWidth).toInt().coerceIn(0, dailySeries.lastIndex)
                                selectedIdx = tapped
                            }
                        }
                    },
            ) {
                if (dailySeries.isEmpty()) return@Canvas
                val count = dailySeries.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * 0.44f).coerceIn(14.dp.toPx(), 34.dp.toPx())
                val chartHeight = size.height

                // Horizontal reference line at 50%
                drawLine(
                    color = highlightColor.copy(alpha = 0.35f),
                    start = Offset(0f, chartHeight * 0.5f),
                    end = Offset(size.width, chartHeight * 0.5f),
                    strokeWidth = 1.dp.toPx(),
                )

                dailySeries.forEachIndexed { index, point ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val left = centerX - barWidth / 2f

                    // Background capsule
                    drawRoundRect(
                        color = trackColor.copy(alpha = if (index == selectedIdx) 0.9f else 0.5f),
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )

                    val totalHeight = (point.totalMinutes.toFloat() / maxMinutes.toFloat()) * chartHeight
                    val studyHeight = if (point.totalMinutes > 0) {
                        totalHeight * (point.studyMinutes.toFloat() / point.totalMinutes.toFloat())
                    } else 0f
                    val workHeight = (totalHeight - studyHeight).coerceAtLeast(0f)

                    // Work segment (bottom)
                    if (workHeight > 0f) {
                        drawRoundRect(
                            color = workColor,
                            topLeft = Offset(left, chartHeight - workHeight),
                            size = Size(barWidth, workHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                    // Study segment (stacked above work)
                    if (studyHeight > 0f) {
                        drawRoundRect(
                            color = studyColor,
                            topLeft = Offset(left, chartHeight - workHeight - studyHeight),
                            size = Size(barWidth, studyHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                dailySeries.forEachIndexed { index, point ->
                    Text(
                        text = point.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (index == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (index == selectedIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimeOfDayCard(statsSummary: FlowStatsSummary) {
    val maxSlotAvg = (statsSummary.timeOfDayInsights.maxOfOrNull { it.avgFocusMinutes } ?: 0).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Tu mejor franja de concentración",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Duración promedio de flujo por horario",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                statsSummary.timeOfDayInsights.forEach { slot ->
                    val progress = (slot.avgFocusMinutes.toFloat() / maxSlotAvg.toFloat()).coerceIn(0f, 1f)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${slot.slotName} (${slot.hoursRange})",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = if (slot.sessionCount > 0) {
                                    "Prom. ${slot.avgFocusMinutes}m · ${slot.sessionCount} ses."
                                } else {
                                    "Sin datos"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopTagsCard(statsSummary: FlowStatsSummary) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Etiquetas principales",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                statsSummary.topTags.forEach { item ->
                    val tagColor = if (item.category == FlowCategory.STUDY) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(tagColor),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${item.tag} · ${item.category.label}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "${item.sessionCount} sesiones · promedio ${item.avgFocusMinutes}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = "${item.totalMinutes}m",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tagColor,
                        )
                    }
                }
            }
        }
    }
}
