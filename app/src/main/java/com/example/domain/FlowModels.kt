package com.example.domain

import com.example.data.local.FlowSessionEntity
import com.example.data.local.SyncStatus
import java.util.UUID

object FlowConstants {
    const val DEFAULT_BREAK_RATIO_DIVISOR = 5
    const val MIN_BREAK_RATIO_DIVISOR = 3
    const val MAX_BREAK_RATIO_DIVISOR = 8

    const val MIN_BREAK_SECONDS = 30L
    const val LONG_BREAK_SECONDS = 1200L // 20 minutes
    const val LONG_BREAK_SUGGESTION_STREAK_SECONDS = 5400L // 90 minutes continuous focus
    const val STREAK_RESET_BREAK_SECONDS = 900L // 15 minutes break resets continuous streak

    const val STAGE_WARM_UP_START_SECONDS = 600L // 10 minutes
    const val STAGE_FLOW_START_SECONDS = 1200L // 20 minutes
    const val STAGE_DEEP_FLOW_START_SECONDS = 2400L // 40 minutes
}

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

enum class FlowLoopAnimation(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    ORBITAL("ORBITAL", "Órbita Astral", "Estudio · Ciencias"),
    BREATHING_AURORA("BREATHING_AURORA", "Aura Respirar", "Calma · Descanso"),
    LIQUID_WAVES("LIQUID_WAVES", "Marea de Luz", "Lectura · Redacción"),
    STAR_RAIN("STAR_RAIN", "Lluvia Estelar", "Repaso · Noche"),
    RADAR_SWEEP("RADAR_SWEEP", "Radar de Flujo", "Trabajo · Análisis"),
    SACRED_LOTUS("SACRED_LOTUS", "Mandala Lotus", "Diseño · Creatividad"),
    EQUALIZER_PULSE("EQUALIZER_PULSE", "Pulso Rítmico", "Código · Ingeniería"),
    FIREFLIES("FIREFLIES", "Luciérnagas", "Idiomas · Memoria"),
    DNA_HELIX("DNA_HELIX", "Hélice Dual", "Práctica · Lógica"),
    PENDULUM_ARC("PENDULUM_ARC", "Reloj Cósmico", "Examen · Enfoque");

    companion object {
        const val AUTO_ID = "AUTO"

        fun fromIdOrNull(id: String): FlowLoopAnimation? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }

        fun resolve(
            selectedId: String,
            isBreak: Boolean,
            category: FlowCategory,
            subTag: String,
        ): FlowLoopAnimation {
            fromIdOrNull(selectedId)?.let { return it }
            if (isBreak) return BREATHING_AURORA
            val tag = subTag.lowercase()
            return when {
                "código" in tag || "codigo" in tag || "backend" in tag || "dev" in tag -> EQUALIZER_PULSE
                "diseño" in tag || "diseno" in tag || "arte" in tag -> SACRED_LOTUS
                "lectura" in tag || "redacción" in tag || "redaccion" in tag -> LIQUID_WAVES
                "idioma" in tag || "inglés" in tag || "ingles" in tag -> FIREFLIES
                "análisis" in tag || "analisis" in tag || "planif" in tag -> RADAR_SWEEP
                "práctica" in tag || "practica" in tag || "mate" in tag -> DNA_HELIX
                "examen" in tag -> PENDULUM_ARC
                "repaso" in tag -> STAR_RAIN
                category == FlowCategory.WORK -> RADAR_SWEEP
                else -> ORBITAL
            }
        }
    }
}

object FlowLocations {
    val DEFAULT_LOCATIONS = listOf("Casa", "Biblioteca", "Cafetería", "Oficina", "Universidad")
    const val MAX_LOCATION_LENGTH = 40
}

data class FlowSession(
    val id: Long = 0L,
    val remoteId: String = "",
    val taskTitle: String,
    val category: FlowCategory,
    val subTag: String,
    val location: String = "",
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
) {
    val stableKey: String
        get() = remoteId.ifBlank { "${id}_${startedAtMillis}_$endedAtMillis" }
}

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

data class LocationInsight(
    val location: String,
    val sessionCount: Int,
    val totalMinutes: Int,
    val avgFocusMinutes: Int,
    val avgQuality: Float,
    val distractionsPerHour: Float,
    val flow20PlusPercent: Int,
    val productivityScore: Int,
)

data class HourlyRhythmPoint(
    val label: String,
    val rangeLabel: String,
    val totalMinutes: Int,
    val avgQuality: Float,
    val sessionCount: Int,
)

data class SessionTrendPoint(
    val indexLabel: String,
    val taskTitle: String,
    val location: String,
    val focusMinutes: Int,
    val focusQuality: Int,
    val stage: FlowStage,
)

data class ShareSliceInsight(
    val label: String,
    val totalMinutes: Int,
    val percent: Int,
    val sessionCount: Int,
)

enum class FlowStage(
    val stepNumber: Int,
    val title: String,
    val shortLabel: String,
    val startSeconds: Long,
    val endSeconds: Long?,
) {
    STRUGGLE(1, "Arranque", "Arranque", 0L, FlowConstants.STAGE_WARM_UP_START_SECONDS),
    WARM_UP(
        2,
        "Calentamiento",
        "Calentamiento",
        FlowConstants.STAGE_WARM_UP_START_SECONDS,
        FlowConstants.STAGE_FLOW_START_SECONDS,
    ),
    FLOW(
        3,
        "Flujo",
        "Flujo",
        FlowConstants.STAGE_FLOW_START_SECONDS,
        FlowConstants.STAGE_DEEP_FLOW_START_SECONDS,
    ),
    DEEP_FLOW(4, "Flujo Profundo", "Profundo", FlowConstants.STAGE_DEEP_FLOW_START_SECONDS, null);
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
    val breakRatioDivisor: Int = FlowConstants.DEFAULT_BREAK_RATIO_DIVISOR,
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
    val locationInsights: List<LocationInsight> = emptyList(),
    val bestLocationLabel: String? = null,
    val hourlyRhythm: List<HourlyRhythmPoint> = emptyList(),
    val sessionTrend: List<SessionTrendPoint> = emptyList(),
    val locationShareSlices: List<ShareSliceInsight> = emptyList(),
    val tagShareSlices: List<ShareSliceInsight> = emptyList(),
)

fun FlowSessionEntity.toDomain(): FlowSession = FlowSession(
    id = id,
    remoteId = remoteId,
    taskTitle = taskTitle,
    category = FlowCategory.fromRaw(category),
    subTag = subTag,
    location = location,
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
    location = location,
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
