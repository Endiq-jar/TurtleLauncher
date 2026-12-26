package com.endiq.turtlelauncher.feature.log

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogPrivacyTest {
    @Test
    fun `redacts common authorization secrets while retaining diagnostic context`() {
        val source = "Authorization: Bearer abc.def_token\naccess_token=refresh-secret\nCaused by: java.io.IOException"
        val result = CrashLogPrivacy.redact(source)
        assertFalse(result.contains("abc.def_token"))
        assertFalse(result.contains("refresh-secret"))
        assertTrue(result.contains("[redacted]"))
        assertTrue(result.contains("Caused by: java.io.IOException"))
    }

    @Test
    fun `caps publicly uploadable text`() {
        val result = CrashLogPrivacy.redact("x".repeat(600_000))
        assertTrue(result.length <= 512 * 1024)
    }
}
