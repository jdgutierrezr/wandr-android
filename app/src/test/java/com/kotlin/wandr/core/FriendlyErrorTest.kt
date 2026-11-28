package com.kotlin.wandr.core

import com.kotlin.wandr.core.error.friendly
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendlyErrorTest {

    @Test
    fun `supabase codes become readable messages`() {
        assertEquals("Wrong email or password", friendly("invalid_credentials"))
        assertEquals("Something went wrong. Please try again", friendly("some_new_code"))
    }

    @Test
    fun `server messages that are already sentences stay the same`() {
        assertEquals("Quest is not in progress", friendly("Quest is not in progress"))
    }
}
