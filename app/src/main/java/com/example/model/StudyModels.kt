package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class TopicStatus(val wireValue: String, val label: String) {
    NOT_STARTED("not_started", "Not Started"),
    IN_PROGRESS("in_progress", "In Progress"),
    COMPLETED("completed", "Completed");

    companion object {
        fun fromWire(raw: String?): TopicStatus =
            entries.firstOrNull { it.wireValue == raw } ?: NOT_STARTED
    }
}

enum class SessionStatus(val wireValue: String, val label: String) {
    ACTIVE("active", "Active"),
    COMPLETED("completed", "Completed"),
    EXITED_EARLY("exited_early", "Exited Early");

    companion object {
        fun fromWire(raw: String?): SessionStatus =
            entries.firstOrNull { it.wireValue == raw } ?: ACTIVE
    }
}

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: String = LOCAL_PROFILE_ID,
    val displayName: String = "Student",
    val phone: String = "",
    val email: String = "",
    val country: String = "",
    val dpPath: String? = null,
    val defaultDurationMin: Long = 25L,
    val alarmSoundEnabled: Boolean = true,
    val darkModePreference: String = "system",
    val streakDays: Long = 0L,
    val mlWeights: List<Double> = listOf(0.25, -0.35, 0.30, -0.55, 0.40, -0.45),
    val mlBias: Double = 0.45,
    val mlSamplesSeen: Long = 0L,
    val isLoggedIn: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val LOCAL_PROFILE_ID = "local_profile"
    }
}

@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val colorHex: String = "#3B3F8F",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "topics")
data class Topic(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val subjectId: String = "",
    val subjectName: String = "",
    val title: String = "",
    val notesText: String = "",
    val sourceFileName: String? = null,
    val estMinutes: Long = 30L,
    val status: String = TopicStatus.NOT_STARTED.wireValue,
    val completedAtMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun parsedStatus(): TopicStatus = TopicStatus.fromWire(status)
}

@Entity(tableName = "planner_slots")
data class PlannerSlot(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val topicId: String = "",
    val topicTitle: String = "",
    val subjectColorHex: String = "#3B3F8F",
    val dateKey: String = "",
    val startMinute: Long = 540L,
    val endMinute: Long = 585L,
    val reminderEnabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_sessions")
data class StudySession(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val topicId: String = "",
    val topicTitle: String = "",
    val subjectName: String = "",
    val slotId: String? = null,
    val durationMin: Long = 25L,
    val startAtMs: Long = 0L,
    val endAtMs: Long = 0L,
    val endedAtMs: Long? = null,
    val status: String = SessionStatus.ACTIVE.wireValue,
    val tabLeaveCount: Long = 0L,
    val alarmStopped: Boolean = false,
    val note: String = "",
    val exitReason: String? = null,
    val puzzleAttempts: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun parsedStatus(): SessionStatus = SessionStatus.fromWire(status)
}

@Entity(tableName = "covered_items")
data class CoveredItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sessionId: String = "",
    val topicId: String = "",
    val text: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val role: String = "user",
    val content: String = "",
    val modelUsed: String = "gemini-4-hydrogen",
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class PuzzleKind(val wireValue: String, val label: String) {
    MCQ("mcq", "Multiple Choice"),
    TRUE_FALSE("true_false", "True / False"),
    FILL_BLANK("fill_blank", "Fill in the Blank"),
    NUMERIC("numeric", "Numeric"),
    LOGIC("logic", "Logic Check");

    companion object {
        fun fromWire(raw: String?): PuzzleKind =
            entries.firstOrNull { it.wireValue == raw } ?: MCQ
    }
}

data class PuzzleQuestion(
    val id: String,
    val kind: PuzzleKind,
    val prompt: String,
    val options: List<String> = emptyList(),
    val correctAnswer: String,
    val explanation: String
)

data class ExtractedTopicDraft(
    val title: String,
    val notes: String,
    val estMinutes: Int,
    val selected: Boolean = true
)

data class GroundingSource(
    val title: String,
    val uri: String
)

data class GroundedResponse(
    val text: String,
    val sources: List<GroundingSource>,
    val searchEntryHtml: String?
)
