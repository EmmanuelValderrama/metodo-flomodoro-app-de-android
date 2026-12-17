package com.example

import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowSession
import com.example.domain.StatsPeriod
import org.junit.Assert.assertEquals
import org.junit.Test

class FlowCalculatorTest {

    @Test
    fun `earned break follows 1 to 5 ratio`() {
        assertEquals(300L, FlowCalculator.calculateEarnedBreakSeconds(1500L, 5)) // 25m -> 5m
        assertEquals(540L, FlowCalculator.calculateEarnedBreakSeconds(2700L, 5)) // 45m -> 9m
        assertEquals(720L, FlowCalculator.calculateEarnedBreakSeconds(3600L, 5)) // 60m -> 12m
        assertEquals(1080L, FlowCalculator.calculateEarnedBreakSeconds(5400L, 5)) // 90m -> 18m
    }

    @Test
    fun `earned break supports 1 to 4 intense ratio`() {
        assertEquals(600L, FlowCalculator.calculateEarnedBreakSeconds(2400L, 4)) // 40m -> 10m
    }

    @Test
    fun `computeFlowStage maps elapsed seconds to 4 flow stages`() {
        val s1 = FlowCalculator.computeFlowStage(300L) // 5m
        assertEquals(1, s1.currentStage.stepNumber)
        assertEquals(50, s1.stagePercent)

        val s2 = FlowCalculator.computeFlowStage(900L) // 15m
        assertEquals(2, s2.currentStage.stepNumber)

        val s3 = FlowCalculator.computeFlowStage(1800L) // 30m
        assertEquals(3, s3.currentStage.stepNumber)

        val s4 = FlowCalculator.computeFlowStage(2700L) // 45m
        assertEquals(4, s4.currentStage.stepNumber)
        assertEquals(null, s4.nextStage)
    }

    @Test
    fun `computeStats aggregates study and work sessions accurately`() {
        val now = 1_700_000_000_000L
        val sessions = listOf(
            FlowSession(
                id = 1L,
                taskTitle = "Cálculo diferencial",
                category = FlowCategory.STUDY,
                subTag = "Práctica",
                startedAtMillis = now - 3_600_000L,
                endedAtMillis = now - 900_000L,
                focusSeconds = 2700L,
                earnedBreakSeconds = 540L,
                actualBreakSeconds = 540L,
                breakRatioDivisor = 5,
                focusQuality = 5,
                distractionCount = 1,
                notes = "",
            ),
            FlowSession(
                id = 2L,
                taskTitle = "API endpoints",
                category = FlowCategory.WORK,
                subTag = "Código",
                startedAtMillis = now - 7_200_000L,
                endedAtMillis = now - 3_600_000L,
                focusSeconds = 3600L,
                earnedBreakSeconds = 720L,
                actualBreakSeconds = 600L,
                breakRatioDivisor = 5,
                focusQuality = 4,
                distractionCount = 0,
                notes = "",
            ),
        )

        val summary = FlowCalculator.computeStats(
            sessions,
            StatsPeriod.TODAY,
            dailyGoalMinutes = 90,
            breakRatioDivisor = 5,
            nowMillis = now,
        )
        assertEquals(6300L, summary.totalFocusSeconds)
        assertEquals(2700L, summary.studyFocusSeconds)
        assertEquals(3600L, summary.workFocusSeconds)
        assertEquals(1140L, summary.totalBreakSeconds)
        assertEquals(1260L, summary.totalEarnedBreakSeconds)
        assertEquals(90, summary.breakAdherencePercent)
        assertEquals(0, summary.skippedBreakSessions)
        assertEquals(5, summary.breakRatioDivisor)
        assertEquals(3150L, summary.avgSessionFocusSeconds)
        assertEquals(3600L, summary.longestSessionSeconds)
        assertEquals(2, summary.sessionCount)
        assertEquals(1, summary.currentStreakDays)
        assertEquals(100, summary.flow20PlusRatePercent)
        assertEquals(100, summary.deepFlowRatePercent)
        assertEquals(0, summary.struggleRatePercent)
        assertEquals(50, summary.cleanSessionsPercent)
        assertEquals("Estudio · Práctica (1)", summary.topDistractionTag)
        assertEquals(1, summary.activeDaysLast30)
        assertEquals(1, summary.goalMetDaysLast30)
        assertEquals(3, summary.goalCompletionPercentLast30)
    }

    @Test
    fun `computeStats ranks best location and computes trend hourly and share insights`() {
        val now = 1_700_000_000_000L
        val sessions = listOf(
            FlowSession(
                id = 1L,
                taskTitle = "Algoritmos",
                category = FlowCategory.STUDY,
                subTag = "Práctica",
                location = "Biblioteca",
                startedAtMillis = now - 3_600_000L,
                endedAtMillis = now - 900_000L,
                focusSeconds = 2700L,
                earnedBreakSeconds = 540L,
                actualBreakSeconds = 540L,
                breakRatioDivisor = 5,
                focusQuality = 5,
                distractionCount = 0,
                notes = "",
            ),
            FlowSession(
                id = 2L,
                taskTitle = "Correos y tareas",
                category = FlowCategory.WORK,
                subTag = "General",
                location = "Cafetería",
                startedAtMillis = now - 7_200_000L,
                endedAtMillis = now - 6_300_000L,
                focusSeconds = 900L,
                earnedBreakSeconds = 180L,
                actualBreakSeconds = 180L,
                breakRatioDivisor = 5,
                focusQuality = 2,
                distractionCount = 3,
                notes = "",
            ),
        )

        val summary = FlowCalculator.computeStats(
            allSessions = sessions,
            period = StatsPeriod.ALL,
            nowMillis = now,
        )

        assertEquals(2, summary.locationInsights.size)
        assertEquals("Biblioteca", summary.locationInsights.first().location)
        assertEquals(100, summary.locationInsights.first().flow20PlusPercent)
        assertEquals(true, summary.bestLocationLabel?.startsWith("Biblioteca"))
        assertEquals(2, summary.sessionTrend.size)
        assertEquals(6, summary.hourlyRhythm.size)
        assertEquals(2, summary.locationShareSlices.size)
        assertEquals(75, summary.locationShareSlices.first { it.label == "Biblioteca" }.percent)
    }
}
