package com.example.services.telegram

import android.net.Uri

enum class PeerKind {
    USER,
    CHAT,
    CHANNEL,
}

data class TelegramPeerRef(
    val kind: PeerKind,
    val id: Long,
    val accessHash: Long = 0L,
) {
    val key: String get() = "${kind.name}:$id"
}

sealed interface UserPresence {
    data class Online(val expiresAt: Int) : UserPresence
    data class Offline(val wasOnline: Int) : UserPresence
    data object Recently : UserPresence
    data object LastWeek : UserPresence
    data object LastMonth : UserPresence
    data object Unknown : UserPresence
}

data class CachedUser(
    val id: Long,
    val accessHash: Long,
    val firstName: String,
    val lastName: String?,
    val username: String?,
    val phone: String?,
    val isSelf: Boolean = false,
    val isContact: Boolean = false,
    val isBot: Boolean = false,
    val isVerified: Boolean = false,
    val photoId: Long? = null,
    val presence: UserPresence = UserPresence.Unknown,
) {
    val peerRef: TelegramPeerRef get() = TelegramPeerRef(PeerKind.USER, id, accessHash)

    val displayName: String
        get() = listOfNotNull(firstName.takeIf { it.isNotBlank() }, lastName?.takeIf { it.isNotBlank() })
            .joinToString(" ")
            .ifBlank { username?.let { "@$it" } ?: "User $id" }

    val initials: String
        get() = computeInitials(displayName)
}

data class CachedChat(
    val id: Long,
    val accessHash: Long = 0L,
    val title: String,
    val isChannel: Boolean = false,
    val isSupergroup: Boolean = false,
    val isVerified: Boolean = false,
    val participantsCount: Int? = null,
    val username: String? = null,
    val photoId: Long? = null,
    val isCreator: Boolean = false,
    val left: Boolean = false,
    val adminRights: ChatAdminRights? = null,
    val bannedRights: ChatBannedRights? = null,
    val defaultBannedRights: ChatBannedRights? = null,
    val slowmodeEnabled: Boolean = false,
) {
    val peerRef: TelegramPeerRef
        get() = TelegramPeerRef(
            kind = if (isChannel || isSupergroup) PeerKind.CHANNEL else PeerKind.CHAT,
            id = id,
            accessHash = accessHash,
        )

    val isBroadcastChannel: Boolean get() = isChannel && !isSupergroup
    val isGroup: Boolean get() = !isChannel || isSupergroup
    val initials: String get() = computeInitials(title)
}

enum class BuiltinFolderKind {
    ALL,
    PERSONAL,
    GROUPS,
    CHANNELS,
    CUSTOM,
}

data class ChatFolder(
    val id: Int,
    val title: String,
    val kind: BuiltinFolderKind = BuiltinFolderKind.CUSTOM,
    val includeContacts: Boolean = false,
    val includeNonContacts: Boolean = false,
    val includeGroups: Boolean = false,
    val includeBroadcasts: Boolean = false,
    val includeBots: Boolean = false,
    val excludeMuted: Boolean = false,
    val excludeRead: Boolean = false,
    val excludeArchived: Boolean = true,
    val includePeerKeys: Set<String> = emptySet(),
    val excludePeerKeys: Set<String> = emptySet(),
    val pinnedPeerKeys: Set<String> = emptySet(),
) {
    fun matches(dialog: DialogItem, usersCache: Map<Long, CachedUser>): Boolean {
        if (dialog.archived && excludeArchived) return false
        return when (kind) {
            BuiltinFolderKind.ALL -> !dialog.archived
            BuiltinFolderKind.PERSONAL -> !dialog.archived && dialog.peer.kind == PeerKind.USER
            BuiltinFolderKind.GROUPS -> !dialog.archived && dialog.isGroup
            BuiltinFolderKind.CHANNELS -> !dialog.archived && dialog.isChannel && !dialog.isGroup
            BuiltinFolderKind.CUSTOM -> {
                if (dialog.peer.key in excludePeerKeys) return false
                if (dialog.peer.key in includePeerKeys || dialog.peer.key in pinnedPeerKeys) return true
                if (excludeMuted && dialog.muted) return false
                if (excludeRead && dialog.unreadCount == 0 && !dialog.unreadMark) return false
                when {
                    dialog.peer.kind == PeerKind.USER -> {
                        val user = usersCache[dialog.peer.id]
                        when {
                            user?.isBot == true -> includeBots
                            user?.isContact == true -> includeContacts
                            else -> includeNonContacts
                        }
                    }
                    dialog.isGroup -> includeGroups
                    dialog.isChannel -> includeBroadcasts
                    else -> false
                }
            }
        }
    }
}

data class DialogItem(
    val peer: TelegramPeerRef,
    val title: String,
    val initials: String,
    val avatarColorIndex: Int,
    val isVerified: Boolean = false,
    val isOnline: Boolean = false,
    val presence: UserPresence = UserPresence.Unknown,
    val photoId: Long? = null,
    val topMessageId: Int = 0,
    val lastMessagePreview: String = "",
    val lastMessageDate: Int = 0,
    val lastMessageOutgoing: Boolean = false,
    val lastMessageRead: Boolean = false,
    val unreadCount: Int = 0,
    val unreadMark: Boolean = false,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val archived: Boolean = false,
    val readInboxMaxId: Int = 0,
    val readOutboxMaxId: Int = 0,
    val isGroup: Boolean = false,
    val isChannel: Boolean = false,
    val participantsCount: Int? = null,
    val folderId: Int = 0,
    val isCreator: Boolean = false,
    val left: Boolean = false,
    val adminRights: ChatAdminRights? = null,
    val bannedRights: ChatBannedRights? = null,
    val defaultBannedRights: ChatBannedRights? = null,
    val username: String? = null,
    val slowmodeEnabled: Boolean = false,
) {
    val chatKey: String get() = peer.key
    val isBroadcastChannel: Boolean get() = isChannel && !isGroup
    val isSupergroup: Boolean get() = isChannel && isGroup
    val isBasicGroup: Boolean get() = !isChannel && isGroup
}

enum class MessageEntityType {
    BOLD,
    ITALIC,
    CODE,
    PRE,
    URL,
    TEXT_URL,
    MENTION,
    HASHTAG,
    UNDERLINE,
    STRIKE,
}

data class MessageEntitySpan(
    val type: MessageEntityType,
    val offset: Int,
    val length: Int,
    val url: String? = null,
)

enum class MediaKind {
    PHOTO,
    VIDEO,
    GIF,
    VIDEO_NOTE,
    VOICE,
    AUDIO,
    FILE,
    STICKER,
    POLL,
    LOCATION,
    CONTACT,
    WEBPAGE,
}

data class TelegramPhotoRef(
    val id: Long,
    val accessHash: Long,
    val fileReference: ByteArray,
    val dcId: Int,
    val largestThumbType: String = "x",
    val strippedThumbJpeg: ByteArray? = null,
) {
    val cacheKey: String get() = "photo_${id}_$largestThumbType"
}

data class TelegramDocumentRef(
    val id: Long,
    val accessHash: Long,
    val fileReference: ByteArray,
    val dcId: Int,
    val thumbType: String? = null,
    val strippedThumbJpeg: ByteArray? = null,
) {
    val cacheKey: String get() = "doc_$id"
    val thumbCacheKey: String? get() = thumbType?.let { "doc_thumb_${id}_$it" }
}

data class WebPagePreview(
    val url: String,
    val displayUrl: String,
    val siteName: String?,
    val title: String?,
    val description: String?,
    val photoRef: TelegramPhotoRef? = null,
)

data class GeoLocationInfo(
    val latitude: Double,
    val longitude: Double,
    val title: String? = null,
    val address: String? = null,
)

data class ContactCardInfo(
    val phoneNumber: String,
    val firstName: String,
    val lastName: String,
    val userId: Long = 0L,
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank { phoneNumber }
}

data class MediaPlaceholder(
    val kind: MediaKind,
    val title: String? = null,
    val mimeType: String? = null,
    val durationSeconds: Int? = null,
    val fileSizeBytes: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val stickerEmoji: String? = null,
    val isAnimatedSticker: Boolean = false,
    val isVideoSticker: Boolean = false,
    val isRoundVideo: Boolean = false,
    val isGif: Boolean = false,
    val isVoice: Boolean = false,
    val waveformBars: List<Float> = emptyList(),
    val photoRef: TelegramPhotoRef? = null,
    val documentRef: TelegramDocumentRef? = null,
    val webPage: WebPagePreview? = null,
    val location: GeoLocationInfo? = null,
    val contact: ContactCardInfo? = null,
    val localPreviewPath: String? = null,
    val poll: PollData? = null,
    val stickerSetRef: InputStickerSetRef? = null,
)

data class ForwardInfo(
    val fromName: String,
    val date: Int,
)

data class ReactionCountItem(
    val emoji: String,
    val count: Int,
    val chosenByMe: Boolean = false,
)

data class ChatMessage(
    val id: Int,
    val peerKey: String,
    val senderId: Long? = null,
    val senderName: String? = null,
    val isOutgoing: Boolean = false,
    val date: Int = 0,
    val text: String = "",
    val entities: List<MessageEntitySpan> = emptyList(),
    val media: MediaPlaceholder? = null,
    val replyToMsgId: Int? = null,
    val forwardInfo: ForwardInfo? = null,
    val groupedId: Long? = null,
    val isEdited: Boolean = false,
    val isPinned: Boolean = false,
    val isService: Boolean = false,
    val reactions: List<ReactionCountItem> = emptyList(),
    val isRead: Boolean = false,
    val isPending: Boolean = false,
    val randomId: Long = 0L,
    val viewsCount: Int? = null,
    val forwardsCount: Int? = null,
    val repliesCount: Int? = null,
    val repliesChannelId: Long? = null,
    val postAuthor: String? = null,
) {
    fun previewSummary(): String {
        val mediaTag = when (media?.kind) {
            MediaKind.PHOTO -> "📷 Photo"
            MediaKind.VIDEO -> "🎬 Video"
            MediaKind.GIF -> "🎞️ GIF"
            MediaKind.VIDEO_NOTE -> "⭕ Video message"
            MediaKind.VOICE -> "🎤 Voice message"
            MediaKind.AUDIO -> "🎵 ${media.title ?: "Audio"}"
            MediaKind.FILE -> "📎 ${media.title ?: "File"}"
            MediaKind.STICKER -> "${media.stickerEmoji ?: "✨"} Sticker"
            MediaKind.POLL -> "📊 ${media.title ?: "Poll"}"
            MediaKind.LOCATION -> "📍 ${media.location?.title ?: "Location"}"
            MediaKind.CONTACT -> "👤 ${media.contact?.fullName ?: media.title ?: "Contact"}"
            MediaKind.WEBPAGE -> null
            null -> null
        }
        return when {
            mediaTag != null && text.isNotBlank() -> "$mediaTag · $text"
            mediaTag != null -> mediaTag
            else -> text.replace('\n', ' ')
        }
    }
}

data class DialogsPage(
    val dialogs: List<DialogItem>,
    val users: Map<Long, CachedUser>,
    val chats: Map<Long, CachedChat>,
    val messagesByPeer: Map<String, ChatMessage>,
    val hasMore: Boolean,
)

data class MessagesPage(
    val messages: List<ChatMessage>,
    val users: Map<Long, CachedUser>,
    val chats: Map<Long, CachedChat>,
    val hasMore: Boolean,
    val totalCount: Int? = null,
    val nextRate: Int? = null,
)

enum class ConnectionBannerState {
    CONNECTED,
    CONNECTING,
    RECONNECTING,
    OFFLINE,
}

sealed interface RealtimeTelegramEvent {
    data class NewMessage(
        val message: ChatMessage,
        val users: Map<Long, CachedUser> = emptyMap(),
        val chats: Map<Long, CachedChat> = emptyMap(),
    ) : RealtimeTelegramEvent

    data class EditedMessage(val message: ChatMessage) : RealtimeTelegramEvent
    data class DeletedMessages(val peerKey: String?, val messageIds: List<Int>) : RealtimeTelegramEvent
    data class ReadInbox(val peerKey: String, val maxId: Int, val stillUnreadCount: Int) : RealtimeTelegramEvent
    data class ReadOutbox(val peerKey: String, val maxId: Int) : RealtimeTelegramEvent
    data class UserStatusChanged(val userId: Long, val presence: UserPresence) : RealtimeTelegramEvent
    data class UserTyping(val peerKey: String, val userId: Long) : RealtimeTelegramEvent
    data class MessageReactionsUpdated(
        val peerKey: String,
        val msgId: Int,
        val reactions: List<ReactionCountItem>,
    ) : RealtimeTelegramEvent

    data class DialogPinnedChanged(val peerKey: String, val pinned: Boolean) : RealtimeTelegramEvent
    data class MessagePollUpdated(
        val pollId: Long,
        val poll: PollData?,
        val results: PollData,
    ) : RealtimeTelegramEvent
}

// --- Media Attachment, Upload & Sticker Models ---

enum class DraftAttachmentKind {
    PHOTO,
    VIDEO,
    FILE,
    VOICE,
    STICKER,
}

data class DraftAttachmentItem(
    val localId: String,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: DraftAttachmentKind,
    val width: Int = 0,
    val height: Int = 0,
    val durationSeconds: Int = 0,
)

enum class UploadTaskStatus {
    QUEUED,
    UPLOADING,
    COMPLETED,
    FAILED,
    CANCELED,
}

data class UploadProgressItem(
    val id: String,
    val peerKey: String,
    val displayName: String,
    val kind: DraftAttachmentKind,
    val progress: Float = 0f,
    val status: UploadTaskStatus = UploadTaskStatus.QUEUED,
    val errorCode: TelegramErrorCode? = null,
    val errorMessage: String? = null,
    val canRetry: Boolean = false,
)

data class MediaTransferState(
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val localFilePath: String? = null,
    val error: String? = null,
)

data class InputStickerSetRef(
    val id: Long? = null,
    val accessHash: Long = 0L,
    val shortName: String? = null,
)

data class StickerSetSummary(
    val id: Long,
    val accessHash: Long,
    val title: String,
    val shortName: String,
    val count: Int,
    val isAnimated: Boolean = false,
    val isArchived: Boolean = false,
    val isInstalled: Boolean = true,
)

data class StickerItem(
    val documentRef: TelegramDocumentRef,
    val emoji: String,
    val mimeType: String,
    val isAnimatedTgs: Boolean,
    val isVideoWebm: Boolean,
    val stickerSetRef: InputStickerSetRef? = null,
)

data class StickerSetPack(
    val summary: StickerSetSummary,
    val stickers: List<StickerItem>,
)

data class CoveredStickerSet(
    val summary: StickerSetSummary,
    val covers: List<StickerItem>,
    val isUnread: Boolean = false,
)

data class SavedGifItem(
    val documentRef: TelegramDocumentRef,
    val mimeType: String,
    val width: Int = 200,
    val height: Int = 200,
)

data class InlineGifResultItem(
    val queryId: Long,
    val resultId: String,
    val documentRef: TelegramDocumentRef?,
    val mimeType: String,
    val title: String?,
)

enum class GlobalSearchFilter {
    ALL,
    CHATS,
    MEDIA,
    LINKS,
    FILES,
    MUSIC,
    VOICE,
}

data class PeerSearchHit(
    val peer: TelegramPeerRef,
    val title: String,
    val subtitle: String,
    val initials: String,
    val avatarColorIndex: Int,
    val photoId: Long? = null,
    val isVerified: Boolean = false,
    val isOnline: Boolean = false,
    val isGlobalResult: Boolean = false,
    val isGroup: Boolean = false,
    val isChannel: Boolean = false,
)

data class GlobalSearchPeerResults(
    val myResults: List<PeerSearchHit>,
    val globalResults: List<PeerSearchHit>,
    val users: Map<Long, CachedUser>,
    val chats: Map<Long, CachedChat>,
)

data class TelegramPeerNotifyState(
    val showPreviews: Boolean = true,
    val silent: Boolean = false,
    val muteUntil: Int = 0,
) {
    fun isMutedNow(nowEpochSec: Int = (System.currentTimeMillis() / 1000L).toInt()): Boolean =
        muteUntil > nowEpochSec || muteUntil == Int.MAX_VALUE
}

// --- Channels, Admin Permissions, Banned/Restricted, Admin Log, Pinned & Polls ---

data class ChatAdminRights(
    val changeInfo: Boolean = false,
    val postMessages: Boolean = false,
    val editMessages: Boolean = false,
    val deleteMessages: Boolean = false,
    val banUsers: Boolean = false,
    val inviteUsers: Boolean = false,
    val pinMessages: Boolean = false,
    val addAdmins: Boolean = false,
    val anonymous: Boolean = false,
    val manageCall: Boolean = false,
    val manageTopics: Boolean = false,
) {
    fun toFlags(): Int {
        var f = 0
        if (changeInfo) f = f or (1 shl 0)
        if (postMessages) f = f or (1 shl 1)
        if (editMessages) f = f or (1 shl 2)
        if (deleteMessages) f = f or (1 shl 3)
        if (banUsers) f = f or (1 shl 4)
        if (inviteUsers) f = f or (1 shl 5)
        if (pinMessages) f = f or (1 shl 7)
        if (addAdmins) f = f or (1 shl 9)
        if (anonymous) f = f or (1 shl 10)
        if (manageCall) f = f or (1 shl 11)
        if (manageTopics) f = f or (1 shl 13)
        return f
    }

    val hasAnyRight: Boolean
        get() = toFlags() != 0

    companion object {
        fun fromFlags(flags: Int): ChatAdminRights = ChatAdminRights(
            changeInfo = (flags and (1 shl 0)) != 0,
            postMessages = (flags and (1 shl 1)) != 0,
            editMessages = (flags and (1 shl 2)) != 0,
            deleteMessages = (flags and (1 shl 3)) != 0,
            banUsers = (flags and (1 shl 4)) != 0,
            inviteUsers = (flags and (1 shl 5)) != 0,
            pinMessages = (flags and (1 shl 7)) != 0,
            addAdmins = (flags and (1 shl 9)) != 0,
            anonymous = (flags and (1 shl 10)) != 0,
            manageCall = (flags and (1 shl 11)) != 0,
            manageTopics = (flags and (1 shl 13)) != 0,
        )

        fun defaultForNewAdmin(isChannel: Boolean): ChatAdminRights = ChatAdminRights(
            changeInfo = true,
            postMessages = isChannel,
            editMessages = isChannel,
            deleteMessages = true,
            banUsers = true,
            inviteUsers = true,
            pinMessages = !isChannel,
            manageCall = !isChannel,
            addAdmins = false,
        )
    }
}

/**
 * Telegram stores "denied/banned" bits (1 = banned, 0 = allowed).
 * UI toggles use `can*` = !denied for clarity.
 */
data class ChatBannedRights(
    val viewMessagesDenied: Boolean = false,
    val sendMessagesDenied: Boolean = false,
    val sendMediaDenied: Boolean = false,
    val sendStickersDenied: Boolean = false,
    val sendGifsDenied: Boolean = false,
    val embedLinksDenied: Boolean = false,
    val sendPollsDenied: Boolean = false,
    val changeInfoDenied: Boolean = false,
    val inviteUsersDenied: Boolean = false,
    val pinMessagesDenied: Boolean = false,
    val untilDate: Int = 0,
) {
    fun toFlags(): Int {
        var f = 0
        if (viewMessagesDenied) f = f or (1 shl 0)
        if (sendMessagesDenied) f = f or (1 shl 1)
        if (sendMediaDenied) {
            f = f or (1 shl 2) or (1 shl 19) or (1 shl 20) or (1 shl 21) or (1 shl 22) or (1 shl 23) or (1 shl 24)
        }
        if (sendStickersDenied) f = f or (1 shl 3) or (1 shl 5) or (1 shl 6)
        if (sendGifsDenied) f = f or (1 shl 4)
        if (embedLinksDenied) f = f or (1 shl 7)
        if (sendPollsDenied) f = f or (1 shl 8)
        if (changeInfoDenied) f = f or (1 shl 10)
        if (inviteUsersDenied) f = f or (1 shl 15)
        if (pinMessagesDenied) f = f or (1 shl 17)
        return f
    }

    companion object {
        fun fromFlags(flags: Int, untilDate: Int = 0): ChatBannedRights = ChatBannedRights(
            viewMessagesDenied = (flags and (1 shl 0)) != 0,
            sendMessagesDenied = (flags and (1 shl 1)) != 0,
            sendMediaDenied = (flags and (1 shl 2)) != 0,
            sendStickersDenied = (flags and (1 shl 3)) != 0,
            sendGifsDenied = (flags and (1 shl 4)) != 0,
            embedLinksDenied = (flags and (1 shl 7)) != 0,
            sendPollsDenied = (flags and (1 shl 8)) != 0,
            changeInfoDenied = (flags and (1 shl 10)) != 0,
            inviteUsersDenied = (flags and (1 shl 15)) != 0,
            pinMessagesDenied = (flags and (1 shl 17)) != 0,
            untilDate = untilDate,
        )

        fun fullBan(): ChatBannedRights = ChatBannedRights(viewMessagesDenied = true)
        fun unban(): ChatBannedRights = ChatBannedRights()
    }
}

enum class ParticipantRole {
    CREATOR,
    ADMIN,
    MEMBER,
    RESTRICTED,
    BANNED,
    LEFT,
}

data class ChannelParticipantItem(
    val user: CachedUser,
    val role: ParticipantRole,
    val rank: String? = null,
    val adminRights: ChatAdminRights? = null,
    val bannedRights: ChatBannedRights? = null,
    val promotedByUserId: Long? = null,
    val kickedByUserId: Long? = null,
    val canEditAdmin: Boolean = false,
    val date: Int = 0,
)

data class ChannelFullInfo(
    val peerKey: String,
    val chat: CachedChat? = null,
    val about: String = "",
    val participantsCount: Int? = null,
    val adminsCount: Int? = null,
    val bannedCount: Int? = null,
    val kickedCount: Int? = null,
    val pinnedMsgId: Int? = null,
    val linkedChatId: Long? = null,
    val linkedChat: CachedChat? = null,
    val slowmodeSeconds: Int = 0,
    val slowmodeNextSendDate: Int? = null,
    val exportedInviteLink: String? = null,
    val canViewParticipants: Boolean = false,
    val canSetUsername: Boolean = false,
    val canSetStickers: Boolean = false,
    val defaultBannedRights: ChatBannedRights? = null,
    val hasParticipantsHidden: Boolean = false,
)

data class AdminLogEventItem(
    val id: Long,
    val date: Int,
    val userId: Long,
    val actorName: String,
    val actionTitle: String,
    val actionDetail: String? = null,
)

data class PollOption(
    val text: String,
    val optionBytes: ByteArray,
    val votersCount: Int = 0,
    val isChosen: Boolean = false,
    val isCorrect: Boolean = false,
) {
    val optionHex: String get() = optionBytes.joinToString("") { "%02x".format(it) }
}

data class PollData(
    val id: Long,
    val question: String,
    val options: List<PollOption>,
    val isClosed: Boolean = false,
    val isPublicVoters: Boolean = false,
    val isMultipleChoice: Boolean = false,
    val isQuiz: Boolean = false,
    val totalVoters: Int = 0,
    val solution: String? = null,
) {
    val hasVoted: Boolean get() = options.any { it.isChosen }
}

data class PollDraft(
    val question: String,
    val options: List<String>,
    val isAnonymous: Boolean = true,
    val isMultipleChoice: Boolean = false,
    val isQuiz: Boolean = false,
    val correctOptionIndex: Int? = null,
    val solution: String? = null,
)

data class DiscussionThreadState(
    val sourcePeerKey: String,
    val postMessage: ChatMessage,
    val discussionPeer: TelegramPeerRef,
    val rootMessageId: Int,
    val replyMessages: List<ChatMessage> = emptyList(),
    val users: Map<Long, CachedUser> = emptyMap(),
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val error: String? = null,
)

enum class SharedMediaTab {
    MEDIA,
    FILES,
    AUDIO,
    LINKS,
}

data class InviteCheckResult(
    val alreadyParticipant: Boolean,
    val title: String,
    val participantsCount: Int? = null,
    val isChannel: Boolean = false,
    val isBroadcast: Boolean = false,
    val about: String? = null,
    val existingChat: CachedChat? = null,
)

data class UserFullProfile(
    val user: TelegramUser,
    val about: String = "",
    val profilePhotoId: Long? = null,
    val profilePhotos: List<TelegramPhotoRef> = emptyList(),
)

data class ActiveSessionInfo(
    val hash: Long,
    val isCurrent: Boolean,
    val isOfficialApp: Boolean,
    val deviceModel: String,
    val platform: String,
    val systemVersion: String,
    val appName: String,
    val appVersion: String,
    val dateCreated: Int,
    val dateActive: Int,
    val ip: String,
    val country: String,
    val region: String,
)

fun computeInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "AF"
    }
}

fun avatarColorIndexFor(id: Long): Int = ((id xor (id ushr 16)).toInt() and 0x7FFFFFFF) % 7
