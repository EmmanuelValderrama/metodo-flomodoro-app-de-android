package com.example.ui.screens

import com.example.domain.FlowCategory
import com.example.ui.TimerPhase

const val TIMER_ANIMATION_AUTO = "AUTO"

enum class TimerCircleAnimation(
    val id: String,
    val title: String,
    val moodTag: String,
) {
    ORBITAL_ATOMS("ORBITAL_ATOMS", "Órbita Cuántica", "Estudio · Ciencia"),
    BREATHING_RIPPLES("BREATHING_RIPPLES", "Ondas de Flujo", "Lectura · Calma"),
    GALAXY_SWIRL("GALAXY_SWIRL", "Espiral Estelar", "Flujo Profundo"),
    AURORA_WAVES("AURORA_WAVES", "Aurora Boreal", "Diseño · Creatividad"),
    SACRED_LOTUS("SACRED_LOTUS", "Loto Geométrico", "Repaso · Enfoque"),
    MATRIX_RAIN("MATRIX_RAIN", "Cascada de Código", "Trabajo · Código"),
    FIREFLIES("FIREFLIES", "Luciérnagas", "Descanso · Serenidad"),
    STARLIGHT_SPARKS("STARLIGHT_SPARKS", "Polvo Cósmico", "Práctica · Energía"),
    HARMONIC_RINGS("HARMONIC_RINGS", "Frecuencia Alpha", "Análisis · Ritmo"),
    COMET_CHRONO("COMET_CHRONO", "Cometa Cronos", "Planificación · Meta");

    companion object {
        fun fromIdOrNull(id: String): TimerCircleAnimation? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

fun resolveTimerCircleAnimation(
    preferenceId: String,
    phase: TimerPhase,
    category: FlowCategory,
    subTag: String,
): TimerCircleAnimation {
    val explicit = TimerCircleAnimation.fromIdOrNull(preferenceId)
    if (explicit != null) return explicit

    if (phase == TimerPhase.BREAK) return TimerCircleAnimation.FIREFLIES

    val tag = subTag.trim().lowercase()
    return when {
        tag.contains("código") || tag.contains("codigo") || tag.contains("back") || tag.contains("dev") ->
            TimerCircleAnimation.MATRIX_RAIN
        tag.contains("diseñ") || tag.contains("arte") ->
            TimerCircleAnimation.AURORA_WAVES
        tag.contains("análisis") || tag.contains("analisis") || tag.contains("plan") ->
            TimerCircleAnimation.HARMONIC_RINGS
        tag.contains("lectura") || tag.contains("idioma") ->
            TimerCircleAnimation.BREATHING_RIPPLES
        tag.contains("práctica") || tag.contains("practica") || tag.contains("examen") || tag.contains("mat") ->
            TimerCircleAnimation.ORBITAL_ATOMS
        tag.contains("repaso") ->
            TimerCircleAnimation.SACRED_LOTUS
        tag.contains("redac") ->
            TimerCircleAnimation.STARLIGHT_SPARKS
        category == FlowCategory.WORK -> TimerCircleAnimation.COMET_CHRONO
        else -> TimerCircleAnimation.GALAXY_SWIRL
    }
}

fun cycleTimerCircleAnimation(
    current: TimerCircleAnimation,
    step: Int,
): TimerCircleAnimation {
    val all = TimerCircleAnimation.entries
    val nextIdx = (all.indexOf(current) + step).mod(all.size)
    return all[nextIdx]
}
