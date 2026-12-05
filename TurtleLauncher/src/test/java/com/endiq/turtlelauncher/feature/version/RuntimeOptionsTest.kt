package com.endiq.turtlelauncher.feature.version

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeOptionsTest {
    private val prefix = "turtle://"

    @Test
    fun `empty runtime list keeps auto and horizon as distinct safe rows`() {
        val options = RuntimeOptions(prefix, emptyList())

        assertEquals(2, options.options.size)
        assertEquals(0, options.selectedIndex(""))
        assertEquals(1, options.selectedIndex("horizon"))
        assertEquals("", options.optionAt(0)!!.javaDir)
        assertEquals("horizon", options.optionAt(1)!!.javaDir)
        assertNull(options.optionAt(2))
    }

    @Test
    fun `display index resolves to the matching stored runtime value`() {
        val options = RuntimeOptions(
            prefix,
            listOf(
                RuntimeOptions.RuntimeEntry("Java 8", "1.8.0_442"),
                RuntimeOptions.RuntimeEntry("Java 17", "17.0.12"),
            ),
        )

        val index = options.selectedIndex(prefix + "Java 17")
        val selected = options.optionAt(index)!!
        assertEquals(2, index)
        assertEquals(prefix + "Java 17", selected.javaDir)
    }

    @Test
    fun `removed or unknown saved runtime falls back to auto instead of another runtime`() {
        val options = RuntimeOptions(
            prefix,
            listOf(RuntimeOptions.RuntimeEntry("Java 17", "17.0.12")),
        )

        assertEquals(options.autoIndex, options.selectedIndex(prefix + "Deleted Java"))
        assertEquals(options.autoIndex, options.selectedIndex(""))
        assertEquals("", options.optionAt(options.selectedIndex(prefix + "Deleted Java"))!!.javaDir)
    }

    @Test
    fun `horizon wins over auto even when it is the last row`() {
        val options = RuntimeOptions(prefix, emptyList())

        val horizon = options.optionAt(options.selectedIndex(" HORIZON "))!!
        assertEquals(RuntimeOption.Kind.HORIZON, horizon.kind)
        assertEquals(RuntimeOption.HORIZON_RUNTIME, horizon.javaDir)
        assertTrue(horizon.isSelectable)
    }

    @Test
    fun `corrupt runtimes remain visible but cannot be selected`() {
        val options = RuntimeOptions(
            prefix,
            listOf(RuntimeOptions.RuntimeEntry("Broken", null)),
        )

        val broken = options.optionAt(1)!!
        assertFalse(broken.isSelectable)
        assertEquals("", broken.javaDir)
        // A stale config pointing at it is normalised to Auto select.
        assertEquals(options.autoIndex, options.selectedIndex(prefix + "Broken"))
    }
}
