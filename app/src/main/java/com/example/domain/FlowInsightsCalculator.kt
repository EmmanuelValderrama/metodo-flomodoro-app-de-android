package com.example.domain

import java.util.Calendar
import kotlin.math.roundToInt

internal object FlowInsightsCalculator {

    fun buildLocationInsights(sessions: List<FlowSession>): List<LocationInsight> {
        val withLocation = sessions.filter { it.location.isNotBlank() }
        if (withLocation.isEmpty()) return emptyList()

        // Group case-insensitively while preserving clean display name
        return withLocation
            .groupBy { it.location.trim().lowercase() }
            .values
            .map { group ->
                val displayLocation = group
                    .groupingBy { it.location.trim() }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                    ?: group.first().location.trim()

                val totalSeconds = group.sumOf { it.focusSeconds }
                val totalMinutes = (totalSeconds / 60L).toInt()
                val avgMinutes = ((totalSeconds / group.size) / 60L).toInt()
                val avgQuality = group.map { it.focusQuality }.average().toFloat()
                val totalDistractions = group.sumOf { it.distractionCount }
                val distractionsPerHour = if (totalSeconds >= 60L) {
                    (totalDistractions.toDouble() / (totalSeconds.toDouble() / 3600.0)).toFloat()
                } else 0f
                val flow20PlusCount = group.count {
                    val stage = FlowCalculator.computeFlowStage(it.focusSeconds).currentStage
                    stage == FlowStage.FLOW || stage == FlowStage.DEEP_FLOW
                }
                val flow20PlusPercent = ((flow20PlusCount * 100f) / group.size.toFloat()).roundToInt()

                // Composite 0..100 performance score:
                // 45% avg focus quality, 30% avg block depth (45m=full), 15% 20m+ flow rate, 10% low distractions
                val qualityComponent = ((avgQuality / 5f).coerceIn(0f, 1f)) * 45f
                val durationComponent = ((avgMinutes / 45f).coerceIn(0f, 1f)) * 30f
                val flowComponent = (flow20PlusPercent / 100f) * 15f
                val cleanComponent = ((1f - (distractionsPerHour / 4f).coerceIn(0f, 1f)) * 10f)
                val score = (qualityComponent + durationComponent + flowComponent + cleanComponent)
                    .roundToInt()
                    .coerceIn(1, 100)

                LocationInsight(
                    location = displayLocation,
                    sessionCount = group.size,
                    totalMinutes = totalMinutes,
                    avgFocusMinutes = avgMinutes,
                    avgQuality = avgQuality,
                    distractionsPerHour = distractionsPerHour,
                    flow20PlusPercent = flow20PlusPercent,
                    productivityScore = score,
                )
            }
            .sortedWith(
                compareByDescending<LocationInsight> { it.productivityScore }
                    .thenByDescending { it.totalMinutes }
                    .thenByDescending { it.sessionCount },
            )
    }

    fun buildHourlyRhythm(sessions: List<FlowSession>): List<HourlyRhythmPoint> {
        data class BucketDef(val label: String, val range: String, val hours: IntRange)
        val defs = listOf(
            BucketDef("Madrug.", "0–6h", 0..5),
            BucketDef("Mañana", "6–10h", 6..9),
            BucketDef("Mediodía", "10–14h", 10..13),
            BucketDef("Tarde", "14–18h", 14..17),
            BucketDef("Noche", "18–22h", 18..21),
            BucketDef("Trasn.", "22–24h", 22..23),
        )
        return defs.map { def ->
            val group = sessions.filter { session ->
                val cal = Calendar.getInstance().apply { timeInMillis = session.startedAtMillis }
                cal.get(Calendar.HOUR_OF_DAY) in def.hours
            }
            val totalMinutes = (group.sumOf { it.focusSeconds } / 60L).toInt()
            val avgQuality = if (group.isNotEmpty()) {
                group.map { it.focusQuality }.average().toFloat()
            } else 0f
            HourlyRhythmPoint(
                label = def.label,
                rangeLabel = def.range,
                totalMinutes = totalMinutes,
                avgQuality = avgQuality,
                sessionCount = group.size,
            )
        }
    }

    fun buildSessionTrend(sessions: List<FlowSession>, limit: Int = 14): List<SessionTrendPoint> {
        if (sessions.isEmpty()) return emptyList()
        val recent = sessions
            .sortedBy { it.endedAtMillis }
            .takeLast(limit)
        return recent.mapIndexed { idx, session ->
            SessionTrendPoint(
                indexLabel = "#${idx + 1}",
                taskTitle = session.taskTitle,
                location = session.location.ifBlank { "Sin lugar" },
                focusMinutes = (session.focusSeconds / 60L).toInt().coerceAtLeast(1),
                focusQuality = session.focusQuality.coerceIn(1, 5),
                stage = FlowCalculator.computeFlowStage(session.focusSeconds).currentStage,
            )
        }
    }

    fun buildShareSlices(
        sessions: List<FlowSession>,
        keySelector: (FlowSession) -> String,
        maxSlices: Int = 5,
    ): List<ShareSliceInsight> {
        if (sessions.isEmpty()) return emptyList()
        val totalSecs = sessions.sumOf { it.focusSeconds }.coerceAtLeast(1L)
        val grouped = sessions
            .groupBy { keySelector(it).trim().ifBlank { "Sin especificar" } }
            .entries
            .map { (label, list) ->
                val secs = list.sumOf { it.focusSeconds }
                Triple(label, secs, list.size)
            }
            .sortedByDescending { it.second }

        val top = grouped.take(maxSlices)
        val rest = grouped.drop(maxSlices)
        val combined = if (rest.isNotEmpty()) {
            top + Triple(
                "Otros",
                rest.sumOf { it.second },
                rest.sumOf { it.third },
            )
        } else {
            top
        }

        return combined.map { (label, secs, count) ->
            ShareSliceInsight(
                label = label,
                totalMinutes = (secs / 60L).toInt(),
                percent = ((secs.toDouble() / totalSecs.toDouble()) * 100.0).roundToInt(),
                sessionCount = count,
            )
        }
    }
}
