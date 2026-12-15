package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.FlowPreferences
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowStage
import com.example.domain.FlowStageSnapshot
import com.example.domain.FlowStatsSummary
import com.example.ui.TimerPhase
import com.example.ui.TimerUiState
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.StageCardBottom
import com.example.ui.theme.StageCardMidGlow
import com.example.ui.theme.StageCardTopGlow
import com.example.ui.theme.WarmSageBright
import com.example.ui.theme.WarmSagePill

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    timerState: TimerUiState,
    statsSummary: FlowStatsSummary,
    preferences: FlowPreferences,
    onTaskTitleChange: (String) -> Unit,
    onSelectCategory: (FlowCategory) -> Unit,
    onSelectSubTag: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onSelectRatioDivisor: (Int) -> Unit,
    onStartFlow: () -> Unit,
    onPauseFlow: () -> Unit,
    onResumeFlow: () -> Unit,
    onFinishFlow: () -> Unit,
    onLogDistraction: (String) -> Unit,
    onUpdateReflectionQuality: (Int) -> Unit,
    onUpdateReflectionNotes: (String) -> Unit,
    onStartBreak: (Long?) -> Unit,
    onSaveWithoutBreak: () -> Unit,
    onDiscardSession: () -> Unit,
    onExtendBreak: () -> Unit,
    onFinishBreak: () -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDistractionDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var showCustomTagDialog by remember { mutableStateOf(false) }

    val stageSnapshot = remember(timerState.elapsedFocusSeconds) {
        FlowCalculator.computeFlowStage(timerState.elapsedFocusSeconds)
    }

    val isBreak = timerState.phase == TimerPhase.BREAK
    val activeAccent = if (isBreak) AmberSecondary else CrimsonPrimary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                targetState = timerState.phase,
                label = "timer_phase_content",
            ) { phase ->
                if (phase == TimerPhase.REFLECTION) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                        ReflectionPhaseCard(
                            timerState = timerState,
                            onQualityChange = onUpdateReflectionQuality,
                            onNotesChange = onUpdateReflectionNotes,
                            onStartBreak = onStartBreak,
                            onSaveWithoutBreak = onSaveWithoutBreak,
                            onDiscard = onDiscardSession,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // TOP ATMOSPHERIC STAGE CARD (Inspired by reference screenshot in warm crimson/amber)
                        FlowStagesHeaderCard(
                            timerState = timerState,
                            stageSnapshot = stageSnapshot,
                            streakDays = statsSummary.currentStreakDays,
                            todaySeconds = statsSummary.todayFocusSeconds,
                            dailyGoalMinutes = preferences.dailyGoalMinutes,
                            onOpenSettings = { showSettingsSheet = true },
                        )

                        Spacer(modifier = Modifier.height(28.dp))

                        // TAPPABLE TASK TITLE (Minimalist coral-red label above clock)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showTaskDialog = true }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("task_title_button"),
                        ) {
                            Text(
                                text = timerState.taskTitle.trim().ifEmpty {
                                    "¿En qué te vas a enfocar?"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (timerState.taskTitle.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    CrimsonBright
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar tarea",
                                tint = CrimsonBright.copy(alpha = 0.75f),
                                modifier = Modifier.size(14.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // GIANT CENTERED DIGITAL CLOCK
                        val mainTimeText = when (phase) {
                            TimerPhase.BREAK -> FlowCalculator.formatTimer(timerState.breakRemainingSeconds)
                            else -> FlowCalculator.formatTimer(timerState.elapsedFocusSeconds)
                        }
                        Text(
                            text = mainTimeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = if (mainTimeText.length > 5) 50.sp else 64.sp,
                            ),
                            color = activeAccent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("main_timer_display"),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // STATUS & EARNED BREAK PILLS BELOW CLOCK
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val statusLabel = when (phase) {
                                TimerPhase.IDLE -> "Listo para fluir"
                                TimerPhase.FLOWING -> "Enfocando"
                                TimerPhase.PAUSED -> "Pausado"
                                TimerPhase.BREAK -> if (timerState.breakCompletedNotice) "¡Descanso listo!" else "Descansando"
                                TimerPhase.REFLECTION -> ""
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isBreak) MaterialTheme.colorScheme.secondaryContainer else CrimsonContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (isBreak) Icons.Filled.Coffee else Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = activeAccent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isBreak) AmberSecondary else CrimsonBright,
                                    )
                                }
                            }

                            if (!isBreak && timerState.elapsedFocusSeconds > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Coffee,
                                            contentDescription = null,
                                            tint = AmberSecondary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = FlowCalculator.formatTimer(timerState.earnedBreakSeconds),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.testTag("earned_break_preview"),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(30.dp))

                        // CENTERED CIRCULAR ACTION BUTTON CLUSTER
                        CircularTimerActionCluster(
                            timerState = timerState,
                            accentColor = activeAccent,
                            onStartFlow = onStartFlow,
                            onPauseFlow = onPauseFlow,
                            onResumeFlow = onResumeFlow,
                            onFinishFlow = onFinishFlow,
                            onOpenDistractionDialog = { showDistractionDialog = true },
                            onExtendBreak = onExtendBreak,
                            onFinishBreak = onFinishBreak,
                        )

                        Spacer(modifier = Modifier.height(28.dp))

                        // BOTTOM CATEGORY & TAG PILLS (Matching screenshot's pill grid)
                        if (!isBreak) {
                            CategoryAndTagPills(
                                timerState = timerState,
                                customTags = preferences.customTags,
                                onSelectCategory = onSelectCategory,
                                onSelectSubTag = onSelectSubTag,
                                onOpenAddTag = { showCustomTagDialog = true },
                            )
                        }

                        if ((phase == TimerPhase.FLOWING || phase == TimerPhase.PAUSED || phase == TimerPhase.BREAK) &&
                            timerState.distractionNotes.isNotEmpty()
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                DistractionNotesCard(
                                    notes = timerState.distractionNotes,
                                    isBreak = isBreak,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(28.dp))
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        TaskTitleDialog(
            initialTitle = timerState.taskTitle,
            onDismiss = { showTaskDialog = false },
            onSave = { newTitle ->
                onTaskTitleChange(newTitle)
                showTaskDialog = false
            },
        )
    }

    if (showCustomTagDialog) {
        CustomTagDialog(
            onDismiss = { showCustomTagDialog = false },
            onSave = { tag ->
                onAddCustomTag(tag)
                showCustomTagDialog = false
            },
        )
    }

    if (showDistractionDialog) {
        DistractionCaptureDialog(
            onDismiss = { showDistractionDialog = false },
            onSave = { note ->
                onLogDistraction(note)
                showDistractionDialog = false
            },
        )
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            TimerSettingsSheet(
                preferences = preferences,
                onSelectRatio = onSelectRatioDivisor,
                onUpdateDailyGoal = onUpdateDailyGoal,
                onToggleHaptic = onToggleHaptic,
                onToggleSound = onToggleSound,
                onClose = { showSettingsSheet = false },
            )
        }
    }
}

@Composable
private fun FlowStagesHeaderCard(
    timerState: TimerUiState,
    stageSnapshot: FlowStageSnapshot,
    streakDays: Int,
    todaySeconds: Long,
    dailyGoalMinutes: Int,
    onOpenSettings: () -> Unit,
) {
    val isBreak = timerState.phase == TimerPhase.BREAK
    val isFlowing = timerState.phase == TimerPhase.FLOWING

    val infiniteTransition = rememberInfiniteTransition(label = "stage_glow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowPulse",
    )

    val cardBrush = Brush.verticalGradient(
        colors = listOf(
            StageCardTopGlow.copy(alpha = if (isFlowing) glowPulse else 0.9f),
            StageCardMidGlow,
            StageCardBottom,
        ),
    )

    Surface(
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar inside card: Stage title + badge + settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isBreak) AmberSecondary else CrimsonBright),
                    )
                    Text(
                        text = if (isBreak) "Descanso" else stageSnapshot.currentStage.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = if (isBreak) {
                                "1:${timerState.breakRatioDivisor}"
                            } else {
                                "Etapa ${stageSnapshot.currentStage.stepNumber} de 4"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (streakDays > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = "Racha",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${streakDays}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("timer_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Ajustes",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4-Step Horizontal Stage Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowStage.entries.forEachIndexed { index, stage ->
                    val currentStep = stageSnapshot.currentStage.stepNumber
                    val isCompleted = stage.stepNumber < currentStep
                    val isCurrent = stage.stepNumber == currentStep

                    StageNode(
                        stage = stage,
                        isCompleted = isCompleted,
                        isCurrent = isCurrent,
                        progress = if (isCurrent) stageSnapshot.stageProgress else if (isCompleted) 1f else 0f,
                        percent = stageSnapshot.stagePercent,
                        modifier = Modifier.weight(1f),
                    )

                    if (index < FlowStage.entries.lastIndex) {
                        Box(
                            modifier = Modifier
                                .weight(0.55f)
                                .padding(bottom = 18.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isCompleted) CrimsonPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Timeline Gradient Progress Bar (0m -- 10m -- 20m -- 40m)
            val barProgress = if (isBreak) {
                val total = timerState.breakTotalSeconds.coerceAtLeast(1L).toFloat()
                (1f - (timerState.breakRemainingSeconds.toFloat() / total)).coerceIn(0f, 1f)
            } else {
                stageSnapshot.timelineProgress
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp),
            ) {
                val trackHeight = 5.dp.toPx()
                val cy = size.height / 2f
                val trackTop = cy - trackHeight / 2f

                // Track background
                drawRoundRect(
                    color = Color(0xFF332322),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                )

                // Active gradient fill
                val fillW = (size.width * barProgress).coerceAtLeast(6.dp.toPx())
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(CrimsonPrimary, AmberSecondary),
                    ),
                    topLeft = Offset(0f, trackTop),
                    size = Size(fillW, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                )

                // Glowing dot thumb
                val dotX = (size.width * barProgress).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
                drawCircle(
                    color = WarmWhiteGlow,
                    radius = 5.dp.toPx(),
                    center = Offset(dotX, cy),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val labels = if (isBreak) {
                    listOf("Inicio", "25%", "50%", "Fin")
                } else {
                    listOf("0m", "10m", "20m", "40m")
                }
                labels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Next Stage / Today Goal Pill Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isBreak) {
                    Text(
                        text = "Hoy en flujo: ${FlowCalculator.formatDurationHuman(todaySeconds)} / ${dailyGoalMinutes}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (stageSnapshot.nextStage != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Siguiente etapa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CrimsonContainer,
                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = stageSnapshot.nextStage.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = CrimsonBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WarmSagePill.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, WarmSageBright.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = FlowCalculator.formatTimer(stageSnapshot.secondsToNextStage),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmSageBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = "★ Flujo Profundo activo · Hoy ${FlowCalculator.formatDurationHuman(todaySeconds)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberSecondary,
                    )
                }
            }
        }
    }
}

private val WarmWhiteGlow = Color(0xFFFFEDE6)

@Composable
private fun StageNode(
    stage: FlowStage,
    isCompleted: Boolean,
    isCurrent: Boolean,
    progress: Float,
    percent: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isCurrent) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 3.5.dp.toPx()
                    val pad = stroke / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)

                    drawCircle(
                        color = Color(0xFF3E1C19),
                        radius = arcSize.width / 2f,
                    )
                    drawArc(
                        color = Color(0xFF5D2D29),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(CrimsonBright, AmberSecondary, CrimsonBright)),
                        startAngle = -90f,
                        sweepAngle = (360f * progress).coerceAtLeast(10f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = WarmWhiteGlow,
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = if (isCompleted) CrimsonPrimary else Color(0xFF281D1C),
                    border = if (isCompleted) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "${stage.title} completada",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = stage.stepNumber.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stage.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            color = if (isCurrent || isCompleted) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CircularTimerActionCluster(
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
                    color = CrimsonContainer,
                    border = BorderStroke(2.dp, CrimsonPrimary),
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
                            tint = CrimsonBright,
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
                // Pause / Resume side action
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

                // Main STOP circular button (matches screenshot)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = CrimsonContainer,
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
                                tint = CrimsonBright,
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

                // Log Distraction side action
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                                tint = AmberSecondary,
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
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(2.dp, AmberSecondary),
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
                                tint = AmberSecondary,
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
private fun CategoryAndTagPills(
    timerState: TimerUiState,
    customTags: List<String>,
    onSelectCategory: (FlowCategory) -> Unit,
    onSelectSubTag: (String) -> Unit,
    onOpenAddTag: () -> Unit,
) {
    val allTags = remember(timerState.category, customTags) {
        (timerState.category.defaultTags + customTags).distinct().take(6)
    }

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // General / All tag reset pill
        CategoryPillChip(
            label = "General",
            icon = Icons.Filled.AllInclusive,
            selected = timerState.subTag == "General",
            onClick = { onSelectSubTag("General") },
            modifier = Modifier.testTag("subtag_chip_General"),
        )

        // Work pill
        CategoryPillChip(
            label = FlowCategory.WORK.label,
            icon = Icons.Filled.Work,
            selected = timerState.category == FlowCategory.WORK,
            onClick = { onSelectCategory(FlowCategory.WORK) },
            modifier = Modifier.testTag("category_work_button"),
        )

        // Study pill
        CategoryPillChip(
            label = FlowCategory.STUDY.label,
            icon = Icons.Filled.School,
            selected = timerState.category == FlowCategory.STUDY,
            onClick = { onSelectCategory(FlowCategory.STUDY) },
            modifier = Modifier.testTag("category_study_button"),
        )

        // Extra sub-tags (excluding General which is already shown)
        allTags.filter { it != "General" }.forEach { tag ->
            CategoryPillChip(
                label = tag,
                icon = Icons.Filled.Tag,
                selected = timerState.subTag == tag,
                onClick = { onSelectSubTag(tag) },
                modifier = Modifier.testTag("subtag_chip_$tag"),
            )
        }

        // "+" button matching screenshot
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
        color = if (selected) CrimsonContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) CrimsonPrimary else MaterialTheme.colorScheme.outline,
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
                tint = if (selected) CrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) CrimsonBright else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun DistractionNotesCard(
    notes: List<String>,
    isBreak: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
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

@Composable
private fun ReflectionPhaseCard(
    timerState: TimerUiState,
    onQualityChange: (Int) -> Unit,
    onNotesChange: (String) -> Unit,
    onStartBreak: (Long?) -> Unit,
    onSaveWithoutBreak: () -> Unit,
    onDiscard: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = CrimsonContainer,
                border = BorderStroke(1.5.dp, CrimsonPrimary),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = CrimsonBright,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "¡Bloque completado!",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Enfocaste ${FlowCalculator.formatTimer(timerState.elapsedFocusSeconds)} en ${timerState.category.label} · ${timerState.subTag}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, AmberSecondary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Descanso proporcional (1:${timerState.breakRatioDivisor})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = FlowCalculator.formatTimer(timerState.earnedBreakSeconds),
                            style = MaterialTheme.typography.headlineLarge,
                            color = AmberSecondary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Coffee,
                        contentDescription = null,
                        tint = AmberSecondary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            AnimatedVisibility(visible = timerState.suggestLongBreak) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onStartBreak(1200L) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("start_long_break_button"),
                    ) {
                        Text("Acumulaste +90m seguidos · Tomar descanso largo (20:00)")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "¿Qué tan profundo fue tu flujo?",
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                (1..5).forEach { rating ->
                    val filled = rating <= timerState.reflectionQuality
                    IconButton(
                        onClick = { onQualityChange(rating) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quality_star_$rating"),
                    ) {
                        Icon(
                            imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Calidad $rating de 5",
                            tint = if (filled) AmberSecondary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = timerState.reflectionNotes,
                onValueChange = onNotesChange,
                label = { Text("Notas o aprendizajes del bloque (opcional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("reflection_notes_input"),
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = { onStartBreak(null) },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_earned_break_button"),
            ) {
                Icon(imageVector = Icons.Filled.Coffee, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Guardar e iniciar descanso (${FlowCalculator.formatTimer(timerState.earnedBreakSeconds)})")
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDiscard,
                    modifier = Modifier.testTag("discard_session_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }

                OutlinedButton(
                    onClick = onSaveWithoutBreak,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("save_without_break_button"),
                ) {
                    Text(stringResource(R.string.timer_skip_break))
                }
            }
        }
    }
}

@Composable
private fun TaskTitleDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tarea actual") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(80) },
                placeholder = { Text(stringResource(R.string.timer_task_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("task_title_input"),
            )
        },
        confirmButton = {
            Button(onClick = { onSave(text) }, modifier = Modifier.testTag("confirm_task_title")) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun CustomTagDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva etiqueta") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(24) },
                placeholder = { Text("Ej. Matemáticas, Backend, Inglés") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("custom_tag_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("confirm_custom_tag"),
            ) {
                Text("Agregar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun DistractionCaptureDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Anotar distracción") },
        text = {
            Column {
                Text(
                    text = "Estaciónala aquí para revisarla en tu descanso sin romper tu flujo actual.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(120) },
                    placeholder = { Text("Ej. Revisar correo, buscar tema X…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("distraction_note_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                modifier = Modifier.testTag("confirm_distraction_button"),
            ) {
                Text("Guardar y seguir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}

@Composable
private fun TimerSettingsSheet(
    preferences: FlowPreferences,
    onSelectRatio: (Int) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Ajustes de Flowmodoro",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Proporción de descanso (Trabajo ÷ Divisor)",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                Triple(4, "1:4", "Intenso (25%)"),
                Triple(5, "1:5", "Estándar (20%)"),
                Triple(6, "1:6", "Ligero (17%)"),
            ).forEach { (div, ratio, desc) ->
                val selected = preferences.breakRatioDivisor == div
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) CrimsonContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (selected) BorderStroke(1.5.dp, CrimsonPrimary) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectRatio(div) },
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = ratio,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) CrimsonBright else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Meta diaria de enfoque: ${preferences.dailyGoalMinutes} min (${preferences.dailyGoalMinutes / 60}h ${preferences.dailyGoalMinutes % 60}m)",
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = preferences.dailyGoalMinutes.toFloat(),
            onValueChange = { onUpdateDailyGoal(((it / 15f).toInt() * 15).coerceIn(30, 480)) },
            valueRange = 30f..480f,
            steps = 29,
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Vibración al terminar descanso", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = preferences.hapticOnBreakEnd,
                onCheckedChange = onToggleHaptic,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Sonido suave al terminar descanso", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = preferences.soundOnBreakEnd,
                onCheckedChange = onToggleSound,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onClose,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Listo")
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
