package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.FlowCategory
import com.example.ui.TimerPhase
import com.example.ui.TimerUiState
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.BurgundyContainer
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer

@Composable
internal fun CircularTimerActionCluster(
    timerState: TimerUiState,
    accentColor: Color,
    onStartFlow: () -> Unit,
    onPauseFlow: () -> Unit,
    onResumeFlow: () -> Unit,
    onFinishFlow: () -> Unit,
    onOpenDistractionDialog: () -> Unit,
    onExtendBreak: () -> Unit,
    onFinishBreak: () -> Unit,
) {
    when (timerState.phase) {
        TimerPhase.IDLE -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = CircleShape,
                    color = BlueBellContainer,
                    border = BorderStroke(2.dp, BlueBell),
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onStartFlow)
                        .testTag("start_flow_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.timer_start_flow),
                            tint = BlueBellBright,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "INICIAR",
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 1.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TimerPhase.FLOWING, TimerPhase.PAUSED -> {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable(onClick = if (timerState.phase == TimerPhase.FLOWING) onPauseFlow else onResumeFlow)
                            .testTag("pause_resume_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (timerState.phase == TimerPhase.FLOWING) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (timerState.phase == TimerPhase.FLOWING) "Pausar" else "Reanudar",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (timerState.phase == TimerPhase.FLOWING) "PAUSA" else "SEGUIR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = BlueBellContainer,
                        border = BorderStroke(2.dp, accentColor),
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onFinishFlow)
                            .testTag("finish_flow_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = stringResource(R.string.timer_finish_flow),
                                tint = BlueBellBright,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "DETENER",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 1.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = BurgundyContainer,
                        border = BorderStroke(1.dp, BurgundyBright.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenDistractionDialog)
                            .testTag("log_distraction_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = stringResource(R.string.timer_add_distraction),
                                tint = BurgundyBright,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (timerState.distractionCount > 0) "NOTA (${timerState.distractionCount})" else "ANOTAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        TimerPhase.BREAK -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                OutlinedButton(
                    onClick = onExtendBreak,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.height(50.dp).testTag("extend_break_button"),
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+2m")
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = NeonIceContainer,
                        border = BorderStroke(2.dp, NeonIce),
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onFinishBreak)
                            .testTag("finish_break_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = stringResource(R.string.timer_finish_break),
                                tint = NeonIce,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "TERMINAR",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        TimerPhase.REFLECTION -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryAndTagPills(
    timerState: TimerUiState,
    customTags: List<String>,
    onSelectCategory: (FlowCategory) -> Unit,
    onSelectSubTag: (String) -> Unit,
    onOpenAddTag: () -> Unit,
) {
    val orderedTags = remember(timerState.category, customTags) {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        // User-created custom tags stay prioritized and never truncated
        customTags.forEach { tag ->
            val clean = tag.trim()
            if (clean.isNotEmpty() && !clean.equals("General", ignoreCase = true) && seen.add(clean.lowercase())) {
                result.add(clean)
            }
        }
        timerState.category.defaultTags.forEach { tag ->
            if (!tag.equals("General", ignoreCase = true) && seen.add(tag.lowercase())) {
                result.add(tag)
            }
        }
        result
    }

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CategoryPillChip(
            label = "General",
            icon = Icons.Filled.AllInclusive,
            selected = timerState.subTag.equals("General", ignoreCase = true),
            onClick = { onSelectSubTag("General") },
            modifier = Modifier.testTag("subtag_chip_General"),
        )

        CategoryPillChip(
            label = FlowCategory.WORK.label,
            icon = Icons.Filled.Work,
            selected = timerState.category == FlowCategory.WORK,
            onClick = { onSelectCategory(FlowCategory.WORK) },
            modifier = Modifier.testTag("category_work_button"),
        )

        CategoryPillChip(
            label = FlowCategory.STUDY.label,
            icon = Icons.Filled.School,
            selected = timerState.category == FlowCategory.STUDY,
            onClick = { onSelectCategory(FlowCategory.STUDY) },
            modifier = Modifier.testTag("category_study_button"),
        )

        orderedTags.forEach { tag ->
            CategoryPillChip(
                label = tag,
                icon = Icons.Filled.Tag,
                selected = timerState.subTag.equals(tag, ignoreCase = true),
                onClick = { onSelectSubTag(tag) },
                modifier = Modifier.testTag("subtag_chip_$tag"),
            )
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenAddTag)
                .testTag("add_custom_tag_button"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Agregar etiqueta",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CategoryPillChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (selected) BlueBellContainer.copy(alpha = 0.9f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) BlueBell else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BlueBellBright else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) BlueBellBright else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun DistractionNotesCard(
    notes: List<String>,
    isBreak: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = BurgundyContainer.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, BurgundyBright.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = if (isBreak) {
                    "Pendientes anotados durante tu flujo (atiéndelos ahora):"
                } else {
                    "Distracciones estacionadas (${notes.size}):"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Spacer(modifier = Modifier.height(6.dp))
            notes.forEach { note ->
                Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
