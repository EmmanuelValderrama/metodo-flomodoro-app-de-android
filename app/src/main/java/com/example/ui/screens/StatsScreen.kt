package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.FlowCalculator
import com.example.domain.FlowStatsSummary
import com.example.domain.StatsPeriod

@Composable
fun StatsScreen(
    statsSummary: FlowStatsSummary,
    selectedPeriod: StatsPeriod,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onNavigateToTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = stringResource(R.string.stats_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatsPeriod.entries.forEach { period ->
                    val selected = period == selectedPeriod
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPeriod(period) }
                            .testTag("stats_period_${period.name}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (statsSummary.sessionCount == 0 && statsSummary.dailySeries.all { it.totalMinutes == 0 }) {
                EmptyStatsCard(onNavigateToTimer = onNavigateToTimer)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        title = "Tiempo en flujo",
                        value = FlowCalculator.formatDurationHuman(statsSummary.totalFocusSeconds),
                        subtitle = "${statsSummary.sessionCount} sesiones",
                        icon = Icons.Filled.AccessTime,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        title = "Span real promedio",
                        value = FlowCalculator.formatDurationHuman(statsSummary.avgSessionFocusSeconds),
                        subtitle = "Máx: ${FlowCalculator.formatDurationHuman(statsSummary.longestSessionSeconds)}",
                        icon = Icons.Filled.Bolt,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        title = "Descanso tomado",
                        value = FlowCalculator.formatDurationHuman(statsSummary.totalBreakSeconds),
                        subtitle = "${statsSummary.totalDistractions} distracciones",
                        icon = Icons.Filled.Coffee,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        title = "Calidad y racha",
                        value = if (statsSummary.avgFocusQuality > 0f) {
                            "%.1f / 5".format(statsSummary.avgFocusQuality)
                        } else "—",
                        subtitle = "Racha: ${statsSummary.currentStreakDays} días",
                        icon = if (statsSummary.currentStreakDays > 0) Icons.Filled.LocalFireDepartment else Icons.Filled.Star,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                }

                StudyVsWorkCard(statsSummary = statsSummary)
                LocationPerformanceChartCard(statsSummary = statsSummary)
                CategoryAndLocationDonutCard(statsSummary = statsSummary)
                WeeklyFlowChartCard(dailySeries = statsSummary.dailySeries)
                QualityTrendChartCard(statsSummary = statsSummary)
                HourlyFocusQualityChartCard(statsSummary = statsSummary)
                StageDistributionCard(statsSummary = statsSummary)
                BreakDisciplineAndDistractionsCard(statsSummary = statsSummary)
                FatigueCurveCard(statsSummary = statsSummary)
                ConsistencyHeatmapCard(statsSummary = statsSummary)
                TimeOfDayCard(statsSummary = statsSummary)

                if (statsSummary.topTags.isNotEmpty()) {
                    TopTagsCard(statsSummary = statsSummary)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
