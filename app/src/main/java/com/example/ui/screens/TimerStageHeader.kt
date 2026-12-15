package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FlowCalculator
import com.example.domain.FlowStage
import com.example.domain.FlowStageSnapshot
import com.example.ui.TimerPhase
import com.example.ui.TimerUiState
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.BurgundyContainer
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkBorder
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer
import com.example.ui.theme.PaleSkyBright
import com.example.ui.theme.StageCardBottom
import com.example.ui.theme.StageCardMidGlow
import com.example.ui.theme.StageCardTopGlow

@Composable
internal fun FlowStagesHeaderCard(
    timerState: TimerUiState,
    stageSnapshot: FlowStageSnapshot,
    streakDays: Int,
    todaySeconds: Long,
    dailyGoalMinutes: Int,
    onOpenSettings: () -> Unit,
) {
    val isBreak = timerState.phase == TimerPhase.BREAK
    val isFlowing = timerState.phase == TimerPhase.FLOWING

    val infiniteTransition = rememberInfiniteTransition(label = "stage_glow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowPulse",
    )

    val cardBrush = Brush.verticalGradient(
        colors = listOf(
            StageCardTopGlow.copy(alpha = if (isFlowing) glowPulse else 0.92f),
            StageCardMidGlow,
            StageCardBottom,
        ),
    )

    Surface(
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isBreak) NeonIce else BlueBellBright),
                    )
                    Text(
                        text = if (isBreak) "Descanso" else stageSnapshot.currentStage.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = if (isBreak) {
                                "1:${timerState.breakRatioDivisor}"
                            } else {
                                "Etapa ${stageSnapshot.currentStage.stepNumber} de 4"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (streakDays > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BurgundyContainer,
                            border = BorderStroke(1.dp, BurgundyBright.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = "Racha",
                                    tint = BurgundyBright,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${streakDays}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("timer_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Ajustes y cuenta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowStage.entries.forEachIndexed { index, stage ->
                    val currentStep = stageSnapshot.currentStage.stepNumber
                    val isCompleted = stage.stepNumber < currentStep
                    val isCurrent = stage.stepNumber == currentStep

                    StageNode(
                        stage = stage,
                        isCompleted = isCompleted,
                        isCurrent = isCurrent,
                        progress = if (isCurrent) stageSnapshot.stageProgress else if (isCompleted) 1f else 0f,
                        percent = stageSnapshot.stagePercent,
                        modifier = Modifier.weight(1f),
                    )

                    if (index < FlowStage.entries.lastIndex) {
                        Box(
                            modifier = Modifier
                                .weight(0.55f)
                                .padding(bottom = 18.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isCompleted) BlueBell else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val barProgress = if (isBreak) {
                val total = timerState.breakTotalSeconds.coerceAtLeast(1L).toFloat()
                (1f - (timerState.breakRemainingSeconds.toFloat() / total)).coerceIn(0f, 1f)
            } else {
                stageSnapshot.timelineProgress
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp),
            ) {
                val trackHeight = 5.dp.toPx()
                val cy = size.height / 2f
                val trackTop = cy - trackHeight / 2f

                drawRoundRect(
                    color = InkSurfaceElevated,
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                )

                val fillW = (size.width * barProgress).coerceAtLeast(6.dp.toPx())
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(BlueBell, NeonIce),
                    ),
                    topLeft = Offset(0f, trackTop),
                    size = Size(fillW, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                )

                val dotX = (size.width * barProgress).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
                drawCircle(
                    color = PaleSkyBright,
                    radius = 5.dp.toPx(),
                    center = Offset(dotX, cy),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val labels = if (isBreak) {
                    listOf("Inicio", "25%", "50%", "Fin")
                } else {
                    listOf("0m", "10m", "20m", "40m")
                }
                labels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isBreak) {
                    Text(
                        text = "Hoy en flujo: ${FlowCalculator.formatDurationHuman(todaySeconds)} / ${dailyGoalMinutes}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (stageSnapshot.nextStage != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Siguiente etapa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BlueBellContainer,
                        border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = stageSnapshot.nextStage.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = BlueBellBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NeonIceContainer,
                        border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = FlowCalculator.formatTimer(stageSnapshot.secondsToNextStage),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = NeonIce,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = "★ Flujo Profundo activo · Hoy ${FlowCalculator.formatDurationHuman(todaySeconds)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonIce,
                    )
                }
            }
        }
    }
}

@Composable
private fun StageNode(
    stage: FlowStage,
    isCompleted: Boolean,
    isCurrent: Boolean,
    progress: Float,
    percent: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isCurrent) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 3.5.dp.toPx()
                    val pad = stroke / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)

                    drawCircle(
                        color = BlueBellContainer,
                        radius = arcSize.width / 2f,
                    )
                    drawArc(
                        color = InkBorder,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(BlueBellBright, NeonIce, BlueBellBright)),
                        startAngle = -90f,
                        sweepAngle = (360f * progress).coerceAtLeast(10f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PaleSkyBright,
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = if (isCompleted) BlueBell else InkSurfaceElevated,
                    border = if (isCompleted) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "${stage.title} completada",
                                tint = InkBlack,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = stage.stepNumber.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stage.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            color = if (isCurrent || isCompleted) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
