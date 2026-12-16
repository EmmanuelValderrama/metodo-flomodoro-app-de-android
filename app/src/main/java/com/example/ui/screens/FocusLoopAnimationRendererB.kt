package com.example.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawSacredLotus(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val bloom = 0.88f + 0.12f * sin(TWO_PI * phase)

    // Outer 8-petal ring
    val outerRot = phase * 360f
    for (i in 0 until 8) {
        rotate(degrees = outerRot + i * 45f, pivot = Offset(cx, cy)) {
            val pw = r * 0.42f * bloom
            val ph = r * 0.84f * bloom
            val color = if (i % 2 == 0) palette.primary else palette.secondary
            drawOval(
                color = color.copy(alpha = 0.14f * intensity),
                topLeft = Offset(cx - pw / 2f, cy - ph + r * 0.08f),
                size = Size(pw, ph),
            )
            drawOval(
                color = color.copy(alpha = 0.42f * intensity),
                topLeft = Offset(cx - pw / 2f, cy - ph + r * 0.08f),
                size = Size(pw, ph),
                style = Stroke(width = r * 0.012f),
            )
        }
    }

    // Inner counter-rotating 8-petal ring
    val innerRot = -phase * 360f + 22.5f
    for (i in 0 until 8) {
        rotate(degrees = innerRot + i * 45f, pivot = Offset(cx, cy)) {
            val pw = r * 0.28f
            val ph = r * 0.56f
            drawOval(
                color = palette.highlight.copy(alpha = 0.24f * intensity),
                topLeft = Offset(cx - pw / 2f, cy - ph + r * 0.05f),
                size = Size(pw, ph),
                style = Stroke(width = r * 0.01f),
            )
        }
    }
}

internal fun DrawScope.drawEqualizerPulse(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val barCount = 36
    val innerR = r * 0.60f

    for (i in 0 until barCount) {
        val theta = i * (TWO_PI / barCount)
        val wave = 0.5f + 0.5f * sin(theta * 3f + phase * TWO_PI * 2f) *
            cos(theta * 2f - phase * TWO_PI)
        val len = r * (0.06f + 0.20f * wave)
        val sx = cx + cos(theta) * innerR
        val sy = cy + sin(theta) * innerR
        val ex = cx + cos(theta) * (innerR + len)
        val ey = cy + sin(theta) * (innerR + len)
        val c = when {
            wave > 0.72f -> palette.secondary
            wave > 0.40f -> palette.primary
            else -> palette.highlight
        }
        drawLine(
            color = c.copy(alpha = (0.35f + 0.55f * wave) * intensity),
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = r * 0.024f,
            cap = StrokeCap.Round,
        )
    }
}

internal fun DrawScope.drawFireflies(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f

    for (i in 0 until 12) {
        val ax = (i % 3) + 1
        val by = ((i + 1) % 2) + 1
        val o1 = i * 0.75f
        val o2 = i * 1.25f
        val radiusSpan = r * (0.45f + (i % 4) * 0.1f)
        val x = cx + sin(TWO_PI * phase * ax + o1) * radiusSpan
        val y = cy + cos(TWO_PI * phase * by + o2) * radiusSpan
        val glowPulse = 0.45f + 0.55f * (0.5f + 0.5f * sin(TWO_PI * phase * 2f + i))
        val c = when (i % 5) {
            0, 2 -> palette.secondary
            1, 3 -> palette.primary
            else -> palette.tertiary
        }
        drawCircle(
            color = c.copy(alpha = 0.24f * glowPulse * intensity),
            radius = r * 0.075f,
            center = Offset(x, y),
        )
        drawCircle(
            color = palette.highlight.copy(alpha = 0.85f * glowPulse * intensity),
            radius = r * 0.024f,
            center = Offset(x, y),
        )
    }
}

internal fun DrawScope.drawDnaHelix(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val steps = 11

    rotate(degrees = -26f, pivot = Offset(cx, cy)) {
        for (i in 0 until steps) {
            val frac = i.toFloat() / (steps - 1) - 0.5f
            val y = cy + frac * r * 1.48f
            val angle = TWO_PI * phase * 2f + i * 0.62f
            val xOff = sin(angle) * r * 0.42f
            val depth = cos(angle)

            val left = Offset(cx - xOff, y)
            val right = Offset(cx + xOff, y)

            drawLine(
                color = palette.highlight.copy(alpha = 0.22f * intensity),
                start = left,
                end = right,
                strokeWidth = r * 0.014f,
                cap = StrokeCap.Round,
            )

            val rA = r * (0.032f + 0.016f * depth)
            val rB = r * (0.032f - 0.016f * depth)
            val alphaA = (0.52f + 0.38f * depth).coerceIn(0.25f, 0.95f) * intensity
            val alphaB = (0.52f - 0.38f * depth).coerceIn(0.25f, 0.95f) * intensity

            drawCircle(color = palette.primary.copy(alpha = alphaA * 0.35f), radius = rA * 1.9f, center = left)
            drawCircle(color = palette.primary.copy(alpha = alphaA), radius = rA, center = left)

            drawCircle(color = palette.secondary.copy(alpha = alphaB * 0.35f), radius = rB * 1.9f, center = right)
            drawCircle(color = palette.secondary.copy(alpha = alphaB), radius = rB, center = right)
        }
    }
}

internal fun DrawScope.drawPendulumArc(
    phase: Float,
    palette: LoopPalette,
    intensity: Float,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f

    // Subtle cosmic clock tick marks
    for (i in 0 until 24) {
        val a = i * (TWO_PI / 24f)
        val outer = r * 0.88f
        val inner = if (i % 6 == 0) r * 0.78f else r * 0.83f
        drawLine(
            color = palette.highlight.copy(alpha = (if (i % 6 == 0) 0.4f else 0.18f) * intensity),
            start = Offset(cx + cos(a) * inner, cy + sin(a) * inner),
            end = Offset(cx + cos(a) * outer, cy + sin(a) * outer),
            strokeWidth = r * if (i % 6 == 0) 0.016f else 0.01f,
            cap = StrokeCap.Round,
        )
    }

    // Outer clockwise comet arc
    val outerAngle = phase * 360f
    val outerR = r * 0.72f
    drawArc(
        color = palette.primary.copy(alpha = 0.55f * intensity),
        startAngle = outerAngle - 110f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - outerR, cy - outerR),
        size = Size(outerR * 2f, outerR * 2f),
        style = Stroke(width = r * 0.026f, cap = StrokeCap.Round),
    )
    val outerRad = outerAngle * (TWO_PI / 360f)
    drawCircle(
        color = palette.highlight.copy(alpha = 0.9f * intensity),
        radius = r * 0.032f,
        center = Offset(cx + cos(outerRad) * outerR, cy + sin(outerRad) * outerR),
    )

    // Inner counter-clockwise fast arc (double harmonic = -2x)
    val innerAngle = -phase * 720f + 90f
    val innerR = r * 0.58f
    drawArc(
        color = palette.secondary.copy(alpha = 0.65f * intensity),
        startAngle = innerAngle,
        sweepAngle = 85f,
        useCenter = false,
        topLeft = Offset(cx - innerR, cy - innerR),
        size = Size(innerR * 2f, innerR * 2f),
        style = Stroke(width = r * 0.022f, cap = StrokeCap.Round),
    )
    val innerRad = innerAngle * (TWO_PI / 360f)
    drawCircle(
        color = palette.secondary.copy(alpha = 0.95f * intensity),
        radius = r * 0.028f,
        center = Offset(cx + cos(innerRad) * innerR, cy + sin(innerRad) * innerR),
    )
}
