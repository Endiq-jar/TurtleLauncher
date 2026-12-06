#!/usr/bin/env python3
"""Regression guards for Friends crashes, lost mutations and false delivery states."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher"
social = java / "feature/social"
repo = (social / "SocialRepository.kt").read_text()
lobby = (social / "LobbyManager.kt").read_text()
voice = (social / "VoiceManager.kt").read_text()
transport = (java / "feature/terracotta/chat/TerracottaChat.kt").read_text()
friends_ui = (java / "ui/fragment/friends/FriendsFragment.kt").read_text()
conversation_ui = (java / "ui/fragment/friends/ConversationFragment.kt").read_text()
row_adapter = (java / "ui/subassembly/friends/SocialRowAdapter.kt").read_text()
message_adapter = (java / "ui/subassembly/friends/SocialMessageAdapter.kt").read_text()

# Picker callbacks build Android dialogs, so they must be delivered on the main thread.
assert "TaskExecutors.runInUIThread { onResult(result) }" in repo
assert "TaskExecutors.runInUIThread { onResult(result) }" in repo.split("fun listChannelChoices", 1)[1]

# A sent request is not an established friendship; it remains retryable while offline.
add_friend = repo.split("fun addGameFriend", 1)[1].split("fun removeFriend", 1)[0]
assert "game.friends.add" not in add_friend
assert "FriendRequestDirection.OUTGOING" in add_friend
assert "It will be sent when Friends/LAN connects" in add_friend
assert "private fun retryTurtleRequests()" in repo

# Remote failures must not remove the Discord copy as if Discord had accepted the change.
# The Turtle friend row can still be removed immediately; the Discord row is retained for retry.
remove_friend = repo.split("fun removeFriend", 1)[1].split("fun setBlocked", 1)[0]
assert "var discordRemoved = discord == null" in remove_friend
assert ".onFailure { error ->" in remove_friend
assert "if (discordRemoved)" in remove_friend
assert "discordFriends = discordFriends.filterNot { it.key == key }" in remove_friend
reject = repo.split("fun rejectRequest", 1)[1].split("// ── Conversations", 1)[0]
assert ".onSuccess { discordRequests = discordRequests.filterNot" in reject
assert ".onFailure" in reject

# Channel sends use the same durable queue/retry path as Discord DMs.
assert "sendToChannel(conversation, body)" in repo
retry = repo.split("private fun retryQueuedMessages", 1)[1].split("private fun replaceMessage", 1)[0]
assert "LinkedChannelManager.send(message.text).getOrThrow()" in retry
assert "The linked channel changed before this message was sent." in retry
unlink = repo.split("fun unlinkDiscord", 1)[1].split("// ── Friends", 1)[0]
assert "LinkedChannelManager.unlink()" in unlink
assert "conversations.removeAll { it.kind == ConversationKind.CHANNEL }" in unlink

# Worker tasks survive malformed payloads/backend errors and always clear busy state.
assert "private fun runSocialTask(block: () -> Unit)" in repo
assert "busy = false" in repo.split("private fun runSocialTask", 1)[1].split("private fun enqueue", 1)[0]
assert "SocialDataRules.gameFile" in repo and "SocialDataRules.messageFile" in repo

# Party join/sync must reconcile the guest's provisional id with the owner's id by invite code.
assert "@Synchronized\n    private fun onPayload" in lobby
assert "code.takeIf { it.isNotBlank() }?.let { invite -> lobbies.firstOrNull { it.inviteCode == invite } }" in lobby
assert "payload.arrayField(\"members\")" in lobby
assert "it.id == lobbyId || it.id == existing?.id" in lobby

# Voice rosters are scoped to the joined party and malformed booleans cannot kill the listener.
assert "fun updateMembers(channelId: String, memberNames: List<String>)" in voice
assert "state.channelId != channelId" in voice
assert "payload.booleanField(\"muted\")" in voice
assert "payload.booleanField(\"speaking\")" in voice

# A listening host with no clients (or a guest still connecting) is not a live social transport.
assert "Terracotta.TerracottaMode.HOST -> hostClientWriters.isNotEmpty()" in transport
assert "guestSocket?.let { it.isConnected && !it.isClosed } == true" in transport
assert "Terracotta.TerracottaMode.HOST -> broadcastFromHost(line, exclude = null)" in transport
assert "return writeLine(socket, line)" in transport

# UI state must not offer dead-end actions or clear text before a conversation is resolved.
assert "voice.connection != VoiceConnectionState.DISCONNECTED" in friends_ui
assert "connected && voice.capabilities.noiseSuppression" in friends_ui
assert "binding.sendButton.isEnabled = false" in conversation_ui
assert "conversation?.canSend != true" in conversation_ui
assert "social_conversation_missing" in conversation_ui
assert "rows.getOrNull(position)" in row_adapter
assert "rows.getOrNull(position)" in message_adapter

print("Social reliability checks passed: main-thread pickers, durable requests/queues, safe party/voice state")
