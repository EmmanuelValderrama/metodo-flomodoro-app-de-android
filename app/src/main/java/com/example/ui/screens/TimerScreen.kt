package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.preferences.FlowPreferences
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowStage
import com.example.domain.FlowStageSnapshot
import com.example.domain.FlowStatsSummary
import com.example.service.BreakAlarmScheduler
import com.example.service.TimerNotificationHelper
import com.example.ui.TimerPhase
import com.example.ui.TimerUiState
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.BurgundyContainer
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkBorder
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer
import com.example.ui.theme.PaleSkyBright
import com.example.ui.theme.StageCardBottom
import com.example.ui.theme.StageCardMidGlow
import com.example.ui.theme.StageCardTopGlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    timerState: TimerUiState,
    statsSummary: FlowStatsSummary,
    preferences: FlowPreferences,
    customTags: List<String>,
    isSignedIn: Boolean,
    userEmail: String?,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onTaskTitleChange: (String) -> Unit,
    onSelectCategory: (FlowCategory) -> Unit,
    onSelectSubTag: (String) -> Unit,
    onAddCustomTag: (String) -> Unit,
    onRemoveCustomTag: (String) -> Unit,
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showDistractionDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var showCustomTagDialog by remember { mutableStateOf(false) }
    var requestedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(TimerNotificationHelper.hasNotificationPermission(context))
    }
    var hasExactAlarmPermission by remember {
        mutableStateOf(BreakAlarmScheduler.canScheduleExactAlarms(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = TimerNotificationHelper.hasNotificationPermission(context)
                hasExactAlarmPermission = BreakAlarmScheduler.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    }

    val handleStartFlow: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotificationPermission &&
            !requestedNotificationOnce
        ) {
            requestedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onStartFlow()
    }

    val stageSnapshot = remember(timerState.elapsedFocusSeconds) {
        FlowCalculator.computeFlowStage(timerState.elapsedFocusSeconds)
    }

    val isBreak = timerState.phase == TimerPhase.BREAK
    val activeAccent = if (isBreak) NeonIce else BlueBell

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
                        FlowStagesHeaderCard(
                            timerState = timerState,
                            stageSnapshot = stageSnapshot,
                            streakDays = statsSummary.currentStreakDays,
                            todaySeconds = statsSummary.todayFocusSeconds,
                            dailyGoalMinutes = preferences.dailyGoalMinutes,
                            onOpenSettings = { showSettingsSheet = true },
                        )

                        Spacer(modifier = Modifier.height(28.dp))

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
                                    BlueBellBright
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar tarea",
                                tint = BlueBellBright.copy(alpha = 0.75f),
                                modifier = Modifier.size(14.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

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
                                color = if (isBreak) NeonIceContainer else BlueBellContainer,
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
                                        color = if (isBreak) NeonIce else BlueBellBright,
                                    )
                                }
                            }

                            if (!isBreak && timerState.elapsedFocusSeconds > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = NeonIceContainer.copy(alpha = 0.85f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Coffee,
                                            contentDescription = null,
                                            tint = NeonIce,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = FlowCalculator.formatTimer(timerState.earnedBreakSeconds),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = NeonIce,
                                            modifier = Modifier.testTag("earned_break_preview"),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(30.dp))

                        CircularTimerActionCluster(
                            timerState = timerState,
                            accentColor = activeAccent,
                            onStartFlow = handleStartFlow,
                            onPauseFlow = onPauseFlow,
                            onResumeFlow = onResumeFlow,
                            onFinishFlow = onFinishFlow,
                            onOpenDistractionDialog = { showDistractionDialog = true },
                            onExtendBreak = onExtendBreak,
                            onFinishBreak = onFinishBreak,
                        )

                        Spacer(modifier = Modifier.height(28.dp))

                        if (!isBreak) {
                            CategoryAndTagPills(
                                timerState = timerState,
                                customTags = customTags,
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
            savedCustomTags = customTags,
            onDismiss = { showCustomTagDialog = false },
            onSelectExisting = { tag ->
                onSelectSubTag(tag)
                showCustomTagDialog = false
            },
            onRemoveTag = onRemoveCustomTag,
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
                isSignedIn = isSignedIn,
                userEmail = userEmail,
                hasNotificationPermission = hasNotificationPermission,
                hasExactAlarmPermission = hasExactAlarmPermission,
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (!requestedNotificationOnce) {
                            requestedNotificationOnce = true
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    }
                },
                onRequestExactAlarm = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                },
                onConnectGoogle = {
                    showSettingsSheet = false
                    onConnectGoogle()
                },
                onSignOut = {
                    showSettingsSheet = false
                    onSignOut()
                },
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
            StageCardTopGlow.copy(alpha = if (isFlowing) glowPulse else 0.92f),
            StageCardMidGlow,
            StageCardBottom,
        ),
    )

    Surface(
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
                            .background(if (isBreak) NeonIce else BlueBellBright),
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
                            color = BurgundyContainer,
                            border = BorderStroke(1.dp, BurgundyBright.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = "Racha",
                                    tint = BurgundyBright,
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
                            contentDescription = "Ajustes y cuenta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                                    if (isCompleted) BlueBell else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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

                drawRoundRect(
                    color = InkSurfaceElevated,
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                )

                val fillW = (size.width * barProgress).coerceAtLeast(6.dp.toPx())
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(BlueBell, NeonIce),
                    ),
                    topLeft = Offset(0f, trackTop),
                    size = Size(fillW, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                )

                val dotX = (size.width * barProgress).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
                drawCircle(
                    color = PaleSkyBright,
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
                        color = BlueBellContainer,
                        border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = stageSnapshot.nextStage.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = BlueBellBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NeonIceContainer,
                        border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = FlowCalculator.formatTimer(stageSnapshot.secondsToNextStage),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = NeonIce,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = "★ Flujo Profundo activo · Hoy ${FlowCalculator.formatDurationHuman(todaySeconds)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonIce,
                    )
                }
            }
        }
    }
}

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
                        color = BlueBellContainer,
                        radius = arcSize.width / 2f,
                    )
                    drawArc(
                        color = InkBorder,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(BlueBellBright, NeonIce, BlueBellBright)),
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
                    color = PaleSkyBright,
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = if (isCompleted) BlueBell else InkSurfaceElevated,
                    border = if (isCompleted) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "${stage.title} completada",
                                tint = InkBlack,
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
private fun CategoryAndTagPills(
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
private fun DistractionNotesCard(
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
                color = BlueBellContainer,
                border = BorderStroke(1.5.dp, BlueBell),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = BlueBellBright,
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
                color = NeonIceContainer,
                border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.45f)),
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
                            color = NeonIce,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Coffee,
                        contentDescription = null,
                        tint = NeonIce,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            AnimatedVisibility(visible = timerState.suggestLongBreak) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onStartBreak(1200L) },
                        enabled = !timerState.isSavingSession,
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
                            tint = if (filled) NeonIce else MaterialTheme.colorScheme.outline,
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
                enabled = !timerState.isSavingSession,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueBell,
                    contentColor = InkBlack,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_earned_break_button"),
            ) {
                Icon(imageVector = Icons.Filled.Coffee, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (timerState.isSavingSession) {
                        "Guardando…"
                    } else {
                        "Guardar e iniciar descanso (${FlowCalculator.formatTimer(timerState.earnedBreakSeconds)})"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDiscard,
                    enabled = !timerState.isSavingSession,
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
                    enabled = !timerState.isSavingSession,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomTagDialog(
    savedCustomTags: List<String>,
    onDismiss: () -> Unit,
    onSelectExisting: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva etiqueta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(24) },
                    placeholder = { Text("Ej. Matemáticas, Backend, Inglés") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tag_input"),
                )
                if (savedCustomTags.isNotEmpty()) {
                    Text(
                        text = "Tus etiquetas guardadas:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        savedCustomTags.forEach { saved ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = BlueBellContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.5f)),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                ) {
                                    Text(
                                        text = saved,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BlueBellBright,
                                        modifier = Modifier
                                            .clickable { onSelectExisting(saved) }
                                            .padding(end = 4.dp),
                                    )
                                    IconButton(
                                        onClick = { onRemoveTag(saved) },
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Quitar $saved",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
    isSignedIn: Boolean,
    userEmail: String?,
    hasNotificationPermission: Boolean,
    hasExactAlarmPermission: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSelectRatio: (Int) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Ajustes y Cuenta",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Account status card: Google connected OR local guest mode with optional Google connect
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BlueBellContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = null,
                        tint = if (isSignedIn) NeonIce else BlueBellBright,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isSignedIn) "Conectado con Google" else "Modo local (sin cuenta)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSignedIn) NeonIce else BlueBellBright,
                        )
                        Text(
                            text = if (isSignedIn) {
                                userEmail?.ifBlank { "Cuenta activa" } ?: "Cuenta activa"
                            } else {
                                "Guardado solo en este dispositivo"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isSignedIn) {
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = BurgundyBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salir", color = BurgundyBright)
                    }
                } else {
                    TextButton(
                        onClick = onConnectGoogle,
                        modifier = Modifier.testTag("connect_google_button"),
                    ) {
                        Text("Conectar", color = NeonIce, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(14.dp))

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
                    color = if (selected) BlueBellContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (selected) BorderStroke(1.5.dp, BlueBell) else null,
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
                            color = if (selected) BlueBellBright else MaterialTheme.colorScheme.onSurface,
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

        Spacer(modifier = Modifier.height(10.dp))

        // Background timer reliability card (Notifications & Exact Alarm)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (hasNotificationPermission && hasExactAlarmPermission) {
                NeonIceContainer.copy(alpha = 0.55f)
            } else {
                BurgundyContainer.copy(alpha = 0.45f)
            },
            border = BorderStroke(
                1.dp,
                if (hasNotificationPermission && hasExactAlarmPermission) {
                    NeonIce.copy(alpha = 0.45f)
                } else {
                    BurgundyBright.copy(alpha = 0.5f)
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (hasNotificationPermission) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Filled.Alarm
                        },
                        contentDescription = null,
                        tint = if (hasNotificationPermission && hasExactAlarmPermission) NeonIce else BurgundyBright,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Temporizador en segundo plano",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Text(
                    text = when {
                        !hasNotificationPermission -> "Activa las notificaciones para ver el cronómetro en la barra y recibir el aviso de fin de descanso."
                        !hasExactAlarmPermission -> "Permite alarmas exactas para que el fin de descanso suene puntual con la pantalla apagada."
                        else -> "Notificación persistente y alarma puntual activas incluso con el teléfono bloqueado."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!hasNotificationPermission || !hasExactAlarmPermission) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasNotificationPermission) {
                            OutlinedButton(
                                onClick = onRequestNotifications,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("request_notifications_button"),
                            ) {
                                Text("Activar notificaciones")
                            }
                        }
                        if (!hasExactAlarmPermission) {
                            OutlinedButton(
                                onClick = onRequestExactAlarm,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("request_exact_alarm_button"),
                            ) {
                                Text("Alarmas exactas")
                            }
                        }
                    }
                }
            }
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
