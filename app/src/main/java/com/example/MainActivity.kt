package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.FlowDatabase
import com.example.data.preferences.FlowPreferencesRepository
import com.example.data.repository.FlowSessionRepository
import com.example.ui.FlowmodoroViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MethodGuideScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.FlowmodoroTheme
import com.example.util.BreakFeedbackPlayer

enum class FlowTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    TIMER(R.string.nav_timer, Icons.Filled.Timer, Icons.Outlined.Timer, "tab_timer"),
    STATS(R.string.nav_stats, Icons.Filled.Analytics, Icons.Outlined.Analytics, "tab_stats"),
    HISTORY(R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "tab_history"),
    METHOD(R.string.nav_method, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "tab_method"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FlowmodoroTheme {
                FlowmodoroApp()
            }
        }
    }
}

@Composable
fun FlowmodoroApp() {
    val viewModel: FlowmodoroViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FlowDatabase.getInstance(app)
                val sessionRepo = FlowSessionRepository(db.flowSessionDao())
                val prefsRepo = FlowPreferencesRepository(app)
                val feedbackPlayer = BreakFeedbackPlayer(app)
                FlowmodoroViewModel(sessionRepo, prefsRepo, feedbackPlayer)
            }
        },
    )

    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val statsPeriod by viewModel.statsPeriod.collectAsStateWithLifecycle()
    val statsSummary by viewModel.statsSummary.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val historySearch by viewModel.historySearch.collectAsStateWithLifecycle()
    val filteredSessions by viewModel.filteredSessions.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(FlowTab.TIMER) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(timerState.snackbarMessage) {
        val msg = timerState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (currentTab != FlowTab.TIMER) {
        BackHandler { currentTab = FlowTab.TIMER }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        FlowTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes),
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        FlowTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes),
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        FlowTab.TIMER -> TimerScreen(
                            timerState = timerState,
                            statsSummary = statsSummary,
                            preferences = preferences,
                            onTaskTitleChange = viewModel::updateTaskTitle,
                            onSelectCategory = viewModel::selectCategory,
                            onSelectSubTag = viewModel::selectSubTag,
                            onAddCustomTag = viewModel::addCustomTag,
                            onSelectRatioDivisor = viewModel::setBreakRatioDivisor,
                            onStartFlow = viewModel::startFlow,
                            onPauseFlow = viewModel::pauseFlow,
                            onResumeFlow = viewModel::resumeFlow,
                            onFinishFlow = viewModel::finishFlowToReflection,
                            onLogDistraction = viewModel::logDistraction,
                            onUpdateReflectionQuality = viewModel::updateReflectionQuality,
                            onUpdateReflectionNotes = viewModel::updateReflectionNotes,
                            onStartBreak = viewModel::saveAndStartBreak,
                            onSaveWithoutBreak = viewModel::saveWithoutBreak,
                            onDiscardSession = viewModel::discardCurrentSession,
                            onExtendBreak = viewModel::extendBreakTwoMinutes,
                            onFinishBreak = viewModel::finishBreakAndReturnIdle,
                            onUpdateDailyGoal = viewModel::setDailyGoalMinutes,
                            onToggleHaptic = viewModel::setHapticOnBreakEnd,
                            onToggleSound = viewModel::setSoundOnBreakEnd,
                        )

                        FlowTab.STATS -> StatsScreen(
                            statsSummary = statsSummary,
                            selectedPeriod = statsPeriod,
                            onSelectPeriod = viewModel::setStatsPeriod,
                            onNavigateToTimer = { currentTab = FlowTab.TIMER },
                        )

                        FlowTab.HISTORY -> HistoryScreen(
                            sessions = filteredSessions,
                            selectedFilter = historyFilter,
                            searchQuery = historySearch,
                            breakRatioDivisor = preferences.breakRatioDivisor,
                            onSelectFilter = viewModel::setHistoryFilter,
                            onSearchChange = viewModel::setHistorySearch,
                            onAddManualSession = viewModel::addManualSession,
                            onDeleteSession = viewModel::deleteSession,
                        )

                        FlowTab.METHOD -> MethodGuideScreen(
                            currentRatioDivisor = preferences.breakRatioDivisor,
                        )
                    }
                }
            }
        }
    }
}
