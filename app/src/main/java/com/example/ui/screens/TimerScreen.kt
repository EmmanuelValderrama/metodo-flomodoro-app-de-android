package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.preferences.FlowPreferences
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowStatsSummary
import com.example.service.BreakAlarmScheduler
import com.example.service.TimerNotificationHelper
import com.example.ui.TimerPhase
import com.example.ui.TimerUiState
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer

@OptIn(ExperimentalMaterial3Api::class)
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
