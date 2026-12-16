package com.example.ui.messenger

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.i18n.AFgramStrings
import com.example.i18n.AppLanguage
import com.example.i18n.Translations
import com.example.services.telegram.ActiveSessionInfo
import com.example.services.telegram.AdminLogEventItem
import com.example.services.telegram.AvatarCache
import com.example.services.telegram.BuiltinFolderKind
import com.example.services.telegram.CachedChat
import com.example.services.telegram.CachedUser
import com.example.services.telegram.ChannelFullInfo
import com.example.services.telegram.ChannelParticipantItem
import com.example.services.telegram.ChatAdminRights
import com.example.services.telegram.ChatBannedRights
import com.example.services.telegram.ChatFolder
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.ConnectionBannerState
import com.example.services.telegram.CoveredStickerSet
import com.example.services.telegram.DialogItem
import com.example.services.telegram.DiscussionThreadState
import com.example.services.telegram.DraftAttachmentItem
import com.example.services.telegram.DraftAttachmentKind
import com.example.services.telegram.GlobalSearchFilter
import com.example.services.telegram.GlobalSearchPeerResults
import com.example.services.telegram.InlineGifResultItem
import com.example.services.telegram.InputStickerSetRef
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.services.telegram.MediaCache
import com.example.services.telegram.MediaKind
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.NotificationHelper
import com.example.services.telegram.ParticipantRole
import com.example.services.telegram.PeerKind
import com.example.services.telegram.PeerSearchHit
import com.example.services.telegram.PollData
import com.example.services.telegram.PollDraft
import com.example.services.telegram.ReactionCountItem
import com.example.services.telegram.RealtimeTelegramEvent
import com.example.services.telegram.RecordedVoiceResult
import com.example.services.telegram.SavedGifItem
import com.example.services.telegram.SessionRepository
import com.example.services.telegram.SharedMediaTab
import com.example.services.telegram.StickerItem
import com.example.services.telegram.StickerSetPack
import com.example.services.telegram.StickerSetSummary
import com.example.services.telegram.TelegramApiException
import com.example.services.telegram.TelegramClient
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramErrorCode
import com.example.services.telegram.TelegramMessengerService
import com.example.services.telegram.TelegramPeerNotifyState
import com.example.services.telegram.TelegramPeerRef
import com.example.services.telegram.TelegramPhotoRef
import com.example.services.telegram.TelegramUser
import com.example.services.telegram.TlIds
import com.example.services.telegram.UploadProgressItem
import com.example.services.telegram.UploadTaskStatus
import com.example.services.telegram.UserFullProfile
import com.example.services.telegram.UserPresence
import com.example.services.telegram.VoiceRecorderManager
import com.example.services.telegram.VoiceRecordingUiState
import com.example.services.telegram.WebPagePreview
import com.example.services.telegram.avatarColorIndexFor
import com.example.ui.settings.AppSettings
import com.example.ui.settings.MediaCacheBreakdown
import com.example.ui.settings.WallpaperType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

sealed interface ComposerMode {
    data object Normal : ComposerMode
    data class Reply(val message: ChatMessage) : ComposerMode
    data class Edit(val message: ChatMessage) : ComposerMode
}

data class TypingNotice(
    val userId: Long,
    val senderName: String?,
    val expiresAtMs: Long,
)

data class MessengerUiState(
    val currentUser: TelegramUser? = null,
    val dialogs: List<DialogItem> = emptyList(),
    val folders: List<ChatFolder> = DefaultFolders,
    val selectedFolderId: Int = FOLDER_ID_ALL,
    val searchQuery: String = "",
    val activePeerKey: String? = null,
    val messagesByChat: Map<String, List<ChatMessage>> = emptyMap(),
    val hasMoreMessagesByChat: Map<String, Boolean> = emptyMap(),
    val usersCache: Map<Long, CachedUser> = emptyMap(),
    val chatsCache: Map<Long, CachedChat> = emptyMap(),
    val typingByChat: Map<String, TypingNotice> = emptyMap(),
    val avatarBitmaps: Map<String, Bitmap> = emptyMap(),
    val draftAttachments: List<DraftAttachmentItem> = emptyList(),
    val uploadTasks: List<UploadProgressItem> = emptyList(),
    val photoBitmaps: Map<String, Bitmap> = emptyMap(),
    val blurredThumbs: Map<String, Bitmap> = emptyMap(),
    val mediaTransfers: Map<String, MediaTransferState> = emptyMap(),
    val fullscreenMediaRequest: FullscreenMediaViewerRequest? = null,
    val stickerSets: List<StickerSetSummary> = emptyList(),
    val stickerPacksById: Map<Long, StickerSetPack> = emptyMap(),
    val isLoadingStickerSets: Boolean = false,
    val loadingStickerPackId: Long? = null,
    val webPreviewsByUrl: Map<String, WebPagePreview> = emptyMap(),
    val voiceRecording: VoiceRecordingUiState = VoiceRecordingUiState(),
    val audioPlayback: AudioPlaybackUiState = AudioPlaybackUiState(),
    val connectionState: ConnectionBannerState = ConnectionBannerState.CONNECTED,
    val isLoadingDialogs: Boolean = false,
    val isRefreshingDialogs: Boolean = false,
    val isLoadingMoreDialogs: Boolean = false,
    val hasMoreDialogs: Boolean = true,
    val dialogsError: String? = null,
    val isLoadingMessages: Boolean = false,
    val isLoadingOlderMessages: Boolean = false,
    val composerMode: ComposerMode = ComposerMode.Normal,
    val composerText: String = "",
    val isSending: Boolean = false,
    val snackbarEvent: String? = null,
    val channelFullByPeer: Map<String, ChannelFullInfo> = emptyMap(),
    val pinnedMessagesByChat: Map<String, List<ChatMessage>> = emptyMap(),
    val isLoadingPinned: Boolean = false,
    val sharedMediaByChatAndTab: Map<String, Map<SharedMediaTab, List<ChatMessage>>> = emptyMap(),
    val isLoadingSharedMedia: Boolean = false,
    val participantsByChat: Map<String, List<ChannelParticipantItem>> = emptyMap(),
    val adminsByChat: Map<String, List<ChannelParticipantItem>> = emptyMap(),
    val bannedByChat: Map<String, List<ChannelParticipantItem>> = emptyMap(),
    val isLoadingParticipants: Boolean = false,
    val adminLogByChat: Map<String, List<AdminLogEventItem>> = emptyMap(),
    val isLoadingAdminLog: Boolean = false,
    val activeDiscussion: DiscussionThreadState? = null,
    val isCreatingOrJoiningChannel: Boolean = false,
    val isCheckingUsername: Boolean = false,
    val channelUsernameAvailable: Boolean? = null,
    val appSettings: AppSettings = AppSettings(),
    val wallpaperBitmap: Bitmap? = null,
    val selfProfile: UserFullProfile? = null,
    val isLoadingProfile: Boolean = false,
    val isSavingProfile: Boolean = false,
    val usernameAvailable: Boolean? = null,
    val isCheckingSelfUsername: Boolean = false,
    val activeSessions: List<ActiveSessionInfo> = emptyList(),
    val isLoadingSessions: Boolean = false,
    val cacheBreakdown: MediaCacheBreakdown = MediaCacheBreakdown(),
    val isLoadingCache: Boolean = false,
    // Global Search
    val isGlobalSearchOpen: Boolean = false,
    val globalSearchQuery: String = "",
    val globalSearchFilter: GlobalSearchFilter = GlobalSearchFilter.ALL,
    val recentSearches: List<String> = emptyList(),
    val topPeers: List<PeerSearchHit> = emptyList(),
    val isLoadingTopPeers: Boolean = false,
    val isSearchingGlobal: Boolean = false,
    val isLoadingMoreGlobalMessages: Boolean = false,
    val globalContactResults: GlobalSearchPeerResults = GlobalSearchPeerResults(emptyList(), emptyList(), emptyMap(), emptyMap()),
    val globalMessageResults: List<ChatMessage> = emptyList(),
    val globalMessagesTotalCount: Int? = null,
    val hasMoreGlobalMessages: Boolean = false,
    val globalMessagesNextRate: Int? = null,
    // In-Chat Search
    val inChatSearchOpen: Boolean = false,
    val inChatSearchQuery: String = "",
    val inChatSearchFromPeer: TelegramPeerRef? = null,
    val inChatSearchResults: List<ChatMessage> = emptyList(),
    val inChatSearchTotalCount: Int = 0,
    val inChatSearchCurrentIndex: Int = 0,
    val isSearchingInChat: Boolean = false,
    val highlightedMessageId: Int? = null,
    // Notifications
    val scopeNotifyUsersMuted: Boolean = false,
    val scopeNotifyChatsMuted: Boolean = false,
    val scopeNotifyChannelsMuted: Boolean = false,
    val isLoadingNotifySettings: Boolean = false,
    // Stickers, GIFs & Emoji
    val featuredStickerSets: List<CoveredStickerSet> = emptyList(),
    val searchedStickerSets: List<CoveredStickerSet> = emptyList(),
    val isLoadingFeaturedStickers: Boolean = false,
    val isSearchingStickers: Boolean = false,
    val recentStickers: List<StickerItem> = emptyList(),
    val favedStickers: List<StickerItem> = emptyList(),
    val savedGifs: List<SavedGifItem> = emptyList(),
    val isLoadingSavedGifs: Boolean = false,
    val inlineGifResults: List<InlineGifResultItem> = emptyList(),
    val isSearchingInlineGifs: Boolean = false,
    val previewedStickerSet: StickerSetPack? = null,
    val isLoadingPreviewStickerSet: Boolean = false,
    val recentEmojis: List<String> = emptyList(),
) {
    val activeDialog: DialogItem?
        get() = activePeerKey?.let { key -> dialogs.firstOrNull { it.peer.key == key } }

    val activeMessages: List<ChatMessage>
        get() = activePeerKey?.let { messagesByChat[it] }.orEmpty()

    fun filteredDialogs(): List<DialogItem> {
        val folder = folders.firstOrNull { it.id == selectedFolderId }
        val query = searchQuery.trim().lowercase()
        val matching = dialogs.filter { dialog ->
            !dialog.archived &&
                matchesFolder(dialog, folder) &&
                (query.isEmpty() ||
                    dialog.title.lowercase().contains(query) ||
                    dialog.lastMessagePreview.lowercase().contains(query))
        }
        return matching.sortedWith(
            compareByDescending<DialogItem> {
                it.pinned || (folder?.pinnedPeerKeys?.contains(it.peer.key) == true)
            }.thenByDescending { it.lastMessageDate },
        )
    }

    fun unreadCountForFolder(folder: ChatFolder): Int {
        return dialogs.count { d ->
            !d.archived && matchesFolder(d, folder) && (d.unreadCount > 0 || d.unreadMark)
        }
    }

    private fun matchesFolder(dialog: DialogItem, folder: ChatFolder?): Boolean {
        if (folder == null) return true
        return when (folder.kind) {
            BuiltinFolderKind.ALL -> true
            BuiltinFolderKind.PERSONAL -> dialog.peer.kind == PeerKind.USER
            BuiltinFolderKind.GROUPS -> dialog.isGroup
            BuiltinFolderKind.CHANNELS -> dialog.isChannel && !dialog.isGroup
            BuiltinFolderKind.CUSTOM -> {
                val key = dialog.peer.key
                if (folder.excludePeerKeys.contains(key)) return false
                if (folder.includePeerKeys.contains(key) || folder.pinnedPeerKeys.contains(key)) return true
                if (folder.excludeMuted && dialog.muted) return false
                if (folder.excludeRead && dialog.unreadCount == 0 && !dialog.unreadMark) return false
                if (folder.excludeArchived && dialog.archived) return false
                val user = if (dialog.peer.kind == PeerKind.USER) usersCache[dialog.peer.id] else null
                when {
                    dialog.isChannel && !dialog.isGroup -> folder.includeBroadcasts
                    dialog.isGroup -> folder.includeGroups
                    user?.isBot == true -> folder.includeBots
                    user?.isContact == true -> folder.includeContacts
                    dialog.peer.kind == PeerKind.USER -> folder.includeNonContacts
                    else -> false
                }
            }
        }
    }

    companion object {
        const val FOLDER_ID_ALL = -1
        const val FOLDER_ID_PERSONAL = -2
        const val FOLDER_ID_GROUPS = -3
        const val FOLDER_ID_CHANNELS = -4

        val DefaultFolders: List<ChatFolder> = listOf(
            ChatFolder(id = FOLDER_ID_ALL, title = "All", kind = BuiltinFolderKind.ALL),
            ChatFolder(id = FOLDER_ID_PERSONAL, title = "Personal", kind = BuiltinFolderKind.PERSONAL),
            ChatFolder(id = FOLDER_ID_GROUPS, title = "Groups", kind = BuiltinFolderKind.GROUPS),
            ChatFolder(id = FOLDER_ID_CHANNELS, title = "Channels", kind = BuiltinFolderKind.CHANNELS),
        )
    }
}

class MessengerViewModel(application: Application) : AndroidViewModel(application) {

    private val avatarCache = AvatarCache(application.applicationContext)
    private val mediaCache = MediaCache(application.applicationContext)
    private val sessionRepository = SessionRepository(application.applicationContext)
    private val voiceRecorder = VoiceRecorderManager(application.applicationContext, mediaCache, viewModelScope)
    private val _uiState = MutableStateFlow(MessengerUiState())
    val uiState: StateFlow<MessengerUiState> = _uiState.asStateFlow()

    private var service: TelegramMessengerService? = null
    private var attachedUserId: Long? = null
    private var isAppInForeground: Boolean = true
    private var currentStrings: AFgramStrings = Translations.get(AppLanguage.ENGLISH)
    private var pendingNotificationPeer: Triple<PeerKind, Long, Long>? = null
    private val peerNotifyStateCache = ConcurrentHashMap<String, TelegramPeerNotifyState>()
    private var gifBotPeer: CachedUser? = null
    private var realtimeJob: Job? = null
    private var connectionJob: Job? = null
    private var globalSearchJob: Job? = null
    private var inChatSearchJob: Job? = null
    private var stickerSearchJob: Job? = null
    private var gifSearchJob: Job? = null
    private var highlightClearJob: Job? = null
    private var typingExpiryJobs = mutableMapOf<String, Job>()
    private val uploadJobs = ConcurrentHashMap<String, Job>()
    private val downloadJobs = ConcurrentHashMap<String, Job>()
    private val failedUploadSpecs = ConcurrentHashMap<String, RetryUploadSpec>()
    private val failedVoiceSpecs = ConcurrentHashMap<String, RetryVoiceSpec>()
    private val failedStickerSpecs = ConcurrentHashMap<String, RetryStickerSpec>()
    private val pendingWebPreviewUrls = ConcurrentHashMap.newKeySet<String>()
    private var audioPlayer: ExoPlayer? = null
    private var audioTickerJob: Job? = null
    private var pendingAutoPlayMsgId: Int? = null
    private var pendingAutoPlayCacheKey: String? = null
    private var currentAudioKind: MediaKind? = null
    private var lastTypingSentAtMs = 0L
    private val tempMsgIdCounter = AtomicInteger(-1000)

    init {
        viewModelScope.launch {
            voiceRecorder.state.collect { recState ->
                _uiState.update { it.copy(voiceRecording = recState) }
            }
        }
        viewModelScope.launch {
            sessionRepository.recentSearchesFlow.collect { recents ->
                _uiState.update { it.copy(recentSearches = recents) }
            }
        }
        viewModelScope.launch {
            sessionRepository.recentEmojisFlow.collect { emojis ->
                _uiState.update { it.copy(recentEmojis = emojis) }
            }
        }
    }

    private data class RetryUploadSpec(
        val peer: TelegramPeerRef,
        val peerKey: String,
        val drafts: List<DraftAttachmentItem>,
        val caption: String,
        val sendAsFile: Boolean,
        val replyToMsgId: Int?,
    )

    private data class RetryVoiceSpec(
        val peer: TelegramPeerRef,
        val peerKey: String,
        val voice: RecordedVoiceResult,
        val replyToMsgId: Int?,
    )

    private data class RetryStickerSpec(
        val peer: TelegramPeerRef,
        val peerKey: String,
        val sticker: StickerItem,
        val replyToMsgId: Int?,
    )

    fun attachSession(client: TelegramClient, user: TelegramUser?) {
        if (service != null && attachedUserId == user?.id && _uiState.value.dialogs.isNotEmpty()) {
            _uiState.update { it.copy(currentUser = user) }
            return
        }
        detachSession()
        attachedUserId = user?.id
        val messengerService = TelegramMessengerService(
            client = client,
            selfUserIdProvider = { _uiState.value.currentUser?.id },
        )
        service = messengerService
        _uiState.update { it.copy(currentUser = user, dialogsError = null) }

        messengerService.startRealtime()

        connectionJob = viewModelScope.launch {
            messengerService.connectionState.collect { conn ->
                _uiState.update { it.copy(connectionState = conn) }
            }
        }

        realtimeJob = viewModelScope.launch {
            messengerService.realtimeEvents.collect { event ->
                applyRealtimeEvent(event)
            }
        }

        loadInitialDialogs()
        loadDialogFilters()
        user?.let { u ->
            requestAvatar(TelegramPeerRef(PeerKind.USER, u.id, 0L), u.photoId)
        }
    }

    fun detachSession() {
        realtimeJob?.cancel()
        realtimeJob = null
        connectionJob?.cancel()
        connectionJob = null
        globalSearchJob?.cancel()
        globalSearchJob = null
        inChatSearchJob?.cancel()
        inChatSearchJob = null
        stickerSearchJob?.cancel()
        stickerSearchJob = null
        gifSearchJob?.cancel()
        gifSearchJob = null
        highlightClearJob?.cancel()
        highlightClearJob = null
        typingExpiryJobs.values.forEach { it.cancel() }
        typingExpiryJobs.clear()
        uploadJobs.values.forEach { it.cancel() }
        uploadJobs.clear()
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        failedUploadSpecs.clear()
        failedVoiceSpecs.values.forEach { it.voice.file.delete() }
        failedVoiceSpecs.clear()
        failedStickerSpecs.clear()
        pendingWebPreviewUrls.clear()
        peerNotifyStateCache.clear()
        gifBotPeer = null
        voiceRecorder.cancelRecording()
        stopAudioPlayback()
        service?.stopRealtime()
        service = null
        attachedUserId = null
        avatarCache.clearMemory()
        mediaCache.clearMemory()
        _uiState.value = MessengerUiState(
            recentSearches = _uiState.value.recentSearches,
            recentEmojis = _uiState.value.recentEmojis,
            appSettings = _uiState.value.appSettings,
        )
    }

    fun loadInitialDialogs() {
        val svc = service ?: return
        if (_uiState.value.isLoadingDialogs) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDialogs = true, dialogsError = null) }
            runCatching {
                svc.getDialogs(limit = DIALOGS_PAGE_SIZE)
            }.onSuccess { page ->
                _uiState.update { state ->
                    val mergedMessages = state.messagesByChat.toMutableMap()
                    page.messagesByPeer.forEach { (peerKey, msg) ->
                        val existing = mergedMessages[peerKey].orEmpty()
                        if (existing.none { it.id == msg.id }) {
                            mergedMessages[peerKey] = (listOf(msg) + existing)
                                .distinctBy { it.id }
                                .sortedByDescending { it.id }
                        }
                    }
                    state.copy(
                        dialogs = page.dialogs,
                        usersCache = state.usersCache + page.users,
                        chatsCache = state.chatsCache + page.chats,
                        messagesByChat = mergedMessages,
                        hasMoreDialogs = page.hasMore,
                        isLoadingDialogs = false,
                        isRefreshingDialogs = false,
                        dialogsError = null,
                    )
                }
                prefetchVisibleAvatars(page.dialogs.take(15))
                pendingNotificationPeer?.let { (kind, id, hash) ->
                    pendingNotificationPeer = null
                    openChatFromNotification(kind.name, id, hash)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingDialogs = false,
                        isRefreshingDialogs = false,
                        dialogsError = err.message ?: "Unable to load chats",
                    )
                }
            }
        }
    }

    fun refreshDialogs() {
        val svc = service ?: return
        if (_uiState.value.isRefreshingDialogs) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingDialogs = true, dialogsError = null) }
            runCatching {
                svc.getDialogs(limit = DIALOGS_PAGE_SIZE)
            }.onSuccess { page ->
                _uiState.update { state ->
                    state.copy(
                        dialogs = page.dialogs,
                        usersCache = state.usersCache + page.users,
                        chatsCache = state.chatsCache + page.chats,
                        hasMoreDialogs = page.hasMore,
                        isRefreshingDialogs = false,
                        isLoadingDialogs = false,
                    )
                }
                loadDialogFilters()
                prefetchVisibleAvatars(page.dialogs.take(15))
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRefreshingDialogs = false,
                        dialogsError = err.message,
                    )
                }
            }
        }
    }

    fun loadMoreDialogs() {
        val svc = service ?: return
        val state = _uiState.value
        if (state.isLoadingMoreDialogs || state.isLoadingDialogs || !state.hasMoreDialogs) return
        val last = state.dialogs.lastOrNull() ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreDialogs = true) }
            runCatching {
                svc.getDialogs(
                    offsetDate = last.lastMessageDate,
                    offsetId = last.topMessageId,
                    offsetPeer = last.peer,
                    limit = DIALOGS_PAGE_SIZE,
                )
            }.onSuccess { page ->
                _uiState.update { cur ->
                    val existingKeys = cur.dialogs.map { it.peer.key }.toSet()
                    val uniqueNew = page.dialogs.filterNot { it.peer.key in existingKeys }
                    cur.copy(
                        dialogs = cur.dialogs + uniqueNew,
                        usersCache = cur.usersCache + page.users,
                        chatsCache = cur.chatsCache + page.chats,
                        hasMoreDialogs = page.hasMore && uniqueNew.isNotEmpty(),
                        isLoadingMoreDialogs = false,
                    )
                }
                prefetchVisibleAvatars(page.dialogs.take(10))
            }.onFailure {
                _uiState.update { it.copy(isLoadingMoreDialogs = false) }
            }
        }
    }

    private fun loadDialogFilters() {
        val svc = service ?: return
        viewModelScope.launch {
            runCatching { svc.getDialogFilters() }
                .onSuccess { customFolders ->
                    _uiState.update { state ->
                        state.copy(folders = MessengerUiState.DefaultFolders + customFolders)
                    }
                }
        }
    }

    fun selectFolder(folderId: Int) {
        _uiState.update { it.copy(selectedFolderId = folderId) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query.take(80)) }
    }

    fun selectChat(peerKey: String) {
        val prevKey = _uiState.value.activePeerKey
        if (prevKey != peerKey) {
            voiceRecorder.cancelRecording()
            stopAudioPlayback()
            inChatSearchJob?.cancel()
            highlightClearJob?.cancel()
        }
        NotificationHelper.cancelForPeer(getApplication(), peerKey)
        _uiState.update {
            it.copy(
                activePeerKey = peerKey,
                composerMode = if (prevKey == peerKey) it.composerMode else ComposerMode.Normal,
                composerText = if (prevKey == peerKey) it.composerText else "",
                inChatSearchOpen = if (prevKey == peerKey) it.inChatSearchOpen else false,
                inChatSearchQuery = if (prevKey == peerKey) it.inChatSearchQuery else "",
                inChatSearchFromPeer = if (prevKey == peerKey) it.inChatSearchFromPeer else null,
                inChatSearchResults = if (prevKey == peerKey) it.inChatSearchResults else emptyList(),
                inChatSearchTotalCount = if (prevKey == peerKey) it.inChatSearchTotalCount else 0,
                inChatSearchCurrentIndex = if (prevKey == peerKey) it.inChatSearchCurrentIndex else 0,
                isSearchingInChat = if (prevKey == peerKey) it.isSearchingInChat else false,
                highlightedMessageId = if (prevKey == peerKey) it.highlightedMessageId else null,
            )
        }
        val existing = _uiState.value.messagesByChat[peerKey].orEmpty()
        if (existing.size < 10) {
            loadChatHistory(peerKey, offsetId = 0)
        } else {
            markChatAsRead(peerKey)
        }
        val dlg = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey }
        if (dlg != null && dlg.peer.kind != PeerKind.USER) {
            loadFullChannelOrChat(peerKey)
        }
        loadPinnedMessages(peerKey)
    }

    fun closeChat() {
        voiceRecorder.cancelRecording()
        stopAudioPlayback()
        inChatSearchJob?.cancel()
        highlightClearJob?.cancel()
        _uiState.update {
            it.copy(
                activePeerKey = null,
                composerMode = ComposerMode.Normal,
                composerText = "",
                inChatSearchOpen = false,
                inChatSearchQuery = "",
                inChatSearchFromPeer = null,
                inChatSearchResults = emptyList(),
                inChatSearchTotalCount = 0,
                inChatSearchCurrentIndex = 0,
                isSearchingInChat = false,
                highlightedMessageId = null,
            )
        }
    }

    fun openSavedMessages() {
        val selfId = _uiState.value.currentUser?.id ?: return
        val selfKey = "${PeerKind.USER.name}:$selfId"
        val existing = _uiState.value.dialogs.firstOrNull { it.peer.key == selfKey }
        if (existing != null) {
            selectChat(selfKey)
        } else {
            val savedPeer = TelegramPeerRef(PeerKind.USER, selfId, 0L)
            val savedDialog = DialogItem(
                peer = savedPeer,
                title = "Saved Messages",
                initials = "SM",
                avatarColorIndex = 4,
            )
            _uiState.update { it.copy(dialogs = listOf(savedDialog) + it.dialogs) }
            selectChat(selfKey)
        }
    }

    fun loadOlderMessages() {
        val peerKey = _uiState.value.activePeerKey ?: return
        val state = _uiState.value
        if (state.isLoadingOlderMessages || state.isLoadingMessages) return
        if (state.hasMoreMessagesByChat[peerKey] == false) return
        val oldestId = state.messagesByChat[peerKey]
            ?.filter { it.id > 0 }
            ?.minOfOrNull { it.id }
            ?: return
        loadChatHistory(peerKey, offsetId = oldestId)
    }

    private fun loadChatHistory(peerKey: String, offsetId: Int) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val isInitial = offsetId == 0

        viewModelScope.launch {
            _uiState.update {
                if (isInitial) it.copy(isLoadingMessages = true)
                else it.copy(isLoadingOlderMessages = true)
            }
            runCatching {
                svc.getHistory(
                    peer = dialog.peer,
                    readOutboxMaxId = dialog.readOutboxMaxId,
                    offsetId = offsetId,
                    limit = MESSAGES_PAGE_SIZE,
                )
            }.onSuccess { page ->
                _uiState.update { state ->
                    val existing = state.messagesByChat[peerKey].orEmpty()
                    val combined = if (isInitial) {
                        val pendingLocal = existing.filter { it.id < 0 }
                        (pendingLocal + page.messages)
                    } else {
                        existing + page.messages
                    }.distinctBy { it.id }.sortedByDescending { it.id }

                    state.copy(
                        messagesByChat = state.messagesByChat + (peerKey to combined),
                        hasMoreMessagesByChat = state.hasMoreMessagesByChat + (peerKey to page.hasMore),
                        usersCache = state.usersCache + page.users,
                        chatsCache = state.chatsCache + page.chats,
                        isLoadingMessages = false,
                        isLoadingOlderMessages = false,
                    )
                }
                if (isInitial) {
                    markChatAsRead(peerKey)
                }
                triggerAutoDownloadsForMessages(page.messages)
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoadingMessages = false,
                        isLoadingOlderMessages = false,
                    )
                }
            }
        }
    }

    fun onComposerTextChanged(value: String) {
        _uiState.update { it.copy(composerText = value) }
        val peerKey = _uiState.value.activePeerKey ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (value.isNotBlank() && !dialog.isChannel) {
            val now = System.currentTimeMillis()
            if (now - lastTypingSentAtMs >= 4_500L) {
                lastTypingSentAtMs = now
                viewModelScope.launch {
                    runCatching { service?.setTyping(dialog.peer) }
                }
            }
        }
    }

    fun startReply(message: ChatMessage) {
        _uiState.update { it.copy(composerMode = ComposerMode.Reply(message)) }
    }

    fun startEdit(message: ChatMessage) {
        if (!message.isOutgoing) return
        _uiState.update {
            it.copy(
                composerMode = ComposerMode.Edit(message),
                composerText = message.text,
            )
        }
    }

    fun cancelComposerMode() {
        _uiState.update { state ->
            val clearText = state.composerMode is ComposerMode.Edit
            state.copy(
                composerMode = ComposerMode.Normal,
                composerText = if (clearText) "" else state.composerText,
            )
        }
    }

    fun sendCurrentComposerMessage() {
        val svc = service ?: return
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: return
        val dialog = state.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val trimmed = state.composerText.trim()
        if (trimmed.isEmpty() || state.isSending) return

        when (val mode = state.composerMode) {
            is ComposerMode.Edit -> {
                val target = mode.message
                _uiState.update {
                    it.copy(
                        composerText = "",
                        composerMode = ComposerMode.Normal,
                        isSending = true,
                    )
                }
                // Optimistic edit update
                updateMessageInChat(peerKey, target.id) { it.copy(text = trimmed, isEdited = true) }
                viewModelScope.launch {
                    runCatching {
                        svc.editMessage(dialog.peer, target.id, trimmed)
                    }.onSuccess { events ->
                        events.forEach { applyRealtimeEvent(it) }
                    }.onFailure { err ->
                        showSnackbar(err.message ?: "Failed to edit message")
                    }
                    _uiState.update { it.copy(isSending = false) }
                }
            }

            is ComposerMode.Normal, is ComposerMode.Reply -> {
                val replyToId = (mode as? ComposerMode.Reply)?.message?.id
                val tempId = tempMsgIdCounter.decrementAndGet()
                val nowSec = (System.currentTimeMillis() / 1000L).toInt()
                val optimistic = ChatMessage(
                    id = tempId,
                    peerKey = peerKey,
                    senderId = state.currentUser?.id,
                    senderName = state.currentUser?.displayName,
                    isOutgoing = true,
                    date = nowSec,
                    text = trimmed,
                    replyToMsgId = replyToId,
                    isRead = false,
                )
                _uiState.update { cur ->
                    val existing = cur.messagesByChat[peerKey].orEmpty()
                    val updatedDialogs = cur.dialogs.map { d ->
                        if (d.peer.key == peerKey) {
                            d.copy(
                                lastMessagePreview = trimmed,
                                lastMessageDate = nowSec,
                                lastMessageOutgoing = true,
                                lastMessageRead = false,
                            )
                        } else {
                            d
                        }
                    }
                    cur.copy(
                        composerText = "",
                        composerMode = ComposerMode.Normal,
                        isSending = true,
                        messagesByChat = cur.messagesByChat + (peerKey to (listOf(optimistic) + existing)),
                        dialogs = updatedDialogs,
                    )
                }

                viewModelScope.launch {
                    runCatching {
                        svc.sendMessage(
                            peer = dialog.peer,
                            text = trimmed,
                            replyToMsgId = replyToId,
                        )
                    }.onSuccess { sent ->
                        // Reconcile optimistic message with server-assigned ID
                        _uiState.update { cur ->
                            val list = cur.messagesByChat[peerKey].orEmpty().map { msg ->
                                if (msg.id == tempId && sent.messageId != null) {
                                    msg.copy(id = sent.messageId)
                                } else {
                                    msg
                                }
                            }.distinctBy { it.id }.sortedByDescending { it.id }

                            val dialogs = cur.dialogs.map { d ->
                                if (d.peer.key == peerKey && sent.messageId != null) {
                                    d.copy(topMessageId = maxOf(d.topMessageId, sent.messageId))
                                } else {
                                    d
                                }
                            }
                            cur.copy(
                                messagesByChat = cur.messagesByChat + (peerKey to list),
                                dialogs = dialogs,
                                isSending = false,
                            )
                        }
                        sent.events.forEach { applyRealtimeEvent(it) }
                    }.onFailure { err ->
                        // Remove failed optimistic message
                        _uiState.update { cur ->
                            val cleaned = cur.messagesByChat[peerKey].orEmpty().filterNot { it.id == tempId }
                            cur.copy(
                                messagesByChat = cur.messagesByChat + (peerKey to cleaned),
                                isSending = false,
                            )
                        }
                        showSnackbar(err.message ?: "Failed to send message")
                    }
                }
            }
        }
    }

    fun deleteMessage(message: ChatMessage, forEveryone: Boolean, feedbackText: String) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == message.peerKey } ?: return
        removeMessagesFromChat(message.peerKey, setOf(message.id))
        viewModelScope.launch {
            runCatching {
                svc.deleteMessages(dialog.peer, listOf(message.id), revokeForEveryone = forEveryone)
            }.onSuccess {
                showSnackbar(feedbackText)
            }.onFailure { err ->
                showSnackbar(err.message ?: "Delete failed")
            }
        }
    }

    fun forwardMessage(message: ChatMessage, targetDialog: DialogItem, feedbackText: String) {
        val svc = service ?: return
        val fromDialog = _uiState.value.dialogs.firstOrNull { it.peer.key == message.peerKey } ?: return
        viewModelScope.launch {
            runCatching {
                svc.forwardMessage(fromDialog.peer, targetDialog.peer, message.id)
            }.onSuccess { events ->
                events.forEach { applyRealtimeEvent(it) }
                showSnackbar(feedbackText)
            }.onFailure { err ->
                showSnackbar(err.message ?: "Forward failed")
            }
        }
    }

    fun togglePinMessage(message: ChatMessage, feedbackText: String) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == message.peerKey } ?: return
        val unpin = message.isPinned
        updateMessageInChat(message.peerKey, message.id) { it.copy(isPinned = !unpin) }
        viewModelScope.launch {
            runCatching {
                svc.pinMessage(dialog.peer, message.id, unpin = unpin)
            }.onSuccess {
                showSnackbar(feedbackText)
                loadPinnedMessages(message.peerKey)
            }.onFailure { err ->
                updateMessageInChat(message.peerKey, message.id) { it.copy(isPinned = unpin) }
                showSnackbar(err.message ?: "Failed")
            }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == message.peerKey } ?: return
        val alreadyChosen = message.reactions.any { it.emoji == emoji && it.chosenByMe }
        val nextEmoji = if (alreadyChosen) null else emoji

        // Optimistic reaction update
        updateMessageInChat(message.peerKey, message.id) { msg ->
            val mutable = msg.reactions.map {
                if (it.chosenByMe) it.copy(count = (it.count - 1).coerceAtLeast(0), chosenByMe = false) else it
            }.filter { it.count > 0 }.toMutableList()

            if (nextEmoji != null) {
                val idx = mutable.indexOfFirst { it.emoji == nextEmoji }
                if (idx >= 0) {
                    mutable[idx] = mutable[idx].copy(count = mutable[idx].count + 1, chosenByMe = true)
                } else {
                    mutable.add(ReactionCountItem(emoji = nextEmoji, count = 1, chosenByMe = true))
                }
            }
            msg.copy(reactions = mutable)
        }

        viewModelScope.launch {
            runCatching {
                svc.sendReaction(dialog.peer, message.id, nextEmoji)
            }
        }
    }

    fun markChatAsRead(peerKey: String) {
        NotificationHelper.cancelForPeer(getApplication(), peerKey)
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val maxId = maxOf(
            dialog.topMessageId,
            _uiState.value.messagesByChat[peerKey]?.filter { it.id > 0 }?.maxOfOrNull { it.id } ?: 0,
        )
        if (maxId <= 0 || (dialog.unreadCount == 0 && !dialog.unreadMark)) return

        _uiState.update { state ->
            state.copy(
                dialogs = state.dialogs.map { d ->
                    if (d.peer.key == peerKey) {
                        d.copy(unreadCount = 0, unreadMark = false, readInboxMaxId = maxOf(d.readInboxMaxId, maxId))
                    } else {
                        d
                    }
                },
            )
        }
        viewModelScope.launch {
            runCatching {
                svc.readHistory(dialog.peer, maxId)
                if (dialog.unreadMark) {
                    svc.markDialogUnread(dialog.peer, unread = false)
                }
            }
        }
    }

    // --- Dialog Context Actions ---

    fun toggleDialogPin(dialog: DialogItem) {
        val svc = service ?: return
        val next = !dialog.pinned
        updateDialog(dialog.peer.key) { it.copy(pinned = next) }
        viewModelScope.launch {
            runCatching { svc.toggleDialogPin(dialog.peer, next) }
                .onFailure { updateDialog(dialog.peer.key) { it.copy(pinned = !next) } }
        }
    }

    fun toggleDialogMute(dialog: DialogItem) {
        val svc = service ?: return
        val next = !dialog.muted
        peerNotifyStateCache.remove(dialog.peer.key)
        updateDialog(dialog.peer.key) { it.copy(muted = next) }
        viewModelScope.launch {
            runCatching { svc.setDialogMuted(dialog.peer, next) }
                .onFailure { updateDialog(dialog.peer.key) { it.copy(muted = !next) } }
        }
    }

    fun muteDialogWithDuration(dialog: DialogItem, durationSeconds: Int) {
        val svc = service ?: return
        val nowSec = (System.currentTimeMillis() / 1000L).toInt()
        val muteUntil = when {
            durationSeconds <= 0 -> 0
            durationSeconds == Int.MAX_VALUE -> Int.MAX_VALUE
            else -> nowSec + durationSeconds
        }
        val nextMuted = muteUntil != 0
        val wasMuted = dialog.muted
        peerNotifyStateCache.remove(dialog.peer.key)
        updateDialog(dialog.peer.key) { it.copy(muted = nextMuted) }
        viewModelScope.launch {
            runCatching { svc.setDialogMuteUntil(dialog.peer, muteUntil) }
                .onFailure { updateDialog(dialog.peer.key) { it.copy(muted = wasMuted) } }
        }
    }

    fun archiveDialog(dialog: DialogItem, feedbackText: String) {
        val svc = service ?: return
        updateDialog(dialog.peer.key) { it.copy(archived = true, folderId = 1) }
        if (_uiState.value.activePeerKey == dialog.peer.key) {
            closeChat()
        }
        viewModelScope.launch {
            runCatching { svc.archiveDialog(dialog.peer, archive = true) }
                .onSuccess { showSnackbar(feedbackText) }
                .onFailure { updateDialog(dialog.peer.key) { it.copy(archived = false, folderId = 0) } }
        }
    }

    fun markDialogRead(dialog: DialogItem) {
        markChatAsRead(dialog.peer.key)
    }

    fun deleteDialog(dialog: DialogItem, feedbackText: String) {
        val svc = service ?: return
        _uiState.update { state ->
            state.copy(
                dialogs = state.dialogs.filterNot { it.peer.key == dialog.peer.key },
                messagesByChat = state.messagesByChat - dialog.peer.key,
                activePeerKey = if (state.activePeerKey == dialog.peer.key) null else state.activePeerKey,
            )
        }
        viewModelScope.launch {
            runCatching { svc.deleteChat(dialog.peer) }
                .onSuccess { showSnackbar(feedbackText) }
        }
    }

    // --- Avatar Loading ---

    fun requestAvatar(peer: TelegramPeerRef, photoId: Long?) {
        if (photoId == null || photoId == 0L) return
        val cacheKey = "${peer.key}_$photoId"
        if (_uiState.value.avatarBitmaps.containsKey(cacheKey)) return
        val svc = service ?: return

        viewModelScope.launch {
            val bmp = avatarCache.getOrFetch(peer, photoId) { p, pid ->
                svc.downloadProfilePhoto(p, pid)
            }
            if (bmp != null) {
                _uiState.update { state ->
                    state.copy(avatarBitmaps = state.avatarBitmaps + (cacheKey to bmp))
                }
            }
        }
    }

    private fun prefetchVisibleAvatars(dialogs: List<DialogItem>) {
        dialogs.forEach { d ->
            if (d.photoId != null) requestAvatar(d.peer, d.photoId)
        }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarEvent = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarEvent = null) }
    }

    // --- Media Attach, Send Preview, Upload & Download ---

    suspend fun decodeLocalPreview(uri: Uri): Bitmap? =
        mediaCache.decodeLocalPreviewBitmap(uri)

    fun addDraftAttachments(uris: List<Uri>, forceAsFile: Boolean, strings: AFgramStrings) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = mutableListOf<DraftAttachmentItem>()
            for (uri in uris) {
                val item = mediaCache.inspectAttachmentUri(uri, forceAsFile) ?: continue
                when {
                    item.sizeBytes <= 0L -> showSnackbar(strings.errMediaEmpty)
                    item.sizeBytes > TelegramMessengerService.MAX_PREMIUM_FILE_BYTES ->
                        showSnackbar(strings.errFileTooBig)
                    else -> added.add(item)
                }
            }
            if (added.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(draftAttachments = state.draftAttachments + added)
                }
            }
        }
    }

    fun removeDraftAttachment(localId: String) {
        _uiState.update { state ->
            state.copy(draftAttachments = state.draftAttachments.filterNot { it.localId == localId })
        }
    }

    fun clearDraftAttachments() {
        _uiState.update { it.copy(draftAttachments = emptyList()) }
    }

    fun sendDraftMedia(caption: String, sendAsFile: Boolean, strings: AFgramStrings) {
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: return
        val dialog = state.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val drafts = state.draftAttachments
        if (drafts.isEmpty()) return

        val replyToId = (state.composerMode as? ComposerMode.Reply)?.message?.id
        _uiState.update {
            it.copy(
                draftAttachments = emptyList(),
                composerMode = if (it.composerMode is ComposerMode.Reply) ComposerMode.Normal else it.composerMode,
            )
        }

        launchMediaUpload(
            peer = dialog.peer,
            peerKey = peerKey,
            drafts = drafts,
            caption = caption,
            sendAsFile = sendAsFile,
            replyToMsgId = replyToId,
            strings = strings,
        )
    }

    private fun launchMediaUpload(
        peer: TelegramPeerRef,
        peerKey: String,
        drafts: List<DraftAttachmentItem>,
        caption: String,
        sendAsFile: Boolean,
        replyToMsgId: Int?,
        strings: AFgramStrings,
    ) {
        val svc = service ?: return
        if (drafts.isEmpty()) return

        val canSendAsAlbum = !sendAsFile &&
            drafts.size > 1 &&
            drafts.all { it.kind == DraftAttachmentKind.PHOTO || it.kind == DraftAttachmentKind.VIDEO }

        if (canSendAsAlbum) {
            val taskId = UUID.randomUUID().toString()
            val taskLabel = "${strings.albumSummaryPrefix} (${drafts.size})"
            val task = UploadProgressItem(
                id = taskId,
                peerKey = peerKey,
                displayName = taskLabel,
                kind = drafts.first().kind,
                progress = 0.02f,
                status = UploadTaskStatus.UPLOADING,
            )
            _uiState.update { it.copy(uploadTasks = it.uploadTasks + task) }

            val job = viewModelScope.launch {
                val tempPayloads = mutableListOf<MediaCache.PreparedUploadPayload>()
                try {
                    val uploadedPairs = mutableListOf<Pair<TelegramMessengerService.UploadedInputFile, TelegramMessengerService.MediaDocumentSpec>>()
                    val totalCount = drafts.size.toFloat()

                    drafts.forEachIndexed { idx, draft ->
                        val payload = mediaCache.prepareUploadPayload(draft, sendAsFile = false)
                        tempPayloads.add(payload)
                        val payloadSize = payload.tempFile.length()
                        if (payloadSize <= 0L) {
                            throw TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, "MEDIA_EMPTY")
                        }

                        val uploaded = withContext(Dispatchers.IO) {
                            payload.tempFile.inputStream().use { stream ->
                                svc.uploadFile(
                                    bytesStream = stream,
                                    fileName = payload.fileName,
                                    totalBytes = payloadSize,
                                ) { itemProgress ->
                                    val overall = ((idx + itemProgress) / totalCount) * 0.92f
                                    updateUploadTask(taskId) {
                                        it.copy(progress = overall.coerceIn(0.02f, 0.94f))
                                    }
                                }
                            }
                        }

                        val spec = buildUploadSpec(draft, payload, sendAsFile = false)
                        uploadedPairs.add(uploaded to spec)
                    }

                    val events = svc.sendAlbum(
                        peer = peer,
                        items = uploadedPairs,
                        caption = caption,
                        replyToMsgId = replyToMsgId,
                    )
                    events.forEach { applyRealtimeEvent(it) }
                    if (events.isEmpty()) {
                        loadChatHistory(peerKey, offsetId = 0)
                    }
                    failedUploadSpecs.remove(taskId)
                    _uiState.update { cur ->
                        cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                    }
                } catch (_: CancellationException) {
                    failedUploadSpecs.remove(taskId)
                    _uiState.update { cur ->
                        cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                    }
                } catch (e: Throwable) {
                    val errMsg = mapMediaErrorToMessage(e, strings)
                    val errCode = (e as? TelegramApiException)?.code
                    failedUploadSpecs[taskId] = RetryUploadSpec(
                        peer = peer,
                        peerKey = peerKey,
                        drafts = drafts,
                        caption = caption,
                        sendAsFile = false,
                        replyToMsgId = replyToMsgId,
                    )
                    updateUploadTask(taskId) {
                        it.copy(
                            status = UploadTaskStatus.FAILED,
                            errorCode = errCode,
                            errorMessage = errMsg,
                            canRetry = true,
                        )
                    }
                    showSnackbar(errMsg)
                } finally {
                    tempPayloads.forEach { it.tempFile.delete() }
                    uploadJobs.remove(taskId)
                }
            }
            uploadJobs[taskId] = job
            return
        }

        drafts.forEachIndexed { idx, draft ->
            val taskId = UUID.randomUUID().toString()
            val task = UploadProgressItem(
                id = taskId,
                peerKey = peerKey,
                displayName = draft.displayName,
                kind = if (sendAsFile) DraftAttachmentKind.FILE else draft.kind,
                progress = 0.02f,
                status = UploadTaskStatus.UPLOADING,
            )
            _uiState.update { it.copy(uploadTasks = it.uploadTasks + task) }

            val itemCaption = if (idx == 0) caption else ""
            val itemReplyId = if (idx == 0) replyToMsgId else null
            val job = viewModelScope.launch {
                var tempPayload: MediaCache.PreparedUploadPayload? = null
                try {
                    tempPayload = mediaCache.prepareUploadPayload(draft, sendAsFile)
                    val payloadSize = tempPayload.tempFile.length()
                    if (payloadSize <= 0L) {
                        throw TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, "MEDIA_EMPTY")
                    }

                    val uploaded = withContext(Dispatchers.IO) {
                        tempPayload.tempFile.inputStream().use { stream ->
                            svc.uploadFile(
                                bytesStream = stream,
                                fileName = tempPayload.fileName,
                                totalBytes = payloadSize,
                            ) { progress ->
                                updateUploadTask(taskId) {
                                    it.copy(progress = (progress * 0.92f).coerceIn(0.02f, 0.95f))
                                }
                            }
                        }
                    }

                    val spec = buildUploadSpec(draft, tempPayload, sendAsFile)
                    val sent = svc.sendUploadedMedia(
                        peer = peer,
                        uploaded = uploaded,
                        spec = spec,
                        caption = itemCaption,
                        replyToMsgId = itemReplyId,
                    )
                    sent.events.forEach { applyRealtimeEvent(it) }
                    if (sent.events.isEmpty()) {
                        loadChatHistory(peerKey, offsetId = 0)
                    }
                    failedUploadSpecs.remove(taskId)
                    _uiState.update { cur ->
                        cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                    }
                } catch (_: CancellationException) {
                    failedUploadSpecs.remove(taskId)
                    _uiState.update { cur ->
                        cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                    }
                } catch (e: Throwable) {
                    val errMsg = mapMediaErrorToMessage(e, strings)
                    val errCode = (e as? TelegramApiException)?.code
                    failedUploadSpecs[taskId] = RetryUploadSpec(
                        peer = peer,
                        peerKey = peerKey,
                        drafts = listOf(draft),
                        caption = itemCaption,
                        sendAsFile = sendAsFile,
                        replyToMsgId = itemReplyId,
                    )
                    updateUploadTask(taskId) {
                        it.copy(
                            status = UploadTaskStatus.FAILED,
                            errorCode = errCode,
                            errorMessage = errMsg,
                            canRetry = true,
                        )
                    }
                    showSnackbar(errMsg)
                } finally {
                    tempPayload?.tempFile?.delete()
                    uploadJobs.remove(taskId)
                }
            }
            uploadJobs[taskId] = job
        }
    }

    private fun buildUploadSpec(
        draft: DraftAttachmentItem,
        payload: MediaCache.PreparedUploadPayload,
        sendAsFile: Boolean,
    ): TelegramMessengerService.MediaDocumentSpec = when {
        payload.isCompressedPhoto && !sendAsFile -> TelegramMessengerService.MediaDocumentSpec.Photo
        !sendAsFile && draft.kind == DraftAttachmentKind.VIDEO -> TelegramMessengerService.MediaDocumentSpec.Video(
            fileName = payload.fileName,
            mimeType = payload.mimeType,
            durationSeconds = draft.durationSeconds,
            width = draft.width,
            height = draft.height,
        )
        else -> TelegramMessengerService.MediaDocumentSpec.GenericFile(
            fileName = payload.fileName,
            mimeType = payload.mimeType,
            forceFile = sendAsFile,
        )
    }

    fun retryUpload(taskId: String, strings: AFgramStrings) {
        failedVoiceSpecs.remove(taskId)?.let { voiceSpec ->
            _uiState.update { cur ->
                cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
            }
            launchVoiceUpload(
                peer = voiceSpec.peer,
                peerKey = voiceSpec.peerKey,
                voice = voiceSpec.voice,
                replyToMsgId = voiceSpec.replyToMsgId,
                strings = strings,
            )
            return
        }
        failedStickerSpecs.remove(taskId)?.let { stickerSpec ->
            _uiState.update { cur ->
                cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
            }
            launchStickerSend(
                peer = stickerSpec.peer,
                peerKey = stickerSpec.peerKey,
                sticker = stickerSpec.sticker,
                replyToMsgId = stickerSpec.replyToMsgId,
                strings = strings,
            )
            return
        }
        val spec = failedUploadSpecs.remove(taskId) ?: return
        _uiState.update { cur ->
            cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
        }
        launchMediaUpload(
            peer = spec.peer,
            peerKey = spec.peerKey,
            drafts = spec.drafts,
            caption = spec.caption,
            sendAsFile = spec.sendAsFile,
            replyToMsgId = spec.replyToMsgId,
            strings = strings,
        )
    }

    fun dismissFailedUpload(taskId: String) {
        failedUploadSpecs.remove(taskId)
        failedVoiceSpecs.remove(taskId)?.voice?.file?.delete()
        failedStickerSpecs.remove(taskId)
        _uiState.update { cur ->
            cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
        }
    }

    fun cancelUpload(taskId: String, strings: AFgramStrings) {
        uploadJobs.remove(taskId)?.cancel()
        failedUploadSpecs.remove(taskId)
        failedVoiceSpecs.remove(taskId)?.voice?.file?.delete()
        failedStickerSpecs.remove(taskId)
        _uiState.update { cur ->
            cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
        }
        showSnackbar(strings.uploadCanceledFeedback)
    }

    // --- Voice Recording & Voice/Audio Playback ---

    fun startVoiceRecording(): Boolean {
        stopAudioPlayback()
        return voiceRecorder.startRecording()
    }

    fun lockVoiceRecording() {
        voiceRecorder.lockRecording()
    }

    fun cancelVoiceRecording() {
        voiceRecorder.cancelRecording()
    }

    fun finishAndSendVoiceRecording(strings: AFgramStrings) {
        val recorded = voiceRecorder.stopAndBuildResult()
        if (recorded == null) {
            showSnackbar(strings.voiceRecordingTooShort)
            return
        }
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: run {
            recorded.file.delete()
            return
        }
        val dialog = state.dialogs.firstOrNull { it.peer.key == peerKey } ?: run {
            recorded.file.delete()
            return
        }
        val replyToId = (state.composerMode as? ComposerMode.Reply)?.message?.id
        if (state.composerMode is ComposerMode.Reply) {
            _uiState.update { it.copy(composerMode = ComposerMode.Normal) }
        }
        launchVoiceUpload(
            peer = dialog.peer,
            peerKey = peerKey,
            voice = recorded,
            replyToMsgId = replyToId,
            strings = strings,
        )
    }

    private fun launchVoiceUpload(
        peer: TelegramPeerRef,
        peerKey: String,
        voice: RecordedVoiceResult,
        replyToMsgId: Int?,
        strings: AFgramStrings,
    ) {
        val svc = service ?: run {
            voice.file.delete()
            return
        }
        val taskId = UUID.randomUUID().toString()
        val task = UploadProgressItem(
            id = taskId,
            peerKey = peerKey,
            displayName = "${strings.mediaVoice} (${voice.durationSeconds}s)",
            kind = DraftAttachmentKind.VOICE,
            progress = 0.05f,
            status = UploadTaskStatus.UPLOADING,
        )
        _uiState.update { it.copy(uploadTasks = it.uploadTasks + task) }

        val job = viewModelScope.launch {
            var keepFileForRetry = false
            try {
                val totalSize = voice.file.length()
                if (totalSize <= 0L) {
                    throw TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, "MEDIA_EMPTY")
                }
                val ext = if (voice.mimeType.contains("ogg")) "ogg" else "m4a"
                val fileName = "voice_${System.currentTimeMillis()}.$ext"
                val uploaded = withContext(Dispatchers.IO) {
                    voice.file.inputStream().use { stream ->
                        svc.uploadFile(
                            bytesStream = stream,
                            fileName = fileName,
                            totalBytes = totalSize,
                        ) { progress ->
                            updateUploadTask(taskId) {
                                it.copy(progress = (progress * 0.92f).coerceIn(0.05f, 0.95f))
                            }
                        }
                    }
                }
                val sent = svc.sendUploadedMedia(
                    peer = peer,
                    uploaded = uploaded,
                    spec = TelegramMessengerService.MediaDocumentSpec.Voice(
                        fileName = fileName,
                        mimeType = voice.mimeType,
                        durationSeconds = voice.durationSeconds,
                        waveformBars = voice.waveformBars,
                    ),
                    caption = "",
                    replyToMsgId = replyToMsgId,
                )
                sent.events.forEach { applyRealtimeEvent(it) }
                if (sent.events.isEmpty()) {
                    loadChatHistory(peerKey, offsetId = 0)
                }
                failedVoiceSpecs.remove(taskId)
                _uiState.update { cur ->
                    cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                }
            } catch (_: CancellationException) {
                failedVoiceSpecs.remove(taskId)
                _uiState.update { cur ->
                    cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                }
            } catch (e: Throwable) {
                keepFileForRetry = true
                val errMsg = mapMediaErrorToMessage(e, strings)
                val errCode = (e as? TelegramApiException)?.code
                failedVoiceSpecs[taskId] = RetryVoiceSpec(
                    peer = peer,
                    peerKey = peerKey,
                    voice = voice,
                    replyToMsgId = replyToMsgId,
                )
                updateUploadTask(taskId) {
                    it.copy(
                        status = UploadTaskStatus.FAILED,
                        errorCode = errCode,
                        errorMessage = errMsg,
                        canRetry = true,
                    )
                }
                showSnackbar(errMsg)
            } finally {
                if (!keepFileForRetry) {
                    voice.file.delete()
                }
                uploadJobs.remove(taskId)
            }
        }
        uploadJobs[taskId] = job
    }

    fun togglePlayVoiceOrAudio(
        messageId: Int,
        docRef: TelegramDocumentRef,
        media: MediaPlaceholder,
        strings: AFgramStrings,
    ) {
        val currentState = _uiState.value.audioPlayback
        if (currentState.activeMessageId == messageId) {
            val player = audioPlayer
            if (player != null) {
                if (player.isPlaying) {
                    player.pause()
                    _uiState.update { it.copy(audioPlayback = it.audioPlayback.copy(isPlaying = false)) }
                } else {
                    player.play()
                    _uiState.update { it.copy(audioPlayback = it.audioPlayback.copy(isPlaying = true)) }
                    startAudioTicker()
                }
                return
            }
        }

        val resolvedName = mediaCache.effectiveDocumentFileName(media.title, media.mimeType, docRef.id)
        val cached = mediaCache.getCachedDocumentFileIfExists(docRef.cacheKey, resolvedName)
        if (cached != null) {
            pendingAutoPlayMsgId = null
            pendingAutoPlayCacheKey = null
            startPlayingAudioFile(
                messageId = messageId,
                cacheKey = docRef.cacheKey,
                file = cached,
                kind = media.kind,
                fallbackDurationMs = ((media.durationSeconds ?: 0) * 1000L),
            )
        } else {
            pendingAutoPlayMsgId = messageId
            pendingAutoPlayCacheKey = docRef.cacheKey
            currentAudioKind = media.kind
            downloadDocumentToCache(
                docRef = docRef,
                fileName = media.title,
                mimeType = media.mimeType,
                expectedBytes = media.fileSizeBytes,
                strings = strings,
                showErrorToast = true,
            )
        }
    }

    fun seekAudioFraction(fraction: Float) {
        val player = audioPlayer ?: return
        val dur = player.duration.takeIf { it > 0L } ?: _uiState.value.audioPlayback.durationMs
        if (dur <= 0L) return
        val targetMs = (fraction.coerceIn(0f, 1f) * dur).toLong()
        player.seekTo(targetMs)
        _uiState.update {
            it.copy(audioPlayback = it.audioPlayback.copy(positionMs = targetMs, durationMs = dur))
        }
    }

    fun cycleAudioPlaybackSpeed() {
        val speeds = listOf(1f, 1.5f, 2f)
        val cur = _uiState.value.audioPlayback.speed
        val next = speeds[(speeds.indexOfFirst { kotlin.math.abs(it - cur) < 0.05f } + 1) % speeds.size]
        audioPlayer?.setPlaybackSpeed(next)
        _uiState.update { it.copy(audioPlayback = it.audioPlayback.copy(speed = next)) }
    }

    private fun startPlayingAudioFile(
        messageId: Int,
        cacheKey: String,
        file: File,
        kind: MediaKind,
        fallbackDurationMs: Long = 0L,
    ) {
        val ctx = getApplication<Application>().applicationContext
        val speed = _uiState.value.audioPlayback.speed
        currentAudioKind = kind

        val player = audioPlayer ?: ExoPlayer.Builder(ctx).build().also { created ->
            created.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        val realDur = created.duration.takeIf { it > 0L }
                            ?: _uiState.value.audioPlayback.durationMs
                        _uiState.update {
                            it.copy(audioPlayback = it.audioPlayback.copy(durationMs = realDur))
                        }
                    } else if (playbackState == Player.STATE_ENDED) {
                        val finishedId = _uiState.value.audioPlayback.activeMessageId
                        val wasVoice = currentAudioKind == MediaKind.VOICE
                        audioTickerJob?.cancel()
                        _uiState.update {
                            it.copy(
                                audioPlayback = it.audioPlayback.copy(
                                    isPlaying = false,
                                    positionMs = 0L,
                                ),
                            )
                        }
                        if (wasVoice && finishedId != null) {
                            autoPlayNextVoiceMessage(finishedId)
                        }
                    }
                }
            })
            audioPlayer = created
        }

        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player.setPlaybackSpeed(speed)
        player.prepare()
        player.playWhenReady = true
        player.play()

        _uiState.update {
            it.copy(
                audioPlayback = AudioPlaybackUiState(
                    activeMessageId = messageId,
                    activeCacheKey = cacheKey,
                    isPlaying = true,
                    positionMs = 0L,
                    durationMs = fallbackDurationMs.coerceAtLeast(1000L),
                    speed = speed,
                ),
            )
        }
        startAudioTicker()
    }

    private fun startAudioTicker() {
        audioTickerJob?.cancel()
        audioTickerJob = viewModelScope.launch {
            while (isActive) {
                val player = audioPlayer ?: break
                val playing = player.isPlaying
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it > 0L } ?: _uiState.value.audioPlayback.durationMs
                _uiState.update {
                    it.copy(
                        audioPlayback = it.audioPlayback.copy(
                            isPlaying = playing,
                            positionMs = pos,
                            durationMs = dur,
                        ),
                    )
                }
                if (!playing && player.playbackState != Player.STATE_BUFFERING) {
                    break
                }
                delay(120L)
            }
        }
    }

    private fun autoPlayNextVoiceMessage(finishedMsgId: Int) {
        val next = findNextVoiceMessage(_uiState.value.activeMessages, finishedMsgId) ?: run {
            _uiState.update {
                it.copy(audioPlayback = AudioPlaybackUiState(speed = it.audioPlayback.speed))
            }
            return
        }
        val media = next.media ?: return
        val docRef = media.documentRef ?: return
        val resolvedName = mediaCache.effectiveDocumentFileName(media.title, media.mimeType, docRef.id)
        val cached = mediaCache.getCachedDocumentFileIfExists(docRef.cacheKey, resolvedName)
        if (cached != null) {
            startPlayingAudioFile(
                messageId = next.id,
                cacheKey = docRef.cacheKey,
                file = cached,
                kind = MediaKind.VOICE,
                fallbackDurationMs = ((media.durationSeconds ?: 0) * 1000L),
            )
        } else {
            val svc = service ?: return
            pendingAutoPlayMsgId = next.id
            pendingAutoPlayCacheKey = docRef.cacheKey
            currentAudioKind = MediaKind.VOICE
            val key = docRef.cacheKey
            if (downloadJobs.containsKey(key)) return
            val job = viewModelScope.launch {
                val partFile = mediaCache.allocateTempDownloadFile(key, "ogg") ?: return@launch
                try {
                    _uiState.update {
                        it.copy(mediaTransfers = it.mediaTransfers + (key to MediaTransferState(isDownloading = true, progress = 0.05f)))
                    }
                    withContext(Dispatchers.IO) {
                        FileOutputStream(partFile).use { out ->
                            svc.downloadDocumentToStream(
                                ref = docRef,
                                thumbType = "",
                                outStream = out,
                                expectedBytes = media.fileSizeBytes ?: 0L,
                            ) { progress ->
                                _uiState.update { cur ->
                                    cur.copy(
                                        mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                            isDownloading = true,
                                            progress = progress,
                                        )),
                                    )
                                }
                            }
                        }
                    }
                    val committed = withContext(Dispatchers.IO) {
                        mediaCache.commitDocumentFile(key, resolvedName, partFile)
                    }
                    if (committed != null) {
                        _uiState.update { cur ->
                            cur.copy(
                                mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                    isDownloading = false,
                                    progress = 1f,
                                    localFilePath = committed.absolutePath,
                                )),
                            )
                        }
                        if (pendingAutoPlayCacheKey == key && pendingAutoPlayMsgId == next.id) {
                            pendingAutoPlayCacheKey = null
                            pendingAutoPlayMsgId = null
                            startPlayingAudioFile(
                                messageId = next.id,
                                cacheKey = key,
                                file = committed,
                                kind = MediaKind.VOICE,
                                fallbackDurationMs = ((media.durationSeconds ?: 0) * 1000L),
                            )
                        }
                    } else {
                        partFile.delete()
                        _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
                    }
                } catch (_: Throwable) {
                    partFile.delete()
                    _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
                } finally {
                    downloadJobs.remove(key)
                }
            }
            downloadJobs[key] = job
        }
    }

    private fun stopAudioPlayback() {
        audioTickerJob?.cancel()
        audioTickerJob = null
        pendingAutoPlayMsgId = null
        pendingAutoPlayCacheKey = null
        currentAudioKind = null
        runCatching { audioPlayer?.stop() }
        runCatching { audioPlayer?.release() }
        audioPlayer = null
        _uiState.update {
            it.copy(audioPlayback = AudioPlaybackUiState(speed = it.audioPlayback.speed))
        }
    }

    // --- Stickers & Link Previews ---

    fun loadStickerSets(strings: AFgramStrings, forceRefresh: Boolean = false) {
        val svc = service ?: return
        val state = _uiState.value
        if (state.isLoadingStickerSets || (!forceRefresh && state.stickerSets.isNotEmpty())) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStickerSets = true) }
            runCatching { svc.getAllStickers() }
                .onSuccess { sets ->
                    _uiState.update { it.copy(stickerSets = sets, isLoadingStickerSets = false) }
                    sets.firstOrNull()?.let { loadStickerPack(it, strings) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoadingStickerSets = false) }
                    showSnackbar(mapMediaErrorToMessage(err, strings))
                }
        }
    }

    fun loadStickerPack(summary: StickerSetSummary, strings: AFgramStrings) {
        val svc = service ?: return
        if (_uiState.value.stickerPacksById.containsKey(summary.id)) return
        if (_uiState.value.loadingStickerPackId == summary.id) return
        viewModelScope.launch {
            _uiState.update { it.copy(loadingStickerPackId = summary.id) }
            runCatching { svc.getStickerSet(summary.id, summary.accessHash) }
                .onSuccess { pack ->
                    _uiState.update { cur ->
                        cur.copy(
                            loadingStickerPackId = if (cur.loadingStickerPackId == summary.id) null else cur.loadingStickerPackId,
                            stickerPacksById = if (pack != null) cur.stickerPacksById + (summary.id to pack) else cur.stickerPacksById,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { cur ->
                        cur.copy(loadingStickerPackId = if (cur.loadingStickerPackId == summary.id) null else cur.loadingStickerPackId)
                    }
                    showSnackbar(mapMediaErrorToMessage(err, strings))
                }
        }
    }

    fun sendSticker(sticker: StickerItem, strings: AFgramStrings) {
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: return
        val dialog = state.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val replyToId = (state.composerMode as? ComposerMode.Reply)?.message?.id
        if (state.composerMode is ComposerMode.Reply) {
            _uiState.update { it.copy(composerMode = ComposerMode.Normal) }
        }
        launchStickerSend(
            peer = dialog.peer,
            peerKey = peerKey,
            sticker = sticker,
            replyToMsgId = replyToId,
            strings = strings,
        )
    }

    private fun launchStickerSend(
        peer: TelegramPeerRef,
        peerKey: String,
        sticker: StickerItem,
        replyToMsgId: Int?,
        strings: AFgramStrings,
    ) {
        val svc = service ?: return
        val taskId = UUID.randomUUID().toString()
        val task = UploadProgressItem(
            id = taskId,
            peerKey = peerKey,
            displayName = "${sticker.emoji} ${strings.mediaSticker}",
            kind = DraftAttachmentKind.STICKER,
            progress = 0.4f,
            status = UploadTaskStatus.UPLOADING,
        )
        _uiState.update { it.copy(uploadTasks = it.uploadTasks + task) }

        val job = viewModelScope.launch {
            try {
                val sent = svc.sendSticker(peer, sticker, replyToMsgId)
                sent.events.forEach { applyRealtimeEvent(it) }
                if (sent.events.isEmpty()) {
                    loadChatHistory(peerKey, offsetId = 0)
                }
                failedStickerSpecs.remove(taskId)
                _uiState.update { cur ->
                    cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                }
            } catch (_: CancellationException) {
                failedStickerSpecs.remove(taskId)
                _uiState.update { cur ->
                    cur.copy(uploadTasks = cur.uploadTasks.filterNot { it.id == taskId })
                }
            } catch (e: Throwable) {
                val errMsg = mapMediaErrorToMessage(e, strings, fallback = strings.sendStickerFailed)
                val errCode = (e as? TelegramApiException)?.code
                failedStickerSpecs[taskId] = RetryStickerSpec(
                    peer = peer,
                    peerKey = peerKey,
                    sticker = sticker,
                    replyToMsgId = replyToMsgId,
                )
                updateUploadTask(taskId) {
                    it.copy(
                        status = UploadTaskStatus.FAILED,
                        errorCode = errCode,
                        errorMessage = errMsg,
                        canRetry = true,
                    )
                }
                showSnackbar(errMsg)
            } finally {
                uploadJobs.remove(taskId)
            }
        }
        uploadJobs[taskId] = job
    }

    suspend fun decodeStickerBitmap(cacheKey: String, file: File): Bitmap? =
        mediaCache.decodeStickerBitmap(cacheKey, file)

    suspend fun loadStickerTgsJson(cacheKey: String, file: File): String? =
        mediaCache.loadStickerTgsJson(cacheKey, file)

    fun requestWebPagePreview(rawUrl: String) {
        val url = rawUrl.trim()
        if (url.isBlank()) return
        if (_uiState.value.webPreviewsByUrl.containsKey(url)) return
        if (!pendingWebPreviewUrls.add(url)) return
        val svc = service ?: run {
            pendingWebPreviewUrls.remove(url)
            return
        }
        viewModelScope.launch {
            try {
                val preview = svc.getWebPagePreview(url)
                if (preview != null) {
                    _uiState.update { cur ->
                        cur.copy(webPreviewsByUrl = cur.webPreviewsByUrl + (url to preview))
                    }
                }
            } catch (_: Throwable) {
                // Keep text URL clean even if preview is unavailable
            } finally {
                pendingWebPreviewUrls.remove(url)
            }
        }
    }

    fun requestPhotoMedia(photoRef: TelegramPhotoRef) {
        val key = photoRef.cacheKey
        if (!_uiState.value.blurredThumbs.containsKey(key) && photoRef.strippedThumbJpeg != null) {
            val thumb = mediaCache.getOrCreateBlurredThumb(key, photoRef.strippedThumbJpeg)
            if (thumb != null) {
                _uiState.update { it.copy(blurredThumbs = it.blurredThumbs + (key to thumb)) }
            }
        }
        if (_uiState.value.photoBitmaps.containsKey(key)) return
        if (downloadJobs.containsKey(key)) return

        val svc = service ?: return
        val job = viewModelScope.launch {
            try {
                val diskBmp = mediaCache.getPhotoBitmapFromDisk(key)
                if (diskBmp != null) {
                    _uiState.update {
                        it.copy(
                            photoBitmaps = it.photoBitmaps + (key to diskBmp),
                            mediaTransfers = it.mediaTransfers + (key to MediaTransferState(
                                isDownloading = false,
                                progress = 1f,
                                localFilePath = mediaCache.getCachedPhotoFileIfExists(key)?.absolutePath,
                            )),
                        )
                    }
                    return@launch
                }

                _uiState.update {
                    it.copy(mediaTransfers = it.mediaTransfers + (key to MediaTransferState(isDownloading = true, progress = 0.05f)))
                }
                val partFile = mediaCache.allocateTempDownloadFile(key, "jpg")
                    ?: return@launch

                withContext(Dispatchers.IO) {
                    FileOutputStream(partFile).use { out ->
                        svc.downloadPhotoToStream(
                            ref = photoRef,
                            thumbType = photoRef.largestThumbType,
                            outStream = out,
                        ) { progress ->
                            _uiState.update { cur ->
                                cur.copy(
                                    mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                        isDownloading = true,
                                        progress = progress,
                                    )),
                                )
                            }
                        }
                    }
                }

                val committedBmp = withContext(Dispatchers.IO) {
                    mediaCache.commitPhotoFile(key, partFile)
                }
                if (committedBmp != null) {
                    val savedPath = mediaCache.getCachedPhotoFileIfExists(key)?.absolutePath
                    _uiState.update { cur ->
                        cur.copy(
                            photoBitmaps = cur.photoBitmaps + (key to committedBmp),
                            mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                isDownloading = false,
                                progress = 1f,
                                localFilePath = savedPath,
                            )),
                        )
                    }
                } else {
                    partFile.delete()
                    _uiState.update { cur ->
                        cur.copy(mediaTransfers = cur.mediaTransfers - key)
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
            } catch (_: Throwable) {
                _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
            } finally {
                downloadJobs.remove(key)
            }
        }
        downloadJobs[key] = job
    }

    fun requestDocumentThumbnail(docRef: TelegramDocumentRef, fileName: String? = null) {
        val thumbKey = docRef.thumbCacheKey ?: "doc_local_thumb_${docRef.id}"
        if (!_uiState.value.blurredThumbs.containsKey(thumbKey) && docRef.strippedThumbJpeg != null) {
            val thumb = mediaCache.getOrCreateBlurredThumb(thumbKey, docRef.strippedThumbJpeg)
            if (thumb != null) {
                _uiState.update { it.copy(blurredThumbs = it.blurredThumbs + (thumbKey to thumb)) }
            }
        }
        if (_uiState.value.photoBitmaps.containsKey(thumbKey)) return
        if (downloadJobs.containsKey(thumbKey)) return

        val svc = service ?: return
        val job = viewModelScope.launch {
            try {
                val diskBmp = mediaCache.getPhotoBitmapFromDisk(thumbKey)
                if (diskBmp != null) {
                    _uiState.update { it.copy(photoBitmaps = it.photoBitmaps + (thumbKey to diskBmp)) }
                    return@launch
                }

                if (!docRef.thumbType.isNullOrBlank()) {
                    val partFile = mediaCache.allocateTempDownloadFile(thumbKey, "jpg")
                        ?: return@launch
                    withContext(Dispatchers.IO) {
                        FileOutputStream(partFile).use { out ->
                            svc.downloadDocumentToStream(
                                ref = docRef,
                                thumbType = docRef.thumbType,
                                outStream = out,
                            )
                        }
                    }
                    val committedBmp = withContext(Dispatchers.IO) {
                        mediaCache.commitPhotoFile(thumbKey, partFile)
                    }
                    if (committedBmp != null) {
                        _uiState.update { it.copy(photoBitmaps = it.photoBitmaps + (thumbKey to committedBmp)) }
                        return@launch
                    } else {
                        partFile.delete()
                    }
                }

                // Fallback: extract frame if video is already cached locally
                val resolvedName = mediaCache.effectiveDocumentFileName(fileName, "video/mp4", docRef.id)
                val cachedVideo = mediaCache.getCachedDocumentFileIfExists(docRef.cacheKey, resolvedName)
                if (cachedVideo != null) {
                    val extracted = mediaCache.extractVideoFileThumbnail(thumbKey, cachedVideo)
                    if (extracted != null) {
                        _uiState.update { it.copy(photoBitmaps = it.photoBitmaps + (thumbKey to extracted)) }
                    }
                }
            } catch (_: CancellationException) {
                // Ignore
            } catch (_: Throwable) {
                // Keep stripped blurred thumbnail if full thumb cannot be fetched
            } finally {
                downloadJobs.remove(thumbKey)
            }
        }
        downloadJobs[thumbKey] = job
    }

    fun ensureCachedMediaState(docRef: TelegramDocumentRef, fileName: String?, mimeType: String?) {
        val key = docRef.cacheKey
        if (_uiState.value.mediaTransfers[key]?.localFilePath != null) return
        val resolvedName = mediaCache.effectiveDocumentFileName(fileName, mimeType, docRef.id)
        val existing = mediaCache.getCachedDocumentFileIfExists(key, resolvedName) ?: return
        _uiState.update {
            it.copy(
                mediaTransfers = it.mediaTransfers + (key to MediaTransferState(
                    isDownloading = false,
                    progress = 1f,
                    localFilePath = existing.absolutePath,
                )),
            )
        }
    }

    fun downloadDocumentToCache(
        docRef: TelegramDocumentRef,
        fileName: String?,
        mimeType: String?,
        expectedBytes: Long?,
        strings: AFgramStrings,
        showErrorToast: Boolean = true,
    ) {
        val key = docRef.cacheKey
        val resolvedName = mediaCache.effectiveDocumentFileName(fileName, mimeType, docRef.id)
        val existing = mediaCache.getCachedDocumentFileIfExists(key, resolvedName)
        if (existing != null) {
            _uiState.update {
                it.copy(
                    mediaTransfers = it.mediaTransfers + (key to MediaTransferState(
                        isDownloading = false,
                        progress = 1f,
                        localFilePath = existing.absolutePath,
                    )),
                )
            }
            return
        }

        if (downloadJobs.containsKey(key)) return
        val svc = service ?: return

        val job = viewModelScope.launch {
            val ext = resolvedName.substringAfterLast('.', "").ifBlank { "mp4" }
            val partFile = mediaCache.allocateTempDownloadFile(key, ext) ?: return@launch
            try {
                _uiState.update {
                    it.copy(mediaTransfers = it.mediaTransfers + (key to MediaTransferState(isDownloading = true, progress = 0.03f)))
                }
                withContext(Dispatchers.IO) {
                    FileOutputStream(partFile).use { out ->
                        svc.downloadDocumentToStream(
                            ref = docRef,
                            thumbType = "",
                            outStream = out,
                            expectedBytes = expectedBytes ?: 0L,
                        ) { progress ->
                            _uiState.update { cur ->
                                cur.copy(
                                    mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                        isDownloading = true,
                                        progress = progress,
                                    )),
                                )
                            }
                        }
                    }
                }
                val committed = withContext(Dispatchers.IO) {
                    mediaCache.commitDocumentFile(key, resolvedName, partFile)
                }
                if (committed != null) {
                    _uiState.update { cur ->
                        cur.copy(
                            mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                isDownloading = false,
                                progress = 1f,
                                localFilePath = committed.absolutePath,
                            )),
                        )
                    }
                    val thumbKey = docRef.thumbCacheKey ?: "doc_local_thumb_${docRef.id}"
                    if (!_uiState.value.photoBitmaps.containsKey(thumbKey)) {
                        val thumb = mediaCache.extractVideoFileThumbnail(thumbKey, committed)
                        if (thumb != null) {
                            _uiState.update { cur -> cur.copy(photoBitmaps = cur.photoBitmaps + (thumbKey to thumb)) }
                        }
                    }
                    val targetPlayMsgId = pendingAutoPlayMsgId
                    if (pendingAutoPlayCacheKey == key && targetPlayMsgId != null) {
                        val kind = currentAudioKind ?: MediaKind.VOICE
                        pendingAutoPlayCacheKey = null
                        pendingAutoPlayMsgId = null
                        startPlayingAudioFile(
                            messageId = targetPlayMsgId,
                            cacheKey = key,
                            file = committed,
                            kind = kind,
                        )
                    }
                } else {
                    partFile.delete()
                    _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
                }
            } catch (_: CancellationException) {
                partFile.delete()
                _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
            } catch (e: Throwable) {
                partFile.delete()
                _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
                if (showErrorToast) {
                    showSnackbar(mapMediaErrorToMessage(e, strings, fallback = strings.downloadFailedFeedback))
                }
            } finally {
                downloadJobs.remove(key)
            }
        }
        downloadJobs[key] = job
    }

    fun openFullscreenMedia(
        items: List<ChatMessage>,
        initialIndex: Int = 0,
        initialSeekMs: Long = 0L,
    ) {
        if (items.isEmpty()) return
        val first = items.getOrNull(initialIndex)
        first?.media?.photoRef?.let { requestPhotoMedia(it) }
        _uiState.update {
            it.copy(
                fullscreenMediaRequest = FullscreenMediaViewerRequest(
                    items = items,
                    initialIndex = initialIndex,
                    initialSeekMs = initialSeekMs,
                ),
            )
        }
    }

    fun closeFullscreenMedia() {
        _uiState.update { it.copy(fullscreenMediaRequest = null) }
    }

    fun saveMediaToGallery(message: ChatMessage, strings: AFgramStrings) {
        val media = message.media ?: return
        val photoRef = media.photoRef
        if (photoRef != null) {
            savePhotoToGallery(photoRef, strings)
            return
        }
        val docRef = media.documentRef ?: return
        val svc = service ?: return
        val key = docRef.cacheKey
        val resolvedName = mediaCache.effectiveDocumentFileName(media.title, media.mimeType, docRef.id)
        viewModelScope.launch {
            try {
                if (mediaCache.getCachedDocumentFileIfExists(key, resolvedName) == null) {
                    _uiState.update {
                        it.copy(mediaTransfers = it.mediaTransfers + (key to MediaTransferState(isDownloading = true, progress = 0.05f)))
                    }
                    val ext = resolvedName.substringAfterLast('.', "").ifBlank { "mp4" }
                    val partFile = mediaCache.allocateTempDownloadFile(key, ext) ?: return@launch
                    withContext(Dispatchers.IO) {
                        FileOutputStream(partFile).use { out ->
                            svc.downloadDocumentToStream(
                                ref = docRef,
                                thumbType = "",
                                outStream = out,
                                expectedBytes = media.fileSizeBytes ?: 0L,
                            ) { progress ->
                                _uiState.update { cur ->
                                    cur.copy(
                                        mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                            isDownloading = true,
                                            progress = progress,
                                        )),
                                    )
                                }
                            }
                        }
                    }
                    withContext(Dispatchers.IO) {
                        mediaCache.commitDocumentFile(key, resolvedName, partFile)
                    }
                }
                val saved = mediaCache.saveCachedVideoToGallery(key, media.title, media.mimeType, docRef.id)
                _uiState.update {
                    it.copy(
                        mediaTransfers = it.mediaTransfers + (key to MediaTransferState(
                            isDownloading = false,
                            progress = 1f,
                            localFilePath = mediaCache.getCachedDocumentFileIfExists(key, resolvedName)?.absolutePath,
                        )),
                    )
                }
                showSnackbar(if (saved) strings.savedVideoToGalleryFeedback else strings.saveVideoFailedFeedback)
            } catch (e: Throwable) {
                _uiState.update { it.copy(mediaTransfers = it.mediaTransfers - key) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun savePhotoToGallery(photoRef: TelegramPhotoRef, strings: AFgramStrings) {
        val svc = service ?: return
        val key = photoRef.cacheKey
        viewModelScope.launch {
            try {
                if (mediaCache.getCachedPhotoFileIfExists(key) == null) {
                    _uiState.update {
                        it.copy(mediaTransfers = it.mediaTransfers + (key to MediaTransferState(isDownloading = true, progress = 0.1f)))
                    }
                    val partFile = mediaCache.allocateTempDownloadFile(key, "jpg") ?: return@launch
                    withContext(Dispatchers.IO) {
                        FileOutputStream(partFile).use { out ->
                            svc.downloadPhotoToStream(photoRef, photoRef.largestThumbType, out)
                        }
                    }
                    val bmp = withContext(Dispatchers.IO) { mediaCache.commitPhotoFile(key, partFile) }
                    if (bmp != null) {
                        _uiState.update { it.copy(photoBitmaps = it.photoBitmaps + (key to bmp)) }
                    }
                }
                val saved = mediaCache.saveCachedPhotoToGallery(key, "AFgram_${photoRef.id}.jpg")
                _uiState.update {
                    it.copy(
                        mediaTransfers = it.mediaTransfers + (key to MediaTransferState(
                            isDownloading = false,
                            progress = 1f,
                            localFilePath = mediaCache.getCachedPhotoFileIfExists(key)?.absolutePath,
                        )),
                    )
                }
                showSnackbar(if (saved) strings.savedToGalleryFeedback else strings.saveFailedFeedback)
            } catch (e: Throwable) {
                _uiState.update { it.copy(mediaTransfers = it.mediaTransfers - key) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun downloadOrOpenDocument(
        docRef: TelegramDocumentRef,
        fileName: String?,
        mimeType: String?,
        expectedBytes: Long?,
        strings: AFgramStrings,
    ) {
        val key = docRef.cacheKey
        val existing = mediaCache.getCachedDocumentFileIfExists(key, fileName)
        if (existing != null) {
            _uiState.update {
                it.copy(
                    mediaTransfers = it.mediaTransfers + (key to MediaTransferState(
                        isDownloading = false,
                        progress = 1f,
                        localFilePath = existing.absolutePath,
                    )),
                )
            }
            mediaCache.openFileViaProvider(existing, mimeType)
            return
        }

        if (downloadJobs.containsKey(key)) return
        val svc = service ?: return

        val job = viewModelScope.launch {
            val ext = fileName?.substringAfterLast('.', "")?.ifBlank { "bin" } ?: "bin"
            val partFile = mediaCache.allocateTempDownloadFile(key, ext) ?: return@launch
            try {
                _uiState.update {
                    it.copy(mediaTransfers = it.mediaTransfers + (key to MediaTransferState(isDownloading = true, progress = 0.03f)))
                }
                withContext(Dispatchers.IO) {
                    FileOutputStream(partFile).use { out ->
                        svc.downloadDocumentToStream(
                            ref = docRef,
                            thumbType = "",
                            outStream = out,
                            expectedBytes = expectedBytes ?: 0L,
                        ) { progress ->
                            _uiState.update { cur ->
                                cur.copy(
                                    mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                        isDownloading = true,
                                        progress = progress,
                                    )),
                                )
                            }
                        }
                    }
                }
                val committed = withContext(Dispatchers.IO) {
                    mediaCache.commitDocumentFile(key, fileName, partFile)
                }
                if (committed != null) {
                    _uiState.update { cur ->
                        cur.copy(
                            mediaTransfers = cur.mediaTransfers + (key to MediaTransferState(
                                isDownloading = false,
                                progress = 1f,
                                localFilePath = committed.absolutePath,
                            )),
                        )
                    }
                    mediaCache.openFileViaProvider(committed, mimeType)
                } else {
                    partFile.delete()
                    _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
                    showSnackbar(strings.downloadFailedFeedback)
                }
            } catch (_: CancellationException) {
                partFile.delete()
                _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
                showSnackbar(strings.downloadCanceledFeedback)
            } catch (e: Throwable) {
                partFile.delete()
                _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - key) }
                showSnackbar(mapMediaErrorToMessage(e, strings, fallback = strings.downloadFailedFeedback))
            } finally {
                downloadJobs.remove(key)
            }
        }
        downloadJobs[key] = job
    }

    fun cancelDocumentDownload(cacheKey: String, strings: AFgramStrings) {
        downloadJobs.remove(cacheKey)?.cancel()
        _uiState.update { cur -> cur.copy(mediaTransfers = cur.mediaTransfers - cacheKey) }
        showSnackbar(strings.downloadCanceledFeedback)
    }

    private fun updateUploadTask(taskId: String, transform: (UploadProgressItem) -> UploadProgressItem) {
        _uiState.update { cur ->
            cur.copy(
                uploadTasks = cur.uploadTasks.map { if (it.id == taskId) transform(it) else it },
            )
        }
    }

    private fun mapMediaErrorToMessage(
        err: Throwable,
        strings: AFgramStrings,
        fallback: String? = null,
    ): String {
        val apiErr = err as? TelegramApiException
        return when (apiErr?.code) {
            TelegramErrorCode.FILE_TOO_BIG -> strings.errFileTooBig
            TelegramErrorCode.MEDIA_EMPTY -> strings.errMediaEmpty
            TelegramErrorCode.FILE_PARTS_INVALID -> strings.errFilePartsInvalid
            TelegramErrorCode.CHAT_ADMIN_REQUIRED -> strings.errChatAdminRequired
            TelegramErrorCode.USERNAME_OCCUPIED -> strings.errUsernameOccupied
            TelegramErrorCode.USERNAME_INVALID -> strings.errUsernameInvalid
            TelegramErrorCode.CHANNELS_ADMIN_PUBLIC_TOO_MUCH,
            TelegramErrorCode.CHANNELS_TOO_MUCH,
            -> strings.errChannelsPublicTooMuch
            TelegramErrorCode.USER_ADMIN_INVALID -> strings.errUserAdminInvalid
            TelegramErrorCode.INVITE_HASH_INVALID -> strings.errInviteInvalid
            TelegramErrorCode.INVITE_HASH_EXPIRED -> strings.errInviteExpired
            TelegramErrorCode.USER_ALREADY_PARTICIPANT -> strings.errAlreadyParticipant
            TelegramErrorCode.CHAT_WRITE_FORBIDDEN -> strings.errChatWriteForbidden
            TelegramErrorCode.FIRSTNAME_INVALID,
            TelegramErrorCode.LASTNAME_INVALID,
            -> strings.errFirstNameInvalid
            TelegramErrorCode.ABOUT_TOO_LONG -> strings.errAboutTooLong
            TelegramErrorCode.SEARCH_QUERY_EMPTY -> strings.errSearchQueryEmpty
            TelegramErrorCode.STICKERSET_INVALID -> strings.errStickerSetInvalid
            TelegramErrorCode.FLOOD_WAIT -> {
                val wait = if (apiErr.waitSeconds >= 60) {
                    "${apiErr.waitSeconds / 60}m ${apiErr.waitSeconds % 60}s"
                } else {
                    "${apiErr.waitSeconds}s"
                }
                String.format(java.util.Locale.US, strings.errFloodWait, wait)
            }

            else -> fallback ?: apiErr?.rawMessage?.takeIf { it.isNotBlank() }?.let {
                "${strings.errGenericPrefix}$it"
            } ?: err.message ?: strings.errNetwork
        }
    }

    // --- Real-Time Event Reducer ---

    private fun applyRealtimeEvent(event: RealtimeTelegramEvent) {
        when (event) {
            is RealtimeTelegramEvent.NewMessage -> {
                val msg = event.message
                val isActiveChat = _uiState.value.activePeerKey == msg.peerKey
                _uiState.update { state ->
                    val users = state.usersCache + event.users
                    val chats = state.chatsCache + event.chats
                    val senderName = msg.senderName
                        ?: msg.senderId?.let { users[it]?.displayName ?: chats[it]?.title }
                    val enriched = msg.copy(senderName = senderName)

                    val existingList = state.messagesByChat[msg.peerKey].orEmpty()
                    val filteredExisting = existingList.filterNot {
                        it.id == enriched.id || (it.id < 0 && enriched.isOutgoing && it.text == enriched.text)
                    }
                    val updatedList = (listOf(enriched) + filteredExisting).sortedByDescending { it.id }

                    val hasDialog = state.dialogs.any { it.peer.key == msg.peerKey }
                    val updatedDialogs = if (hasDialog) {
                        state.dialogs.map { d ->
                            if (d.peer.key == msg.peerKey) {
                                val nextUnread = when {
                                    enriched.isOutgoing -> d.unreadCount
                                    isActiveChat -> 0
                                    else -> d.unreadCount + 1
                                }
                                d.copy(
                                    topMessageId = maxOf(d.topMessageId, enriched.id),
                                    lastMessagePreview = enriched.previewSummary(),
                                    lastMessageDate = maxOf(d.lastMessageDate, enriched.date),
                                    lastMessageOutgoing = enriched.isOutgoing,
                                    lastMessageRead = if (enriched.isOutgoing) {
                                        enriched.id <= d.readOutboxMaxId
                                    } else {
                                        d.lastMessageRead
                                    },
                                    unreadCount = nextUnread,
                                )
                            } else {
                                d
                            }
                        }
                    } else {
                        state.dialogs
                    }

                    state.copy(
                        usersCache = users,
                        chatsCache = chats,
                        messagesByChat = state.messagesByChat + (msg.peerKey to updatedList),
                        dialogs = updatedDialogs,
                        typingByChat = state.typingByChat - msg.peerKey,
                    )
                }
                if (isActiveChat && !msg.isOutgoing) {
                    markChatAsRead(msg.peerKey)
                }
                if (!isAppInForeground && !msg.isOutgoing) {
                    maybePostBackgroundNotification(msg, event.users, event.chats)
                }
            }

            is RealtimeTelegramEvent.EditedMessage -> {
                val msg = event.message
                updateMessageInChat(msg.peerKey, msg.id) { old ->
                    old.copy(
                        text = msg.text,
                        entities = msg.entities,
                        isEdited = true,
                        reactions = msg.reactions.ifEmpty { old.reactions },
                    )
                }
                updateDialog(msg.peerKey) { d ->
                    if (d.topMessageId == msg.id) {
                        d.copy(lastMessagePreview = msg.previewSummary())
                    } else {
                        d
                    }
                }
            }

            is RealtimeTelegramEvent.DeletedMessages -> {
                val idSet = event.messageIds.toSet()
                if (event.peerKey != null) {
                    removeMessagesFromChat(event.peerKey, idSet)
                } else {
                    _uiState.update { state ->
                        val updatedMap = state.messagesByChat.mapValues { (_, list) ->
                            list.filterNot { it.id in idSet }
                        }
                        state.copy(messagesByChat = updatedMap)
                    }
                }
            }

            is RealtimeTelegramEvent.UserStatusChanged -> {
                val isOnline = (event.presence as? UserPresence.Online)?.let {
                    it.expiresAt > (System.currentTimeMillis() / 1000L)
                } ?: false
                val peerKey = "${PeerKind.USER.name}:${event.userId}"
                _uiState.update { state ->
                    val updatedUser = state.usersCache[event.userId]?.copy(presence = event.presence)
                    val nextUsers = if (updatedUser != null) {
                        state.usersCache + (event.userId to updatedUser)
                    } else {
                        state.usersCache
                    }
                    state.copy(
                        usersCache = nextUsers,
                        dialogs = state.dialogs.map { d ->
                            if (d.peer.key == peerKey) {
                                d.copy(isOnline = isOnline, presence = event.presence)
                            } else {
                                d
                            }
                        },
                    )
                }
            }

            is RealtimeTelegramEvent.UserTyping -> {
                val senderName = _uiState.value.usersCache[event.userId]?.firstName
                val expiresAt = System.currentTimeMillis() + 6_000L
                _uiState.update { state ->
                    state.copy(
                        typingByChat = state.typingByChat + (
                            event.peerKey to TypingNotice(event.userId, senderName, expiresAt)
                            ),
                    )
                }
                typingExpiryJobs[event.peerKey]?.cancel()
                typingExpiryJobs[event.peerKey] = viewModelScope.launch {
                    delay(6_000L)
                    _uiState.update { state ->
                        val current = state.typingByChat[event.peerKey]
                        if (current != null && current.expiresAtMs <= System.currentTimeMillis()) {
                            state.copy(typingByChat = state.typingByChat - event.peerKey)
                        } else {
                            state
                        }
                    }
                }
            }

            is RealtimeTelegramEvent.ReadInbox -> {
                updateDialog(event.peerKey) { d ->
                    d.copy(
                        readInboxMaxId = maxOf(d.readInboxMaxId, event.maxId),
                        unreadCount = event.stillUnreadCount.coerceAtLeast(0),
                        unreadMark = false,
                    )
                }
            }

            is RealtimeTelegramEvent.ReadOutbox -> {
                _uiState.update { state ->
                    val nextDialogs = state.dialogs.map { d ->
                        if (d.peer.key == event.peerKey) {
                            val newMax = maxOf(d.readOutboxMaxId, event.maxId)
                            d.copy(
                                readOutboxMaxId = newMax,
                                lastMessageRead = if (d.lastMessageOutgoing) d.topMessageId <= newMax else d.lastMessageRead,
                            )
                        } else {
                            d
                        }
                    }
                    val nextMessages = state.messagesByChat[event.peerKey]?.map { m ->
                        if (m.isOutgoing && m.id > 0 && m.id <= event.maxId) m.copy(isRead = true) else m
                    }
                    state.copy(
                        dialogs = nextDialogs,
                        messagesByChat = if (nextMessages != null) {
                            state.messagesByChat + (event.peerKey to nextMessages)
                        } else {
                            state.messagesByChat
                        },
                    )
                }
            }

            is RealtimeTelegramEvent.DialogPinnedChanged -> {
                updateDialog(event.peerKey) { it.copy(pinned = event.pinned) }
            }

            is RealtimeTelegramEvent.MessageReactionsUpdated -> {
                updateMessageInChat(event.peerKey, event.msgId) {
                    it.copy(reactions = event.reactions)
                }
            }

            is RealtimeTelegramEvent.MessagePollUpdated -> {
                applyPollUpdate(event.pollId, event.poll, event.results)
            }
        }
    }

    private fun updateDialog(peerKey: String, transform: (DialogItem) -> DialogItem) {
        _uiState.update { state ->
            state.copy(
                dialogs = state.dialogs.map { if (it.peer.key == peerKey) transform(it) else it },
            )
        }
    }

    private fun updateMessageInChat(
        peerKey: String,
        messageId: Int,
        transform: (ChatMessage) -> ChatMessage,
    ) {
        _uiState.update { state ->
            val list = state.messagesByChat[peerKey] ?: return@update state
            val updated = list.map { if (it.id == messageId) transform(it) else it }
            state.copy(messagesByChat = state.messagesByChat + (peerKey to updated))
        }
    }

    private fun removeMessagesFromChat(peerKey: String, ids: Set<Int>) {
        _uiState.update { state ->
            val list = state.messagesByChat[peerKey]?.filterNot { it.id in ids } ?: return@update state
            val newest = list.firstOrNull()
            val updatedDialogs = state.dialogs.map { d ->
                if (d.peer.key == peerKey && d.topMessageId in ids) {
                    d.copy(
                        topMessageId = newest?.id ?: 0,
                        lastMessagePreview = newest?.previewSummary().orEmpty(),
                        lastMessageDate = newest?.date ?: d.lastMessageDate,
                        lastMessageOutgoing = newest?.isOutgoing ?: false,
                    )
                } else {
                    d
                }
            }
            state.copy(
                messagesByChat = state.messagesByChat + (peerKey to list),
                dialogs = updatedDialogs,
            )
        }
    }

    private fun applyPollUpdate(pollId: Long, updatedPoll: PollData?, results: PollData) {
        _uiState.update { state ->
            val resultByHex = results.options.associateBy { it.optionHex }
            fun merge(old: PollData): PollData {
                val base = updatedPoll ?: old
                val mergedOpts = base.options.map { opt ->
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
                return base.copy(
                    options = mergedOpts,
                    totalVoters = if (results.totalVoters > 0 || resultByHex.isNotEmpty()) results.totalVoters else base.totalVoters,
                    solution = results.solution ?: base.solution,
                )
            }

            val updatedChats = state.messagesByChat.mapValues { (_, list) ->
                var changed = false
                val next = list.map { msg ->
                    val poll = msg.media?.poll
                    if (poll != null && poll.id == pollId) {
                        changed = true
                        val merged = merge(poll)
                        msg.copy(media = msg.media.copy(poll = merged, title = merged.question))
                    } else {
                        msg
                    }
                }
                if (changed) next else list
            }
            val updatedDiscussion = state.activeDiscussion?.let { disc ->
                val postPoll = disc.postMessage.media?.poll
                val nextPost = if (postPoll != null && postPoll.id == pollId) {
                    val merged = merge(postPoll)
                    disc.postMessage.copy(media = disc.postMessage.media.copy(poll = merged, title = merged.question))
                } else {
                    disc.postMessage
                }
                disc.copy(postMessage = nextPost)
            }
            state.copy(
                messagesByChat = updatedChats,
                activeDiscussion = updatedDiscussion,
            )
        }
    }

    // --- Channels, Admins, Banned/Restricted, Default Rights, Slow Mode, Admin Log, Pinned & Polls ---

    fun resetChannelUsernameCheck() {
        _uiState.update { it.copy(isCheckingUsername = false, channelUsernameAvailable = null) }
    }

    fun checkChannelUsernameAvailability(username: String, channelPeer: TelegramPeerRef? = null) {
        val clean = username.trim().removePrefix("@")
        if (clean.length < 5) {
            _uiState.update { it.copy(isCheckingUsername = false, channelUsernameAvailable = false) }
            return
        }
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUsername = true) }
            runCatching {
                svc.checkChannelUsername(channelPeer, clean)
            }.onSuccess { available ->
                _uiState.update { it.copy(isCheckingUsername = false, channelUsernameAvailable = available) }
            }.onFailure {
                _uiState.update { it.copy(isCheckingUsername = false, channelUsernameAvailable = false) }
            }
        }
    }

    fun createChannelAndConfigure(
        title: String,
        description: String,
        photoUri: Uri?,
        isPublic: Boolean,
        publicUsername: String,
        strings: AFgramStrings,
        onCreated: (DialogItem, String?) -> Unit,
    ) {
        val svc = service ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingOrJoiningChannel = true) }
            try {
                val created = svc.createChannel(cleanTitle, description.trim(), broadcast = true)
                var chat = created.chats.values.firstOrNull()
                    ?: throw IllegalStateException("Channel created but not returned")
                var peer = chat.peerRef

                if (photoUri != null) {
                    runCatching {
                        val draft = mediaCache.inspectAttachmentUri(photoUri, forceAsFile = false)
                        if (draft != null) {
                            val payload = mediaCache.prepareUploadPayload(draft, sendAsFile = false)
                            try {
                                val uploaded = withContext(Dispatchers.IO) {
                                    payload.tempFile.inputStream().use { stream ->
                                        svc.uploadFile(stream, payload.fileName, payload.tempFile.length()) {}
                                    }
                                }
                                val photoUpdates = svc.editChannelPhoto(peer, uploaded)
                                photoUpdates.chats[chat.id]?.let {
                                    chat = it
                                    peer = it.peerRef
                                }
                            } finally {
                                payload.tempFile.delete()
                            }
                        }
                    }
                }

                var inviteLink: String? = null
                val cleanUser = publicUsername.trim().removePrefix("@")
                if (isPublic && cleanUser.isNotBlank()) {
                    svc.updateChannelUsername(peer, cleanUser)
                    chat = chat.copy(username = cleanUser)
                    inviteLink = "https://t.me/$cleanUser"
                } else {
                    inviteLink = runCatching { svc.exportChatInvite(peer) }.getOrNull()
                }

                val dialog = upsertDialogFromCachedChat(chat)
                created.events.forEach { applyRealtimeEvent(it) }
                _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                selectChat(dialog.peer.key)
                loadFullChannelOrChat(dialog.peer.key)
                onCreated(dialog, inviteLink)
            } catch (e: Throwable) {
                _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun joinChannelOrInvite(
        rawInput: String,
        strings: AFgramStrings,
        onJoined: (DialogItem?) -> Unit,
    ) {
        val svc = service ?: return
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingOrJoiningChannel = true) }
            try {
                val parsed = parseTelegramTargetInput(trimmed)
                when (parsed) {
                    is TelegramJoinTarget.InviteHash -> {
                        try {
                            val result = svc.importChatInvite(parsed.hash)
                            val chat = result.chats.values.firstOrNull()
                            val dialog = chat?.let { upsertDialogFromCachedChat(it) }
                            result.events.forEach { applyRealtimeEvent(it) }
                            _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                            if (dialog != null) {
                                selectChat(dialog.peer.key)
                            }
                            showSnackbar(strings.joinChannelButton)
                            onJoined(dialog)
                        } catch (e: TelegramApiException) {
                            if (e.code == TelegramErrorCode.USER_ALREADY_PARTICIPANT) {
                                val check = runCatching { svc.checkChatInvite(parsed.hash) }.getOrNull()
                                val existingDialog = check?.existingChat?.let { upsertDialogFromCachedChat(it) }
                                _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                                if (existingDialog != null) {
                                    selectChat(existingDialog.peer.key)
                                    onJoined(existingDialog)
                                } else {
                                    showSnackbar(strings.errAlreadyParticipant)
                                    onJoined(null)
                                }
                            } else {
                                throw e
                            }
                        }
                    }

                    is TelegramJoinTarget.Username -> {
                        val resolved = svc.resolveUsername(parsed.username)
                            ?: throw TelegramApiException(TelegramErrorCode.USERNAME_INVALID, "USERNAME_INVALID")
                        if (resolved.peer.kind == PeerKind.CHANNEL) {
                            val joinUpdates = svc.joinChannel(resolved.peer)
                            val chat = joinUpdates.chats[resolved.peer.id] ?: resolved.chat
                            val dialog = chat?.let { upsertDialogFromCachedChat(it.copy(left = false)) }
                            joinUpdates.events.forEach { applyRealtimeEvent(it) }
                            _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                            if (dialog != null) {
                                selectChat(dialog.peer.key)
                            }
                            onJoined(dialog)
                        } else if (resolved.user != null) {
                            val dialog = upsertDialogFromCachedUser(resolved.user)
                            _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                            selectChat(dialog.peer.key)
                            onJoined(dialog)
                        } else {
                            _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                            showSnackbar(strings.errUsernameInvalid)
                        }
                    }

                    null -> {
                        _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                        showSnackbar(strings.errInviteInvalid)
                    }
                }
            } catch (e: Throwable) {
                _uiState.update { it.copy(isCreatingOrJoiningChannel = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun subscribeChannel(dialog: DialogItem, strings: AFgramStrings) {
        val svc = service ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) return
        viewModelScope.launch {
            runCatching { svc.joinChannel(dialog.peer) }
                .onSuccess { res ->
                    res.chats[dialog.peer.id]?.let { upsertDialogFromCachedChat(it.copy(left = false)) }
                    updateDialog(dialog.peer.key) { it.copy(left = false) }
                    loadFullChannelOrChat(dialog.peer.key)
                }
                .onFailure { showSnackbar(mapMediaErrorToMessage(it, strings)) }
        }
    }

    fun leaveChannel(dialog: DialogItem, strings: AFgramStrings) {
        val svc = service ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) return
        viewModelScope.launch {
            runCatching { svc.leaveChannel(dialog.peer) }
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            dialogs = state.dialogs.filterNot { it.peer.key == dialog.peer.key },
                            messagesByChat = state.messagesByChat - dialog.peer.key,
                            activePeerKey = if (state.activePeerKey == dialog.peer.key) null else state.activePeerKey,
                        )
                    }
                    showSnackbar(strings.leaveChannelButton)
                }
                .onFailure { showSnackbar(mapMediaErrorToMessage(it, strings)) }
        }
    }

    fun loadFullChannelOrChat(peerKey: String) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (dialog.peer.kind == PeerKind.USER) return

        viewModelScope.launch {
            runCatching {
                if (dialog.peer.kind == PeerKind.CHANNEL) {
                    svc.getFullChannel(dialog.peer)
                } else {
                    svc.getFullChat(dialog.peer.id)
                }
            }.onSuccess { full ->
                if (full != null) {
                    _uiState.update { state ->
                        val nextChats = state.chatsCache + full.chats
                        val nextUsers = state.usersCache + full.users
                        val nextDialogs = state.dialogs.map { d ->
                            if (d.peer.key == peerKey) {
                                d.copy(
                                    participantsCount = full.info.participantsCount ?: d.participantsCount,
                                    defaultBannedRights = full.info.defaultBannedRights ?: d.defaultBannedRights,
                                    username = full.info.chat?.username ?: d.username,
                                    slowmodeEnabled = full.info.slowmodeSeconds > 0 || d.slowmodeEnabled,
                                    isCreator = full.info.chat?.isCreator ?: d.isCreator,
                                    adminRights = full.info.chat?.adminRights ?: d.adminRights,
                                    bannedRights = full.info.chat?.bannedRights ?: d.bannedRights,
                                )
                            } else {
                                d
                            }
                        }
                        val nextParticipants = if (full.basicParticipants.isNotEmpty()) {
                            state.participantsByChat + (peerKey to full.basicParticipants)
                        } else {
                            state.participantsByChat
                        }
                        val nextAdmins = if (full.basicParticipants.isNotEmpty()) {
                            val basicAdmins = full.basicParticipants.filter {
                                it.role == ParticipantRole.CREATOR || it.role == ParticipantRole.ADMIN
                            }
                            state.adminsByChat + (peerKey to basicAdmins)
                        } else {
                            state.adminsByChat
                        }
                        state.copy(
                            channelFullByPeer = state.channelFullByPeer + (peerKey to full.info),
                            chatsCache = nextChats,
                            usersCache = nextUsers,
                            dialogs = nextDialogs,
                            participantsByChat = nextParticipants,
                            adminsByChat = nextAdmins,
                        )
                    }
                }
            }
        }
    }

    fun loadPinnedMessages(peerKey: String) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPinned = true) }
            runCatching {
                svc.searchMessages(dialog.peer, TlIds.INPUT_MESSAGES_FILTER_PINNED, limit = 50)
            }.onSuccess { page ->
                _uiState.update { state ->
                    state.copy(
                        pinnedMessagesByChat = state.pinnedMessagesByChat + (peerKey to page.messages),
                        usersCache = state.usersCache + page.users,
                        chatsCache = state.chatsCache + page.chats,
                        isLoadingPinned = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingPinned = false) }
            }
        }
    }

    fun loadSharedMedia(peerKey: String, tab: SharedMediaTab) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val filterCtor = when (tab) {
            SharedMediaTab.MEDIA -> TlIds.INPUT_MESSAGES_FILTER_PHOTO_VIDEO
            SharedMediaTab.FILES -> TlIds.INPUT_MESSAGES_FILTER_DOCUMENT
            SharedMediaTab.AUDIO -> TlIds.INPUT_MESSAGES_FILTER_MUSIC
            SharedMediaTab.LINKS -> TlIds.INPUT_MESSAGES_FILTER_URL
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSharedMedia = true) }
            runCatching {
                svc.searchMessages(dialog.peer, filterCtor, limit = 50)
            }.onSuccess { page ->
                _uiState.update { state ->
                    val perChat = state.sharedMediaByChatAndTab[peerKey].orEmpty() + (tab to page.messages)
                    state.copy(
                        sharedMediaByChatAndTab = state.sharedMediaByChatAndTab + (peerKey to perChat),
                        usersCache = state.usersCache + page.users,
                        chatsCache = state.chatsCache + page.chats,
                        isLoadingSharedMedia = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingSharedMedia = false) }
            }
        }
    }

    fun loadChannelMembers(peerKey: String, query: String = "") {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) {
            loadFullChannelOrChat(peerKey)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingParticipants = true) }
            runCatching {
                val filter = if (query.isBlank()) {
                    TelegramMessengerService.ParticipantFilterKind.RECENT
                } else {
                    TelegramMessengerService.ParticipantFilterKind.SEARCH
                }
                svc.getChannelParticipants(dialog.peer, filter, queryText = query.trim(), limit = 80)
            }.onSuccess { page ->
                _uiState.update { state ->
                    state.copy(
                        participantsByChat = state.participantsByChat + (peerKey to page.items),
                        usersCache = state.usersCache + page.users,
                        chatsCache = state.chatsCache + page.chats,
                        isLoadingParticipants = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingParticipants = false) }
            }
        }
    }

    fun loadChannelAdmins(peerKey: String) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) {
            loadFullChannelOrChat(peerKey)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingParticipants = true) }
            runCatching {
                svc.getChannelParticipants(dialog.peer, TelegramMessengerService.ParticipantFilterKind.ADMINS, limit = 80)
            }.onSuccess { page ->
                _uiState.update { state ->
                    state.copy(
                        adminsByChat = state.adminsByChat + (peerKey to page.items),
                        usersCache = state.usersCache + page.users,
                        chatsCache = state.chatsCache + page.chats,
                        isLoadingParticipants = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingParticipants = false) }
            }
        }
    }

    fun loadChannelBanned(peerKey: String) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingParticipants = true) }
            runCatching {
                val kicked = svc.getChannelParticipants(dialog.peer, TelegramMessengerService.ParticipantFilterKind.KICKED, limit = 50)
                val restricted = svc.getChannelParticipants(dialog.peer, TelegramMessengerService.ParticipantFilterKind.BANNED, limit = 50)
                val merged = (kicked.items + restricted.items).distinctBy { it.user.id }
                Triple(merged, kicked.users + restricted.users, kicked.chats + restricted.chats)
            }.onSuccess { (items, users, chats) ->
                _uiState.update { state ->
                    state.copy(
                        bannedByChat = state.bannedByChat + (peerKey to items),
                        usersCache = state.usersCache + users,
                        chatsCache = state.chatsCache + chats,
                        isLoadingParticipants = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingParticipants = false) }
            }
        }
    }

    fun saveAdminRights(
        peerKey: String,
        user: CachedUser,
        rights: ChatAdminRights,
        rank: String,
        strings: AFgramStrings,
    ) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        viewModelScope.launch {
            runCatching {
                if (dialog.peer.kind == PeerKind.CHANNEL) {
                    val events = svc.editChannelAdmin(dialog.peer, user, rights, rank)
                    events.forEach { applyRealtimeEvent(it) }
                } else {
                    svc.editBasicChatAdmin(dialog.peer.id, user, isAdmin = rights.hasAnyRight)
                }
            }.onSuccess {
                showSnackbar(strings.changesSavedFeedback)
                loadChannelAdmins(peerKey)
                loadChannelMembers(peerKey)
            }.onFailure {
                showSnackbar(mapMediaErrorToMessage(it, strings))
            }
        }
    }

    fun removeAdmin(peerKey: String, user: CachedUser, strings: AFgramStrings) {
        saveAdminRights(peerKey, user, ChatAdminRights(), "", strings)
    }

    fun editBannedRights(
        peerKey: String,
        user: CachedUser,
        rights: ChatBannedRights,
        strings: AFgramStrings,
    ) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) return
        viewModelScope.launch {
            runCatching {
                val events = svc.editBannedParticipant(dialog.peer, user, rights)
                events.forEach { applyRealtimeEvent(it) }
            }.onSuccess {
                showSnackbar(strings.changesSavedFeedback)
                loadChannelBanned(peerKey)
                loadChannelMembers(peerKey)
            }.onFailure {
                showSnackbar(mapMediaErrorToMessage(it, strings))
            }
        }
    }

    fun updateDefaultBannedRights(
        peerKey: String,
        rights: ChatBannedRights,
        strings: AFgramStrings,
    ) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        viewModelScope.launch {
            runCatching {
                val events = svc.editDefaultBannedRights(dialog.peer, rights)
                events.forEach { applyRealtimeEvent(it) }
            }.onSuccess {
                updateDialog(peerKey) { it.copy(defaultBannedRights = rights) }
                _uiState.update { state ->
                    val existingFull = state.channelFullByPeer[peerKey]
                    if (existingFull != null) {
                        state.copy(channelFullByPeer = state.channelFullByPeer + (peerKey to existingFull.copy(defaultBannedRights = rights)))
                    } else {
                        state
                    }
                }
                showSnackbar(strings.changesSavedFeedback)
            }.onFailure {
                showSnackbar(mapMediaErrorToMessage(it, strings))
            }
        }
    }

    fun setSlowMode(peerKey: String, seconds: Int, strings: AFgramStrings) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) return
        viewModelScope.launch {
            runCatching {
                val events = svc.toggleSlowMode(dialog.peer, seconds)
                events.forEach { applyRealtimeEvent(it) }
            }.onSuccess {
                updateDialog(peerKey) { it.copy(slowmodeEnabled = seconds > 0) }
                _uiState.update { state ->
                    val existingFull = state.channelFullByPeer[peerKey]
                    if (existingFull != null) {
                        state.copy(channelFullByPeer = state.channelFullByPeer + (peerKey to existingFull.copy(slowmodeSeconds = seconds)))
                    } else {
                        state
                    }
                }
                showSnackbar(strings.changesSavedFeedback)
            }.onFailure {
                showSnackbar(mapMediaErrorToMessage(it, strings))
            }
        }
    }

    fun loadAdminLog(peerKey: String, query: String = "") {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        if (dialog.peer.kind != PeerKind.CHANNEL) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAdminLog = true) }
            runCatching {
                svc.getAdminLog(dialog.peer, queryText = query, limit = 60)
            }.onSuccess { events ->
                _uiState.update {
                    it.copy(
                        adminLogByChat = it.adminLogByChat + (peerKey to events),
                        isLoadingAdminLog = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingAdminLog = false) }
            }
        }
    }

    fun openPostComments(channelDialog: DialogItem, postMessage: ChatMessage, strings: AFgramStrings) {
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeDiscussion = DiscussionThreadState(
                        sourcePeerKey = channelDialog.peer.key,
                        postMessage = postMessage,
                        discussionPeer = channelDialog.peer,
                        rootMessageId = postMessage.id,
                        isLoading = true,
                    ),
                )
            }
            try {
                val disc = svc.getDiscussionMessage(channelDialog.peer, postMessage.id)
                val rootMsg = disc?.discussionMessages?.firstOrNull()
                if (disc == null || rootMsg == null) {
                    _uiState.update { it.copy(activeDiscussion = null) }
                    showSnackbar(strings.noCommentsYet)
                    return@launch
                }
                val discChannelId = disc.chats.keys.firstOrNull { it != channelDialog.peer.id }
                    ?: postMessage.repliesChannelId
                    ?: disc.chats.keys.firstOrNull()
                val discChat = discChannelId?.let { disc.chats[it] }
                val discussionPeer = discChat?.peerRef ?: TelegramPeerRef(
                    kind = PeerKind.CHANNEL,
                    id = discChannelId ?: channelDialog.peer.id,
                    accessHash = _uiState.value.chatsCache[discChannelId]?.accessHash ?: 0L,
                )
                val repliesPage = svc.getReplies(channelDialog.peer, postMessage.id, limit = 60)
                _uiState.update { state ->
                    state.copy(
                        usersCache = state.usersCache + disc.users + repliesPage.users,
                        chatsCache = state.chatsCache + disc.chats + repliesPage.chats,
                        activeDiscussion = DiscussionThreadState(
                            sourcePeerKey = channelDialog.peer.key,
                            postMessage = postMessage,
                            discussionPeer = discussionPeer,
                            rootMessageId = rootMsg.id,
                            replyMessages = repliesPage.messages.sortedBy { it.id },
                            users = state.usersCache + disc.users + repliesPage.users,
                            isLoading = false,
                        ),
                    )
                }
            } catch (e: Throwable) {
                _uiState.update { it.copy(activeDiscussion = null) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun closePostComments() {
        _uiState.update { it.copy(activeDiscussion = null) }
    }

    fun sendDiscussionComment(text: String, strings: AFgramStrings) {
        val svc = service ?: return
        val thread = _uiState.value.activeDiscussion ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty() || thread.isSending) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(activeDiscussion = state.activeDiscussion?.copy(isSending = true))
            }
            try {
                val res = svc.sendMessage(
                    peer = thread.discussionPeer,
                    text = trimmed,
                    replyToMsgId = thread.rootMessageId,
                )
                val nowSec = (System.currentTimeMillis() / 1000L).toInt()
                val localUser = _uiState.value.currentUser
                val appendedFromEvents = res.events
                    .filterIsInstance<RealtimeTelegramEvent.NewMessage>()
                    .map { it.message }
                    .filter { it.text == trimmed || it.id == res.messageId }
                val fallbackMsg = ChatMessage(
                    id = res.messageId ?: tempMsgIdCounter.decrementAndGet(),
                    peerKey = thread.discussionPeer.key,
                    senderId = localUser?.id,
                    senderName = localUser?.displayName,
                    isOutgoing = true,
                    date = nowSec,
                    text = trimmed,
                    replyToMsgId = thread.rootMessageId,
                )
                val newMsg = appendedFromEvents.firstOrNull() ?: fallbackMsg

                _uiState.update { state ->
                    val current = state.activeDiscussion ?: return@update state
                    val nextReplies = (current.replyMessages + newMsg).distinctBy { it.id }.sortedBy { it.id }
                    state.copy(
                        activeDiscussion = current.copy(
                            replyMessages = nextReplies,
                            isSending = false,
                        ),
                    )
                }
                updateMessageInChat(thread.sourcePeerKey, thread.postMessage.id) { post ->
                    post.copy(repliesCount = (post.repliesCount ?: 0) + 1)
                }
            } catch (e: Throwable) {
                _uiState.update { state ->
                    state.copy(activeDiscussion = state.activeDiscussion?.copy(isSending = false))
                }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun sendPoll(draft: PollDraft, strings: AFgramStrings) {
        val svc = service ?: return
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: return
        val dialog = state.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val replyToId = (state.composerMode as? ComposerMode.Reply)?.message?.id
        _uiState.update {
            it.copy(
                composerMode = if (it.composerMode is ComposerMode.Reply) ComposerMode.Normal else it.composerMode,
            )
        }

        viewModelScope.launch {
            runCatching {
                svc.sendPoll(dialog.peer, draft, replyToMsgId = replyToId)
            }.onSuccess { sent ->
                sent.events.forEach { applyRealtimeEvent(it) }
                if (sent.events.none { it is RealtimeTelegramEvent.NewMessage }) {
                    loadChatHistory(peerKey, offsetId = 0)
                }
            }.onFailure { err ->
                showSnackbar(mapMediaErrorToMessage(err, strings))
            }
        }
    }

    fun votePoll(message: ChatMessage, chosenOptions: List<ByteArray>, strings: AFgramStrings) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == message.peerKey } ?: return
        val currentPoll = message.media?.poll ?: return
        if (currentPoll.isClosed) return
        if (currentPoll.isQuiz && currentPoll.hasVoted) return

        viewModelScope.launch {
            runCatching {
                svc.sendVote(dialog.peer, message.id, chosenOptions)
            }.onSuccess { events ->
                events.forEach { applyRealtimeEvent(it) }
            }.onFailure { err ->
                showSnackbar(mapMediaErrorToMessage(err, strings))
            }
        }
    }

    private fun upsertDialogFromCachedChat(chat: CachedChat): DialogItem {
        val peer = chat.peerRef
        val existing = _uiState.value.dialogs.firstOrNull { it.peer.key == peer.key }
        val nowSec = (System.currentTimeMillis() / 1000L).toInt()
        val item = (existing ?: DialogItem(
            peer = peer,
            title = chat.title,
            initials = chat.initials,
            avatarColorIndex = avatarColorIndexFor(chat.id),
            lastMessageDate = nowSec,
        )).copy(
            peer = peer,
            title = chat.title,
            initials = chat.initials,
            isVerified = chat.isVerified,
            photoId = chat.photoId ?: existing?.photoId,
            isGroup = chat.isGroup,
            isChannel = chat.isChannel,
            participantsCount = chat.participantsCount ?: existing?.participantsCount,
            isCreator = chat.isCreator,
            left = chat.left,
            adminRights = chat.adminRights ?: existing?.adminRights,
            bannedRights = chat.bannedRights ?: existing?.bannedRights,
            defaultBannedRights = chat.defaultBannedRights ?: existing?.defaultBannedRights,
            username = chat.username ?: existing?.username,
            slowmodeEnabled = chat.slowmodeEnabled,
        )
        _uiState.update { state ->
            val filtered = state.dialogs.filterNot { it.peer.key == peer.key }
            state.copy(
                dialogs = listOf(item) + filtered,
                chatsCache = state.chatsCache + (chat.id to chat),
            )
        }
        return item
    }

    private fun upsertDialogFromCachedUser(user: CachedUser): DialogItem {
        val peer = user.peerRef
        val existing = _uiState.value.dialogs.firstOrNull { it.peer.key == peer.key }
        val nowSec = (System.currentTimeMillis() / 1000L).toInt()
        val item = existing ?: DialogItem(
            peer = peer,
            title = user.displayName,
            initials = user.initials,
            avatarColorIndex = avatarColorIndexFor(user.id),
            isVerified = user.isVerified,
            photoId = user.photoId,
            lastMessageDate = nowSec,
            username = user.username,
        )
        _uiState.update { state ->
            val filtered = state.dialogs.filterNot { it.peer.key == peer.key }
            state.copy(
                dialogs = listOf(item) + filtered,
                usersCache = state.usersCache + (user.id to user),
            )
        }
        return item
    }

    private sealed interface TelegramJoinTarget {
        data class InviteHash(val hash: String) : TelegramJoinTarget
        data class Username(val username: String) : TelegramJoinTarget
    }

    private fun parseTelegramTargetInput(raw: String): TelegramJoinTarget? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val cleaned = s
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        if (cleaned.startsWith("t.me/", ignoreCase = true) ||
            cleaned.startsWith("telegram.me/", ignoreCase = true)
        ) {
            val path = cleaned.substringAfter('/').trim().trim('/')
            if (path.isEmpty()) return null
            return when {
                path.startsWith("+") -> TelegramJoinTarget.InviteHash(path.removePrefix("+").substringBefore('?'))
                path.startsWith("joinchat/", ignoreCase = true) ->
                    TelegramJoinTarget.InviteHash(path.substringAfter('/').substringBefore('?'))
                else -> TelegramJoinTarget.Username(path.substringBefore('/').substringBefore('?'))
            }
        }
        if (s.startsWith("+") && !s.contains(' ')) {
            return TelegramJoinTarget.InviteHash(s.removePrefix("+"))
        }
        val handle = s.removePrefix("@").trim()
        if (handle.matches(Regex("[A-Za-z][A-Za-z0-9_]{3,31}"))) {
            return TelegramJoinTarget.Username(handle)
        }
        return null
    }

    // --- Settings, My Profile, Storage, Devices & Wallpaper ---

    fun syncAppSettings(settings: AppSettings) {
        val prevWallpaper = _uiState.value.appSettings.wallpaper
        _uiState.update { it.copy(appSettings = settings) }
        val nextWallpaper = settings.wallpaper
        if (nextWallpaper.type == WallpaperType.CUSTOM_IMAGE && !nextWallpaper.customImagePath.isNullOrBlank()) {
            if (prevWallpaper.customImagePath != nextWallpaper.customImagePath ||
                prevWallpaper.blurred != nextWallpaper.blurred ||
                _uiState.value.wallpaperBitmap == null
            ) {
                viewModelScope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        mediaCache.loadWallpaperBitmap(nextWallpaper.customImagePath, nextWallpaper.blurred)
                    }
                    _uiState.update { it.copy(wallpaperBitmap = bmp) }
                }
            }
        } else if (_uiState.value.wallpaperBitmap != null) {
            _uiState.update { it.copy(wallpaperBitmap = null) }
        }
    }

    suspend fun saveCustomWallpaperFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        mediaCache.saveCustomWallpaper(uri)
    }

    suspend fun loadWallpaperPreviewBitmap(path: String?, blurred: Boolean): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) null else mediaCache.loadWallpaperBitmap(path, blurred)
    }

    private fun isOnWifiNetwork(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun shouldAutoDownload(kind: MediaKind, sizeBytes: Long?): Boolean {
        val settings = _uiState.value.appSettings
        val rule = if (isOnWifiNetwork()) settings.autoDownloadWifi else settings.autoDownloadMobile
        val maxBytes = rule.maxFileSizeMb.coerceAtLeast(1) * 1024L * 1024L
        if (sizeBytes != null && sizeBytes > maxBytes) return false
        return when (kind) {
            MediaKind.PHOTO -> rule.photos
            MediaKind.VIDEO -> rule.videos
            MediaKind.FILE -> rule.files
            MediaKind.VOICE -> rule.voice
            else -> false
        }
    }

    private fun triggerAutoDownloadsForMessages(messages: List<ChatMessage>) {
        messages.take(12).forEach { msg ->
            val media = msg.media ?: return@forEach
            if (!shouldAutoDownload(media.kind, media.fileSizeBytes)) return@forEach
            val photoRef = media.photoRef
            if (media.kind == MediaKind.PHOTO && photoRef != null) {
                requestPhotoMedia(photoRef)
                return@forEach
            }
            val docRef = media.documentRef ?: return@forEach
            if (media.kind == MediaKind.VIDEO || media.kind == MediaKind.FILE || media.kind == MediaKind.VOICE) {
                val resolvedName = mediaCache.effectiveDocumentFileName(media.title, media.mimeType, docRef.id)
                if (mediaCache.getCachedDocumentFileIfExists(docRef.cacheKey, resolvedName) == null &&
                    !downloadJobs.containsKey(docRef.cacheKey)
                ) {
                    val svc = service ?: return
                    val job = viewModelScope.launch {
                        val ext = resolvedName.substringAfterLast('.', "").ifBlank { "bin" }
                        val part = mediaCache.allocateTempDownloadFile(docRef.cacheKey, ext) ?: return@launch
                        try {
                            withContext(Dispatchers.IO) {
                                FileOutputStream(part).use { out ->
                                    svc.downloadDocumentToStream(
                                        ref = docRef,
                                        thumbType = "",
                                        outStream = out,
                                        expectedBytes = media.fileSizeBytes ?: 0L,
                                    ) {}
                                }
                            }
                            val committed = withContext(Dispatchers.IO) {
                                mediaCache.commitDocumentFile(docRef.cacheKey, resolvedName, part)
                            }
                            if (committed != null) {
                                _uiState.update { cur ->
                                    cur.copy(
                                        mediaTransfers = cur.mediaTransfers + (docRef.cacheKey to MediaTransferState(
                                            isDownloading = false,
                                            progress = 1f,
                                            localFilePath = committed.absolutePath,
                                        )),
                                    )
                                }
                            } else {
                                part.delete()
                            }
                        } catch (_: Throwable) {
                            part.delete()
                        } finally {
                            downloadJobs.remove(docRef.cacheKey)
                        }
                    }
                    downloadJobs[docRef.cacheKey] = job
                }
            }
        }
    }

    fun loadSelfProfile(strings: AFgramStrings) {
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingProfile = true) }
            try {
                val full = svc.getFullSelfUser()
                val photos = runCatching { svc.getUserProfilePhotos(limit = 30) }.getOrDefault(emptyList())
                val mergedPhotos = (photos + full?.profilePhotos.orEmpty()).distinctBy { it.id }
                val fallbackUser = full?.user
                    ?: _uiState.value.currentUser
                    ?: TelegramUser(0L, "", null, null, null)
                val profile = (full ?: UserFullProfile(user = fallbackUser)).copy(
                    profilePhotos = mergedPhotos,
                    user = fallbackUser,
                )
                _uiState.update {
                    it.copy(
                        selfProfile = profile,
                        currentUser = profile.user,
                        isLoadingProfile = false,
                    )
                }
                mergedPhotos.forEach { ref -> requestPhotoMedia(ref) }
                requestAvatar(TelegramPeerRef(PeerKind.USER, profile.user.id, 0L), profile.user.photoId)
            } catch (e: Throwable) {
                _uiState.update { it.copy(isLoadingProfile = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun resetSelfUsernameCheck() {
        _uiState.update { it.copy(isCheckingSelfUsername = false, usernameAvailable = null) }
    }

    fun checkSelfUsernameAvailability(rawUsername: String, currentUsername: String?) {
        val clean = rawUsername.trim().removePrefix("@")
        if (clean.isEmpty()) {
            _uiState.update { it.copy(isCheckingSelfUsername = false, usernameAvailable = true) }
            return
        }
        if (clean.equals(currentUsername?.trim()?.removePrefix("@"), ignoreCase = true)) {
            _uiState.update { it.copy(isCheckingSelfUsername = false, usernameAvailable = true) }
            return
        }
        if (!clean.matches(Regex("[A-Za-z][A-Za-z0-9_]{4,31}"))) {
            _uiState.update { it.copy(isCheckingSelfUsername = false, usernameAvailable = false) }
            return
        }
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingSelfUsername = true) }
            runCatching {
                svc.checkAccountUsername(clean)
            }.onSuccess { available ->
                _uiState.update { it.copy(isCheckingSelfUsername = false, usernameAvailable = available) }
            }.onFailure {
                _uiState.update { it.copy(isCheckingSelfUsername = false, usernameAvailable = false) }
            }
        }
    }

    fun saveSelfProfile(
        firstName: String,
        lastName: String,
        bio: String,
        username: String,
        strings: AFgramStrings,
        onUserUpdated: (TelegramUser) -> Unit,
        onSaved: () -> Unit = {},
    ) {
        val svc = service ?: return
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val cleanBio = bio.trim()
        val cleanUsername = username.trim().removePrefix("@")

        if (cleanFirst.isEmpty()) {
            showSnackbar(strings.errFirstNameInvalid)
            return
        }
        if (cleanBio.length > 70) {
            showSnackbar(strings.errAboutTooLong)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true) }
            try {
                val updatedPair = svc.updateProfile(
                    firstName = cleanFirst,
                    lastName = cleanLast,
                    about = cleanBio,
                )
                var latestUser = updatedPair?.first
                    ?: (_uiState.value.currentUser ?: TelegramUser(0L, cleanFirst, cleanLast.ifBlank { null }, null, null))

                val previousUsername = (_uiState.value.selfProfile?.user?.username
                    ?: _uiState.value.currentUser?.username).orEmpty()
                if (!cleanUsername.equals(previousUsername, ignoreCase = false)) {
                    val usernamePair = svc.updateAccountUsername(cleanUsername)
                    if (usernamePair != null) {
                        latestUser = usernamePair.first
                    } else {
                        latestUser = latestUser.copy(username = cleanUsername.ifBlank { null })
                    }
                }

                val nextUser = latestUser.copy(
                    firstName = cleanFirst,
                    lastName = cleanLast.ifBlank { null },
                    username = cleanUsername.ifBlank { null },
                )
                _uiState.update { state ->
                    state.copy(
                        currentUser = nextUser,
                        selfProfile = (state.selfProfile ?: UserFullProfile(user = nextUser, about = cleanBio)).copy(
                            user = nextUser,
                            about = cleanBio,
                        ),
                        isSavingProfile = false,
                    )
                }
                onUserUpdated(nextUser)
                showSnackbar(strings.profileSavedFeedback)
                onSaved()
            } catch (e: Throwable) {
                _uiState.update { it.copy(isSavingProfile = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun uploadSelfProfilePhoto(
        croppedBitmap: Bitmap,
        strings: AFgramStrings,
        onUserUpdated: (TelegramUser) -> Unit,
    ) {
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true) }
            var tempFile: File? = null
            try {
                tempFile = withContext(Dispatchers.IO) {
                    mediaCache.writeCroppedBitmapTempFile(croppedBitmap)
                } ?: error("Failed to encode image")
                val uploadedInput = withContext(Dispatchers.IO) {
                    tempFile.inputStream().use { stream ->
                        svc.uploadFile(
                            bytesStream = stream,
                            fileName = tempFile.name,
                            totalBytes = tempFile.length(),
                        ) {}
                    }
                }
                val uploadedRef = svc.uploadProfilePhoto(uploadedInput)
                val full = svc.getFullSelfUser()
                val photos = runCatching { svc.getUserProfilePhotos(limit = 30) }.getOrDefault(emptyList())
                val mergedPhotos = (listOfNotNull(uploadedRef) + photos + full?.profilePhotos.orEmpty()).distinctBy { it.id }
                val baseUser = full?.user ?: _uiState.value.currentUser
                val updatedUser = baseUser?.let { u ->
                    if (uploadedRef != null) u.copy(photoId = uploadedRef.id) else u
                }
                val fallbackProfile = full ?: updatedUser?.let { UserFullProfile(user = it) }
                _uiState.update { state ->
                    state.copy(
                        currentUser = updatedUser ?: state.currentUser,
                        selfProfile = fallbackProfile?.copy(
                            user = updatedUser ?: fallbackProfile.user,
                            profilePhotoId = uploadedRef?.id ?: fallbackProfile.profilePhotoId,
                            profilePhotos = mergedPhotos,
                        ) ?: state.selfProfile,
                        isSavingProfile = false,
                    )
                }
                updatedUser?.let {
                    onUserUpdated(it)
                    requestAvatar(TelegramPeerRef(PeerKind.USER, it.id, 0L), it.photoId)
                }
                mergedPhotos.forEach { requestPhotoMedia(it) }
                showSnackbar(strings.profileSavedFeedback)
            } catch (e: Throwable) {
                _uiState.update { it.copy(isSavingProfile = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            } finally {
                tempFile?.delete()
            }
        }
    }

    fun deleteSelfProfilePhoto(
        photoRef: TelegramPhotoRef,
        strings: AFgramStrings,
        onUserUpdated: (TelegramUser) -> Unit,
    ) {
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true) }
            try {
                svc.deleteProfilePhotos(listOf(photoRef))
                val full = svc.getFullSelfUser()
                val photos = runCatching { svc.getUserProfilePhotos(limit = 30) }.getOrDefault(emptyList())
                val remaining = (photos + full?.profilePhotos.orEmpty())
                    .distinctBy { it.id }
                    .filterNot { it.id == photoRef.id }
                val nextPhotoId = remaining.firstOrNull()?.id
                val updatedUser = (full?.user ?: _uiState.value.currentUser)?.copy(photoId = nextPhotoId)
                val fallbackProfile = full ?: updatedUser?.let { UserFullProfile(user = it) }
                _uiState.update { state ->
                    state.copy(
                        currentUser = updatedUser ?: state.currentUser,
                        selfProfile = fallbackProfile?.copy(
                            user = updatedUser ?: fallbackProfile.user,
                            profilePhotoId = nextPhotoId,
                            profilePhotos = remaining,
                        ) ?: state.selfProfile,
                        isSavingProfile = false,
                    )
                }
                updatedUser?.let {
                    onUserUpdated(it)
                    requestAvatar(TelegramPeerRef(PeerKind.USER, it.id, 0L), it.photoId)
                }
                showSnackbar(strings.profileSavedFeedback)
            } catch (e: Throwable) {
                _uiState.update { it.copy(isSavingProfile = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun loadStorageBreakdown() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCache = true) }
            val breakdown = withContext(Dispatchers.IO) {
                mediaCache.computeCacheBreakdown()
            }
            _uiState.update { it.copy(cacheBreakdown = breakdown, isLoadingCache = false) }
        }
    }

    fun clearAllMediaCache(strings: AFgramStrings) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCache = true) }
            withContext(Dispatchers.IO) {
                mediaCache.clearAllDiskCache()
                avatarCache.clearAllDiskCache()
            }
            mediaCache.clearMemory()
            avatarCache.clearMemory()
            _uiState.update {
                it.copy(
                    cacheBreakdown = MediaCacheBreakdown(),
                    mediaTransfers = emptyMap(),
                    photoBitmaps = emptyMap(),
                    blurredThumbs = emptyMap(),
                    isLoadingCache = false,
                )
            }
            showSnackbar(strings.cacheClearedFeedback)
        }
    }

    fun loadActiveSessions(strings: AFgramStrings) {
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSessions = true) }
            try {
                val list = svc.getAuthorizations()
                _uiState.update { it.copy(activeSessions = list, isLoadingSessions = false) }
            } catch (e: Throwable) {
                _uiState.update { it.copy(isLoadingSessions = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun terminateSession(hash: Long, strings: AFgramStrings) {
        val svc = service ?: return
        viewModelScope.launch {
            try {
                svc.resetAuthorization(hash)
                _uiState.update { state ->
                    state.copy(activeSessions = state.activeSessions.filterNot { it.hash == hash })
                }
                showSnackbar(strings.sessionTerminatedFeedback)
            } catch (e: Throwable) {
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun terminateAllOtherSessions(strings: AFgramStrings) {
        val svc = service ?: return
        viewModelScope.launch {
            try {
                svc.resetAllOtherAuthorizations()
                _uiState.update { state ->
                    state.copy(activeSessions = state.activeSessions.filter { it.isCurrent })
                }
                showSnackbar(strings.sessionTerminatedFeedback)
            } catch (e: Throwable) {
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    // --- Lifecycle, Background Notifications, Global Search, In-Chat Search & Stickers/GIFs ---

    fun syncStrings(strings: AFgramStrings) {
        currentStrings = strings
    }

    fun setAppForegroundState(inForeground: Boolean) {
        isAppInForeground = inForeground
        if (inForeground) {
            _uiState.value.activePeerKey?.let { activeKey ->
                NotificationHelper.cancelForPeer(getApplication(), activeKey)
            }
        }
    }

    fun openChatFromNotification(peerKindName: String, peerId: Long, accessHash: Long) {
        val kind = runCatching { PeerKind.valueOf(peerKindName) }.getOrNull() ?: return
        val svc = service
        if (svc == null || _uiState.value.isLoadingDialogs) {
            pendingNotificationPeer = Triple(kind, peerId, accessHash)
            return
        }
        val peer = TelegramPeerRef(kind, peerId, accessHash)
        val existing = _uiState.value.dialogs.firstOrNull { it.peer.key == peer.key }
        if (existing != null) {
            selectChat(existing.peer.key)
            return
        }
        val user = if (kind == PeerKind.USER) _uiState.value.usersCache[peerId] else null
        val chat = if (kind != PeerKind.USER) _uiState.value.chatsCache[peerId] else null
        when {
            user != null -> selectChat(upsertDialogFromCachedUser(user).peer.key)
            chat != null -> selectChat(upsertDialogFromCachedChat(chat).peer.key)
            else -> {
                val nowSec = (System.currentTimeMillis() / 1000L).toInt()
                val title = if (kind == PeerKind.USER) "User $peerId" else "Chat $peerId"
                val stub = DialogItem(
                    peer = peer,
                    title = title,
                    initials = title.take(2).uppercase(),
                    avatarColorIndex = avatarColorIndexFor(peerId),
                    lastMessageDate = nowSec,
                    isGroup = kind == PeerKind.CHAT,
                    isChannel = kind == PeerKind.CHANNEL,
                )
                _uiState.update { state -> state.copy(dialogs = listOf(stub) + state.dialogs) }
                selectChat(peer.key)
            }
        }
    }

    private fun maybePostBackgroundNotification(
        msg: ChatMessage,
        eventUsers: Map<Long, CachedUser>,
        eventChats: Map<Long, CachedChat>,
    ) {
        val state = _uiState.value
        val notifSettings = state.appSettings.notifications
        val dialog = state.dialogs.firstOrNull { it.peer.key == msg.peerKey }
        val parts = msg.peerKey.split(":")
        val kind = runCatching { PeerKind.valueOf(parts.getOrNull(0).orEmpty()) }.getOrDefault(PeerKind.USER)
        val peerId = parts.getOrNull(1)?.toLongOrNull() ?: return
        val cachedUser = if (kind == PeerKind.USER) eventUsers[peerId] ?: state.usersCache[peerId] else null
        val cachedChat = if (kind != PeerKind.USER) eventChats[peerId] ?: state.chatsCache[peerId] else null

        val scopeAllowed = when {
            kind == PeerKind.USER -> notifSettings.privateChats
            dialog?.isGroup == true || cachedChat?.isGroup == true -> notifSettings.groups
            else -> notifSettings.channels
        }
        if (!scopeAllowed) return
        if (dialog?.muted == true) return

        val peerRef = dialog?.peer ?: TelegramPeerRef(
            kind = kind,
            id = peerId,
            accessHash = cachedUser?.accessHash ?: cachedChat?.accessHash ?: 0L,
        )
        val senderTitle = dialog?.title
            ?: cachedChat?.title
            ?: cachedUser?.displayName
            ?: msg.senderName
            ?: currentStrings.appName

        val rawPreview = if (notifSettings.messagePreview) {
            val base = msg.previewSummary().ifBlank { currentStrings.notifPreviewFallback }
            if (kind != PeerKind.USER && !msg.senderName.isNullOrBlank()) {
                "${msg.senderName}: $base"
            } else {
                base
            }
        } else {
            currentStrings.notifPreviewFallback
        }

        val photoId = dialog?.photoId ?: cachedUser?.photoId ?: cachedChat?.photoId
        val avatarBmp = photoId?.let { state.avatarBitmaps["${peerRef.key}_$it"] }
        val totalUnread = state.dialogs.sumOf { d -> if (!d.archived && !d.muted) d.unreadCount else 0 }
            .coerceAtLeast(1)

        val svc = service
        val cachedNotify = peerNotifyStateCache[peerRef.key]
        if (cachedNotify != null) {
            if (cachedNotify.isMutedNow()) return
            val sound = notifSettings.soundEnabled && !cachedNotify.silent
            NotificationHelper.postMessageNotification(
                context = getApplication(),
                peer = peerRef,
                senderTitle = senderTitle,
                bodyText = rawPreview,
                avatarBitmap = avatarBmp,
                unreadTotalCount = totalUnread,
                soundEnabled = sound,
            )
            return
        }

        if (svc == null) return
        viewModelScope.launch {
            val notifyState = runCatching { svc.getPeerNotifySettings(peerRef) }
                .getOrNull()
                ?.also { peerNotifyStateCache[peerRef.key] = it }
            if (notifyState?.isMutedNow() == true) return@launch
            val sound = notifSettings.soundEnabled && notifyState?.silent != true
            NotificationHelper.postMessageNotification(
                context = getApplication(),
                peer = peerRef,
                senderTitle = senderTitle,
                bodyText = rawPreview,
                avatarBitmap = avatarBmp,
                unreadTotalCount = totalUnread,
                soundEnabled = sound,
            )
        }
    }

    fun loadScopeNotifySettings() {
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNotifySettings = true) }
            runCatching {
                coroutineScope {
                    val users = async { svc.getScopeNotifySettings(TlIds.INPUT_NOTIFY_USERS) }
                    val chats = async { svc.getScopeNotifySettings(TlIds.INPUT_NOTIFY_CHATS) }
                    val channels = async { svc.getScopeNotifySettings(TlIds.INPUT_NOTIFY_BROADCASTS) }
                    Triple(users.await(), chats.await(), channels.await())
                }
            }.onSuccess { (u, c, b) ->
                _uiState.update {
                    it.copy(
                        scopeNotifyUsersMuted = u.isMutedNow(),
                        scopeNotifyChatsMuted = c.isMutedNow(),
                        scopeNotifyChannelsMuted = b.isMutedNow(),
                        isLoadingNotifySettings = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingNotifySettings = false) }
            }
        }
    }

    fun toggleScopeNotify(scopeCtor: Int, enabled: Boolean) {
        val svc = service ?: return
        val notif = _uiState.value.appSettings.notifications
        _uiState.update { state ->
            when (scopeCtor) {
                TlIds.INPUT_NOTIFY_USERS -> state.copy(scopeNotifyUsersMuted = !enabled)
                TlIds.INPUT_NOTIFY_CHATS -> state.copy(scopeNotifyChatsMuted = !enabled)
                TlIds.INPUT_NOTIFY_BROADCASTS -> state.copy(scopeNotifyChannelsMuted = !enabled)
                else -> state
            }
        }
        viewModelScope.launch {
            runCatching {
                svc.updateScopeNotifySettings(
                    scopeCtor = scopeCtor,
                    enabled = enabled,
                    showPreviews = notif.messagePreview,
                    soundEnabled = notif.soundEnabled,
                )
            }.onFailure { err ->
                showSnackbar(mapMediaErrorToMessage(err, currentStrings))
                loadScopeNotifySettings()
            }
        }
    }

    // --- Global Search ---

    fun openGlobalSearch() {
        _uiState.update { it.copy(isGlobalSearchOpen = true) }
        if (_uiState.value.topPeers.isEmpty()) {
            loadTopPeers()
        }
    }

    fun closeGlobalSearch() {
        globalSearchJob?.cancel()
        _uiState.update {
            it.copy(
                isGlobalSearchOpen = false,
                isSearchingGlobal = false,
                isLoadingMoreGlobalMessages = false,
            )
        }
    }

    private fun loadTopPeers() {
        val svc = service ?: return
        if (_uiState.value.isLoadingTopPeers) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTopPeers = true) }
            runCatching { svc.getTopPeers(limit = 15) }
                .onSuccess { (hits, users) ->
                    _uiState.update { state ->
                        state.copy(
                            topPeers = hits,
                            usersCache = state.usersCache + users,
                            isLoadingTopPeers = false,
                        )
                    }
                    hits.forEach { hit ->
                        if (hit.photoId != null) requestAvatar(hit.peer, hit.photoId)
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingTopPeers = false) }
                }
        }
    }

    fun onGlobalSearchQueryChanged(query: String) {
        val capped = query.take(100)
        _uiState.update { it.copy(globalSearchQuery = capped) }
        globalSearchJob?.cancel()
        if (capped.trim().isEmpty()) {
            _uiState.update {
                it.copy(
                    isSearchingGlobal = false,
                    globalContactResults = GlobalSearchPeerResults(emptyList(), emptyList(), emptyMap(), emptyMap()),
                    globalMessageResults = emptyList(),
                    globalMessagesTotalCount = null,
                    hasMoreGlobalMessages = false,
                    globalMessagesNextRate = null,
                )
            }
            return
        }
        globalSearchJob = viewModelScope.launch {
            delay(300L)
            executeGlobalSearch(capped.trim(), _uiState.value.globalSearchFilter)
        }
    }

    fun submitGlobalSearch() {
        val clean = _uiState.value.globalSearchQuery.trim()
        if (clean.isEmpty()) {
            showSnackbar(currentStrings.errSearchQueryEmpty)
            return
        }
        viewModelScope.launch { sessionRepository.addRecentSearch(clean) }
        globalSearchJob?.cancel()
        globalSearchJob = viewModelScope.launch {
            executeGlobalSearch(clean, _uiState.value.globalSearchFilter)
        }
    }

    fun selectGlobalSearchFilter(filter: GlobalSearchFilter) {
        _uiState.update { it.copy(globalSearchFilter = filter) }
        val clean = _uiState.value.globalSearchQuery.trim()
        if (clean.isNotEmpty()) {
            globalSearchJob?.cancel()
            globalSearchJob = viewModelScope.launch {
                executeGlobalSearch(clean, filter)
            }
        }
    }

    private suspend fun executeGlobalSearch(query: String, filter: GlobalSearchFilter) {
        val svc = service ?: return
        _uiState.update { it.copy(isSearchingGlobal = true, isLoadingMoreGlobalMessages = false) }
        try {
            val needPeers = filter == GlobalSearchFilter.ALL || filter == GlobalSearchFilter.CHATS
            val needMsgs = filter != GlobalSearchFilter.CHATS
            val filterCtor = globalFilterToTlCtor(filter)

            coroutineScope {
                val peersDeferred = if (needPeers) {
                    async { runCatching { svc.searchContactsAndGlobal(query, limit = 25) }.getOrNull() }
                } else null

                val msgsDeferred = if (needMsgs) {
                    async {
                        svc.searchGlobalMessages(
                            queryText = query,
                            filterCtor = filterCtor,
                            limit = 30,
                        )
                    }
                } else null

                val peersRes = peersDeferred?.await()
                    ?: GlobalSearchPeerResults(emptyList(), emptyList(), emptyMap(), emptyMap())
                val msgsRes = msgsDeferred?.await()

                _uiState.update { state ->
                    state.copy(
                        globalContactResults = peersRes,
                        globalMessageResults = msgsRes?.messages.orEmpty(),
                        globalMessagesTotalCount = msgsRes?.totalCount,
                        hasMoreGlobalMessages = msgsRes?.hasMore == true,
                        globalMessagesNextRate = msgsRes?.nextRate,
                        usersCache = state.usersCache + peersRes.users + (msgsRes?.users ?: emptyMap()),
                        chatsCache = state.chatsCache + peersRes.chats + (msgsRes?.chats ?: emptyMap()),
                        isSearchingGlobal = false,
                    )
                }
            }
        } catch (_: CancellationException) {
            // Ignored
        } catch (e: Throwable) {
            _uiState.update { it.copy(isSearchingGlobal = false) }
            showSnackbar(mapMediaErrorToMessage(e, currentStrings))
        }
    }

    fun loadMoreGlobalSearchMessages() {
        val svc = service ?: return
        val state = _uiState.value
        val clean = state.globalSearchQuery.trim()
        if (clean.isEmpty() ||
            state.globalSearchFilter == GlobalSearchFilter.CHATS ||
            state.isLoadingMoreGlobalMessages ||
            state.isSearchingGlobal ||
            !state.hasMoreGlobalMessages
        ) {
            return
        }
        val lastMsg = state.globalMessageResults.lastOrNull() ?: return
        val offsetPeer = resolvePeerFromKey(lastMsg.peerKey) ?: return
        val offsetRate = state.globalMessagesNextRate ?: lastMsg.date

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreGlobalMessages = true) }
            runCatching {
                svc.searchGlobalMessages(
                    queryText = clean,
                    filterCtor = globalFilterToTlCtor(state.globalSearchFilter),
                    offsetRate = offsetRate,
                    offsetPeer = offsetPeer,
                    offsetId = lastMsg.id,
                    limit = 30,
                )
            }.onSuccess { page ->
                _uiState.update { cur ->
                    val existingKeys = cur.globalMessageResults.map { "${it.peerKey}_${it.id}" }.toSet()
                    val added = page.messages.filterNot { "${it.peerKey}_${it.id}" in existingKeys }
                    cur.copy(
                        globalMessageResults = cur.globalMessageResults + added,
                        globalMessagesTotalCount = page.totalCount ?: cur.globalMessagesTotalCount,
                        hasMoreGlobalMessages = page.hasMore && added.isNotEmpty(),
                        globalMessagesNextRate = page.nextRate ?: cur.globalMessagesNextRate,
                        usersCache = cur.usersCache + page.users,
                        chatsCache = cur.chatsCache + page.chats,
                        isLoadingMoreGlobalMessages = false,
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoadingMoreGlobalMessages = false) }
                showSnackbar(mapMediaErrorToMessage(e, currentStrings))
            }
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch { sessionRepository.removeRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { sessionRepository.clearRecentSearches() }
    }

    fun openGlobalPeerHit(hit: PeerSearchHit) {
        val q = _uiState.value.globalSearchQuery.trim()
        if (q.length >= 2) {
            viewModelScope.launch { sessionRepository.addRecentSearch(q) }
        }
        val existing = _uiState.value.dialogs.firstOrNull { it.peer.key == hit.peer.key }
        if (existing != null) {
            closeGlobalSearch()
            selectChat(existing.peer.key)
            return
        }
        val state = _uiState.value
        val cachedUser = if (hit.peer.kind == PeerKind.USER) state.usersCache[hit.peer.id] else null
        val cachedChat = if (hit.peer.kind != PeerKind.USER) state.chatsCache[hit.peer.id] else null
        val dialog = when {
            cachedUser != null -> upsertDialogFromCachedUser(cachedUser)
            cachedChat != null -> upsertDialogFromCachedChat(cachedChat)
            else -> {
                val nowSec = (System.currentTimeMillis() / 1000L).toInt()
                val stub = DialogItem(
                    peer = hit.peer,
                    title = hit.title,
                    initials = hit.initials,
                    avatarColorIndex = hit.avatarColorIndex,
                    isVerified = hit.isVerified,
                    isOnline = hit.isOnline,
                    photoId = hit.photoId,
                    lastMessageDate = nowSec,
                    isGroup = hit.isGroup,
                    isChannel = hit.isChannel,
                )
                _uiState.update { cur -> cur.copy(dialogs = listOf(stub) + cur.dialogs) }
                stub
            }
        }
        closeGlobalSearch()
        selectChat(dialog.peer.key)
    }

    fun openGlobalMessageHit(message: ChatMessage) {
        val q = _uiState.value.globalSearchQuery.trim()
        if (q.length >= 2) {
            viewModelScope.launch { sessionRepository.addRecentSearch(q) }
        }
        val peerKey = message.peerKey
        if (_uiState.value.dialogs.none { it.peer.key == peerKey }) {
            val parts = peerKey.split(":")
            val kind = runCatching { PeerKind.valueOf(parts.getOrNull(0).orEmpty()) }.getOrDefault(PeerKind.USER)
            val peerId = parts.getOrNull(1)?.toLongOrNull() ?: 0L
            val user = if (kind == PeerKind.USER) _uiState.value.usersCache[peerId] else null
            val chat = if (kind != PeerKind.USER) _uiState.value.chatsCache[peerId] else null
            when {
                user != null -> upsertDialogFromCachedUser(user)
                chat != null -> upsertDialogFromCachedChat(chat)
                else -> {
                    val peer = TelegramPeerRef(kind, peerId, 0L)
                    val title = message.senderName ?: "Chat $peerId"
                    val stub = DialogItem(
                        peer = peer,
                        title = title,
                        initials = title.take(2).uppercase(),
                        avatarColorIndex = avatarColorIndexFor(peerId),
                        lastMessageDate = message.date,
                        isGroup = kind == PeerKind.CHAT,
                        isChannel = kind == PeerKind.CHANNEL,
                    )
                    _uiState.update { cur -> cur.copy(dialogs = listOf(stub) + cur.dialogs) }
                }
            }
        }
        closeGlobalSearch()
        selectChat(peerKey)
        jumpAndHighlightMessage(peerKey, message.id)
    }

    private fun jumpAndHighlightMessage(peerKey: String, targetId: Int) {
        val svc = service
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey }
        val alreadyLoaded = _uiState.value.messagesByChat[peerKey]?.any { it.id == targetId } == true
        if (!alreadyLoaded && svc != null && dialog != null) {
            viewModelScope.launch {
                runCatching {
                    svc.getHistory(
                        peer = dialog.peer,
                        readOutboxMaxId = dialog.readOutboxMaxId,
                        offsetId = targetId + 20,
                        limit = 40,
                    )
                }.onSuccess { page ->
                    _uiState.update { state ->
                        val existing = state.messagesByChat[peerKey].orEmpty()
                        val merged = (existing + page.messages)
                            .distinctBy { it.id }
                            .sortedByDescending { it.id }
                        state.copy(
                            messagesByChat = state.messagesByChat + (peerKey to merged),
                            usersCache = state.usersCache + page.users,
                            chatsCache = state.chatsCache + page.chats,
                        )
                    }
                    setHighlightedMessageTemp(targetId)
                }.onFailure {
                    setHighlightedMessageTemp(targetId)
                }
            }
        } else {
            setHighlightedMessageTemp(targetId)
        }
    }

    private fun setHighlightedMessageTemp(targetId: Int) {
        highlightClearJob?.cancel()
        _uiState.update { it.copy(highlightedMessageId = targetId) }
        highlightClearJob = viewModelScope.launch {
            delay(1800L)
            _uiState.update { state ->
                if (state.highlightedMessageId == targetId) {
                    state.copy(highlightedMessageId = null)
                } else {
                    state
                }
            }
        }
    }

    private fun globalFilterToTlCtor(filter: GlobalSearchFilter): Int = when (filter) {
        GlobalSearchFilter.ALL, GlobalSearchFilter.CHATS -> TlIds.INPUT_MESSAGES_FILTER_EMPTY
        GlobalSearchFilter.MEDIA -> TlIds.INPUT_MESSAGES_FILTER_PHOTO_VIDEO
        GlobalSearchFilter.LINKS -> TlIds.INPUT_MESSAGES_FILTER_URL
        GlobalSearchFilter.FILES -> TlIds.INPUT_MESSAGES_FILTER_DOCUMENT
        GlobalSearchFilter.MUSIC -> TlIds.INPUT_MESSAGES_FILTER_MUSIC
        GlobalSearchFilter.VOICE -> TlIds.INPUT_MESSAGES_FILTER_VOICE
    }

    private fun resolvePeerFromKey(peerKey: String): TelegramPeerRef? {
        val existing = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey }
        if (existing != null) return existing.peer
        val parts = peerKey.split(":")
        val kind = runCatching { PeerKind.valueOf(parts.getOrNull(0).orEmpty()) }.getOrNull() ?: return null
        val id = parts.getOrNull(1)?.toLongOrNull() ?: return null
        val hash = if (kind == PeerKind.USER) {
            _uiState.value.usersCache[id]?.accessHash ?: 0L
        } else {
            _uiState.value.chatsCache[id]?.accessHash ?: 0L
        }
        return TelegramPeerRef(kind, id, hash)
    }

    // --- In-Chat Search ---

    fun openInChatSearch() {
        _uiState.update {
            it.copy(
                inChatSearchOpen = true,
                highlightedMessageId = null,
            )
        }
        val activeKey = _uiState.value.activePeerKey ?: return
        val dlg = _uiState.value.dialogs.firstOrNull { it.peer.key == activeKey }
        if (dlg != null && dlg.isGroup && _uiState.value.participantsByChat[activeKey].isNullOrEmpty()) {
            loadChannelMembers(activeKey)
        }
    }

    fun closeInChatSearch() {
        inChatSearchJob?.cancel()
        highlightClearJob?.cancel()
        _uiState.update {
            it.copy(
                inChatSearchOpen = false,
                inChatSearchQuery = "",
                inChatSearchFromPeer = null,
                inChatSearchResults = emptyList(),
                inChatSearchTotalCount = 0,
                inChatSearchCurrentIndex = 0,
                isSearchingInChat = false,
                highlightedMessageId = null,
            )
        }
    }

    fun onInChatSearchQueryChanged(query: String) {
        val clean = query.take(100)
        _uiState.update { it.copy(inChatSearchQuery = clean) }
        scheduleInChatSearch()
    }

    fun onInChatSearchFromSenderChanged(fromPeer: TelegramPeerRef?) {
        _uiState.update { it.copy(inChatSearchFromPeer = fromPeer) }
        scheduleInChatSearch(immediate = true)
    }

    private fun scheduleInChatSearch(immediate: Boolean = false) {
        inChatSearchJob?.cancel()
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: return
        val q = state.inChatSearchQuery.trim()
        val fromPeer = state.inChatSearchFromPeer
        if (q.isEmpty() && fromPeer == null) {
            _uiState.update {
                it.copy(
                    inChatSearchResults = emptyList(),
                    inChatSearchTotalCount = 0,
                    inChatSearchCurrentIndex = 0,
                    isSearchingInChat = false,
                    highlightedMessageId = null,
                )
            }
            return
        }
        inChatSearchJob = viewModelScope.launch {
            if (!immediate) delay(300L)
            executeInChatSearch(peerKey, q, fromPeer)
        }
    }

    private suspend fun executeInChatSearch(
        peerKey: String,
        query: String,
        fromPeer: TelegramPeerRef?,
    ) {
        val svc = service ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        _uiState.update { it.copy(isSearchingInChat = true) }
        try {
            val page = svc.searchMessages(
                peer = dialog.peer,
                filterCtor = TlIds.INPUT_MESSAGES_FILTER_EMPTY,
                offsetId = 0,
                limit = 50,
                queryText = query,
                fromPeer = fromPeer,
            )
            val sorted = page.messages.sortedByDescending { it.id }
            _uiState.update { cur ->
                cur.copy(
                    inChatSearchResults = sorted,
                    inChatSearchTotalCount = page.totalCount ?: sorted.size,
                    inChatSearchCurrentIndex = 0,
                    isSearchingInChat = false,
                    usersCache = cur.usersCache + page.users,
                    chatsCache = cur.chatsCache + page.chats,
                )
            }
            sorted.firstOrNull()?.let { first ->
                jumpAndHighlightMessage(peerKey, first.id)
            } ?: run {
                _uiState.update { it.copy(highlightedMessageId = null) }
            }
        } catch (_: CancellationException) {
            // Ignored
        } catch (e: Throwable) {
            _uiState.update { it.copy(isSearchingInChat = false) }
            showSnackbar(mapMediaErrorToMessage(e, currentStrings))
        }
    }

    fun stepInChatSearch(delta: Int) {
        val state = _uiState.value
        val results = state.inChatSearchResults
        val peerKey = state.activePeerKey ?: return
        if (results.isEmpty()) return
        val count = results.size
        val nextIdx = ((state.inChatSearchCurrentIndex + delta) % count + count) % count
        val targetMsg = results[nextIdx]
        _uiState.update { it.copy(inChatSearchCurrentIndex = nextIdx) }
        jumpAndHighlightMessage(peerKey, targetMsg.id)
    }

    // --- Stickers, GIFs & Emoji Management ---

    fun loadFeaturedStickerSets() {
        val svc = service ?: return
        if (_uiState.value.isLoadingFeaturedStickers) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFeaturedStickers = true) }
            runCatching { svc.getFeaturedStickers() }
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(featuredStickerSets = list, isLoadingFeaturedStickers = false)
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoadingFeaturedStickers = false) }
                    showSnackbar(mapMediaErrorToMessage(e, currentStrings))
                }
        }
    }

    fun searchStickerSets(query: String) {
        stickerSearchJob?.cancel()
        val clean = query.trim()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(searchedStickerSets = emptyList(), isSearchingStickers = false) }
            return
        }
        val svc = service ?: return
        stickerSearchJob = viewModelScope.launch {
            delay(300L)
            _uiState.update { it.copy(isSearchingStickers = true) }
            runCatching { svc.searchStickerSets(clean) }
                .onSuccess { list ->
                    _uiState.update { it.copy(searchedStickerSets = list, isSearchingStickers = false) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isSearchingStickers = false) }
                    showSnackbar(mapMediaErrorToMessage(e, currentStrings))
                }
        }
    }

    fun reorderStickerSets(orderIds: List<Long>) {
        val svc = service ?: return
        val current = _uiState.value.stickerSets
        val byId = current.associateBy { it.id }
        val reordered = orderIds.mapNotNull { byId[it] } + current.filterNot { it.id in orderIds }
        _uiState.update { it.copy(stickerSets = reordered) }
        viewModelScope.launch {
            runCatching { svc.reorderStickerSets(orderIds) }
                .onFailure { e ->
                    _uiState.update { it.copy(stickerSets = current) }
                    showSnackbar(mapMediaErrorToMessage(e, currentStrings))
                }
        }
    }

    fun installStickerSet(
        ref: InputStickerSetRef,
        archived: Boolean,
        strings: AFgramStrings = currentStrings,
    ) {
        val svc = service ?: return
        viewModelScope.launch {
            runCatching { svc.installStickerSet(ref, archived = archived) }
                .onSuccess { ok ->
                    if (ok) {
                        val updatedSets = svc.getAllStickers()
                        _uiState.update { state ->
                            val previewMatch = state.previewedStickerSet?.summary
                            val nextPreview = if (previewMatch != null &&
                                (previewMatch.id == ref.id || previewMatch.shortName == ref.shortName)
                            ) {
                                state.previewedStickerSet.copy(
                                    summary = previewMatch.copy(
                                        isInstalled = !archived,
                                        isArchived = archived,
                                    ),
                                )
                            } else {
                                state.previewedStickerSet
                            }
                            state.copy(
                                stickerSets = updatedSets,
                                previewedStickerSet = nextPreview,
                            )
                        }
                        showSnackbar(
                            if (archived) strings.stickerSetArchivedFeedback else strings.stickerSetAddedFeedback,
                        )
                    }
                }
                .onFailure { e ->
                    showSnackbar(mapMediaErrorToMessage(e, strings))
                }
        }
    }

    fun uninstallStickerSet(ref: InputStickerSetRef, strings: AFgramStrings = currentStrings) {
        val svc = service ?: return
        viewModelScope.launch {
            runCatching { svc.uninstallStickerSet(ref) }
                .onSuccess { ok ->
                    if (ok) {
                        _uiState.update { state ->
                            val remaining = state.stickerSets.filterNot {
                                (ref.id != null && it.id == ref.id) ||
                                    (!ref.shortName.isNullOrBlank() && it.shortName == ref.shortName)
                            }
                            val previewMatch = state.previewedStickerSet?.summary
                            val nextPreview = if (previewMatch != null &&
                                (previewMatch.id == ref.id || previewMatch.shortName == ref.shortName)
                            ) {
                                state.previewedStickerSet.copy(
                                    summary = previewMatch.copy(isInstalled = false),
                                )
                            } else {
                                state.previewedStickerSet
                            }
                            state.copy(
                                stickerSets = remaining,
                                previewedStickerSet = nextPreview,
                            )
                        }
                        showSnackbar(strings.stickerSetRemovedFeedback)
                    }
                }
                .onFailure { e ->
                    showSnackbar(mapMediaErrorToMessage(e, strings))
                }
        }
    }

    fun openStickerSetPreview(ref: InputStickerSetRef, strings: AFgramStrings = currentStrings) {
        val svc = service ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPreviewStickerSet = true, previewedStickerSet = null) }
            runCatching { svc.getStickerSetByRef(ref) }
                .onSuccess { pack ->
                    if (pack != null) {
                        _uiState.update { state ->
                            state.copy(
                                previewedStickerSet = pack,
                                stickerPacksById = state.stickerPacksById + (pack.summary.id to pack),
                                isLoadingPreviewStickerSet = false,
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isLoadingPreviewStickerSet = false) }
                        showSnackbar(strings.errStickerSetInvalid)
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoadingPreviewStickerSet = false) }
                    showSnackbar(mapMediaErrorToMessage(e, strings))
                }
        }
    }

    fun dismissStickerSetPreview() {
        _uiState.update { it.copy(previewedStickerSet = null, isLoadingPreviewStickerSet = false) }
    }

    fun loadRecentAndFaveStickers() {
        val svc = service ?: return
        viewModelScope.launch {
            runCatching {
                coroutineScope {
                    val rec = async { runCatching { svc.getRecentStickers() }.getOrDefault(emptyList()) }
                    val fav = async { runCatching { svc.getFavedStickers() }.getOrDefault(emptyList()) }
                    rec.await() to fav.await()
                }
            }.onSuccess { (recent, faved) ->
                _uiState.update { it.copy(recentStickers = recent, favedStickers = faved) }
            }
        }
    }

    fun toggleFaveSticker(sticker: StickerItem, strings: AFgramStrings = currentStrings) {
        val svc = service ?: return
        val currentlyFaved = _uiState.value.favedStickers.any { it.documentRef.id == sticker.documentRef.id }
        val unfave = currentlyFaved
        _uiState.update { state ->
            val next = if (unfave) {
                state.favedStickers.filterNot { it.documentRef.id == sticker.documentRef.id }
            } else {
                listOf(sticker) + state.favedStickers.filterNot { it.documentRef.id == sticker.documentRef.id }
            }
            state.copy(favedStickers = next)
        }
        viewModelScope.launch {
            runCatching { svc.faveSticker(sticker.documentRef, unfave = unfave) }
                .onFailure { e ->
                    loadRecentAndFaveStickers()
                    showSnackbar(mapMediaErrorToMessage(e, strings))
                }
        }
    }

    fun loadSavedGifs() {
        val svc = service ?: return
        if (_uiState.value.isLoadingSavedGifs) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSavedGifs = true) }
            runCatching { svc.getSavedGifs() }
                .onSuccess { gifs ->
                    _uiState.update { it.copy(savedGifs = gifs, isLoadingSavedGifs = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingSavedGifs = false) }
                }
        }
    }

    fun toggleSaveGif(
        gif: SavedGifItem,
        currentlySaved: Boolean,
        strings: AFgramStrings = currentStrings,
    ) {
        val svc = service ?: return
        val unsave = currentlySaved
        _uiState.update { state ->
            val next = if (unsave) {
                state.savedGifs.filterNot { it.documentRef.id == gif.documentRef.id }
            } else {
                listOf(gif) + state.savedGifs.filterNot { it.documentRef.id == gif.documentRef.id }
            }
            state.copy(savedGifs = next)
        }
        viewModelScope.launch {
            runCatching { svc.saveGif(gif.documentRef, unsave = unsave) }
                .onFailure { e ->
                    loadSavedGifs()
                    showSnackbar(mapMediaErrorToMessage(e, strings))
                }
        }
    }

    fun searchInlineGifs(query: String, strings: AFgramStrings = currentStrings) {
        gifSearchJob?.cancel()
        val clean = query.trim()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(inlineGifResults = emptyList(), isSearchingInlineGifs = false) }
            return
        }
        val svc = service ?: return
        val peerKey = _uiState.value.activePeerKey ?: return
        val dialog = _uiState.value.dialogs.firstOrNull { it.peer.key == peerKey } ?: return

        gifSearchJob = viewModelScope.launch {
            delay(300L)
            _uiState.update { it.copy(isSearchingInlineGifs = true) }
            try {
                val bot = gifBotPeer ?: svc.resolveUsername("gif")?.user?.also { gifBotPeer = it }
                if (bot == null) {
                    _uiState.update { it.copy(isSearchingInlineGifs = false, inlineGifResults = emptyList()) }
                    return@launch
                }
                val (items, _) = svc.getInlineBotResults(
                    botUserId = bot.id,
                    botAccessHash = bot.accessHash,
                    peer = dialog.peer,
                    queryText = clean,
                )
                _uiState.update {
                    it.copy(inlineGifResults = items, isSearchingInlineGifs = false)
                }
            } catch (_: CancellationException) {
                // Ignored
            } catch (e: Throwable) {
                _uiState.update { it.copy(isSearchingInlineGifs = false) }
                showSnackbar(mapMediaErrorToMessage(e, strings))
            }
        }
    }

    fun sendSavedGif(gif: SavedGifItem, strings: AFgramStrings = currentStrings) {
        val svc = service ?: return
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: return
        val dialog = state.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val replyToId = (state.composerMode as? ComposerMode.Reply)?.message?.id
        if (state.composerMode is ComposerMode.Reply) {
            _uiState.update { it.copy(composerMode = ComposerMode.Normal) }
        }
        viewModelScope.launch {
            runCatching { svc.sendGif(dialog.peer, gif.documentRef, replyToId) }
                .onSuccess { sent ->
                    sent.events.forEach { applyRealtimeEvent(it) }
                    if (sent.events.isEmpty()) {
                        loadChatHistory(peerKey, offsetId = 0)
                    }
                }
                .onFailure { e -> showSnackbar(mapMediaErrorToMessage(e, strings)) }
        }
    }

    fun sendInlineGif(result: InlineGifResultItem, strings: AFgramStrings = currentStrings) {
        val svc = service ?: return
        val state = _uiState.value
        val peerKey = state.activePeerKey ?: return
        val dialog = state.dialogs.firstOrNull { it.peer.key == peerKey } ?: return
        val replyToId = (state.composerMode as? ComposerMode.Reply)?.message?.id
        if (state.composerMode is ComposerMode.Reply) {
            _uiState.update { it.copy(composerMode = ComposerMode.Normal) }
        }
        viewModelScope.launch {
            runCatching { svc.sendInlineBotResult(dialog.peer, result.queryId, result.resultId, replyToId) }
                .onSuccess { sent ->
                    sent.events.forEach { applyRealtimeEvent(it) }
                    if (sent.events.isEmpty()) {
                        loadChatHistory(peerKey, offsetId = 0)
                    }
                }
                .onFailure { e -> showSnackbar(mapMediaErrorToMessage(e, strings)) }
        }
    }

    fun recordEmojiUsed(emoji: String) {
        viewModelScope.launch { sessionRepository.recordRecentEmoji(emoji) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder.release()
        stopAudioPlayback()
        detachSession()
    }

    companion object {
        private const val DIALOGS_PAGE_SIZE = 30
        private const val MESSAGES_PAGE_SIZE = 40
    }
}
