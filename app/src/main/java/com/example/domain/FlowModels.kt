package com.example.domain

import com.example.data.local.FlowSessionEntity
import com.example.data.local.SyncStatus
import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToLong

enum class FlowCategory(val raw: String, val label: String, val defaultTags: List<String>) {
    STUDY(
        raw = "STUDY",
        label = "Estudio",
        defaultTags = listOf("General", "Lectura", "Práctica", "Repaso", "Idiomas", "Examen"),
    ),
    WORK(
        raw = "WORK",
        label = "Trabajo",
        defaultTags = listOf("General", "Código", "Diseño", "Redacción", "Análisis", "Planificación"),
    );

    companion object {
        fun fromRaw(raw: String): FlowCategory =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: STUDY
    }
}

enum class StatsPeriod(val label: String, val days: Int?) {
    TODAY("Hoy", 1),
    WEEK("7 días", 7),
    MONTH("30 días", 30),
    ALL("Todo", null),
}

enum class HistoryFilter(val label: String) {
    ALL("Todas"),
    STUDY("Estudio"),
    WORK("Trabajo"),
}

data class FlowSession(
    val id: Long = 0L,
    val remoteId: String = "",
    val taskTitle: String,
    val category: FlowCategory,
    val subTag: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val focusSeconds: Long,
    val earnedBreakSeconds: Long,
    val actualBreakSeconds: Long,
    val breakRatioDivisor: Int,
    val focusQuality: Int,
    val distractionCount: Int,
    val notes: String,
    val isManualEntry: Boolean = false,
)

data class DailySeriesPoint(
    val dayLabel: String,
    val dayStartMillis: Long,
    val studyMinutes: Int,
    val workMinutes: Int,
    val sessionCount: Int,
) {
    val totalMinutes: Int get() = studyMinutes + workMinutes
}

data class TimeSlotInsight(
    val slotName: String,
    val hoursRange: String,
    val avgFocusMinutes: Int,
    val totalFocusMinutes: Int,
    val sessionCount: Int,
)

data class TagBreakdown(
    val tag: String,
    val category: FlowCategory,
    val totalMinutes: Int,
    val sessionCount: Int,
    val avgFocusMinutes: Int,
)

data class StageDistributionItem(
    val stage: FlowStage,
    val sessionCount: Int,
    val percent: Int,
)

data class FatigueBucketInsight(
    val label: String,
    val sessionCount: Int,
    val avgQuality: Float,
    val totalFocusMinutes: Int,
)

data class HeatmapDayPoint(
    val dateLabel: String,
    val dayNumber: Int,
    val dayOfWeekMon0: Int,
    val dayStartMillis: Long,
    val focusMinutes: Int,
    val goalMet: Boolean,
)

enum class FlowStage(
    val stepNumber: Int,
    val title: String,
    val shortLabel: String,
    val startSeconds: Long,
    val endSeconds: Long?,
) {
    STRUGGLE(1, "Arranque", "Arranque", 0L, 600L),
    WARM_UP(2, "Calentamiento", "Calentamiento", 600L, 1200L),
    FLOW(3, "Flujo", "Flujo", 1200L, 2400L),
    DEEP_FLOW(4, "Flujo Profundo", "Profundo", 2400L, null);
}

data class FlowStageSnapshot(
    val currentStage: FlowStage,
    val stageProgress: Float,
    val stagePercent: Int,
    val timelineProgress: Float,
    val nextStage: FlowStage?,
    val secondsToNextStage: Long,
)

data class FlowStatsSummary(
    val totalFocusSeconds: Long = 0L,
    val totalBreakSeconds: Long = 0L,
    val totalEarnedBreakSeconds: Long = 0L,
    val breakAdherencePercent: Int = 0,
    val skippedBreakSessions: Int = 0,
    val breakRatioDivisor: Int = 5,
    val studyFocusSeconds: Long = 0L,
    val workFocusSeconds: Long = 0L,
    val sessionCount: Int = 0,
    val studySessionCount: Int = 0,
    val workSessionCount: Int = 0,
    val avgSessionFocusSeconds: Long = 0L,
    val longestSessionSeconds: Long = 0L,
    val avgFocusQuality: Float = 0f,
    val totalDistractions: Int = 0,
    val distractionsPerHour: Float = 0f,
    val cleanSessionsPercent: Int = 0,
    val topDistractionTag: String? = null,
    val topDistractionTimeSlot: String? = null,
    val todayFocusSeconds: Long = 0L,
    val dailyGoalMinutes: Int = 120,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val flow20PlusRatePercent: Int = 0,
    val deepFlowRatePercent: Int = 0,
    val struggleRatePercent: Int = 0,
    val stageDistribution: List<StageDistributionItem> = emptyList(),
    val fatigueBuckets: List<FatigueBucketInsight> = emptyList(),
    val optimalDurationLabel: String? = null,
    val fatigueDropoffHint: String? = null,
    val heatmapDays: List<HeatmapDayPoint> = emptyList(),
    val activeDaysLast30: Int = 0,
    val goalMetDaysLast30: Int = 0,
    val goalCompletionPercentLast30: Int = 0,
    val dailySeries: List<DailySeriesPoint> = emptyList(),
    val timeOfDayInsights: List<TimeSlotInsight> = emptyList(),
    val topTags: List<TagBreakdown> = emptyList(),
)

object FlowCalculator {
    fun computeFlowStage(elapsedSeconds: Long): FlowStageSnapshot {
        val safe = elapsedSeconds.coerceAtLeast(0L)
        val stage = when {
            safe < 600L -> FlowStage.STRUGGLE
            safe < 1200L -> FlowStage.WARM_UP
            safe < 2400L -> FlowStage.FLOW
            else -> FlowStage.DEEP_FLOW
        }
        val stageProgress = when (stage) {
            FlowStage.STRUGGLE -> safe.toFloat() / 600f
            FlowStage.WARM_UP -> (safe - 600L).toFloat() / 600f
            FlowStage.FLOW -> (safe - 1200L).toFloat() / 1200f
            FlowStage.DEEP_FLOW -> 1f
        }.coerceIn(0f, 1f)

        val nextStage = when (stage) {
            FlowStage.STRUGGLE -> FlowStage.WARM_UP
            FlowStage.WARM_UP -> FlowStage.FLOW
            FlowStage.FLOW -> FlowStage.DEEP_FLOW
            FlowStage.DEEP_FLOW -> null
        }

        val secondsRemaining = if (stage.endSeconds != null) {
            (stage.endSeconds - safe).coerceAtLeast(0L)
        } else {
            0L
        }

        // Map 0m -> 10m -> 20m -> 40m into three equal visual segments (0.0..0.333..0.666..1.0)
        val timelineProgress = when {
            safe <= 600L -> (safe.toFloat() / 600f) * (1f / 3f)
            safe <= 1200L -> (1f / 3f) + ((safe - 600L).toFloat() / 600f) * (1f / 3f)
            safe <= 2400L -> (2f / 3f) + ((safe - 1200L).toFloat() / 1200f) * (1f / 3f)
            else -> 1f
        }.coerceIn(0f, 1f)

        return FlowStageSnapshot(
            currentStage = stage,
            stageProgress = stageProgress,
            stagePercent = (stageProgress * 100f).toInt().coerceIn(0, 100),
            timelineProgress = timelineProgress,
            nextStage = nextStage,
            secondsToNextStage = secondsRemaining,
        )
    }

    /**
     * Standard Flowmodoro formula: Break = Focus / Divisor (default 1:5).
     * Returns at least 60s when focus >= 5 minutes (or proportional seconds for shorter blocks).
     */
    fun calculateEarnedBreakSeconds(focusSeconds: Long, divisor: Int): Long {
        if (focusSeconds <= 0L) return 0L
        val safeDivisor = divisor.coerceIn(3, 8)
        val raw = (focusSeconds.toDouble() / safeDivisor.toDouble()).roundToLong()
        return raw.coerceAtLeast(30L)
    }

    fun formatTimer(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatDurationHuman(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val totalMinutes = safe / 60L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            safe < 60L -> "${safe}s"
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun computeStats(
        allSessions: List<FlowSession>,
        period: StatsPeriod,
        dailyGoalMinutes: Int = 120,
        breakRatioDivisor: Int = 5,
        nowMillis: Long = System.currentTimeMillis(),
    ): FlowStatsSummary {
        val startOfToday = startOfDayMillis(nowMillis)
        val todaySessions = allSessions.filter { it.endedAtMillis >= startOfToday }
        val todayFocusSeconds = todaySessions.sumOf { it.focusSeconds }

        val periodStartMillis = when (period) {
            StatsPeriod.TODAY -> startOfToday
            StatsPeriod.WEEK -> startOfDayMillis(nowMillis - 6L * DAY_MILLIS)
            StatsPeriod.MONTH -> startOfDayMillis(nowMillis - 29L * DAY_MILLIS)
            StatsPeriod.ALL -> Long.MIN_VALUE
        }

        val filtered = allSessions.filter { it.endedAtMillis >= periodStartMillis }
        val totalFocus = filtered.sumOf { it.focusSeconds }
        val totalBreak = filtered.sumOf { it.actualBreakSeconds }
        val totalEarnedBreak = filtered.sumOf { it.earnedBreakSeconds }
        val breakAdherencePercent = if (totalEarnedBreak > 0L) {
            ((totalBreak.toDouble() / totalEarnedBreak.toDouble()) * 100.0).toInt().coerceIn(0, 999)
        } else 0
        val skippedBreakSessions = filtered.count { it.actualBreakSeconds == 0L }

        val studyList = filtered.filter { it.category == FlowCategory.STUDY }
        val workList = filtered.filter { it.category == FlowCategory.WORK }

        val avgSession = if (filtered.isNotEmpty()) totalFocus / filtered.size else 0L
        val longestSession = filtered.maxOfOrNull { it.focusSeconds } ?: 0L
        val avgQuality = if (filtered.isNotEmpty()) {
            filtered.map { it.focusQuality }.average().toFloat()
        } else {
            0f
        }
        val totalDistractions = filtered.sumOf { it.distractionCount }
        val distractionsPerHour = if (totalFocus >= 60L) {
            (totalDistractions.toDouble() / (totalFocus.toDouble() / 3600.0)).toFloat()
        } else 0f
        val cleanSessionsCount = filtered.count { it.distractionCount == 0 }
        val cleanSessionsPercent = if (filtered.isNotEmpty()) {
            ((cleanSessionsCount * 100f) / filtered.size.toFloat()).toInt()
        } else 0

        val topDistractionTag = filtered
            .filter { it.distractionCount > 0 }
            .groupBy { "${it.category.label} · ${it.subTag}" }
            .mapValues { (_, list) -> list.sumOf { it.distractionCount } }
            .maxByOrNull { it.value }
            ?.let { "${it.key} (${it.value})" }

        val topDistractionTimeSlot = buildTopDistractionTimeSlot(filtered)

        val streak = computeStreakDays(allSessions, nowMillis)
        val longestStreak = computeLongestStreakDays(allSessions)
        val stageDist = buildStageDistribution(filtered)
        val struggleCount = stageDist.firstOrNull { it.stage == FlowStage.STRUGGLE }?.sessionCount ?: 0
        val flowCount = stageDist.firstOrNull { it.stage == FlowStage.FLOW }?.sessionCount ?: 0
        val deepFlowCount = stageDist.firstOrNull { it.stage == FlowStage.DEEP_FLOW }?.sessionCount ?: 0
        val flow20PlusRate = if (filtered.isNotEmpty()) {
            (((flowCount + deepFlowCount) * 100f) / filtered.size.toFloat()).toInt()
        } else 0
        val deepFlowRate = if (filtered.isNotEmpty()) {
            ((deepFlowCount * 100f) / filtered.size.toFloat()).toInt()
        } else 0
        val struggleRate = if (filtered.isNotEmpty()) {
            ((struggleCount * 100f) / filtered.size.toFloat()).toInt()
        } else 0

        val fatigueBuckets = buildFatigueBuckets(filtered)
        val nonEmptyBuckets = fatigueBuckets.filter { it.sessionCount > 0 }
        val optimalBucket = nonEmptyBuckets
            .maxWithOrNull(compareBy<FatigueBucketInsight> { it.avgQuality }.thenBy { it.sessionCount })
        val optimalLabel = optimalBucket?.let { "${it.label} (${"%.1f".format(it.avgQuality)}★)" }
        val fatigueDropoffHint = computeFatigueDropoffHint(fatigueBuckets)

        val safeGoal = dailyGoalMinutes.coerceIn(30, 600)
        val heatmap = buildHeatmapDays(allSessions, safeGoal, nowMillis, daysCount = 30)
        val activeDays30 = heatmap.count { it.focusMinutes > 0 }
        val goalMet30 = heatmap.count { it.goalMet }
        val goalPct30 = ((goalMet30 * 100f) / 30f).toInt()

        val weeklySeries = buildDailySeries(allSessions, nowMillis, daysCount = 7)
        val timeSlots = buildTimeSlotInsights(filtered)
        val topTags = filtered
            .groupBy { it.category to it.subTag }
            .map { (key, list) ->
                val secs = list.sumOf { it.focusSeconds }
                TagBreakdown(
                    tag = key.second,
                    category = key.first,
                    totalMinutes = (secs / 60L).toInt(),
                    sessionCount = list.size,
                    avgFocusMinutes = ((secs / list.size) / 60L).toInt(),
                )
            }
            .sortedByDescending { it.totalMinutes }
            .take(5)

        return FlowStatsSummary(
            totalFocusSeconds = totalFocus,
            totalBreakSeconds = totalBreak,
            totalEarnedBreakSeconds = totalEarnedBreak,
            breakAdherencePercent = breakAdherencePercent,
            skippedBreakSessions = skippedBreakSessions,
            breakRatioDivisor = breakRatioDivisor.coerceIn(3, 8),
            studyFocusSeconds = studyList.sumOf { it.focusSeconds },
            workFocusSeconds = workList.sumOf { it.focusSeconds },
            sessionCount = filtered.size,
            studySessionCount = studyList.size,
            workSessionCount = workList.size,
            avgSessionFocusSeconds = avgSession,
            longestSessionSeconds = longestSession,
            avgFocusQuality = avgQuality,
            totalDistractions = totalDistractions,
            distractionsPerHour = distractionsPerHour,
            cleanSessionsPercent = cleanSessionsPercent,
            topDistractionTag = topDistractionTag,
            topDistractionTimeSlot = topDistractionTimeSlot,
            todayFocusSeconds = todayFocusSeconds,
            dailyGoalMinutes = safeGoal,
            currentStreakDays = streak,
            longestStreakDays = longestStreak,
            flow20PlusRatePercent = flow20PlusRate,
            deepFlowRatePercent = deepFlowRate,
            struggleRatePercent = struggleRate,
            stageDistribution = stageDist,
            fatigueBuckets = fatigueBuckets,
            optimalDurationLabel = optimalLabel,
            fatigueDropoffHint = fatigueDropoffHint,
            heatmapDays = heatmap,
            activeDaysLast30 = activeDays30,
            goalMetDaysLast30 = goalMet30,
            goalCompletionPercentLast30 = goalPct30,
            dailySeries = weeklySeries,
            timeOfDayInsights = timeSlots,
            topTags = topTags,
        )
    }

    private fun buildTopDistractionTimeSlot(sessions: List<FlowSession>): String? {
        val withDistractions = sessions.filter { it.distractionCount > 0 }
        if (withDistractions.isEmpty()) return null
        fun slotName(millis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return when (cal.get(Calendar.HOUR_OF_DAY)) {
                in 5..11 -> "Mañana"
                in 12..18 -> "Tarde"
                else -> "Noche"
            }
        }
        return withDistractions
            .groupBy { slotName(it.startedAtMillis) }
            .mapValues { (_, list) -> list.sumOf { it.distractionCount } }
            .maxByOrNull { it.value }
            ?.let { "${it.key} (${it.value})" }
    }

    private fun computeFatigueDropoffHint(buckets: List<FatigueBucketInsight>): String? {
        val populated = buckets.withIndex().filter { it.value.sessionCount > 0 }
        if (populated.size < 2) return null
        val peak = populated.maxWithOrNull(compareBy<IndexedValue<FatigueBucketInsight>> { it.value.avgQuality }.thenBy { it.index })
            ?: return null
        val afterPeakDrop = populated
            .filter { it.index > peak.index && (peak.value.avgQuality - it.value.avgQuality) >= 0.4f }
            .minByOrNull { it.index }
        return if (afterPeakDrop != null) {
            "Tu concentración suele caer en ${afterPeakDrop.value.label}; conviene pausar tras ${peak.value.label}."
        } else {
            "Mantienes buena calidad de enfoque incluso en bloques largos."
        }
    }

    private fun buildStageDistribution(sessions: List<FlowSession>): List<StageDistributionItem> {
        val total = sessions.size.coerceAtLeast(1)
        return FlowStage.entries.map { stage ->
            val count = sessions.count { computeFlowStage(it.focusSeconds).currentStage == stage }
            val pct = if (sessions.isNotEmpty()) ((count * 100f) / total.toFloat()).toInt() else 0
            StageDistributionItem(
                stage = stage,
                sessionCount = count,
                percent = pct,
            )
        }
    }

    private fun buildFatigueBuckets(sessions: List<FlowSession>): List<FatigueBucketInsight> {
        val defs = listOf(
            "< 15m" to { secs: Long -> secs < 900L },
            "15–30m" to { secs: Long -> secs in 900L until 1800L },
            "30–50m" to { secs: Long -> secs in 1800L until 3000L },
            "50m+" to { secs: Long -> secs >= 3000L },
        )
        return defs.map { (label, pred) ->
            val group = sessions.filter { pred(it.focusSeconds) }
            val avgQ = if (group.isNotEmpty()) group.map { it.focusQuality }.average().toFloat() else 0f
            val totalMin = (group.sumOf { it.focusSeconds } / 60L).toInt()
            FatigueBucketInsight(
                label = label,
                sessionCount = group.size,
                avgQuality = avgQ,
                totalFocusMinutes = totalMin,
            )
        }
    }

    private fun buildHeatmapDays(
        sessions: List<FlowSession>,
        dailyGoalMinutes: Int,
        nowMillis: Long,
        daysCount: Int,
    ): List<HeatmapDayPoint> {
        val monthNames = arrayOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
        val list = mutableListOf<HeatmapDayPoint>()
        for (offset in (daysCount - 1) downTo 0) {
            val dayStart = startOfDayMillis(nowMillis - offset * DAY_MILLIS)
            val nextDayStart = dayStart + DAY_MILLIS
            val cal = Calendar.getInstance().apply { timeInMillis = dayStart }
            val dayNum = cal.get(Calendar.DAY_OF_MONTH)
            val label = "$dayNum ${monthNames[cal.get(Calendar.MONTH)]}"
            // Calendar.MONDAY=2 -> 0, ..., Calendar.SUNDAY=1 -> 6
            val dowMon0 = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val mins = (sessions.filter { it.endedAtMillis in dayStart until nextDayStart }
                .sumOf { it.focusSeconds } / 60L).toInt()
            list.add(
                HeatmapDayPoint(
                    dateLabel = label,
                    dayNumber = dayNum,
                    dayOfWeekMon0 = dowMon0,
                    dayStartMillis = dayStart,
                    focusMinutes = mins,
                    goalMet = mins >= dailyGoalMinutes,
                ),
            )
        }
        return list
    }

    private fun computeStreakDays(sessions: List<FlowSession>, nowMillis: Long): Int {
        if (sessions.isEmpty()) return 0
        val activeDays = sessions.map { startOfDayMillis(it.endedAtMillis) }.toHashSet()
        val todayStart = startOfDayMillis(nowMillis)
        var cursor = if (activeDays.contains(todayStart)) {
            todayStart
        } else {
            val yesterdayStart = startOfDayMillis(nowMillis - DAY_MILLIS)
            if (activeDays.contains(yesterdayStart)) yesterdayStart else return 0
        }

        var streak = 0
        while (activeDays.contains(cursor)) {
            streak++
            cursor = startOfDayMillis(cursor - DAY_MILLIS)
        }
        return streak
    }

    private fun computeLongestStreakDays(sessions: List<FlowSession>): Int {
        if (sessions.isEmpty()) return 0
        val sortedDays = sessions.map { startOfDayMillis(it.endedAtMillis) }.distinct().sorted()
        var best = 1
        var current = 1
        for (i in 1 until sortedDays.size) {
            val expectedNext = startOfDayMillis(sortedDays[i - 1] + DAY_MILLIS + 3_600_000L)
            if (sortedDays[i] == expectedNext) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    private fun buildDailySeries(
        sessions: List<FlowSession>,
        nowMillis: Long,
        daysCount: Int,
    ): List<DailySeriesPoint> {
        val dayLabels = arrayOf("", "Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
        val points = mutableListOf<DailySeriesPoint>()
        for (offset in (daysCount - 1) downTo 0) {
            val dayStart = startOfDayMillis(nowMillis - offset * DAY_MILLIS)
            val nextDayStart = dayStart + DAY_MILLIS
            val cal = Calendar.getInstance().apply { timeInMillis = dayStart }
            val label = dayLabels[cal.get(Calendar.DAY_OF_WEEK)]
            val daySessions = sessions.filter { it.endedAtMillis in dayStart until nextDayStart }
            val studyMin = (daySessions.filter { it.category == FlowCategory.STUDY }.sumOf { it.focusSeconds } / 60L).toInt()
            val workMin = (daySessions.filter { it.category == FlowCategory.WORK }.sumOf { it.focusSeconds } / 60L).toInt()
            points.add(
                DailySeriesPoint(
                    dayLabel = label,
                    dayStartMillis = dayStart,
                    studyMinutes = studyMin,
                    workMinutes = workMin,
                    sessionCount = daySessions.size,
                ),
            )
        }
        return points
    }

    private fun buildTimeSlotInsights(sessions: List<FlowSession>): List<TimeSlotInsight> {
        fun bucketOf(millis: Long): Int {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return when (cal.get(Calendar.HOUR_OF_DAY)) {
                in 5..11 -> 0
                in 12..18 -> 1
                else -> 2
            }
        }

        val defs = listOf(
            Triple(0, "Mañana", "05:00 – 12:00"),
            Triple(1, "Tarde", "12:00 – 19:00"),
            Triple(2, "Noche", "19:00 – 05:00"),
        )
        return defs.map { (idx, name, range) ->
            val group = sessions.filter { bucketOf(it.startedAtMillis) == idx }
            val totalSecs = group.sumOf { it.focusSeconds }
            val avgSecs = if (group.isNotEmpty()) totalSecs / group.size else 0L
            TimeSlotInsight(
                slotName = name,
                hoursRange = range,
                avgFocusMinutes = (avgSecs / 60L).toInt(),
                totalFocusMinutes = (totalSecs / 60L).toInt(),
                sessionCount = group.size,
            )
        }
    }

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private const val DAY_MILLIS = 86_400_000L
}

fun FlowSessionEntity.toDomain(): FlowSession = FlowSession(
    id = id,
    remoteId = remoteId,
    taskTitle = taskTitle,
    category = FlowCategory.fromRaw(category),
    subTag = subTag,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    focusSeconds = focusSeconds,
    earnedBreakSeconds = earnedBreakSeconds,
    actualBreakSeconds = actualBreakSeconds,
    breakRatioDivisor = breakRatioDivisor,
    focusQuality = focusQuality,
    distractionCount = distractionCount,
    notes = notes,
    isManualEntry = isManualEntry,
)

fun FlowSession.toEntity(
    ownerUserId: String = "",
    syncStatus: String = SyncStatus.PENDING_UPLOAD,
): FlowSessionEntity = FlowSessionEntity(
    id = id,
    remoteId = remoteId.ifBlank { UUID.randomUUID().toString() },
    ownerUserId = ownerUserId,
    syncStatus = syncStatus,
    taskTitle = taskTitle,
    category = category.raw,
    subTag = subTag,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    focusSeconds = focusSeconds,
    earnedBreakSeconds = earnedBreakSeconds,
    actualBreakSeconds = actualBreakSeconds,
    breakRatioDivisor = breakRatioDivisor,
    focusQuality = focusQuality,
    distractionCount = distractionCount,
    notes = notes,
    isManualEntry = isManualEntry,
)
