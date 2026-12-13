package com.example.data

import android.content.Context
import com.example.data.local.StudyDatabase
import com.example.ml.FocusLogisticRegression
import com.example.model.ChatMessage
import com.example.model.CoveredItem
import com.example.model.ExtractedTopicDraft
import com.example.model.PlannerSlot
import com.example.model.SessionStatus
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.Topic
import com.example.model.TopicStatus
import com.example.model.UserProfile
import com.example.util.ProfilePhotoHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class StudyRepository(
    private val db: StudyDatabase,
    private val appContext: Context
) {
    constructor(context: Context) : this(
        StudyDatabase.getInstance(context.applicationContext),
        context.applicationContext
    )

    private val dao = db.studyDao()

    fun observeProfile(): Flow<UserProfile?> = dao.observeProfile()

    fun observeSubjects(): Flow<List<Subject>> = dao.observeSubjects()

    fun observeTopics(): Flow<List<Topic>> = dao.observeTopics()

    fun observePlannerSlots(): Flow<List<PlannerSlot>> = dao.observePlannerSlots()

    fun observeStudySessions(): Flow<List<StudySession>> = dao.observeStudySessions()

    fun observeCoveredItems(): Flow<List<CoveredItem>> = dao.observeCoveredItems()

    fun observeChatMessages(): Flow<List<ChatMessage>> = dao.observeChatMessages()

    suspend fun saveLocalProfile(
        displayName: String,
        phone: String,
        gmail: String,
        country: String,
        dpPath: String?
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        val existing = dao.getProfileOnce()
        val cleanName = displayName.trim().ifBlank { "Student" }.take(80)
        val cleanPhone = phone.trim().take(30)
        val cleanGmail = gmail.trim().take(120)
        val cleanCountry = country.trim().take(60)
        val profile = (existing ?: UserProfile(createdAtMs = now)).copy(
            id = UserProfile.LOCAL_PROFILE_ID,
            displayName = cleanName,
            phone = cleanPhone,
            email = cleanGmail,
            country = cleanCountry,
            dpPath = dpPath?.takeIf { it.isNotBlank() },
            isLoggedIn = true,
            updatedAtMs = now
        )
        dao.upsertProfile(profile)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun logoutAuthorisedUser(credentialInput: String): Result<Unit> = try {
        val existing = dao.getProfileOnce()
            ?: return Result.failure(IllegalStateException("No active profile found."))
        if (!matchesAuthorisedUser(existing, credentialInput)) {
            return Result.failure(
                IllegalArgumentException("Verification failed. Enter the registered Gmail or Phone Number of ${existing.displayName} to log out.")
            )
        }
        dao.setLoggedIn(
            id = UserProfile.LOCAL_PROFILE_ID,
            isLoggedIn = false,
            updatedAtMs = System.currentTimeMillis()
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun unlockExistingProfile(credentialInput: String): Result<Unit> = try {
        val existing = dao.getProfileOnce()
            ?: return Result.failure(IllegalStateException("No saved profile found."))
        if (!matchesAuthorisedUser(existing, credentialInput)) {
            return Result.failure(
                IllegalArgumentException("Verification failed. Enter the registered Gmail or Phone Number for ${existing.displayName}.")
            )
        }
        dao.setLoggedIn(
            id = UserProfile.LOCAL_PROFILE_ID,
            isLoggedIn = true,
            updatedAtMs = System.currentTimeMillis()
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateUserSettings(
        displayName: String,
        phone: String,
        email: String,
        country: String,
        dpPath: String?,
        defaultDurationMin: Int,
        alarmSoundEnabled: Boolean,
        darkModePreference: String
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        val existing = dao.getProfileOnce() ?: UserProfile(createdAtMs = now)
        val cleanTheme = if (darkModePreference in listOf("system", "light", "dark")) darkModePreference else "system"
        dao.upsertProfile(
            existing.copy(
                displayName = displayName.trim().ifBlank { existing.displayName }.take(80),
                phone = phone.trim().takeIf { it.isNotEmpty() }?.take(30) ?: existing.phone,
                email = email.trim().takeIf { it.isNotEmpty() }?.take(120) ?: existing.email,
                country = country.trim().ifBlank { existing.country }.take(60),
                dpPath = dpPath?.takeIf { it.isNotBlank() },
                defaultDurationMin = defaultDurationMin.coerceIn(5, 240).toLong(),
                alarmSoundEnabled = alarmSoundEnabled,
                darkModePreference = cleanTheme,
                updatedAtMs = now
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateMlWeightsAndStreak(
        newWeights: List<Double>,
        newBias: Double,
        newSamplesSeen: Long,
        newStreakDays: Long
    ): Result<Unit> = try {
        val existing = dao.getProfileOnce() ?: UserProfile()
        dao.upsertProfile(
            existing.copy(
                mlWeights = newWeights.take(6).ifEmpty { FocusLogisticRegression.DEFAULT_WEIGHTS },
                mlBias = newBias,
                mlSamplesSeen = newSamplesSeen.coerceIn(0L, 100_000L),
                streakDays = newStreakDays.coerceIn(0L, 10_000L),
                updatedAtMs = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun createSubject(name: String, colorHex: String): Result<String> = try {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "Subject name cannot be empty." }
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        dao.upsertSubject(
            Subject(
                id = id,
                name = cleanName,
                colorHex = colorHex,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateSubject(subjectId: String, name: String, colorHex: String): Result<Unit> = try {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty() && subjectId.isNotBlank())
        dao.updateSubject(subjectId, cleanName, colorHex, System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteSubject(subjectId: String): Result<Unit> = try {
        dao.deleteSubject(subjectId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun createTopic(
        subjectId: String,
        subjectName: String,
        title: String,
        notesText: String,
        estMinutes: Int,
        sourceFileName: String? = null
    ): Result<String> = try {
        val cleanTitle = title.trim().take(140)
        require(cleanTitle.isNotEmpty() && subjectId.isNotBlank()) { "Topic title and subject are required." }
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        dao.upsertTopic(
            Topic(
                id = id,
                subjectId = subjectId,
                subjectName = subjectName.trim().ifBlank { "General" }.take(80),
                title = cleanTitle,
                notesText = notesText.trim().take(8000),
                sourceFileName = sourceFileName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                estMinutes = estMinutes.coerceIn(5, 600).toLong(),
                status = TopicStatus.NOT_STARTED.wireValue,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun batchCreateTopics(
        subjectId: String,
        subjectName: String,
        drafts: List<ExtractedTopicDraft>,
        sourceFileName: String?
    ): Result<Int> = try {
        val selected = drafts.filter { it.selected && it.title.isNotBlank() }
        if (selected.isEmpty()) return Result.success(0)
        val now = System.currentTimeMillis()
        val cleanSubjectName = subjectName.trim().ifBlank { "General" }.take(80)
        val cleanSource = sourceFileName?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
        val entities = selected.mapIndexed { idx, draft ->
            Topic(
                id = UUID.randomUUID().toString(),
                subjectId = subjectId,
                subjectName = cleanSubjectName,
                title = draft.title.trim().take(140),
                notesText = draft.notes.trim().take(8000),
                sourceFileName = cleanSource,
                estMinutes = draft.estMinutes.coerceIn(5, 600).toLong(),
                status = TopicStatus.NOT_STARTED.wireValue,
                createdAtMs = now + idx,
                updatedAtMs = now + idx
            )
        }
        dao.upsertTopics(entities)
        Result.success(entities.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateTopic(
        topicId: String,
        title: String,
        notesText: String,
        estMinutes: Int,
        status: TopicStatus
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        dao.updateTopic(
            topicId = topicId,
            title = title.trim().ifBlank { "Untitled Topic" }.take(140),
            notesText = notesText.trim().take(8000),
            estMinutes = estMinutes.coerceIn(5, 600).toLong(),
            status = status.wireValue,
            completedAtMs = if (status == TopicStatus.COMPLETED) now else null,
            updatedAtMs = now
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateTopicStatus(topicId: String, status: TopicStatus): Result<Unit> = try {
        val now = System.currentTimeMillis()
        dao.updateTopicStatus(
            topicId = topicId,
            status = status.wireValue,
            completedAtMs = if (status == TopicStatus.COMPLETED) now else null,
            updatedAtMs = now
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteTopic(topicId: String): Result<Unit> = try {
        dao.deleteTopic(topicId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun createPlannerSlot(
        topicId: String,
        topicTitle: String,
        subjectColorHex: String,
        dateKey: String,
        startMinute: Int,
        endMinute: Int,
        reminderEnabled: Boolean
    ): Result<String> = try {
        val safeStart = startMinute.coerceIn(0, 1435)
        val safeEnd = endMinute.coerceIn(safeStart + 5, 1440)
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        dao.upsertPlannerSlot(
            PlannerSlot(
                id = id,
                topicId = topicId,
                topicTitle = topicTitle.trim().take(140),
                subjectColorHex = subjectColorHex,
                dateKey = dateKey,
                startMinute = safeStart.toLong(),
                endMinute = safeEnd.toLong(),
                reminderEnabled = reminderEnabled,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updatePlannerSlot(
        slotId: String,
        dateKey: String,
        startMinute: Int,
        endMinute: Int,
        reminderEnabled: Boolean
    ): Result<Unit> = try {
        val safeStart = startMinute.coerceIn(0, 1435)
        val safeEnd = endMinute.coerceIn(safeStart + 5, 1440)
        dao.updatePlannerSlot(slotId, dateKey, safeStart.toLong(), safeEnd.toLong(), reminderEnabled, System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deletePlannerSlot(slotId: String): Result<Unit> = try {
        dao.deletePlannerSlot(slotId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun startStudySession(
        topicId: String,
        topicTitle: String,
        subjectName: String,
        slotId: String?,
        durationMin: Int,
        initialNote: String
    ): Result<StudySession> = try {
        val safeDuration = durationMin.coerceIn(5, 240)
        val startAtMs = System.currentTimeMillis()
        val endAtMs = startAtMs + safeDuration * 60_000L
        val session = StudySession(
            id = UUID.randomUUID().toString(),
            topicId = topicId,
            topicTitle = topicTitle.trim().take(140),
            subjectName = subjectName.trim().ifBlank { "General" }.take(80),
            slotId = slotId?.takeIf { it.isNotBlank() }?.take(128),
            durationMin = safeDuration.toLong(),
            startAtMs = startAtMs,
            endAtMs = endAtMs,
            status = SessionStatus.ACTIVE.wireValue,
            tabLeaveCount = 0L,
            alarmStopped = false,
            note = initialNote.trim().take(1000),
            puzzleAttempts = 0L,
            createdAtMs = startAtMs,
            updatedAtMs = startAtMs
        )
        dao.upsertStudySession(session)
        Result.success(session)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateActiveSessionProgress(
        sessionId: String,
        tabLeaveCount: Long,
        note: String,
        puzzleAttempts: Long
    ): Result<Unit> = try {
        dao.updateActiveSessionProgress(
            sessionId = sessionId,
            tabLeaveCount = tabLeaveCount.coerceIn(0L, 1000L),
            note = note.trim().take(1000),
            puzzleAttempts = puzzleAttempts.coerceIn(0L, 20L),
            updatedAtMs = System.currentTimeMillis()
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun finishStudySession(
        sessionId: String,
        status: SessionStatus,
        alarmStopped: Boolean,
        note: String,
        exitReason: String?,
        puzzleAttempts: Long,
        tabLeaveCount: Long
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        dao.finishStudySession(
            sessionId = sessionId,
            status = status.wireValue,
            endedAtMs = now,
            alarmStopped = alarmStopped,
            note = note.trim().take(1000),
            exitReason = exitReason?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            puzzleAttempts = puzzleAttempts.coerceIn(0L, 20L),
            tabLeaveCount = tabLeaveCount.coerceIn(0L, 1000L),
            updatedAtMs = now
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun stopSessionAlarm(sessionId: String): Result<Unit> = try {
        dao.stopSessionAlarm(sessionId, System.currentTimeMillis())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun addCoveredItems(sessionId: String, topicId: String, items: List<String>): Result<Unit> = try {
        val clean = items.map { it.trim().take(300) }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return Result.success(Unit)
        val now = System.currentTimeMillis()
        val entities = clean.mapIndexed { idx, text ->
            CoveredItem(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                topicId = topicId,
                text = text,
                createdAtMs = now + idx,
                updatedAtMs = now + idx
            )
        }
        dao.insertCoveredItems(entities)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun addChatMessage(role: String, content: String, modelUsed: String): Result<Unit> = try {
        val clean = content.trim().take(8000)
        if (clean.isEmpty()) return Result.success(Unit)
        dao.insertChatMessage(
            ChatMessage(
                id = UUID.randomUUID().toString(),
                role = if (role == "model") "model" else "user",
                content = clean,
                modelUsed = modelUsed.take(64),
                createdAtMs = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun clearChatHistory(): Result<Unit> = try {
        dao.clearChatMessages()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun exportAllUserDataJson(
        profile: UserProfile?,
        subjects: List<Subject>,
        topics: List<Topic>,
        slots: List<PlannerSlot>,
        sessions: List<StudySession>,
        coveredItems: List<CoveredItem>
    ): String {
        val root = JSONObject()
        root.put("app", "STUDY PLANNER")
        root.put("creator", "DIVYAM")
        root.put("supportEmail", "rgoenka@gmail.com")
        root.put("storageMode", "offline_device_local")
        root.put("exportedAtMs", System.currentTimeMillis())
        profile?.let {
            root.put(
                "profile",
                JSONObject().apply {
                    put("displayName", it.displayName)
                    put("phone", it.phone)
                    put("email", it.email)
                    put("country", it.country)
                    put("defaultDurationMin", it.defaultDurationMin)
                    put("streakDays", it.streakDays)
                    put("mlSamplesSeen", it.mlSamplesSeen)
                }
            )
        }
        root.put("subjects", JSONArray(subjects.map { JSONObject().put("id", it.id).put("name", it.name).put("colorHex", it.colorHex) }))
        root.put("topics", JSONArray(topics.map {
            JSONObject().put("id", it.id).put("subjectId", it.subjectId).put("title", it.title).put("estMinutes", it.estMinutes).put("status", it.status)
        }))
        root.put("plannerSlots", JSONArray(slots.map {
            JSONObject().put("id", it.id).put("topicTitle", it.topicTitle).put("dateKey", it.dateKey).put("startMinute", it.startMinute).put("endMinute", it.endMinute)
        }))
        root.put("studySessions", JSONArray(sessions.map {
            JSONObject().put("id", it.id).put("topicTitle", it.topicTitle).put("durationMin", it.durationMin).put("status", it.status).put("tabLeaveCount", it.tabLeaveCount).put("exitReason", it.exitReason ?: "")
        }))
        root.put("coveredItems", JSONArray(coveredItems.map {
            JSONObject().put("id", it.id).put("sessionId", it.sessionId).put("text", it.text)
        }))
        return root.toString(2)
    }

    suspend fun deleteAllUserData(): Result<Unit> = try {
        withContext(Dispatchers.IO) {
            db.clearAllTables()
        }
        ProfilePhotoHelper.deleteSavedPhoto(appContext)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun isValidProfileEmail(email: String): Boolean {
    val clean = email.trim()
    return clean.isNotEmpty() && clean.length <= 120 &&
        Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(clean)
}

fun isValidProfilePhone(phone: String): Boolean {
    val digits = phone.filter { it.isDigit() }
    return digits.length in 7..15
}

fun matchesAuthorisedUser(profile: UserProfile, credentialInput: String): Boolean {
    val clean = credentialInput.trim()
    if (clean.isEmpty()) return false
    val emailMatches = profile.email.isNotBlank() &&
        clean.equals(profile.email.trim(), ignoreCase = true)
    val inputDigits = clean.filter { it.isDigit() }
    val savedDigits = profile.phone.filter { it.isDigit() }
    val phoneMatches = savedDigits.length >= 7 && (
        inputDigits == savedDigits ||
            (inputDigits.length >= 10 && savedDigits.length >= 10 &&
                inputDigits.takeLast(10) == savedDigits.takeLast(10))
        )
    return emailMatches || phoneMatches
}
