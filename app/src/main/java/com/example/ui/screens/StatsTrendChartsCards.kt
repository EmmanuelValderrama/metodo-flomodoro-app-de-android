package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.FlowStage
import com.example.domain.FlowStatsSummary
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkBorder
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.PaleSkyMuted

@Composable
internal fun QualityTrendChartCard(statsSummary: FlowStatsSummary) {
    val points = statsSummary.sessionTrend
    if (points.size < 2) return

    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val active = points.getOrNull(selectedIdx.coerceIn(0, points.lastIndex))

    val firstHalfAvg = points.take(points.size / 2).map { it.focusQuality }.average()
    val secondHalfAvg = points.drop(points.size / 2).map { it.focusQuality }.average()
    val trendLabel = when {
        secondHalfAvg - firstHalfAvg >= 0.35 -> "Subiendo"
        firstHalfAvg - secondHalfAvg >= 0.35 -> "En descenso"
        else -> "Estable"
    }
    val trendColor = when {
        secondHalfAvg - firstHalfAvg >= 0.35 -> NeonIce
        firstHalfAvg - secondHalfAvg >= 0.35 -> BurgundyBright
        else -> BlueBellBright
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quality_trend_chart_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.ShowChart,
                        contentDescription = null,
                        tint = NeonIce,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tendencia de calidad",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BlueBellContainer,
                    border = BorderStroke(1.dp, trendColor.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = trendLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = trendColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = "Últimos ${points.size} bloques · Toca un punto para ver el lugar y etapa",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (active != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${active.taskTitle} (${active.location}) · ${active.focusMinutes}m · ★ ${active.focusQuality}/5 · ${active.stage.title}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonIce,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val usableW = (size.width - 24.dp.toPx()).coerceAtLeast(1f)
                            val xStep = usableW / (points.size - 1).coerceAtLeast(1)
                            val tapped = ((offset.x - 12.dp.toPx() + xStep / 2f) / xStep)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            selectedIdx = tapped
                        }
                    },
            ) {
                val padX = 12.dp.toPx()
                val padY = 12.dp.toPx()
                val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                val chartH = (size.height - padY * 2f).coerceAtLeast(1f)

                // Horizontal reference grid lines for ratings 1, 3, 5
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = padY + chartH * frac
                    drawLine(
                        color = InkBorder.copy(alpha = 0.55f),
                        start = Offset(padX, y),
                        end = Offset(size.width - padX, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val coords = points.mapIndexed { idx, pt ->
                    val x = padX + (idx.toFloat() / (points.size - 1).coerceAtLeast(1)) * chartW
                    val normY = ((pt.focusQuality - 1f) / 4f).coerceIn(0f, 1f)
                    val y = padY + chartH * (1f - normY)
                    Offset(x, y)
                }

                val areaPath = Path().apply {
                    moveTo(coords.first().x, padY + chartH)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, padY + chartH)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(NeonIce.copy(alpha = 0.28f), Color.Transparent),
                        startY = padY,
                        endY = padY + chartH,
                    ),
                )

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(listOf(BlueBell, NeonIce)),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                coords.forEachIndexed { idx, pt ->
                    val stageColor = when (points[idx].stage) {
                        FlowStage.STRUGGLE -> BurgundyBright
                        FlowStage.WARM_UP -> BlueBellBright
                        FlowStage.FLOW -> BlueBell
                        FlowStage.DEEP_FLOW -> NeonIce
                    }
                    val selected = idx == selectedIdx
                    if (selected) {
                        drawCircle(
                            color = stageColor.copy(alpha = 0.28f),
                            radius = 10.dp.toPx(),
                            center = pt,
                        )
                    }
                    drawCircle(
                        color = InkBlack,
                        radius = if (selected) 6.dp.toPx() else 4.5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = stageColor,
                        radius = if (selected) 4.5.dp.toPx() else 3.dp.toPx(),
                        center = pt,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("1★", style = MaterialTheme.typography.labelSmall, color = PaleSkyMuted)
                Text("Bloque más reciente →", style = MaterialTheme.typography.labelSmall, color = PaleSkyMuted)
                Text("5★", style = MaterialTheme.typography.labelSmall, color = NeonIce)
            }
        }
    }
}

@Composable
internal fun HourlyFocusQualityChartCard(statsSummary: FlowStatsSummary) {
    val buckets = statsSummary.hourlyRhythm
    if (buckets.isEmpty() || buckets.all { it.sessionCount == 0 }) return

    var selectedIdx by remember(buckets) {
        mutableIntStateOf(buckets.indices.maxByOrNull { buckets[it].totalMinutes } ?: 0)
    }
    val active = buckets.getOrNull(selectedIdx)
    val maxMinutes = (buckets.maxOfOrNull { it.totalMinutes } ?: 1).coerceAtLeast(30)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hourly_rhythm_chart_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = BlueBellBright,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Ritmo por bloques horarios",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            Text(
                text = "Minutos enfocados (barras) y calidad ★ (línea) según la hora",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (active != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (active.sessionCount > 0) {
                        "${active.label} (${active.rangeLabel}): ${active.totalMinutes}m · ★ ${"%.1f".format(active.avgQuality)} · ${active.sessionCount} ses."
                    } else {
                        "${active.label} (${active.rangeLabel}): Sin sesiones"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = BlueBellBright,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .pointerInput(buckets) {
                        detectTapGestures { offset ->
                            val slotW = size.width / buckets.size.toFloat()
                            selectedIdx = (offset.x / slotW).toInt().coerceIn(0, buckets.lastIndex)
                        }
                    },
            ) {
                val slotW = size.width / buckets.size.toFloat()
                val barW = (slotW * 0.44f).coerceIn(14.dp.toPx(), 32.dp.toPx())
                val chartH = size.height - 10.dp.toPx()

                buckets.forEachIndexed { idx, bucket ->
                    val centerX = slotW * idx + slotW / 2f
                    val left = centerX - barW / 2f
                    drawRoundRect(
                        color = InkSurfaceElevated.copy(alpha = if (idx == selectedIdx) 0.95f else 0.5f),
                        topLeft = Offset(left, 6.dp.toPx()),
                        size = Size(barW, chartH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                    val barH = (bucket.totalMinutes.toFloat() / maxMinutes.toFloat()) * chartH
                    if (barH > 0f) {
                        drawRoundRect(
                            color = if (idx == selectedIdx) BlueBellBright else BlueBell.copy(alpha = 0.78f),
                            topLeft = Offset(left, 6.dp.toPx() + chartH - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                }

                // Overlay quality spline across populated buckets
                val linePts = buckets.mapIndexedNotNull { idx, bucket ->
                    if (bucket.sessionCount == 0) null
                    else {
                        val x = slotW * idx + slotW / 2f
                        val normQ = ((bucket.avgQuality - 1f) / 4f).coerceIn(0f, 1f)
                        val y = 6.dp.toPx() + chartH * (1f - normQ)
                        Offset(x, y)
                    }
                }
                if (linePts.size >= 2) {
                    val path = Path().apply {
                        moveTo(linePts.first().x, linePts.first().y)
                        for (i in 1 until linePts.size) {
                            lineTo(linePts[i].x, linePts[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = NeonIce,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                linePts.forEach { pt ->
                    drawCircle(color = InkBlack, radius = 4.5.dp.toPx(), center = pt)
                    drawCircle(color = NeonIce, radius = 3.dp.toPx(), center = pt)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                buckets.forEachIndexed { idx, bucket ->
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == selectedIdx) NeonIce else PaleSkyMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
