package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneLocked
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.CoveredItem
import com.example.model.Topic
import com.example.ui.components.BrandedFooter
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.FocusLockCard
import com.example.ui.theme.TealBright
import com.example.ui.theme.TimerDisplayStyle
import com.example.viewmodel.FocusLockUiState
import com.example.viewmodel.formatCountdown

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusSessionScreen(
    topics: List<Topic>,
    coveredItems: List<CoveredItem>,
    focusState: FocusLockUiState,
    defaultDurationMin: Int,
    preselectedTopicId: String?,
    preselectedSlotId: String?,
    preselectedDurationMin: Int?,
    onStartSession: (Topic, String?, Int, String) -> Unit,
    onEnsureTimerRunning: () -> Unit,
    onRecordAppLeave: () -> Unit,
    onUpdateQuickNote: (String) -> Unit,
    onSaveQuickNote: () -> Unit,
    onStopAlarm: () -> Unit,
    onUpdateCompletionFields: (String, Boolean) -> Unit,
    onSubmitCompletion: () -> Unit,
    onBeginEmergencyExit: (List<Topic>, List<CoveredItem>) -> Unit,
    onUpdateExitReason: (String) -> Unit,
    onSubmitPuzzleAnswer: (String) -> Unit,
    onReportPuzzleQuestion: () -> Unit,
    onDismissEmergencyPuzzle: () -> Unit,
    onOpenHelpline: () -> Unit,
    onGoToTopics: () -> Unit,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val activeSession = focusState.activeSession

    if (activeSession == null) {
        StartSessionSetupContent(
            topics = topics,
            defaultDurationMin = preselectedDurationMin ?: defaultDurationMin,
            preselectedTopicId = preselectedTopicId,
            onStartSession = { topic, dur, note ->
                onStartSession(topic, preselectedSlotId, dur, note)
            },
            onPinAppRequested = {
                try {
                    activity?.startLockTask()
                } catch (_: Exception) {
                }
            },
            onGoToTopics = onGoToTopics,
            onBack = onBack,
            onOpenHelpline = onOpenHelpline
        )
        return
    }

    // Active Focus Lock Mode
    LaunchedEffect(activeSession.id) {
        onEnsureTimerRunning()
    }

    // Enter Full-Screen Blackout + Keep Screen Awake + Auto-Request Screen Pinning
    DisposableEffect(activeSession.id) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        try {
            activity?.startLockTask()
        } catch (_: Exception) {
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            try {
                activity?.stopLockTask()
            } catch (_: Exception) {
            }
        }
    }

    // Detect leaving the app (ON_STOP)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, activeSession.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                onRecordAppLeave()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var backNotice by remember { mutableStateOf(false) }
    BackHandler(enabled = true) {
        backNotice = true
    }

    var showExitConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                color = TealBright.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = TealBright, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SCREEN-OFF LOCKOUT ACTIVE", color = TealBright, style = MaterialTheme.typography.labelLarge)
                }
            }

            Text(
                text = activeSession.topicTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Phone is locked to this study session until the timer finishes.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9EA5BF),
                textAlign = TextAlign.Center
            )

            Text(
                text = formatCountdown(focusState.remainingMillis),
                style = TimerDisplayStyle,
                color = Color.White,
                modifier = Modifier.testTag("focus_countdown_text")
            )

            Surface(
                color = if (activeSession.tabLeaveCount > 0) AmberWarning.copy(alpha = 0.18f) else FocusLockCard,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "You left the app ${activeSession.tabLeaveCount} time(s) during this session",
                    color = if (activeSession.tabLeaveCount > 0) AmberWarning else Color(0xFFA9B0CC),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            if (backNotice) {
                Text(
                    text = "Back button and navigation are locked. Use Emergency Exit below if you must leave early.",
                    color = AmberWarning,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }

            // Quick covered note
            Card(
                colors = CardDefaults.cardColors(containerColor = FocusLockCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Subtopics Covered So Far (feeds Emergency Exit puzzles)",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                    OutlinedTextField(
                        value = focusState.quickNote,
                        onValueChange = onUpdateQuickNote,
                        placeholder = { Text("e.g., Eigenvalues, Characteristic polynomial") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("focus_quick_note_input")
                    )
                    OutlinedButton(
                        onClick = onSaveQuickNote,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Note", color = TealBright)
                    }
                }
            }

            if (focusState.alarmRinging) {
                Button(
                    onClick = onStopAlarm,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("stop_alarm_button")
                ) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("STOP ALARM", style = MaterialTheme.typography.titleMedium)
                }
            }

            OutlinedButton(
                onClick = { showExitConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("emergency_exit_button")
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarning)
                Spacer(Modifier.width(8.dp))
                Text("Emergency Exit (Requires 3-Puzzle Unlock)", color = AmberWarning)
            }

            Text(
                text = "In a real emergency, you can still access emergency calls via your device power or lock-screen controls.",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8C93B0),
                textAlign = TextAlign.Center
            )
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarning) },
            title = { Text("Leave Focus Lock Early?") },
            text = {
                Text("To unlock early, you must answer 3 short study puzzles generated from what you covered. Your early exit will also be logged.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onBeginEmergencyExit(topics, coveredItems)
                    },
                    modifier = Modifier.testTag("confirm_emergency_exit_button")
                ) { Text("Start 3-Puzzle Unlock") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Keep Studying") }
            }
        )
    }

    if (focusState.puzzleState.active) {
        EmergencyPuzzleDialog(
            focusState = focusState,
            onUpdateExitReason = onUpdateExitReason,
            onSubmitAnswer = onSubmitPuzzleAnswer,
            onReportQuestion = onReportPuzzleQuestion,
            onDismiss = onDismissEmergencyPuzzle
        )
    }

    if (focusState.showCompletionSheet) {
        CompletionSummaryDialog(
            focusState = focusState,
            onStopAlarm = onStopAlarm,
            onUpdateFields = onUpdateCompletionFields,
            onSubmit = onSubmitCompletion
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartSessionSetupContent(
    topics: List<Topic>,
    defaultDurationMin: Int,
    preselectedTopicId: String?,
    onStartSession: (Topic, Int, String) -> Unit,
    onPinAppRequested: () -> Unit,
    onGoToTopics: () -> Unit,
    onBack: () -> Unit,
    onOpenHelpline: () -> Unit
) {
    var selectedTopicIdx by remember(topics, preselectedTopicId) {
        val found = topics.indexOfFirst { it.id == preselectedTopicId }
        mutableIntStateOf(if (found >= 0) found else 0)
    }
    var durationMin by remember(defaultDurationMin) { mutableIntStateOf(defaultDurationMin.coerceIn(5, 240)) }
    var coverNote by remember { mutableStateOf("") }
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("focus_setup_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Text(
                    text = "Focus Timer & Lockout",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (topics.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Timer Locked — Add a Topic First", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "The Focus Timer is disabled until you add at least one study topic. Add a topic first so Focus Lock knows what to test if you exit early.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("disabled_start_timer_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start Timer (Add a Topic First)")
                        }
                        OutlinedButton(
                            onClick = onGoToTopics,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("go_to_topics_button")
                        ) {
                            Text("Go to Topics")
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("1. Choose Topic", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            topics.forEachIndexed { idx, topic ->
                                FilterChip(
                                    selected = selectedTopicIdx == idx,
                                    onClick = { selectedTopicIdx = idx },
                                    label = { Text(topic.title.take(30)) }
                                )
                            }
                        }

                        Text("2. Duration: $durationMin minutes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25, 45, 60, 90).forEach { preset ->
                                FilterChip(
                                    selected = durationMin == preset,
                                    onClick = { durationMin = preset },
                                    label = { Text("${preset}m") }
                                )
                            }
                        }
                        Slider(
                            value = durationMin.toFloat(),
                            onValueChange = { durationMin = it.toInt().coerceIn(5, 240) },
                            valueRange = 5f..240f
                        )

                        OutlinedTextField(
                            value = coverNote,
                            onValueChange = { coverNote = it },
                            label = { Text("3. What will I cover? (Optional)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Level 2 Guided OS Lock / Screen Pinning
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PhoneLocked, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Level-2 Lock: Android Screen Pinning", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "No app or website can forcibly lock OS keys on its own. For the strongest lock, enable Android Screen Pinning (Settings → Security → App Pinning) or pin this screen below.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        OutlinedButton(
                            onClick = {
                                onPinAppRequested()
                                pinFeedback = "Screen Pinning requested. If prompted by Android, tap Got it / Pin."
                            },
                            modifier = Modifier.testTag("enable_screen_pinning_button")
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pin Screen Now")
                        }
                        pinFeedback?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Button(
                    onClick = { onStartSession(topics[selectedTopicIdx], durationMin, coverNote) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_focus_lock_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start Timer & Lock Screen ($durationMin min)", style = MaterialTheme.typography.titleMedium)
                }
            }

            BrandedFooter(onOpenHelpline = onOpenHelpline)
            Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
private fun EmergencyPuzzleDialog(
    focusState: FocusLockUiState,
    onUpdateExitReason: (String) -> Unit,
    onSubmitAnswer: (String) -> Unit,
    onReportQuestion: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = focusState.puzzleState
    val q = p.currentQuestion
    var textAnswer by remember(q?.id) { mutableStateOf("") }
    var selectedOption by remember(q?.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Emergency Exit Unlock (${p.solvedCount}/3 Solved)")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (p.loading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Generating 3 study puzzles from your covered topics...")
                    }
                } else if (q != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(q.kind.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("${p.secondsLeft}s · Attempts ${p.attemptsUsed}/10", style = MaterialTheme.typography.labelSmall)
                    }
                    if (p.usedOfflineFallback) {
                        Text(
                            "Offline safety puzzle active.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                    }
                    Text(q.prompt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)

                    if (q.options.isNotEmpty()) {
                        q.options.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedOption = option }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedOption == option,
                                    onClick = { selectedOption = option }
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(option, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = textAnswer,
                            onValueChange = { textAnswer = it },
                            label = { Text("Your Answer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("puzzle_text_answer_input")
                        )
                    }

                    p.feedbackMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = AmberWarning)
                    }

                    OutlinedTextField(
                        value = p.exitReason,
                        onValueChange = onUpdateExitReason,
                        label = { Text("Reason for leaving early (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    TextButton(onClick = onReportQuestion) {
                        Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Report / Swap Question")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ans = if (q?.options?.isNotEmpty() == true) selectedOption else textAnswer
                    onSubmitAnswer(ans)
                },
                enabled = !p.loading && q != null && (if (q.options.isNotEmpty()) selectedOption.isNotBlank() else textAnswer.isNotBlank()),
                modifier = Modifier.testTag("submit_puzzle_answer_button")
            ) {
                Text("Check Answer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Back to Focus") }
        }
    )
}

@Composable
private fun CompletionSummaryDialog(
    focusState: FocusLockUiState,
    onStopAlarm: () -> Unit,
    onUpdateFields: (String, Boolean) -> Unit,
    onSubmit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Session Complete!") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (focusState.alarmRinging) {
                    Button(
                        onClick = onStopAlarm,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.NotificationsOff, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Stop Alarm")
                    }
                }
                Text("Which subtopics did you cover? (Saved for future puzzles & review)")
                OutlinedTextField(
                    value = focusState.coveredDraftText,
                    onValueChange = { onUpdateFields(it, focusState.markTopicCompleted) },
                    label = { Text("Comma or line separated subtopics") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark topic as Completed?")
                    Switch(
                        checked = focusState.markTopicCompleted,
                        onCheckedChange = { onUpdateFields(focusState.coveredDraftText, it) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                modifier = Modifier.testTag("finish_session_summary_button")
            ) {
                Text("Save & Finish")
            }
        }
    )
}
