package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.FlowCalculator
import com.example.domain.FlowLoopAnimation
import com.example.domain.FlowStageSnapshot
import com.example.ui.TimerPhase
import com.example.ui.TimerUiState
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkBorder
import com.example.ui.theme.InkSurface
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer
import com.example.ui.theme.PaleSkyBright

@Composable
internal fun FocusTimerCircle(
    timerState: TimerUiState,
    stageSnapshot: FlowStageSnapshot,
    activeAnimation: FlowLoopAnimation,
    isAutoMode: Boolean,
    accentColor: Color,
    onOpenAnimationPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val phase = timerState.phase
    val isBreak = phase == TimerPhase.BREAK
    val isFlowing = phase == TimerPhase.FLOWING
    val isPaused = phase == TimerPhase.PAUSED

    val infiniteTransition = rememberInfiniteTransition(label = "focus_circle_loop")
    val loopPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isFlowing -> 9000
                    isBreak -> 10500
                    isPaused -> 22000
                    else -> 13000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "circle_loop_phase",
    )

    val intensity = when (phase) {
        TimerPhase.FLOWING, TimerPhase.BREAK -> 1.0f
        TimerPhase.PAUSED -> 0.40f
        TimerPhase.IDLE, TimerPhase.REFLECTION -> 0.62f
    }

    val palette = if (isBreak) {
        LoopPalette(
            primary = NeonIce,
            secondary = BlueBellBright,
            highlight = PaleSkyBright,
            tertiary = BurgundyBright,
        )
    } else {
        LoopPalette(
            primary = BlueBell,
            secondary = NeonIce,
            highlight = PaleSkyBright,
            tertiary = BurgundyBright,
        )
    }

    val ringProgress = when (phase) {
        TimerPhase.BREAK -> {
            val total = timerState.breakTotalSeconds.coerceAtLeast(1L).toFloat()
            (1f - timerState.breakRemainingSeconds.toFloat() / total).coerceIn(0f, 1f)
        }
        TimerPhase.FLOWING, TimerPhase.PAUSED -> stageSnapshot.stageProgress.coerceIn(0.03f, 1f)
        else -> 0f
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(268.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(InkSurfaceElevated, InkSurface, InkBlack),
                    ),
                )
                .testTag("focus_timer_circle"),
            contentAlignment = Alignment.Center,
        ) {
            // Looping theme animation inside the circle
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawFlowLoopAnimation(
                    animation = activeAnimation,
                    phase = loopPhase,
                    palette = palette,
                    intensity = intensity,
                )

                // Soft central scrim so timer digits stay ultra-readable over any animation
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            InkBlack.copy(alpha = 0.62f),
                            InkBlack.copy(alpha = 0.25f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.42f,
                    ),
                    radius = size.minDimension * 0.42f,
                    center = center,
                )

                // Outer perimeter track & progress arc
                val strokeW = 3.5.dp.toPx()
                val pad = strokeW / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                val topLeft = Offset(pad, pad)

                drawArc(
                    color = InkBorder.copy(alpha = 0.7f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW),
                )

                if (ringProgress > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(accentColor, NeonIce, accentColor),
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * ringProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 18.dp),
            ) {
                val mainTimeText = when (phase) {
                    TimerPhase.BREAK -> FlowCalculator.formatTimer(timerState.breakRemainingSeconds)
                    else -> FlowCalculator.formatTimer(timerState.elapsedFocusSeconds)
                }
                Text(
                    text = mainTimeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (mainTimeText.length > 5) 44.sp else 58.sp,
                    ),
                    color = accentColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("main_timer_display"),
                )

                Spacer(modifier = Modifier.height(6.dp))

                val statusLabel = when (phase) {
                    TimerPhase.IDLE -> "Listo para fluir"
                    TimerPhase.FLOWING -> "Enfocando"
                    TimerPhase.PAUSED -> "Pausado"
                    TimerPhase.BREAK -> if (timerState.breakCompletedNotice) "¡Descanso listo!" else "Descansando"
                    TimerPhase.REFLECTION -> ""
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isBreak) NeonIceContainer.copy(alpha = 0.9f) else BlueBellContainer.copy(alpha = 0.9f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isBreak) Icons.Filled.Coffee else Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isBreak) NeonIce else BlueBellBright,
                            )
                        }
                    }

                    if (!isBreak && timerState.elapsedFocusSeconds > 0L) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NeonIceContainer.copy(alpha = 0.9f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Coffee,
                                    contentDescription = null,
                                    tint = NeonIce,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = FlowCalculator.formatTimer(timerState.earnedBreakSeconds),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonIce,
                                    modifier = Modifier.testTag("earned_break_preview"),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Compact pill to switch between the 10 looping animations
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = InkSurface.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, InkBorder),
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenAnimationPicker)
                .testTag("animation_picker_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Elegir animación",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isAutoMode) "Fondo: Auto (${activeAnimation.title})" else "Fondo: ${activeAnimation.title}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun AnimationPickerSheet(
    selectedAnimationId: String,
    resolvedAnimation: FlowLoopAnimation,
    onSelectAnimation: (String) -> Unit,
    onClose: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "picker_previews")
    val previewPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "preview_phase",
    )
    val palette = LoopPalette(
        primary = BlueBell,
        secondary = NeonIce,
        highlight = PaleSkyBright,
        tertiary = BurgundyBright,
    )
    val isAutoSelected = selectedAnimationId.equals(FlowLoopAnimation.AUTO_ID, ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Animación del círculo (10 estilos)",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Elige el bucle visual que te acompaña mientras estudias, trabajas o descansas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Auto mode chip
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isAutoSelected) BlueBellContainer else InkSurfaceElevated,
            border = BorderStroke(if (isAutoSelected) 1.5.dp else 1.dp, if (isAutoSelected) BlueBell else InkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                    onSelectAnimation(FlowLoopAnimation.AUTO_ID)
                    onClose()
                }
                .testTag("anim_option_AUTO"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = NeonIce,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Automática según tu actividad",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Activa ahora: ${resolvedAnimation.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isAutoSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Seleccionado",
                        tint = NeonIce,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2-column grid of all 10 looping animations with live mini previews
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowLoopAnimation.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { anim ->
                        val selected = !isAutoSelected && selectedAnimationId.equals(anim.id, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) BlueBellContainer.copy(alpha = 0.85f) else InkSurfaceElevated,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) NeonIce else InkBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    onSelectAnimation(anim.id)
                                    onClose()
                                }
                                .testTag("anim_option_${anim.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(66.dp)
                                        .clip(CircleShape)
                                        .background(InkBlack),
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawFlowLoopAnimation(
                                            animation = anim,
                                            phase = previewPhase,
                                            palette = palette,
                                            intensity = 1f,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = anim.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) NeonIce else PaleSkyBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = anim.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onClose,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Listo")
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
