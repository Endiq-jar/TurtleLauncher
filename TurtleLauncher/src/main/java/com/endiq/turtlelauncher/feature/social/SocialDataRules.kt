package com.endiq.turtlelauncher.feature.social

import java.util.UUID

/**
 * Normalises JSON written by older builds (or hand-edited files) before it reaches the UI.
 * Gson can instantiate Kotlin data classes without running their constructors, so a JSON null
 * otherwise becomes a null in a non-null `displayName`, `source`, list or enum field.
 */
@Suppress("USELESS_ELVIS") // Gson can still write null into these non-null Kotlin fields.
internal object SocialDataRules {
    fun gameFile(raw: SocialRepository.GameSocialFile?): SocialRepository.GameSocialFile {
        if (raw == null) return SocialRepository.GameSocialFile()
        val friends = raw.friends.orEmpty().filterNotNull().mapNotNull { friend ->
            val name = friend.displayName.orEmpty().trim()
                .ifBlank { friend.minecraftName.orEmpty().trim() }
                .ifBlank { "Turtle player" }
            friend.copy(
                key = friend.key.orEmpty().ifBlank { "turtle:${UUID.randomUUID()}" },
                source = friend.source ?: SocialSource.TURTLE,
                displayName = name,
                subtitle = friend.subtitle,
                minecraftName = friend.minecraftName?.trim()?.takeIf { it.isNotBlank() } ?: name,
                presence = friend.presence ?: PresenceStatus.UNKNOWN,
                activity = friend.activity?.let { activity ->
                    activity.copy(
                        label = activity.label.orEmpty().ifBlank { "Minecraft" },
                        detail = activity.detail,
                    )
                },
            )
        }.distinctBy { it.key }
        val requests = raw.requests.orEmpty().filterNotNull().mapNotNull { request ->
            request.copy(
                id = request.id.orEmpty().ifBlank { UUID.randomUUID().toString() },
                source = request.source ?: SocialSource.TURTLE,
                displayName = request.displayName.orEmpty().trim().ifBlank { "Turtle player" },
                direction = request.direction ?: FriendRequestDirection.INCOMING,
            )
        }.distinctBy { it.source to it.id }
        return SocialRepository.GameSocialFile(friends.toMutableList(), requests.toMutableList())
    }

    fun messageFile(raw: SocialRepository.MessageFile?): SocialRepository.MessageFile {
        if (raw == null) return SocialRepository.MessageFile()
        val conversations = raw.conversations.orEmpty().filterNotNull().mapNotNull { conversation ->
            if (conversation.id.isNullOrBlank()) return@mapNotNull null
            conversation.copy(
                kind = conversation.kind ?: ConversationKind.DIRECT,
                title = conversation.title.orEmpty().ifBlank { "Conversation" },
                source = conversation.source ?: SocialSource.TURTLE,
                unreadCount = conversation.unreadCount.coerceAtLeast(0),
            )
        }.distinctBy { it.id }
        val threads = raw.threads.orEmpty().mapNotNull { (conversationId, rawThread) ->
            if (conversationId.isNullOrBlank()) return@mapNotNull null
            val thread = rawThread.orEmpty().filterNotNull().mapNotNull { message ->
                message.sanitized(conversationId)
            }.distinctBy { it.id }
            conversationId to thread.toMutableList()
        }.toMap().toMutableMap()
        val channelMessages = raw.channelMessages.orEmpty().filterNotNull().mapNotNull { message ->
            message.sanitized("channel")
        }.distinctBy { it.id }
        return SocialRepository.MessageFile(threads, conversations.toMutableList(), channelMessages.toMutableList())
    }

    private fun SocialMessage.sanitized(fallbackConversationId: String): SocialMessage = copy(
        id = id.orEmpty().ifBlank { UUID.randomUUID().toString() },
        conversationId = conversationId.orEmpty().ifBlank { fallbackConversationId },
        authorName = authorName.orEmpty().ifBlank { "Turtle player" },
        text = text.orEmpty(),
        sentAtMs = sentAtMs.coerceAtLeast(0L),
        attachments = attachments.orEmpty().filterNotNull().mapNotNull { attachment ->
            if (attachment.url.isNullOrBlank()) return@mapNotNull null
            attachment.copy(fileName = attachment.fileName, contentType = attachment.contentType)
        },
    )
}
