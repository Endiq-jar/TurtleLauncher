package com.endiq.turtlelauncher.feature.terracotta.chat

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.feature.terracotta.Terracotta
import com.endiq.turtlelauncher.feature.terracotta.TerracottaState
import com.endiq.turtlelauncher.ui.subassembly.aichat.ChatMessage
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * Chat piggybacked on Terracotta's P2P connection. Terracotta/EasyTier itself has no chat
 * feature - it only establishes a virtual LAN between host and guest(s) (see
 * [net.burningtnt.terracotta.TerracottaAndroidAPI] and the VpnService route setup in
 * [com.endiq.turtlelauncher.feature.terracotta.TerracottaVpnService]) and hands back a
 * server address to join in Minecraft. Everything below is a small custom protocol layered
 * on top of that tunnel, once it's up:
 *
 * - Host: plain [ServerSocket] on [CHAT_PORT], one thread per connected guest, star
 *   topology - broadcasts every line to all *other* connected guests and surfaces it
 *   locally, same as a message the host itself sends.
 * - Guest: connects out to the host's virtual IP - taken from [TerracottaState.GuestOK.getUrl],
 *   which is the same host:port string FCL's own UI hands the user to paste into Minecraft's
 *   "Add Server" screen (see MultiplayerDialog.GuestOkUI in FCL-Team/FoldCraftLauncher), so
 *   the host portion is already known to be reachable over the tunnel - on [CHAT_PORT].
 * - Wire format: newline-delimited JSON, `{"sender":"name","text":"..."}` per line, UTF-8.
 *
 * Lifecycle is driven entirely by [Terracotta]'s own state listener - start() connects/listens
 * when the state becomes [TerracottaState.HostOK] / [TerracottaState.GuestOK], stop() tears
 * everything down on any other state (back to waiting, or an exception).
 */
object TerracottaChat {
    /** Arbitrary high port, distinct from any Minecraft server port Terracotta might expose,
     *  just needs to be the same fixed value on both ends of the tunnel. */
    private const val CHAT_PORT = 34199

    fun interface Listener {
        fun onMessage(message: ChatMessage)
    }

    /**
     * Receives every line that carries a `t` field (the Friends feature's envelopes: DMs,
     * lobby state, presence, voice signalling). Those lines are *not* surfaced as chat
     * messages - the two channels share this transport so social features work exactly when
     * the Friends/LAN tunnel is up, without polluting the party chat log.
     */
    fun interface PayloadListener {
        fun onPayload(payload: JsonObject)
    }

    private val listeners = CopyOnWriteArrayList<Listener>()
    private val payloadListeners = CopyOnWriteArrayList<PayloadListener>()
    private val executor = Executors.newCachedThreadPool()

    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var guestSocket: Socket? = null
    private val hostClientWriters = CopyOnWriteArrayList<OutputStream>()
    private val hostClientSockets = CopyOnWriteArrayList<Socket>()

    @Volatile private var running = false

    fun addListener(listener: Listener) = listeners.add(listener)
    fun removeListener(listener: Listener) = listeners.remove(listener)

    fun addPayloadListener(listener: PayloadListener) {
        if (!payloadListeners.contains(listener)) payloadListeners.add(listener)
    }

    fun removePayloadListener(listener: PayloadListener) = payloadListeners.remove(listener)

    /**
     * Sends a structured payload to everyone on the tunnel (DMs filter on the receiving
     * side). Returns false when the tunnel has no peer or the socket write fails, so callers can
     * mark a message as queued instead of pretending it was delivered. The small control frame
     * is written synchronously to make that result accurate.
     */
    fun sendPayload(payload: JsonObject): Boolean {
        if (!running) return false
        val line = payload.toString() + "\n"
        return when (Terracotta.getMode()) {
            Terracotta.TerracottaMode.HOST -> broadcastFromHost(line, exclude = null)
            Terracotta.TerracottaMode.GUEST -> {
                val socket = guestSocket ?: return false
                if (!socket.isConnected || socket.isClosed) return false
                return writeLine(socket, line)
            }
            null -> false
        }
    }

    private val stateListener = Terracotta.StateListener { state ->
        when (state) {
            is TerracottaState.HostOK -> startHost()
            is TerracottaState.GuestOK -> startGuest(state)
            else -> stop()
        }
    }

    /** Call once (idempotent) before relying on chat - typically alongside
     *  Terracotta.initialize(). Safe to call from any thread.
     *
     *  The state listener only fires on *changes*, so if Terracotta is already in a live
     *  HostOK/GuestOK state when this is called (e.g. the Friends screen opens after a party
     *  is already connected), the chat transport would never start. Reconcile with the
     *  current state explicitly so attach always reflects reality.
     */
    @Synchronized
    fun attach() {
        Terracotta.removeStateListener(stateListener) // avoid double-registration
        Terracotta.addStateListener(stateListener)
        when (val state = Terracotta.getState()) {
            is TerracottaState.HostOK -> startHost()
            is TerracottaState.GuestOK -> startGuest(state)
            else -> stop()
        }
    }

    /** True once a chat transport (host or guest) actually has a peer, not merely a listening socket. */
    val isActive: Boolean
        get() = running && when (Terracotta.getMode()) {
            Terracotta.TerracottaMode.HOST -> hostClientWriters.isNotEmpty()
            Terracotta.TerracottaMode.GUEST -> guestSocket?.let { it.isConnected && !it.isClosed } == true
            null -> false
        }

    /** Sends a chat message as the local player. No-op if chat isn't connected. */
    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || !running) return

        val sender = AccountsManager.currentAccount?.username ?: "Player"
        val line = JsonObject().apply {
            addProperty("sender", sender)
            addProperty("text", trimmed)
        }.toString() + "\n"

        when (Terracotta.getMode()) {
            Terracotta.TerracottaMode.HOST -> executor.execute { broadcastFromHost(line, exclude = null) }
            Terracotta.TerracottaMode.GUEST -> executor.execute { writeLine(guestSocket, line) }
            null -> Unit
        }

        // The sender doesn't get their own message echoed back over the socket
        // (host doesn't send to itself, guest only reads what the host relays back
        // to *other* guests) - surface it locally right away either way.
        notifyListeners(ChatMessage(text = trimmed, isUser = true))
    }

    @Synchronized
    private fun startHost() {
        if (running && serverSocket != null) return
        stopInternal()

        running = true
        executor.execute {
            try {
                val socket = ServerSocket()
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(CHAT_PORT))
                serverSocket = socket

                while (running) {
                    val client = try {
                        socket.accept()
                    } catch (t: Throwable) {
                        if (running) Logging.w("TerracottaChat", "Host accept loop stopped", t)
                        break
                    }
                    handleHostClient(client)
                }
            } catch (t: Throwable) {
                Logging.w("TerracottaChat", "Failed to start chat host server", t)
                running = false
            }
        }
    }

    private fun handleHostClient(client: Socket) {
        val output = try {
            client.getOutputStream()
        } catch (t: Throwable) {
            Logging.w("TerracottaChat", "Could not open chat client output", t)
            runCatching { client.close() }
            return
        }
        hostClientWriters.add(output)
        hostClientSockets.add(client)
        executor.execute {
            try {
                BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8)).use { reader ->
                    while (running) {
                        val line = reader.readLine() ?: break
                        val message = parseLine(line)
                        // Surface incoming chat locally. A `t` field marks a Friends-feature
                        // envelope (dm/lobby/presence/voice); parseLine already fanned it out to
                        // the payload listeners and returned null, but it must still be relayed to
                        // every other connected guest below - otherwise a DM or presence signal
                        // from one guest never reaches the others in a multi-guest party.
                        if (message != null) notifyListeners(message)
                        // Relay the raw line to every other connected guest, not back to the sender.
                        broadcastFromHost(line + "\n", exclude = output)
                    }
                }
            } catch (t: Throwable) {
                Logging.w("TerracottaChat", "Chat client connection dropped", t)
            } finally {
                hostClientWriters.remove(output)
                hostClientSockets.remove(client)
                runCatching { client.close() }
            }
        }
    }

    /** Returns true only when at least one peer existed and every write succeeded. */
    private fun broadcastFromHost(line: String, exclude: OutputStream?): Boolean {
        val targets = hostClientWriters.filter { it !== exclude }
        if (targets.isEmpty()) return false
        val bytes = line.toByteArray(StandardCharsets.UTF_8)
        var delivered = true
        for (writer in targets) {
            if (!writeLine(writer, bytes)) delivered = false
        }
        return delivered
    }

    @Synchronized
    private fun startGuest(state: TerracottaState.GuestOK) {
        if (running && guestSocket != null) return
        stopInternal()

        val host = state.url?.substringBeforeLast(':')
        if (host.isNullOrBlank()) {
            Logging.w("TerracottaChat", "GuestOK had no usable url for chat: ${state.url}")
            return
        }

        running = true
        executor.execute {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(host, CHAT_PORT), 10_000)
                guestSocket = socket

                BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)).use { reader ->
                    while (running) {
                        val line = reader.readLine() ?: break
                        val message = parseLine(line) ?: continue
                        notifyListeners(message)
                    }
                }
            } catch (t: Throwable) {
                if (running) Logging.w("TerracottaChat", "Guest chat connection failed", t)
            } finally {
                running = false
            }
        }
    }

    private fun writeLine(socket: Socket?, line: String): Boolean {
        val target = socket ?: return false
        return try {
            writeLine(target.getOutputStream(), line.toByteArray(StandardCharsets.UTF_8))
        } catch (t: Throwable) {
            Logging.w("TerracottaChat", "Failed to send chat message", t)
            false
        }
    }

    private fun writeLine(output: OutputStream, bytes: ByteArray): Boolean = try {
        // Frames are small, but concurrent voice/DM calls must never interleave their JSON.
        synchronized(output) {
            output.write(bytes)
            output.flush()
        }
        true
    } catch (t: Throwable) {
        Logging.w("TerracottaChat", "Failed to send chat message", t)
        false
    }

    private fun parseLine(line: String): ChatMessage? {
        return try {
            val obj = JsonParser.parseString(line).asJsonObject
            val sender = obj.get("sender")?.asString ?: "Player"
            // A `t` field marks a Friends-feature envelope (dm / lobby / presence / voice). It
            // is fanned out to SocialTransport and never rendered as a party chat line.
            if (obj.has("t")) {
                notifyPayloadListeners(obj)
                null
            } else {
                val text = obj.get("text")?.asString ?: return null
                ChatMessage(text = "$sender: $text", isUser = false)
            }
        } catch (t: Throwable) {
            Logging.w("TerracottaChat", "Dropped malformed chat line", t)
            null
        }
    }

    @Synchronized
    private fun stop() {
        stopInternal()
    }

    private fun stopInternal() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { guestSocket?.close() }
        guestSocket = null
        // Close every connected guest's socket, not just drop the references: a client read
        // loop blocked on readLine() only returns when the peer closes, so leaving them open
        // would leak sockets (and their executor threads) until the guest disconnects on its
        // own after a timeout that may never come.
        hostClientSockets.forEach { runCatching { it.close() } }
        hostClientSockets.clear()
        hostClientWriters.clear()
    }

    private fun notifyListeners(message: ChatMessage) {
        for (listener in listeners) {
            runCatching { listener.onMessage(message) }
                .onFailure { error -> Logging.w("TerracottaChat", "Chat listener failed", error) }
        }
    }

    private fun notifyPayloadListeners(payload: JsonObject) {
        for (listener in payloadListeners) {
            runCatching { listener.onPayload(payload) }
                .onFailure { e -> Logging.w("TerracottaChat", "Social payload listener failed", e) }
        }
    }
}
