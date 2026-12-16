package com.example.services.telegram

import kotlin.math.max

/**
 * Layer 181 TL parsers for Telegram dialogs, folders, messages, users, chats, and real-time updates.
 * Designed defensively so unknown optional Telegram extensions never break stream parsing.
 */
object TelegramTlParsers {

    fun parsePeer(reader: TlReader): TelegramPeerRef = when (val ctor = reader.readInt()) {
        TlIds.PEER_USER -> TelegramPeerRef(PeerKind.USER, reader.readLong())
        TlIds.PEER_CHAT -> TelegramPeerRef(PeerKind.CHAT, reader.readLong())
        TlIds.PEER_CHANNEL -> TelegramPeerRef(PeerKind.CHANNEL, reader.readLong())
        else -> throw IllegalStateException("Unknown Peer constructor 0x${ctor.toUInt().toString(16)}")
    }

    fun parseInputPeerToKey(reader: TlReader): String? = when (reader.readInt()) {
        TlIds.INPUT_PEER_USER -> {
            val id = reader.readLong()
            reader.readLong() // access_hash
            "${PeerKind.USER.name}:$id"
        }

        TlIds.INPUT_PEER_CHAT -> "${PeerKind.CHAT.name}:${reader.readLong()}"
        TlIds.INPUT_PEER_CHANNEL -> {
            val id = reader.readLong()
            reader.readLong() // access_hash
            "${PeerKind.CHANNEL.name}:$id"
        }

        TlIds.INPUT_PEER_EMPTY, TlIds.INPUT_PEER_SELF -> null
        else -> null
    }

    fun parseDialogsPage(data: ByteArray, pageLimit: Int): DialogsPage {
        val reader = TlReader(data)
        val ctor = reader.readInt()
        if (ctor == TlIds.MESSAGES_DIALOGS_NOT_MODIFIED) {
            return DialogsPage(emptyList(), emptyMap(), emptyMap(), emptyMap(), hasMore = false)
        }
        val totalCount = if (ctor == TlIds.MESSAGES_DIALOGS_SLICE) reader.readInt() else -1

        val rawDialogs = readVector(reader) { parseRawDialog(it) }.filterNotNull()
        val rawMessages = readVector(reader) { parseRawMessage(it) }.filterNotNull()
        val chats = readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
        val users = readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }

        val msgByPeerAndId = rawMessages.associateBy { "${it.peerKey}#${it.id}" }
        val msgById = rawMessages.associateBy { it.id }
        val latestByPeer = mutableMapOf<String, ChatMessage>()

        val dialogs = rawDialogs.mapNotNull { raw ->
            val resolvedPeer = resolvePeerWithAccessHash(raw.peer, users, chats)
            val user = if (resolvedPeer.kind == PeerKind.USER) users[resolvedPeer.id] else null
            val chat = if (resolvedPeer.kind != PeerKind.USER) chats[resolvedPeer.id] else null

            val title = when {
                user != null -> if (user.isSelf) "Saved Messages" else user.displayName
                chat != null -> chat.title
                else -> return@mapNotNull null
            }

            val topMsg = msgByPeerAndId["${resolvedPeer.key}#${raw.topMessageId}"] ?: msgById[raw.topMessageId]
            val enrichedMsg = topMsg?.let { msg ->
                val senderName = msg.senderId?.let { users[it]?.displayName ?: chats[it]?.title }
                msg.copy(
                    peerKey = resolvedPeer.key,
                    senderName = senderName,
                    isRead = if (msg.isOutgoing) msg.id <= raw.readOutboxMaxId else msg.id <= raw.readInboxMaxId,
                )
            }
            if (enrichedMsg != null) {
                latestByPeer[resolvedPeer.key] = enrichedMsg
            }

            val isOnline = (user?.presence as? UserPresence.Online)?.let {
                it.expiresAt > (System.currentTimeMillis() / 1000L)
            } ?: false

            val nowSec = (System.currentTimeMillis() / 1000L).toInt()
            val isMuted = raw.muteUntil > nowSec || raw.muteUntil == Int.MAX_VALUE

            DialogItem(
                peer = resolvedPeer,
                title = title,
                initials = computeInitials(title),
                avatarColorIndex = avatarColorIndexFor(resolvedPeer.id),
                isVerified = user?.isVerified ?: chat?.isVerified ?: false,
                isOnline = isOnline,
                presence = user?.presence ?: UserPresence.Unknown,
                photoId = user?.photoId ?: chat?.photoId,
                topMessageId = raw.topMessageId,
                lastMessagePreview = enrichedMsg?.previewSummary().orEmpty(),
                lastMessageDate = enrichedMsg?.date ?: 0,
                lastMessageOutgoing = enrichedMsg?.isOutgoing ?: false,
                lastMessageRead = if (enrichedMsg?.isOutgoing == true) {
                    enrichedMsg.id <= raw.readOutboxMaxId
                } else {
                    false
                },
                unreadCount = raw.unreadCount,
                unreadMark = raw.unreadMark,
                pinned = raw.pinned,
                muted = isMuted,
                archived = raw.folderId == 1,
                readInboxMaxId = raw.readInboxMaxId,
                readOutboxMaxId = raw.readOutboxMaxId,
                isGroup = chat?.isGroup ?: false,
                isChannel = chat?.isChannel ?: false,
                participantsCount = chat?.participantsCount,
                folderId = raw.folderId,
                isCreator = chat?.isCreator ?: false,
                left = chat?.left ?: false,
                adminRights = chat?.adminRights,
                bannedRights = chat?.bannedRights,
                defaultBannedRights = chat?.defaultBannedRights,
                username = chat?.username,
                slowmodeEnabled = chat?.slowmodeEnabled ?: false,
            )
        }

        val hasMore = if (totalCount >= 0) dialogs.size >= pageLimit else dialogs.size >= pageLimit
        return DialogsPage(
            dialogs = dialogs,
            users = users,
            chats = chats,
            messagesByPeer = latestByPeer,
            hasMore = hasMore,
        )
    }

    fun parseDialogFilters(data: ByteArray): List<ChatFolder> {
        val reader = TlReader(data)
        val ctor = reader.readInt()
        if (ctor == TlIds.MESSAGES_DIALOG_FILTERS) {
            reader.readInt() // flags
        } else if (ctor != TlIds.VECTOR) {
            return emptyList()
        }
        val filters = if (ctor == TlIds.VECTOR) {
            val count = reader.readInt()
            List(count) { parseSingleDialogFilter(reader) }
        } else {
            readVector(reader) { parseSingleDialogFilter(it) }
        }
        return filters.filterNotNull()
    }

    private fun parseSingleDialogFilter(reader: TlReader): ChatFolder? {
        return when (reader.readInt()) {
            TlIds.DIALOG_FILTER_DEFAULT -> null

            TlIds.DIALOG_FILTER -> {
                val flags = reader.readInt()
                val id = reader.readInt()
                val title = reader.readString()
                if ((flags and (1 shl 25)) != 0) reader.readString() // emoticon
                if ((flags and (1 shl 27)) != 0) reader.readInt() // color
                val pinned = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                val included = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                val excluded = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                ChatFolder(
                    id = id,
                    title = title,
                    kind = BuiltinFolderKind.CUSTOM,
                    includeContacts = (flags and (1 shl 0)) != 0,
                    includeNonContacts = (flags and (1 shl 1)) != 0,
                    includeGroups = (flags and (1 shl 2)) != 0,
                    includeBroadcasts = (flags and (1 shl 3)) != 0,
                    includeBots = (flags and (1 shl 4)) != 0,
                    excludeMuted = (flags and (1 shl 11)) != 0,
                    excludeRead = (flags and (1 shl 12)) != 0,
                    excludeArchived = (flags and (1 shl 13)) != 0,
                    includePeerKeys = included,
                    excludePeerKeys = excluded,
                    pinnedPeerKeys = pinned,
                )
            }

            TlIds.DIALOG_FILTER_NEW -> {
                val flags = reader.readInt()
                val id = reader.readInt()
                val title = readTextWithEntities(reader)
                if ((flags and (1 shl 25)) != 0) reader.readString() // emoticon
                if ((flags and (1 shl 27)) != 0) reader.readInt() // color
                val pinned = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                val included = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                val excluded = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                ChatFolder(
                    id = id,
                    title = title,
                    kind = BuiltinFolderKind.CUSTOM,
                    includeContacts = (flags and (1 shl 0)) != 0,
                    includeNonContacts = (flags and (1 shl 1)) != 0,
                    includeGroups = (flags and (1 shl 2)) != 0,
                    includeBroadcasts = (flags and (1 shl 3)) != 0,
                    includeBots = (flags and (1 shl 4)) != 0,
                    excludeMuted = (flags and (1 shl 11)) != 0,
                    excludeRead = (flags and (1 shl 12)) != 0,
                    excludeArchived = (flags and (1 shl 13)) != 0,
                    includePeerKeys = included,
                    excludePeerKeys = excluded,
                    pinnedPeerKeys = pinned,
                )
            }

            TlIds.DIALOG_FILTER_CHATLIST -> {
                val flags = reader.readInt()
                val id = reader.readInt()
                val title = if (reader.peekInt() == TlIds.TEXT_WITH_ENTITIES) {
                    readTextWithEntities(reader)
                } else {
                    reader.readString()
                }
                if ((flags and (1 shl 25)) != 0) reader.readString() // emoticon
                if ((flags and (1 shl 27)) != 0) reader.readInt() // color
                val pinned = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                val included = readVector(reader) { parseInputPeerToKey(it) }.filterNotNull().toSet()
                ChatFolder(
                    id = id,
                    title = title,
                    kind = BuiltinFolderKind.CUSTOM,
                    includePeerKeys = included,
                    pinnedPeerKeys = pinned,
                )
            }

            else -> null
        }
    }

    fun parseMessagesPage(
        data: ByteArray,
        peerKey: String,
        readOutboxMaxId: Int,
        pageLimit: Int,
    ): MessagesPage {
        val reader = TlReader(data)
        val ctor = reader.readInt()
        if (ctor == TlIds.MESSAGES_NOT_MODIFIED) {
            return MessagesPage(emptyList(), emptyMap(), emptyMap(), hasMore = false)
        }

        var totalCount: Int? = null
        var nextRate: Int? = null
        when (ctor) {
            TlIds.MESSAGES_MESSAGES -> Unit
            TlIds.MESSAGES_MESSAGES_SLICE -> {
                val flags = reader.readInt()
                totalCount = reader.readInt() // count
                if ((flags and (1 shl 0)) != 0) nextRate = reader.readInt() // next_rate
                if ((flags and (1 shl 2)) != 0) reader.readInt() // offset_id_offset
            }

            TlIds.MESSAGES_CHANNEL_MESSAGES -> {
                val flags = reader.readInt()
                reader.readInt() // pts
                totalCount = reader.readInt() // count
                if ((flags and (1 shl 2)) != 0) reader.readInt() // offset_id_offset
            }

            else -> return MessagesPage(emptyList(), emptyMap(), emptyMap(), hasMore = false)
        }

        val rawMessages = readVector(reader) { parseRawMessage(it) }.filterNotNull()
        // For channelMessages, topics vector may appear before chats/users in newer layers;
        // read remaining vectors defensively.
        val chats = runCatching {
            readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
        }.getOrDefault(emptyMap())
        val users = runCatching {
            readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }
        }.getOrDefault(emptyMap())

        val enriched = rawMessages.map { msg ->
            val resolvedPeerKey = peerKey.ifBlank { msg.peerKey }
            val senderName = msg.senderId?.let { sid -> users[sid]?.displayName ?: chats[sid]?.title }
            msg.copy(
                peerKey = resolvedPeerKey,
                senderName = senderName,
                isRead = if (msg.isOutgoing) msg.id <= readOutboxMaxId else true,
            )
        }

        return MessagesPage(
            messages = enriched,
            users = users,
            chats = chats,
            hasMore = enriched.size >= pageLimit,
            totalCount = totalCount ?: enriched.size,
            nextRate = nextRate,
        )
    }

    /**
     * Parses real-time Updates envelopes (updates, updateShort, updateShortMessage, etc.)
     * into strongly-typed RealtimeTelegramEvent items.
     */
    fun parseUpdates(data: ByteArray, selfUserId: Long?): List<RealtimeTelegramEvent> {
        return runCatching {
            val reader = TlReader(data)
            when (reader.readInt()) {
                TlIds.UPDATE_SHORT_MESSAGE -> {
                    val flags = reader.readInt()
                    val isOut = (flags and (1 shl 1)) != 0
                    val msgId = reader.readInt()
                    val userId = reader.readLong()
                    val text = reader.readString()
                    val date = reader.readInt()
                    reader.readInt() // pts
                    reader.readInt() // pts_count
                    val fwd = if ((flags and (1 shl 2)) != 0) parseMessageFwdHeader(reader) else null
                    if ((flags and (1 shl 11)) != 0) reader.readLong() // via_bot_id
                    val replyTo = if ((flags and (1 shl 3)) != 0) parseMessageReplyHeader(reader) else null
                    val entities = if ((flags and (1 shl 7)) != 0) {
                        readVector(reader) { parseMessageEntity(it) }.filterNotNull()
                    } else {
                        emptyList()
                    }
                    val peerKey = "${PeerKind.USER.name}:$userId"
                    listOf(
                        RealtimeTelegramEvent.NewMessage(
                            ChatMessage(
                                id = msgId,
                                peerKey = peerKey,
                                senderId = if (isOut) selfUserId else userId,
                                isOutgoing = isOut,
                                date = date,
                                text = text,
                                entities = entities,
                                replyToMsgId = replyTo,
                                forwardInfo = fwd,
                            ),
                        ),
                    )
                }

                TlIds.UPDATE_SHORT_CHAT_MESSAGE -> {
                    val flags = reader.readInt()
                    val isOut = (flags and (1 shl 1)) != 0
                    val msgId = reader.readInt()
                    val fromId = reader.readLong()
                    val chatId = reader.readLong()
                    val text = reader.readString()
                    val date = reader.readInt()
                    reader.readInt() // pts
                    reader.readInt() // pts_count
                    val fwd = if ((flags and (1 shl 2)) != 0) parseMessageFwdHeader(reader) else null
                    if ((flags and (1 shl 11)) != 0) reader.readLong() // via_bot_id
                    val replyTo = if ((flags and (1 shl 3)) != 0) parseMessageReplyHeader(reader) else null
                    val entities = if ((flags and (1 shl 7)) != 0) {
                        readVector(reader) { parseMessageEntity(it) }.filterNotNull()
                    } else {
                        emptyList()
                    }
                    val peerKey = "${PeerKind.CHAT.name}:$chatId"
                    listOf(
                        RealtimeTelegramEvent.NewMessage(
                            ChatMessage(
                                id = msgId,
                                peerKey = peerKey,
                                senderId = fromId,
                                isOutgoing = isOut,
                                date = date,
                                text = text,
                                entities = entities,
                                replyToMsgId = replyTo,
                                forwardInfo = fwd,
                            ),
                        ),
                    )
                }

                TlIds.UPDATE_SHORT -> {
                    val ev = parseSingleUpdate(reader, emptyMap(), emptyMap())
                    listOfNotNull(ev)
                }

                TlIds.UPDATES, TlIds.UPDATES_COMBINED -> {
                    val updatesPos = reader.position
                    val events = mutableListOf<RealtimeTelegramEvent>()
                    val rawUpdates = readVector(reader) { parseSingleUpdate(it, emptyMap(), emptyMap()) }
                    val users = runCatching {
                        readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }
                    }.getOrDefault(emptyMap())
                    val chats = runCatching {
                        readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
                    }.getOrDefault(emptyMap())
                    // Attach discovered users/chats to NewMessage events
                    rawUpdates.filterNotNull().forEach { ev ->
                        if (ev is RealtimeTelegramEvent.NewMessage) {
                            val senderName = ev.message.senderId?.let { users[it]?.displayName ?: chats[it]?.title }
                            events.add(
                                ev.copy(
                                    message = ev.message.copy(senderName = senderName ?: ev.message.senderName),
                                    users = users,
                                    chats = chats,
                                ),
                            )
                        } else {
                            events.add(ev)
                        }
                    }
                    if (updatesPos >= 0) events else emptyList()
                }

                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Extracts the server-assigned message ID returned by messages.sendMessage,
     * supporting both updateShortSentMessage and full Updates responses.
     */
    fun parseSentMessageId(data: ByteArray): Int? {
        return runCatching {
            val reader = TlReader(data)
            when (reader.readInt()) {
                TlIds.UPDATE_SHORT_SENT_MESSAGE -> {
                    reader.readInt() // flags
                    reader.readInt() // id
                }

                TlIds.UPDATES, TlIds.UPDATES_COMBINED -> {
                    val events = parseUpdates(data, selfUserId = null)
                    events.filterIsInstance<RealtimeTelegramEvent.NewMessage>()
                        .firstOrNull()
                        ?.message
                        ?.id
                        ?: extractUpdateMessageId(data)
                }

                else -> null
            }
        }.getOrNull()
    }

    private fun extractUpdateMessageId(data: ByteArray): Int? {
        return runCatching {
            val reader = TlReader(data)
            val ctor = reader.readInt()
            if (ctor != TlIds.UPDATES && ctor != TlIds.UPDATES_COMBINED) return null
            if (reader.readInt() != TlIds.VECTOR) return null
            val count = reader.readInt()
            repeat(count) {
                val uCtor = reader.readInt()
                if (uCtor == TlIds.UPDATE_MESSAGE_ID) {
                    return reader.readInt()
                } else {
                    return null
                }
            }
            null
        }.getOrNull()
    }

    private fun parseSingleUpdate(
        reader: TlReader,
        users: Map<Long, CachedUser>,
        chats: Map<Long, CachedChat>,
    ): RealtimeTelegramEvent? {
        return when (reader.readInt()) {
            TlIds.UPDATE_NEW_MESSAGE, TlIds.UPDATE_NEW_CHANNEL_MESSAGE -> {
                val msg = parseRawMessage(reader)
                reader.readInt() // pts
                reader.readInt() // pts_count
                msg?.let { RealtimeTelegramEvent.NewMessage(it, users, chats) }
            }

            TlIds.UPDATE_EDIT_MESSAGE, TlIds.UPDATE_EDIT_CHANNEL_MESSAGE -> {
                val msg = parseRawMessage(reader)
                reader.readInt() // pts
                reader.readInt() // pts_count
                msg?.let { RealtimeTelegramEvent.EditedMessage(it.copy(isEdited = true)) }
            }

            TlIds.UPDATE_DELETE_MESSAGES -> {
                val ids = readIntVector(reader)
                reader.readInt() // pts
                reader.readInt() // pts_count
                RealtimeTelegramEvent.DeletedMessages(peerKey = null, messageIds = ids)
            }

            TlIds.UPDATE_DELETE_CHANNEL_MESSAGES -> {
                val channelId = reader.readLong()
                val ids = readIntVector(reader)
                reader.readInt() // pts
                reader.readInt() // pts_count
                RealtimeTelegramEvent.DeletedMessages(
                    peerKey = "${PeerKind.CHANNEL.name}:$channelId",
                    messageIds = ids,
                )
            }

            TlIds.UPDATE_USER_STATUS -> {
                val userId = reader.readLong()
                val presence = parseUserStatus(reader)
                RealtimeTelegramEvent.UserStatusChanged(userId, presence)
            }

            TlIds.UPDATE_USER_TYPING -> {
                val userId = reader.readLong()
                skipSendMessageAction(reader)
                RealtimeTelegramEvent.UserTyping("${PeerKind.USER.name}:$userId", userId)
            }

            TlIds.UPDATE_CHAT_USER_TYPING -> {
                val chatId = reader.readLong()
                val fromPeer = parsePeer(reader)
                skipSendMessageAction(reader)
                RealtimeTelegramEvent.UserTyping("${PeerKind.CHAT.name}:$chatId", fromPeer.id)
            }

            TlIds.UPDATE_CHANNEL_USER_TYPING -> {
                val flags = reader.readInt()
                val channelId = reader.readLong()
                if ((flags and (1 shl 0)) != 0) reader.readInt() // top_msg_id
                val fromPeer = parsePeer(reader)
                skipSendMessageAction(reader)
                RealtimeTelegramEvent.UserTyping("${PeerKind.CHANNEL.name}:$channelId", fromPeer.id)
            }

            TlIds.UPDATE_READ_HISTORY_INBOX -> {
                val flags = reader.readInt()
                if ((flags and (1 shl 0)) != 0) reader.readInt() // folder_id
                val peer = parsePeer(reader)
                val maxId = reader.readInt()
                val stillUnread = reader.readInt()
                reader.readInt() // pts
                reader.readInt() // pts_count
                RealtimeTelegramEvent.ReadInbox(peer.key, maxId, stillUnread)
            }

            TlIds.UPDATE_READ_HISTORY_OUTBOX -> {
                val peer = parsePeer(reader)
                val maxId = reader.readInt()
                reader.readInt() // pts
                reader.readInt() // pts_count
                RealtimeTelegramEvent.ReadOutbox(peer.key, maxId)
            }

            TlIds.UPDATE_READ_CHANNEL_INBOX -> {
                val flags = reader.readInt()
                if ((flags and (1 shl 0)) != 0) reader.readInt() // folder_id
                val channelId = reader.readLong()
                val maxId = reader.readInt()
                val stillUnread = reader.readInt()
                reader.readInt() // pts
                RealtimeTelegramEvent.ReadInbox("${PeerKind.CHANNEL.name}:$channelId", maxId, stillUnread)
            }

            TlIds.UPDATE_READ_CHANNEL_OUTBOX -> {
                val channelId = reader.readLong()
                val maxId = reader.readInt()
                RealtimeTelegramEvent.ReadOutbox("${PeerKind.CHANNEL.name}:$channelId", maxId)
            }

            TlIds.UPDATE_DIALOG_PINNED -> {
                val flags = reader.readInt()
                val pinned = (flags and (1 shl 0)) != 0
                if ((flags and (1 shl 1)) != 0) reader.readInt() // folder_id
                val peerCtor = reader.readInt()
                val peerKey = if (peerCtor == 0xe56dbf05.toInt()) { // dialogPeer
                    parsePeer(reader).key
                } else {
                    if (peerCtor == 0x514519e2) reader.readInt() // dialogPeerFolder
                    null
                }
                peerKey?.let { RealtimeTelegramEvent.DialogPinnedChanged(it, pinned) }
            }

            TlIds.UPDATE_MESSAGE_REACTIONS -> {
                val flags = reader.readInt()
                val peer = parsePeer(reader)
                val msgId = reader.readInt()
                if ((flags and (1 shl 0)) != 0) reader.readInt() // top_msg_id
                val reactions = parseMessageReactions(reader)
                RealtimeTelegramEvent.MessageReactionsUpdated(peer.key, msgId, reactions)
            }

            TlIds.UPDATE_MESSAGE_POLL -> {
                val flags = reader.readInt()
                val pollId = reader.readLong()
                val pollOnly = if ((flags and (1 shl 0)) != 0) parsePollStruct(reader) else null
                val resultsOnly = parsePollResultsStruct(reader, pollOnly)
                val mergedPoll = if (pollOnly != null) {
                    mergePollAndResults(pollOnly, resultsOnly)
                } else {
                    null
                }
                RealtimeTelegramEvent.MessagePollUpdated(
                    pollId = pollId,
                    poll = mergedPoll,
                    results = resultsOnly.copy(id = pollId),
                )
            }

            TlIds.UPDATE_MESSAGE_ID -> {
                reader.readInt() // id
                reader.readLong() // random_id
                null
            }

            else -> {
                // Unknown update constructor — abort remaining bytes safely in this container
                throw IllegalStateException("Skipping unknown update")
            }
        }
    }

    // --- Internal Struct Parsers ---

    private data class RawDialog(
        val peer: TelegramPeerRef,
        val topMessageId: Int,
        val readInboxMaxId: Int,
        val readOutboxMaxId: Int,
        val unreadCount: Int,
        val pinned: Boolean,
        val unreadMark: Boolean,
        val muteUntil: Int,
        val folderId: Int,
    )

    private fun parseRawDialog(reader: TlReader): RawDialog? {
        return when (reader.readInt()) {
            TlIds.DIALOG -> {
                val flags = reader.readInt()
                val pinned = (flags and (1 shl 2)) != 0
                val unreadMark = (flags and (1 shl 3)) != 0
                val peer = parsePeer(reader)
                val topMessage = reader.readInt()
                val readInbox = reader.readInt()
                val readOutbox = reader.readInt()
                val unreadCount = reader.readInt()
                reader.readInt() // unread_mentions_count
                reader.readInt() // unread_reactions_count
                val muteUntil = parsePeerNotifySettingsMuteUntil(reader)
                if ((flags and (1 shl 0)) != 0) reader.readInt() // pts
                if ((flags and (1 shl 1)) != 0) skipDraftMessage(reader)
                val folderId = if ((flags and (1 shl 4)) != 0) reader.readInt() else 0
                if ((flags and (1 shl 5)) != 0) reader.readInt() // ttl_period
                RawDialog(
                    peer = peer,
                    topMessageId = topMessage,
                    readInboxMaxId = readInbox,
                    readOutboxMaxId = readOutbox,
                    unreadCount = unreadCount,
                    pinned = pinned,
                    unreadMark = unreadMark,
                    muteUntil = muteUntil,
                    folderId = folderId,
                )
            }

            TlIds.DIALOG_FOLDER -> {
                val flags = reader.readInt()
                skipFolder(reader)
                parsePeer(reader)
                reader.readInt() // top_message
                reader.readInt() // unread_muted_peers_count
                reader.readInt() // unread_unmuted_peers_count
                reader.readInt() // unread_muted_messages_count
                reader.readInt() // unread_unmuted_messages_count
                if (flags >= 0) null else null
            }

            else -> null
        }
    }

    private fun parseRawMessage(reader: TlReader): ChatMessage? {
        return when (reader.readInt()) {
            TlIds.MESSAGE_EMPTY -> {
                val flags = reader.readInt()
                reader.readInt() // id
                if ((flags and (1 shl 0)) != 0) parsePeer(reader)
                null
            }

            TlIds.MESSAGE_L181, TlIds.MESSAGE_L170 -> {
                val flags = reader.readInt()
                val flags2 = reader.readInt()
                val isOut = (flags and (1 shl 1)) != 0
                val isPinned = (flags and (1 shl 24)) != 0
                val id = reader.readInt()
                val fromPeer = if ((flags and (1 shl 8)) != 0) parsePeer(reader) else null
                if ((flags and (1 shl 29)) != 0) reader.readInt() // from_boosts_applied
                val peer = parsePeer(reader)
                if ((flags and (1 shl 28)) != 0) parsePeer(reader) // saved_peer_id
                val fwdInfo = if ((flags and (1 shl 2)) != 0) parseMessageFwdHeader(reader) else null
                if ((flags and (1 shl 11)) != 0) reader.readLong() // via_bot_id
                if ((flags2 and (1 shl 0)) != 0) reader.readLong() // via_business_bot_id
                val replyToId = if ((flags and (1 shl 3)) != 0) parseMessageReplyHeader(reader) else null
                val date = reader.readInt()
                val text = reader.readString()
                val media = if ((flags and (1 shl 9)) != 0) parseMessageMedia(reader) else null
                if ((flags and (1 shl 6)) != 0) skipReplyMarkup(reader)
                val entities = if ((flags and (1 shl 7)) != 0) {
                    readVector(reader) { parseMessageEntity(it) }.filterNotNull()
                } else {
                    emptyList()
                }
                val (viewsCount, forwardsCount) = if ((flags and (1 shl 10)) != 0) {
                    reader.readInt() to reader.readInt()
                } else {
                    null to null
                }
                val (repliesCount, repliesChannelId) = if ((flags and (1 shl 23)) != 0) {
                    parseMessageRepliesInfo(reader)
                } else {
                    null to null
                }
                val editDate = if ((flags and (1 shl 15)) != 0) reader.readInt() else 0
                val postAuthor = if ((flags and (1 shl 16)) != 0) reader.readString() else null
                val groupedId = if ((flags and (1 shl 17)) != 0) reader.readLong() else null
                val reactions = if ((flags and (1 shl 20)) != 0) parseMessageReactions(reader) else emptyList()
                if ((flags and (1 shl 22)) != 0) {
                    readVector(reader) { skipRestrictionReason(it) }
                }
                if ((flags and (1 shl 25)) != 0) reader.readInt() // ttl_period
                if ((flags and (1 shl 30)) != 0) reader.readInt() // quick_reply_shortcut_id
                if ((flags2 and (1 shl 2)) != 0) reader.readLong() // effect
                if ((flags2 and (1 shl 3)) != 0) skipFactCheck(reader)

                ChatMessage(
                    id = id,
                    peerKey = peer.key,
                    senderId = fromPeer?.id ?: if (!isOut && peer.kind == PeerKind.USER) peer.id else null,
                    isOutgoing = isOut,
                    date = date,
                    text = text,
                    entities = entities,
                    media = media,
                    replyToMsgId = replyToId,
                    forwardInfo = fwdInfo,
                    groupedId = groupedId,
                    isEdited = editDate > 0 && (flags and (1 shl 21)) == 0,
                    isPinned = isPinned,
                    reactions = reactions,
                    viewsCount = viewsCount,
                    forwardsCount = forwardsCount,
                    repliesCount = repliesCount,
                    repliesChannelId = repliesChannelId,
                    postAuthor = postAuthor,
                )
            }

            TlIds.MESSAGE_SERVICE -> {
                val flags = reader.readInt()
                val isOut = (flags and (1 shl 1)) != 0
                val id = reader.readInt()
                val fromPeer = if ((flags and (1 shl 8)) != 0) parsePeer(reader) else null
                val peer = parsePeer(reader)
                if ((flags and (1 shl 3)) != 0) parseMessageReplyHeader(reader)
                val date = reader.readInt()
                val actionLabel = skipMessageAction(reader)
                if ((flags and (1 shl 25)) != 0) reader.readInt() // ttl_period
                ChatMessage(
                    id = id,
                    peerKey = peer.key,
                    senderId = fromPeer?.id,
                    isOutgoing = isOut,
                    date = date,
                    text = actionLabel,
                    isService = true,
                )
            }

            else -> null
        }
    }

    private fun parseCachedUser(reader: TlReader): CachedUser? {
        return when (reader.readInt()) {
            TlIds.USER_EMPTY -> {
                val id = reader.readLong()
                CachedUser(id = id, accessHash = 0L, firstName = "Deleted Account", lastName = null, username = null, phone = null)
            }

            TlIds.USER_L181, TlIds.USER_ALT -> {
                val flags = reader.readInt()
                val flags2 = reader.readInt()
                val isSelf = (flags and (1 shl 10)) != 0
                val isContact = (flags and (1 shl 11)) != 0 || (flags and (1 shl 12)) != 0
                val isBot = (flags and (1 shl 14)) != 0
                val isVerified = (flags and (1 shl 17)) != 0
                val id = reader.readLong()
                val accessHash = if ((flags and (1 shl 0)) != 0) reader.readLong() else 0L
                val firstName = if ((flags and (1 shl 1)) != 0) reader.readString() else ""
                val lastName = if ((flags and (1 shl 2)) != 0) reader.readString() else null
                val username = if ((flags and (1 shl 3)) != 0) reader.readString() else null
                val phone = if ((flags and (1 shl 4)) != 0) reader.readString() else null
                val photoId = if ((flags and (1 shl 5)) != 0) parseUserProfilePhotoId(reader) else null
                val presence = if ((flags and (1 shl 6)) != 0) parseUserStatus(reader) else UserPresence.Unknown
                if ((flags and (1 shl 14)) != 0) reader.readInt() // bot_info_version
                if ((flags and (1 shl 18)) != 0) readVector(reader) { skipRestrictionReason(it) }
                if ((flags and (1 shl 19)) != 0) reader.readString() // bot_inline_placeholder
                if ((flags and (1 shl 22)) != 0) reader.readString() // lang_code
                if ((flags and (1 shl 30)) != 0) skipEmojiStatus(reader)
                if ((flags2 and (1 shl 0)) != 0) readVector(reader) { skipUsername(it) }
                if ((flags2 and (1 shl 5)) != 0) reader.readInt() // stories_max_id
                if ((flags2 and (1 shl 8)) != 0) skipPeerColor(reader)
                if ((flags2 and (1 shl 9)) != 0) skipPeerColor(reader)
                if ((flags2 and (1 shl 12)) != 0) reader.readInt() // bot_active_users

                CachedUser(
                    id = id,
                    accessHash = accessHash,
                    firstName = firstName,
                    lastName = lastName,
                    username = username,
                    phone = phone,
                    isSelf = isSelf,
                    isContact = isContact,
                    isBot = isBot,
                    isVerified = isVerified,
                    photoId = photoId,
                    presence = presence,
                )
            }

            else -> null
        }
    }

    private fun parseCachedChat(reader: TlReader): CachedChat? {
        return when (reader.readInt()) {
            TlIds.CHAT_EMPTY -> {
                val id = reader.readLong()
                CachedChat(id = id, title = "Group")
            }

            TlIds.CHAT -> {
                val flags = reader.readInt()
                val isCreator = (flags and (1 shl 0)) != 0
                val left = (flags and (1 shl 1)) != 0
                val id = reader.readLong()
                val title = reader.readString()
                val photoId = parseChatPhotoId(reader)
                val participants = reader.readInt()
                reader.readInt() // date
                reader.readInt() // version
                if ((flags and (1 shl 6)) != 0) skipInputChannel(reader)
                val adminRights = if ((flags and (1 shl 14)) != 0) parseAdminRights(reader) else null
                val defaultBanned = if ((flags and (1 shl 18)) != 0) parseBannedRights(reader) else null
                CachedChat(
                    id = id,
                    title = title,
                    isChannel = false,
                    isSupergroup = false,
                    participantsCount = participants,
                    photoId = photoId,
                    isCreator = isCreator,
                    left = left,
                    adminRights = adminRights,
                    defaultBannedRights = defaultBanned,
                )
            }

            TlIds.CHAT_FORBIDDEN -> {
                val id = reader.readLong()
                val title = reader.readString()
                CachedChat(id = id, title = title)
            }

            TlIds.CHANNEL, TlIds.CHANNEL_L181, TlIds.CHANNEL_ALT -> {
                val flags = reader.readInt()
                val flags2 = reader.readInt()
                val isCreator = (flags and (1 shl 0)) != 0
                val left = (flags and (1 shl 2)) != 0
                val isBroadcast = (flags and (1 shl 5)) != 0
                val isVerified = (flags and (1 shl 7)) != 0
                val isMegagroup = (flags and (1 shl 8)) != 0
                val slowmodeEnabled = (flags and (1 shl 22)) != 0
                val id = reader.readLong()
                val accessHash = if ((flags and (1 shl 13)) != 0) reader.readLong() else 0L
                val title = reader.readString()
                val username = if ((flags and (1 shl 6)) != 0) reader.readString() else null
                val photoId = parseChatPhotoId(reader)
                reader.readInt() // date
                if ((flags and (1 shl 9)) != 0) readVector(reader) { skipRestrictionReason(it) }
                val adminRights = if ((flags and (1 shl 14)) != 0) parseAdminRights(reader) else null
                val bannedRights = if ((flags and (1 shl 15)) != 0) parseBannedRights(reader) else null
                val defaultBanned = if ((flags and (1 shl 18)) != 0) parseBannedRights(reader) else null
                val participants = if ((flags and (1 shl 17)) != 0) reader.readInt() else null
                if ((flags2 and (1 shl 0)) != 0) readVector(reader) { skipUsername(it) }
                if ((flags2 and (1 shl 4)) != 0) reader.readInt() // stories_max_id
                if ((flags2 and (1 shl 7)) != 0) skipPeerColor(reader)
                if ((flags2 and (1 shl 8)) != 0) skipPeerColor(reader)
                if ((flags2 and (1 shl 9)) != 0) skipEmojiStatus(reader)
                if ((flags2 and (1 shl 10)) != 0) reader.readInt() // level
                if ((flags2 and (1 shl 11)) != 0) reader.readInt() // subscription_until_date

                CachedChat(
                    id = id,
                    accessHash = accessHash,
                    title = title,
                    isChannel = true,
                    isSupergroup = isMegagroup || !isBroadcast,
                    isVerified = isVerified,
                    participantsCount = participants,
                    username = username,
                    photoId = photoId,
                    isCreator = isCreator,
                    left = left,
                    adminRights = adminRights,
                    bannedRights = bannedRights,
                    defaultBannedRights = defaultBanned,
                    slowmodeEnabled = slowmodeEnabled,
                )
            }

            TlIds.CHANNEL_FORBIDDEN -> {
                val flags = reader.readInt()
                val isBroadcast = (flags and (1 shl 5)) != 0
                val isMegagroup = (flags and (1 shl 8)) != 0
                val id = reader.readLong()
                val accessHash = reader.readLong()
                val title = reader.readString()
                if ((flags and (1 shl 16)) != 0) reader.readInt() // until_date
                CachedChat(
                    id = id,
                    accessHash = accessHash,
                    title = title,
                    isChannel = true,
                    isSupergroup = isMegagroup || !isBroadcast,
                )
            }

            else -> null
        }
    }

    private fun parseUserProfilePhotoId(reader: TlReader): Long? {
        return when (reader.readInt()) {
            TlIds.USER_PROFILE_PHOTO_EMPTY -> null
            TlIds.USER_PROFILE_PHOTO -> {
                val flags = reader.readInt()
                val photoId = reader.readLong()
                if ((flags and (1 shl 1)) != 0) reader.readBytes() // stripped_thumb
                reader.readInt() // dc_id
                photoId
            }

            else -> null
        }
    }

    private fun parseChatPhotoId(reader: TlReader): Long? {
        return when (reader.readInt()) {
            TlIds.CHAT_PHOTO_EMPTY -> null
            TlIds.CHAT_PHOTO -> {
                val flags = reader.readInt()
                val photoId = reader.readLong()
                if ((flags and (1 shl 1)) != 0) reader.readBytes() // stripped_thumb
                reader.readInt() // dc_id
                photoId
            }

            else -> null
        }
    }

    private fun parseUserStatus(reader: TlReader): UserPresence {
        return when (reader.readInt()) {
            TlIds.USER_STATUS_ONLINE -> UserPresence.Online(reader.readInt())
            TlIds.USER_STATUS_OFFLINE -> UserPresence.Offline(reader.readInt())
            TlIds.USER_STATUS_RECENTLY -> {
                reader.readInt() // flags
                UserPresence.Recently
            }

            TlIds.USER_STATUS_RECENTLY_OLD -> UserPresence.Recently
            TlIds.USER_STATUS_LAST_WEEK -> {
                reader.readInt() // flags
                UserPresence.LastWeek
            }

            TlIds.USER_STATUS_LAST_WEEK_OLD -> UserPresence.LastWeek
            TlIds.USER_STATUS_LAST_MONTH -> {
                reader.readInt() // flags
                UserPresence.LastMonth
            }

            TlIds.USER_STATUS_LAST_MONTH_OLD -> UserPresence.LastMonth
            else -> UserPresence.Unknown
        }
    }

    private fun parsePeerNotifySettingsMuteUntil(reader: TlReader): Int {
        reader.readInt() // peerNotifySettings ctor
        val flags = reader.readInt()
        if ((flags and (1 shl 0)) != 0) reader.readBool() // show_previews
        if ((flags and (1 shl 1)) != 0) reader.readBool() // silent
        val muteUntil = if ((flags and (1 shl 2)) != 0) reader.readInt() else 0
        if ((flags and (1 shl 3)) != 0) skipNotificationSound(reader) // ios_sound
        if ((flags and (1 shl 4)) != 0) skipNotificationSound(reader) // android_sound
        if ((flags and (1 shl 5)) != 0) skipNotificationSound(reader) // other_sound
        if ((flags and (1 shl 6)) != 0) reader.readBool() // stories_muted
        if ((flags and (1 shl 7)) != 0) reader.readBool() // stories_hide_sender
        if ((flags and (1 shl 8)) != 0) skipNotificationSound(reader) // stories_ios
        if ((flags and (1 shl 9)) != 0) skipNotificationSound(reader) // stories_android
        if ((flags and (1 shl 10)) != 0) skipNotificationSound(reader) // stories_other
        return muteUntil
    }

    private fun parseMessageEntity(reader: TlReader): MessageEntitySpan? {
        val ctor = reader.readInt()
        val offset = reader.readInt()
        val length = reader.readInt()
        return when (ctor) {
            TlIds.ENTITY_BOLD -> MessageEntitySpan(MessageEntityType.BOLD, offset, length)
            TlIds.ENTITY_ITALIC -> MessageEntitySpan(MessageEntityType.ITALIC, offset, length)
            TlIds.ENTITY_CODE -> MessageEntitySpan(MessageEntityType.CODE, offset, length)
            TlIds.ENTITY_PRE -> {
                reader.readString() // language
                MessageEntitySpan(MessageEntityType.PRE, offset, length)
            }

            TlIds.ENTITY_URL -> MessageEntitySpan(MessageEntityType.URL, offset, length)
            TlIds.ENTITY_TEXT_URL -> {
                val url = reader.readString()
                MessageEntitySpan(MessageEntityType.TEXT_URL, offset, length, url)
            }

            TlIds.ENTITY_MENTION -> MessageEntitySpan(MessageEntityType.MENTION, offset, length)
            TlIds.ENTITY_MENTION_NAME -> {
                reader.readLong() // user_id
                MessageEntitySpan(MessageEntityType.MENTION, offset, length)
            }

            TlIds.ENTITY_HASHTAG, TlIds.ENTITY_BOT_COMMAND ->
                MessageEntitySpan(MessageEntityType.HASHTAG, offset, length)

            TlIds.ENTITY_UNDERLINE -> MessageEntitySpan(MessageEntityType.UNDERLINE, offset, length)
            TlIds.ENTITY_STRIKE -> MessageEntitySpan(MessageEntityType.STRIKE, offset, length)
            TlIds.ENTITY_CUSTOM_EMOJI -> {
                reader.readLong() // document_id
                null
            }

            else -> null
        }
    }

    private fun parseMessageFwdHeader(reader: TlReader): ForwardInfo {
        reader.readInt() // messageFwdHeader ctor
        val flags = reader.readInt()
        val fromPeer = if ((flags and (1 shl 0)) != 0) parsePeer(reader) else null
        val fromName = if ((flags and (1 shl 5)) != 0) reader.readString() else null
        val date = reader.readInt()
        if ((flags and (1 shl 2)) != 0) reader.readInt() // channel_post
        if ((flags and (1 shl 3)) != 0) reader.readString() // post_author
        if ((flags and (1 shl 4)) != 0) parsePeer(reader) // saved_from_peer
        if ((flags and (1 shl 4)) != 0) reader.readInt() // saved_from_msg_id
        if ((flags and (1 shl 8)) != 0) parsePeer(reader) // saved_from_id
        if ((flags and (1 shl 9)) != 0) reader.readString() // saved_from_name
        if ((flags and (1 shl 10)) != 0) reader.readInt() // saved_date
        if ((flags and (1 shl 6)) != 0) reader.readString() // psa_type
        return ForwardInfo(
            fromName = fromName ?: fromPeer?.let { "Telegram User #${it.id}" } ?: "Forwarded",
            date = date,
        )
    }

    private fun parseMessageReplyHeader(reader: TlReader): Int? {
        return when (reader.readInt()) {
            0xafbc09db.toInt() -> { // messageReplyHeader
                val flags = reader.readInt()
                val replyToMsgId = if ((flags and (1 shl 4)) != 0) reader.readInt() else null
                if ((flags and (1 shl 0)) != 0) parsePeer(reader) // reply_to_peer_id
                if ((flags and (1 shl 5)) != 0) parseMessageFwdHeader(reader) // reply_from
                if ((flags and (1 shl 8)) != 0) parseMessageMedia(reader) // reply_media
                if ((flags and (1 shl 1)) != 0) reader.readInt() // reply_to_top_id
                if ((flags and (1 shl 6)) != 0) reader.readString() // quote_text
                if ((flags and (1 shl 7)) != 0) readVector(reader) { parseMessageEntity(it) }
                if ((flags and (1 shl 10)) != 0) reader.readInt() // quote_offset
                replyToMsgId
            }

            0x0e5af939 -> { // messageReplyStoryHeader
                parsePeer(reader)
                reader.readInt() // story_id
                null
            }

            else -> null
        }
    }

    private fun parseMessageMedia(reader: TlReader): MediaPlaceholder? {
        return when (reader.readInt()) {
            0x3ded6320 -> null // messageMediaEmpty
            0x695150d7 -> { // messageMediaPhoto
                val flags = reader.readInt()
                val parsed = if ((flags and (1 shl 0)) != 0) parsePhotoDetails(reader) else null
                if ((flags and (1 shl 2)) != 0) reader.readInt() // ttl_seconds
                MediaPlaceholder(
                    kind = MediaKind.PHOTO,
                    width = parsed?.width,
                    height = parsed?.height,
                    fileSizeBytes = parsed?.sizeBytes,
                    photoRef = parsed?.ref,
                )
            }

            0x4cf4d72d -> { // messageMediaDocument
                val flags = reader.readInt()
                val docPlaceholder = if ((flags and (1 shl 0)) != 0) parseDocumentPlaceholder(reader) else null
                if ((flags and (1 shl 5)) != 0) readVector(reader) { parseDocumentPlaceholder(it) }
                if ((flags and (1 shl 2)) != 0) reader.readInt() // ttl_seconds
                docPlaceholder ?: MediaPlaceholder(kind = MediaKind.FILE)
            }

            0x56e0d474 -> { // messageMediaGeo
                val geo = parseGeoPoint(reader)
                MediaPlaceholder(kind = MediaKind.LOCATION, location = geo)
            }

            0x2ec0533f -> { // messageMediaVenue
                val geo = parseGeoPoint(reader)
                val title = reader.readString()
                val address = reader.readString()
                reader.readString() // provider
                reader.readString() // venue_id
                reader.readString() // venue_type
                MediaPlaceholder(
                    kind = MediaKind.LOCATION,
                    title = title.ifBlank { address.ifBlank { null } },
                    location = geo?.copy(
                        title = title.ifBlank { null },
                        address = address.ifBlank { null },
                    ),
                )
            }

            0x70322949 -> { // messageMediaContact
                val phone = reader.readString()
                val first = reader.readString()
                val last = reader.readString()
                reader.readString() // vcard
                val userId = reader.readLong()
                val contact = ContactCardInfo(
                    phoneNumber = phone,
                    firstName = first,
                    lastName = last,
                    userId = userId,
                )
                MediaPlaceholder(
                    kind = MediaKind.CONTACT,
                    title = contact.fullName,
                    contact = contact,
                )
            }

            TlIds.MESSAGE_MEDIA_POLL -> { // messageMediaPoll
                val pollOnly = parsePollStruct(reader)
                val resultsOnly = parsePollResultsStruct(reader, pollOnly)
                val fullPoll = mergePollAndResults(pollOnly, resultsOnly)
                MediaPlaceholder(
                    kind = MediaKind.POLL,
                    title = fullPoll.question,
                    poll = fullPoll,
                )
            }

            0xddf10c3b.toInt() -> { // messageMediaWebPage
                reader.readInt() // flags
                val webPage = parseWebPage(reader)
                webPage?.let {
                    MediaPlaceholder(
                        kind = MediaKind.WEBPAGE,
                        title = it.title,
                        photoRef = it.photoRef,
                        webPage = it,
                    )
                }
            }

            else -> MediaPlaceholder(kind = MediaKind.FILE)
        }
    }

    private data class ParsedPhotoDetails(
        val ref: TelegramPhotoRef?,
        val width: Int?,
        val height: Int?,
        val sizeBytes: Long?,
    )

    private data class ParsedPhotoSizeInfo(
        val type: String,
        val width: Int = 0,
        val height: Int = 0,
        val sizeBytes: Long = 0L,
        val strippedJpeg: ByteArray? = null,
    )

    private fun parsePhotoDetails(reader: TlReader): ParsedPhotoDetails? {
        return when (reader.readInt()) {
            0x2331b22d -> {
                reader.readLong() // photoEmpty
                null
            }

            0xfb197a65.toInt() -> { // photo
                val flags = reader.readInt()
                val id = reader.readLong()
                val accessHash = reader.readLong()
                val fileRef = reader.readBytes()
                reader.readInt() // date
                val sizes = readVector(reader) { parsePhotoSizeInfo(it) }.filterNotNull()
                if ((flags and (1 shl 1)) != 0) readVector(reader) { skipVideoSize(it) }
                val dcId = reader.readInt()

                val stripped = sizes.firstOrNull { it.strippedJpeg != null }?.strippedJpeg
                val best = sizes
                    .filter { it.type != "i" && (it.width > 0 || it.height > 0) }
                    .maxByOrNull { it.width * it.height }
                    ?: sizes.lastOrNull { it.type != "i" }

                ParsedPhotoDetails(
                    ref = TelegramPhotoRef(
                        id = id,
                        accessHash = accessHash,
                        fileReference = fileRef,
                        dcId = dcId,
                        largestThumbType = best?.type ?: "x",
                        strippedThumbJpeg = stripped,
                    ),
                    width = best?.width?.takeIf { it > 0 },
                    height = best?.height?.takeIf { it > 0 },
                    sizeBytes = best?.sizeBytes?.takeIf { it > 0L },
                )
            }

            else -> null
        }
    }

    private fun parsePhotoSizeInfo(reader: TlReader): ParsedPhotoSizeInfo? {
        return when (reader.readInt()) {
            0x0e17e23c -> { // photoSizeEmpty
                reader.readString()
                null
            }

            0x75c78e60 -> { // photoSize
                val type = reader.readString()
                val w = reader.readInt()
                val h = reader.readInt()
                val size = reader.readInt().toLong()
                ParsedPhotoSizeInfo(type = type, width = w, height = h, sizeBytes = size)
            }

            0x021e1ad6 -> { // photoCachedSize
                val type = reader.readString()
                val bytes = reader.readBytes()
                ParsedPhotoSizeInfo(type = type, sizeBytes = bytes.size.toLong())
            }

            0xe0b0bc2e.toInt() -> { // photoStrippedSize
                val type = reader.readString()
                val stripped = reader.readBytes()
                ParsedPhotoSizeInfo(
                    type = type,
                    strippedJpeg = StrippedThumbDecoder.inflate(stripped),
                )
            }

            0xfa3efb95.toInt() -> { // photoSizeProgressive
                val type = reader.readString()
                val w = reader.readInt()
                val h = reader.readInt()
                val sizes = readIntVector(reader)
                ParsedPhotoSizeInfo(
                    type = type,
                    width = w,
                    height = h,
                    sizeBytes = sizes.lastOrNull()?.toLong() ?: 0L,
                )
            }

            0xd8214d41.toInt() -> { // photoPathSize
                val type = reader.readString()
                reader.readBytes()
                ParsedPhotoSizeInfo(type = type)
            }

            else -> null
        }
    }

    private fun parseDocumentPlaceholder(reader: TlReader): MediaPlaceholder {
        val ctor = reader.readInt()
        if (ctor == 0x36f8c871) { // documentEmpty
            reader.readLong()
            return MediaPlaceholder(kind = MediaKind.FILE)
        }
        val flags = reader.readInt()
        val id = reader.readLong()
        val accessHash = reader.readLong()
        val fileRef = reader.readBytes()
        reader.readInt() // date
        val mime = reader.readString()
        val size = reader.readLong()
        val thumbs = if ((flags and (1 shl 0)) != 0) {
            readVector(reader) { parsePhotoSizeInfo(it) }.filterNotNull()
        } else {
            emptyList()
        }
        if ((flags and (1 shl 1)) != 0) readVector(reader) { skipVideoSize(it) }
        val dcId = reader.readInt()

        var fileName: String? = null
        var duration: Int? = null
        var stickerEmoji: String? = null
        var width: Int? = null
        var height: Int? = null
        var isRoundVideo = false
        var isGif = false
        var isVoice = false
        var isSticker = false
        var isAudio = false
        var isVideo = false
        var waveformBars: List<Float> = emptyList()
        var stickerSetRef: InputStickerSetRef? = null

        readVector(reader) { r ->
            when (r.readInt()) {
                0x15590068 -> fileName = r.readString() // documentAttributeFilename
                0x6319d612 -> { // documentAttributeSticker
                    r.readInt() // flags
                    stickerEmoji = r.readString()
                    stickerSetRef = parseInputStickerSetRef(r)
                    isSticker = true
                }

                0x0ef02ce6, 0xd38ff1c2.toInt() -> { // documentAttributeVideo
                    val vFlags = r.readInt()
                    duration = r.readDouble().toInt()
                    width = r.readInt()
                    height = r.readInt()
                    if ((vFlags and (1 shl 2)) != 0) r.readInt() // preload_prefix_size
                    if ((vFlags and (1 shl 4)) != 0) r.readDouble() // video_start_ts
                    if ((vFlags and (1 shl 5)) != 0) r.readString() // video_codec
                    if ((vFlags and (1 shl 0)) != 0) isRoundVideo = true
                    isVideo = true
                }

                0x9852f9c6.toInt() -> { // documentAttributeAudio
                    val aFlags = r.readInt()
                    val voiceFlag = (aFlags and (1 shl 10)) != 0
                    duration = r.readInt()
                    val audioTitle = if ((aFlags and (1 shl 0)) != 0) r.readString() else null
                    val performer = if ((aFlags and (1 shl 1)) != 0) r.readString() else null
                    val waveformBytes = if ((aFlags and (1 shl 2)) != 0) r.readBytes() else null
                    if (voiceFlag) {
                        isVoice = true
                        if (waveformBytes != null) {
                            waveformBars = unpackTelegramWaveform(waveformBytes)
                        }
                    } else {
                        isAudio = true
                        if (fileName.isNullOrBlank()) {
                            fileName = listOfNotNull(performer?.takeIf { it.isNotBlank() }, audioTitle?.takeIf { it.isNotBlank() })
                                .joinToString(" - ")
                                .ifBlank { null }
                        }
                    }
                }

                0x6c37c15c -> { // documentAttributeImageSize
                    width = r.readInt()
                    height = r.readInt()
                }

                0x11b58939 -> isGif = true // documentAttributeAnimated
                0x9801d2f7.toInt() -> Unit // documentAttributeHasStickers
                else -> Unit
            }
        }

        val isAnimatedTgs = mime.equals("application/x-tgsticker", ignoreCase = true)
        val isVideoSticker = isSticker && mime.equals("video/webm", ignoreCase = true)
        if (!isSticker && (isAnimatedTgs || (mime.contains("webp", ignoreCase = true) && stickerEmoji != null))) {
            isSticker = true
        }

        val kind = when {
            isSticker -> MediaKind.STICKER
            isRoundVideo -> MediaKind.VIDEO_NOTE
            isGif && !isSticker -> MediaKind.GIF
            isVoice -> MediaKind.VOICE
            isVideo -> MediaKind.VIDEO
            isAudio || mime.startsWith("audio/", ignoreCase = true) -> MediaKind.AUDIO
            else -> MediaKind.FILE
        }

        val strippedThumb = thumbs.firstOrNull { it.strippedJpeg != null }?.strippedJpeg
        val bestThumbType = thumbs.firstOrNull { it.type != "i" }?.type

        return MediaPlaceholder(
            kind = kind,
            title = fileName,
            mimeType = mime,
            durationSeconds = duration,
            fileSizeBytes = size,
            width = width?.takeIf { it > 0 },
            height = height?.takeIf { it > 0 },
            stickerEmoji = stickerEmoji,
            isAnimatedSticker = isAnimatedTgs,
            isVideoSticker = isVideoSticker,
            isRoundVideo = isRoundVideo,
            isGif = isGif,
            isVoice = isVoice,
            waveformBars = waveformBars,
            documentRef = TelegramDocumentRef(
                id = id,
                accessHash = accessHash,
                fileReference = fileRef,
                dcId = dcId,
                thumbType = bestThumbType,
                strippedThumbJpeg = strippedThumb,
            ),
            stickerSetRef = stickerSetRef,
        )
    }

    private fun parseMessageReactions(reader: TlReader): List<ReactionCountItem> {
        reader.readInt() // messageReactions ctor
        val flags = reader.readInt()
        val items = readVector(reader) { r ->
            r.readInt() // reactionCount ctor
            val rFlags = r.readInt()
            val chosen = (rFlags and (1 shl 0)) != 0
            if (chosen) r.readInt() // chosen_order
            val emoji = when (r.readInt()) {
                TlIds.REACTION_EMOJI -> r.readString()
                TlIds.REACTION_CUSTOM_EMOJI -> {
                    r.readLong()
                    "✨"
                }

                else -> null
            }
            val count = r.readInt()
            emoji?.let { ReactionCountItem(it, count, chosen) }
        }.filterNotNull()
        if ((flags and (1 shl 1)) != 0) {
            readVector(reader) { r ->
                r.readInt() // messagePeerReaction ctor
                val pFlags = r.readInt()
                parsePeer(r)
                r.readInt() // date
                when (r.readInt()) {
                    TlIds.REACTION_EMOJI -> r.readString()
                    TlIds.REACTION_CUSTOM_EMOJI -> r.readLong()
                    else -> Unit
                }
                if (pFlags < 0) Unit
            }
        }
        return items
    }

    // --- Minimal skip helpers for non-text nested TL structs ---

    private fun readTextWithEntities(reader: TlReader): String {
        val ctor = reader.readInt()
        if (ctor != TlIds.TEXT_WITH_ENTITIES) return ""
        val text = reader.readString()
        readVector(reader) { parseMessageEntity(it) }
        return text
    }

    private fun skipDraftMessage(reader: TlReader) {
        when (reader.readInt()) {
            0x1b0c841a -> {
                val flags = reader.readInt()
                if ((flags and (1 shl 0)) != 0) reader.readInt()
            }

            0x3fccf7ef -> {
                val flags = reader.readInt()
                if ((flags and (1 shl 4)) != 0) parseMessageReplyHeader(reader)
                reader.readString()
                if ((flags and (1 shl 3)) != 0) readVector(reader) { parseMessageEntity(it) }
                reader.readInt()
                if ((flags and (1 shl 5)) != 0) parseMessageMedia(reader)
                if ((flags and (1 shl 7)) != 0) reader.readLong()
            }
        }
    }

    private fun skipFolder(reader: TlReader) {
        reader.readInt() // folder ctor
        val flags = reader.readInt()
        reader.readInt() // id
        reader.readString() // title
        if ((flags and (1 shl 3)) != 0) parseChatPhotoId(reader)
    }

    private fun skipNotificationSound(reader: TlReader) {
        when (reader.readInt()) {
            0x97e8bebe.toInt(), 0x6f0c34df -> Unit
            0x830b9ae4.toInt() -> {
                reader.readString()
                reader.readString()
            }

            0xff6c8049.toInt() -> reader.readLong()
        }
    }

    private fun skipRestrictionReason(reader: TlReader) {
        reader.readInt() // ctor
        reader.readString()
        reader.readString()
        reader.readString()
    }

    private fun skipEmojiStatus(reader: TlReader) {
        when (reader.readInt()) {
            0x2de11aae -> Unit
            0x929b619d.toInt() -> reader.readLong()
            0xfa30a8c7.toInt() -> {
                reader.readLong()
                reader.readInt()
            }
        }
    }

    private fun skipUsername(reader: TlReader) {
        reader.readInt() // ctor
        reader.readInt() // flags
        reader.readString()
    }

    private fun skipPeerColor(reader: TlReader) {
        reader.readInt() // ctor
        val flags = reader.readInt()
        if ((flags and (1 shl 0)) != 0) reader.readInt()
        if ((flags and (1 shl 1)) != 0) reader.readLong()
    }

    private fun skipInputChannel(reader: TlReader) {
        when (reader.readInt()) {
            TlIds.INPUT_CHANNEL -> {
                reader.readLong()
                reader.readLong()
            }

            else -> Unit
        }
    }

    private fun skipBannedRights(reader: TlReader) {
        reader.readInt() // ctor
        reader.readInt() // flags
        reader.readInt() // until_date
    }

    private fun skipSendMessageAction(reader: TlReader) {
        when (reader.readInt()) {
            0x0c0b818c, 0x0502f227, 0xd52f73f7.toInt(), 0xaa0cd9e4.toInt(), 0xf351d7ab.toInt() -> reader.readInt()
            0x25972bcb -> {
                reader.readString()
                reader.readInt()
                reader.readInt()
            }

            else -> Unit
        }
    }

    private fun skipPhoto(reader: TlReader) {
        when (reader.readInt()) {
            0x2331b22d -> reader.readLong()
            0xfb197a65.toInt() -> {
                val flags = reader.readInt()
                reader.readLong() // id
                reader.readLong() // access_hash
                reader.readBytes() // file_reference
                reader.readInt() // date
                readVector(reader) { skipPhotoSize(it) }
                if ((flags and (1 shl 1)) != 0) readVector(reader) { skipVideoSize(it) }
                reader.readInt() // dc_id
            }
        }
    }

    private fun skipPhotoSize(reader: TlReader) {
        when (reader.readInt()) {
            0x0e17e23c -> reader.readString()
            0x75c78e60 -> {
                reader.readString()
                reader.readInt()
                reader.readInt()
                reader.readInt()
            }

            0x021e1ad6, 0xe0b0bc2e.toInt() -> {
                reader.readString()
                reader.readBytes()
            }

            0xfa3efb95.toInt() -> {
                reader.readString()
                reader.readInt()
                reader.readInt()
                readIntVector(reader)
            }

            0xd8214d41.toInt() -> {
                reader.readString()
                reader.readBytes()
            }
        }
    }

    private fun skipVideoSize(reader: TlReader) {
        when (reader.readInt()) {
            0xde33b094.toInt() -> {
                val flags = reader.readInt()
                reader.readString()
                reader.readInt()
                reader.readInt()
                reader.readInt()
                if ((flags and (1 shl 0)) != 0) reader.readDouble()
            }

            0xf85c4130.toInt() -> {
                reader.readInt()
                readIntVector(reader)
            }
        }
    }

    private fun parseInputStickerSetRef(reader: TlReader): InputStickerSetRef? {
        return when (reader.readInt()) {
            0x9de7a269.toInt() -> { // inputStickerSetID
                val id = reader.readLong()
                val accessHash = reader.readLong()
                InputStickerSetRef(id = id, accessHash = accessHash)
            }

            0x861cc8a0.toInt() -> { // inputStickerSetShortName
                val shortName = reader.readString()
                InputStickerSetRef(shortName = shortName)
            }

            else -> null
        }
    }

    private fun parseGeoPoint(reader: TlReader): GeoLocationInfo? {
        return when (reader.readInt()) {
            0x1117dd5f -> null // geoPointEmpty
            0xb2a2f663.toInt() -> { // geoPoint
                val flags = reader.readInt()
                val lon = reader.readDouble()
                val lat = reader.readDouble()
                reader.readLong() // access_hash
                if ((flags and (1 shl 0)) != 0) reader.readInt() // accuracy_radius
                GeoLocationInfo(latitude = lat, longitude = lon)
            }

            else -> null
        }
    }

    private fun parsePollStruct(reader: TlReader): PollData {
        reader.readInt() // poll ctor
        val id = reader.readLong()
        val flags = reader.readInt()
        val isClosed = (flags and (1 shl 0)) != 0
        val isPublic = (flags and (1 shl 1)) != 0
        val isMultiple = (flags and (1 shl 2)) != 0
        val isQuiz = (flags and (1 shl 3)) != 0
        val question = if (reader.peekInt() == TlIds.TEXT_WITH_ENTITIES) {
            readTextWithEntities(reader)
        } else {
            reader.readString()
        }
        val answers = readVector(reader) { r ->
            r.readInt() // pollAnswer ctor
            val text = if (r.peekInt() == TlIds.TEXT_WITH_ENTITIES) {
                readTextWithEntities(r)
            } else {
                r.readString()
            }
            val optionBytes = r.readBytes()
            PollOption(text = text, optionBytes = optionBytes)
        }
        if ((flags and (1 shl 4)) != 0) reader.readInt() // close_period
        if ((flags and (1 shl 5)) != 0) reader.readInt() // close_date
        return PollData(
            id = id,
            question = question,
            options = answers,
            isClosed = isClosed,
            isPublicVoters = isPublic,
            isMultipleChoice = isMultiple,
            isQuiz = isQuiz,
        )
    }

    private fun parsePollResultsStruct(reader: TlReader, existingPoll: PollData? = null): PollData {
        reader.readInt() // pollResults ctor
        val flags = reader.readInt()
        val voterRows = if ((flags and (1 shl 1)) != 0) {
            readVector(reader) { r ->
                r.readInt() // pollAnswerVoters ctor
                val vFlags = r.readInt()
                val chosen = (vFlags and (1 shl 0)) != 0
                val correct = (vFlags and (1 shl 1)) != 0
                val opt = r.readBytes()
                val voters = r.readInt()
                PollOption(
                    text = "",
                    optionBytes = opt,
                    votersCount = voters,
                    isChosen = chosen,
                    isCorrect = correct,
                )
            }
        } else {
            emptyList()
        }
        val totalVoters = if ((flags and (1 shl 2)) != 0) reader.readInt() else voterRows.sumOf { it.votersCount }
        if ((flags and (1 shl 3)) != 0) readVector(reader) { parsePeer(it) }
        val solution = if ((flags and (1 shl 4)) != 0) reader.readString() else null
        if ((flags and (1 shl 4)) != 0) readVector(reader) { parseMessageEntity(it) }
        return PollData(
            id = existingPoll?.id ?: 0L,
            question = existingPoll?.question.orEmpty(),
            options = voterRows,
            isClosed = existingPoll?.isClosed ?: false,
            isPublicVoters = existingPoll?.isPublicVoters ?: false,
            isMultipleChoice = existingPoll?.isMultipleChoice ?: false,
            isQuiz = existingPoll?.isQuiz ?: false,
            totalVoters = totalVoters,
            solution = solution,
        )
    }

    private fun mergePollAndResults(poll: PollData, results: PollData): PollData {
        val resultByHex = results.options.associateBy { it.optionHex }
        val mergedOptions = poll.options.map { opt ->
            val r = resultByHex[opt.optionHex]
            if (r != null) {
                opt.copy(
                    votersCount = r.votersCount,
                    isChosen = r.isChosen,
                    isCorrect = r.isCorrect,
                )
            } else {
                opt
            }
        }
        return poll.copy(
            options = mergedOptions,
            totalVoters = if (results.totalVoters > 0 || resultByHex.isNotEmpty()) results.totalVoters else poll.totalVoters,
            solution = results.solution ?: poll.solution,
        )
    }

    private fun parseWebPage(reader: TlReader): WebPagePreview? {
        return when (reader.readInt()) {
            0x211a1788 -> { // webPageEmpty
                val flags = reader.readInt()
                reader.readLong()
                if ((flags and (1 shl 0)) != 0) reader.readString()
                null
            }

            0xb0d13e47.toInt() -> { // webPagePending
                val flags = reader.readInt()
                reader.readLong()
                if ((flags and (1 shl 0)) != 0) reader.readString()
                reader.readInt()
                null
            }

            0xe89c45b2.toInt() -> { // webPage
                val flags = reader.readInt()
                reader.readLong() // id
                val url = reader.readString()
                val displayUrl = reader.readString()
                reader.readInt() // hash
                if ((flags and (1 shl 0)) != 0) reader.readString() // type
                val siteName = if ((flags and (1 shl 1)) != 0) reader.readString() else null
                val title = if ((flags and (1 shl 2)) != 0) reader.readString() else null
                val description = if ((flags and (1 shl 3)) != 0) reader.readString() else null
                val photo = if ((flags and (1 shl 4)) != 0) parsePhotoDetails(reader)?.ref else null
                if ((flags and (1 shl 5)) != 0) {
                    reader.readString() // embed_url
                    reader.readString() // embed_type
                }
                if ((flags and (1 shl 6)) != 0) {
                    reader.readInt()
                    reader.readInt()
                }
                if ((flags and (1 shl 7)) != 0) reader.readInt()
                if ((flags and (1 shl 8)) != 0) reader.readString()
                if ((flags and (1 shl 9)) != 0) parseDocumentPlaceholder(reader)
                if ((flags and (1 shl 10)) != 0) reader.readString() // cached_page skip not needed unless flag set
                WebPagePreview(
                    url = url,
                    displayUrl = displayUrl,
                    siteName = siteName?.takeIf { it.isNotBlank() },
                    title = title?.takeIf { it.isNotBlank() },
                    description = description?.takeIf { it.isNotBlank() },
                    photoRef = photo,
                )
            }

            else -> null
        }
    }

    private fun skipReplyMarkup(reader: TlReader) {
        when (reader.readInt()) {
            0x48a30254 -> {
                readVector(reader) { r ->
                    r.readInt() // keyboardButtonRow
                    readVector(r) { btn ->
                        when (btn.readInt()) {
                            0xa2fa4880.toInt() -> btn.readString()
                            0x258aff05 -> {
                                btn.readString()
                                btn.readString()
                            }

                            0x35bbdb6b -> {
                                btn.readInt()
                                btn.readString()
                                btn.readBytes()
                            }

                            else -> btn.readString()
                        }
                    }
                }
            }

            0xa03e5b85.toInt(), 0x86b40b08.toInt() -> {
                val flags = reader.readInt()
                if ((flags and (1 shl 2)) != 0) reader.readString()
            }

            else -> Unit
        }
    }

    private fun parseMessageRepliesInfo(reader: TlReader): Pair<Int?, Long?> {
        reader.readInt() // messageReplies
        val flags = reader.readInt()
        val replies = reader.readInt()
        reader.readInt() // replies_pts
        if ((flags and (1 shl 1)) != 0) readVector(reader) { parsePeer(it) }
        val channelId = if ((flags and (1 shl 0)) != 0) reader.readLong() else null
        if ((flags and (1 shl 2)) != 0) reader.readInt() // max_id
        if ((flags and (1 shl 3)) != 0) reader.readInt() // read_max_id
        return replies to channelId
    }

    private fun skipFactCheck(reader: TlReader) {
        reader.readInt()
        val flags = reader.readInt()
        if ((flags and (1 shl 1)) != 0) reader.readString()
        if ((flags and (1 shl 1)) != 0) readTextWithEntities(reader)
        reader.readLong()
    }

    private fun skipMessageAction(reader: TlReader): String {
        return when (reader.readInt()) {
            0xb6aef7b0.toInt() -> "" // messageActionEmpty
            0x94bd38ed.toInt() -> "Pinned a message"
            0xbd47cbad.toInt() -> {
                val title = reader.readString()
                readVector(reader) { it.readLong() }
                "Created group \"$title\""
            }

            0xb5a1ce5a.toInt() -> "Changed group title to \"${reader.readString()}\""
            0x15cefd00 -> {
                readVector(reader) { it.readLong() }
                "Added member"
            }

            0xa43f30cc.toInt() -> {
                reader.readLong()
                "Left the group"
            }

            0x95d2ac92.toInt() -> "Created channel \"${reader.readString()}\""
            else -> "Service message"
        }
    }

    // --- Sticker Sets, Uploaded Media & Waveform Codecs ---

    sealed interface UploadedMediaInput {
        data class Photo(
            val id: Long,
            val accessHash: Long,
            val fileReference: ByteArray,
        ) : UploadedMediaInput

        data class Document(
            val id: Long,
            val accessHash: Long,
            val fileReference: ByteArray,
        ) : UploadedMediaInput
    }

    fun parseUploadedMediaToInputMedia(data: ByteArray): UploadedMediaInput? {
        return runCatching {
            val media = parseMessageMedia(TlReader(data)) ?: return null
            when {
                media.photoRef != null -> UploadedMediaInput.Photo(
                    id = media.photoRef.id,
                    accessHash = media.photoRef.accessHash,
                    fileReference = media.photoRef.fileReference,
                )

                media.documentRef != null -> UploadedMediaInput.Document(
                    id = media.documentRef.id,
                    accessHash = media.documentRef.accessHash,
                    fileReference = media.documentRef.fileReference,
                )

                else -> null
            }
        }.getOrNull()
    }

    fun parseStickerSets(data: ByteArray): List<StickerSetSummary> {
        return runCatching {
            val reader = TlReader(data)
            when (reader.readInt()) {
                TlIds.MESSAGES_ALL_STICKERS -> {
                    reader.readLong() // hash
                    readVector(reader) { parseStickerSetHeader(it) }.filterNotNull()
                }

                TlIds.MESSAGES_ALL_STICKERS_NOT_MODIFIED -> emptyList()
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    fun parseMessagesWebPage(data: ByteArray): WebPagePreview? {
        return runCatching {
            val reader = TlReader(data)
            when (reader.readInt()) {
                TlIds.MESSAGES_WEB_PAGE -> parseWebPage(reader)
                else -> parseWebPage(TlReader(data))
            }
        }.getOrNull()
    }

    fun parseStickerPack(data: ByteArray): StickerSetPack? {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_STICKER_SET) return null
            val summary = parseStickerSetHeader(reader) ?: return null
            // packs:Vector<StickerPack> (stickerPack#12b299d4 emoticon:string documents:Vector<long>)
            readVector(reader) { r ->
                r.readInt() // stickerPack ctor
                r.readString() // emoticon
                val docCount = if (r.readInt() == TlIds.VECTOR) max(0, r.readInt()) else 0
                repeat(docCount) { r.readLong() }
            }
            // keywords:Vector<StickerKeyword> (stickerKeyword#fcfeb29c document_id:long keyword:Vector<string>)
            readVector(reader) { r ->
                r.readInt() // stickerKeyword ctor
                r.readLong() // document_id
                val kwCount = if (r.readInt() == TlIds.VECTOR) max(0, r.readInt()) else 0
                repeat(kwCount) { r.readString() }
            }
            val docs = readVector(reader) { parseDocumentPlaceholder(it) }
            val items = docs.mapNotNull { doc ->
                val ref = doc.documentRef ?: return@mapNotNull null
                val mime = doc.mimeType ?: "image/webp"
                StickerItem(
                    documentRef = ref,
                    emoji = doc.stickerEmoji ?: "✨",
                    mimeType = mime,
                    isAnimatedTgs = mime.equals("application/x-tgsticker", ignoreCase = true),
                    isVideoWebm = mime.equals("video/webm", ignoreCase = true),
                )
            }
            StickerSetPack(summary = summary, stickers = items)
        }.getOrNull()
    }

    private fun parseStickerSetHeader(reader: TlReader): StickerSetSummary? {
        if (reader.readInt() != TlIds.STICKER_SET) return null
        val flags = reader.readInt()
        if ((flags and (1 shl 0)) != 0) reader.readInt() // installed_date
        val id = reader.readLong()
        val accessHash = reader.readLong()
        val title = reader.readString()
        val shortName = reader.readString()
        if ((flags and (1 shl 4)) != 0) {
            readVector(reader) { parsePhotoSizeInfo(it) } // thumbs
            reader.readInt() // thumb_dc_id (flags.4)
            reader.readInt() // thumb_version (flags.4)
        }
        if ((flags and (1 shl 8)) != 0) reader.readLong() // thumb_document_id (flags.8)
        val count = reader.readInt()
        reader.readInt() // hash
        val isAnimated = (flags and (1 shl 5)) != 0
        val isArchived = (flags and (1 shl 1)) != 0
        val isInstalled = (flags and (1 shl 0)) != 0
        return StickerSetSummary(
            id = id,
            accessHash = accessHash,
            title = title,
            shortName = shortName,
            count = count,
            isAnimated = isAnimated,
            isArchived = isArchived,
            isInstalled = isInstalled,
        )
    }

    fun unpackTelegramWaveform(packed: ByteArray, targetBars: Int = 36): List<Float> {
        if (packed.isEmpty()) return List(targetBars) { 0.25f }
        val totalSamples = (packed.size * 8) / 5
        if (totalSamples <= 0) return List(targetBars) { 0.25f }
        val raw = FloatArray(totalSamples)
        for (i in 0 until totalSamples) {
            val bitOffset = i * 5
            val byteIdx = bitOffset / 8
            val bitInByte = bitOffset % 8
            val low = packed[byteIdx].toInt() and 0xFF
            val high = if (byteIdx + 1 < packed.size) (packed[byteIdx + 1].toInt() and 0xFF) else 0
            val word = (low or (high shl 8)) ushr bitInByte
            val sample5Bit = word and 0x1F
            raw[i] = (sample5Bit / 31f).coerceIn(0.08f, 1f)
        }
        if (totalSamples == targetBars) return raw.toList()
        return List(targetBars) { bar ->
            val srcIdx = ((bar.toFloat() / targetBars) * totalSamples).toInt().coerceIn(0, totalSamples - 1)
            raw[srcIdx]
        }
    }

    fun packTelegramWaveform(amplitudes: List<Float>): ByteArray {
        val sampleCount = amplitudes.size.coerceIn(1, 100)
        val totalBytes = (sampleCount * 5 + 7) / 8
        val out = ByteArray(totalBytes)
        for (i in 0 until sampleCount) {
            val v = (amplitudes[i].coerceIn(0f, 1f) * 31f).toInt().coerceIn(0, 31)
            val bitOffset = i * 5
            val byteIdx = bitOffset / 8
            val bitInByte = bitOffset % 8
            out[byteIdx] = (out[byteIdx].toInt() or ((v shl bitInByte) and 0xFF)).toByte()
            if (bitInByte > 3 && byteIdx + 1 < out.size) {
                out[byteIdx + 1] = (out[byteIdx + 1].toInt() or ((v ushr (8 - bitInByte)) and 0xFF)).toByte()
            }
        }
        return out
    }

    // --- Channels, Invites, Admins, Participants, Discussion & Admin Log Parsers ---

    fun parseAdminRights(reader: TlReader): ChatAdminRights? {
        val ctor = reader.readInt()
        if (ctor != TlIds.CHAT_ADMIN_RIGHTS) return null
        val flags = reader.readInt()
        return ChatAdminRights.fromFlags(flags)
    }

    fun parseBannedRights(reader: TlReader): ChatBannedRights? {
        val ctor = reader.readInt()
        if (ctor != TlIds.CHAT_BANNED_RIGHTS) return null
        val flags = reader.readInt()
        val untilDate = reader.readInt()
        return ChatBannedRights.fromFlags(flags, untilDate)
    }

    fun parseExportedChatInvite(data: ByteArray): String? {
        return runCatching {
            parseExportedChatInviteFromReader(TlReader(data))
        }.getOrNull()
    }

    private fun parseExportedChatInviteFromReader(reader: TlReader): String? {
        return when (reader.readInt()) {
            TlIds.CHAT_INVITE_EXPORTED, TlIds.CHAT_INVITE_EXPORTED_ALT -> {
                val flags = reader.readInt()
                val link = reader.readString()
                reader.readLong() // admin_id
                reader.readInt() // date
                if ((flags and (1 shl 4)) != 0) reader.readInt() // start_date
                if ((flags and (1 shl 1)) != 0) reader.readInt() // expire_date
                if ((flags and (1 shl 2)) != 0) reader.readInt() // usage_limit
                if ((flags and (1 shl 3)) != 0) reader.readInt() // usage
                if ((flags and (1 shl 7)) != 0) reader.readInt() // requested
                if ((flags and (1 shl 10)) != 0) reader.readInt() // subscription_expired
                if ((flags and (1 shl 8)) != 0) reader.readString() // title
                link
            }

            0xed107ab7.toInt() -> null // chatInvitePublicJoinRequests
            else -> null
        }
    }

    data class ResolvedPeerResult(
        val peer: TelegramPeerRef,
        val chat: CachedChat?,
        val user: CachedUser?,
    )

    fun parseResolvedPeer(data: ByteArray): ResolvedPeerResult? {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.CONTACTS_RESOLVED_PEER) return null
            val basePeer = parsePeer(reader)
            val chats = readVector(reader) { parseCachedChat(it) }.filterNotNull()
            val users = readVector(reader) { parseCachedUser(it) }.filterNotNull()
            val matchedChat = chats.firstOrNull { it.id == basePeer.id }
            val matchedUser = users.firstOrNull { it.id == basePeer.id }
            val resolvedPeer = when (basePeer.kind) {
                PeerKind.CHANNEL -> basePeer.copy(accessHash = matchedChat?.accessHash ?: basePeer.accessHash)
                PeerKind.USER -> basePeer.copy(accessHash = matchedUser?.accessHash ?: basePeer.accessHash)
                PeerKind.CHAT -> basePeer
            }
            ResolvedPeerResult(resolvedPeer, matchedChat, matchedUser)
        }.getOrNull()
    }

    fun parseCheckChatInvite(data: ByteArray): InviteCheckResult? {
        return runCatching {
            val reader = TlReader(data)
            when (reader.readInt()) {
                TlIds.CHAT_INVITE_ALREADY -> {
                    val chat = parseCachedChat(reader) ?: return null
                    InviteCheckResult(
                        alreadyParticipant = true,
                        title = chat.title,
                        participantsCount = chat.participantsCount,
                        isChannel = chat.isChannel,
                        isBroadcast = chat.isBroadcastChannel,
                        existingChat = chat,
                    )
                }

                TlIds.CHAT_INVITE -> {
                    val flags = reader.readInt()
                    val isChannel = (flags and (1 shl 0)) != 0
                    val isBroadcast = (flags and (1 shl 1)) != 0
                    val title = reader.readString()
                    val about = if ((flags and (1 shl 5)) != 0) reader.readString() else null
                    parseChatPhotoId(reader)
                    val participantsCount = reader.readInt()
                    InviteCheckResult(
                        alreadyParticipant = false,
                        title = title,
                        participantsCount = participantsCount,
                        isChannel = isChannel,
                        isBroadcast = isBroadcast,
                        about = about,
                    )
                }

                else -> null
            }
        }.getOrNull()
    }

    data class UpdatesChatExtraction(
        val chats: Map<Long, CachedChat>,
        val users: Map<Long, CachedUser>,
        val events: List<RealtimeTelegramEvent>,
    )

    fun extractUpdatesWithChats(data: ByteArray, selfUserId: Long?): UpdatesChatExtraction {
        val events = parseUpdates(data, selfUserId)
        val chats = linkedMapOf<Long, CachedChat>()
        val users = linkedMapOf<Long, CachedUser>()
        runCatching {
            val reader = TlReader(data)
            val ctor = reader.readInt()
            if (ctor == TlIds.UPDATES || ctor == TlIds.UPDATES_COMBINED) {
                // Skip updates vector safely, or fall back to scan if unknown update inside
                val skipped = runCatching {
                    readVector(reader) { parseSingleUpdate(it, emptyMap(), emptyMap()) }
                }
                if (skipped.isSuccess) {
                    readVector(reader) { parseCachedUser(it) }.filterNotNull().forEach { users[it.id] = it }
                    readVector(reader) { parseCachedChat(it) }.filterNotNull().forEach { chats[it.id] = it }
                }
            }
        }
        if (chats.isEmpty()) {
            scanChatsVectorFallback(data, 0).forEach { chats[it.id] = it }
        }
        return UpdatesChatExtraction(chats = chats, users = users, events = events)
    }

    data class FullChatResult(
        val info: ChannelFullInfo,
        val basicParticipants: List<ChannelParticipantItem> = emptyList(),
        val chats: Map<Long, CachedChat> = emptyMap(),
        val users: Map<Long, CachedUser> = emptyMap(),
    )

    fun parseMessagesChatFull(data: ByteArray, peerKey: String): FullChatResult? {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_CHAT_FULL) return null
            val fullCtor = reader.readInt()
            when (fullCtor) {
                TlIds.CHAT_FULL, TlIds.CHAT_FULL_ALT -> {
                    val flags = reader.readInt()
                    reader.readLong() // id
                    val about = reader.readString()
                    val rawParticipants = parseChatParticipantsForFull(reader)
                    if ((flags and (1 shl 2)) != 0) skipPhoto(reader)
                    parsePeerNotifySettingsMuteUntil(reader)
                    val inviteLink = if ((flags and (1 shl 13)) != 0) {
                        parseExportedChatInviteFromReader(reader)
                    } else {
                        null
                    }
                    if ((flags and (1 shl 3)) != 0) skipBotInfoVector(reader)
                    val pinnedMsgId = if ((flags and (1 shl 6)) != 0) reader.readInt() else null
                    val afterOffset = reader.position
                    val chats = runCatching {
                        readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
                    }.getOrElse { scanChatsVectorFallback(data, afterOffset).associateBy { it.id } }
                    val users = runCatching {
                        readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }
                    }.getOrDefault(emptyMap())

                    val mappedParticipants = rawParticipants.mapNotNull { rp ->
                        val user = users[rp.userId] ?: return@mapNotNull null
                        ChannelParticipantItem(
                            user = user,
                            role = rp.role,
                            date = rp.date,
                            canEditAdmin = rp.role == ParticipantRole.ADMIN || rp.role == ParticipantRole.MEMBER,
                        )
                    }
                    val targetChat = chats.values.firstOrNull { it.peerRef.key == peerKey } ?: chats.values.firstOrNull()
                    FullChatResult(
                        info = ChannelFullInfo(
                            peerKey = peerKey,
                            chat = targetChat,
                            about = about,
                            participantsCount = targetChat?.participantsCount ?: mappedParticipants.size.takeIf { it > 0 },
                            pinnedMsgId = pinnedMsgId,
                            exportedInviteLink = inviteLink,
                            canViewParticipants = true,
                            defaultBannedRights = targetChat?.defaultBannedRights,
                        ),
                        basicParticipants = mappedParticipants,
                        chats = chats,
                        users = users,
                    )
                }

                TlIds.CHANNEL_FULL, TlIds.CHANNEL_FULL_ALT, TlIds.CHANNEL_FULL_V2 -> {
                    val flags = reader.readInt()
                    val flags2 = reader.readInt()
                    val id = reader.readLong()
                    val about = reader.readString()
                    val participantsCount = if ((flags and (1 shl 0)) != 0) reader.readInt() else null
                    val adminsCount = if ((flags and (1 shl 1)) != 0) reader.readInt() else null
                    val kickedCount = if ((flags and (1 shl 2)) != 0) reader.readInt() else null
                    val bannedCount = if ((flags and (1 shl 2)) != 0) reader.readInt() else null
                    if ((flags and (1 shl 13)) != 0) reader.readInt() // online_count
                    reader.readInt() // read_inbox_max_id
                    reader.readInt() // read_outbox_max_id
                    reader.readInt() // unread_count
                    skipPhoto(reader) // chat_photo
                    parsePeerNotifySettingsMuteUntil(reader)
                    val inviteLink = if ((flags and (1 shl 23)) != 0) {
                        parseExportedChatInviteFromReader(reader)
                    } else {
                        null
                    }
                    skipBotInfoVector(reader)
                    if ((flags and (1 shl 4)) != 0) {
                        reader.readLong() // migrated_from_chat_id
                        reader.readInt() // migrated_from_max_id
                    }
                    val pinnedMsgId = if ((flags and (1 shl 5)) != 0) reader.readInt() else null
                    if ((flags and (1 shl 8)) != 0) parseStickerSetHeader(reader)
                    if ((flags and (1 shl 9)) != 0) reader.readInt() // available_min_id
                    if ((flags and (1 shl 11)) != 0) reader.readInt() // folder_id
                    val linkedChatId = if ((flags and (1 shl 14)) != 0) reader.readLong() else null
                    if ((flags and (1 shl 15)) != 0) skipChannelLocation(reader)
                    val slowmodeSeconds = if ((flags and (1 shl 17)) != 0) reader.readInt() else 0
                    val slowmodeNextSend = if ((flags and (1 shl 18)) != 0) reader.readInt() else null
                    if ((flags and (1 shl 12)) != 0) reader.readInt() // stats_dc
                    reader.readInt() // pts

                    val afterPtsOffset = reader.position
                    val scannedChats = scanChatsVectorFallback(data, afterPtsOffset)
                    val chats = scannedChats.associateBy { it.id }
                    val users = emptyMap<Long, CachedUser>()
                    val targetChat = chats[id] ?: chats.values.firstOrNull()
                    val linkedChat = linkedChatId?.let { chats[it] }

                    FullChatResult(
                        info = ChannelFullInfo(
                            peerKey = peerKey,
                            chat = targetChat,
                            about = about,
                            participantsCount = participantsCount ?: targetChat?.participantsCount,
                            adminsCount = adminsCount,
                            bannedCount = bannedCount,
                            kickedCount = kickedCount,
                            pinnedMsgId = pinnedMsgId,
                            linkedChatId = linkedChatId,
                            linkedChat = linkedChat,
                            slowmodeSeconds = slowmodeSeconds,
                            slowmodeNextSendDate = slowmodeNextSend,
                            exportedInviteLink = inviteLink,
                            canViewParticipants = (flags and (1 shl 3)) != 0,
                            canSetUsername = (flags and (1 shl 6)) != 0,
                            canSetStickers = (flags and (1 shl 7)) != 0,
                            defaultBannedRights = targetChat?.defaultBannedRights,
                            hasParticipantsHidden = (flags2 and (1 shl 2)) != 0,
                        ),
                        chats = chats,
                        users = users,
                    )
                }

                else -> null
            }
        }.getOrNull()
    }

    data class ChannelParticipantsPage(
        val totalCount: Int,
        val items: List<ChannelParticipantItem>,
        val users: Map<Long, CachedUser>,
        val chats: Map<Long, CachedChat>,
    )

    fun parseChannelParticipantsPage(data: ByteArray): ChannelParticipantsPage {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.CHANNELS_CHANNEL_PARTICIPANTS) {
                return ChannelParticipantsPage(0, emptyList(), emptyMap(), emptyMap())
            }
            val count = reader.readInt()
            val rawParticipants = readVector(reader) { parseChannelParticipantItem(it) }.filterNotNull()
            val chats = readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
            val users = readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }
            val items = rawParticipants.mapNotNull { raw ->
                val user = users[raw.userId] ?: return@mapNotNull null
                ChannelParticipantItem(
                    user = user,
                    role = raw.role,
                    rank = raw.rank,
                    adminRights = raw.adminRights,
                    bannedRights = raw.bannedRights,
                    promotedByUserId = raw.promotedByUserId,
                    kickedByUserId = raw.kickedByUserId,
                    canEditAdmin = raw.canEditAdmin,
                    date = raw.date,
                )
            }
            ChannelParticipantsPage(totalCount = count, items = items, users = users, chats = chats)
        }.getOrDefault(ChannelParticipantsPage(0, emptyList(), emptyMap(), emptyMap()))
    }

    private data class RawChannelParticipant(
        val userId: Long,
        val role: ParticipantRole,
        val rank: String? = null,
        val adminRights: ChatAdminRights? = null,
        val bannedRights: ChatBannedRights? = null,
        val promotedByUserId: Long? = null,
        val kickedByUserId: Long? = null,
        val canEditAdmin: Boolean = false,
        val date: Int = 0,
    )

    private fun parseChannelParticipantItem(reader: TlReader): RawChannelParticipant? {
        return when (reader.readInt()) {
            TlIds.CHANNEL_PARTICIPANT -> {
                val userId = reader.readLong()
                val date = reader.readInt()
                RawChannelParticipant(userId = userId, role = ParticipantRole.MEMBER, date = date)
            }

            TlIds.CHANNEL_PARTICIPANT_ALT -> {
                val flags = reader.readInt()
                val userId = reader.readLong()
                val date = reader.readInt()
                if ((flags and (1 shl 0)) != 0) reader.readInt() // subscription_until_date
                RawChannelParticipant(userId = userId, role = ParticipantRole.MEMBER, date = date)
            }

            TlIds.CHANNEL_PARTICIPANT_SELF, TlIds.CHANNEL_PARTICIPANT_SELF_ALT -> {
                val flags = reader.readInt()
                val userId = reader.readLong()
                reader.readLong() // inviter_id
                val date = reader.readInt()
                if ((flags and (1 shl 1)) != 0) reader.readInt()
                RawChannelParticipant(userId = userId, role = ParticipantRole.MEMBER, date = date)
            }

            TlIds.CHANNEL_PARTICIPANT_SELF_V2 -> {
                val userId = reader.readLong()
                reader.readLong() // inviter_id
                val date = reader.readInt()
                RawChannelParticipant(userId = userId, role = ParticipantRole.MEMBER, date = date)
            }

            TlIds.CHANNEL_PARTICIPANT_CREATOR -> {
                val flags = reader.readInt()
                val userId = reader.readLong()
                val rights = parseAdminRights(reader)
                val rank = if ((flags and (1 shl 0)) != 0) reader.readString() else null
                RawChannelParticipant(
                    userId = userId,
                    role = ParticipantRole.CREATOR,
                    rank = rank,
                    adminRights = rights,
                )
            }

            TlIds.CHANNEL_PARTICIPANT_ADMIN -> {
                val flags = reader.readInt()
                val canEdit = (flags and (1 shl 0)) != 0
                val userId = reader.readLong()
                if ((flags and (1 shl 1)) != 0) reader.readLong() // inviter_id
                val promotedBy = reader.readLong()
                val date = reader.readInt()
                val rights = parseAdminRights(reader)
                val rank = if ((flags and (1 shl 2)) != 0) reader.readString() else null
                RawChannelParticipant(
                    userId = userId,
                    role = ParticipantRole.ADMIN,
                    rank = rank,
                    adminRights = rights,
                    promotedByUserId = promotedBy,
                    canEditAdmin = canEdit,
                    date = date,
                )
            }

            TlIds.CHANNEL_PARTICIPANT_BANNED, TlIds.CHANNEL_PARTICIPANT_BANNED_ALT -> {
                val flags = reader.readInt()
                val left = (flags and (1 shl 0)) != 0
                val peer = parsePeer(reader)
                val kickedBy = reader.readLong()
                val date = reader.readInt()
                val bannedRights = parseBannedRights(reader)
                val role = if (left || bannedRights?.viewMessagesDenied == true) {
                    ParticipantRole.BANNED
                } else {
                    ParticipantRole.RESTRICTED
                }
                RawChannelParticipant(
                    userId = peer.id,
                    role = role,
                    bannedRights = bannedRights,
                    kickedByUserId = kickedBy,
                    date = date,
                )
            }

            TlIds.CHANNEL_PARTICIPANT_LEFT -> {
                val peer = parsePeer(reader)
                RawChannelParticipant(userId = peer.id, role = ParticipantRole.LEFT)
            }

            else -> null
        }
    }

    private fun parseChatParticipantsForFull(reader: TlReader): List<RawChannelParticipant> {
        return when (reader.readInt()) {
            TlIds.CHAT_PARTICIPANTS_FORBIDDEN -> {
                val flags = reader.readInt()
                reader.readLong() // chat_id
                if ((flags and (1 shl 0)) != 0) {
                    listOfNotNull(parseSingleBasicChatParticipant(reader))
                } else {
                    emptyList()
                }
            }

            TlIds.CHAT_PARTICIPANTS -> {
                reader.readInt() // flags
                reader.readLong() // chat_id
                val list = readVector(reader) { parseSingleBasicChatParticipant(it) }.filterNotNull()
                reader.readInt() // version
                list
            }

            else -> emptyList()
        }
    }

    private fun parseSingleBasicChatParticipant(reader: TlReader): RawChannelParticipant? {
        return when (reader.readInt()) {
            TlIds.CHAT_PARTICIPANT -> {
                val userId = reader.readLong()
                val inviter = reader.readLong()
                val date = reader.readInt()
                RawChannelParticipant(
                    userId = userId,
                    role = ParticipantRole.MEMBER,
                    promotedByUserId = inviter,
                    date = date,
                )
            }

            TlIds.CHAT_PARTICIPANT_CREATOR -> {
                val userId = reader.readLong()
                RawChannelParticipant(
                    userId = userId,
                    role = ParticipantRole.CREATOR,
                )
            }

            TlIds.CHAT_PARTICIPANT_ADMIN -> {
                val userId = reader.readLong()
                val inviter = reader.readLong()
                val date = reader.readInt()
                RawChannelParticipant(
                    userId = userId,
                    role = ParticipantRole.ADMIN,
                    promotedByUserId = inviter,
                    date = date,
                    canEditAdmin = true,
                )
            }

            else -> null
        }
    }

    fun parseAdminLogResults(data: ByteArray): List<AdminLogEventItem> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.CHANNELS_ADMIN_LOG_RESULTS) return emptyList()
            val rawEvents = readVector(reader) { parseSingleAdminLogEvent(it) }.filterNotNull()
            val chats = runCatching {
                readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
            }.getOrDefault(emptyMap())
            val users = runCatching {
                readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }
            }.getOrDefault(emptyMap())
            rawEvents.map { ev ->
                val actorName = users[ev.userId]?.displayName ?: chats[ev.userId]?.title ?: "Admin #${ev.userId}"
                val resolvedDetail = ev.targetUserId?.let { tid ->
                    val targetName = users[tid]?.displayName ?: "User #$tid"
                    if (ev.actionDetail.isNullOrBlank()) targetName else "$targetName • ${ev.actionDetail}"
                } ?: ev.actionDetail
                AdminLogEventItem(
                    id = ev.id,
                    date = ev.date,
                    userId = ev.userId,
                    actorName = actorName,
                    actionTitle = ev.actionTitle,
                    actionDetail = resolvedDetail,
                )
            }
        }.getOrDefault(emptyList())
    }

    private data class RawAdminLogEvent(
        val id: Long,
        val date: Int,
        val userId: Long,
        val actionTitle: String,
        val actionDetail: String? = null,
        val targetUserId: Long? = null,
    )

    private fun parseSingleAdminLogEvent(reader: TlReader): RawAdminLogEvent? {
        if (reader.readInt() != TlIds.CHANNEL_ADMIN_LOG_EVENT) return null
        val id = reader.readLong()
        val date = reader.readInt()
        val userId = reader.readLong()
        val (title, detail, targetUser) = parseAdminLogActionSummary(reader)
        return RawAdminLogEvent(
            id = id,
            date = date,
            userId = userId,
            actionTitle = title,
            actionDetail = detail,
            targetUserId = targetUser,
        )
    }

    private fun parseAdminLogActionSummary(reader: TlReader): Triple<String, String?, Long?> {
        return when (reader.readInt()) {
            TlIds.ADMIN_LOG_CHANGE_TITLE -> {
                val prev = reader.readString()
                val next = reader.readString()
                Triple("Changed title", "\"$prev\" → \"$next\"", null)
            }

            TlIds.ADMIN_LOG_CHANGE_ABOUT -> {
                reader.readString()
                val next = reader.readString()
                Triple("Updated description", next.take(120).ifBlank { "Cleared" }, null)
            }

            TlIds.ADMIN_LOG_CHANGE_USERNAME -> {
                val prev = reader.readString()
                val next = reader.readString()
                val detail = if (next.isBlank()) "Removed @$prev" else "@$next"
                Triple("Changed link", detail, null)
            }

            TlIds.ADMIN_LOG_CHANGE_PHOTO -> {
                skipPhoto(reader)
                skipPhoto(reader)
                Triple("Updated photo", null, null)
            }

            TlIds.ADMIN_LOG_TOGGLE_INVITES -> {
                val enabled = reader.readBool()
                Triple(if (enabled) "Enabled invites" else "Disabled invites", null, null)
            }

            TlIds.ADMIN_LOG_TOGGLE_SIGNATURES -> {
                val enabled = reader.readBool()
                Triple(if (enabled) "Enabled signatures" else "Disabled signatures", null, null)
            }

            TlIds.ADMIN_LOG_UPDATE_PINNED -> {
                val msg = parseRawMessage(reader)
                Triple("Updated pinned message", msg?.previewSummary()?.take(100), null)
            }

            TlIds.ADMIN_LOG_EDIT_MESSAGE -> {
                val prev = parseRawMessage(reader)
                val next = parseRawMessage(reader)
                Triple(
                    "Edited message",
                    next?.previewSummary()?.take(100) ?: prev?.previewSummary()?.take(100),
                    null,
                )
            }

            TlIds.ADMIN_LOG_DELETE_MESSAGE -> {
                val msg = parseRawMessage(reader)
                Triple("Deleted message", msg?.previewSummary()?.take(100), null)
            }

            TlIds.ADMIN_LOG_PARTICIPANT_JOIN -> Triple("Joined", null, null)
            TlIds.ADMIN_LOG_PARTICIPANT_LEAVE -> Triple("Left", null, null)

            TlIds.ADMIN_LOG_PARTICIPANT_INVITE -> {
                val part = parseChannelParticipantItem(reader)
                Triple("Invited member", null, part?.userId)
            }

            TlIds.ADMIN_LOG_TOGGLE_BAN -> {
                val prev = parseChannelParticipantItem(reader)
                val next = parseChannelParticipantItem(reader)
                val title = when (next?.role) {
                    ParticipantRole.BANNED -> "Banned user"
                    ParticipantRole.RESTRICTED -> "Restricted user"
                    else -> "Unbanned / restored user"
                }
                Triple(title, null, next?.userId ?: prev?.userId)
            }

            TlIds.ADMIN_LOG_TOGGLE_ADMIN -> {
                val prev = parseChannelParticipantItem(reader)
                val next = parseChannelParticipantItem(reader)
                val title = when {
                    next?.role == ParticipantRole.ADMIN && prev?.role != ParticipantRole.ADMIN -> "Promoted admin"
                    next?.role != ParticipantRole.ADMIN -> "Removed admin"
                    else -> "Updated admin rights"
                }
                Triple(title, next?.rank?.takeIf { it.isNotBlank() }, next?.userId ?: prev?.userId)
            }

            TlIds.ADMIN_LOG_DEFAULT_BANNED_RIGHTS -> {
                parseBannedRights(reader)
                parseBannedRights(reader)
                Triple("Changed default permissions", null, null)
            }

            TlIds.ADMIN_LOG_TOGGLE_SLOW_MODE -> {
                reader.readInt() // prev
                val next = reader.readInt()
                val label = if (next == 0) "Off" else "${next}s"
                Triple("Updated slow mode", label, null)
            }

            TlIds.ADMIN_LOG_JOIN_BY_INVITE -> {
                reader.readInt() // flags
                val link = parseExportedChatInviteFromReader(reader)
                Triple("Joined via invite link", link, null)
            }

            TlIds.ADMIN_LOG_EXPORTED_INVITE_DELETE -> {
                val link = parseExportedChatInviteFromReader(reader)
                Triple("Deleted invite link", link, null)
            }

            TlIds.ADMIN_LOG_EXPORTED_INVITE_REVOKE -> {
                val link = parseExportedChatInviteFromReader(reader)
                Triple("Revoked invite link", link, null)
            }

            TlIds.ADMIN_LOG_EXPORTED_INVITE_EDIT -> {
                parseExportedChatInviteFromReader(reader)
                val link = parseExportedChatInviteFromReader(reader)
                Triple("Edited invite link", link, null)
            }

            TlIds.ADMIN_LOG_TOGGLE_PREHISTORY_HIDDEN -> {
                val hidden = reader.readBool()
                Triple(if (hidden) "Hid chat history" else "Made chat history visible", null, null)
            }

            TlIds.ADMIN_LOG_CHANGE_LINKED_CHAT -> {
                reader.readLong()
                val next = reader.readLong()
                Triple(if (next == 0L) "Unlinked discussion group" else "Linked discussion group", null, null)
            }

            else -> throw IllegalStateException("Unknown admin log action")
        }
    }

    data class DiscussionMessageResult(
        val discussionMessages: List<ChatMessage>,
        val maxId: Int?,
        val unreadCount: Int,
        val chats: Map<Long, CachedChat>,
        val users: Map<Long, CachedUser>,
    )

    fun parseDiscussionMessageResult(data: ByteArray): DiscussionMessageResult? {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_DISCUSSION_MESSAGE) return null
            val flags = reader.readInt()
            val msgs = readVector(reader) { parseRawMessage(it) }.filterNotNull()
            val maxId = if ((flags and (1 shl 0)) != 0) reader.readInt() else null
            if ((flags and (1 shl 1)) != 0) reader.readInt() // read_inbox_max_id
            if ((flags and (1 shl 2)) != 0) reader.readInt() // read_outbox_max_id
            val unreadCount = reader.readInt()
            val chats = runCatching {
                readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
            }.getOrDefault(emptyMap())
            val users = runCatching {
                readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }
            }.getOrDefault(emptyMap())
            DiscussionMessageResult(
                discussionMessages = msgs,
                maxId = maxId,
                unreadCount = unreadCount,
                chats = chats,
                users = users,
            )
        }.getOrNull()
    }

    private fun skipBotInfoVector(reader: TlReader) {
        if (reader.readInt() != TlIds.VECTOR) return
        val count = max(0, reader.readInt())
        if (count == 0) return
        repeat(count) {
            reader.readInt() // botInfo ctor
            val bFlags = reader.readInt()
            if ((bFlags and (1 shl 0)) != 0) reader.readLong() // user_id
            if ((bFlags and (1 shl 1)) != 0) reader.readString() // description
            if ((bFlags and (1 shl 2)) != 0) {
                readVector(reader) { r ->
                    r.readInt()
                    r.readString()
                    r.readString()
                }
            }
            if ((bFlags and (1 shl 3)) != 0) {
                when (reader.readInt()) {
                    0x21922548, 0x3b6d6870 -> Unit
                    0xc7b57ce6.toInt() -> {
                        reader.readString()
                        reader.readString()
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun skipChannelLocation(reader: TlReader) {
        when (reader.readInt()) {
            0xbfb5ad8b.toInt() -> Unit // channelLocationEmpty
            0x209b82db -> { // channelLocation
                parseGeoPoint(reader)
                reader.readString()
            }
            else -> Unit
        }
    }

    /**
     * Scans `data` starting at `startOffset` for a TL Vector<Chat> header followed by known Chat/Channel constructors.
     * Ensures resilient recovery of chats (including linked discussion groups) even when newer optional flags appear in channelFull.
     */
    private fun scanChatsVectorFallback(data: ByteArray, startOffset: Int): List<CachedChat> {
        val vectorBytes = TlIds.VECTOR
        val chatCtors = setOf(
            TlIds.CHAT,
            TlIds.CHAT_EMPTY,
            TlIds.CHAT_FORBIDDEN,
            TlIds.CHANNEL,
            TlIds.CHANNEL_L181,
            TlIds.CHANNEL_ALT,
            TlIds.CHANNEL_FORBIDDEN,
        )
        var pos = max(0, startOffset)
        while (pos + 12 <= data.size) {
            val r = TlReader(data)
            r.seek(pos)
            if (r.readInt() == vectorBytes) {
                val count = r.readInt()
                if (count in 1..200) {
                    val nextCtor = r.readInt()
                    if (nextCtor in chatCtors) {
                        val parseReader = TlReader(data)
                        parseReader.seek(pos)
                        val parsed = runCatching {
                            readVector(parseReader) { parseCachedChat(it) }.filterNotNull()
                        }.getOrNull()
                        if (!parsed.isNullOrEmpty()) return parsed
                    }
                }
            }
            pos += 4
        }
        return emptyList()
    }

    private fun resolvePeerWithAccessHash(
        peer: TelegramPeerRef,
        users: Map<Long, CachedUser>,
        chats: Map<Long, CachedChat>,
    ): TelegramPeerRef = when (peer.kind) {
        PeerKind.USER -> peer.copy(accessHash = users[peer.id]?.accessHash ?: peer.accessHash)
        PeerKind.CHANNEL -> peer.copy(accessHash = chats[peer.id]?.accessHash ?: peer.accessHash)
        PeerKind.CHAT -> peer
    }

    private inline fun <T> readVector(reader: TlReader, block: (TlReader) -> T): List<T> {
        val ctor = reader.readInt()
        if (ctor != TlIds.VECTOR) return emptyList()
        val count = max(0, reader.readInt())
        val items = ArrayList<T>(count.coerceAtMost(500))
        for (i in 0 until count) {
            try {
                items.add(block(reader))
            } catch (_: Exception) {
                break
            }
        }
        return items
    }

    private fun readIntVector(reader: TlReader): List<Int> {
        if (reader.readInt() != TlIds.VECTOR) return emptyList()
        val count = max(0, reader.readInt())
        return List(count) { reader.readInt() }
    }

    fun parseSingleUser(data: ByteArray): Pair<TelegramUser, Long?>? {
        return runCatching {
            val cached = parseCachedUser(TlReader(data)) ?: return null
            TelegramUser(
                id = cached.id,
                firstName = cached.firstName,
                lastName = cached.lastName,
                username = cached.username,
                phone = cached.phone,
                photoId = cached.photoId,
            ) to cached.photoId
        }.getOrNull()
    }

    fun parseUsersUserFull(data: ByteArray): UserFullProfile? {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.USERS_USER_FULL) return null
            reader.readInt() // userFull ctor
            val flags = reader.readInt()
            reader.readInt() // flags2
            val id = reader.readLong()
            val about = if ((flags and (1 shl 1)) != 0) reader.readString() else ""
            val afterAbout = reader.position
            val users = scanUsersVectorFallback(data, afterAbout)
            val selfCached = users.firstOrNull { it.id == id } ?: users.firstOrNull()
            val user = if (selfCached != null) {
                TelegramUser(
                    id = selfCached.id,
                    firstName = selfCached.firstName,
                    lastName = selfCached.lastName,
                    username = selfCached.username,
                    phone = selfCached.phone,
                    photoId = selfCached.photoId,
                )
            } else {
                TelegramUser(id = id, firstName = "", lastName = null, username = null, phone = null)
            }
            UserFullProfile(
                user = user,
                about = about,
                profilePhotoId = selfCached?.photoId,
            )
        }.getOrNull()
    }

    fun parseUserPhotosResponse(data: ByteArray): List<TelegramPhotoRef> {
        return runCatching {
            val reader = TlReader(data)
            when (reader.readInt()) {
                TlIds.PHOTOS_PHOTOS -> {
                    readVector(reader) { parsePhotoDetails(it)?.ref }.filterNotNull()
                }
                TlIds.PHOTOS_PHOTOS_SLICE -> {
                    reader.readInt() // count
                    readVector(reader) { parsePhotoDetails(it)?.ref }.filterNotNull()
                }
                TlIds.PHOTOS_PHOTO -> {
                    listOfNotNull(parsePhotoDetails(reader)?.ref)
                }
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    fun parseAccountAuthorizations(data: ByteArray): List<ActiveSessionInfo> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.ACCOUNT_AUTHORIZATIONS) return emptyList()
            reader.readInt() // authorization_ttl_days
            readVector(reader) { r ->
                val ctor = r.readInt()
                if (ctor != TlIds.AUTHORIZATION) return@readVector null
                val flags = r.readInt()
                val hash = r.readLong()
                val deviceModel = r.readString()
                val platform = r.readString()
                val systemVersion = r.readString()
                r.readInt() // api_id
                val appName = r.readString()
                val appVersion = r.readString()
                val dateCreated = r.readInt()
                val dateActive = r.readInt()
                val ip = r.readString()
                val country = r.readString()
                val region = r.readString()
                ActiveSessionInfo(
                    hash = hash,
                    isCurrent = (flags and (1 shl 0)) != 0,
                    isOfficialApp = (flags and (1 shl 1)) != 0,
                    deviceModel = deviceModel,
                    platform = platform,
                    systemVersion = systemVersion,
                    appName = appName,
                    appVersion = appVersion,
                    dateCreated = dateCreated,
                    dateActive = dateActive,
                    ip = ip,
                    country = country,
                    region = region,
                )
            }.filterNotNull()
        }.getOrDefault(emptyList())
    }

    private fun scanUsersVectorFallback(data: ByteArray, startOffset: Int): List<CachedUser> {
        val vectorBytes = TlIds.VECTOR
        val userCtors = setOf(TlIds.USER_L181, TlIds.USER_ALT, TlIds.USER_EMPTY)
        var pos = max(0, startOffset)
        while (pos + 12 <= data.size) {
            val r = TlReader(data)
            r.seek(pos)
            if (r.readInt() == vectorBytes) {
                val count = r.readInt()
                if (count in 1..200) {
                    val nextCtor = r.readInt()
                    if (nextCtor in userCtors) {
                        val parseReader = TlReader(data)
                        parseReader.seek(pos)
                        val parsed = runCatching {
                            readVector(parseReader) { parseCachedUser(it) }.filterNotNull()
                        }.getOrNull()
                        if (!parsed.isNullOrEmpty()) return parsed
                    }
                }
            }
            pos += 4
        }
        return emptyList()
    }

    // --- Global Search, Top Peers, Notify Settings, Featured Stickers, GIFs & Inline Bots ---

    fun parseTopPeers(data: ByteArray): Pair<List<PeerSearchHit>, Map<Long, CachedUser>> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.CONTACTS_TOP_PEERS) return emptyList<PeerSearchHit>() to emptyMap()
            val peerIds = mutableListOf<TelegramPeerRef>()
            readVector(reader) { r ->
                if (r.readInt() == TlIds.TOP_PEER_CATEGORY_PEERS) {
                    r.readInt() // category ctor (no fields)
                    r.readInt() // count
                    readVector(r) { tp ->
                        if (tp.readInt() == TlIds.TOP_PEER) {
                            peerIds += parsePeer(tp)
                            tp.readDouble() // rating
                        }
                    }
                }
            }
            val chats = readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
            val users = readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }
            val hits = peerIds.distinctBy { it.key }.mapNotNull { ref ->
                buildPeerSearchHit(ref, users, chats, isGlobalResult = false)
            }
            hits to users
        }.getOrDefault(emptyList<PeerSearchHit>() to emptyMap())
    }

    fun parseContactsFound(data: ByteArray): GlobalSearchPeerResults {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.CONTACTS_FOUND) {
                return GlobalSearchPeerResults(emptyList(), emptyList(), emptyMap(), emptyMap())
            }
            val myPeers = readVector(reader) { parsePeer(it) }
            val globalPeers = readVector(reader) { parsePeer(it) }
            val chats = readVector(reader) { parseCachedChat(it) }.filterNotNull().associateBy { it.id }
            val users = readVector(reader) { parseCachedUser(it) }.filterNotNull().associateBy { it.id }

            val myHits = myPeers.distinctBy { it.key }.mapNotNull { ref ->
                buildPeerSearchHit(ref, users, chats, isGlobalResult = false)
            }
            val myKeys = myHits.map { it.peer.key }.toSet()
            val globalHits = globalPeers.distinctBy { it.key }
                .filterNot { it.key in myKeys }
                .mapNotNull { ref -> buildPeerSearchHit(ref, users, chats, isGlobalResult = true) }

            GlobalSearchPeerResults(
                myResults = myHits,
                globalResults = globalHits,
                users = users,
                chats = chats,
            )
        }.getOrDefault(GlobalSearchPeerResults(emptyList(), emptyList(), emptyMap(), emptyMap()))
    }

    private fun buildPeerSearchHit(
        rawPeer: TelegramPeerRef,
        users: Map<Long, CachedUser>,
        chats: Map<Long, CachedChat>,
        isGlobalResult: Boolean,
    ): PeerSearchHit? {
        return when (rawPeer.kind) {
            PeerKind.USER -> {
                val u = users[rawPeer.id] ?: return null
                val sub = u.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                    ?: u.phone?.takeIf { it.isNotBlank() }?.let { "+$it" }
                    ?: ""
                val nowSec = (System.currentTimeMillis() / 1000L).toInt()
                PeerSearchHit(
                    peer = u.peerRef,
                    title = u.displayName,
                    subtitle = sub,
                    initials = u.initials,
                    avatarColorIndex = avatarColorIndexFor(u.id),
                    photoId = u.photoId,
                    isVerified = u.isVerified,
                    isOnline = (u.presence as? UserPresence.Online)?.let { it.expiresAt > nowSec } ?: false,
                    isGlobalResult = isGlobalResult,
                )
            }

            PeerKind.CHAT, PeerKind.CHANNEL -> {
                val c = chats[rawPeer.id] ?: return null
                val sub = buildString {
                    c.username?.takeIf { it.isNotBlank() }?.let { append("@$it") }
                    c.participantsCount?.takeIf { it > 0 }?.let { cnt ->
                        if (isNotEmpty()) append(" · ")
                        append("$cnt")
                    }
                }
                PeerSearchHit(
                    peer = c.peerRef,
                    title = c.title,
                    subtitle = sub,
                    initials = c.initials,
                    avatarColorIndex = avatarColorIndexFor(c.id),
                    photoId = c.photoId,
                    isVerified = c.isVerified,
                    isGlobalResult = isGlobalResult,
                    isGroup = c.isGroup,
                    isChannel = c.isChannel,
                )
            }
        }
    }

    fun parsePeerNotifySettings(data: ByteArray): TelegramPeerNotifyState {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.PEER_NOTIFY_SETTINGS) return TelegramPeerNotifyState()
            val flags = reader.readInt()
            val showPreviews = if ((flags and (1 shl 0)) != 0) reader.readBool() else true
            val silent = if ((flags and (1 shl 1)) != 0) reader.readBool() else false
            val muteUntil = if ((flags and (1 shl 2)) != 0) reader.readInt() else 0
            TelegramPeerNotifyState(
                showPreviews = showPreviews,
                silent = silent,
                muteUntil = muteUntil,
            )
        }.getOrDefault(TelegramPeerNotifyState())
    }

    fun parseFeaturedStickers(data: ByteArray): List<CoveredStickerSet> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_FEATURED_STICKERS) return emptyList()
            reader.readInt() // flags
            reader.readLong() // hash
            reader.readInt() // count
            val sets = readVector(reader) { parseCoveredStickerSet(it) }.filterNotNull()
            val unreadIds = runCatching {
                if (reader.readInt() == TlIds.VECTOR) {
                    val c = max(0, reader.readInt())
                    List(c) { reader.readLong() }.toSet()
                } else emptySet()
            }.getOrDefault(emptySet())
            sets.map { it.copy(isUnread = it.summary.id in unreadIds) }
        }.getOrDefault(emptyList())
    }

    fun parseFoundStickerSets(data: ByteArray): List<CoveredStickerSet> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_FOUND_STICKER_SETS) return emptyList()
            reader.readLong() // hash
            readVector(reader) { parseCoveredStickerSet(it) }.filterNotNull()
        }.getOrDefault(emptyList())
    }

    private fun parseCoveredStickerSet(reader: TlReader): CoveredStickerSet? {
        return when (reader.readInt()) {
            TlIds.STICKER_SET_COVERED -> {
                val summary = parseStickerSetHeader(reader) ?: return null
                val cover = parseDocumentToStickerItem(reader, summary)
                CoveredStickerSet(summary = summary, covers = listOfNotNull(cover))
            }

            TlIds.STICKER_SET_MULTI_COVERED -> {
                val summary = parseStickerSetHeader(reader) ?: return null
                val covers = readVector(reader) { parseDocumentToStickerItem(it, summary) }.filterNotNull()
                CoveredStickerSet(summary = summary, covers = covers)
            }

            TlIds.STICKER_SET_FULL_COVERED -> {
                val summary = parseStickerSetHeader(reader) ?: return null
                readVector(reader) { r ->
                    r.readInt() // stickerPack ctor
                    r.readString() // emoticon
                    val docCount = if (r.readInt() == TlIds.VECTOR) max(0, r.readInt()) else 0
                    repeat(docCount) { r.readLong() }
                }
                readVector(reader) { r ->
                    r.readInt() // stickerKeyword ctor
                    r.readLong()
                    val kwCount = if (r.readInt() == TlIds.VECTOR) max(0, r.readInt()) else 0
                    repeat(kwCount) { r.readString() }
                }
                val covers = readVector(reader) { parseDocumentToStickerItem(it, summary) }.filterNotNull()
                CoveredStickerSet(summary = summary, covers = covers)
            }

            TlIds.STICKER_SET_NO_COVERED -> {
                val summary = parseStickerSetHeader(reader) ?: return null
                CoveredStickerSet(summary = summary, covers = emptyList())
            }

            else -> null
        }
    }

    private fun parseDocumentToStickerItem(
        reader: TlReader,
        summary: StickerSetSummary? = null,
    ): StickerItem? {
        val doc = parseDocumentPlaceholder(reader)
        val ref = doc.documentRef ?: return null
        val mime = doc.mimeType ?: "image/webp"
        return StickerItem(
            documentRef = ref,
            emoji = doc.stickerEmoji ?: "✨",
            mimeType = mime,
            isAnimatedTgs = mime.equals("application/x-tgsticker", ignoreCase = true),
            isVideoWebm = mime.equals("video/webm", ignoreCase = true),
            stickerSetRef = doc.stickerSetRef ?: summary?.let {
                InputStickerSetRef(id = it.id, accessHash = it.accessHash, shortName = it.shortName)
            },
        )
    }

    fun parseRecentStickers(data: ByteArray): List<StickerItem> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_RECENT_STICKERS) return emptyList()
            reader.readLong() // hash
            readVector(reader) { r ->
                r.readInt()
                r.readString()
                val docCount = if (r.readInt() == TlIds.VECTOR) max(0, r.readInt()) else 0
                repeat(docCount) { r.readLong() }
            }
            readVector(reader) { parseDocumentToStickerItem(it) }.filterNotNull()
        }.getOrDefault(emptyList())
    }

    fun parseFavedStickers(data: ByteArray): List<StickerItem> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_FAVED_STICKERS) return emptyList()
            reader.readLong() // hash
            readVector(reader) { r ->
                r.readInt()
                r.readString()
                val docCount = if (r.readInt() == TlIds.VECTOR) max(0, r.readInt()) else 0
                repeat(docCount) { r.readLong() }
            }
            readVector(reader) { parseDocumentToStickerItem(it) }.filterNotNull()
        }.getOrDefault(emptyList())
    }

    fun parseSavedGifs(data: ByteArray): List<SavedGifItem> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_SAVED_GIFS) return emptyList()
            reader.readLong() // hash
            readVector(reader) { r ->
                val doc = parseDocumentPlaceholder(r)
                val ref = doc.documentRef ?: return@readVector null
                SavedGifItem(
                    documentRef = ref,
                    mimeType = doc.mimeType ?: "video/mp4",
                    width = doc.width ?: 200,
                    height = doc.height ?: 200,
                )
            }.filterNotNull()
        }.getOrDefault(emptyList())
    }

    fun parseInlineGifResults(data: ByteArray): Pair<List<InlineGifResultItem>, String?> {
        return runCatching {
            val reader = TlReader(data)
            if (reader.readInt() != TlIds.MESSAGES_BOT_RESULTS) return emptyList<InlineGifResultItem>() to null
            val flags = reader.readInt()
            val queryId = reader.readLong()
            val nextOffset = if ((flags and (1 shl 1)) != 0) reader.readString() else null
            if ((flags and (1 shl 2)) != 0) skipInlineBotSwitchPm(reader)
            if ((flags and (1 shl 3)) != 0) skipInlineBotWebView(reader)

            val results = readVector(reader) { r ->
                when (r.readInt()) {
                    TlIds.BOT_INLINE_MEDIA_RESULT -> {
                        val rFlags = r.readInt()
                        val id = r.readString()
                        val type = r.readString()
                        if ((rFlags and (1 shl 0)) != 0) parsePhotoDetails(r) // photo
                        val doc = if ((rFlags and (1 shl 1)) != 0) parseDocumentPlaceholder(r) else null
                        val title = if ((rFlags and (1 shl 2)) != 0) r.readString() else null
                        if ((rFlags and (1 shl 3)) != 0) r.readString() // description
                        skipBotInlineMessage(r)
                        if (doc?.documentRef != null && (type.equals("gif", true) || type.equals("mpeg4_gif", true) || doc.isGif)) {
                            InlineGifResultItem(
                                queryId = queryId,
                                resultId = id,
                                documentRef = doc.documentRef,
                                mimeType = doc.mimeType ?: "video/mp4",
                                title = title,
                            )
                        } else null
                    }

                    TlIds.BOT_INLINE_RESULT -> {
                        val rFlags = r.readInt()
                        r.readString() // id
                        r.readString() // type
                        if ((rFlags and (1 shl 1)) != 0) r.readString() // title
                        if ((rFlags and (1 shl 2)) != 0) r.readString() // description
                        if ((rFlags and (1 shl 3)) != 0) r.readString() // url
                        if ((rFlags and (1 shl 4)) != 0) skipWebDocument(r) // thumb
                        if ((rFlags and (1 shl 5)) != 0) skipWebDocument(r) // content
                        skipBotInlineMessage(r)
                        null
                    }

                    else -> null
                }
            }.filterNotNull()

            results to nextOffset
        }.getOrDefault(emptyList<InlineGifResultItem>() to null)
    }

    private fun skipInlineBotSwitchPm(reader: TlReader) {
        reader.readInt() // inlineBotSwitchPM#3c20629f
        reader.readString() // text
        reader.readString() // start_param
    }

    private fun skipInlineBotWebView(reader: TlReader) {
        reader.readInt() // inlineBotWebView#b57295d5
        reader.readString() // text
        reader.readString() // url
    }

    private fun skipWebDocument(reader: TlReader) {
        when (reader.readInt()) {
            0x1c570ed1 -> { // webDocument
                reader.readString()
                reader.readLong()
                reader.readString()
                reader.readInt()
                readVector(reader) { skipDocAttr(it) }
            }
            0xf9c8bcc6.toInt() -> { // webDocumentNoProxy
                reader.readString()
                reader.readInt()
                reader.readString()
                readVector(reader) { skipDocAttr(it) }
            }
            else -> Unit
        }
    }

    private fun skipDocAttr(r: TlReader) {
        when (r.readInt()) {
            0x15590068 -> r.readString()
            0x6c37c15c -> { r.readInt(); r.readInt() }
            0x11b58939 -> Unit
            0x0ef02ce6, 0xd38ff1c2.toInt() -> {
                val f = r.readInt(); r.readDouble(); r.readInt(); r.readInt()
                if ((f and (1 shl 2)) != 0) r.readInt()
                if ((f and (1 shl 4)) != 0) r.readDouble()
                if ((f and (1 shl 5)) != 0) r.readString()
            }
            else -> Unit
        }
    }

    private fun skipBotInlineMessage(reader: TlReader) {
        when (reader.readInt()) {
            0x764cf810 -> { // botInlineMessageMediaAuto
                val f = reader.readInt()
                if ((f and (1 shl 0)) != 0) Unit
                reader.readString() // message
                if ((f and (1 shl 1)) != 0) readVector(reader) { parseMessageEntity(it) }
                if ((f and (1 shl 2)) != 0) skipReplyMarkup(reader)
            }
            0x8c7f65e2.toInt() -> { // botInlineMessageText
                val f = reader.readInt()
                reader.readString()
                if ((f and (1 shl 1)) != 0) readVector(reader) { parseMessageEntity(it) }
                if ((f and (1 shl 2)) != 0) skipReplyMarkup(reader)
            }
            0xb722de65.toInt() -> { // botInlineMessageMediaGeo
                val f = reader.readInt()
                parseGeoPoint(reader)
                if ((f and (1 shl 0)) != 0) rReadGeoExtras(f, reader)
                if ((f and (1 shl 2)) != 0) skipReplyMarkup(reader)
            }
            0x18d1cdc2 -> { // botInlineMessageMediaVenue
                val f = reader.readInt()
                parseGeoPoint(reader)
                reader.readString(); reader.readString(); reader.readString(); reader.readString(); reader.readString()
                if ((f and (1 shl 2)) != 0) skipReplyMarkup(reader)
            }
            0x35edb4d4 -> { // botInlineMessageMediaContact
                val f = reader.readInt()
                reader.readString(); reader.readString(); reader.readString(); reader.readString()
                if ((f and (1 shl 2)) != 0) skipReplyMarkup(reader)
            }
            else -> Unit
        }
    }

    private fun rReadGeoExtras(f: Int, reader: TlReader) {
        if ((f and (1 shl 0)) != 0) reader.readInt()
        if ((f and (1 shl 1)) != 0) reader.readInt()
        if ((f and (1 shl 3)) != 0) reader.readInt()
    }
}
