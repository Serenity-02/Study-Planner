package com.example.ml

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln

data class FocusFeatures(
    val durationMin: Int,
    val hourOfDay: Int,
    val avgLeavesPerSession: Double,
    val historicalEarlyExitRate: Double,
    val streakDays: Int,
    val notesLength: Int
) {
    fun toVector(): DoubleArray = doubleArrayOf(
        // x0: Duration pressure centered at 45m (longer blocks have higher fatigue risk)
        ((durationMin - 45.0) / 45.0).coerceIn(-1.0, 4.5),
        // x1: Circadian alignment (morning/afternoon vs very late night)
        cos(2.0 * PI * (hourOfDay - 10.0) / 24.0),
        // x2: Historical app-leave distraction tendency
        (avgLeavesPerSession / 5.0).coerceIn(0.0, 2.0),
        // x3: Historical early-exit rate
        historicalEarlyExitRate.coerceIn(0.0, 1.0),
        // x4: Streak momentum (0..1)
        (streakDays / 7.0).coerceIn(0.0, 1.5),
        // x5: Topic preparedness based on study notes/covered detail
        (notesLength / 500.0).coerceIn(0.0, 1.5)
    )
}

data class FocusPrediction(
    val completionProbability: Double,
    val riskLabel: String,
    val recommendedDurationMin: Int,
    val topPositiveDriver: String,
    val topRiskDriver: String,
    val samplesTrained: Int
)

/**
 * Pure Kotlin On-Device Logistic Regression Engine.
 * Models P(session_completed | x) = sigmoid(w · x + b) and updates weights
 * via online SGD + L2 regularization after every real study session.
 */
object FocusLogisticRegression {

    val DEFAULT_WEIGHTS = listOf(
        -0.42, // w0: longer duration reduces completion prob slightly
        0.35,  // w1: daytime circadian alignment boosts completion
        -0.55, // w2: high tab-leave average lowers completion prob
        -0.78, // w3: past early exits lower completion prob
        0.48,  // w4: active streak reinforces completion
        0.32   // w5: rich notes / clear scope improves focus
    )
    const val DEFAULT_BIAS = 0.65

    private const val LEARNING_RATE = 0.14
    private const val L2_PENALTY = 0.01

    private val FEATURE_LABELS = listOf(
        "Session length",
        "Time-of-day rhythm",
        "App-leave frequency",
        "Past early exits",
        "Daily streak momentum",
        "Topic notes readiness"
    )

    fun sigmoid(z: Double): Double {
        val clamped = z.coerceIn(-20.0, 20.0)
        return 1.0 / (1.0 + exp(-clamped))
    }

    fun predictProbability(
        weights: List<Double>,
        bias: Double,
        features: FocusFeatures
    ): Double {
        val w = normalizedWeights(weights)
        val x = features.toVector()
        var z = bias
        for (i in 0 until 6) {
            z += w[i] * x[i]
        }
        return sigmoid(z)
    }

    fun predictWithRecommendations(
        weights: List<Double>,
        bias: Double,
        samplesSeen: Int,
        plannedDurationMin: Int,
        hourOfDay: Int,
        avgLeaves: Double,
        exitRate: Double,
        streakDays: Int,
        notesLength: Int
    ): FocusPrediction {
        val w = normalizedWeights(weights)
        val features = FocusFeatures(
            durationMin = plannedDurationMin,
            hourOfDay = hourOfDay,
            avgLeavesPerSession = avgLeaves,
            historicalEarlyExitRate = exitRate,
            streakDays = streakDays,
            notesLength = notesLength
        )
        val prob = predictProbability(w, bias, features)
        val riskLabel = when {
            prob >= 0.78 -> "High Focus Readiness"
            prob >= 0.55 -> "Moderate Distraction Risk"
            else -> "Elevated Exit Risk"
        }

        val candidates = listOf(25, 45, 60, 90)
        val optimalDuration = candidates.maxByOrNull { dur ->
            val pDur = predictProbability(w, bias, features.copy(durationMin = dur))
            if (pDur >= 0.65) dur * pDur else dur * pDur * 0.5
        } ?: 25

        val x = features.toVector()
        val contributions = (0 until 6).map { i -> i to (w[i] * x[i]) }
        val bestPosIdx = contributions.maxByOrNull { it.second }?.first ?: 4
        val worstNegIdx = contributions.minByOrNull { it.second }?.first ?: 2

        return FocusPrediction(
            completionProbability = prob,
            riskLabel = riskLabel,
            recommendedDurationMin = optimalDuration,
            topPositiveDriver = FEATURE_LABELS[bestPosIdx],
            topRiskDriver = FEATURE_LABELS[worstNegIdx],
            samplesTrained = samplesSeen
        )
    }

    /**
     * Performs one online Stochastic Gradient Descent step on binary outcome:
     * targetY = 1.0 (completed) or 0.0 (exited_early).
     */
    fun trainOnlineStep(
        weights: List<Double>,
        bias: Double,
        features: FocusFeatures,
        completed: Boolean
    ): Pair<List<Double>, Double> {
        val w = normalizedWeights(weights).toMutableList()
        val x = features.toVector()
        val p = predictProbability(w, bias, features)
        val target = if (completed) 1.0 else 0.0
        val error = target - p

        for (i in 0 until 6) {
            val updated = w[i] + LEARNING_RATE * (error * x[i] - L2_PENALTY * w[i])
            w[i] = updated.coerceIn(-4.0, 4.0)
        }
        val newBias = (bias + LEARNING_RATE * error).coerceIn(-4.0, 4.0)
        return w to newBias
    }

    fun binaryCrossEntropy(prob: Double, completed: Boolean): Double {
        val p = prob.coerceIn(1e-6, 1.0 - 1e-6)
        return if (completed) -ln(p) else -ln(1.0 - p)
    }

    fun normalizedWeights(weights: List<Double>): List<Double> =
        if (weights.size == 6) weights else DEFAULT_WEIGHTS
}
