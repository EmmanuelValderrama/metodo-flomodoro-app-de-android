package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FlowCalculator
import com.example.domain.FlowStage
import com.example.domain.FlowStatsSummary
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.BurgundyContainer
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer
import com.example.ui.theme.PaleSkyMuted

@Composable
fun StageDistributionCard(statsSummary: FlowStatsSummary) {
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
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = BlueBellBright,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Distribución por etapas",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BlueBellContainer,
                    border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "${statsSummary.flow20PlusRatePercent}% Flujo (20m+)",
                        style = MaterialTheme.typography.labelMedium,
                        color = BlueBellBright,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Flujo (20m+) y Profundo (40m+) frente a bloques cortos en Arranque",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StageSummaryPill(
                    label = "Arranque",
                    value = "${statsSummary.struggleRatePercent}%",
                    color = BurgundyBright,
                    container = BurgundyContainer.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f),
                )
                StageSummaryPill(
                    label = "Flujo 20m+",
                    value = "${statsSummary.flow20PlusRatePercent}%",
                    color = BlueBellBright,
                    container = BlueBellContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
                StageSummaryPill(
                    label = "Profundo 40m+",
                    value = "${statsSummary.deepFlowRatePercent}%",
                    color = NeonIce,
                    container = NeonIceContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(InkSurfaceElevated),
            ) {
                statsSummary.stageDistribution.forEach { item ->
                    if (item.sessionCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(item.sessionCount.toFloat())
                                .height(12.dp)
                                .background(stageColor(item.stage)),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                statsSummary.stageDistribution.forEach { item ->
                    val color = stageColor(item.stage)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${item.stage.title} (${stageRangeLabel(item.stage)})",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Text(
                            text = "${item.sessionCount} · ${item.percent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = color,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StageSummaryPill(
    label: String,
    value: String,
    color: Color,
    container: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BreakDisciplineAndDistractionsCard(statsSummary: FlowStatsSummary) {
    if (statsSummary.sessionCount == 0) return

    val adherenceFrac = (statsSummary.breakAdherencePercent / 100f).coerceIn(0f, 1f)
    val distractionRateText = "%.1f / h".format(statsSummary.distractionsPerHour)
    val breakVerdict = when {
        statsSummary.totalEarnedBreakSeconds == 0L -> "Sin descansos calculados"
        statsSummary.breakAdherencePercent in 85..120 -> "Equilibrio óptimo según tu fórmula"
        statsSummary.breakAdherencePercent < 85 -> "Estás descansando menos de lo que ganaste"
        else -> "Tomaste un poco más de descanso del calculado"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Disciplina y distracciones",
                    style = MaterialTheme.typography.titleLarge,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonIceContainer,
                    border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = "Ratio 1:${statsSummary.breakRatioDivisor}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonIce,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NeonIceContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Coffee,
                                contentDescription = null,
                                tint = NeonIce,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Descanso real vs. ganado",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Text(
                            text = "${statsSummary.breakAdherencePercent}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NeonIce,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { adherenceFrac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = NeonIce,
                        trackColor = InkSurfaceElevated,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tomado: ${FlowCalculator.formatDurationHuman(statsSummary.totalBreakSeconds)} de ${FlowCalculator.formatDurationHuman(statsSummary.totalEarnedBreakSeconds)} · ${statsSummary.skippedBreakSessions} bloques sin pausa",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = breakVerdict,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonIce,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BurgundyContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, BurgundyBright.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = null,
                                tint = BurgundyBright,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Distracciones/h",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = distractionRateText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${statsSummary.totalDistractions} anotadas en total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BlueBellContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Bloques limpios",
                            style = MaterialTheme.typography.labelMedium,
                            color = BlueBellBright,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${statsSummary.cleanSessionsPercent}%",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Con 0 interrupciones",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (statsSummary.topDistractionTag != null || statsSummary.topDistractionTimeSlot != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = InkSurfaceElevated.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        statsSummary.topDistractionTag?.let { tagInfo ->
                            Text(
                                text = "• Más distracciones en: $tagInfo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        statsSummary.topDistractionTimeSlot?.let { slotInfo ->
                            Text(
                                text = "• Horario con más interrupciones: $slotInfo",
                                style = MaterialTheme.typography.labelMedium,
                                color = BurgundyBright,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun stageColor(stage: FlowStage): Color = when (stage) {
    FlowStage.STRUGGLE -> BurgundyBright
    FlowStage.WARM_UP -> PaleSkyMuted
    FlowStage.FLOW -> BlueBell
    FlowStage.DEEP_FLOW -> NeonIce
}

private fun stageRangeLabel(stage: FlowStage): String = when (stage) {
    FlowStage.STRUGGLE -> "0–10m"
    FlowStage.WARM_UP -> "10–20m"
    FlowStage.FLOW -> "20–40m"
    FlowStage.DEEP_FLOW -> "40m+"
}
