package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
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
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.FlowDatabase
import com.example.data.preferences.FlowPreferencesRepository
import com.example.data.preferences.TimerStateStore
import com.example.data.remote.FirestoreFlowSessionRepository
import com.example.data.repository.LocalSessionRepository
import com.example.data.repository.SessionRepository
import com.example.data.repository.SyncedSessionRepository
import com.example.service.AndroidTimerPlatformBridge
import com.example.service.TimerNotificationHelper
import com.example.ui.FlowmodoroViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MethodGuideScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.FlowmodoroTheme
import com.example.ui.theme.InkBlack
import com.example.util.BreakFeedbackPlayer
import com.example.util.SystemTimeSource
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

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
        TimerNotificationHelper.ensureChannels(applicationContext)
        enableEdgeToEdge()
        setContent {
            FlowmodoroTheme {
                AppNavigation()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        TimerNotificationHelper.cancelReflectionReadyNotification(applicationContext)
    }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { FlowPreferencesRepository(context.applicationContext) }
    val prefsOrNull by prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = null)
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val prefs = prefsOrNull

    when {
        user != null -> {
            key(user.uid) {
                FlowmodoroApp(
                    currentUserId = user.uid,
                    userEmail = user.email,
                    prefsRepo = prefsRepo,
                    onAuthChanged = { currentUser = Firebase.auth.currentUser },
                )
            }
        }
        prefs == null -> {
            Box(modifier = Modifier.fillMaxSize().background(InkBlack))
        }
        prefs.skipSignIn -> {
            key("local_mode") {
                FlowmodoroApp(
                    currentUserId = null,
                    userEmail = null,
                    prefsRepo = prefsRepo,
                    onAuthChanged = { currentUser = Firebase.auth.currentUser },
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    scope.launch { prefsRepo.setSkipSignIn(false) }
                    currentUser = Firebase.auth.currentUser
                },
                onSkipSignIn = {
                    scope.launch { prefsRepo.setSkipSignIn(true) }
                },
            )
        }
    }
}

@Composable
fun FlowmodoroApp(
    currentUserId: String?,
    userEmail: String?,
    prefsRepo: FlowPreferencesRepository,
    onAuthChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FlowmodoroViewModel = viewModel(
        key = currentUserId ?: "local_mode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val localDao = FlowDatabase.getInstance(app).flowSessionDao()
                val sessionRepository: SessionRepository = if (currentUserId != null) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    SyncedSessionRepository(
                        userId = currentUserId,
                        localDao = localDao,
                        remoteSync = FirestoreFlowSessionRepository(FirebaseFirestore.getInstance(databaseId)),
                    )
                } else {
                    LocalSessionRepository(localDao)
                }
                val timerStateStore = TimerStateStore(app, SystemTimeSource)
                val timerBridge = AndroidTimerPlatformBridge(app, SystemTimeSource)
                val feedbackPlayer = BreakFeedbackPlayer(app)
                FlowmodoroViewModel(
                    sessionRepository = sessionRepository,
                    preferencesRepository = prefsRepo,
                    timerStateStore = timerStateStore,
                    timerBridge = timerBridge,
                    feedbackPlayer = feedbackPlayer,
                    timeSource = SystemTimeSource,
                )
            }
        },
    )

    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val sessionsUiState by viewModel.sessionsUiState.collectAsStateWithLifecycle()
    val statsPeriod by viewModel.statsPeriod.collectAsStateWithLifecycle()
    val statsSummary by viewModel.statsSummary.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val historySearch by viewModel.historySearch.collectAsStateWithLifecycle()
    val filteredSessions by viewModel.filteredSessions.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val rememberedCustomTags by viewModel.rememberedCustomTags.collectAsStateWithLifecycle()
    val rememberedLocations by viewModel.rememberedLocations.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(FlowTab.TIMER) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(timerState.snackbarMessage) {
        val msg = timerState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(sessionsUiState) {
        val err = sessionsUiState as? UiState.Error
        if (err != null) {
            snackbarHostState.showSnackbar(err.message)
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
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = BlueBellContainer,
                                    selectedIconColor = BlueBellBright,
                                    selectedTextColor = BlueBellBright,
                                ),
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
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = BlueBellContainer,
                                    selectedIconColor = BlueBellBright,
                                    selectedTextColor = BlueBellBright,
                                ),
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
                            customTags = rememberedCustomTags,
                            rememberedLocations = rememberedLocations,
                            isSignedIn = currentUserId != null,
                            userEmail = userEmail,
                            onConnectGoogle = {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        scope.launch {
                                            prefsRepo.setSkipSignIn(false)
                                            onAuthChanged()
                                        }
                                    },
                                    onAuthError = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    scope = scope,
                                )
                            },
                            onSignOut = {
                                scope.launch { prefsRepo.setSkipSignIn(false) }
                                signOutFromGoogle(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onAuthChanged,
                                )
                            },
                            onTaskTitleChange = viewModel::updateTaskTitle,
                            onSelectCategory = viewModel::selectCategory,
                            onSelectSubTag = viewModel::selectSubTag,
                            onAddCustomTag = viewModel::addCustomTag,
                            onRemoveCustomTag = viewModel::removeCustomTag,
                            onSelectRatioDivisor = viewModel::setBreakRatioDivisor,
                            onSelectTimerAnimation = viewModel::setTimerAnimation,
                            onStartFlow = viewModel::startFlow,
                            onPauseFlow = viewModel::pauseFlow,
                            onResumeFlow = viewModel::resumeFlow,
                            onFinishFlow = viewModel::finishFlowToReflection,
                            onLogDistraction = viewModel::logDistraction,
                            onUpdateReflectionQuality = viewModel::updateReflectionQuality,
                            onUpdateReflectionNotes = viewModel::updateReflectionNotes,
                            onUpdateReflectionLocation = viewModel::updateReflectionLocation,
                            onAddCustomLocation = viewModel::addCustomLocation,
                            onRemoveCustomLocation = viewModel::removeCustomLocation,
                            onStartBreak = viewModel::saveAndStartBreak,
                            onSaveWithoutBreak = viewModel::saveWithoutBreak,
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
                            customTags = rememberedCustomTags,
                            rememberedLocations = rememberedLocations,
                            lastLocation = preferences.lastLocation,
                            isSignedIn = currentUserId != null,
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
