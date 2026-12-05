package com.endiq.turtlelauncher.plugins.driver

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverTest {
    @Test
    fun `a plugin needs both a name and a library path`() {
        assertTrue(Driver("Turnip", "/data/app/lib").isValidPlugin())
        assertFalse(Driver("", "/data/app/lib").isValidPlugin())
        assertFalse(Driver("  ", "/data/app/lib").isValidPlugin())
        assertFalse(Driver("Turnip", "").isValidPlugin())
        assertFalse(Driver("Turnip", " \t ").isValidPlugin())
    }
}
