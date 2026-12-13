package com.example

import com.example.data.isValidProfileEmail
import com.example.data.isValidProfilePhone
import com.example.data.matchesAuthorisedUser
import com.example.ml.FocusFeatures
import com.example.ml.FocusLogisticRegression
import com.example.model.UserProfile
import com.example.viewmodel.formatCountdown
import com.example.viewmodel.formatMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyPlannerUnitTest {

    @Test
    fun logisticRegression_predictsHigherForFocusedProfileThanDistractedProfile() {
        val focused = FocusFeatures(
            durationMin = 25,
            hourOfDay = 10,
            avgLeavesPerSession = 0.0,
            historicalEarlyExitRate = 0.0,
            streakDays = 5,
            notesLength = 350
        )
        val distracted = FocusFeatures(
            durationMin = 120,
            hourOfDay = 2,
            avgLeavesPerSession = 6.0,
            historicalEarlyExitRate = 0.75,
            streakDays = 0,
            notesLength = 0
        )

        val pFocused = FocusLogisticRegression.predictProbability(
            FocusLogisticRegression.DEFAULT_WEIGHTS,
            FocusLogisticRegression.DEFAULT_BIAS,
            focused
        )
        val pDistracted = FocusLogisticRegression.predictProbability(
            FocusLogisticRegression.DEFAULT_WEIGHTS,
            FocusLogisticRegression.DEFAULT_BIAS,
            distracted
        )

        assertTrue("Focused probability should be > 0.70, was $pFocused", pFocused > 0.70)
        assertTrue("Distracted probability should be < focused ($pDistracted < $pFocused)", pDistracted < pFocused)
    }

    @Test
    fun logisticRegression_onlineSgdIncreasesProbabilityAfterCompletedSession() {
        val features = FocusFeatures(
            durationMin = 45,
            hourOfDay = 14,
            avgLeavesPerSession = 1.0,
            historicalEarlyExitRate = 0.2,
            streakDays = 2,
            notesLength = 200
        )
        val before = FocusLogisticRegression.predictProbability(
            FocusLogisticRegression.DEFAULT_WEIGHTS,
            FocusLogisticRegression.DEFAULT_BIAS,
            features
        )
        val (newW, newB) = FocusLogisticRegression.trainOnlineStep(
            FocusLogisticRegression.DEFAULT_WEIGHTS,
            FocusLogisticRegression.DEFAULT_BIAS,
            features,
            completed = true
        )
        val after = FocusLogisticRegression.predictProbability(newW, newB, features)
        assertTrue("Expected P(complete) to increase after positive SGD update", after > before)
    }

    @Test
    fun timeFormatters_formatCorrectly() {
        assertEquals("09:05", formatMinutes(545))
        assertEquals("00:25:00", formatCountdown(25 * 60_000L))
        assertEquals("01:02:03", formatCountdown((3600 + 120 + 3) * 1000L))
    }

    @Test
    fun profileValidators_validateEmailAndPhone() {
        assertTrue(isValidProfileEmail("student@gmail.com"))
        assertFalse(isValidProfileEmail(""))
        assertFalse(isValidProfileEmail("invalid-email"))

        assertTrue(isValidProfilePhone("+91 98765 43210"))
        assertTrue(isValidProfilePhone("9876543210"))
        assertFalse(isValidProfilePhone("123"))
    }

    @Test
    fun authorisedUserMatcher_verifiesRegisteredEmailOrPhone() {
        val profile = UserProfile(
            displayName = "Divyam",
            phone = "+91 98765 43210",
            email = "Divyam.Study@gmail.com",
            country = "India"
        )
        assertTrue(matchesAuthorisedUser(profile, "divyam.study@gmail.com"))
        assertTrue(matchesAuthorisedUser(profile, "+91 98765 43210"))
        assertTrue(matchesAuthorisedUser(profile, "9876543210"))
        assertFalse(matchesAuthorisedUser(profile, ""))
        assertFalse(matchesAuthorisedUser(profile, "intruder@gmail.com"))
        assertFalse(matchesAuthorisedUser(profile, "1111111111"))
    }
}
