package com.example.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

private data class RainStreakSeed(
    val xFrac: Float,
    val speedCycles: Int,
    val offset: Float,
    val lengthFrac: Float,
    val isAccent: Boolean,
)

private val RAIN_STREAKS = List(16) { i ->
    RainStreakSeed(
        xFrac = 0.08f + (i / 15f) * 0.84f,
        speedCycles = 2 + (i % 3),
        offset = ((i * 29) % 100) / 100f,
        lengthFrac = 0.16f + (i % 4) * 0.05f,
        isAccent = i % 3 == 0,
    )
}

private data class FireflySeed(
    val freqX: Int,
    val freqY: Int,
    val phaseX: Float,
    val phaseY: Float,
    val radiusFracX: Float,
    val radiusFracY: Float,
    val sizeDp: Float,
    val accent: Boolean,
)

private val FIREFLIES = List(14) { i ->
    FireflySeed(
        freqX = 1 + (i % 2),
        freqY = 1 + ((i + 1) % 3),
        phaseX = i * 0.13f,
        phaseY = i * 0.21f,
        radiusFracX = 0.22f + (i % 5) * 0.045f,
        radiusFracY = 0.20f + ((i + 2) % 5) * 0.045f,
        sizeDp = 2.4f + (i % 3) * 0.9f,
        accent = i % 2 == 0,
    )
}

private data class SparkSeed(
    val angleRad: Float,
    val speedCycles: Int,
    val offset: Float,
    val sizeDp: Float,
)

private val STARLIGHT_SPARKS = List(28) { i ->
    SparkSeed(
        angleRad = (i * TWO_PI / 28f) + ((i % 3) * 0.09f),
        speedCycles = 2 + (i % 2),
        offset = ((i * 41) % 100) / 100f,
        sizeDp = 1.6f + (i % 3) * 0.8f,
    )
}

internal fun DrawScope.drawMatrixRain(
    t: Float,
    primary: Color,
    secondary: Color,
    intensity: Float,
) {
    val w = size.width
    val h = size.height
    RAIN_STREAKS.forEach { streak ->
        val progress = (t * streak.speedCycles + streak.offset) % 1f
        val headY = -h * streak.lengthFrac + progress * (h * (1f + streak.lengthFrac * 2f))
        val tailY = headY - h * streak.lengthFrac
        val x = w * streak.xFrac
        val baseColor = if (streak.isAccent) secondary else primary

        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, baseColor.copy(alpha = 0.72f * intensity)),
                startY = tailY,
                endY = headY,
            ),
            start = Offset(x, tailY),
            end = Offset(x, headY),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = baseColor.copy(alpha = 0.92f * intensity),
            radius = 2.dp.toPx(),
            center = Offset(x, headY),
        )
    }
}

internal fun DrawScope.drawFireflies(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val dim = size.minDimension

    FIREFLIES.forEachIndexed { idx, fly ->
        val x = cx + dim * fly.radiusFracX * sin(TWO_PI * (t * fly.freqX + fly.phaseX))
        val y = cy + dim * fly.radiusFracY * cos(TWO_PI * (t * fly.freqY + fly.phaseY))
        val glow = 0.35f + 0.65f * (0.5f + 0.5f * sin(TWO_PI * (t * 2f + fly.phaseX)))
        val color = when {
            idx % 5 == 0 -> tertiary
            fly.accent -> secondary
            else -> primary
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.45f * glow * intensity), Color.Transparent),
                center = Offset(x, y),
                radius = (fly.sizeDp * 4.5f).dp.toPx(),
            ),
            radius = (fly.sizeDp * 4.5f).dp.toPx(),
            center = Offset(x, y),
        )
        drawCircle(
            color = color.copy(alpha = 0.95f * glow * intensity),
            radius = fly.sizeDp.dp.toPx(),
            center = Offset(x, y),
        )
    }
}

internal fun DrawScope.drawStarlightSparks(
    t: Float,
    primary: Color,
    secondary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = size.minDimension * 0.48f

    STARLIGHT_SPARKS.forEachIndexed { idx, spark ->
        val progress = (t * spark.speedCycles + spark.offset) % 1f
        val radius = maxR * (0.12f + 0.88f * progress)
        val alpha = sin(PI.toFloat() * progress).coerceIn(0f, 1f)
        val angle = spark.angleRad + t * TWO_PI * 0.5f
        val x = cx + radius * cos(angle)
        val y = cy + radius * sin(angle)
        val color = if (idx % 2 == 0) primary else secondary

        drawCircle(
            color = color.copy(alpha = 0.3f * alpha * intensity),
            radius = (spark.sizeDp * 2.4f).dp.toPx(),
            center = Offset(x, y),
        )
        drawCircle(
            color = color.copy(alpha = 0.92f * alpha * intensity),
            radius = spark.sizeDp.dp.toPx(),
            center = Offset(x, y),
        )
    }
}

internal fun DrawScope.drawHarmonicRings(
    t: Float,
    primary: Color,
    secondary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseR = size.minDimension * 0.34f
    val barCount = 36

    for (i in 0 until barCount) {
        val frac = i / barCount.toFloat()
        val angle = frac * TWO_PI + TWO_PI * t * 0.5f
        val waveA = sin(TWO_PI * (frac * 3f + t * 2f))
        val waveB = cos(TWO_PI * (frac * 5f - t * 3f))
        val barLen = size.minDimension * (0.045f + 0.065f * ((waveA + waveB + 2f) / 4f))

        val startR = baseR
        val endR = baseR + barLen
        val start = Offset(cx + startR * cos(angle), cy + startR * sin(angle))
        val end = Offset(cx + endR * cos(angle), cy + endR * sin(angle))
        val color = if (i % 2 == 0) primary else secondary

        drawLine(
            color = color.copy(alpha = 0.78f * intensity),
            start = start,
            end = end,
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

internal fun DrawScope.drawCometChrono(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val outerR = size.minDimension * 0.43f
    val innerR = size.minDimension * 0.36f

    // Sweeping comet arc
    val cometStart = t * 360f * 2f - 90f
    drawArc(
        brush = Brush.sweepGradient(
            0f to Color.Transparent,
            0.7f to primary.copy(alpha = 0.35f * intensity),
            1f to secondary.copy(alpha = 0.92f * intensity),
            center = Offset(cx, cy),
        ),
        startAngle = cometStart,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(cx - outerR, cy - outerR),
        size = Size(outerR * 2f, outerR * 2f),
        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
    )

    // Head dot of the comet
    val headRad = ((cometStart + 140f) * PI / 180.0).toFloat()
    drawCircle(
        color = secondary.copy(alpha = 0.95f * intensity),
        radius = 4.dp.toPx(),
        center = Offset(cx + outerR * cos(headRad), cy + outerR * sin(headRad)),
    )

    // Counter-rotating inner segmented arcs
    val innerBase = -t * 360f
    for (seg in 0 until 4) {
        drawArc(
            color = (if (seg % 2 == 0) primary else tertiary).copy(alpha = 0.45f * intensity),
            startAngle = innerBase + seg * 90f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = Offset(cx - innerR, cy - innerR),
            size = Size(innerR * 2f, innerR * 2f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
