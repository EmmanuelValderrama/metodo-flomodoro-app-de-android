package com.example.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.domain.FlowLoopAnimation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val TWO_PI = (2.0 * PI).toFloat()

internal data class LoopPalette(
    val primary: Color,
    val secondary: Color,
    val highlight: Color,
    val tertiary: Color,
)

internal fun DrawScope.drawFlowLoopAnimation(
    animation: FlowLoopAnimation,
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    when (animation) {
        FlowLoopAnimation.ORBITAL -> drawOrbital(phase, palette, intensity)
        FlowLoopAnimation.BREATHING_AURORA -> drawBreathingAurora(phase, palette, intensity)
        FlowLoopAnimation.LIQUID_WAVES -> drawLiquidWaves(phase, palette, intensity)
        FlowLoopAnimation.STAR_RAIN -> drawStarRain(phase, palette, intensity)
        FlowLoopAnimation.RADAR_SWEEP -> drawRadarSweep(phase, palette, intensity)
        FlowLoopAnimation.SACRED_LOTUS -> drawSacredLotus(phase, palette, intensity)
        FlowLoopAnimation.EQUALIZER_PULSE -> drawEqualizerPulse(phase, palette, intensity)
        FlowLoopAnimation.FIREFLIES -> drawFireflies(phase, palette, intensity)
        FlowLoopAnimation.DNA_HELIX -> drawDnaHelix(phase, palette, intensity)
        FlowLoopAnimation.PENDULUM_ARC -> drawPendulumArc(phase, palette, intensity)
    }
}

private fun DrawScope.drawOrbital(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f

    // Twinkling background stars
    for (i in 0 until 10) {
        val angle = i * 0.628f + 0.3f
        val dist = r * (0.28f + (i % 4) * 0.16f)
        val twinkle = 0.25f + 0.75f * (0.5f + 0.5f * sin(TWO_PI * phase + i * 1.1f))
        val sx = cx + cos(angle) * dist
        val sy = cy + sin(angle) * dist
        drawCircle(
            color = palette.highlight.copy(alpha = twinkle * 0.55f * intensity),
            radius = r * (0.012f + (i % 2) * 0.006f),
            center = Offset(sx, sy),
        )
    }

    // Orbit 1
    rotate(degrees = 28f, pivot = Offset(cx, cy)) {
        val rx = r * 0.82f
        val ry = r * 0.36f
        drawOval(
            color = palette.primary.copy(alpha = 0.28f * intensity),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = r * 0.015f),
        )
        val a1 = phase * TWO_PI
        val px = cx + cos(a1) * rx
        val py = cy + sin(a1) * ry
        drawCircle(
            color = palette.primary.copy(alpha = 0.25f * intensity),
            radius = r * 0.085f,
            center = Offset(px, py),
        )
        drawCircle(
            color = palette.highlight.copy(alpha = 0.9f * intensity),
            radius = r * 0.036f,
            center = Offset(px, py),
        )
    }

    // Orbit 2 (counter-orbit, double speed integer harmonic = 2)
    rotate(degrees = -34f, pivot = Offset(cx, cy)) {
        val rx = r * 0.72f
        val ry = r * 0.30f
        drawOval(
            color = palette.secondary.copy(alpha = 0.26f * intensity),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = r * 0.013f),
        )
        val a2 = -phase * TWO_PI * 2f + 1.2f
        val px = cx + cos(a2) * rx
        val py = cy + sin(a2) * ry
        drawCircle(
            color = palette.secondary.copy(alpha = 0.28f * intensity),
            radius = r * 0.075f,
            center = Offset(px, py),
        )
        drawCircle(
            color = palette.secondary.copy(alpha = 0.95f * intensity),
            radius = r * 0.03f,
            center = Offset(px, py),
        )
    }
}

private fun DrawScope.drawBreathingAurora(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val breath = 0.5f - 0.5f * cos(TWO_PI * phase)

    // Expanding/contracting concentric aura waves
    for (ring in 0 until 4) {
        val local = (phase + ring * 0.25f) % 1f
        val radius = r * (0.22f + local * 0.72f)
        val alpha = (1f - local) * 0.38f * intensity
        drawCircle(
            color = (if (ring % 2 == 0) palette.secondary else palette.primary).copy(alpha = alpha),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = r * (0.045f - local * 0.025f)),
        )
    }

    // Soft rotating aurora orbs
    val orbOrbit = r * (0.34f + 0.18f * breath)
    for (i in 0 until 6) {
        val angle = TWO_PI * phase + i * (TWO_PI / 6f)
        val ox = cx + cos(angle) * orbOrbit
        val oy = cy + sin(angle) * orbOrbit
        val orbColor = if (i % 2 == 0) palette.secondary else palette.primary
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    orbColor.copy(alpha = (0.26f + 0.14f * breath) * intensity),
                    Color.Transparent,
                ),
                center = Offset(ox, oy),
                radius = r * 0.38f,
            ),
            radius = r * 0.38f,
            center = Offset(ox, oy),
        )
    }
}

private fun DrawScope.drawLiquidWaves(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val w = size.width
    val h = size.height
    val r = size.minDimension / 2f
    val swell = sin(TWO_PI * phase) * h * 0.03f

    fun drawWaveLayer(
        baseY: Float,
        amplitude: Float,
        frequency: Float,
        speedCycles: Float,
        phaseOffset: Float,
        color: Color,
    ) {
        val path = Path()
        path.moveTo(0f, h)
        val steps = 36
        for (s in 0..steps) {
            val xFrac = s.toFloat() / steps
            val x = xFrac * w
            val y = baseY + swell +
                sin(xFrac * TWO_PI * frequency + phase * TWO_PI * speedCycles + phaseOffset) * amplitude
            path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path = path, color = color)
    }

    drawWaveLayer(
        baseY = h * 0.56f,
        amplitude = h * 0.055f,
        frequency = 1.5f,
        speedCycles = 1f,
        phaseOffset = 0f,
        color = palette.primary.copy(alpha = 0.22f * intensity),
    )
    drawWaveLayer(
        baseY = h * 0.63f,
        amplitude = h * 0.045f,
        frequency = 2f,
        speedCycles = -2f,
        phaseOffset = 1.4f,
        color = palette.secondary.copy(alpha = 0.24f * intensity),
    )
    drawWaveLayer(
        baseY = h * 0.72f,
        amplitude = h * 0.038f,
        frequency = 1f,
        speedCycles = 2f,
        phaseOffset = 2.6f,
        color = palette.highlight.copy(alpha = 0.14f * intensity),
    )

    // Rising gentle bubbles
    for (i in 0 until 8) {
        val progress = (phase + i * 0.125f) % 1f
        val bx = w * (0.20f + ((i * 37) % 60) / 100f) + sin(progress * TWO_PI + i) * r * 0.05f
        val by = h * (0.92f - progress * 0.75f)
        val bAlpha = sin(progress * PI.toFloat()).coerceAtLeast(0f) * 0.45f * intensity
        drawCircle(
            color = palette.secondary.copy(alpha = bAlpha),
            radius = r * (0.015f + (i % 3) * 0.008f),
            center = Offset(bx, by),
        )
    }
}

private fun DrawScope.drawStarRain(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val w = size.width
    val h = size.height
    val r = size.minDimension / 2f

    // Background steady twinkling stars
    for (i in 0 until 12) {
        val sx = w * (0.14f + ((i * 53) % 72) / 100f)
        val sy = h * (0.14f + ((i * 29) % 72) / 100f)
        val pulse = 0.25f + 0.75f * (0.5f + 0.5f * cos(TWO_PI * phase + i * 0.9f))
        drawCircle(
            color = palette.highlight.copy(alpha = pulse * 0.42f * intensity),
            radius = r * 0.012f,
            center = Offset(sx, sy),
        )
    }

    // Diagonal meteor streaks (integer speed multipliers guarantee exact 0..1 loop)
    for (i in 0 until 10) {
        val cycles = if (i % 3 == 0) 2f else 1f
        val t = (phase * cycles + i * 0.1f) % 1f
        val lane = (i.toFloat() / 9f) * 1.1f - 0.05f
        val travel = t * 1.35f - 0.18f
        val headX = w * (lane * 0.85f + travel * 0.45f - 0.1f)
        val headY = h * (travel * 1.05f)
        val tailLen = r * (0.16f + (i % 3) * 0.06f)
        val dx = -tailLen * 0.42f
        val dy = -tailLen * 0.90f
        val fade = sin(t * PI.toFloat()).coerceAtLeast(0f)
        val streakColor = when (i % 3) {
            0 -> palette.secondary
            1 -> palette.primary
            else -> palette.highlight
        }
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, streakColor.copy(alpha = fade * 0.78f * intensity)),
                start = Offset(headX + dx, headY + dy),
                end = Offset(headX, headY),
            ),
            start = Offset(headX + dx, headY + dy),
            end = Offset(headX, headY),
            strokeWidth = r * 0.02f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = palette.highlight.copy(alpha = fade * 0.85f * intensity),
            radius = r * 0.018f,
            center = Offset(headX, headY),
        )
    }
}

private fun DrawScope.drawRadarSweep(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f

    // Concentric range circles
    listOf(0.32f, 0.56f, 0.80f).forEach { frac ->
        drawCircle(
            color = palette.primary.copy(alpha = 0.22f * intensity),
            radius = r * frac,
            center = Offset(cx, cy),
            style = Stroke(width = r * 0.01f),
        )
    }
    drawLine(
        color = palette.primary.copy(alpha = 0.14f * intensity),
        start = Offset(cx - r * 0.84f, cy),
        end = Offset(cx + r * 0.84f, cy),
        strokeWidth = r * 0.008f,
    )
    drawLine(
        color = palette.primary.copy(alpha = 0.14f * intensity),
        start = Offset(cx, cy - r * 0.84f),
        end = Offset(cx, cy + r * 0.84f),
        strokeWidth = r * 0.008f,
    )

    // Rotating sweep wedge
    val sweepDeg = phase * 360f
    rotate(degrees = sweepDeg, pivot = Offset(cx, cy)) {
        drawArc(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.76f to Color.Transparent,
                0.96f to palette.secondary.copy(alpha = 0.28f * intensity),
                1f to palette.secondary.copy(alpha = 0.42f * intensity),
                center = Offset(cx, cy),
            ),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = true,
            topLeft = Offset(cx - r * 0.86f, cy - r * 0.86f),
            size = Size(r * 1.72f, r * 1.72f),
        )
        drawLine(
            color = palette.secondary.copy(alpha = 0.8f * intensity),
            start = Offset(cx, cy),
            end = Offset(cx + r * 0.86f, cy),
            strokeWidth = r * 0.018f,
            cap = StrokeCap.Round,
        )
    }

    // Target blips lighting up as beam sweeps past
    val blips = listOf(0.15f to 0.48f, 0.42f to 0.68f, 0.67f to 0.38f, 0.86f to 0.72f)
    blips.forEachIndexed { idx, (angleFrac, distFrac) ->
        val distFromSweep = (phase - angleFrac + 1f) % 1f
        val ping = (1f - (distFromSweep * 1.4f)).coerceIn(0f, 1f)
        val rad = angleFrac * TWO_PI
        val bx = cx + cos(rad) * r * distFrac
        val by = cy + sin(rad) * r * distFrac
        val c = if (idx % 2 == 0) palette.secondary else palette.highlight
        drawCircle(
            color = c.copy(alpha = ping * 0.35f * intensity),
            radius = r * (0.04f + 0.04f * (1f - ping)),
            center = Offset(bx, by),
        )
        drawCircle(
            color = c.copy(alpha = (0.18f + 0.72f * ping) * intensity),
            radius = r * 0.022f,
            center = Offset(bx, by),
        )
    }
}
