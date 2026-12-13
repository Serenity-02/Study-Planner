package com.example.viewmodel

import android.Manifest
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.StudyAiRepository
import com.example.data.StudyRepository
import com.example.ml.FocusFeatures
import com.example.ml.FocusLogisticRegression
import com.example.ml.FocusPrediction
import com.example.model.ChatMessage
import com.example.model.CoveredItem
import com.example.model.ExtractedTopicDraft
import com.example.model.GroundedResponse
import com.example.model.PlannerSlot
import com.example.model.PuzzleQuestion
import com.example.model.SessionStatus
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.Topic
import com.example.model.TopicStatus
import com.example.model.UserProfile
import com.example.util.AlarmAndReminderHelper
import com.example.util.DocumentParser
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val TAG = "StudyViewModel"

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Ready<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

enum class ChatMode(val label: String) {
    STANDARD("Helpline & Study"),
    HIGH_THINKING("Deep Thinking"),
    WEB_SEARCH("Web Grounded"),
    VOICE_LIVE("Live Voice")
}

data class EmergencyPuzzleUiState(
    val active: Boolean = false,
    val loading: Boolean = false,
    val usedOfflineFallback: Boolean = false,
    val pool: List<PuzzleQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val solvedCount: Int = 0,
    val attemptsUsed: Int = 0,
    val secondsLeft: Int = 60,
    val feedbackMessage: String? = null,
    val cooldownUntilMs: Long = 0L,
    val exitReason: String = ""
) {
    val currentQuestion: PuzzleQuestion?
        get() = pool.getOrNull(currentIndex)
}

data class FocusLockUiState(
    val activeSession: StudySession? = null,
    val remainingMillis: Long = 0L,
    val alarmRinging: Boolean = false,
    val showCompletionSheet: Boolean = false,
    val quickNote: String = "",
    val markTopicCompleted: Boolean = true,
    val coveredDraftText: String = "",
    val puzzleState: EmergencyPuzzleUiState = EmergencyPuzzleUiState()
)

data class ExtractionUiState(
    val loading: Boolean = false,
    val sourceFileName: String? = null,
    val rawText: String = "",
    val drafts: List<ExtractedTopicDraft> = emptyList(),
    val error: String? = null
)

data class ChatUiState(
    val mode: ChatMode = ChatMode.STANDARD,
    val streamingReply: String? = null,
    val activeModelLabel: String = "",
    val groundedResponse: GroundedResponse? = null,
    val isSending: Boolean = false,
    val error: String? = null,
    val voiceSessionActive: Boolean = false,
    val voiceStatusText: String = "Tap mic to start a live voice conversation with Study Planner."
)

data class DashboardSummary(
    val profile: UserProfile?,
    val subjects: List<Subject>,
    val topics: List<Topic>,
    val slots: List<PlannerSlot>,
    val sessions: List<StudySession>,
    val coveredItems: List<CoveredItem>,
    val todayKey: String,
    val todaySlots: List<PlannerSlot>,
    val nextSlot: PlannerSlot?,
    val weeklyMinutes: Int,
    val completedTopicsCount: Int,
    val prediction: FocusPrediction
)

class StudyViewModel(
    private val repository: StudyRepository,
    private val aiRepository: StudyAiRepository
) : ViewModel() {

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _focusState = MutableStateFlow(FocusLockUiState())
    val focusState: StateFlow<FocusLockUiState> = _focusState.asStateFlow()

    private val _extractionState = MutableStateFlow(ExtractionUiState())
    val extractionState: StateFlow<ExtractionUiState> = _extractionState.asStateFlow()

    private val _chatUiState = MutableStateFlow(ChatUiState())
    val chatUiState: StateFlow<ChatUiState> = _chatUiState.asStateFlow()

    private val _diagnosticState = MutableStateFlow<DataState<String>?>(null)
    val diagnosticState: StateFlow<DataState<String>?> = _diagnosticState.asStateFlow()

    private var timerJob: Job? = null
    private var puzzleTimerJob: Job? = null
    private var reminderWatcherJob: Job? = null
    private val triggeredSlotReminders = mutableSetOf<String>()

    @OptIn(PublicPreviewAPI::class)
    private var liveSession: LiveSession? = null

    val profileState: StateFlow<DataState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, DataState<UserProfile?>> { DataState.Ready(it) }
        .catch { err ->
            if (err is CancellationException) throw err
            emit(DataState.Error(err.localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataState.Loading)

    val subjectsState: StateFlow<DataState<List<Subject>>> = repository.observeSubjects()
        .map<List<Subject>, DataState<List<Subject>>> { DataState.Ready(it) }
        .catch { err ->
            if (err is CancellationException) throw err
            emit(DataState.Error(err.localizedMessage ?: "Failed to load subjects"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataState.Loading)

    val topicsState: StateFlow<DataState<List<Topic>>> = repository.observeTopics()
        .map<List<Topic>, DataState<List<Topic>>> { DataState.Ready(it) }
        .catch { err ->
            if (err is CancellationException) throw err
            emit(DataState.Error(err.localizedMessage ?: "Failed to load topics"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataState.Loading)

    val slotsState: StateFlow<DataState<List<PlannerSlot>>> = repository.observePlannerSlots()
        .map<List<PlannerSlot>, DataState<List<PlannerSlot>>> { DataState.Ready(it) }
        .catch { err ->
            if (err is CancellationException) throw err
            emit(DataState.Error(err.localizedMessage ?: "Failed to load planner slots"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataState.Loading)

    val sessionsState: StateFlow<DataState<List<StudySession>>> = repository.observeStudySessions()
        .map<List<StudySession>, DataState<List<StudySession>>> { DataState.Ready(it) }
        .catch { err ->
            if (err is CancellationException) throw err
            emit(DataState.Error(err.localizedMessage ?: "Failed to load study sessions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataState.Loading)

    val coveredItemsState: StateFlow<DataState<List<CoveredItem>>> = repository.observeCoveredItems()
        .map<List<CoveredItem>, DataState<List<CoveredItem>>> { DataState.Ready(it) }
        .catch { err ->
            if (err is CancellationException) throw err
            emit(DataState.Error(err.localizedMessage ?: "Failed to load covered items"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataState.Loading)

    val chatMessagesState: StateFlow<DataState<List<ChatMessage>>> = repository.observeChatMessages()
        .map<List<ChatMessage>, DataState<List<ChatMessage>>> { DataState.Ready(it) }
        .catch { err ->
            if (err is CancellationException) throw err
            emit(DataState.Error(err.localizedMessage ?: "Failed to load chat history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataState.Loading)

    val dashboardSummary: StateFlow<DashboardSummary?> = combine(
        profileState,
        subjectsState,
        topicsState,
        slotsState,
        sessionsState
    ) { profRes, subjRes, topRes, slotRes, sessRes ->
        val profile = (profRes as? DataState.Ready)?.data
        val subjects = (subjRes as? DataState.Ready)?.data.orEmpty()
        val topics = (topRes as? DataState.Ready)?.data.orEmpty()
        val slots = (slotRes as? DataState.Ready)?.data.orEmpty()
        val sessions = (sessRes as? DataState.Ready)?.data.orEmpty()
        val covered = (coveredItemsState.value as? DataState.Ready)?.data.orEmpty()

        val todayKey = currentTodayDateKey()
        val nowCal = Calendar.getInstance()
        val nowMinute = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val todaySlots = slots.filter { it.dateKey == todayKey }.sortedBy { it.startMinute }
        val nextSlot = todaySlots.firstOrNull { it.endMinute > nowMinute }

        val sevenDaysAgoMs = System.currentTimeMillis() - 7L * 24L * 3600L * 1000L
        val weeklyMinutes = sessions
            .filter { it.status == SessionStatus.COMPLETED.wireValue && it.startAtMs >= sevenDaysAgoMs }
            .sumOf { it.durationMin.toInt() }

        val finished = sessions.filter { it.status != SessionStatus.ACTIVE.wireValue }
        val avgLeaves = if (finished.isNotEmpty()) finished.map { it.tabLeaveCount.toDouble() }.average() else 0.0
        val earlyCount = finished.count { it.status == SessionStatus.EXITED_EARLY.wireValue }
        val exitRate = if (finished.isNotEmpty()) earlyCount.toDouble() / finished.size else 0.12

        val avgNotesLen = if (topics.isNotEmpty()) topics.map { it.notesText.length }.average().toInt() else 120
        val plannedDur = (profile?.defaultDurationMin ?: 25L).toInt()
        val prediction = FocusLogisticRegression.predictWithRecommendations(
            weights = profile?.mlWeights ?: FocusLogisticRegression.DEFAULT_WEIGHTS,
            bias = profile?.mlBias ?: FocusLogisticRegression.DEFAULT_BIAS,
            samplesSeen = (profile?.mlSamplesSeen ?: 0L).toInt(),
            plannedDurationMin = plannedDur,
            hourOfDay = nowCal.get(Calendar.HOUR_OF_DAY),
            avgLeaves = avgLeaves,
            exitRate = exitRate,
            streakDays = (profile?.streakDays ?: 0L).toInt(),
            notesLength = avgNotesLen
        )

        DashboardSummary(
            profile = profile,
            subjects = subjects,
            topics = topics,
            slots = slots,
            sessions = sessions,
            coveredItems = covered,
            todayKey = todayKey,
            todaySlots = todaySlots,
            nextSlot = nextSlot,
            weeklyMinutes = weeklyMinutes,
            completedTopicsCount = topics.count { it.status == TopicStatus.COMPLETED.wireValue },
            prediction = prediction
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    init {
        // Resume active session if app restarted mid-Focus-Lock
        viewModelScope.launch {
            sessionsState.collect { st ->
                if (st is DataState.Ready) {
                    val active = st.data.firstOrNull { it.status == SessionStatus.ACTIVE.wireValue }
                    if (active != null && _focusState.value.activeSession?.id != active.id) {
                        resumeActiveSession(active)
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun startReminderWatcher(context: Context) {
        if (reminderWatcherJob?.isActive == true) return
        val appContext = context.applicationContext
        reminderWatcherJob = viewModelScope.launch {
            while (true) {
                val slots = (slotsState.value as? DataState.Ready)?.data.orEmpty()
                val todayKey = currentTodayDateKey()
                val cal = Calendar.getInstance()
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                slots.filter { it.dateKey == todayKey && it.reminderEnabled }.forEach { slot ->
                    val delta = slot.startMinute.toInt() - nowMin
                    if (delta in 1..10 && triggeredSlotReminders.add(slot.id)) {
                        AlarmAndReminderHelper.showSessionReminderNotification(
                            context = appContext,
                            title = "Study session in $delta min",
                            message = "${slot.topicTitle} starts at ${formatMinutes(slot.startMinute.toInt())}"
                        )
                    }
                }
                delay(30_000L)
            }
        }
    }

    // --- Subjects & Topics ---
    fun addSubject(name: String, colorHex: String) {
        viewModelScope.launch {
            repository.createSubject(name, colorHex)
                .onSuccess { _bannerMessage.value = "Subject \"$name\" created." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to create subject." }
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            repository.deleteSubject(subjectId)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete subject." }
        }
    }

    fun addTopic(subject: Subject, title: String, notes: String, estMinutes: Int) {
        viewModelScope.launch {
            repository.createTopic(subject.id, subject.name, title, notes, estMinutes)
                .onSuccess { _bannerMessage.value = "Topic added to ${subject.name}." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to add topic." }
        }
    }

    fun updateTopicStatus(topicId: String, status: TopicStatus) {
        viewModelScope.launch {
            repository.updateTopicStatus(topicId, status)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to update topic." }
        }
    }

    fun deleteTopic(topicId: String) {
        viewModelScope.launch {
            repository.deleteTopic(topicId)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete topic." }
        }
    }

    fun parseAndExtractTopicsFromUri(context: Context, uri: Uri, subjectName: String) {
        viewModelScope.launch {
            _extractionState.value = ExtractionUiState(loading = true)
            val parsed = DocumentParser.extractText(context, uri)
            parsed.onFailure { err ->
                _extractionState.value = ExtractionUiState(
                    loading = false,
                    error = err.localizedMessage ?: "Could not read file."
                )
                return@launch
            }
            val doc = parsed.getOrThrow()
            extractTopicsFromRawText(doc.text, subjectName, doc.fileName)
        }
    }

    fun extractTopicsFromRawText(rawText: String, subjectName: String, sourceFileName: String? = null) {
        viewModelScope.launch {
            _extractionState.value = ExtractionUiState(
                loading = true,
                sourceFileName = sourceFileName,
                rawText = rawText
            )
            try {
                val drafts = aiRepository.extractTopicsFromText(rawText, subjectName)
                _extractionState.value = ExtractionUiState(
                    loading = false,
                    sourceFileName = sourceFileName,
                    rawText = rawText,
                    drafts = drafts
                )
            } catch (e: TimeoutCancellationException) {
                _extractionState.value = ExtractionUiState(
                    loading = false,
                    sourceFileName = sourceFileName,
                    rawText = rawText,
                    error = "Topic extraction timed out. Try shorter text or add topics manually."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Topic extraction failed", e)
                _extractionState.value = ExtractionUiState(
                    loading = false,
                    sourceFileName = sourceFileName,
                    rawText = rawText,
                    error = e.localizedMessage ?: "Topic extraction failed."
                )
            }
        }
    }

    fun toggleDraftSelection(index: Int) {
        _extractionState.update { state ->
            val updated = state.drafts.mapIndexed { idx, item ->
                if (idx == index) item.copy(selected = !item.selected) else item
            }
            state.copy(drafts = updated)
        }
    }

    fun updateDraftTitle(index: Int, newTitle: String) {
        _extractionState.update { state ->
            val updated = state.drafts.mapIndexed { idx, item ->
                if (idx == index) item.copy(title = newTitle) else item
            }
            state.copy(drafts = updated)
        }
    }

    fun saveExtractedDrafts(subject: Subject) {
        val current = _extractionState.value
        viewModelScope.launch {
            repository.batchCreateTopics(subject.id, subject.name, current.drafts, current.sourceFileName)
                .onSuccess { count ->
                    _bannerMessage.value = "Saved $count extracted topic(s) to ${subject.name}."
                    _extractionState.value = ExtractionUiState()
                }
                .onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to save topics."
                }
        }
    }

    fun clearExtraction() {
        _extractionState.value = ExtractionUiState()
    }

    // --- Day & Hour Planner ---
    fun addPlannerSlot(
        topic: Topic,
        subjectColorHex: String,
        dateKey: String,
        startMinute: Int,
        endMinute: Int,
        reminderEnabled: Boolean
    ) {
        viewModelScope.launch {
            repository.createPlannerSlot(
                topicId = topic.id,
                topicTitle = topic.title,
                subjectColorHex = subjectColorHex,
                dateKey = dateKey,
                startMinute = startMinute,
                endMinute = endMinute,
                reminderEnabled = reminderEnabled
            )
                .onSuccess { _bannerMessage.value = "Scheduled \"${topic.title}\" on $dateKey." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to schedule slot." }
        }
    }

    fun deletePlannerSlot(slotId: String) {
        viewModelScope.launch {
            repository.deletePlannerSlot(slotId)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete slot." }
        }
    }

    // --- Study Timer & Focus Lock ---
    fun startFocusSession(
        context: Context,
        topic: Topic,
        slotId: String?,
        durationMin: Int,
        initialNote: String
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            repository.updateTopicStatus(topic.id, TopicStatus.IN_PROGRESS)
            repository.startStudySession(
                topicId = topic.id,
                topicTitle = topic.title,
                subjectName = topic.subjectName,
                slotId = slotId,
                durationMin = durationMin,
                initialNote = initialNote
            ).onSuccess { session ->
                _focusState.value = FocusLockUiState(
                    activeSession = session,
                    remainingMillis = (session.endAtMs - System.currentTimeMillis()).coerceAtLeast(0L),
                    quickNote = session.note
                )
                startCountdownLoop(appContext, session)
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not start Focus Lock session."
            }
        }
    }

    private fun resumeActiveSession(session: StudySession) {
        _focusState.update {
            it.copy(
                activeSession = session,
                remainingMillis = (session.endAtMs - System.currentTimeMillis()).coerceAtLeast(0L),
                quickNote = session.note
            )
        }
    }

    fun ensureTimerRunning(context: Context) {
        val session = _focusState.value.activeSession ?: return
        if (timerJob?.isActive != true && session.status == SessionStatus.ACTIVE.wireValue) {
            startCountdownLoop(context.applicationContext, session)
        }
    }

    private fun startCountdownLoop(appContext: Context, session: StudySession) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val active = _focusState.value.activeSession ?: break
                if (active.status != SessionStatus.ACTIVE.wireValue) break
                val rem = active.endAtMs - System.currentTimeMillis()
                if (rem <= 0L) {
                    _focusState.update {
                        it.copy(
                            remainingMillis = 0L,
                            alarmRinging = true,
                            showCompletionSheet = true
                        )
                    }
                    val soundOn = (profileState.value as? DataState.Ready)?.data?.alarmSoundEnabled ?: true
                    AlarmAndReminderHelper.startCompletionAlarm(appContext, soundOn, active.topicTitle)
                    completeSessionInBackend(active, alarmStopped = false)
                    break
                } else {
                    _focusState.update { it.copy(remainingMillis = rem) }
                }
                delay(500L)
            }
        }
    }

    fun recordAppLeave() {
        val session = _focusState.value.activeSession ?: return
        if (session.status != SessionStatus.ACTIVE.wireValue || _focusState.value.showCompletionSheet) return
        val newLeaves = session.tabLeaveCount + 1
        val updated = session.copy(tabLeaveCount = newLeaves)
        _focusState.update { it.copy(activeSession = updated) }
        viewModelScope.launch {
            repository.updateActiveSessionProgress(
                sessionId = session.id,
                tabLeaveCount = newLeaves,
                note = _focusState.value.quickNote,
                puzzleAttempts = session.puzzleAttempts
            )
        }
    }

    fun updateQuickNote(note: String) {
        _focusState.update { it.copy(quickNote = note) }
    }

    fun saveQuickNote() {
        val session = _focusState.value.activeSession ?: return
        val note = _focusState.value.quickNote
        viewModelScope.launch {
            repository.updateActiveSessionProgress(
                sessionId = session.id,
                tabLeaveCount = session.tabLeaveCount,
                note = note,
                puzzleAttempts = session.puzzleAttempts
            )
            if (note.isNotBlank()) {
                repository.addCoveredItems(session.id, session.topicId, listOf(note))
            }
            _bannerMessage.value = "Covered note saved for puzzle source."
        }
    }

    fun stopCompletionAlarm() {
        AlarmAndReminderHelper.stopAlarm()
        val session = _focusState.value.activeSession
        _focusState.update { it.copy(alarmRinging = false) }
        if (session != null) {
            viewModelScope.launch {
                repository.stopSessionAlarm(session.id)
            }
        }
    }

    fun updateCompletionFields(coveredDraft: String, markTopicCompleted: Boolean) {
        _focusState.update {
            it.copy(coveredDraftText = coveredDraft, markTopicCompleted = markTopicCompleted)
        }
    }

    fun submitCompletionSummary() {
        AlarmAndReminderHelper.stopAlarm()
        val state = _focusState.value
        val session = state.activeSession ?: return
        viewModelScope.launch {
            val items = state.coveredDraftText
                .split("\n", ",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (items.isNotEmpty()) {
                repository.addCoveredItems(session.id, session.topicId, items)
            }
            if (state.markTopicCompleted) {
                repository.updateTopicStatus(session.topicId, TopicStatus.COMPLETED)
            }
            if (!state.alarmRinging) {
                repository.stopSessionAlarm(session.id)
            }
            _focusState.value = FocusLockUiState()
            _bannerMessage.value = "Great work! Study session logged."
        }
    }

    private suspend fun completeSessionInBackend(session: StudySession, alarmStopped: Boolean) {
        val note = _focusState.value.quickNote
        repository.finishStudySession(
            sessionId = session.id,
            status = SessionStatus.COMPLETED,
            alarmStopped = alarmStopped,
            note = note,
            exitReason = null,
            puzzleAttempts = session.puzzleAttempts,
            tabLeaveCount = session.tabLeaveCount
        )
        if (note.isNotBlank()) {
            repository.addCoveredItems(session.id, session.topicId, listOf(note))
        }
        trainLogisticRegressionStep(session, completed = true)
    }

    // --- Emergency Exit & Puzzle Unlock ---
    fun beginEmergencyExit(topics: List<Topic>, coveredItems: List<CoveredItem>) {
        val session = _focusState.value.activeSession ?: return
        val topic = topics.firstOrNull { it.id == session.topicId }
        val relevantCovered = (
            coveredItems.filter { it.sessionId == session.id || it.topicId == session.topicId }.map { it.text } +
                listOfNotNull(_focusState.value.quickNote.takeIf { it.isNotBlank() })
            ).distinct()

        _focusState.update {
            it.copy(
                puzzleState = EmergencyPuzzleUiState(
                    active = true,
                    loading = true,
                    feedbackMessage = null
                )
            )
        }

        viewModelScope.launch {
            val (questions, usedFallback) = aiRepository.generateEmergencyPuzzles(
                topicTitle = session.topicTitle,
                topicNotes = topic?.notesText.orEmpty(),
                coveredItems = relevantCovered
            )
            _focusState.update { st ->
                st.copy(
                    puzzleState = st.puzzleState.copy(
                        loading = false,
                        usedOfflineFallback = usedFallback,
                        pool = questions,
                        currentIndex = 0,
                        solvedCount = 0,
                        secondsLeft = 60
                    )
                )
            }
            startPuzzleCountdown()
        }
    }

    private fun startPuzzleCountdown() {
        puzzleTimerJob?.cancel()
        puzzleTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val pState = _focusState.value.puzzleState
                if (!pState.active || pState.loading) break
                if (pState.secondsLeft > 0) {
                    _focusState.update {
                        it.copy(puzzleState = it.puzzleState.copy(secondsLeft = pState.secondsLeft - 1))
                    }
                }
            }
        }
    }

    fun updateExitReason(reason: String) {
        _focusState.update {
            it.copy(puzzleState = it.puzzleState.copy(exitReason = reason))
        }
    }

    fun reportCurrentQuestion() {
        _focusState.update { st ->
            val p = st.puzzleState
            val nextIdx = if (p.pool.isNotEmpty()) (p.currentIndex + 1) % p.pool.size else 0
            st.copy(
                puzzleState = p.copy(
                    currentIndex = nextIdx,
                    secondsLeft = 60,
                    feedbackMessage = "Question reported & swapped for a replacement."
                )
            )
        }
    }

    fun submitPuzzleAnswer(userAnswer: String, context: Context) {
        val st = _focusState.value
        val p = st.puzzleState
        val q = p.currentQuestion ?: return
        val nowMs = System.currentTimeMillis()
        if (p.cooldownUntilMs > nowMs) {
            val waitSec = ((p.cooldownUntilMs - nowMs) / 1000L).coerceAtLeast(1L)
            _focusState.update {
                it.copy(puzzleState = p.copy(feedbackMessage = "Too many attempts. Cooldown active (${waitSec}s left)."))
            }
            return
        }

        val normalizedUser = userAnswer.trim().lowercase()
        val normalizedCorrect = q.correctAnswer.trim().lowercase()
        val isCorrect = normalizedUser.isNotEmpty() && (
            normalizedUser == normalizedCorrect ||
                (normalizedCorrect.length >= 4 && normalizedUser.contains(normalizedCorrect))
            )

        if (isCorrect) {
            val newSolved = p.solvedCount + 1
            if (newSolved >= 3) {
                unlockEmergencyExit(context.applicationContext)
            } else {
                val nextIdx = (p.currentIndex + 1).coerceAtMost((p.pool.size - 1).coerceAtLeast(0))
                _focusState.update {
                    it.copy(
                        puzzleState = p.copy(
                            solvedCount = newSolved,
                            currentIndex = nextIdx,
                            secondsLeft = 60,
                            feedbackMessage = "Correct! ($newSolved/3 solved)"
                        )
                    )
                }
            }
        } else {
            val newAttempts = p.attemptsUsed + 1
            val hitCooldown = newAttempts >= 10
            val cooldownTarget = if (hitCooldown) nowMs + 5 * 60_000L else 0L
            val nextIdx = if (p.pool.isNotEmpty()) (p.currentIndex + 1) % p.pool.size else 0
            _focusState.update {
                it.copy(
                    puzzleState = p.copy(
                        attemptsUsed = newAttempts,
                        currentIndex = nextIdx,
                        secondsLeft = 60,
                        cooldownUntilMs = cooldownTarget,
                        feedbackMessage = if (hitCooldown) {
                            "10 attempts reached. 5-minute cooldown active."
                        } else {
                            "Not quite. Replacement question loaded (Attempt $newAttempts/10)."
                        }
                    )
                )
            }
        }
    }

    private fun unlockEmergencyExit(appContext: Context) {
        timerJob?.cancel()
        puzzleTimerJob?.cancel()
        val session = _focusState.value.activeSession ?: return
        val puzzleState = _focusState.value.puzzleState
        val note = _focusState.value.quickNote

        AlarmAndReminderHelper.showSessionReminderNotification(
            context = appContext,
            title = "Focus Lock unlocked",
            message = "Emergency Exit verified (3/3 puzzles solved) for ${session.topicTitle}.",
            id = 2003
        )

        viewModelScope.launch {
            repository.finishStudySession(
                sessionId = session.id,
                status = SessionStatus.EXITED_EARLY,
                alarmStopped = true,
                note = note,
                exitReason = puzzleState.exitReason.ifBlank { "Student requested verified early exit" },
                puzzleAttempts = puzzleState.attemptsUsed.toLong() + 3L,
                tabLeaveCount = session.tabLeaveCount
            )
            trainLogisticRegressionStep(session, completed = false)
            _focusState.value = FocusLockUiState()
            _bannerMessage.value = "Focus Lock unlocked and exit logged."
        }
    }

    fun dismissEmergencyPuzzle() {
        puzzleTimerJob?.cancel()
        _focusState.update { it.copy(puzzleState = EmergencyPuzzleUiState()) }
    }

    private suspend fun trainLogisticRegressionStep(session: StudySession, completed: Boolean) {
        val summary = dashboardSummary.value ?: return
        val profile = summary.profile ?: return
        val finished = summary.sessions.filter { it.status != SessionStatus.ACTIVE.wireValue }
        val avgLeaves = if (finished.isNotEmpty()) finished.map { it.tabLeaveCount.toDouble() }.average() else 0.0
        val exitRate = if (finished.isNotEmpty()) {
            finished.count { it.status == SessionStatus.EXITED_EARLY.wireValue }.toDouble() / finished.size
        } else 0.0
        val cal = Calendar.getInstance().apply { timeInMillis = session.startAtMs }
        val topicNotesLen = summary.topics.firstOrNull { it.id == session.topicId }?.notesText?.length ?: 100

        val features = FocusFeatures(
            durationMin = session.durationMin.toInt(),
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
            avgLeavesPerSession = avgLeaves,
            historicalEarlyExitRate = exitRate,
            streakDays = profile.streakDays.toInt(),
            notesLength = topicNotesLen
        )
        val (newW, newB) = FocusLogisticRegression.trainOnlineStep(
            weights = profile.mlWeights,
            bias = profile.mlBias,
            features = features,
            completed = completed
        )
        val newStreak = if (completed) profile.streakDays + 1L else profile.streakDays
        repository.updateMlWeightsAndStreak(
            newWeights = newW,
            newBias = newB,
            newSamplesSeen = profile.mlSamplesSeen + 1L,
            newStreakDays = newStreak
        )
    }

    // --- High Thinking Mode Analytics Diagnostic ---
    fun runDeepStudyDiagnostic() {
        val summary = dashboardSummary.value ?: return
        viewModelScope.launch {
            _diagnosticState.value = DataState.Loading
            try {
                val prompt = """
                    Analyze this student's real study metrics and give a crisp, actionable 4-point coaching plan:
                    - Weekly completed study minutes: ${summary.weeklyMinutes}
                    - Total sessions logged: ${summary.sessions.size}
                    - Completed sessions: ${summary.sessions.count { it.status == SessionStatus.COMPLETED.wireValue }}
                    - Emergency early exits: ${summary.sessions.count { it.status == SessionStatus.EXITED_EARLY.wireValue }}
                    - Logistic Regression P(complete): ${(summary.prediction.completionProbability * 100).toInt()}%
                    - Optimal predicted duration: ${summary.prediction.recommendedDurationMin} min
                    - Top positive driver: ${summary.prediction.topPositiveDriver}
                    - Top distraction risk: ${summary.prediction.topRiskDriver}
                    - Topics completed: ${summary.completedTopicsCount}/${summary.topics.size}
                """.trimIndent()
                val result = aiRepository.generateDeepStudyDiagnostic(prompt)
                _diagnosticState.value = DataState.Ready(result)
            } catch (e: TimeoutCancellationException) {
                _diagnosticState.value = DataState.Error("Deep thinking timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Deep study diagnostic failed", e)
                _diagnosticState.value = DataState.Error(e.localizedMessage ?: "Diagnostic failed.")
            }
        }
    }

    // --- AI Helpline & Study Chatbot ---
    fun setChatMode(mode: ChatMode) {
        _chatUiState.update { it.copy(mode = mode, error = null) }
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _chatUiState.value.isSending) return
        val mode = _chatUiState.value.mode
        val priorHistory = (chatMessagesState.value as? DataState.Ready)?.data
            ?.map { it.role to it.content }.orEmpty()

        viewModelScope.launch {
            _chatUiState.update {
                it.copy(
                    isSending = true,
                    error = null,
                    streamingReply = null,
                    groundedResponse = null
                )
            }
            repository.addChatMessage("user", clean, mode.label)

            try {
                if (mode == ChatMode.WEB_SEARCH) {
                    val grounded = aiRepository.askWithGoogleSearch(clean)
                    _chatUiState.update {
                        it.copy(
                            isSending = false,
                            groundedResponse = grounded,
                            activeModelLabel = StudyAiRepository.MODEL_HYDROGEN
                        )
                    }
                    repository.addChatMessage("model", grounded.text, "${StudyAiRepository.MODEL_HYDROGEN} + Search")
                } else {
                    var finalReply = ""
                    var usedModel = StudyAiRepository.MODEL_HYDROGEN
                    aiRepository.streamChatReply(
                        historyPairs = priorHistory,
                        userMessage = clean,
                        highThinkingMode = (mode == ChatMode.HIGH_THINKING)
                    ).collect { (partial, model) ->
                        finalReply = partial
                        usedModel = model
                        _chatUiState.update {
                            it.copy(streamingReply = partial, activeModelLabel = model)
                        }
                    }
                    if (finalReply.isNotBlank()) {
                        repository.addChatMessage("model", finalReply, usedModel)
                    }
                    _chatUiState.update {
                        it.copy(isSending = false, streamingReply = null)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatUiState.update {
                    it.copy(
                        isSending = false,
                        streamingReply = null,
                        error = "Response timed out. Please try again or email rgoenka@gmail.com."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatUiState.update {
                    it.copy(
                        isSending = false,
                        streamingReply = null,
                        error = e.localizedMessage ?: "Assistant request failed."
                    )
                }
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory()
            _chatUiState.update { it.copy(groundedResponse = null, error = null) }
        }
    }

    // --- Gemini Live Voice Assistant ---
    @OptIn(PublicPreviewAPI::class)
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun toggleLiveVoiceSession() {
        if (_chatUiState.value.voiceSessionActive) {
            stopLiveVoiceSession()
            return
        }
        viewModelScope.launch {
            _chatUiState.update {
                it.copy(
                    voiceSessionActive = true,
                    error = null,
                    voiceStatusText = "Connecting to Gemini Live voice assistant..."
                )
            }
            try {
                val session = aiRepository.startLiveVoiceSession()
                liveSession = session
                _chatUiState.update {
                    it.copy(
                        voiceSessionActive = true,
                        voiceStatusText = "Live voice connected! Speak naturally—tap Stop when finished."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live Voice API failed", e)
                _chatUiState.update {
                    it.copy(
                        voiceSessionActive = false,
                        voiceStatusText = "Voice assistant disconnected.",
                        error = e.localizedMessage ?: "Unable to start Gemini Live voice session."
                    )
                }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    fun stopLiveVoiceSession() {
        viewModelScope.launch {
            try {
                liveSession?.stopAudioConversation()
                liveSession?.close()
            } catch (_: Exception) {
            } finally {
                liveSession = null
                _chatUiState.update {
                    it.copy(
                        voiceSessionActive = false,
                        voiceStatusText = "Tap mic to start a live voice conversation with Study Planner."
                    )
                }
            }
        }
    }

    // --- Settings, Export & Local Profile ---
    fun updateSettings(
        displayName: String,
        phone: String,
        email: String,
        country: String,
        dpPath: String?,
        defaultDurationMin: Int,
        alarmSoundEnabled: Boolean,
        darkModePreference: String
    ) {
        viewModelScope.launch {
            repository.updateUserSettings(
                displayName = displayName,
                phone = phone,
                email = email,
                country = country,
                dpPath = dpPath,
                defaultDurationMin = defaultDurationMin,
                alarmSoundEnabled = alarmSoundEnabled,
                darkModePreference = darkModePreference
            )
                .onSuccess { _bannerMessage.value = "Profile & preferences saved locally." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to save settings." }
        }
    }

    fun buildExportJson(): String {
        val summary = dashboardSummary.value
        return repository.exportAllUserDataJson(
            profile = summary?.profile,
            subjects = summary?.subjects.orEmpty(),
            topics = summary?.topics.orEmpty(),
            slots = summary?.slots.orEmpty(),
            sessions = summary?.sessions.orEmpty(),
            coveredItems = summary?.coveredItems.orEmpty()
        )
    }

    suspend fun logoutAuthorisedUser(credentialInput: String): Result<Unit> {
        if (_focusState.value.activeSession != null) {
            return Result.failure(
                IllegalStateException("Cannot log out while a Focus Lock study session is active.")
            )
        }
        return repository.logoutAuthorisedUser(credentialInput)
    }

    suspend fun deleteAllData(credentialInput: String): Result<Unit> {
        if (_focusState.value.activeSession != null) {
            return Result.failure(
                IllegalStateException("Cannot reset profile while a Focus Lock study session is active.")
            )
        }
        val profile = (profileState.value as? DataState.Ready)?.data
        if (profile != null && !com.example.data.matchesAuthorisedUser(profile, credentialInput)) {
            return Result.failure(
                IllegalArgumentException("Verification failed. Enter the registered Gmail or Phone Number of ${profile.displayName} to reset.")
            )
        }
        return repository.deleteAllUserData()
            .onSuccess { _bannerMessage.value = "All local study data cleared." }
            .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete local data." }
    }

    @OptIn(PublicPreviewAPI::class)
    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        puzzleTimerJob?.cancel()
        reminderWatcherJob?.cancel()
        AlarmAndReminderHelper.stopAlarm()
        val session = liveSession
        liveSession = null
        if (session != null) {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.NonCancellable).launch {
                try {
                    session.close()
                } catch (_: Exception) {
                }
            }
        }
    }
}

fun currentTodayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun formatMinutes(minuteOfDay: Int): String {
    val h = (minuteOfDay / 60).coerceIn(0, 23)
    val m = (minuteOfDay % 60).coerceIn(0, 59)
    return String.format(Locale.US, "%02d:%02d", h, m)
}

fun formatCountdown(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
}
