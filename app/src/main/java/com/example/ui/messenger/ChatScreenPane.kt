package com.example.ui.messenger

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.CachedUser
import com.example.services.telegram.ChannelParticipantItem
import com.example.services.telegram.ChatAdminRights
import com.example.services.telegram.ChatBannedRights
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.ConnectionBannerState
import com.example.services.telegram.DialogItem
import com.example.services.telegram.InlineGifResultItem
import com.example.services.telegram.InputStickerSetRef
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.PeerKind
import com.example.services.telegram.PollDraft
import com.example.services.telegram.SavedGifItem
import com.example.services.telegram.SharedMediaTab
import com.example.services.telegram.StickerItem
import com.example.services.telegram.StickerSetSummary
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPeerRef
import com.example.services.telegram.TelegramPhotoRef
import com.example.ui.settings.AppSettings
import com.example.ui.settings.ChatWallpaperBackground
import com.example.ui.settings.EmojiSuggestionsCatalog
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch
import java.io.File

private val QuickReactionEmojis = listOf("👍", "❤️", "🔥", "😂", "😮", "😢", "👏", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreenPane(
    dialog: DialogItem,
    state: MessengerUiState,
    strings: AFgramStrings,
    themeMode: ThemeMode,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onLoadOlderMessages: () -> Unit,
    onComposerTextChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    onStartReply: (ChatMessage) -> Unit,
    onStartEdit: (ChatMessage) -> Unit,
    onCancelComposerMode: () -> Unit,
    onDeleteMessage: (ChatMessage, Boolean) -> Unit,
    onForwardMessage: (ChatMessage, DialogItem) -> Unit,
    onTogglePinMessage: (ChatMessage) -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onMarkVisibleRead: () -> Unit,
    onToggleDialogMute: () -> Unit,
    onToggleDialogPin: () -> Unit,
    onRefreshHistory: () -> Unit,
    onCopyFeedback: () -> Unit,
    onAttachUris: (List<Uri>, Boolean) -> Unit = { _, _ -> },
    onDecodeLocalPreview: suspend (Uri) -> Bitmap? = { null },
    onRemoveDraftAttachment: (String) -> Unit = {},
    onClearDraftAttachments: () -> Unit = {},
    onSendDraftMedia: (String, Boolean) -> Unit = { _, _ -> },
    onCancelUpload: (String) -> Unit = {},
    onRetryUpload: (String) -> Unit = {},
    onDismissFailedUpload: (String) -> Unit = {},
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit = {},
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit = { _, _ -> },
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit = { _, _, _ -> },
    onDownloadVideo: (TelegramDocumentRef, String?, String?, Long?) -> Unit = { _, _, _, _ -> },
    onAutoDownloadLoopMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit = { _, _, _, _ -> },
    onOpenFullscreenMedia: (List<ChatMessage>, Int, Long) -> Unit = { _, _, _ -> },
    onCloseFullscreenMedia: () -> Unit = {},
    onSaveMediaToGallery: (ChatMessage) -> Unit = {},
    onDownloadOrOpenFile: (TelegramDocumentRef, String?, String?, Long?) -> Unit = { _, _, _, _ -> },
    onCancelFileDownload: (String) -> Unit = {},
    onStartVoiceRecording: () -> Boolean = { false },
    onLockVoiceRecording: () -> Unit = {},
    onCancelVoiceRecording: () -> Unit = {},
    onFinishVoiceRecording: () -> Unit = {},
    onVoiceTooShortHint: () -> Unit = {},
    onMicPermissionDenied: () -> Unit = {},
    onTogglePlayVoiceOrAudio: (Int, TelegramDocumentRef, MediaPlaceholder) -> Unit = { _, _, _ -> },
    onSeekAudioFraction: (Float) -> Unit = {},
    onCycleAudioSpeed: () -> Unit = {},
    onLoadStickerSets: () -> Unit = {},
    onSelectStickerSet: (StickerSetSummary) -> Unit = {},
    onSendSticker: (StickerItem) -> Unit = {},
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap? = { _, _ -> null },
    onLoadTgsJson: suspend (String, File) -> String? = { _, _ -> null },
    onRequestWebPagePreview: (String) -> Unit = {},
    onSendPoll: (PollDraft) -> Unit = {},
    onVotePoll: (ChatMessage, List<ByteArray>) -> Unit = { _, _ -> },
    onLoadFullInfo: () -> Unit = {},
    onLoadPinnedMessages: () -> Unit = {},
    onLoadSharedMedia: (SharedMediaTab) -> Unit = {},
    onLoadMembers: () -> Unit = {},
    onLoadAdmins: () -> Unit = {},
    onLoadBanned: () -> Unit = {},
    onSaveAdmin: (CachedUser, ChatAdminRights, String) -> Unit = { _, _, _ -> },
    onRemoveAdmin: (CachedUser) -> Unit = {},
    onEditBanned: (CachedUser, ChatBannedRights) -> Unit = { _, _ -> },
    onUpdateDefaultRights: (ChatBannedRights) -> Unit = {},
    onSetSlowMode: (Int) -> Unit = {},
    onLoadAdminLog: () -> Unit = {},
    onLeaveChannel: () -> Unit = {},
    onSubscribeChannel: () -> Unit = {},
    onOpenPostComments: (ChatMessage) -> Unit = {},
    onClosePostComments: () -> Unit = {},
    onSendDiscussionComment: (String) -> Unit = {},
    onOpenInChatSearch: () -> Unit = {},
    onCloseInChatSearch: () -> Unit = {},
    onInChatSearchQueryChanged: (String) -> Unit = {},
    onInChatSearchFromSenderChanged: (TelegramPeerRef?) -> Unit = {},
    onInChatSearchPrev: () -> Unit = {},
    onInChatSearchNext: () -> Unit = {},
    onMuteWithDuration: (Int) -> Unit = {},
    onOpenStickerSetPreview: (InputStickerSetRef) -> Unit = {},
    onRecordEmojiUsed: (String) -> Unit = {},
    onLoadRecentAndFaveStickers: () -> Unit = {},
    onToggleFaveSticker: (StickerItem) -> Unit = {},
    onLoadSavedGifs: () -> Unit = {},
    onSearchInlineGifs: (String) -> Unit = {},
    onSendSavedGif: (SavedGifItem) -> Unit = {},
    onSendInlineGif: (InlineGifResultItem) -> Unit = {},
    onToggleSaveGif: (SavedGifItem, Boolean) -> Unit = { _, _ -> },
    appSettings: AppSettings = AppSettings(),
    wallpaperBitmap: Bitmap? = null,
    modifier: Modifier = Modifier,
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    val messages = state.activeMessages
    val messagesById = remember(messages) { messages.associateBy { it.id } }
    val typing = state.typingByChat[dialog.peer.key]
    val isSelfChat = dialog.peer.kind == PeerKind.USER && dialog.peer.id == state.currentUser?.id
    val displayTitle = if (isSelfChat) strings.savedMessagesTitle else dialog.title
    val avatarBitmap = dialog.photoId?.let { state.avatarBitmaps["${dialog.peer.key}_$it"] }
    val pinnedMessages = state.pinnedMessagesByChat[dialog.peer.key].orEmpty()
    val fullInfo = state.channelFullByPeer[dialog.peer.key]
    val isChannelOrGroup = dialog.isGroup || dialog.isChannel
    val canPostInChat = !dialog.isBroadcastChannel ||
        (dialog.isCreator || dialog.adminRights?.postMessages == true)

    val listState = rememberLazyListState()
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showCreatePollDialog by remember { mutableStateOf(false) }
    var showPinnedSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember(dialog.peer.key) { mutableStateOf(false) }
    var showAdminsModal by remember(dialog.peer.key) { mutableStateOf(false) }
    var showBannedModal by remember(dialog.peer.key) { mutableStateOf(false) }
    var showDefaultPermsModal by remember(dialog.peer.key) { mutableStateOf(false) }
    var showSlowModeDialog by remember(dialog.peer.key) { mutableStateOf(false) }
    var showAdminLogModal by remember(dialog.peer.key) { mutableStateOf(false) }
    var showMuteDurationSheet by remember(dialog.peer.key) { mutableStateOf(false) }
    var showSenderFilterMenu by remember(dialog.peer.key) { mutableStateOf(false) }
    var quickEditAdminTarget by remember { mutableStateOf<ChannelParticipantItem?>(null) }
    var quickRestrictTarget by remember { mutableStateOf<ChannelParticipantItem?>(null) }
    var selectedMessageForActions by remember { mutableStateOf<ChatMessage?>(null) }
    var messagePendingDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var messagePendingForward by remember { mutableStateOf<ChatMessage?>(null) }

    val photoVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAttachUris(uris, false)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAttachUris(uris, true)
        }
    }

    // Scroll to bottom when switching chats
    LaunchedEffect(dialog.peer.key) {
        showEmojiPicker = false
        if (messages.isNotEmpty()) {
            listState.scrollToItem(0)
        }
        onMarkVisibleRead()
    }

    // Mark messages as read when near bottom and new messages arrive
    val isNearBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex <= 2 }
    }
    LaunchedEffect(messages.firstOrNull()?.id, isNearBottom) {
        if (isNearBottom && messages.isNotEmpty()) {
            onMarkVisibleRead()
        }
    }

    // Load older messages when scrolling toward the oldest items (end of reversed LazyColumn)
    val shouldLoadOlder by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 6
        }
    }
    LaunchedEffect(shouldLoadOlder, state.isLoadingOlderMessages, state.hasMoreMessagesByChat[dialog.peer.key]) {
        if (shouldLoadOlder &&
            !state.isLoadingOlderMessages &&
            state.hasMoreMessagesByChat[dialog.peer.key] != false
        ) {
            onLoadOlderMessages()
        }
    }

    val chatCanvasBg = if (isDark) Color(0xFF0E1621) else Color(0xFFE7EFF6)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(chatCanvasBg)
            .imePadding(),
    ) {
        // Chat Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (isDark) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backButton,
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = isChannelOrGroup) { showInfoSheet = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PeerAvatar(
                            title = displayTitle,
                            initials = dialog.initials,
                            colorIndex = dialog.avatarColorIndex,
                            bitmap = avatarBitmap,
                            size = 42.dp,
                            isOnline = dialog.isOnline,
                            isSavedMessages = isSelfChat,
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (dialog.isVerified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VerifiedBadge(size = 15.dp)
                                }
                            }

                            val subtitle = formatDialogSubtitle(dialog, typing, strings)
                            val subtitleColor = when {
                                typing != null || dialog.isOnline -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("chat_header_status"),
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenInChatSearch,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = strings.searchInChatDesc,
                            tint = if (state.inChatSearchOpen) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showHeaderMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_header_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = strings.menuButtonDesc,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false },
                        ) {
                            if (isChannelOrGroup) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (dialog.isBroadcastChannel) {
                                                strings.channelInfoTitle
                                            } else {
                                                strings.groupInfoTitle
                                            },
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                    onClick = {
                                        showHeaderMenu = false
                                        showInfoSheet = true
                                    },
                                    modifier = Modifier.testTag("chat_header_info_item"),
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(strings.refreshChatsAction) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    onRefreshHistory()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (dialog.muted) strings.notifUnmute else strings.actionMute) },
                                leadingIcon = {
                                    Icon(
                                        if (dialog.muted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showHeaderMenu = false
                                    if (dialog.muted) {
                                        onMuteWithDuration(0)
                                    } else {
                                        showMuteDurationSheet = true
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (dialog.pinned) strings.actionUnpin else strings.actionPin) },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    onToggleDialogPin()
                                },
                            )
                        }
                    }
                }

                // In-Chat Search Bar
                AnimatedVisibility(
                    visible = state.inChatSearchOpen,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    InChatSearchBarRow(
                        state = state,
                        isGroup = dialog.isGroup,
                        strings = strings,
                        showSenderMenu = showSenderFilterMenu,
                        onToggleSenderMenu = { showSenderFilterMenu = it },
                        onQueryChanged = onInChatSearchQueryChanged,
                        onSenderFilterSelected = onInChatSearchFromSenderChanged,
                        onPrev = onInChatSearchPrev,
                        onNext = onInChatSearchNext,
                        onClose = onCloseInChatSearch,
                        onLoadParticipants = onLoadMembers,
                    )
                }

                // Connection status banner in Chat Header as well (especially helpful on mobile full-screen)
                AnimatedVisibility(
                    visible = state.connectionState != ConnectionBannerState.CONNECTED,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    val label = if (state.connectionState == ConnectionBannerState.RECONNECTING ||
                        state.connectionState == ConnectionBannerState.OFFLINE
                    ) {
                        strings.reconnectingBanner
                    } else {
                        strings.connectingBanner
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
            }
        }

        val displayEntries = remember(messages) { buildChatDisplayEntries(messages) }
        val jumpToMessageById: (Int) -> Unit = { targetId ->
            val idx = displayEntries.indexOfFirst { entry ->
                when (entry) {
                    is ChatDisplayEntry.Single -> entry.message.id == targetId
                    is ChatDisplayEntry.Album -> entry.messages.any { it.id == targetId }
                }
            }
            if (idx >= 0) {
                coroutineScope.launch { listState.animateScrollToItem(idx) }
            }
        }
        LaunchedEffect(state.highlightedMessageId, displayEntries.size) {
            val targetId = state.highlightedMessageId ?: return@LaunchedEffect
            val idx = displayEntries.indexOfFirst { entry ->
                when (entry) {
                    is ChatDisplayEntry.Single -> entry.message.id == targetId
                    is ChatDisplayEntry.Album -> entry.messages.any { it.id == targetId }
                }
            }
            if (idx >= 0) {
                listState.animateScrollToItem(idx)
            }
        }

        if (pinnedMessages.isNotEmpty()) {
            PinnedMessageTopBar(
                pinnedMessages = pinnedMessages,
                strings = strings,
                onJumpToMessage = jumpToMessageById,
                onOpenPinnedList = {
                    onLoadPinnedMessages()
                    showPinnedSheet = true
                },
            )
        }

        // Virtualized Message List + Wallpaper Background + Scroll-to-Bottom Button
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            ChatWallpaperBackground(
                wallpaper = appSettings.wallpaper,
                isDarkTheme = isDark,
                customBitmap = wallpaperBitmap,
            )
            when {
                state.isLoadingMessages && messages.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                messages.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        ) {
                            Text(
                                text = strings.noMessagesYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            )
                        }
                    }
                }

                else -> {
                    val scrollToReply: (Int) -> Unit = jumpToMessageById

                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_messages_list"),
                    ) {
                        itemsIndexed(
                            items = displayEntries,
                            key = { _, entry -> entry.itemKey },
                        ) { index, entry ->
                            val anchor = entry.anchorMessage
                            val olderNeighbor = displayEntries.getOrNull(index + 1)?.anchorMessage
                            val newerNeighbor = displayEntries.getOrNull(index - 1)?.anchorMessage
                            val showDateSeparator = olderNeighbor == null ||
                                !isSameDay(anchor.date, olderNeighbor.date)
                            val hasTail = newerNeighbor == null ||
                                newerNeighbor.isOutgoing != anchor.isOutgoing ||
                                newerNeighbor.senderId != anchor.senderId ||
                                !isSameDay(anchor.date, newerNeighbor.date)
                            val showSender = dialog.isGroup &&
                                !anchor.isOutgoing &&
                                (olderNeighbor == null || olderNeighbor.senderId != anchor.senderId || showDateSeparator)

                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (showDateSeparator) {
                                    DateSeparatorChip(
                                        label = formatDateSeparator(anchor.date, strings),
                                    )
                                }
                                when (entry) {
                                    is ChatDisplayEntry.Album -> {
                                        val lead = entry.messages.firstOrNull { it.text.isNotBlank() } ?: entry.messages.first()
                                        AlbumMessageBubbleRow(
                                            album = entry,
                                            repliedMessage = lead.replyToMsgId?.let { messagesById[it] },
                                            showSenderName = showSender,
                                            hasTail = hasTail,
                                            isDarkTheme = isDark,
                                            strings = strings,
                                            photoBitmaps = state.photoBitmaps,
                                            blurredThumbs = state.blurredThumbs,
                                            mediaTransfers = state.mediaTransfers,
                                            onRequestPhotoMedia = onRequestPhotoMedia,
                                            onRequestDocumentThumbnail = onRequestDocumentThumbnail,
                                            onAlbumTileClick = { albumItems, clickedIdx ->
                                                onOpenFullscreenMedia(albumItems, clickedIdx, 0L)
                                            },
                                            onLongPress = { selectedMessageForActions = it },
                                            onReplyClick = scrollToReply,
                                            onReactionClick = onToggleReaction,
                                            messageTextSizeSp = appSettings.messageTextSizeSp,
                                            bubbleCornerRadiusDp = appSettings.bubbleCornerRadiusDp,
                                        )
                                    }

                                    is ChatDisplayEntry.Single -> {
                                        val message = entry.message
                                        val activeQuery = if (state.inChatSearchOpen) state.inChatSearchQuery else ""
                                        val isHighlighted = state.highlightedMessageId == message.id
                                        if (dialog.isBroadcastChannel) {
                                            ChannelPostCard(
                                                channelDialog = dialog,
                                                channelAvatar = avatarBitmap,
                                                message = message,
                                                hasDiscussionGroup = fullInfo?.linkedChatId != null,
                                                isDarkTheme = isDark,
                                                strings = strings,
                                                photoBitmaps = state.photoBitmaps,
                                                blurredThumbs = state.blurredThumbs,
                                                mediaTransfers = state.mediaTransfers,
                                                audioState = state.audioPlayback,
                                                webPreviewsByUrl = state.webPreviewsByUrl,
                                                onRequestPhotoMedia = onRequestPhotoMedia,
                                                onPhotoClick = { clickedMsg, _ ->
                                                    onOpenFullscreenMedia(listOf(clickedMsg), 0, 0L)
                                                },
                                                onRequestDocumentThumbnail = onRequestDocumentThumbnail,
                                                onCheckCachedMedia = onCheckCachedMedia,
                                                onDownloadVideo = onDownloadVideo,
                                                onAutoDownloadLoopMedia = onAutoDownloadLoopMedia,
                                                onVideoFullscreenClick = { clickedMsg, seekMs ->
                                                    onOpenFullscreenMedia(listOf(clickedMsg), 0, seekMs)
                                                },
                                                onTogglePlayVoiceOrAudio = onTogglePlayVoiceOrAudio,
                                                onSeekAudioFraction = onSeekAudioFraction,
                                                onCycleAudioSpeed = onCycleAudioSpeed,
                                                onDecodeStickerBitmap = onDecodeStickerBitmap,
                                                onLoadTgsJson = onLoadTgsJson,
                                                onRequestWebPagePreview = onRequestWebPagePreview,
                                                onDownloadOrOpenFile = onDownloadOrOpenFile,
                                                onCancelFileDownload = onCancelFileDownload,
                                                onVotePoll = onVotePoll,
                                                onReactionClick = onToggleReaction,
                                                onSharePost = { messagePendingForward = it },
                                                onOpenComments = onOpenPostComments,
                                                onLongPress = { selectedMessageForActions = it },
                                                messageTextSizeSp = appSettings.messageTextSizeSp,
                                                bubbleCornerRadiusDp = appSettings.bubbleCornerRadiusDp,
                                                searchHighlightQuery = activeQuery,
                                                isSearchHighlighted = isHighlighted,
                                                onStickerClick = { media ->
                                                    media.stickerSetRef?.let(onOpenStickerSetPreview)
                                                },
                                            )
                                        } else {
                                            MessageBubbleRow(
                                                message = message,
                                                repliedMessage = message.replyToMsgId?.let { messagesById[it] },
                                                showSenderName = showSender,
                                                hasTail = hasTail,
                                                isDarkTheme = isDark,
                                                strings = strings,
                                                photoBitmaps = state.photoBitmaps,
                                                blurredThumbs = state.blurredThumbs,
                                                mediaTransfers = state.mediaTransfers,
                                                audioState = state.audioPlayback,
                                                webPreviewsByUrl = state.webPreviewsByUrl,
                                                onRequestPhotoMedia = onRequestPhotoMedia,
                                                onPhotoClick = { clickedMsg, _ ->
                                                    onOpenFullscreenMedia(listOf(clickedMsg), 0, 0L)
                                                },
                                                onRequestDocumentThumbnail = onRequestDocumentThumbnail,
                                                onCheckCachedMedia = onCheckCachedMedia,
                                                onDownloadVideo = onDownloadVideo,
                                                onAutoDownloadLoopMedia = onAutoDownloadLoopMedia,
                                                onVideoFullscreenClick = { clickedMsg, seekMs ->
                                                    onOpenFullscreenMedia(listOf(clickedMsg), 0, seekMs)
                                                },
                                                onTogglePlayVoiceOrAudio = onTogglePlayVoiceOrAudio,
                                                onSeekAudioFraction = onSeekAudioFraction,
                                                onCycleAudioSpeed = onCycleAudioSpeed,
                                                onDecodeStickerBitmap = onDecodeStickerBitmap,
                                                onLoadTgsJson = onLoadTgsJson,
                                                onRequestWebPagePreview = onRequestWebPagePreview,
                                                onDownloadOrOpenFile = onDownloadOrOpenFile,
                                                onCancelFileDownload = onCancelFileDownload,
                                                onLongPress = { selectedMessageForActions = it },
                                                onReplyClick = scrollToReply,
                                                onReactionClick = onToggleReaction,
                                                onVotePoll = onVotePoll,
                                                messageTextSizeSp = appSettings.messageTextSizeSp,
                                                bubbleCornerRadiusDp = appSettings.bubbleCornerRadiusDp,
                                                largeEmojiEnabled = appSettings.largeEmoji,
                                                searchHighlightQuery = activeQuery,
                                                isSearchHighlighted = isHighlighted,
                                                onStickerClick = { media ->
                                                    media.stickerSetRef?.let(onOpenStickerSetPreview)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isLoadingOlderMessages) {
                            item(key = "loading_older_messages") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating "Scroll to bottom" button with unread badge
            val showScrollToBottom by remember {
                derivedStateOf { listState.firstVisibleItemIndex > 2 }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = showScrollToBottom,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch { listState.animateScrollToItem(0) }
                            onMarkVisibleRead()
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scroll_to_bottom_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = strings.scrollToBottomDesc,
                        )
                    }
                    if (dialog.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = if (dialog.unreadCount > 99) "99+" else dialog.unreadCount.toString(),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // Bottom Area: Subscriber Mute/Subscribe Bar OR Full Composer Bar
        if (!canPostInChat) {
            ChannelSubscriberBottomBar(
                dialog = dialog,
                strings = strings,
                onToggleMute = onToggleDialogMute,
                onSubscribe = onSubscribeChannel,
                modifier = Modifier.navigationBarsPadding(),
            )
        } else {
            // Composer Area (Upload progress + Reply/Edit preview + Input Bar + Emoji Picker)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)

                val chatUploads = remember(state.uploadTasks, dialog.peer.key) {
                    state.uploadTasks.filter { it.peerKey == dialog.peer.key }
                }
                ActiveUploadProgressStrip(
                    tasks = chatUploads,
                    strings = strings,
                    onCancelUpload = onCancelUpload,
                    onRetryUpload = onRetryUpload,
                    onDismissFailedUpload = onDismissFailedUpload,
                )

                // Reply or Edit preview bar
                AnimatedVisibility(
                    visible = state.composerMode !is ComposerMode.Normal,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    ComposerModeBanner(
                        mode = state.composerMode,
                        strings = strings,
                        onCancel = onCancelComposerMode,
                    )
                }

                // Inline Emoji Suggestions bar (when enabled & typing a keyword or :shortcode)
                val emojiSuggestions = remember(state.composerText, appSettings.showEmojiSuggestions) {
                    if (appSettings.showEmojiSuggestions) {
                        EmojiSuggestionsCatalog.suggestForInput(state.composerText)
                    } else {
                        emptyList()
                    }
                }
                AnimatedVisibility(
                    visible = emojiSuggestions.isNotEmpty() && !state.voiceRecording.isRecording,
                    enter = if (appSettings.animationsEnabled) expandVertically() else fadeIn(),
                    exit = if (appSettings.animationsEnabled) shrinkVertically() else fadeOut(),
                ) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("emoji_suggestions_bar"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(emojiSuggestions) { suggestedEmoji ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val updated = applySuggestedEmoji(state.composerText, suggestedEmoji)
                                        onComposerTextChanged(updated)
                                    },
                            ) {
                                Text(
                                    text = suggestedEmoji,
                                    fontSize = 20.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Input row (Emoji/Stickers + Multiline Field + Attach + Send/Voice Mic OR Active Recording Bar)
                val isVoiceRecording = state.voiceRecording.isRecording
                val isVoiceLocked = state.voiceRecording.isLocked
                val showMicButton = isVoiceRecording ||
                    (state.composerText.isBlank() && state.composerMode !is ComposerMode.Edit)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    if (isVoiceRecording) {
                        ActiveVoiceRecordingBar(
                            recordingState = state.voiceRecording,
                            strings = strings,
                            onCancelRecording = onCancelVoiceRecording,
                            onSendRecording = onFinishVoiceRecording,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        IconButton(
                            onClick = { showEmojiPicker = !showEmojiPicker },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("emoji_picker_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (showEmojiPicker) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions,
                                contentDescription = strings.emojiButtonDesc,
                                tint = if (showEmojiPicker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .heightIn(min = 28.dp, max = 140.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (state.composerText.isEmpty()) {
                                Text(
                                    text = strings.messageInputPlaceholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            BasicTextField(
                                value = state.composerText,
                                onValueChange = onComposerTextChanged,
                                maxLines = 6,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (appSettings.sendWithEnter &&
                                            keyEvent.type == KeyEventType.KeyDown &&
                                            (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) &&
                                            !keyEvent.isShiftPressed
                                        ) {
                                            if (state.composerText.isNotBlank()) {
                                                onSendMessage()
                                                true
                                            } else {
                                                false
                                            }
                                        } else {
                                            false
                                        }
                                    }
                                    .testTag("message_composer_input"),
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showAttachMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("attach_media_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = strings.attachButtonDesc,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AttachMediaDropdownMenu(
                                expanded = showAttachMenu,
                                strings = strings,
                                onDismiss = { showAttachMenu = false },
                                onPickPhotoOrVideo = {
                                    photoVideoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                    )
                                },
                                onPickFile = {
                                    filePickerLauncher.launch(arrayOf("*/*"))
                                },
                                onCreatePoll = { showCreatePollDialog = true },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    if (showMicButton && !isVoiceLocked) {
                        // Keep mounted at the same call site across idle -> unlocked recording so drag gestures continue uninterrupted
                        VoiceHoldToRecordButton(
                            strings = strings,
                            isRecording = isVoiceRecording,
                            isLocked = isVoiceLocked,
                            onPermissionDenied = onMicPermissionDenied,
                            onStartRecording = {
                                showEmojiPicker = false
                                onStartVoiceRecording()
                            },
                            onLockRecording = onLockVoiceRecording,
                            onCancelRecording = onCancelVoiceRecording,
                            onFinishAndSend = onFinishVoiceRecording,
                            onTooShortHint = onVoiceTooShortHint,
                        )
                    } else if (!isVoiceRecording) {
                        val canSend = state.composerText.isNotBlank() && !state.isSending
                        IconButton(
                            onClick = {
                                if (canSend) onSendMessage()
                            },
                            enabled = canSend,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (canSend) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .testTag("send_message_button"),
                        ) {
                            Icon(
                                imageVector = if (state.composerMode is ComposerMode.Edit) {
                                    Icons.Rounded.Check
                                } else {
                                    Icons.AutoMirrored.Rounded.Send
                                },
                                contentDescription = strings.sendButtonDesc,
                                tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            )
                        }
                    }
                }

                // Categorized Emoji & Installed Stickers Picker
                AnimatedVisibility(
                    visible = showEmojiPicker && !isVoiceRecording,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    EmojiAndStickerPickerPanel(
                        strings = strings,
                        recentEmojis = state.recentEmojis,
                        stickerSets = state.stickerSets,
                        stickerPacksById = state.stickerPacksById,
                        recentStickers = state.recentStickers,
                        favedStickers = state.favedStickers,
                        savedGifs = state.savedGifs,
                        inlineGifResults = state.inlineGifResults,
                        isLoadingSavedGifs = state.isLoadingSavedGifs,
                        isSearchingInlineGifs = state.isSearchingInlineGifs,
                        isLoadingStickerSets = state.isLoadingStickerSets,
                        loadingPackId = state.loadingStickerPackId,
                        mediaTransfers = state.mediaTransfers,
                        blurredThumbs = state.blurredThumbs,
                        onEmojiSelected = { emoji ->
                            onRecordEmojiUsed(emoji)
                            onComposerTextChanged(state.composerText + emoji)
                        },
                        onLoadStickerSets = {
                            onLoadStickerSets()
                            onLoadRecentAndFaveStickers()
                        },
                        onSelectStickerSet = onSelectStickerSet,
                        onSendSticker = onSendSticker,
                        onToggleFaveSticker = onToggleFaveSticker,
                        onLoadSavedGifs = onLoadSavedGifs,
                        onSearchInlineGifs = onSearchInlineGifs,
                        onSendSavedGif = onSendSavedGif,
                        onSendInlineGif = onSendInlineGif,
                        onToggleSaveGif = onToggleSaveGif,
                        onAutoDownloadSticker = onAutoDownloadLoopMedia,
                        onRequestThumbnail = onRequestDocumentThumbnail,
                        onDecodeStickerBitmap = onDecodeStickerBitmap,
                        onLoadTgsJson = onLoadTgsJson,
                    )
                }
            }
        }
    }

    // Send Media Preview Modal
    if (state.draftAttachments.isNotEmpty()) {
        SendMediaPreviewModal(
            items = state.draftAttachments,
            strings = strings,
            decodeThumbnail = onDecodeLocalPreview,
            onRemoveItem = onRemoveDraftAttachment,
            onDismiss = onClearDraftAttachments,
            onSend = onSendDraftMedia,
        )
    }

    // Fullscreen Swipeable Media Viewer (Photos + Videos + Album Carousel)
    state.fullscreenMediaRequest?.let { req ->
        FullscreenMediaViewerDialog(
            request = req,
            photoBitmaps = state.photoBitmaps,
            blurredThumbs = state.blurredThumbs,
            mediaTransfers = state.mediaTransfers,
            strings = strings,
            onRequestFullPhoto = onRequestPhotoMedia,
            onRequestDocumentThumbnail = onRequestDocumentThumbnail,
            onCheckCachedMedia = onCheckCachedMedia,
            onDownloadVideo = onDownloadVideo,
            onCancelDownload = onCancelFileDownload,
            onSaveMediaToGallery = onSaveMediaToGallery,
            onDismiss = onCloseFullscreenMedia,
        )
    }

    if (showCreatePollDialog) {
        CreatePollDialog(
            strings = strings,
            onSendPoll = onSendPoll,
            onDismiss = { showCreatePollDialog = false },
        )
    }

    if (showPinnedSheet && pinnedMessages.isNotEmpty()) {
        val canUnpin = dialog.peer.kind == PeerKind.USER ||
            dialog.isCreator ||
            dialog.adminRights?.pinMessages == true ||
            (dialog.isGroup && dialog.defaultBannedRights?.pinMessagesDenied == false)
        PinnedMessagesListSheet(
            pinnedMessages = pinnedMessages,
            canUnpin = canUnpin,
            strings = strings,
            onJumpToMessage = { targetId ->
                val displayEntries = buildChatDisplayEntries(messages)
                val idx = displayEntries.indexOfFirst { entry ->
                    when (entry) {
                        is ChatDisplayEntry.Single -> entry.message.id == targetId
                        is ChatDisplayEntry.Album -> entry.messages.any { it.id == targetId }
                    }
                }
                if (idx >= 0) {
                    coroutineScope.launch { listState.animateScrollToItem(idx) }
                }
            },
            onUnpinMessage = onTogglePinMessage,
            onDismiss = { showPinnedSheet = false },
        )
    }

    if (showInfoSheet) {
        ChannelAndGroupInfoSheet(
            dialog = dialog,
            state = state,
            strings = strings,
            onLoadFullInfo = onLoadFullInfo,
            onLoadMembers = onLoadMembers,
            onLoadSharedMedia = onLoadSharedMedia,
            onToggleMute = onToggleDialogMute,
            onLeaveChannel = onLeaveChannel,
            onCopyFeedback = onCopyFeedback,
            onOpenAdmins = { showAdminsModal = true },
            onOpenBannedUsers = { showBannedModal = true },
            onOpenDefaultPermissions = { showDefaultPermsModal = true },
            onOpenSlowMode = { showSlowModeDialog = true },
            onOpenAdminLog = { showAdminLogModal = true },
            onPromoteOrEditMember = { quickEditAdminTarget = it },
            onRestrictOrBanMember = { quickRestrictTarget = it },
            onOpenFullscreenMedia = onOpenFullscreenMedia,
            onRequestPhotoMedia = onRequestPhotoMedia,
            onRequestDocumentThumbnail = onRequestDocumentThumbnail,
            onDownloadOrOpenFile = onDownloadOrOpenFile,
            onDismiss = { showInfoSheet = false },
        )
    }

    if (showAdminsModal) {
        AdminListModal(
            dialog = dialog,
            admins = state.adminsByChat[dialog.peer.key].orEmpty(),
            members = state.participantsByChat[dialog.peer.key].orEmpty(),
            isLoading = state.isLoadingParticipants,
            avatarBitmaps = state.avatarBitmaps,
            strings = strings,
            onLoadAdmins = onLoadAdmins,
            onLoadMembers = onLoadMembers,
            onSaveAdmin = onSaveAdmin,
            onRemoveAdmin = onRemoveAdmin,
            onDismiss = { showAdminsModal = false },
        )
    }

    if (showBannedModal) {
        BannedUsersModal(
            dialog = dialog,
            banned = state.bannedByChat[dialog.peer.key].orEmpty(),
            members = state.participantsByChat[dialog.peer.key].orEmpty(),
            isLoading = state.isLoadingParticipants,
            avatarBitmaps = state.avatarBitmaps,
            strings = strings,
            onLoadBanned = onLoadBanned,
            onLoadMembers = onLoadMembers,
            onEditBanned = onEditBanned,
            onDismiss = { showBannedModal = false },
        )
    }

    if (showDefaultPermsModal) {
        DefaultPermissionsModal(
            initialRights = fullInfo?.defaultBannedRights ?: dialog.defaultBannedRights,
            strings = strings,
            onSave = { rights ->
                showDefaultPermsModal = false
                onUpdateDefaultRights(rights)
            },
            onDismiss = { showDefaultPermsModal = false },
        )
    }

    if (showSlowModeDialog) {
        SlowModePickerDialog(
            currentSeconds = fullInfo?.slowmodeSeconds ?: 0,
            strings = strings,
            onSelectSeconds = { sec ->
                showSlowModeDialog = false
                onSetSlowMode(sec)
            },
            onDismiss = { showSlowModeDialog = false },
        )
    }

    if (showMuteDurationSheet) {
        MuteDurationBottomSheet(
            chatTitle = displayTitle,
            strings = strings,
            onSelectSeconds = { durationSec ->
                showMuteDurationSheet = false
                onMuteWithDuration(durationSec)
            },
            onDismiss = { showMuteDurationSheet = false },
        )
    }

    if (showAdminLogModal) {
        AdminLogModal(
            dialog = dialog,
            events = state.adminLogByChat[dialog.peer.key].orEmpty(),
            isLoading = state.isLoadingAdminLog,
            strings = strings,
            onLoadLog = onLoadAdminLog,
            onDismiss = { showAdminLogModal = false },
        )
    }

    quickEditAdminTarget?.let { target ->
        AdminPermissionsEditorModal(
            dialog = dialog,
            participant = target,
            strings = strings,
            onSave = { rights, rank ->
                quickEditAdminTarget = null
                onSaveAdmin(target.user, rights, rank)
            },
            onRemoveAdmin = {
                quickEditAdminTarget = null
                onRemoveAdmin(target.user)
            },
            onDismiss = { quickEditAdminTarget = null },
        )
    }

    quickRestrictTarget?.let { target ->
        RestrictUserModal(
            participant = target,
            strings = strings,
            onSave = { rights ->
                quickRestrictTarget = null
                onEditBanned(target.user, rights)
            },
            onDismiss = { quickRestrictTarget = null },
        )
    }

    state.activeDiscussion?.takeIf { it.sourcePeerKey == dialog.peer.key }?.let { thread ->
        PostCommentsModalSheet(
            thread = thread,
            strings = strings,
            onSendComment = onSendDiscussionComment,
            onDismiss = onClosePostComments,
        )
    }

    // Message Actions Modal Sheet (Quick Reactions + Reply / Copy / Edit / Forward / Pin / Delete)
    selectedMessageForActions?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { selectedMessageForActions = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                // Quick Emoji Reactions Bar
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(QuickReactionEmojis) { emoji ->
                        val active = msg.reactions.any { it.emoji == emoji && it.chosenByMe }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                )
                                .clickable {
                                    selectedMessageForActions = null
                                    onToggleReaction(msg, emoji)
                                }
                                .testTag("quick_react_$emoji"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                MessageActionRow(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    label = strings.actionReply,
                    testTag = "msg_action_reply",
                    onClick = {
                        selectedMessageForActions = null
                        onStartReply(msg)
                    },
                )
                if (msg.text.isNotBlank()) {
                    MessageActionRow(
                        icon = Icons.Rounded.ContentCopy,
                        label = strings.actionCopy,
                        testTag = "msg_action_copy",
                        onClick = {
                            clipboard.setText(AnnotatedString(msg.text))
                            selectedMessageForActions = null
                            onCopyFeedback()
                        },
                    )
                }
                if (msg.isOutgoing && msg.id > 0) {
                    MessageActionRow(
                        icon = Icons.Rounded.Edit,
                        label = strings.actionEdit,
                        testTag = "msg_action_edit",
                        onClick = {
                            selectedMessageForActions = null
                            onStartEdit(msg)
                        },
                    )
                }
                if (msg.id > 0) {
                    MessageActionRow(
                        icon = Icons.Rounded.Shortcut,
                        label = strings.actionForward,
                        testTag = "msg_action_forward",
                        onClick = {
                            selectedMessageForActions = null
                            messagePendingForward = msg
                        },
                    )
                    MessageActionRow(
                        icon = Icons.Rounded.PushPin,
                        label = if (msg.isPinned) strings.actionUnpinMessage else strings.actionPinMessage,
                        testTag = "msg_action_pin",
                        onClick = {
                            selectedMessageForActions = null
                            onTogglePinMessage(msg)
                        },
                    )
                }
                MessageActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = strings.actionDelete,
                    tint = MaterialTheme.colorScheme.error,
                    testTag = "msg_action_delete",
                    onClick = {
                        selectedMessageForActions = null
                        messagePendingDelete = msg
                    },
                )
            }
        }
    }

    // Delete Message Confirmation (Delete for me / Delete for everyone)
    messagePendingDelete?.let { msg ->
        val canDeleteForEveryone = msg.isOutgoing || dialog.peer.kind == PeerKind.USER
        AlertDialog(
            onDismissRequest = { messagePendingDelete = null },
            title = { Text(strings.deleteMessageTitle) },
            text = {
                Text(
                    text = msg.previewSummary().take(120),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (canDeleteForEveryone && dialog.peer.kind != PeerKind.CHANNEL) {
                        TextButton(
                            onClick = {
                                messagePendingDelete = null
                                onDeleteMessage(msg, true)
                            },
                            modifier = Modifier.testTag("delete_for_everyone_button"),
                        ) {
                            Text(strings.deleteForEveryone, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = {
                            messagePendingDelete = null
                            onDeleteMessage(msg, false)
                        },
                        modifier = Modifier.testTag("delete_for_me_button"),
                    ) {
                        Text(strings.deleteForMe, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { messagePendingDelete = null }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }

    // Forward Message Chat Picker Sheet
    messagePendingForward?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { messagePendingForward = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .padding(bottom = 20.dp),
            ) {
                Text(
                    text = strings.forwardToTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                val postPublicLink = if (dialog.isBroadcastChannel && !dialog.username.isNullOrBlank() && msg.id > 0) {
                    "https://t.me/${dialog.username}/${msg.id}"
                } else {
                    null
                }
                if (postPublicLink != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                clipboard.setText(AnnotatedString(postPublicLink))
                                messagePendingForward = null
                                onCopyFeedback()
                            }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .testTag("copy_post_link_action"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = strings.copyInviteLinkButton,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = strings.copyInviteLinkButton,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(state.dialogs.filterNot { it.archived }, key = { it.peer.key }) { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    messagePendingForward = null
                                    onForwardMessage(msg, target)
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PeerAvatar(
                                title = target.title,
                                initials = target.initials,
                                colorIndex = target.avatarColorIndex,
                                bitmap = target.photoId?.let { state.avatarBitmaps["${target.peer.key}_$it"] },
                                size = 40.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = target.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ComposerModeBanner(
    mode: ComposerMode,
    strings: AFgramStrings,
    onCancel: () -> Unit,
) {
    val (icon, title, snippet) = when (mode) {
        is ComposerMode.Reply -> Triple(
            Icons.AutoMirrored.Rounded.Reply,
            "${strings.replyingToPrefix}${mode.message.senderName ?: "Message"}",
            mode.message.previewSummary(),
        )

        is ComposerMode.Edit -> Triple(
            Icons.Rounded.Edit,
            strings.editingMessageLabel,
            mode.message.text,
        )

        ComposerMode.Normal -> return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = snippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .size(40.dp)
                .testTag("cancel_composer_mode_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = strings.closeButtonDesc,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
        )
    }
}

private fun applySuggestedEmoji(currentText: String, emoji: String): String {
    val trimmedEnd = currentText.trimEnd()
    val lastSpace = trimmedEnd.lastIndexOfAny(charArrayOf(' ', '\n'))
    val lastToken = if (lastSpace >= 0) trimmedEnd.substring(lastSpace + 1) else trimmedEnd
    return if (lastToken.startsWith(":")) {
        val prefix = if (lastSpace >= 0) trimmedEnd.substring(0, lastSpace + 1) else ""
        "$prefix$emoji "
    } else {
        "$trimmedEnd $emoji "
    }
}

@Composable
private fun InChatSearchBarRow(
    state: MessengerUiState,
    isGroup: Boolean,
    strings: AFgramStrings,
    showSenderMenu: Boolean,
    onToggleSenderMenu: (Boolean) -> Unit,
    onQueryChanged: (String) -> Unit,
    onSenderFilterSelected: (TelegramPeerRef?) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    onLoadParticipants: () -> Unit,
) {
    val activeKey = state.activePeerKey.orEmpty()
    val participants = state.participantsByChat[activeKey].orEmpty()
    val senderCandidates = remember(participants, state.activeMessages, state.usersCache) {
        val fromParticipants = participants.map { p ->
            TelegramPeerRef(PeerKind.USER, p.user.id, p.user.accessHash) to p.user.displayName
        }
        val fromMessages = state.activeMessages.mapNotNull { msg ->
            val sid = msg.senderId ?: return@mapNotNull null
            val u = state.usersCache[sid]
            val name = msg.senderName ?: u?.displayName ?: return@mapNotNull null
            TelegramPeerRef(PeerKind.USER, sid, u?.accessHash ?: 0L) to name
        }
        (fromParticipants + fromMessages).distinctBy { it.first.id }
    }
    val selectedSenderName = state.inChatSearchFromPeer?.let { sel ->
        senderCandidates.firstOrNull { it.first.id == sel.id }?.second
            ?: state.usersCache[sel.id]?.displayName
            ?: "User ${sel.id}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .testTag("in_chat_search_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (state.inChatSearchQuery.isEmpty()) {
                    Text(
                        text = strings.searchInChatHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = state.inChatSearchQuery,
                    onValueChange = onQueryChanged,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("in_chat_search_input"),
                )
            }

            if (state.isSearchingInChat) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (state.inChatSearchQuery.isNotBlank() || state.inChatSearchFromPeer != null) {
                val total = maxOf(state.inChatSearchTotalCount, state.inChatSearchResults.size)
                val label = if (state.inChatSearchResults.isEmpty()) {
                    strings.searchNoResultsInChat
                } else {
                    String.format(
                        java.util.Locale.US,
                        strings.searchResultCounterFormat,
                        state.inChatSearchCurrentIndex + 1,
                        total,
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .testTag("in_chat_search_counter"),
                )
            }

            if (isGroup) {
                Box {
                    IconButton(
                        onClick = {
                            onLoadParticipants()
                            onToggleSenderMenu(true)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("in_chat_search_sender_filter_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = strings.filterBySenderLabel,
                            tint = if (state.inChatSearchFromPeer != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    DropdownMenu(
                        expanded = showSenderMenu,
                        onDismissRequest = { onToggleSenderMenu(false) },
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.allSendersLabel) },
                            onClick = {
                                onToggleSenderMenu(false)
                                onSenderFilterSelected(null)
                            },
                        )
                        senderCandidates.take(25).forEach { (peerRef, name) ->
                            DropdownMenuItem(
                                text = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    onToggleSenderMenu(false)
                                    onSenderFilterSelected(peerRef)
                                },
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onPrev,
                enabled = state.inChatSearchResults.isNotEmpty(),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("in_chat_search_prev_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Previous",
                )
            }

            IconButton(
                onClick = onNext,
                enabled = state.inChatSearchResults.isNotEmpty(),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("in_chat_search_next_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Next",
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("in_chat_search_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.closeButtonDesc,
                )
            }
        }

        if (selectedSenderName != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.clickable { onSenderFilterSelected(null) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${strings.filterBySenderLabel}: $selectedSenderName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeButtonDesc,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}


