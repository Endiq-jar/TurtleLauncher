package com.endiq.turtlelauncher.feature.social

import android.content.Context
import com.google.gson.JsonObject
import com.endiq.turtlelauncher.context.ContextExecutor
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.task.TaskExecutors
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * The Friends feature's single source of truth.
 *
 * Everything the UI shows - the unified friend list, pending requests, conversations and
 * their unread counts, parties, voice state, the linked community channel - is assembled here
 * from three backends and published as an immutable [SocialSnapshot]:
 *
 *   | data                    | backend                                             |
 *   |-------------------------|-----------------------------------------------------|
 *   | Discord friends/requests| [DiscordRestClient] with the linked OAuth session    |
 *   | Turtle friends/requests | JSON file + the Friends/LAN tunnel ([SocialTransport])|
 *   | messages                | Discord REST, or the tunnel for Turtle DMs           |
 *   | parties                 | [LobbyManager]                                       |
 *   | voice state             | [VoiceManager]                                       |
 *   | community channel       | [LinkedChannelManager]                               |
 *
 * All mutation happens on one daemon thread so the JSON stores are never written
 * concurrently; listeners are always called on the main thread. Nothing here blocks the UI.
 */
object SocialRepository {
    private const val TAG = "SocialRepository"
    private const val FRIENDS_FILE = "game_social.json"
    private const val MESSAGES_FILE = "messages.json"
    private const val MAX_MESSAGES_PER_THREAD = 250
    private const val PRESENCE_INTERVAL_SECONDS = 25L

    /** Scope Discord must grant before /users/@me/relationships answers anything but 401. */
    private const val RELATIONSHIPS_SCOPE = "relationships.read"

    /** Retry cadence for Discord work; the link itself is never dropped, so this only backs off. */
    private const val DISCORD_RETRY_MIN_MS = 30_000L
    private const val DISCORD_RETRY_MAX_MS = 10 * 60_000L

    /** On-disk shape of the Turtle side of the graph. */
    internal data class GameSocialFile(
        val friends: MutableList<SocialFriend> = mutableListOf(),
        val requests: MutableList<FriendRequest> = mutableListOf(),
    )

    /** On-disk shape of message history. */
    internal data class MessageFile(
        val threads: MutableMap<String, MutableList<SocialMessage>> = mutableMapOf(),
        val conversations: MutableList<SocialConversation> = mutableListOf(),
        val channelMessages: MutableList<SocialMessage> = mutableListOf(),
    )

    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "Turtle-Social").apply { isDaemon = true }
    }
    private val presenceScheduler: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "Turtle-SocialPresence").apply { isDaemon = true }
        }
    private val listeners = CopyOnWriteArrayList<(SocialSnapshot) -> Unit>()
    private val lock = Any()

    @Volatile private var snapshot: SocialSnapshot = SocialSnapshot()
    @Volatile private var discordFriends: List<SocialFriend> = emptyList()
    @Volatile private var discordRequests: List<FriendRequest> = emptyList()
    @Volatile private var statusMessage: String? = null

    /**
     * True once the linked Discord session was rejected and only a fresh sign-in can fix it.
     * The Friends screen uses this to offer Reconnect instead of hiding the action behind
     * "unlink first" (which was the only path out of a dead session).
     */
    @Volatile private var discordSessionInvalid: Boolean = false

    /**
     * True while Discord is temporarily unusable. This is *not* a session failure: the account
     * stays linked and the tokens are kept, the launcher just retries in the background with
     * backoff. Nothing asks the user to reconnect.
     */
    @Volatile private var discordOffline: Boolean = false
    @Volatile private var discordNextAttemptAtMs: Long = 0L
    private var discordBackoffMs: Long = DISCORD_RETRY_MIN_MS
    @Volatile private var busy: Boolean = false
    @Volatile private var openConversationId: String? = null
    @Volatile private var attached: Boolean = false

    private var game: GameSocialFile = GameSocialFile()
    private var conversations: MutableList<SocialConversation> = mutableListOf()
    private var threads: MutableMap<String, MutableList<SocialMessage>> = mutableMapOf()
    private var channelMessages: MutableList<SocialMessage> = mutableListOf()

    private val transportListener: (JsonObject) -> Unit = { payload -> onPayload(payload) }

    // ── Lifecycle ──────────────────────────────────────────────────────────────────

    /** Loads everything and starts listening. Safe to call from any thread, repeatedly. */
    @Synchronized
    fun attach() {
        if (attached) return
        attached = true

        SocialTransport.attach()
        LobbyManager.attach()
        VoiceManager.attach()
        LinkedChannelManager.attach()
        SocialTransport.addListener(transportListener)

        LobbyManager.addListener { lobbies ->
            // Party membership is also the voice roster; keep the two in step, then republish.
            lobbies.firstOrNull()?.let { lobby -> VoiceManager.updateMembers(lobby.id, lobby.members.map { it.name }) }
            publishLater()
        }
        VoiceManager.addListener { publishLater() }
        LinkedChannelManager.addListener { publishLater() }
        SocialIdentityStore.addListener { publishLater() }

        worker.execute {
            loadFromDisk()
            publish()
        }

        presenceScheduler.scheduleWithFixedDelay(
            {
                // Keep presence and retries on the same serialised worker as every store
                // mutation; the scheduler thread must never touch the in-memory friend graph.
                runCatching { enqueue { announcePresence(); retryDiscordWork() } }
                    .onFailure { error -> Logging.w(TAG, "Could not schedule social retry", error) }
            },
            PRESENCE_INTERVAL_SECONDS,
            PRESENCE_INTERVAL_SECONDS,
            TimeUnit.SECONDS,
        )
    }

    fun addListener(listener: (SocialSnapshot) -> Unit) {
        attach()
        if (!listeners.contains(listener)) listeners.add(listener)
        val published = snapshot
        TaskExecutors.runInUIThread {
            if (listeners.contains(listener)) listener(published)
        }
    }

    fun removeListener(listener: (SocialSnapshot) -> Unit) = listeners.remove(listener)

    fun current(): SocialSnapshot {
        attach()
        return snapshot
    }

    /** Re-reads Discord relationships (when linked) and republishes. */
    fun refresh() = enqueue {
        busy = true
        statusMessage = null
        publish()
        try {
            val identity = SocialIdentityStore.current()
            if (identity.hasDiscordLink) {
                // The account is linked for good: a missing/expired token is refreshed silently and
                // a temporary Discord failure only schedules another attempt. Nothing here unlinks.
                val token = DiscordOAuthClient.accessToken()
                when {
                    token.isNullOrBlank() -> markDiscordOffline(
                        "Discord is unreachable right now - retrying in the background."
                    )

                    // Discord issues a token even when a scope is unticked on the consent screen and
                    // then answers 401 for relationships. Say what is missing, once, without asking
                    // the user to babysit the session.
                    !DiscordOAuthClient.hasScope(RELATIONSHIPS_SCOPE) -> markDiscordOffline(
                        "Discord has not granted friend-list access ($RELATIONSHIPS_SCOPE). The " +
                            "account stays linked; retrying automatically."
                    )

                    else -> {
                        loadDiscord(token)
                        retryQueuedMessages()
                    }
                }
            } else {
                discordFriends = emptyList()
                discordSessionInvalid = false
                discordOffline = false
            }

            LobbyManager.refreshSession()
        } finally {
            // A malformed response or storage error must not leave Refresh permanently disabled.
            busy = false
            publish()
        }
    }

    /**
     * Records a temporary Discord failure. The link and the tokens are deliberately left alone -
     * "session expired" is not a state this launcher has any more - and the next attempt is
     * scheduled with backoff. [reason] is shown once in the Friends screen, never per message.
     */
    private fun markDiscordOffline(reason: String?) {
        discordOffline = true
        discordSessionInvalid = false
        discordNextAttemptAtMs = System.currentTimeMillis() + discordBackoffMs
        discordBackoffMs = (discordBackoffMs * 2).coerceAtMost(DISCORD_RETRY_MAX_MS)
        if (reason != null) statusMessage = reason
    }

    private fun markDiscordOnline() {
        discordOffline = false
        discordNextAttemptAtMs = 0L
        discordBackoffMs = DISCORD_RETRY_MIN_MS
        discordSessionInvalid = false
        statusMessage = null
    }

    /**
     * Background recovery: re-reads Discord when the backoff elapsed and drains queued messages.
     * Runs on the social worker thread (all store access stays serialised).
     */
    private fun retryDiscordWork() {
        if (!SocialIdentityStore.current().hasDiscordLink) return
        if (discordOffline && System.currentTimeMillis() >= discordNextAttemptAtMs) {
            val token = DiscordOAuthClient.accessToken(forceRefresh = true)
            if (!token.isNullOrBlank()) loadDiscord(token)
        }
        retryQueuedMessages()
    }

    private fun loadDiscord(token: String) {
        var relationshipResult = runCatching { DiscordRestClient.relationships(token) }

        // A 401 is not proof that the session is dead: Discord also answers 401 for a token that
        // simply went stale before its recorded expiry. Trade the refresh token for a new access
        // token once and retry, and only then treat the session as rejected.
        val firstError = relationshipResult.exceptionOrNull()
        if (firstError is DiscordRestClient.DiscordApiException && firstError.isUnauthorized) {
            val refreshed = DiscordOAuthClient.accessToken(forceRefresh = true)
            if (!refreshed.isNullOrBlank() && refreshed != token) {
                relationshipResult = runCatching { DiscordRestClient.relationships(refreshed) }
            }
        }

        relationshipResult.onFailure { error ->
            // Never drop the tokens or the last good directory here. A rejected-looking token is
            // either stale (the retry above already refreshed it) or temporarily unreachable;
            // the link survives and the next tick tries again.
            val reason = when (error) {
                is DiscordRestClient.DiscordApiException -> when {
                    error.isForbidden -> "Discord refused friend-list access. Check that this application has the relationships.read scope."
                    error.isRateLimited -> null
                    else -> "Discord is unreachable right now - retrying in the background."
                }
                else -> "Discord is unreachable right now - retrying in the background."
            }
            markDiscordOffline(reason)
            Logging.w(TAG, "Discord relationships unavailable", error)
            return
        }

        val relationships = relationshipResult.getOrThrow()
        markDiscordOnline()

        val friends = mutableListOf<SocialFriend>()
        val requests = mutableListOf<FriendRequest>()
        for (relationship in relationships) {
            val base = SocialFriend(
                key = "discord:${relationship.userId}",
                source = SocialSource.DISCORD,
                displayName = relationship.displayName ?: relationship.username,
                subtitle = "@${relationship.username}",
                avatarUrl = relationship.avatarUrl,
                discordUserId = relationship.userId,
                presence = PresenceStatus.UNKNOWN,
                // No presence label: Discord's REST API has no presence, and a sentence about
                // the Social SDK is launcher internals, not something a chat header should show.
                presenceLabel = null,
                blocked = relationship.isBlocked,
            )
            when {
                relationship.isFriend || relationship.isBlocked -> friends.add(base)
                relationship.isIncomingRequest -> requests.add(
                    FriendRequest(
                        id = relationship.userId,
                        source = SocialSource.DISCORD,
                        displayName = base.displayName,
                        detail = "Discord friend request",
                        direction = FriendRequestDirection.INCOMING,
                        discordUserId = relationship.userId,
                    )
                )
                relationship.isOutgoingRequest -> requests.add(
                    FriendRequest(
                        id = relationship.userId,
                        source = SocialSource.DISCORD,
                        displayName = base.displayName,
                        detail = "Waiting for them to accept",
                        direction = FriendRequestDirection.OUTGOING,
                        discordUserId = relationship.userId,
                    )
                )
            }
        }
        discordFriends = friends
        discordRequests = requests
        Logging.i(TAG, "Loaded ${friends.size} Discord friend(s) and ${requests.size} request(s)")
    }

    private fun loadFromDisk() {
        synchronized(lock) {
            game = SocialDataRules.gameFile(SocialStorage.read(FRIENDS_FILE, GameSocialFile::class.java))
            val messages = SocialDataRules.messageFile(SocialStorage.read(MESSAGES_FILE, MessageFile::class.java))
            conversations = messages.conversations
            threads = messages.threads
            channelMessages = messages.channelMessages
            // Older builds stored every failed Discord send as a permanent "Not sent" row.
            // They are queued work, not history: turn them back into pending messages so the
            // retry tick can deliver them and the red rows disappear from the conversation.
            conversations = conversations.map { conversation ->
                val subtitle = conversation.subtitle
                if (subtitle != null && subtitle.contains("Social SDK", ignoreCase = true)) {
                    conversation.copy(subtitle = null)
                } else {
                    conversation
                }
            }.toMutableList()
            threads.values.forEach { thread ->
                for (index in thread.indices) {
                    val message = thread[index]
                    if (message.failed && message.fromSelf) {
                        thread[index] = message.copy(
                            failed = false,
                            pending = true,
                            failureReason = null,
                        )
                    }
                }
            }
        }
    }

    // ── Identity ───────────────────────────────────────────────────────────────────

    fun renameIdentity(rawName: String) {
        SocialIdentityStore.rename(rawName)
        publishLater()
    }

    fun unlinkDiscord() = enqueue {
        DiscordOAuthClient.unlink()
        discordFriends = emptyList()
        discordRequests = emptyList()
        discordSessionInvalid = false
        discordOffline = false
        discordNextAttemptAtMs = 0L
        discordBackoffMs = DISCORD_RETRY_MIN_MS
        // A linked channel cannot be read without its OAuth session. Do not leave a dead
        // Communities row (and a conversation that fails on every send) behind after unlink.
        LinkedChannelManager.unlink()
        conversations.removeAll { it.kind == ConversationKind.CHANNEL }
        synchronized(lock) { channelMessages.clear() }
        statusMessage = "Discord disconnected. Turtle friends are unchanged."
        persist()
        publish()
    }

    // ── Friends ────────────────────────────────────────────────────────────────────

    /** Adds a Turtle friend by name (usually the Minecraft name you played with). */
    fun addGameFriend(rawName: String) = enqueue {
        val name = rawName.trim().replace(Regex("\\s+"), " ")
        if (name.isEmpty()) return@enqueue
        if (name.equals(SocialTransport.selfName(), ignoreCase = true)) {
            statusMessage = "That's you."
            publish()
            return@enqueue
        }
        val existing = game.friends.firstOrNull {
            it.displayName.equals(name, ignoreCase = true) ||
                it.minecraftName?.equals(name, ignoreCase = true) == true
        }
        if (existing != null) {
            statusMessage = "$name is already in your friends list."
            publish()
            return@enqueue
        }
        val pending = game.requests.any {
            it.source == SocialSource.TURTLE &&
                it.direction == FriendRequestDirection.OUTGOING &&
                it.displayName.equals(name, ignoreCase = true)
        }
        if (pending) {
            statusMessage = "A friend request to $name is already pending."
            publish()
            return@enqueue
        }

        // A request is not a friendship. Keep the person in Requests until they accept;
        // adding them to Friends immediately made accept/reject appear to do nothing.
        game.requests.add(
            FriendRequest(
                id = UUID.randomUUID().toString(),
                source = SocialSource.TURTLE,
                displayName = name,
                detail = "Friend request sent",
                direction = FriendRequestDirection.OUTGOING,
                createdAtMs = System.currentTimeMillis(),
            )
        )
        val delivered = SocialTransport.send(
            JsonObject().apply {
                addProperty("t", SocialTransport.TYPE_FRIEND_REQUEST)
                addProperty("action", "request")
                addProperty("name", name)
            }
        )
        statusMessage = if (delivered) {
            "Friend request sent to $name."
        } else {
            "Friend request to $name saved. It will be sent when Friends/LAN connects."
        }
        persist()
        publish()
    }

    fun removeFriend(key: String) = enqueue {
        val turtle = game.friends.firstOrNull { it.key == key }
        val discord = discordFriends.firstOrNull { it.key == key }
        if (turtle == null && discord == null) {
            statusMessage = "That friend is no longer in your list."
            publish()
            return@enqueue
        }

        // A merged friend exists on both sides. Remove the Turtle side unconditionally - the
        // user asked for the row gone, and keeping it because Discord is offline would make
        // Remove appear broken. Only the Discord row is held back when the remote delete fails,
        // so Refresh can retry it later instead of silently resurrecting it.
        var discordRemoved = discord == null
        if (discord != null) {
            val token = DiscordOAuthClient.accessToken()
            if (token.isNullOrBlank()) {
                markDiscordOffline("Discord is unreachable right now - retrying in the background.")
            } else {
                val userId = discord.discordUserId
                if (userId.isNullOrBlank()) {
                    statusMessage = "Discord: that friend has no usable account id."
                } else {
                    runCatching { DiscordRestClient.deleteRelationship(token, userId) }
                        .onFailure { error ->
                            statusMessage = "Discord: ${error.message ?: "Could not remove that friend."}"
                        }
                        .onSuccess { discordRemoved = true }
                }
            }
            if (discordRemoved) {
                discordFriends = discordFriends.filterNot { it.key == key }
            }
        }
        game.friends.removeAll { it.key == key }
        conversations.removeAll { it.peerKey == key }
        synchronized(lock) {
            threads.keys.removeAll { it == "dm:$key" }
        }
        appContext()?.let { context -> SocialNotifications.clear(context, "dm:$key") }
        statusMessage = "Removed ${(turtle ?: discord)?.displayName.orEmpty()}."
        persist()
        publish()
    }

    fun setBlocked(key: String, blocked: Boolean) = enqueue {
        game = game.copy(
            friends = game.friends.map {
                if (it.key == key) it.copy(blocked = blocked, ignored = if (blocked) false else it.ignored) else it
            }.toMutableList()
        )
        val discord = discordFriends.firstOrNull { it.key == key }
        if (discord != null) {
            val userId = discord.discordUserId
            val token = DiscordOAuthClient.accessToken()
            if (userId.isNullOrBlank() || token.isNullOrBlank()) {
                markDiscordOffline("Discord is unreachable right now - retrying in the background.")
                persist()
                publish()
                return@enqueue
            }
            runCatching {
                if (blocked) DiscordRestClient.blockUser(token, userId)
                else DiscordRestClient.deleteRelationship(token, userId)
            }.onFailure { error ->
                statusMessage = "Discord: ${error.message ?: "Could not update that friend."}"
                persist()
                publish()
                return@enqueue
            }
            discordFriends = discordFriends.map { if (it.key == key) it.copy(blocked = blocked) else it }
            statusMessage = if (blocked) "Blocked on Discord." else "Unblocked on Discord."
        } else {
            statusMessage = if (blocked) "Blocked - they can't message you in Turtle." else "Unblocked."
        }
        persist()
        publish()
    }

    fun setIgnored(key: String, ignored: Boolean) = enqueue {
        game = game.copy(
            friends = game.friends.map {
                if (it.key == key) it.copy(ignored = ignored, blocked = if (ignored) false else it.blocked) else it
            }.toMutableList()
        )
        discordFriends = discordFriends.map { if (it.key == key) it.copy(ignored = ignored) else it }
        statusMessage = if (ignored) "Ignored - messages are hidden and notifications are off." else "No longer ignored."
        persist()
        publish()
    }

    fun acceptRequest(request: FriendRequest) = enqueue {
        when (request.source) {
            SocialSource.DISCORD -> {
                val token = DiscordOAuthClient.accessToken()
                if (token == null) {
                    markDiscordOffline("Discord is unreachable right now - retrying in the background.")
                } else {
                    runCatching {
                        DiscordRestClient.acceptRelationship(token, request.discordUserId ?: request.id)
                    }.onSuccess {
                        statusMessage = "Accepted ${request.displayName} on Discord."
                        discordRequests = discordRequests.filterNot { it.id == request.id }
                    }.onFailure { e -> statusMessage = "Discord: ${e.message}" }
                }
            }
            SocialSource.TURTLE -> {
                game.requests.removeAll { it.id == request.id }
                if (game.friends.none { it.displayName.equals(request.displayName, ignoreCase = true) }) {
                    game.friends.add(
                        SocialFriend(
                            key = "turtle:${UUID.randomUUID()}",
                            source = SocialSource.TURTLE,
                            displayName = request.displayName,
                            minecraftName = request.displayName,
                            presence = PresenceStatus.ONLINE,
                            presenceLabel = "Accepted just now",
                            lastSeenMs = System.currentTimeMillis(),
                        )
                    )
                }
                SocialTransport.send(
                    JsonObject().apply {
                        addProperty("t", SocialTransport.TYPE_FRIEND_REQUEST)
                        addProperty("action", "accept")
                        addProperty("name", request.displayName)
                    }
                )
                statusMessage = "You and ${request.displayName} are friends now."
            }
        }
        persist()
        publish()
    }

    fun rejectRequest(request: FriendRequest) = enqueue {
        when (request.source) {
            SocialSource.DISCORD -> {
                val token = DiscordOAuthClient.accessToken()
                if (token.isNullOrBlank()) {
                    markDiscordOffline("Discord is unreachable right now - retrying in the background.")
                    publish()
                    return@enqueue
                }
                runCatching { DiscordRestClient.deleteRelationship(token, request.discordUserId ?: request.id) }
                    .onSuccess { discordRequests = discordRequests.filterNot { it.id == request.id } }
                    .onFailure { error ->
                        statusMessage = "Discord: ${error.message ?: "Could not dismiss that request."}"
                        publish()
                        return@enqueue
                    }
            }
            SocialSource.TURTLE -> {
                game.requests.removeAll { it.id == request.id }
                SocialTransport.send(
                    JsonObject().apply {
                        addProperty("t", SocialTransport.TYPE_FRIEND_REQUEST)
                        addProperty("action", "reject")
                        addProperty("name", request.displayName)
                    }
                )
            }
        }
        statusMessage = "Request dismissed."
        persist()
        publish()
    }

    // ── Conversations ──────────────────────────────────────────────────────────────

    fun messages(conversationId: String): List<SocialMessage> = synchronized(lock) {
        threads[conversationId]?.toList().orEmpty()
    }

    fun channelMessages(): List<SocialMessage> = synchronized(lock) { channelMessages.toList() }

    /**
     * Resolves (and creates if necessary) the conversation with [friendKey], then hands it to
     * [onReady] on the main thread. Used by the Friends screen's "Message" action, which must
     * not touch the stores from the UI thread.
     */
    fun openConversationForFriend(friendKey: String, onReady: (SocialConversation?) -> Unit) = enqueue {
        val friend = allFriends().firstOrNull { it.key == friendKey }
        val conversation = friend?.let { ensureDirectConversation(it) }
        persist()
        publish()
        TaskExecutors.runInUIThread { onReady(conversation) }
    }

    fun openLobbyConversation(lobbyId: String, onReady: (SocialConversation?) -> Unit) = enqueue {
        val lobby = LobbyManager.current().firstOrNull { it.id == lobbyId }
        if (lobby != null) ensureLobbyConversation(lobby)
        val conversation = conversations.firstOrNull { it.kind == ConversationKind.LOBBY && it.platformChannelId == lobbyId }
        persist()
        publish()
        TaskExecutors.runInUIThread { onReady(conversation) }
    }

    fun openChannelConversation(onReady: (SocialConversation?) -> Unit) = enqueue {
        val linked = LinkedChannelManager.current()
        if (linked != null) ensureChannelConversation(linked)
        val conversation = linked?.let { conversations.firstOrNull { c -> c.id == LinkedChannelManager.conversationId(it) } }
        persist()
        publish()
        TaskExecutors.runInUIThread { onReady(conversation) }
    }

    /**
     * Loads history for [conversationId]:
     *  - Discord DMs and the linked channel: recent messages from Discord (so the same
     *    conversation is visible in both clients),
     *  - Turtle DMs and lobby chat: whatever the local store has (the P2P tunnel has no
     *    server-side history - that is deliberate, nothing is kept anywhere else).
     * Locally queued/failed messages are preserved rather than overwritten by the remote list.
     */
    fun loadHistory(conversationId: String, onDone: ((List<SocialMessage>) -> Unit)? = null) = enqueue {
        val conversation = conversations.firstOrNull { it.id == conversationId }
        if (conversation == null) {
            statusMessage = "That conversation no longer exists."
            publish()
            onDone?.let { callback -> TaskExecutors.runInUIThread { callback(emptyList()) } }
            return@enqueue
        }

        val identity = SocialIdentityStore.current()
        when {
            conversation.kind == ConversationKind.CHANNEL -> {
                LinkedChannelManager.messages(selfUserId = identity.discordUserId)
                    .onSuccess { remote ->
                        val history = remote.map { it.copy(conversationId = conversationId) }
                        mergeRemoteHistory(conversationId, history)
                        synchronized(lock) { channelMessages = history.toMutableList() }
                    }
                    .onFailure { error -> statusMessage = error.message ?: "Could not load the channel." }
            }
            conversation.source == SocialSource.DISCORD -> {
                val token = DiscordOAuthClient.accessToken()
                val userId = discordFriends.firstOrNull { it.key == conversation.peerKey }?.discordUserId
                    ?: conversation.peerKey?.removePrefix("discord:")
                if (token != null && !userId.isNullOrBlank()) {
                    runCatching {
                        val channelId = conversation.platformChannelId ?: run {
                            val opened = DiscordRestClient.openDirectMessage(token, userId)
                            updateConversation(conversationId) { existing -> existing.copy(platformChannelId = opened) }
                            opened
                        }
                        DiscordRestClient.messages(token, channelId, 50).map { message ->
                            message.toSocialMessage(
                                conversationId,
                                fromSelf = message.authorId != null && message.authorId == identity.discordUserId,
                            )
                        }
                    }.onSuccess { remote -> mergeRemoteHistory(conversationId, remote) }
                        .onFailure { error -> statusMessage = error.message ?: "Could not load Discord messages." }
                }
            }
            else -> Unit
        }

        persist()
        publish()
        onDone?.let { callback -> TaskExecutors.runInUIThread { callback(messages(conversationId)) } }
    }

    private fun mergeRemoteHistory(conversationId: String, remote: List<SocialMessage>) {
        synchronized(lock) {
            val local = threads[conversationId].orEmpty()
            val remoteIds = remote.map { it.id }.toSet()
            val queued = local.filter { it.id !in remoteIds && (it.failed || it.pending) }
            val merged = (remote + queued).sortedBy { it.sentAtMs }.toMutableList()
            while (merged.size > MAX_MESSAGES_PER_THREAD) merged.removeAt(0)
            threads[conversationId] = merged
        }
        refreshConversationPreview(conversationId)
    }

    fun markRead(conversationId: String) = enqueue {
        if (conversations.none { it.id == conversationId }) return@enqueue
        openConversationId = conversationId
        var changed = false
        conversations = conversations.map { conversation ->
            if (conversation.id == conversationId && conversation.unreadCount != 0) {
                changed = true
                conversation.copy(unreadCount = 0)
            } else {
                conversation
            }
        }.toMutableList()
        if (changed) {
            persist()
            publish()
        }
        appContext()?.let { context -> SocialNotifications.clear(context, conversationId) }
    }

    fun closeConversation(conversationId: String) {
        if (openConversationId == conversationId) openConversationId = null
    }

    fun sendMessage(conversationId: String, rawText: String, onComplete: ((SocialMessage) -> Unit)? = null) {
        val body = rawText.trim()
        if (body.isEmpty()) return
        enqueue {
            val conversation = conversations.firstOrNull { it.id == conversationId }
            if (conversation == null) {
                val missing = SocialConversation(
                    id = conversationId,
                    kind = ConversationKind.DIRECT,
                    title = "Conversation",
                )
                val failure = failedMessage(missing, body, "That conversation no longer exists.")
                publish()
                onComplete?.let { callback -> TaskExecutors.runInUIThread { callback(failure) } }
                return@enqueue
            }
            val result = when {
                conversation.kind == ConversationKind.CHANNEL -> sendToChannel(conversation, body)
                conversation.source == SocialSource.DISCORD ->
                    sendDiscordMessage(conversation, body)
                else -> sendTurtleMessage(conversation, body)
            }
            appendMessage(result)
            onComplete?.let { callback -> TaskExecutors.runInUIThread { callback(result) } }
            publish()
        }
    }

    private fun sendDiscordMessage(conversation: SocialConversation, body: String): SocialMessage {
        val userId = discordFriends.firstOrNull { it.key == conversation.peerKey }?.discordUserId
            ?: return failedMessage(conversation, body, "That Discord friend is no longer in your list.")

        val token = DiscordOAuthClient.accessToken()
        if (token.isNullOrBlank()) {
            // Offline, not broken: keep the text as a queued message and let the retry tick send
            // it as soon as a token exists again. The old behaviour wrote a permanent "Not sent"
            // row for every attempt, which is what filled the conversation with red rows.
            markDiscordOffline("Discord is unreachable right now - retrying in the background.")
            return queuedDiscordMessage(conversation, body)
        }

        return runCatching {
            var channelId = conversation.platformChannelId
            if (channelId.isNullOrBlank()) {
                channelId = DiscordRestClient.openDirectMessage(token, userId)
                updateConversation(conversation.id) { it.copy(platformChannelId = channelId) }
            }
            DiscordRestClient.sendMessage(token, channelId, body)
                .toSocialMessage(conversation.id, fromSelf = true)
        }.getOrElse { error ->
            Logging.w(TAG, "Discord send failed; keeping the message queued", error)
            if (error is DiscordRestClient.DiscordApiException && error.isUnauthorized) {
                markDiscordOffline("Discord is unreachable right now - retrying in the background.")
            }
            queuedDiscordMessage(conversation, body)
        }
    }

    /** A message that is kept locally until Discord accepts it. Rendered as "Sending…". */
    private fun queuedDiscordMessage(conversation: SocialConversation, body: String): SocialMessage =
        SocialMessage(
            id = UUID.randomUUID().toString(),
            conversationId = conversation.id,
            authorName = SocialTransport.selfName(),
            fromSelf = true,
            text = body,
            sentAtMs = System.currentTimeMillis(),
            pending = true,
            deletable = true,
        )

    /**
     * Re-sends queued Discord messages. Idempotent per message id: a delivered message is replaced
     * in place, so a retry can never duplicate a row or a Discord message.
     */
    private fun retryQueuedMessages() {
        if (!SocialIdentityStore.current().hasDiscordLink) return
        val queued = synchronized(lock) {
            threads.values.flatten().filter { it.pending && it.fromSelf }
        }
        if (queued.isEmpty()) return

        val token = DiscordOAuthClient.accessToken()
        if (token.isNullOrBlank()) {
            markDiscordOffline("Discord is unreachable right now - retrying in the background.")
            return
        }

        var delivered = false
        for (message in queued) {
            val conversation = conversations.firstOrNull { it.id == message.conversationId } ?: continue
            if (conversation.source != SocialSource.DISCORD) continue
            val sent = runCatching {
                if (conversation.kind == ConversationKind.CHANNEL) {
                    // Never deliver a message queued for a previously linked channel to a
                    // different channel the user has since selected.
                    val linked = LinkedChannelManager.current()
                    if (linked == null || linked.channelId != conversation.platformChannelId) {
                        throw IllegalStateException("The linked channel changed before this message was sent.")
                    }
                    LinkedChannelManager.send(message.text).getOrThrow()
                        .copy(conversationId = message.conversationId)
                } else {
                    val userId = discordFriends.firstOrNull { it.key == conversation.peerKey }?.discordUserId
                        ?: conversation.peerKey?.removePrefix("discord:")
                        ?: throw IllegalStateException("That Discord friend is no longer in your list.")
                    var channelId = conversation.platformChannelId
                    if (channelId.isNullOrBlank()) {
                        require(userId.isNotBlank()) { "That Discord friend has no usable account id." }
                        channelId = DiscordRestClient.openDirectMessage(token, userId)
                        updateConversation(conversation.id) { it.copy(platformChannelId = channelId) }
                    }
                    DiscordRestClient.sendMessage(token, channelId, message.text)
                        .toSocialMessage(message.conversationId, fromSelf = true)
                }
            }.onFailure { error ->
                Logging.w(TAG, "Queued message still waiting", error)
            }
            if (sent.isSuccess) {
                replaceMessage(message.conversationId, message.id, sent.getOrThrow())
                delivered = true
            }
        }

        if (delivered) {
            persist()
            statusMessage = null
            publish()
        }
    }

    /** Replaces a queued message with the delivered one, keeping its position in the thread. */
    private fun replaceMessage(conversationId: String, messageId: String, replacement: SocialMessage) {
        synchronized(lock) {
            val thread = threads[conversationId] ?: return
            val index = thread.indexOfFirst { it.id == messageId }
            if (index >= 0) thread[index] = replacement else thread.add(replacement)
        }
        refreshConversationPreview(conversationId)
    }

    private fun sendTurtleMessage(conversation: SocialConversation, body: String): SocialMessage {
        val friend = game.friends.firstOrNull { it.key == conversation.peerKey }
        val target = friend?.minecraftName?.takeIf { it.isNotBlank() }
            ?: friend?.displayName
            ?: conversation.title

        val messageId = UUID.randomUUID().toString()
        val delivered = SocialTransport.send(
            JsonObject().apply {
                addProperty("t", SocialTransport.TYPE_DIRECT_MESSAGE)
                addProperty("to", target)
                addProperty("text", body)
                addProperty("msgId", messageId)
                addProperty("peerKey", friend?.key.orEmpty())
            }
        )

        return SocialMessage(
            id = messageId,
            conversationId = conversation.id,
            authorName = SocialTransport.selfName(),
            fromSelf = true,
            text = body,
            sentAtMs = System.currentTimeMillis(),
            failed = !delivered,
            failureReason = if (delivered) null else "Friends/LAN isn't connected - the message stays in history and is not delivered.",
            deletable = true,
        )
    }

    private fun sendToChannel(conversation: SocialConversation, body: String): SocialMessage {
        val linked = LinkedChannelManager.current()
            ?: return failedMessage(conversation, body, "Link a Discord channel first.")
        val token = DiscordOAuthClient.accessToken()
        if (token.isNullOrBlank()) {
            markDiscordOffline("Discord is unreachable right now - retrying in the background.")
            return queuedDiscordMessage(conversation, body)
        }
        return runCatching { LinkedChannelManager.send(body).getOrThrow().copy(conversationId = conversation.id) }
            .onFailure { error -> Logging.w(TAG, "Discord channel send failed; keeping the message queued", error) }
            .getOrElse { queuedDiscordMessage(conversation, body) }
    }

    private fun failedMessage(conversation: SocialConversation, body: String, reason: String): SocialMessage {
        statusMessage = reason
        return SocialMessage(
            id = UUID.randomUUID().toString(),
            conversationId = conversation.id,
            authorName = SocialTransport.selfName(),
            fromSelf = true,
            text = body,
            sentAtMs = System.currentTimeMillis(),
            failed = true,
            failureReason = reason,
            deletable = true,
        )
    }

    fun deleteMessage(conversationId: String, messageId: String) = enqueue {
        val conversation = conversations.firstOrNull { it.id == conversationId }
        val message = synchronized(lock) {
            threads[conversationId]?.firstOrNull { it.id == messageId }
        }
        if (conversation == null || message == null || !message.deletable) return@enqueue

        if (!message.pending && conversation.source == SocialSource.DISCORD) {
            val token = DiscordOAuthClient.accessToken()
            if (token.isNullOrBlank()) {
                markDiscordOffline("Discord is unreachable right now - retrying in the background.")
                publish()
                return@enqueue
            }
            runCatching {
                if (conversation.kind == ConversationKind.CHANNEL) {
                    val linked = LinkedChannelManager.current()
                    if (linked == null || linked.channelId != conversation.platformChannelId) {
                        throw IllegalStateException("The linked channel changed.")
                    }
                    LinkedChannelManager.deleteMessage(messageId).getOrThrow()
                } else {
                    val channelId = conversation.platformChannelId
                    if (channelId.isNullOrBlank()) throw IllegalStateException("That message has no Discord channel.")
                    DiscordRestClient.deleteMessage(token, channelId, messageId)
                }
            }.onFailure { error ->
                // Keep the local row when the remote delete failed; removing it would make the
                // message reappear on the next history refresh.
                statusMessage = "Discord: ${error.message ?: "Could not delete that message."}"
                publish()
                return@enqueue
            }
        }
        synchronized(lock) {
            threads[conversationId]?.removeAll { it.id == messageId }
            if (conversation.kind == ConversationKind.CHANNEL) {
                channelMessages.removeAll { it.id == messageId }
            }
        }
        refreshConversationPreview(conversationId)
        persist()
        publish()
    }

    fun refreshChannelMessages(onDone: ((List<SocialMessage>) -> Unit)? = null) = enqueue {
        val selfUserId = SocialIdentityStore.current().discordUserId
        LinkedChannelManager.messages(selfUserId = selfUserId)
            .onSuccess { messages ->
                synchronized(lock) { channelMessages = messages.toMutableList() }
                val linked = LinkedChannelManager.current()
                if (linked != null) {
                    mergeRemoteHistory(LinkedChannelManager.conversationId(linked), messages)
                }
                onDone?.let { callback -> TaskExecutors.runInUIThread { callback(messages) } }
            }
            .onFailure { error ->
                statusMessage = error.message ?: "Could not load the linked channel."
            }
        publish()
    }

    // ── Parties ────────────────────────────────────────────────────────────────────

    fun createLobby(name: String, minecraftVersion: String? = null) = enqueue {
        val lobby = LobbyManager.createLobby(name, minecraftVersion)
        ensureLobbyConversation(lobby)
        publish()
    }

    fun joinLobby(inviteCode: String) = enqueue {
        val lobby = LobbyManager.joinLobby(inviteCode)
        if (lobby == null) {
            statusMessage = "Enter the invite code a friend shared with you."
        } else {
            ensureLobbyConversation(lobby)
            statusMessage = "Party joined. Open Friends/LAN to finish connecting."
        }
        publish()
    }

    fun leaveLobby(lobbyId: String) = enqueue {
        LobbyManager.leaveLobby(lobbyId)
        conversations.removeAll { it.kind == ConversationKind.LOBBY && it.platformChannelId == lobbyId }
        persist()
        publish()
    }

    /** Sends the party invite to [friendKey] as a DM, so it works across both sources. */
    fun inviteToLobby(lobby: PartyLobby, friendKey: String) = enqueue {
        val friend = allFriends().firstOrNull { it.key == friendKey }
        if (friend == null) {
            statusMessage = "That friend is no longer in your list."
            publish()
            return@enqueue
        }
        val text = LobbyManager.inviteText(lobby)
        val conversation = ensureDirectConversation(friend)
        val message = when (conversation.source) {
            SocialSource.DISCORD -> sendDiscordMessage(conversation, text)
            SocialSource.TURTLE -> sendTurtleMessage(conversation, text)
        }
        appendMessage(message)
        statusMessage = "Invited ${friend.displayName} to ${lobby.name}."
        publish()
    }

    /** Posts just the session code - the "invite to my Minecraft session" shortcut. */
    fun inviteToSession(friendKey: String, code: String?) = enqueue {
        val friend = allFriends().firstOrNull { it.key == friendKey } ?: return@enqueue
        val inviteCode = code?.trim()?.takeIf { it.isNotBlank() }
            ?: LobbyManager.currentRoomCode().takeIf { it.isNotBlank() }
            ?: LobbyManager.active()?.inviteCode?.takeIf { it.isNotBlank() }
        if (inviteCode == null) {
            statusMessage = "Host a Friends/LAN room first, then invite."
            publish()
            return@enqueue
        }
        val text = "Join my Minecraft session - Friends/LAN invite code: $inviteCode"
        val conversation = ensureDirectConversation(friend)
        val message = when (conversation.source) {
            SocialSource.DISCORD -> sendDiscordMessage(conversation, text)
            SocialSource.TURTLE -> sendTurtleMessage(conversation, text)
        }
        appendMessage(message)
        statusMessage = "Session invite sent to ${friend.displayName}."
        publish()
    }

    // ── Community channel ──────────────────────────────────────────────────────────

    fun linkChannel(channelId: String, onResult: (Result<LinkedChannel>) -> Unit) = enqueue {
        val result = LinkedChannelManager.link(channelId)
        result.onSuccess { linked ->
            ensureChannelConversation(linked)
            statusMessage = "Linked #${linked.channelName}."
            refreshChannelMessagesInternal()
        }.onFailure { error ->
            statusMessage = error.message ?: "Could not link that channel."
        }
        publish()
        TaskExecutors.runInUIThread { onResult(result) }
    }

    /** The picker is built by the UI, so this callback must always be delivered on main. */
    fun listChannelChoices(onResult: (Result<List<LinkedChannelManager.GuildChannels>>) -> Unit) =
        enqueue {
            val result = LinkedChannelManager.availableGuilds()
            TaskExecutors.runInUIThread { onResult(result) }
        }

    fun unlinkChannel() = enqueue {
        LinkedChannelManager.unlink()
        conversations.removeAll { it.kind == ConversationKind.CHANNEL }
        synchronized(lock) { channelMessages.clear() }
        statusMessage = "Channel unlinked."
        persist()
        publish()
    }

    private fun refreshChannelMessagesInternal() {
        val selfUserId = SocialIdentityStore.current().discordUserId
        LinkedChannelManager.messages(selfUserId = selfUserId).onSuccess { messages ->
            synchronized(lock) { channelMessages = messages.toMutableList() }
            val linked = LinkedChannelManager.current()
            if (linked != null) mergeRemoteHistory(LinkedChannelManager.conversationId(linked), messages)
        }
    }

    // ── Transport ──────────────────────────────────────────────────────────────────

    /** Broadcasts our presence + party session so friends see online/idle/playing state. */
    fun announcePresence() {
        LobbyManager.refreshSession()
        if (!SocialTransport.isConnected) return
        retryTurtleRequests()
        val identity = SocialIdentityStore.current()
        val lobby = LobbyManager.active()
        SocialTransport.send(
            JsonObject().apply {
                addProperty("t", SocialTransport.TYPE_PRESENCE)
                addProperty("status", "ONLINE")
                addProperty("label", if (lobby != null) "In a Turtle party" else "In Turtle Launcher")
                lobby?.let {
                    addProperty("lobbyId", it.id)
                    addProperty("lobbyName", it.name)
                }
                identity.minecraftNameHint()?.let { addProperty("minecraft", it) }
            }
        )
    }

    /** Outgoing Turtle requests survive being created offline and retry on the next tick. */
    private fun retryTurtleRequests() {
        val pending = game.requests.filter {
            it.source == SocialSource.TURTLE && it.direction == FriendRequestDirection.OUTGOING
        }
        for (request in pending) {
            SocialTransport.send(
                JsonObject().apply {
                    addProperty("t", SocialTransport.TYPE_FRIEND_REQUEST)
                    addProperty("action", "request")
                    addProperty("name", request.displayName)
                }
            )
        }
    }

    private fun onPayload(payload: JsonObject) {
        val type = payload.stringField("t") ?: return
        try {
            worker.execute {
                runSocialTask {
                    when (type) {
                        SocialTransport.TYPE_DIRECT_MESSAGE -> onDirectMessage(payload)
                        SocialTransport.TYPE_FRIEND_REQUEST -> onFriendRequest(payload)
                        SocialTransport.TYPE_PRESENCE -> onPresence(payload)
                        else -> Unit // lobby + voice payloads are consumed by their managers
                    }
                }
            }
        } catch (error: RejectedExecutionException) {
            Logging.w(TAG, "Social worker is unavailable", error)
        }
    }

    private fun onDirectMessage(payload: JsonObject) {
        val sender = payload.stringField("sender").orEmpty()
        if (sender.isBlank() || sender.equals(SocialTransport.selfName(), ignoreCase = true)) return
        val to = payload.stringField("to").orEmpty()
        if (!isForMe(to)) return
        val text = payload.stringField("text").orEmpty()
        if (text.isBlank()) return

        val friend = ensureTurtleFriend(sender, reason = "Messaged you")
        if (friend.blocked) {
            Logging.i(TAG, "Dropped a message from blocked user $sender")
            return
        }
        val conversation = ensureDirectConversation(friend)
        val messageId = payload.stringField("msgId") ?: UUID.randomUUID().toString()
        val duplicate = synchronized(lock) { threads.values.any { thread -> thread.any { it.id == messageId } } }
        if (duplicate) return
        val message = SocialMessage(
            id = messageId,
            conversationId = conversation.id,
            authorName = sender,
            authorId = friend.key,
            fromSelf = false,
            text = text,
            sentAtMs = System.currentTimeMillis(),
            deletable = false,
        )
        appendMessage(message)
        if (!friend.ignored) {
            bumpUnread(conversation.id)
            notify(conversation, message)
        }
        publish()
    }

    private fun onFriendRequest(payload: JsonObject) {
        val sender = payload.stringField("sender").orEmpty()
        if (sender.isBlank() || sender.equals(SocialTransport.selfName(), ignoreCase = true)) return
        val action = payload.stringField("action") ?: return
        val target = payload.stringField("name").orEmpty()

        when (action) {
            "request" -> {
                if (!target.equals(SocialTransport.selfName(), ignoreCase = true)) return
                if (game.friends.any { it.displayName.equals(sender, ignoreCase = true) }) {
                    // Already friends - tell them we accepted so their outgoing request clears.
                    SocialTransport.send(
                        JsonObject().apply {
                            addProperty("t", SocialTransport.TYPE_FRIEND_REQUEST)
                            addProperty("action", "accept")
                            addProperty("name", sender)
                        }
                    )
                    return
                }
                if (game.requests.none { it.displayName.equals(sender, true) && it.direction == FriendRequestDirection.INCOMING }) {
                    game.requests.add(
                        FriendRequest(
                            id = UUID.randomUUID().toString(),
                            source = SocialSource.TURTLE,
                            displayName = sender,
                            detail = "Wants to be friends",
                            direction = FriendRequestDirection.INCOMING,
                            createdAtMs = System.currentTimeMillis(),
                        )
                    )
                    appContext()?.let { context -> SocialNotifications.notifyFriendRequest(context, sender) }
                }
            }
            "accept" -> {
                if (!target.equals(SocialTransport.selfName(), ignoreCase = true)) return
                game.requests.removeAll {
                    it.direction == FriendRequestDirection.OUTGOING && it.displayName.equals(sender, true)
                }
                ensureTurtleFriend(sender, reason = "Accepted your friend request")
                statusMessage = "$sender accepted your friend request."
            }
            "reject" -> {
                if (!target.equals(SocialTransport.selfName(), ignoreCase = true)) return
                game.requests.removeAll {
                    it.direction == FriendRequestDirection.OUTGOING && it.displayName.equals(sender, true)
                }
                statusMessage = "$sender declined your friend request."
            }
        }
        persist()
        publish()
    }

    private fun onPresence(payload: JsonObject) {
        val sender = payload.stringField("sender").orEmpty()
        if (sender.isBlank() || sender.equals(SocialTransport.selfName(), ignoreCase = true)) return

        val now = System.currentTimeMillis()
        var changed = false
        game = game.copy(
            friends = game.friends.map { friend ->
                val isTheirs = friend.displayName.equals(sender, ignoreCase = true) ||
                    friend.minecraftName?.equals(sender, ignoreCase = true) == true
                if (!isTheirs) return@map friend

                val status = when (payload.stringField("status")) {
                    "IDLE" -> PresenceStatus.IDLE
                    "OFFLINE" -> PresenceStatus.OFFLINE
                    "DO_NOT_DISTURB" -> PresenceStatus.DO_NOT_DISTURB
                    else -> PresenceStatus.ONLINE
                }
                val lobbyId = payload.stringField("lobbyId")
                changed = true
                friend.copy(
                    presence = status,
                    presenceLabel = payload.stringField("label"),
                    inParty = !lobbyId.isNullOrBlank(),
                    lastSeenMs = now,
                    activity = lobbyId?.let {
                        SocialActivity(
                            label = "Minecraft",
                            detail = payload.stringField("lobbyName") ?: "Turtle party",
                            startedAtMs = now,
                        )
                    },
                    minecraftName = payload.stringField("minecraft")?.takeIf { it.isNotBlank() } ?: friend.minecraftName,
                )
            }.toMutableList()
        )
        if (changed) {
            persist()
            publish()
        }
    }

    private fun isForMe(target: String): Boolean {
        if (target.isBlank()) return true
        val identity = SocialIdentityStore.current()
        return target.equals(SocialTransport.selfName(), ignoreCase = true) ||
            target.equals(identity.displayName, ignoreCase = true) ||
            target.equals(identity.effectiveName, ignoreCase = true)
    }

    private fun ensureTurtleFriend(name: String, reason: String): SocialFriend {
        val existing = game.friends.firstOrNull {
            it.displayName.equals(name, true) || it.minecraftName?.equals(name, true) == true
        }
        if (existing != null) return existing
        val created = SocialFriend(
            key = "turtle:${UUID.randomUUID()}",
            source = SocialSource.TURTLE,
            displayName = name,
            minecraftName = name,
            presence = PresenceStatus.ONLINE,
            presenceLabel = reason,
            lastSeenMs = System.currentTimeMillis(),
        )
        game.friends.add(created)
        return created
    }

    // ── Persistence helpers ────────────────────────────────────────────────────────

    private fun appendMessage(message: SocialMessage) {
        synchronized(lock) {
            val thread = threads.getOrPut(message.conversationId) { mutableListOf() }
            thread.add(message)
            while (thread.size > MAX_MESSAGES_PER_THREAD) thread.removeAt(0)
        }
        updateConversation(message.conversationId) { conversation ->
            conversation.copy(
                lastMessage = if (message.text.isBlank()) {
                    message.attachments.firstOrNull()?.fileName ?: "Attachment"
                } else {
                    message.text
                },
                lastMessageAtMs = message.sentAtMs,
            )
        }
        persist()
    }

    private fun bumpUnread(conversationId: String) {
        if (openConversationId == conversationId) return
        updateConversation(conversationId) { it.copy(unreadCount = it.unreadCount + 1) }
    }

    private fun updateConversation(conversationId: String, transform: (SocialConversation) -> SocialConversation) {
        conversations = conversations.map { if (it.id == conversationId) transform(it) else it }.toMutableList()
    }

    private fun notify(conversation: SocialConversation, message: SocialMessage) {
        val title = conversation.title
        val context = appContext() ?: return
        SocialNotifications.notifyMessage(context, conversation.id, title, message.text)
    }

    private fun ensureDirectConversation(friend: SocialFriend): SocialConversation {
        val id = "dm:${friend.key}"
        conversations.firstOrNull { it.id == id }?.let { existing ->
            val updated = existing.copy(
                title = friend.displayName,
                subtitle = friend.presenceLabel ?: friend.subtitle,
                peerKey = friend.key,
                source = friend.source,
            )
            updateConversation(id) { updated }
            return updated
        }
        val created = SocialConversation(
            id = id,
            kind = ConversationKind.DIRECT,
            title = friend.displayName,
            subtitle = friend.presenceLabel ?: friend.subtitle,
            peerKey = friend.key,
            source = friend.source,
            canSend = true,
            canDelete = true,
            supportsAttachments = friend.source == SocialSource.DISCORD,
        )
        conversations.add(created)
        persist()
        return created
    }

    private fun ensureLobbyConversation(lobby: PartyLobby) {
        val id = "lobby:${lobby.id}"
        conversations.firstOrNull { it.id == id }?.let { existing ->
            val updated = existing.copy(
                title = lobby.name,
                subtitle = lobby.members.size.toString() + " member(s)",
                source = SocialSource.TURTLE,
                canSend = true,
                canDelete = true,
            )
            if (updated != existing) conversations[conversations.indexOf(existing)] = updated
            return
        }
        conversations.add(
            SocialConversation(
                id = id,
                kind = ConversationKind.LOBBY,
                title = lobby.name,
                subtitle = lobby.members.size.toString() + " member(s)",
                platformChannelId = lobby.id,
                source = SocialSource.TURTLE,
                canSend = true,
                canDelete = true,
            )
        )
        persist()
    }

    private fun ensureChannelConversation(linked: LinkedChannel) {
        val id = LinkedChannelManager.conversationId(linked)
        if (conversations.any { it.id == id }) return
        conversations.add(
            SocialConversation(
                id = id,
                kind = ConversationKind.CHANNEL,
                title = "#${linked.channelName}",
                subtitle = linked.guildName,
                platformChannelId = linked.channelId,
                source = SocialSource.DISCORD,
                canSend = true,
                canDelete = true,
                supportsAttachments = false,
            )
        )
        persist()
    }

    private fun refreshConversationPreview(conversationId: String) {
        synchronized(lock) {
            val thread = threads[conversationId] ?: return
            val last = thread.lastOrNull() ?: return
            updateConversation(conversationId) {
                it.copy(lastMessage = last.text, lastMessageAtMs = last.sentAtMs)
            }
        }
    }

    private fun allTurtleFriends(): List<SocialFriend> = synchronized(lock) { game.friends.toList() }

    private fun allFriends(): List<SocialFriend> {
        val turtle = allTurtleFriends()
        val discordIds = turtle.mapNotNull { it.discordUserId?.lowercase() }.toSet()
        val dedupedDiscord = discordFriends.filterNot { friend ->
            friend.discordUserId?.lowercase()?.let { discordIds.contains(it) } == true
        }
        return turtle + dedupedDiscord
    }

    private fun syncConversationsWithFriends(friends: List<SocialFriend>) {
        for (friend in friends) {
            if (friend.isMuted) continue
            ensureDirectConversation(friend)
        }
        val validPeerKeys = friends.map { it.key }.toSet()
        // Never drop cached Discord DM threads while the directory/network is unavailable:
        // they may contain the only local copy of messages the user has not read yet.
        conversations.removeAll {
            it.kind == ConversationKind.DIRECT && it.peerKey != null &&
                it.source == SocialSource.TURTLE && it.peerKey !in validPeerKeys
        }
    }

    private fun persist() {
        synchronized(lock) {
            SocialStorage.write(FRIENDS_FILE, game)
            // Mutable map with a list per thread; Gson serialises both fine.
            SocialStorage.write(
                MESSAGES_FILE,
                MessageFile(
                    threads = threads.toMutableMap(),
                    conversations = conversations,
                    channelMessages = channelMessages,
                ),
            )
        }
    }

    // ── Snapshot ───────────────────────────────────────────────────────────────────

    private fun publish() {
        val friends = allFriends().sortedWith(
            compareBy<SocialFriend>({ it.isMuted }, { presenceRank(it.presence) }, { it.displayName.lowercase() })
        )
        syncConversationsWithFriends(friends)

        val lobbies = LobbyManager.current()
        val validLobbyIds = lobbies.map { it.id }.toSet()
        conversations.removeAll {
            it.kind == ConversationKind.LOBBY && it.platformChannelId !in validLobbyIds
        }
        // A guest can adopt the owner's lobby id after the first sync. Re-create the thread
        // for the canonical id so the Messages tab does not lose the party chat.
        lobbies.forEach { ensureLobbyConversation(it) }
        val linked = LinkedChannelManager.current()
        if (linked != null) ensureChannelConversation(linked)

        val requests = allTurtleRequests() + discordRequests
        val conversationsSorted = conversations.sortedWith(
            compareByDescending<SocialConversation> { it.lastMessageAtMs }
                .thenByDescending { it.unreadCount }
                .thenBy { it.title.lowercase() }
        )

        snapshot = SocialSnapshot(
            identity = SocialIdentityStore.current(),
            discordLinked = SocialIdentityStore.current().hasDiscordLink,
            friends = friends,
            requests = requests,
            conversations = conversationsSorted,
            lobbies = lobbies,
            linkedChannel = linked,
            voice = VoiceManager.current(),
            statusMessage = statusMessage,
            discordSessionInvalid = discordSessionInvalid,
            busy = busy,
        )

        val published = snapshot
        TaskExecutors.runInUIThread {
            for (listener in listeners) {
                runCatching { listener(published) }
                    .onFailure { error -> Logging.w(TAG, "Social listener failed", error) }
            }
        }
    }

    private fun allTurtleRequests(): List<FriendRequest> = synchronized(lock) { game.requests.toList() }

    private fun presenceRank(presence: PresenceStatus): Int = when (presence) {
        PresenceStatus.ONLINE -> 0
        PresenceStatus.IDLE -> 1
        PresenceStatus.DO_NOT_DISTURB -> 2
        PresenceStatus.UNKNOWN -> 3
        PresenceStatus.OFFLINE -> 4
    }

    private fun runSocialTask(block: () -> Unit) {
        try {
            block()
        } catch (error: Throwable) {
            if (error is VirtualMachineError) throw error
            // The worker is long-lived. One malformed payload, storage failure or unexpected
            // backend error must be reported without killing every later social action.
            Logging.e(TAG, "Social task failed", error)
            statusMessage = "Something went wrong in Friends. Please try again."
            busy = false
            runCatching { publish() }
                .onFailure { publishError -> Logging.e(TAG, "Could not publish social error state", publishError) }
        }
    }

    private fun enqueue(block: () -> Unit) {
        attach()
        try {
            worker.execute { runSocialTask(block) }
        } catch (error: RejectedExecutionException) {
            Logging.w(TAG, "Social worker is unavailable", error)
            statusMessage = "Friends is unavailable right now. Please try again."
        }
    }

    private fun publishLater() = enqueue { publish() }

    private fun appContext(): Context? = runCatching { ContextExecutor.getApplication() }.getOrNull()
}

/** Minecraft name hint used in the presence envelope; blank when no account is signed in. */
private fun SocialIdentity.minecraftNameHint(): String? =
    runCatching { com.endiq.turtlelauncher.feature.accounts.AccountsManager.currentAccount?.username }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
