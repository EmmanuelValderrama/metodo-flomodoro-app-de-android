package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FlowStatsSummary
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.InkBorder
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer
import com.example.ui.theme.PaleSky
import com.example.ui.theme.PaleSkyBright
import com.example.ui.theme.PaleSkyMuted
import kotlin.math.atan2

private enum class LocationChartMetric(val label: String) {
    SCORE("Índice"),
    QUALITY("Calidad ★"),
    AVG_MINUTES("Duración"),
    TOTAL_MINUTES("Total"),
}

@Composable
internal fun LocationPerformanceChartCard(statsSummary: FlowStatsSummary) {
    val locations = statsSummary.locationInsights
    var selectedMetric by remember { mutableStateOf(LocationChartMetric.SCORE) }
    var selectedIdx by remember(locations) { mutableIntStateOf(0) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("location_performance_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = NeonIce,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Rendimiento por lugar",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }

            if (locations.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Al terminar un bloque elige dónde te concentraste para comparar en qué espacio rindes mejor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Surface
            }

            statsSummary.bestLocationLabel?.let { best ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeonIceContainer,
                    border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = NeonIce,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mejor lugar: $best",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonIce,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LocationChartMetric.entries.forEach { metric ->
                    val active = metric == selectedMetric
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) BlueBellContainer else InkSurfaceElevated,
                        border = BorderStroke(1.dp, if (active) BlueBell else InkBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedMetric = metric },
                    ) {
                        Text(
                            text = metric.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) BlueBellBright else PaleSkyMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val maxMetricValue = remember(locations, selectedMetric) {
                when (selectedMetric) {
                    LocationChartMetric.SCORE -> 100f
                    LocationChartMetric.QUALITY -> 5f
                    LocationChartMetric.AVG_MINUTES -> (locations.maxOfOrNull { it.avgFocusMinutes } ?: 1).coerceAtLeast(10).toFloat()
                    LocationChartMetric.TOTAL_MINUTES -> (locations.maxOfOrNull { it.totalMinutes } ?: 1).coerceAtLeast(10).toFloat()
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                locations.forEachIndexed { idx, item ->
                    val isSelected = idx == selectedIdx
                    val rawVal = when (selectedMetric) {
                        LocationChartMetric.SCORE -> item.productivityScore.toFloat()
                        LocationChartMetric.QUALITY -> item.avgQuality
                        LocationChartMetric.AVG_MINUTES -> item.avgFocusMinutes.toFloat()
                        LocationChartMetric.TOTAL_MINUTES -> item.totalMinutes.toFloat()
                    }
                    val fraction = (rawVal / maxMetricValue).coerceIn(0.05f, 1f)
                    val valueLabel = when (selectedMetric) {
                        LocationChartMetric.SCORE -> "${item.productivityScore} pts"
                        LocationChartMetric.QUALITY -> "★ ${"%.1f".format(item.avgQuality)}"
                        LocationChartMetric.AVG_MINUTES -> "${item.avgFocusMinutes}m/blq"
                        LocationChartMetric.TOTAL_MINUTES -> "${item.totalMinutes}m"
                    }
                    val barStartColor = if (idx == 0) NeonIce else BlueBell
                    val barEndColor = if (idx == 0) BlueBell else PaleSky

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) InkSurfaceElevated else Color.Transparent)
                            .clickable { selectedIdx = idx }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = locationIcon(item.location),
                                    contentDescription = null,
                                    tint = if (idx == 0) NeonIce else BlueBellBright,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = item.location,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "$valueLabel · ${item.sessionCount} ses.",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (idx == 0) NeonIce else BlueBellBright,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                        ) {
                            drawRoundRect(
                                color = InkBorder.copy(alpha = 0.65f),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(barStartColor, barEndColor)),
                                size = Size(size.width * fraction, size.height),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                            )
                        }

                        if (isSelected) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Prom. ${item.avgFocusMinutes}m · ★ ${"%.1f".format(item.avgQuality)} · ${item.flow20PlusPercent}% Flujo 20m+ · ${"%.1f".format(item.distractionsPerHour)} dist/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = PaleSkyBright,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CategoryAndLocationDonutCard(statsSummary: FlowStatsSummary) {
    val hasLocations = statsSummary.locationShareSlices.isNotEmpty()
    var showByLocation by remember(hasLocations) { mutableStateOf(hasLocations) }
    val slices = if (showByLocation && hasLocations) {
        statsSummary.locationShareSlices
    } else {
        statsSummary.tagShareSlices
    }
    if (slices.isEmpty()) return

    var selectedSliceIdx by remember(slices) { mutableIntStateOf(0) }
    val palette = listOf(NeonIce, BlueBell, PaleSky, BurgundyBright, BlueBellBright, PaleSkyMuted)
    val totalMinutes = slices.sumOf { it.totalMinutes }.coerceAtLeast(1)
    val activeSlice = slices.getOrNull(selectedSliceIdx.coerceIn(0, slices.lastIndex))

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("distribution_donut_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.PieChart,
                        contentDescription = null,
                        tint = BlueBellBright,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reparto del enfoque",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                if (hasLocations) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(true to "Lugar", false to "Etiqueta").forEach { (isLocMode, label) ->
                            val selected = showByLocation == isLocMode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) NeonIceContainer else InkSurfaceElevated,
                                border = BorderStroke(1.dp, if (selected) NeonIce else InkBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        showByLocation = isLocMode
                                        selectedSliceIdx = 0
                                    },
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NeonIce else PaleSkyMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(144.dp),
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(140.dp)
                            .pointerInput(slices) {
                                detectTapGestures { offset ->
                                    val dx = offset.x - size.width / 2f
                                    val dy = offset.y - size.height / 2f
                                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                    if (angle < 0f) angle += 360f
                                    var acc = 0f
                                    slices.forEachIndexed { idx, slice ->
                                        val sweep = (slice.totalMinutes.toFloat() / totalMinutes.toFloat()) * 360f
                                        if (angle in acc..(acc + sweep)) {
                                            selectedSliceIdx = idx
                                            return@detectTapGestures
                                        }
                                        acc += sweep
                                    }
                                }
                            },
                    ) {
                        val strokePx = 18.dp.toPx()
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                        var startAngle = -90f
                        slices.forEachIndexed { idx, slice ->
                            val sweep = ((slice.totalMinutes.toFloat() / totalMinutes.toFloat()) * 360f).coerceAtLeast(4f)
                            val gap = if (slices.size > 1) 4f else 0f
                            val isSelected = idx == selectedSliceIdx
                            drawArc(
                                color = palette[idx % palette.size].copy(alpha = if (isSelected) 1f else 0.72f),
                                startAngle = startAngle,
                                sweepAngle = (sweep - gap).coerceAtLeast(2f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(
                                    width = if (isSelected) strokePx + 3.dp.toPx() else strokePx,
                                    cap = StrokeCap.Butt,
                                ),
                            )
                            startAngle += sweep
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${activeSlice?.percent ?: 0}%",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette[selectedSliceIdx % palette.size],
                        )
                        Text(
                            text = activeSlice?.label ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = PaleSkyBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    slices.forEachIndexed { idx, slice ->
                        val color = palette[idx % palette.size]
                        val selected = idx == selectedSliceIdx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) InkSurfaceElevated else Color.Transparent)
                                .clickable { selectedSliceIdx = idx }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = slice.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${slice.totalMinutes}m (${slice.percent}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) color else PaleSkyMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}
