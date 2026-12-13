package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.ChatMessage
import com.example.model.CoveredItem
import com.example.model.PlannerSlot
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.Topic
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow

class StudyConverters {
    @TypeConverter
    fun fromDoubleList(list: List<Double>): String = list.joinToString(",")

    @TypeConverter
    fun toDoubleList(raw: String): List<Double> {
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toDoubleOrNull() }
    }
}

@Dao
interface StudyDao {
    // User Profile
    @Query("SELECT * FROM user_profile WHERE id = :id LIMIT 1")
    fun observeProfile(id: String = UserProfile.LOCAL_PROFILE_ID): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = :id LIMIT 1")
    suspend fun getProfileOnce(id: String = UserProfile.LOCAL_PROFILE_ID): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfile)

    @Query("UPDATE user_profile SET isLoggedIn = :isLoggedIn, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun setLoggedIn(id: String = UserProfile.LOCAL_PROFILE_ID, isLoggedIn: Boolean, updatedAtMs: Long)

    @Query("DELETE FROM user_profile")
    suspend fun clearProfile()

    // Subjects
    @Query("SELECT * FROM subjects ORDER BY createdAtMs ASC")
    fun observeSubjects(): Flow<List<Subject>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubject(subject: Subject)

    @Query("UPDATE subjects SET name = :name, colorHex = :colorHex, updatedAtMs = :updatedAtMs WHERE id = :subjectId")
    suspend fun updateSubject(subjectId: String, name: String, colorHex: String, updatedAtMs: Long)

    @Query("DELETE FROM subjects WHERE id = :subjectId")
    suspend fun deleteSubject(subjectId: String)

    // Topics
    @Query("SELECT * FROM topics ORDER BY createdAtMs DESC")
    fun observeTopics(): Flow<List<Topic>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTopic(topic: Topic)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTopics(topics: List<Topic>)

    @Query("UPDATE topics SET title = :title, notesText = :notesText, estMinutes = :estMinutes, status = :status, completedAtMs = COALESCE(:completedAtMs, completedAtMs), updatedAtMs = :updatedAtMs WHERE id = :topicId")
    suspend fun updateTopic(topicId: String, title: String, notesText: String, estMinutes: Long, status: String, completedAtMs: Long?, updatedAtMs: Long)

    @Query("UPDATE topics SET status = :status, completedAtMs = COALESCE(:completedAtMs, completedAtMs), updatedAtMs = :updatedAtMs WHERE id = :topicId")
    suspend fun updateTopicStatus(topicId: String, status: String, completedAtMs: Long?, updatedAtMs: Long)

    @Query("DELETE FROM topics WHERE id = :topicId")
    suspend fun deleteTopic(topicId: String)

    // Planner Slots
    @Query("SELECT * FROM planner_slots ORDER BY startMinute ASC")
    fun observePlannerSlots(): Flow<List<PlannerSlot>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlannerSlot(slot: PlannerSlot)

    @Query("UPDATE planner_slots SET dateKey = :dateKey, startMinute = :startMinute, endMinute = :endMinute, reminderEnabled = :reminderEnabled, updatedAtMs = :updatedAtMs WHERE id = :slotId")
    suspend fun updatePlannerSlot(slotId: String, dateKey: String, startMinute: Long, endMinute: Long, reminderEnabled: Boolean, updatedAtMs: Long)

    @Query("DELETE FROM planner_slots WHERE id = :slotId")
    suspend fun deletePlannerSlot(slotId: String)

    // Study Sessions
    @Query("SELECT * FROM study_sessions ORDER BY startAtMs DESC")
    fun observeStudySessions(): Flow<List<StudySession>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudySession(session: StudySession)

    @Query("UPDATE study_sessions SET tabLeaveCount = :tabLeaveCount, note = :note, puzzleAttempts = :puzzleAttempts, updatedAtMs = :updatedAtMs WHERE id = :sessionId")
    suspend fun updateActiveSessionProgress(sessionId: String, tabLeaveCount: Long, note: String, puzzleAttempts: Long, updatedAtMs: Long)

    @Query("UPDATE study_sessions SET status = :status, endedAtMs = :endedAtMs, alarmStopped = :alarmStopped, note = :note, exitReason = :exitReason, puzzleAttempts = :puzzleAttempts, tabLeaveCount = :tabLeaveCount, updatedAtMs = :updatedAtMs WHERE id = :sessionId")
    suspend fun finishStudySession(
        sessionId: String,
        status: String,
        endedAtMs: Long,
        alarmStopped: Boolean,
        note: String,
        exitReason: String?,
        puzzleAttempts: Long,
        tabLeaveCount: Long,
        updatedAtMs: Long
    )

    @Query("UPDATE study_sessions SET alarmStopped = 1, updatedAtMs = :updatedAtMs WHERE id = :sessionId")
    suspend fun stopSessionAlarm(sessionId: String, updatedAtMs: Long)

    // Covered Items
    @Query("SELECT * FROM covered_items ORDER BY createdAtMs DESC")
    fun observeCoveredItems(): Flow<List<CoveredItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoveredItems(items: List<CoveredItem>)

    // Chat Messages
    @Query("SELECT * FROM chat_messages ORDER BY createdAtMs ASC")
    fun observeChatMessages(): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()
}

@Database(
    entities = [
        UserProfile::class,
        Subject::class,
        Topic::class,
        PlannerSlot::class,
        StudySession::class,
        CoveredItem::class,
        ChatMessage::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(StudyConverters::class)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao

    companion object {
        @Volatile
        private var INSTANCE: StudyDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN isLoggedIn INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): StudyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyDatabase::class.java,
                    "study_planner_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
