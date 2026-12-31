package com.endiq.turtlelauncher.launch

import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class SdlAndroidJniPrepTest {
    @Test
    fun `successful UI setup is accepted`() {
        SdlAndroidJniPrep.validateUiSetup(completed = true, failure = null)
    }

    @Test
    fun `UI setup timeout refuses to continue into SDL startup`() {
        val error = assertThrows(IllegalStateException::class.java) {
            SdlAndroidJniPrep.validateUiSetup(completed = false, failure = null)
        }
        org.junit.Assert.assertTrue(error.message.orEmpty().contains("UI thread did not run"))
    }

    @Test
    fun `UI setup failure is propagated instead of being logged and ignored`() {
        val cause = IllegalArgumentException("surface registration failed")
        val error = assertThrows(IllegalStateException::class.java) {
            SdlAndroidJniPrep.validateUiSetup(completed = true, failure = cause)
        }
        assertSame(cause, error.cause)
    }
}
