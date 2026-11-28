package com.kotlin.wandr.ui

import com.kotlin.wandr.ui.feature.developer.isDeveloperPassword
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeveloperPasswordTest {

    @Test
    fun `only the configured password opens the developer view`() {
        assertTrue(isDeveloperPassword("secret", "secret"))
        assertFalse(isDeveloperPassword("Secret", "secret"))
        assertFalse(isDeveloperPassword("", ""))
    }
}
