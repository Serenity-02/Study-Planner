package com.example.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.StudyAiRepository
import com.example.data.StudyRepository
import com.example.model.UserProfile
import com.example.ui.components.ChatDisplayMessage
import com.example.ui.components.HelplineChatSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FocusSessionScreen
import com.example.ui.screens.HistoryAnalyticsScreen
import com.example.ui.screens.MakeProfileScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.SettingsLegalScreen
import com.example.ui.screens.SubjectsScreen
import com.example.ui.theme.StudyPlannerTheme
import com.example.viewmodel.DataState
import com.example.viewmodel.StudyViewModel
import kotlinx.coroutines.flow.map

enum class AppTab(val route: String, val label: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "Home", Icons.Filled.Home),
    SUBJECTS("subjects", "Subjects", Icons.Filled.Book),
    PLANNER("planner", "Planner", Icons.Filled.CalendarMonth),
    FOCUS("focus", "Focus", Icons.Filled.Lock),
    ANALYTICS("analytics", "History", Icons.Filled.Analytics),
    SETTINGS("settings", "Settings", Icons.Filled.Settings)
}

private sealed interface ProfileGateState {
    data object Loading : ProfileGateState
    data class Ready(val profile: UserProfile?) : ProfileGateState
}

@Composable
fun StudyPlannerApp() {
    val context = LocalContext.current
    val repository = remember(context) { StudyRepository(context.applicationContext) }
    val gateState by remember(repository) {
        repository.observeProfile().map<UserProfile?, ProfileGateState> { ProfileGateState.Ready(it) }
    }.collectAsStateWithLifecycle(initialValue = ProfileGateState.Loading)

    when (val state = gateState) {
        is ProfileGateState.Loading -> {
            StudyPlannerTheme {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        is ProfileGateState.Ready -> {
            val profile = state.profile
            if (profile == null || !profile.isLoggedIn) {
                StudyPlannerTheme {
                    MakeProfileScreen(
                        existingProfile = profile,
                        onUnlockProfile = { credentialInput ->
                            repository.unlockExistingProfile(credentialInput)
                        },
                        onSaveProfile = { name, phone, gmail, country, dpPath ->
                            repository.saveLocalProfile(
                                displayName = name,
                                phone = phone,
                                gmail = gmail,
                                country = country,
                                dpPath = dpPath
                            )
                        }
                    )
                }
            } else {
                MainStudyPlannerShell(repository = repository)
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun MainStudyPlannerShell(repository: StudyRepository) {
    val context = LocalContext.current

    val vm: StudyViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                StudyViewModel(
                    repository = repository,
                    aiRepository = StudyAiRepository()
                )
            }
        }
    )

    val summary by vm.dashboardSummary.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val subjectsState by vm.subjectsState.collectAsStateWithLifecycle()
    val topicsState by vm.topicsState.collectAsStateWithLifecycle()
    val slotsState by vm.slotsState.collectAsStateWithLifecycle()
    val coveredState by vm.coveredItemsState.collectAsStateWithLifecycle()
    val chatMessagesState by vm.chatMessagesState.collectAsStateWithLifecycle()
    val focusState by vm.focusState.collectAsStateWithLifecycle()
    val extractionState by vm.extractionState.collectAsStateWithLifecycle()
    val chatUiState by vm.chatUiState.collectAsStateWithLifecycle()
    val diagnosticState by vm.diagnosticState.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Ready)?.data
    val subjects = (subjectsState as? DataState.Ready)?.data.orEmpty()
    val topics = (topicsState as? DataState.Ready)?.data.orEmpty()
    val slots = (slotsState as? DataState.Ready)?.data.orEmpty()
    val covered = (coveredState as? DataState.Ready)?.data.orEmpty()
    val chatMessages = (chatMessagesState as? DataState.Ready)?.data.orEmpty()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    LaunchedEffect(Unit) {
        vm.startReminderWatcher(context)
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    var preselectedTopicId by remember { mutableStateOf<String?>(null) }
    var preselectedSlotId by remember { mutableStateOf<String?>(null) }
    var preselectedDuration by remember { mutableStateOf<Int?>(null) }
    var showChatSheet by remember { mutableStateOf(false) }

    val isFocusLockRunning = focusState.activeSession != null

    fun navigateToTab(tab: AppTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Automatically route to Focus screen if an active Focus Lock session resumes
    LaunchedEffect(isFocusLockRunning) {
        if (isFocusLockRunning && currentDest?.route != AppTab.FOCUS.route) {
            navigateToTab(AppTab.FOCUS)
        }
    }

    StudyPlannerTheme(darkThemePreference = profile?.darkModePreference ?: "system") {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !isFocusLockRunning) {
                        NavigationBar {
                            AppTab.entries.forEach { tab ->
                                val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (!isFocusLockRunning) {
                        FloatingActionButton(
                            onClick = { showChatSheet = true },
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.testTag("floating_helpline_fab")
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = "Open Helpline Chatbot")
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && !isFocusLockRunning) {
                        NavigationRail {
                            AppTab.entries.forEach { tab ->
                                val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppTab.DASHBOARD.route,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(AppTab.DASHBOARD.route) {
                            DashboardScreen(
                                summary = summary,
                                onStartNow = { topicId, slotId, dur ->
                                    preselectedTopicId = topicId
                                    preselectedSlotId = slotId
                                    preselectedDuration = dur
                                    navigateToTab(AppTab.FOCUS)
                                },
                                onGoToPlanner = { navigateToTab(AppTab.PLANNER) },
                                onGoToSubjects = { navigateToTab(AppTab.SUBJECTS) },
                                onOpenHelpline = { showChatSheet = true }
                            )
                        }

                        composable(AppTab.SUBJECTS.route) {
                            SubjectsScreen(
                                subjects = subjects,
                                topics = topics,
                                extractionState = extractionState,
                                onAddSubject = vm::addSubject,
                                onDeleteSubject = vm::deleteSubject,
                                onAddTopic = vm::addTopic,
                                onUpdateTopicStatus = vm::updateTopicStatus,
                                onDeleteTopic = vm::deleteTopic,
                                onPickFileForExtraction = { uri, subjName ->
                                    vm.parseAndExtractTopicsFromUri(context, uri, subjName)
                                },
                                onExtractPastedText = { txt, subjName ->
                                    vm.extractTopicsFromRawText(txt, subjName)
                                },
                                onToggleDraftSelected = vm::toggleDraftSelection,
                                onUpdateDraftTitle = vm::updateDraftTitle,
                                onSaveExtractedDrafts = vm::saveExtractedDrafts,
                                onClearExtraction = vm::clearExtraction,
                                onStartTopicSession = { topic ->
                                    preselectedTopicId = topic.id
                                    preselectedSlotId = null
                                    preselectedDuration = topic.estMinutes.toInt().coerceIn(5, 240)
                                    navigateToTab(AppTab.FOCUS)
                                },
                                onOpenHelpline = { showChatSheet = true }
                            )
                        }

                        composable(AppTab.PLANNER.route) {
                            PlannerScreen(
                                subjects = subjects,
                                topics = topics,
                                slots = slots,
                                onAddSlot = vm::addPlannerSlot,
                                onDeleteSlot = vm::deletePlannerSlot,
                                onStartSlot = { slot ->
                                    preselectedTopicId = slot.topicId
                                    preselectedSlotId = slot.id
                                    preselectedDuration = (slot.endMinute - slot.startMinute).toInt().coerceIn(5, 240)
                                    navigateToTab(AppTab.FOCUS)
                                },
                                onOpenHelpline = { showChatSheet = true }
                            )
                        }

                        composable(AppTab.FOCUS.route) {
                            FocusSessionScreen(
                                topics = topics,
                                coveredItems = covered,
                                focusState = focusState,
                                defaultDurationMin = (profile?.defaultDurationMin ?: 25L).toInt(),
                                preselectedTopicId = preselectedTopicId,
                                preselectedSlotId = preselectedSlotId,
                                preselectedDurationMin = preselectedDuration,
                                onStartSession = { topic, slotId, dur, note ->
                                    vm.startFocusSession(context, topic, slotId, dur, note)
                                },
                                onEnsureTimerRunning = { vm.ensureTimerRunning(context) },
                                onRecordAppLeave = vm::recordAppLeave,
                                onUpdateQuickNote = vm::updateQuickNote,
                                onSaveQuickNote = vm::saveQuickNote,
                                onStopAlarm = vm::stopCompletionAlarm,
                                onUpdateCompletionFields = vm::updateCompletionFields,
                                onSubmitCompletion = vm::submitCompletionSummary,
                                onBeginEmergencyExit = vm::beginEmergencyExit,
                                onUpdateExitReason = vm::updateExitReason,
                                onSubmitPuzzleAnswer = { ans -> vm.submitPuzzleAnswer(ans, context) },
                                onReportPuzzleQuestion = vm::reportCurrentQuestion,
                                onDismissEmergencyPuzzle = vm::dismissEmergencyPuzzle,
                                onOpenHelpline = { showChatSheet = true },
                                onGoToSubjects = { navigateToTab(AppTab.SUBJECTS) }
                            )
                        }

                        composable(AppTab.ANALYTICS.route) {
                            HistoryAnalyticsScreen(
                                summary = summary,
                                diagnosticState = diagnosticState,
                                onRunDeepDiagnostic = vm::runDeepStudyDiagnostic,
                                onOpenHelpline = { showChatSheet = true }
                            )
                        }

                        composable(AppTab.SETTINGS.route) {
                            SettingsLegalScreen(
                                profile = profile,
                                onSaveSettings = vm::updateSettings,
                                onBuildExportJson = vm::buildExportJson,
                                onLogout = vm::logoutAuthorisedUser,
                                onDeleteAllData = vm::deleteAllData,
                                onOpenHelpline = { showChatSheet = true }
                            )
                        }
                    }
                }
            }

            if (showChatSheet) {
                val displayList = if (chatMessages.isEmpty()) {
                    listOf(
                        ChatDisplayMessage(
                            role = "model",
                            content = "Welcome to STUDY PLANNER Helpline & Study AI! Ask how any feature works, switch to Deep Thinking or Web Grounded search, or use Live Voice.",
                            modelUsed = StudyAiRepository.MODEL_HYDROGEN
                        )
                    )
                } else {
                    chatMessages.map { ChatDisplayMessage(it.role, it.content, it.modelUsed) }
                }

                HelplineChatSheet(
                    messages = displayList,
                    chatUiState = chatUiState,
                    onSelectMode = vm::setChatMode,
                    onSendMessage = vm::sendChatMessage,
                    onToggleVoice = vm::toggleLiveVoiceSession,
                    onClearHistory = vm::clearChatHistory,
                    onDismiss = {
                        vm.stopLiveVoiceSession()
                        showChatSheet = false
                    }
                )
            }
        }
    }
}
