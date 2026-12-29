package com.endiq.turtlelauncher.feature.terracotta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerracottaHostCodeStateTest {
    private fun parse(json: String) = TerracottaState.parse(json)

    @Test
    fun `host code parses when optional profile metadata is absent`() {
        val state = parse("""
            {"index":7,"state":"host-ok","room":"TURTLE-123"}
        """.trimIndent()) as TerracottaState.HostOK

        assertEquals("TURTLE-123", state.code)
        assertTrue(state.profiles.isEmpty())
    }

    @Test
    fun `host code accepts aliases and nested room payloads`() {
        val blankRoom = parse("""
            {"index":8,"state":"host-ok","room":" ","code":"ROOM-CODE"}
        """.trimIndent()) as TerracottaState.HostOK
        val nestedRoom = parse("""
            {"index":9,"state":"host-ok","room":{"invite_code":"NESTED-CODE"}}
        """.trimIndent()) as TerracottaState.HostOK

        assertEquals("ROOM-CODE", blankRoom.code)
        assertEquals("NESTED-CODE", nestedRoom.code)
    }

    @Test
    fun `same index host code update is published but unchanged snapshot is ignored`() {
        val waiting = parse("""{"index":3,"state":"host-starting"}""")
        val blankHost = parse("""
            {"index":3,"state":"host-ok","room":"","profile_index":0,"profiles":[]}
        """.trimIndent())
        val completedHost = parse("""
            {"index":3,"state":"host-ok","code":"READY-CODE","profile_index":0,"profiles":[]}
        """.trimIndent())
        val identicalHost = parse("""
            {"index":3,"state":"host-ok","room":"READY-CODE","profile_index":0,"profiles":[]}
        """.trimIndent())

        assertTrue(TerracottaState.shouldPublish(waiting, blankHost))
        assertTrue(TerracottaState.shouldPublish(blankHost, completedHost))
        assertFalse(TerracottaState.shouldPublish(completedHost, identicalHost))
        assertTrue(TerracottaState.shouldPublish(completedHost,
            parse("""{"index":4,"state":"host-ok","room":"READY-CODE"}""")))
    }
}
