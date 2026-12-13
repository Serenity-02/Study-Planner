package com.example

import com.example.data.isValidProfileEmail
import com.example.data.isValidProfilePhone
import com.example.data.matchesAuthorisedUser
import com.example.model.UserProfile
import com.example.viewmodel.formatCountdown
import com.example.viewmodel.formatMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyPlannerUnitTest {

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
