package com.endiq.turtlelauncher.feature.version

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class RuntimeOptionsTest {
    private val prefix = "turtle://"

    @Test
    fun `empty runtime list exposes only auto and migrates removed engine sentinels`() {
        val options = RuntimeOptions(prefix, emptyList())

        assertEquals(1, options.options.size)
        assertEquals(options.autoIndex, options.selectedIndex(""))
        assertEquals(options.autoIndex, options.selectedIndex("starling"))
        assertEquals(options.autoIndex, options.selectedIndex("horizon"))
        assertEquals(options.autoIndex, options.selectedIndex(" HORIZON "))
        assertEquals("", options.optionAt(0)!!.javaDir)
        assertNull(options.optionAt(1))
    }

    @Test
    fun `Rust Runtime is an explicit opt-in row only when the 26 point 3 editor enables it`() {
        val options = RuntimeOptions(prefix, emptyList(), includeRustRuntime = true)

        assertEquals(2, options.options.size)
        assertEquals(RuntimeOption.Kind.RUST, options.optionAt(1)!!.kind)
        assertEquals(RuntimeOption.RUST_RUNTIME_VALUE, options.optionAt(1)!!.javaDir)
        assertEquals(1, options.selectedIndex(RuntimeOption.RUST_RUNTIME_VALUE))
        assertEquals(options.autoIndex, options.selectedIndex("starling"))
        assertEquals(options.autoIndex, options.selectedIndex("horizon"))
    }

    @Test
    fun `Rust Runtime does not shadow installed JVM rows`() {
        val options = RuntimeOptions(
            prefix,
            listOf(RuntimeOptions.RuntimeEntry("Java 17", "17.0.12")),
            includeRustRuntime = true,
        )

        val javaIndex = options.selectedIndex(prefix + "Java 17")
        assertEquals(2, javaIndex)
        assertEquals(prefix + "Java 17", options.optionAt(javaIndex)!!.javaDir)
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
