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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

private data class StarSeed(
    val armIndex: Int,
    val radiusFrac: Float,
    val angleJitter: Float,
    val sizeDp: Float,
    val twinkleCycles: Int,
    val phaseOffset: Float,
)

private val GALAXY_STARS = List(42) { i ->
    StarSeed(
        armIndex = i % 3,
        radiusFrac = 0.16f + ((i * 37) % 100) / 100f * 0.78f,
        angleJitter = (((i * 53) % 100) / 100f - 0.5f) * 0.65f,
        sizeDp = 1.4f + (i % 4) * 0.7f,
        twinkleCycles = 1 + (i % 3),
        phaseOffset = (i * 0.17f) % 1f,
    )
}

internal fun DrawScope.drawOrbitalAtoms(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val rx = size.minDimension * 0.43f
    val ry = size.minDimension * 0.165f

    // Subtle pulsing core halo
    val pulse = 0.5f + 0.5f * sin(TWO_PI * t * 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = (0.22f + 0.12f * pulse) * intensity), Color.Transparent),
            center = Offset(cx, cy),
            radius = size.minDimension * 0.34f,
        ),
        radius = size.minDimension * 0.34f,
        center = Offset(cx, cy),
    )

    val tilts = floatArrayOf(-28f, 32f, 92f)
    val speeds = intArrayOf(2, -3, 2)
    val colors = arrayOf(primary, secondary, tertiary)

    for (i in 0..2) {
        val tilt = tilts[i]
        val ringColor = colors[i]
        rotate(degrees = tilt, pivot = Offset(cx, cy)) {
            drawOval(
                color = ringColor.copy(alpha = 0.32f * intensity),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 1.6.dp.toPx()),
            )
            // Orbiting particle + trailing dot
            val angle = TWO_PI * (t * speeds[i] + i * 0.33f)
            val px = cx + rx * cos(angle)
            val py = cy + ry * sin(angle)
            drawCircle(
                color = ringColor.copy(alpha = 0.35f * intensity),
                radius = 7.dp.toPx(),
                center = Offset(px, py),
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.95f * intensity),
                radius = 3.2.dp.toPx(),
                center = Offset(px, py),
            )

            val trailAngle = angle - 0.25f * if (speeds[i] > 0) 1f else -1f
            drawCircle(
                color = ringColor.copy(alpha = 0.5f * intensity),
                radius = 2.dp.toPx(),
                center = Offset(cx + rx * cos(trailAngle), cy + ry * sin(trailAngle)),
            )
        }
    }
}

internal fun DrawScope.drawBreathingRipples(
    t: Float,
    primary: Color,
    secondary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = size.minDimension * 0.48f

    // 4 staggered concentric ripples expanding seamlessly
    for (i in 0 until 4) {
        val progress = (t * 2f + i * 0.25f) % 1f
        val eased = 1f - (1f - progress) * (1f - progress)
        val radius = maxR * (0.14f + 0.86f * eased)
        val fade = sin(PI.toFloat() * progress).coerceIn(0f, 1f)
        val ringColor = if (i % 2 == 0) primary else secondary

        drawCircle(
            color = ringColor.copy(alpha = 0.48f * fade * intensity),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = (3.2f - 1.8f * progress).dp.toPx()),
        )
    }

    val breath = 0.5f + 0.5f * sin(TWO_PI * t * 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondary.copy(alpha = (0.18f + 0.14f * breath) * intensity), Color.Transparent),
            center = Offset(cx, cy),
            radius = maxR * (0.45f + 0.15f * breath),
        ),
        radius = maxR * (0.45f + 0.15f * breath),
        center = Offset(cx, cy),
    )
}

internal fun DrawScope.drawGalaxySwirl(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = size.minDimension * 0.46f
    val baseRotation = TWO_PI * t

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.24f * intensity), Color.Transparent),
            center = Offset(cx, cy),
            radius = maxR * 0.7f,
        ),
        radius = maxR * 0.7f,
        center = Offset(cx, cy),
    )

    GALAXY_STARS.forEach { star ->
        val armAngle = (star.armIndex * TWO_PI / 3f) + star.radiusFrac * 2.6f + star.angleJitter
        val angle = armAngle + baseRotation * (1.25f - star.radiusFrac * 0.35f)
        val dist = maxR * star.radiusFrac
        val x = cx + dist * cos(angle)
        val y = cy + dist * sin(angle)
        val twinkle = 0.4f + 0.6f * (0.5f + 0.5f * sin(TWO_PI * (t * star.twinkleCycles + star.phaseOffset)))
        val starColor = when (star.armIndex) {
            0 -> primary
            1 -> secondary
            else -> tertiary
        }

        drawCircle(
            color = starColor.copy(alpha = 0.32f * twinkle * intensity),
            radius = (star.sizeDp * 2.2f).dp.toPx(),
            center = Offset(x, y),
        )
        drawCircle(
            color = starColor.copy(alpha = 0.92f * twinkle * intensity),
            radius = star.sizeDp.dp.toPx(),
            center = Offset(x, y),
        )
    }
}

internal fun DrawScope.drawAuroraWaves(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    wavePath: Path,
    intensity: Float,
) {
    val w = size.width
    val h = size.height
    val layers = listOf(
        Triple(0.64f, 1, primary),
        Triple(0.71f, 2, secondary),
        Triple(0.78f, -1, tertiary),
    )
    layers.forEachIndexed { idx, (baseYFrac, speed, color) ->
        wavePath.reset()
        val baseY = h * baseYFrac
        val amp = h * (0.055f - idx * 0.008f)
        val freq = 1.6f + idx * 0.45f
        val phaseShift = TWO_PI * (t * speed + idx * 0.27f)

        wavePath.moveTo(0f, h)
        wavePath.lineTo(0f, baseY)
        val steps = 28
        for (s in 0..steps) {
            val frac = s / steps.toFloat()
            val x = w * frac
            val y = baseY +
                amp * sin(TWO_PI * frac * freq + phaseShift) +
                amp * 0.45f * cos(TWO_PI * frac * (freq * 0.5f) - phaseShift)
            wavePath.lineTo(x, y)
        }
        wavePath.lineTo(w, h)
        wavePath.close()

        drawPath(
            path = wavePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    color.copy(alpha = (0.36f - idx * 0.07f) * intensity),
                    color.copy(alpha = 0.05f * intensity),
                ),
                startY = baseY - amp,
                endY = h,
            ),
        )
    }
}

internal fun DrawScope.drawSacredLotus(
    t: Float,
    primary: Color,
    secondary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val outerR = size.minDimension * 0.41f
    val breath = 0.88f + 0.12f * sin(TWO_PI * t * 2f)

    // Outer 8 glowing petals rotating slowly
    val petalCount = 8
    rotate(degrees = t * 360f, pivot = Offset(cx, cy)) {
        for (i in 0 until petalCount) {
            val angle = i * (360f / petalCount)
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                val r = outerR * breath * 0.46f
                drawOval(
                    color = primary.copy(alpha = 0.34f * intensity),
                    topLeft = Offset(cx - r * 0.55f, cy - outerR * breath),
                    size = Size(r * 1.1f, outerR * breath),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }
    }

    // Inner counter-rotating geometric petals
    rotate(degrees = -t * 360f, pivot = Offset(cx, cy)) {
        for (i in 0 until 6) {
            val angle = i * 60f
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                val r = outerR * (1.88f - breath) * 0.34f
                drawOval(
                    color = secondary.copy(alpha = 0.42f * intensity),
                    topLeft = Offset(cx - r * 0.55f, cy - outerR * 0.72f),
                    size = Size(r * 1.1f, outerR * 0.72f),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}
