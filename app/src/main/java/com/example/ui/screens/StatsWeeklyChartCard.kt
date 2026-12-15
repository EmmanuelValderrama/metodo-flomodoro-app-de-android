package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.DailySeriesPoint

@Composable
internal fun WeeklyFlowChartCard(dailySeries: List<DailySeriesPoint>) {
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

                drawLine(
                    color = highlightColor.copy(alpha = 0.35f),
                    start = Offset(0f, chartHeight * 0.5f),
                    end = Offset(size.width, chartHeight * 0.5f),
                    strokeWidth = 1.dp.toPx(),
                )

                dailySeries.forEachIndexed { index, point ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val left = centerX - barWidth / 2f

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

                    if (workHeight > 0f) {
                        drawRoundRect(
                            color = workColor,
                            topLeft = Offset(left, chartHeight - workHeight),
                            size = Size(barWidth, workHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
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
