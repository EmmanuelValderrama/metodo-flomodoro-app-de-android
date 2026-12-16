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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.FlowCalculator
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
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer

@Composable
internal fun FlowTimerCircle(
    timerState: TimerUiState,
    stageSnapshot: FlowStageSnapshot,
    activeAnimation: TimerCircleAnimation,
    activeAccent: Color,
    isBreak: Boolean,
    mainTimeText: String,
    modifier: Modifier = Modifier,
) {
    val phase = timerState.phase
    val isActiveLoop = phase == TimerPhase.FLOWING || phase == TimerPhase.BREAK
    val intensity = when (phase) {
        TimerPhase.FLOWING, TimerPhase.BREAK -> 1.0f
        TimerPhase.IDLE -> 0.55f
        TimerPhase.PAUSED -> 0.35f
        TimerPhase.REFLECTION -> 0.4f
    }

    val ringProgress = when (phase) {
        TimerPhase.BREAK -> {
            val total = timerState.breakTotalSeconds.coerceAtLeast(1L).toFloat()
            (1f - timerState.breakRemainingSeconds.toFloat() / total).coerceIn(0f, 1f)
        }
        TimerPhase.FLOWING, TimerPhase.PAUSED -> stageSnapshot.stageProgress.coerceIn(0f, 1f)
        else -> 0f
    }

    val primaryColor = if (isBreak) NeonIce else BlueBellBright
    val secondaryColor = if (isBreak) BlueBellBright else NeonIce

    Box(
        modifier = modifier
            .size(252.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(InkSurface, InkBlack),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Looping canvas animation inside the time circle
        TimerCircleBackdropCanvas(
            animation = activeAnimation,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            tertiaryColor = BurgundyBright,
            intensity = intensity,
            durationMillis = if (isActiveLoop) 12_000 else 18_000,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle radial scrim behind the numbers for crisp readability over any animation
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to InkBlack.copy(alpha = 0.68f),
                        0.52f to InkBlack.copy(alpha = 0.42f),
                        1.0f to Color.Transparent,
                    ),
                ),
        )

        // Outer circular border + active stage/break arc
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val pad = stroke / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
            val topLeft = Offset(pad, pad)

            drawArc(
                color = InkBorder.copy(alpha = 0.85f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke),
            )
            if (ringProgress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(activeAccent, secondaryColor, activeAccent)),
                    startAngle = -90f,
                    sweepAngle = (360f * ringProgress).coerceAtLeast(6f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke + 1.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        // Centered timer text, status badge & earned break preview
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
        ) {
            Text(
                text = mainTimeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (mainTimeText.length > 5) 44.sp else 56.sp,
                ),
                color = activeAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("main_timer_display"),
            )

            Spacer(modifier = Modifier.height(8.dp))

            val statusLabel = when (phase) {
                TimerPhase.IDLE -> "Listo para fluir"
                TimerPhase.FLOWING -> "Enfocando"
                TimerPhase.PAUSED -> "Pausado"
                TimerPhase.BREAK -> if (timerState.breakCompletedNotice) "¡Descanso listo!" else "Descansando"
                TimerPhase.REFLECTION -> ""
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isBreak) NeonIceContainer.copy(alpha = 0.88f) else BlueBellContainer.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isBreak) Icons.Filled.Coffee else Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isBreak) NeonIce else BlueBellBright,
                    )
                }
            }

            if (!isBreak && timerState.elapsedFocusSeconds > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NeonIceContainer.copy(alpha = 0.85f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Coffee,
                            contentDescription = null,
                            tint = NeonIce,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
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

@Composable
internal fun TimerCircleBackdropCanvas(
    animation: TimerCircleAnimation,
    primaryColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color,
    intensity: Float,
    durationMillis: Int = 12_000,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "circle_loop_${animation.id}")
    val t by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "loop_phase",
    )
    val reusableWavePath = remember { Path() }

    Canvas(modifier = modifier) {
        when (animation) {
            TimerCircleAnimation.ORBITAL_ATOMS ->
                drawOrbitalAtoms(t, primaryColor, secondaryColor, tertiaryColor, intensity)
            TimerCircleAnimation.BREATHING_RIPPLES ->
                drawBreathingRipples(t, primaryColor, secondaryColor, intensity)
            TimerCircleAnimation.GALAXY_SWIRL ->
                drawGalaxySwirl(t, primaryColor, secondaryColor, tertiaryColor, intensity)
            TimerCircleAnimation.AURORA_WAVES ->
                drawAuroraWaves(t, primaryColor, secondaryColor, tertiaryColor, reusableWavePath, intensity)
            TimerCircleAnimation.SACRED_LOTUS ->
                drawSacredLotus(t, primaryColor, secondaryColor, intensity)
            TimerCircleAnimation.MATRIX_RAIN ->
                drawMatrixRain(t, primaryColor, secondaryColor, intensity)
            TimerCircleAnimation.FIREFLIES ->
                drawFireflies(t, primaryColor, secondaryColor, tertiaryColor, intensity)
            TimerCircleAnimation.STARLIGHT_SPARKS ->
                drawStarlightSparks(t, primaryColor, secondaryColor, intensity)
            TimerCircleAnimation.HARMONIC_RINGS ->
                drawHarmonicRings(t, primaryColor, secondaryColor, intensity)
            TimerCircleAnimation.COMET_CHRONO ->
                drawCometChrono(t, primaryColor, secondaryColor, tertiaryColor, intensity)
        }
    }
}

@Composable
internal fun TimerAnimationSelectorBar(
    activeAnimation: TimerCircleAnimation,
    isAutoMode: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenGallery: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconButton(
            onClick = onPrevious,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("timer_anim_prev"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Animación anterior",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = InkSurface,
            border = BorderStroke(1.dp, InkBorder),
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenGallery)
                .testTag("timer_anim_picker"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = NeonIce,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isAutoMode) "${activeAnimation.title} · Auto" else activeAnimation.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        IconButton(
            onClick = onNext,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("timer_anim_next"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Siguiente animación",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun TimerAnimationGallerySheet(
    selectedPreferenceId: String,
    resolvedAnimation: TimerCircleAnimation,
    onSelectAnimation: (String) -> Unit,
) {
    val isAuto = selectedPreferenceId.equals(TIMER_ANIMATION_AUTO, ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Animaciones del círculo (10)",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Elige el bucle visual mientras estudias, trabajas o descansas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))

        // Auto mode card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isAuto) BlueBellContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                width = if (isAuto) 1.5.dp else 1.dp,
                color = if (isAuto) BlueBell else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onSelectAnimation(TIMER_ANIMATION_AUTO) }
                .testTag("anim_option_AUTO"),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = NeonIce,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Automático según actividad",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isAuto) BlueBellBright else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Ahora: ${resolvedAnimation.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isAuto) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Seleccionado",
                        tint = NeonIce,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2-column grid of all 10 live looping previews
        val rows = TimerCircleAnimation.entries.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { anim ->
                        val isSelected = !isAuto && selectedPreferenceId.equals(anim.id, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) BlueBellContainer.copy(alpha = 0.75f) else InkSurface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) NeonIce else InkBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectAnimation(anim.id) }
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
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TimerCircleBackdropCanvas(
                                        animation = anim,
                                        primaryColor = BlueBellBright,
                                        secondaryColor = NeonIce,
                                        tertiaryColor = BurgundyBright,
                                        intensity = 0.95f,
                                        durationMillis = 10_000,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = anim.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) NeonIce else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = anim.moodTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
