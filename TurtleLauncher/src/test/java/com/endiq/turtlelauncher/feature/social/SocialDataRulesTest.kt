package com.endiq.turtlelauncher.feature.social

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialDataRulesTest {
    @Test
    fun `duplicate records are collapsed and invalid unread counts are normalised`() {
        val friend = SocialFriend("turtle:1", SocialSource.TURTLE, "Alice")
        val request = FriendRequest("r1", SocialSource.TURTLE, "Bob", direction = FriendRequestDirection.INCOMING)
        val conversation = SocialConversation("dm:turtle:1", ConversationKind.DIRECT, "Alice", unreadCount = -3)
        val message = SocialMessage("m1", "dm:turtle:1", "Alice", text = "hello")

        val game = SocialDataRules.gameFile(
            SocialRepository.GameSocialFile(
                friends = mutableListOf(friend, friend),
                requests = mutableListOf(request, request),
            )
        )
        val messages = SocialDataRules.messageFile(
            SocialRepository.MessageFile(
                threads = mutableMapOf("dm:turtle:1" to mutableListOf(message, message)),
                conversations = mutableListOf(conversation, conversation),
                channelMessages = mutableListOf(message),
            )
        )

        assertEquals(1, game.friends.size)
        assertEquals(1, game.requests.size)
        assertEquals(1, messages.conversations.size)
        assertEquals(0, messages.conversations.single().unreadCount)
        assertEquals(1, messages.threads.getValue("dm:turtle:1").size)
        assertEquals(1, messages.channelMessages.size)
    }

    @Test
    fun `gson nulls in non-null fields are repaired before sorting or rendering`() {
        val broken = SocialFriend("", SocialSource.TURTLE, "placeholder")
        SocialFriend::class.java.getDeclaredField("displayName").apply {
            isAccessible = true
        }.set(broken, null)

        val repaired = SocialDataRules.gameFile(
            SocialRepository.GameSocialFile(friends = mutableListOf(broken))
        ).friends.single()

        assertTrue(repaired.key.isNotBlank())
        assertTrue(repaired.displayName.isNotBlank())
        assertEquals(SocialSource.TURTLE, repaired.source)
    }
}
