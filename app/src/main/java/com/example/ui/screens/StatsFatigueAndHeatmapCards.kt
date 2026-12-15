package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.FlowStatsSummary
import com.example.domain.HeatmapDayPoint
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer
import com.example.ui.theme.PaleSkyBright
import com.example.ui.theme.PaleSkyMuted

@Composable
fun FatigueCurveCard(statsSummary: FlowStatsSummary) {
    if (statsSummary.sessionCount == 0) return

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.TrendingUp,
                        contentDescription = null,
                        tint = BlueBellBright,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Curva de fatiga",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                statsSummary.optimalDurationLabel?.let { sweetSpot ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BlueBellContainer,
                        border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "Óptimo: $sweetSpot",
                            style = MaterialTheme.typography.labelSmall,
                            color = BlueBellBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Calidad promedio de enfoque según la duración del bloque",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                statsSummary.fatigueBuckets.forEach { bucket ->
                    val progress = (bucket.avgQuality / 5f).coerceIn(0f, 1f)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = bucket.label,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = if (bucket.sessionCount > 0) {
                                    "★ %.1f / 5 · ${bucket.sessionCount} ses.".format(bucket.avgQuality)
                                } else {
                                    "Sin bloques"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (bucket.sessionCount > 0) BlueBellBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (bucket.avgQuality >= 4f) NeonIce else BlueBell,
                            trackColor = InkSurfaceElevated,
                        )
                    }
                }
            }

            statsSummary.fatigueDropoffHint?.let { hint ->
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonIce,
                )
            }
        }
    }
}

@Composable
fun ConsistencyHeatmapCard(statsSummary: FlowStatsSummary) {
    if (statsSummary.heatmapDays.isEmpty()) return

    var selectedIdx by remember(statsSummary.heatmapDays) {
        mutableIntStateOf((statsSummary.heatmapDays.size - 1).coerceAtLeast(0))
    }
    val selectedDay = statsSummary.heatmapDays.getOrNull(selectedIdx)
    val goal = statsSummary.dailyGoalMinutes.coerceAtLeast(1)

    // Pad leading slots to align the 30-day calendar cleanly to Mon..Sun columns
    val leadingBlanks = statsSummary.heatmapDays.first().dayOfWeekMon0
    val cells: List<Pair<Int, HeatmapDayPoint>?> = remember(statsSummary.heatmapDays) {
        buildList {
            repeat(leadingBlanks) { add(null) }
            statsSummary.heatmapDays.forEachIndexed { index, point -> add(index to point) }
            while (size % 7 != 0) { add(null) }
        }
    }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = NeonIce,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Calendario mensual (30d)",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonIceContainer,
                    border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = "${statsSummary.goalCompletionPercentLast30}% meta",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonIce,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${statsSummary.activeDaysLast30}/30 días activos · ${statsSummary.goalMetDaysLast30} cumplieron meta (${goal}m) · Racha máx: ${statsSummary.longestStreakDays}d",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (selectedDay != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${selectedDay.dateLabel}: ${selectedDay.focusMinutes}m enfocados" +
                        if (selectedDay.goalMet) " · ¡Meta cumplida!" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedDay.goalMet) NeonIce else BlueBellBright,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("L", "M", "X", "J", "V", "S", "D").forEach { dow ->
                    Text(
                        text = dow,
                        style = MaterialTheme.typography.labelSmall,
                        color = PaleSkyMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val rows = cells.chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        week.forEach { entry ->
                            if (entry == null) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val (dayIdx, day) = entry
                                val isSelected = dayIdx == selectedIdx
                                val ratio = day.focusMinutes.toFloat() / goal.toFloat()
                                val cellColor = when {
                                    day.focusMinutes == 0 -> InkSurfaceElevated
                                    day.goalMet -> NeonIce
                                    ratio >= 0.5f -> BlueBell
                                    else -> BlueBellContainer
                                }
                                val dayTextColor = when {
                                    day.goalMet -> InkBlack
                                    ratio >= 0.5f -> InkBlack
                                    day.focusMinutes > 0 -> PaleSkyBright
                                    else -> PaleSkyMuted
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(cellColor)
                                        .clickable { selectedIdx = dayIdx }
                                        .semantics {
                                            contentDescription = "${day.dateLabel}, ${day.focusMinutes} minutos"
                                        },
                                ) {
                                    Text(
                                        text = day.dayNumber.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (day.goalMet) FontWeight.Bold else FontWeight.Normal,
                                        color = dayTextColor,
                                    )
                                    if (isSelected) {
                                        Surface(
                                            color = Color.Transparent,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground),
                                            modifier = Modifier.matchParentSize(),
                                        ) {}
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Menos", style = MaterialTheme.typography.labelSmall, color = PaleSkyMuted)
                Spacer(modifier = Modifier.width(6.dp))
                listOf(InkSurfaceElevated, BlueBellContainer, BlueBell, NeonIce).forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text("Meta", style = MaterialTheme.typography.labelSmall, color = PaleSkyMuted)
            }
        }
    }
}
