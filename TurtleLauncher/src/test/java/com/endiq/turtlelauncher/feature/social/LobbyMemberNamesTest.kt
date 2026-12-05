package com.endiq.turtlelauncher.feature.social

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test

class LobbyMemberNamesTest {
    private fun members(json: String): List<String> =
        JsonParser.parseString(json).asJsonObject.arrayField("members").toLobbyMemberNames()

    @Test
    fun `missing null and non-array rosters are empty`() {
        assertEquals(emptyList<String>(), members("{}"))
        assertEquals(emptyList<String>(), members("{\"members\":null}"))
        assertEquals(emptyList<String>(), members("{\"members\":{}}"))
        assertEquals(emptyList<String>(), members("{\"members\":[]}"))
    }

    @Test
    fun `malformed entries are skipped without dropping valid members`() {
        val json = """{"members":["Alice",null,{},["x","y"],"Bob",42,false]}"""

        // Gson's asString also accepts primitive numbers and booleans, as before.
        assertEquals(listOf("Alice", "Bob", "42", "false"), members(json))
    }
}
