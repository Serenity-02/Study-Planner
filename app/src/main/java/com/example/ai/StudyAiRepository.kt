package com.example.ai

import android.Manifest
import android.util.Log
import androidx.annotation.RequiresPermission
import com.example.model.ExtractedTopicDraft
import com.example.model.GroundedResponse
import com.example.model.GroundingSource
import com.example.model.PuzzleKind
import com.example.model.PuzzleQuestion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "StudyAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DEEP_THINK_TIMEOUT_MS = 55_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class StudyAiRepository {

    companion object {
        const val MODEL_HYDROGEN = "gemini-4-hydrogen"
        const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
        const val MODEL_LIVE = "gemini-3.1-flash-live-preview"

        private val HELPLINE_SYSTEM_PROMPT = """
            You are the official AI Study Assistant & Customer Helpline for STUDY PLANNER ("Plan it. Lock in. Finish it."), created by DIVYAM.
            Customer support email: rgoenka@gmail.com.

            Knowledge Base (facts you must know):
            1. Subjects & Topics: Students can create subjects, add topics manually, paste lists, or upload TXT/PDF/DOCX files (max 5 MB) to extract topics and review them before saving.
            2. Day & Hour Planner: Schedule study slots on Day/Week views, get overlap warnings, enable 10-minute session reminders, and launch sessions straight from a slot.
            3. Focus Lock & Screen Pinning: Starting a session opens a dark, low-glare full-screen timer backed by stored start/end timestamps, keeps the screen awake, blocks the back button, and counts how many times the student leaves the app. Be 100% honest: no mobile app or website can forcibly lock OS hardware buttons without the user enabling Android Screen Pinning or Guided Access (we provide an in-app Screen Pinning guide).
            4. Completion & Alarm: When the countdown ends, an alarm rings until the student taps "Stop Alarm" and logs which subtopics they covered.
            5. Emergency Exit & Puzzle Unlock: If a student must leave early, they confirm exit and must solve 3 puzzle questions generated from what they covered in the session (or recent covered topics). Wrong answers serve a replacement question; max 10 attempts triggers a 5-minute cooldown. Real-life emergencies can still access device emergency call controls.
            6. Analytics & ML: STUDY PLANNER uses an on-device Logistic Regression model that predicts completion probability and recommends optimal session lengths based on history.

            Guardrails:
            - Be warm, concise, practical, and honest.
            - NEVER ask for passwords, OTPs, credit cards, or secrets.
            - NEVER claim to bypass the Emergency Exit puzzle or promise impossible OS-level hardware locks.
            - For account/billing/bug escalation, recommend emailing rgoenka@gmail.com.
        """.trimIndent()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private val chatPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_HYDROGEN,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content { text(HELPLINE_SYSTEM_PROMPT) }
        )
    }

    private val chatFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FLASH_LITE,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content { text(HELPLINE_SYSTEM_PROMPT) }
        )
    }

    // High Thinking Mode: do NOT set maxOutputTokens so reasoning budget is never truncated.
    private val highThinkingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_HYDROGEN,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = content { text(HELPLINE_SYSTEM_PROMPT) }
        )
    }

    // Google Search Grounding model
    private val searchGroundedPrimaryModel: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_HYDROGEN,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content { text(HELPLINE_SYSTEM_PROMPT) }
        )
    }

    private val searchGroundedFallbackModel: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_FLASH_LITE,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content { text(HELPLINE_SYSTEM_PROMPT) }
        )
    }

    // Topic Extraction Structured Output
    private val topicExtractionSchema = Schema.obj(
        properties = mapOf(
            "topics" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Concise study topic title (max 80 chars)"),
                        "notes" to Schema.string("Key bullet concepts to study (max 400 chars)"),
                        "estMinutes" to Schema.integer("Estimated focus duration between 15 and 90")
                    )
                ),
                description = "Extracted study topics from the uploaded document or pasted notes"
            )
        )
    )

    private fun topicExtractorConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = topicExtractionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTopicExtractor by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_HYDROGEN,
            generationConfig = topicExtractorConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTopicExtractor by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FLASH_LITE,
            generationConfig = topicExtractorConfig(ThinkingLevel.MINIMAL)
        )
    }

    // Emergency Exit Puzzle Structured Output
    private val puzzleSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "kind" to Schema.enumeration(
                            values = listOf("mcq", "true_false", "fill_blank", "numeric", "logic"),
                            description = "Puzzle question format"
                        ),
                        "prompt" to Schema.string("Clear study verification question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "4 choices for mcq, [True, False] for true_false, or empty for fill_blank/numeric"
                        ),
                        "correctAnswer" to Schema.string("Exact expected answer"),
                        "explanation" to Schema.string("Brief 1-sentence explanation")
                    )
                ),
                description = "List of 5 verification puzzle questions"
            )
        )
    )

    private fun puzzleConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = puzzleSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPuzzleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_HYDROGEN,
            generationConfig = puzzleConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPuzzleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FLASH_LITE,
            generationConfig = puzzleConfig(ThinkingLevel.MINIMAL)
        )
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamChatReply(
        historyPairs: List<Pair<String, String>>,
        userMessage: String,
        highThinkingMode: Boolean
    ): Flow<Pair<String, String>> = flow {
        val history = historyPairs.takeLast(12).map { (role, text) ->
            content(if (role == "model") "model" else "user") { text(text) }
        }
        if (highThinkingMode) {
            val acc = StringBuilder()
            withTimeout(DEEP_THINK_TIMEOUT_MS) {
                val chat = highThinkingModel.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        emit(acc.toString() to "$MODEL_HYDROGEN (High Thinking)")
                    }
                }
            }
            if (acc.isBlank()) throw IllegalStateException("High Thinking model returned an empty response.")
        } else {
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val acc = StringBuilder()
                    val chat = chatPrimaryModel.startChat(history = history)
                    chat.sendMessageStream(userMessage).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            emit(acc.toString() to MODEL_HYDROGEN)
                        }
                    }
                    if (acc.isBlank()) throw IllegalStateException("Empty primary response")
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Chat primary timed out; failing over to $MODEL_FLASH_LITE", e)
                streamFallbackChat(history, userMessage) { text -> emit(text to MODEL_FLASH_LITE) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Chat primary transient error; failing over to $MODEL_FLASH_LITE", e)
                streamFallbackChat(history, userMessage) { text -> emit(text to MODEL_FLASH_LITE) }
            }
        }
    }

    private suspend fun streamFallbackChat(
        history: List<Content>,
        userMessage: String,
        onDelta: suspend (String) -> Unit
    ) {
        withTimeout(FALLBACK_TIMEOUT_MS) {
            val acc = StringBuilder()
            val chat = chatFallbackModel.startChat(history = history)
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onDelta(acc.toString())
                }
            }
            if (acc.isBlank()) throw IllegalStateException("Fallback model returned an empty response.")
        }
    }

    suspend fun askWithGoogleSearch(query: String): GroundedResponse {
        val response = runWithFallback(searchGroundedPrimaryModel, searchGroundedFallbackModel) { model ->
            model.generateContent(query)
        }
        val text = response.text?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Search-grounded model returned an empty response.")
        val groundingMeta = response.candidates.firstOrNull()?.groundingMetadata
        val searchHtml = groundingMeta?.searchEntryPoint?.renderedContent
        val sources = groundingMeta?.groundingChunks.orEmpty().mapNotNull { chunk ->
            val web = chunk.web
            val uri = web?.uri
            if (!uri.isNullOrBlank()) {
                GroundingSource(
                    title = web.title?.takeIf { it.isNotBlank() } ?: uri,
                    uri = uri
                )
            } else null
        }.distinctBy { it.uri }

        return GroundedResponse(
            text = text,
            sources = sources,
            searchEntryHtml = searchHtml
        )
    }

    suspend fun generateDeepStudyDiagnostic(summaryPrompt: String): String {
        val buffer = StringBuilder()
        withTimeout(DEEP_THINK_TIMEOUT_MS) {
            highThinkingModel.generateContentStream(summaryPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
        }
        return buffer.toString().ifBlank {
            throw IllegalStateException("Deep diagnostic returned an empty response.")
        }
    }

    suspend fun extractTopicsFromText(rawText: String, subjectName: String): List<ExtractedTopicDraft> {
        val trimmed = rawText.trim().take(12000)
        val prompt = """
            Extract 3 to 8 concrete, study-ready topics for the subject "$subjectName" from the source text below.
            Keep each title concise (under 80 chars), include key sub-concepts in notes (under 350 chars),
            and assign a realistic estimated focus duration between 20 and 90 minutes.

            SOURCE TEXT:
            $trimmed
        """.trimIndent()

        val jsonStr = runWithFallback(primaryTopicExtractor, fallbackTopicExtractor) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonStr.isBlank()) throw IllegalStateException("Model returned empty topic extraction JSON.")
        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("topics")
        return (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            ExtractedTopicDraft(
                title = obj.optString("title", "Study Topic ${i + 1}").take(140),
                notes = obj.optString("notes", "").take(2000),
                estMinutes = obj.optInt("estMinutes", 30).coerceIn(10, 180),
                selected = true
            )
        }
    }

    suspend fun generateEmergencyPuzzles(
        topicTitle: String,
        topicNotes: String,
        coveredItems: List<String>
    ): Pair<List<PuzzleQuestion>, Boolean> {
        val coveredSummary = if (coveredItems.isNotEmpty()) {
            coveredItems.joinToString("\n- ", prefix = "- ")
        } else {
            "(No explicit subtopics logged yet; use topic title and study notes.)"
        }

        val prompt = """
            A student is attempting an Emergency Exit from a Focus Lock study session.
            Generate 5 diverse verification puzzle questions based on what they covered so far so they prove genuine study engagement before unlocking.
            Mix question types: mcq (4 options), true_false (options: ["True", "False"]), fill_blank (short 1-2 word answer, empty options), numeric, and logic.

            Topic: $topicTitle
            Study Notes: ${topicNotes.take(3000)}
            Covered Items:
            $coveredSummary
        """.trimIndent()

        return try {
            val jsonStr = runWithFallback(primaryPuzzleModel, fallbackPuzzleModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (jsonStr.isBlank()) throw IllegalStateException("Empty puzzle JSON")
            val root = JSONObject(jsonStr)
            val arr = root.getJSONArray("questions")
            val parsed = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val optsArr = o.optJSONArray("options")
                val opts = if (optsArr != null) (0 until optsArr.length()).map { optsArr.getString(it) } else emptyList()
                PuzzleQuestion(
                    id = UUID.randomUUID().toString(),
                    kind = PuzzleKind.fromWire(o.optString("kind", "mcq")),
                    prompt = o.getString("prompt"),
                    options = opts,
                    correctAnswer = o.getString("correctAnswer"),
                    explanation = o.optString("explanation", "")
                )
            }
            if (parsed.size >= 3) parsed to false else buildSafetyFallbackPuzzles(topicTitle, coveredItems) to true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI puzzle generation failed; using deterministic safety fallback so user is not trapped", e)
            buildSafetyFallbackPuzzles(topicTitle, coveredItems) to true
        }
    }

    /**
     * Safety net ONLY for Emergency Exit if the device is offline during an active Focus Lock,
     * ensuring a student can never be locked out of exiting an active session.
     */
    private fun buildSafetyFallbackPuzzles(
        topicTitle: String,
        coveredItems: List<String>
    ): List<PuzzleQuestion> {
        val anchor = coveredItems.firstOrNull()?.take(40) ?: topicTitle.take(40)
        return listOf(
            PuzzleQuestion(
                id = "fb_1",
                kind = PuzzleKind.LOGIC,
                prompt = "Quick focus check while offline: If a 60-minute study block is split into 3 equal rounds with 5-minute breaks between rounds, how many total break minutes occur?",
                options = listOf("5", "10", "15", "20"),
                correctAnswer = "10",
                explanation = "There are 2 breaks between 3 rounds (2 × 5 = 10 minutes)."
            ),
            PuzzleQuestion(
                id = "fb_2",
                kind = PuzzleKind.NUMERIC,
                prompt = "Focus math check: You studied \"$anchor\" for 18 minutes of a 45-minute goal. How many minutes remain?",
                options = emptyList(),
                correctAnswer = "27",
                explanation = "45 - 18 = 27 minutes."
            ),
            PuzzleQuestion(
                id = "fb_3",
                kind = PuzzleKind.TRUE_FALSE,
                prompt = "True or False: Leaving the Focus Lock screen logs an interruption count, while Emergency Exit records your exit reason.",
                options = listOf("True", "False"),
                correctAnswer = "True",
                explanation = "Both leave counts and emergency exit reasons are logged to your study history."
            ),
            PuzzleQuestion(
                id = "fb_4",
                kind = PuzzleKind.NUMERIC,
                prompt = "Mental math check: What is 14 × 6?",
                options = emptyList(),
                correctAnswer = "84",
                explanation = "14 × 6 = 84."
            )
        )
    }

    @OptIn(PublicPreviewAPI::class)
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun startLiveVoiceSession(): LiveSession {
        val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
            modelName = MODEL_LIVE,
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice("AOEDE"))
            },
            systemInstruction = content { text(HELPLINE_SYSTEM_PROMPT) }
        )
        val session = liveModel.connect()
        session.startAudioConversation()
        return session
    }
}
