package com.example.ui.messenger

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.i18n.AFgramStrings
import com.example.i18n.AppLanguage
import com.example.services.telegram.NotificationHelper
import com.example.services.telegram.TelegramUser
import com.example.ui.settings.AppSettings
import com.example.ui.settings.ChatWallpaperBackground
import com.example.ui.settings.SettingsRootModal
import com.example.ui.settings.SettingsSection
import com.example.ui.theme.ThemeMode

@Composable
fun MessengerRoot(
    messengerViewModel: MessengerViewModel,
    strings: AFgramStrings,
    language: AppLanguage,
    themeMode: ThemeMode,
    connectedDcId: Int,
    isLoggingOut: Boolean,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onLogOut: () -> Unit,
    appSettings: AppSettings = AppSettings(),
    onUpdateSettings: (AppSettings) -> Unit = {},
    onUserProfileUpdated: (TelegramUser) -> Unit = {},
) {
    val state by messengerViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showNewChannelModal by remember { mutableStateOf(false) }
    var showJoinChannelDialog by remember { mutableStateOf(false) }
    var activeSettingsSection by remember { mutableStateOf<SettingsSection?>(null) }
    var hasNotifPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
        if (!granted) {
            onUpdateSettings(
                appSettings.copy(notifications = appSettings.notifications.copy(promptDismissed = true)),
            )
            messengerViewModel.showSnackbar(strings.notifPermissionDeniedMsg)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(strings) {
        messengerViewModel.syncStrings(strings)
    }

    val showNotificationPrompt = Build.VERSION.SDK_INT >= 33 &&
        !hasNotifPermission &&
        !appSettings.notifications.promptDismissed

    val requestNotificationPermissionAction: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
        }
    }
    val dismissNotificationPromptAction: () -> Unit = {
        onUpdateSettings(
            appSettings.copy(notifications = appSettings.notifications.copy(promptDismissed = true)),
        )
    }

    LaunchedEffect(state.snackbarEvent) {
        val msg = state.snackbarEvent ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        messengerViewModel.consumeSnackbar()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("messenger_root"),
        ) {
            val isSplitLayout = maxWidth >= 720.dp
            val density = LocalDensity.current
            val layoutDirection = LocalLayoutDirection.current

            if (isSplitLayout) {
                var sidebarWidthDp by remember { mutableStateOf(340.dp) }
                val minSidebar = 280.dp
                val maxSidebar = (maxWidth * 0.45f).coerceIn(320.dp, 460.dp)

                Row(modifier = Modifier.fillMaxSize()) {
                    ChatListPane(
                        state = state,
                        strings = strings,
                        language = language,
                        themeMode = themeMode,
                        connectedDcId = connectedDcId,
                        isLoggingOut = isLoggingOut,
                        onSelectFolder = messengerViewModel::selectFolder,
                        onSearchQueryChanged = messengerViewModel::onSearchQueryChanged,
                        onSelectChat = messengerViewModel::selectChat,
                        onRefreshDialogs = messengerViewModel::refreshDialogs,
                        onLoadMoreDialogs = messengerViewModel::loadMoreDialogs,
                        onRequestAvatar = messengerViewModel::requestAvatar,
                        onTogglePin = messengerViewModel::toggleDialogPin,
                        onToggleMute = messengerViewModel::toggleDialogMute,
                        onArchiveDialog = { d -> messengerViewModel.archiveDialog(d, strings.chatArchivedFeedback) },
                        onMarkDialogRead = messengerViewModel::markDialogRead,
                        onDeleteDialog = { d -> messengerViewModel.deleteDialog(d, strings.chatDeletedFeedback) },
                        onOpenSavedMessages = messengerViewModel::openSavedMessages,
                        onOpenNewChannel = { showNewChannelModal = true },
                        onOpenJoinChannel = { showJoinChannelDialog = true },
                        onOpenSettings = { section -> activeSettingsSection = section },
                        onOpenGlobalSearch = messengerViewModel::openGlobalSearch,
                        onMuteWithDuration = messengerViewModel::muteDialogWithDuration,
                        showNotificationPrompt = showNotificationPrompt,
                        onRequestNotificationPermission = requestNotificationPermissionAction,
                        onDismissNotificationPrompt = dismissNotificationPromptAction,
                        onLanguageSelected = onLanguageSelected,
                        onToggleTheme = onToggleTheme,
                        onLogOut = onLogOut,
                        modifier = Modifier.width(sidebarWidthDp),
                    )

                    // Resizable Split Handle
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(6.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                            .pointerInput(layoutDirection, maxSidebar) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val signedDelta = if (layoutDirection == LayoutDirection.Rtl) {
                                        -dragAmount
                                    } else {
                                        dragAmount
                                    }
                                    val deltaDp = with(density) { signedDelta.toDp() }
                                    sidebarWidthDp = (sidebarWidthDp + deltaDp).coerceIn(minSidebar, maxSidebar)
                                }
                            }
                            .testTag("desktop_split_resize_handle"),
                    )

                    val activeDialog = state.activeDialog
                    if (activeDialog != null) {
                        ChatScreenPane(
                            dialog = activeDialog,
                            state = state,
                            strings = strings,
                            themeMode = themeMode,
                            showBackButton = false,
                            onBack = messengerViewModel::closeChat,
                            onLoadOlderMessages = messengerViewModel::loadOlderMessages,
                            onComposerTextChanged = messengerViewModel::onComposerTextChanged,
                            onSendMessage = messengerViewModel::sendCurrentComposerMessage,
                            onStartReply = messengerViewModel::startReply,
                            onStartEdit = messengerViewModel::startEdit,
                            onCancelComposerMode = messengerViewModel::cancelComposerMode,
                            onDeleteMessage = { msg, forAll ->
                                messengerViewModel.deleteMessage(msg, forAll, strings.messageDeletedFeedback)
                            },
                            onForwardMessage = { msg, target ->
                                messengerViewModel.forwardMessage(msg, target, strings.messageForwardedFeedback)
                            },
                            onTogglePinMessage = { msg ->
                                messengerViewModel.togglePinMessage(msg, strings.messagePinnedFeedback)
                            },
                            onToggleReaction = messengerViewModel::toggleReaction,
                            onMarkVisibleRead = { messengerViewModel.markChatAsRead(activeDialog.peer.key) },
                            onToggleDialogMute = { messengerViewModel.toggleDialogMute(activeDialog) },
                            onToggleDialogPin = { messengerViewModel.toggleDialogPin(activeDialog) },
                            onRefreshHistory = { messengerViewModel.selectChat(activeDialog.peer.key) },
                            onCopyFeedback = { messengerViewModel.showSnackbar(strings.copiedToClipboard) },
                            onAttachUris = { uris, forceFile ->
                                messengerViewModel.addDraftAttachments(uris, forceFile, strings)
                            },
                            onDecodeLocalPreview = messengerViewModel::decodeLocalPreview,
                            onRemoveDraftAttachment = messengerViewModel::removeDraftAttachment,
                            onClearDraftAttachments = messengerViewModel::clearDraftAttachments,
                            onSendDraftMedia = { caption, sendAsFile ->
                                messengerViewModel.sendDraftMedia(caption, sendAsFile, strings)
                            },
                            onCancelUpload = { taskId ->
                                messengerViewModel.cancelUpload(taskId, strings)
                            },
                            onRetryUpload = { taskId ->
                                messengerViewModel.retryUpload(taskId, strings)
                            },
                            onDismissFailedUpload = messengerViewModel::dismissFailedUpload,
                            onRequestPhotoMedia = messengerViewModel::requestPhotoMedia,
                            onRequestDocumentThumbnail = messengerViewModel::requestDocumentThumbnail,
                            onCheckCachedMedia = messengerViewModel::ensureCachedMediaState,
                            onDownloadVideo = { docRef, fileName, mimeType, sizeBytes ->
                                messengerViewModel.downloadDocumentToCache(docRef, fileName, mimeType, sizeBytes, strings, showErrorToast = true)
                            },
                            onAutoDownloadLoopMedia = { docRef, fileName, mimeType, sizeBytes ->
                                messengerViewModel.downloadDocumentToCache(docRef, fileName, mimeType, sizeBytes, strings, showErrorToast = false)
                            },
                            onOpenFullscreenMedia = messengerViewModel::openFullscreenMedia,
                            onCloseFullscreenMedia = messengerViewModel::closeFullscreenMedia,
                            onSaveMediaToGallery = { msg ->
                                messengerViewModel.saveMediaToGallery(msg, strings)
                            },
                            onDownloadOrOpenFile = { docRef, fileName, mimeType, sizeBytes ->
                                messengerViewModel.downloadOrOpenDocument(docRef, fileName, mimeType, sizeBytes, strings)
                            },
                            onCancelFileDownload = { key ->
                                messengerViewModel.cancelDocumentDownload(key, strings)
                            },
                            onStartVoiceRecording = messengerViewModel::startVoiceRecording,
                            onLockVoiceRecording = messengerViewModel::lockVoiceRecording,
                            onCancelVoiceRecording = messengerViewModel::cancelVoiceRecording,
                            onFinishVoiceRecording = {
                                messengerViewModel.finishAndSendVoiceRecording(strings)
                            },
                            onVoiceTooShortHint = {
                                messengerViewModel.showSnackbar(strings.voiceRecordingTooShort)
                            },
                            onMicPermissionDenied = {
                                messengerViewModel.showSnackbar(strings.micPermissionDenied)
                            },
                            onTogglePlayVoiceOrAudio = { msgId, docRef, media ->
                                messengerViewModel.togglePlayVoiceOrAudio(msgId, docRef, media, strings)
                            },
                            onSeekAudioFraction = messengerViewModel::seekAudioFraction,
                            onCycleAudioSpeed = messengerViewModel::cycleAudioPlaybackSpeed,
                            onLoadStickerSets = {
                                messengerViewModel.loadStickerSets(strings)
                            },
                            onSelectStickerSet = { setSummary ->
                                messengerViewModel.loadStickerPack(setSummary, strings)
                            },
                            onSendSticker = { sticker ->
                                messengerViewModel.sendSticker(sticker, strings)
                            },
                            onDecodeStickerBitmap = messengerViewModel::decodeStickerBitmap,
                            onLoadTgsJson = messengerViewModel::loadStickerTgsJson,
                            onRequestWebPagePreview = messengerViewModel::requestWebPagePreview,
                            onSendPoll = { draft -> messengerViewModel.sendPoll(draft, strings) },
                            onVotePoll = { msg, chosen -> messengerViewModel.votePoll(msg, chosen, strings) },
                            onLoadFullInfo = { messengerViewModel.loadFullChannelOrChat(activeDialog.peer.key) },
                            onLoadPinnedMessages = { messengerViewModel.loadPinnedMessages(activeDialog.peer.key) },
                            onLoadSharedMedia = { tab -> messengerViewModel.loadSharedMedia(activeDialog.peer.key, tab) },
                            onLoadMembers = { messengerViewModel.loadChannelMembers(activeDialog.peer.key) },
                            onLoadAdmins = { messengerViewModel.loadChannelAdmins(activeDialog.peer.key) },
                            onLoadBanned = { messengerViewModel.loadChannelBanned(activeDialog.peer.key) },
                            onSaveAdmin = { user, rights, rank ->
                                messengerViewModel.saveAdminRights(activeDialog.peer.key, user, rights, rank, strings)
                            },
                            onRemoveAdmin = { user ->
                                messengerViewModel.removeAdmin(activeDialog.peer.key, user, strings)
                            },
                            onEditBanned = { user, rights ->
                                messengerViewModel.editBannedRights(activeDialog.peer.key, user, rights, strings)
                            },
                            onUpdateDefaultRights = { rights ->
                                messengerViewModel.updateDefaultBannedRights(activeDialog.peer.key, rights, strings)
                            },
                            onSetSlowMode = { sec ->
                                messengerViewModel.setSlowMode(activeDialog.peer.key, sec, strings)
                            },
                            onLoadAdminLog = { messengerViewModel.loadAdminLog(activeDialog.peer.key) },
                            onLeaveChannel = { messengerViewModel.leaveChannel(activeDialog, strings) },
                            onSubscribeChannel = { messengerViewModel.subscribeChannel(activeDialog, strings) },
                            onOpenPostComments = { post ->
                                messengerViewModel.openPostComments(activeDialog, post, strings)
                            },
                            onClosePostComments = messengerViewModel::closePostComments,
                            onSendDiscussionComment = { text ->
                                messengerViewModel.sendDiscussionComment(text, strings)
                            },
                            onOpenInChatSearch = messengerViewModel::openInChatSearch,
                            onCloseInChatSearch = messengerViewModel::closeInChatSearch,
                            onInChatSearchQueryChanged = messengerViewModel::onInChatSearchQueryChanged,
                            onInChatSearchFromSenderChanged = messengerViewModel::onInChatSearchFromSenderChanged,
                            onInChatSearchPrev = { messengerViewModel.stepInChatSearch(1) },
                            onInChatSearchNext = { messengerViewModel.stepInChatSearch(-1) },
                            onMuteWithDuration = { sec -> messengerViewModel.muteDialogWithDuration(activeDialog, sec) },
                            onOpenStickerSetPreview = { ref -> messengerViewModel.openStickerSetPreview(ref, strings) },
                            onRecordEmojiUsed = messengerViewModel::recordEmojiUsed,
                            onLoadRecentAndFaveStickers = messengerViewModel::loadRecentAndFaveStickers,
                            onToggleFaveSticker = { sticker -> messengerViewModel.toggleFaveSticker(sticker, strings) },
                            onLoadSavedGifs = messengerViewModel::loadSavedGifs,
                            onSearchInlineGifs = { q -> messengerViewModel.searchInlineGifs(q, strings) },
                            onSendSavedGif = { gif -> messengerViewModel.sendSavedGif(gif, strings) },
                            onSendInlineGif = { gif -> messengerViewModel.sendInlineGif(gif, strings) },
                            onToggleSaveGif = { gif, saved -> messengerViewModel.toggleSaveGif(gif, saved, strings) },
                            appSettings = appSettings,
                            wallpaperBitmap = state.wallpaperBitmap,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        EmptyConversationState(
                            strings = strings,
                            themeMode = themeMode,
                            appSettings = appSettings,
                            wallpaperBitmap = state.wallpaperBitmap,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                // Full-screen stack navigation on mobile
                val activeDialog = state.activeDialog
                AnimatedContent(
                    targetState = activeDialog?.peer?.key,
                    transitionSpec = {
                        val dur = if (appSettings.animationsEnabled) 240 else 0
                        val enteringChat = targetState != null
                        if (enteringChat) {
                            (slideInHorizontally(tween(dur)) { it / 3 } + fadeIn(tween(dur)))
                                .togetherWith(fadeOut(tween(dur)))
                        } else {
                            fadeIn(tween(dur))
                                .togetherWith(slideOutHorizontally(tween(dur)) { it / 3 } + fadeOut(tween(dur)))
                        }
                    },
                    label = "mobileMessengerStack",
                ) { peerKey ->
                    val currentDialog = peerKey?.let { key -> state.dialogs.firstOrNull { it.peer.key == key } }
                    if (currentDialog != null) {
                        ChatScreenPane(
                            dialog = currentDialog,
                            state = state,
                            strings = strings,
                            themeMode = themeMode,
                            showBackButton = true,
                            onBack = messengerViewModel::closeChat,
                            onLoadOlderMessages = messengerViewModel::loadOlderMessages,
                            onComposerTextChanged = messengerViewModel::onComposerTextChanged,
                            onSendMessage = messengerViewModel::sendCurrentComposerMessage,
                            onStartReply = messengerViewModel::startReply,
                            onStartEdit = messengerViewModel::startEdit,
                            onCancelComposerMode = messengerViewModel::cancelComposerMode,
                            onDeleteMessage = { msg, forAll ->
                                messengerViewModel.deleteMessage(msg, forAll, strings.messageDeletedFeedback)
                            },
                            onForwardMessage = { msg, target ->
                                messengerViewModel.forwardMessage(msg, target, strings.messageForwardedFeedback)
                            },
                            onTogglePinMessage = { msg ->
                                messengerViewModel.togglePinMessage(msg, strings.messagePinnedFeedback)
                            },
                            onToggleReaction = messengerViewModel::toggleReaction,
                            onMarkVisibleRead = { messengerViewModel.markChatAsRead(currentDialog.peer.key) },
                            onToggleDialogMute = { messengerViewModel.toggleDialogMute(currentDialog) },
                            onToggleDialogPin = { messengerViewModel.toggleDialogPin(currentDialog) },
                            onRefreshHistory = { messengerViewModel.selectChat(currentDialog.peer.key) },
                            onCopyFeedback = { messengerViewModel.showSnackbar(strings.copiedToClipboard) },
                            onAttachUris = { uris, forceFile ->
                                messengerViewModel.addDraftAttachments(uris, forceFile, strings)
                            },
                            onDecodeLocalPreview = messengerViewModel::decodeLocalPreview,
                            onRemoveDraftAttachment = messengerViewModel::removeDraftAttachment,
                            onClearDraftAttachments = messengerViewModel::clearDraftAttachments,
                            onSendDraftMedia = { caption, sendAsFile ->
                                messengerViewModel.sendDraftMedia(caption, sendAsFile, strings)
                            },
                            onCancelUpload = { taskId ->
                                messengerViewModel.cancelUpload(taskId, strings)
                            },
                            onRetryUpload = { taskId ->
                                messengerViewModel.retryUpload(taskId, strings)
                            },
                            onDismissFailedUpload = messengerViewModel::dismissFailedUpload,
                            onRequestPhotoMedia = messengerViewModel::requestPhotoMedia,
                            onRequestDocumentThumbnail = messengerViewModel::requestDocumentThumbnail,
                            onCheckCachedMedia = messengerViewModel::ensureCachedMediaState,
                            onDownloadVideo = { docRef, fileName, mimeType, sizeBytes ->
                                messengerViewModel.downloadDocumentToCache(docRef, fileName, mimeType, sizeBytes, strings, showErrorToast = true)
                            },
                            onAutoDownloadLoopMedia = { docRef, fileName, mimeType, sizeBytes ->
                                messengerViewModel.downloadDocumentToCache(docRef, fileName, mimeType, sizeBytes, strings, showErrorToast = false)
                            },
                            onOpenFullscreenMedia = messengerViewModel::openFullscreenMedia,
                            onCloseFullscreenMedia = messengerViewModel::closeFullscreenMedia,
                            onSaveMediaToGallery = { msg ->
                                messengerViewModel.saveMediaToGallery(msg, strings)
                            },
                            onDownloadOrOpenFile = { docRef, fileName, mimeType, sizeBytes ->
                                messengerViewModel.downloadOrOpenDocument(docRef, fileName, mimeType, sizeBytes, strings)
                            },
                            onCancelFileDownload = { key ->
                                messengerViewModel.cancelDocumentDownload(key, strings)
                            },
                            onStartVoiceRecording = messengerViewModel::startVoiceRecording,
                            onLockVoiceRecording = messengerViewModel::lockVoiceRecording,
                            onCancelVoiceRecording = messengerViewModel::cancelVoiceRecording,
                            onFinishVoiceRecording = {
                                messengerViewModel.finishAndSendVoiceRecording(strings)
                            },
                            onVoiceTooShortHint = {
                                messengerViewModel.showSnackbar(strings.voiceRecordingTooShort)
                            },
                            onMicPermissionDenied = {
                                messengerViewModel.showSnackbar(strings.micPermissionDenied)
                            },
                            onTogglePlayVoiceOrAudio = { msgId, docRef, media ->
                                messengerViewModel.togglePlayVoiceOrAudio(msgId, docRef, media, strings)
                            },
                            onSeekAudioFraction = messengerViewModel::seekAudioFraction,
                            onCycleAudioSpeed = messengerViewModel::cycleAudioPlaybackSpeed,
                            onLoadStickerSets = {
                                messengerViewModel.loadStickerSets(strings)
                            },
                            onSelectStickerSet = { setSummary ->
                                messengerViewModel.loadStickerPack(setSummary, strings)
                            },
                            onSendSticker = { sticker ->
                                messengerViewModel.sendSticker(sticker, strings)
                            },
                            onDecodeStickerBitmap = messengerViewModel::decodeStickerBitmap,
                            onLoadTgsJson = messengerViewModel::loadStickerTgsJson,
                            onRequestWebPagePreview = messengerViewModel::requestWebPagePreview,
                            onSendPoll = { draft -> messengerViewModel.sendPoll(draft, strings) },
                            onVotePoll = { msg, chosen -> messengerViewModel.votePoll(msg, chosen, strings) },
                            onLoadFullInfo = { messengerViewModel.loadFullChannelOrChat(currentDialog.peer.key) },
                            onLoadPinnedMessages = { messengerViewModel.loadPinnedMessages(currentDialog.peer.key) },
                            onLoadSharedMedia = { tab -> messengerViewModel.loadSharedMedia(currentDialog.peer.key, tab) },
                            onLoadMembers = { messengerViewModel.loadChannelMembers(currentDialog.peer.key) },
                            onLoadAdmins = { messengerViewModel.loadChannelAdmins(currentDialog.peer.key) },
                            onLoadBanned = { messengerViewModel.loadChannelBanned(currentDialog.peer.key) },
                            onSaveAdmin = { user, rights, rank ->
                                messengerViewModel.saveAdminRights(currentDialog.peer.key, user, rights, rank, strings)
                            },
                            onRemoveAdmin = { user ->
                                messengerViewModel.removeAdmin(currentDialog.peer.key, user, strings)
                            },
                            onEditBanned = { user, rights ->
                                messengerViewModel.editBannedRights(currentDialog.peer.key, user, rights, strings)
                            },
                            onUpdateDefaultRights = { rights ->
                                messengerViewModel.updateDefaultBannedRights(currentDialog.peer.key, rights, strings)
                            },
                            onSetSlowMode = { sec ->
                                messengerViewModel.setSlowMode(currentDialog.peer.key, sec, strings)
                            },
                            onLoadAdminLog = { messengerViewModel.loadAdminLog(currentDialog.peer.key) },
                            onLeaveChannel = { messengerViewModel.leaveChannel(currentDialog, strings) },
                            onSubscribeChannel = { messengerViewModel.subscribeChannel(currentDialog, strings) },
                            onOpenPostComments = { post ->
                                messengerViewModel.openPostComments(currentDialog, post, strings)
                            },
                            onClosePostComments = messengerViewModel::closePostComments,
                            onSendDiscussionComment = { text ->
                                messengerViewModel.sendDiscussionComment(text, strings)
                            },
                            onOpenInChatSearch = messengerViewModel::openInChatSearch,
                            onCloseInChatSearch = messengerViewModel::closeInChatSearch,
                            onInChatSearchQueryChanged = messengerViewModel::onInChatSearchQueryChanged,
                            onInChatSearchFromSenderChanged = messengerViewModel::onInChatSearchFromSenderChanged,
                            onInChatSearchPrev = { messengerViewModel.stepInChatSearch(1) },
                            onInChatSearchNext = { messengerViewModel.stepInChatSearch(-1) },
                            onMuteWithDuration = { sec -> messengerViewModel.muteDialogWithDuration(currentDialog, sec) },
                            onOpenStickerSetPreview = { ref -> messengerViewModel.openStickerSetPreview(ref, strings) },
                            onRecordEmojiUsed = messengerViewModel::recordEmojiUsed,
                            onLoadRecentAndFaveStickers = messengerViewModel::loadRecentAndFaveStickers,
                            onToggleFaveSticker = { sticker -> messengerViewModel.toggleFaveSticker(sticker, strings) },
                            onLoadSavedGifs = messengerViewModel::loadSavedGifs,
                            onSearchInlineGifs = { q -> messengerViewModel.searchInlineGifs(q, strings) },
                            onSendSavedGif = { gif -> messengerViewModel.sendSavedGif(gif, strings) },
                            onSendInlineGif = { gif -> messengerViewModel.sendInlineGif(gif, strings) },
                            onToggleSaveGif = { gif, saved -> messengerViewModel.toggleSaveGif(gif, saved, strings) },
                            appSettings = appSettings,
                            wallpaperBitmap = state.wallpaperBitmap,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        ChatListPane(
                            state = state,
                            strings = strings,
                            language = language,
                            themeMode = themeMode,
                            connectedDcId = connectedDcId,
                            isLoggingOut = isLoggingOut,
                            onSelectFolder = messengerViewModel::selectFolder,
                            onSearchQueryChanged = messengerViewModel::onSearchQueryChanged,
                            onSelectChat = messengerViewModel::selectChat,
                            onRefreshDialogs = messengerViewModel::refreshDialogs,
                            onLoadMoreDialogs = messengerViewModel::loadMoreDialogs,
                            onRequestAvatar = messengerViewModel::requestAvatar,
                            onTogglePin = messengerViewModel::toggleDialogPin,
                            onToggleMute = messengerViewModel::toggleDialogMute,
                            onArchiveDialog = { d -> messengerViewModel.archiveDialog(d, strings.chatArchivedFeedback) },
                            onMarkDialogRead = messengerViewModel::markDialogRead,
                            onDeleteDialog = { d -> messengerViewModel.deleteDialog(d, strings.chatDeletedFeedback) },
                            onOpenSavedMessages = messengerViewModel::openSavedMessages,
                            onOpenNewChannel = { showNewChannelModal = true },
                            onOpenJoinChannel = { showJoinChannelDialog = true },
                            onOpenSettings = { section -> activeSettingsSection = section },
                            onOpenGlobalSearch = messengerViewModel::openGlobalSearch,
                            onMuteWithDuration = messengerViewModel::muteDialogWithDuration,
                            showNotificationPrompt = showNotificationPrompt,
                            onRequestNotificationPermission = requestNotificationPermissionAction,
                            onDismissNotificationPrompt = dismissNotificationPromptAction,
                            onLanguageSelected = onLanguageSelected,
                            onToggleTheme = onToggleTheme,
                            onLogOut = onLogOut,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    val searchAnimDur = if (appSettings.animationsEnabled) 220 else 0
    AnimatedVisibility(
        visible = state.isGlobalSearchOpen,
        enter = fadeIn(tween(searchAnimDur)) + slideInVertically(tween(searchAnimDur)) { it / 14 },
        exit = fadeOut(tween(searchAnimDur)) + slideOutVertically(tween(searchAnimDur)) { it / 14 },
    ) {
        GlobalSearchScreen(
            state = state,
            strings = strings,
            onClose = messengerViewModel::closeGlobalSearch,
            onQueryChanged = messengerViewModel::onGlobalSearchQueryChanged,
            onSubmitSearch = messengerViewModel::submitGlobalSearch,
            onSelectFilter = messengerViewModel::selectGlobalSearchFilter,
            onSelectRecentSearch = { term ->
                messengerViewModel.onGlobalSearchQueryChanged(term)
                messengerViewModel.submitGlobalSearch()
            },
            onRemoveRecentSearch = messengerViewModel::removeRecentSearch,
            onClearRecentSearches = messengerViewModel::clearRecentSearches,
            onSelectPeerHit = messengerViewModel::openGlobalPeerHit,
            onSelectMessageHit = messengerViewModel::openGlobalMessageHit,
            onLoadMoreMessages = messengerViewModel::loadMoreGlobalSearchMessages,
            onRequestAvatar = messengerViewModel::requestAvatar,
        )
    }

    if ((state.previewedStickerSet != null || state.isLoadingPreviewStickerSet) && activeSettingsSection == null) {
        val installedIds = remember(state.stickerSets) { state.stickerSets.map { it.id }.toSet() }
        val pack = state.previewedStickerSet
        StickerSetPreviewModalSheet(
            pack = pack,
            isLoading = state.isLoadingPreviewStickerSet,
            isInstalled = pack != null && pack.summary.id in installedIds,
            strings = strings,
            mediaTransfers = state.mediaTransfers,
            blurredThumbs = state.blurredThumbs,
            onInstall = { ref -> messengerViewModel.installStickerSet(ref, false, strings) },
            onUninstall = { ref -> messengerViewModel.uninstallStickerSet(ref, strings) },
            onSendSticker = { sticker ->
                messengerViewModel.dismissStickerSetPreview()
                messengerViewModel.sendSticker(sticker, strings)
            },
            onToggleFaveSticker = { sticker -> messengerViewModel.toggleFaveSticker(sticker, strings) },
            onAutoDownloadSticker = { docRef, name, mime, size ->
                messengerViewModel.downloadDocumentToCache(docRef, name, mime, size, strings, showErrorToast = false)
            },
            onRequestThumbnail = messengerViewModel::requestDocumentThumbnail,
            onDecodeStickerBitmap = messengerViewModel::decodeStickerBitmap,
            onLoadTgsJson = messengerViewModel::loadStickerTgsJson,
            onDismiss = messengerViewModel::dismissStickerSetPreview,
        )
    }

    if (showNewChannelModal) {
        NewChannelModal(
            strings = strings,
            isSubmitting = state.isCreatingOrJoiningChannel,
            isCheckingUsername = state.isCheckingUsername,
            usernameAvailable = state.channelUsernameAvailable,
            decodeLocalPreview = messengerViewModel::decodeLocalPreview,
            onCheckUsername = { username ->
                messengerViewModel.checkChannelUsernameAvailability(username)
            },
            onResetUsernameCheck = messengerViewModel::resetChannelUsernameCheck,
            onCreateChannel = { title, desc, photoUri, isPublic, username, onCreated ->
                messengerViewModel.createChannelAndConfigure(
                    title = title,
                    description = desc,
                    photoUri = photoUri,
                    isPublic = isPublic,
                    publicUsername = username,
                    strings = strings,
                    onCreated = onCreated,
                )
            },
            onCopyFeedback = { messengerViewModel.showSnackbar(strings.linkCopiedFeedback) },
            onDismiss = {
                messengerViewModel.resetChannelUsernameCheck()
                showNewChannelModal = false
            },
        )
    }

    if (showJoinChannelDialog) {
        JoinChannelDialog(
            strings = strings,
            isJoining = state.isCreatingOrJoiningChannel,
            onJoin = { rawInput, onDone ->
                messengerViewModel.joinChannelOrInvite(rawInput, strings) { dialog ->
                    if (dialog != null) {
                        onDone()
                    }
                }
            },
            onDismiss = { showJoinChannelDialog = false },
        )
    }

    activeSettingsSection?.let { initialSection ->
        SettingsRootModal(
            initialSection = initialSection,
            state = state,
            strings = strings,
            language = language,
            settings = appSettings,
            isLoggingOut = isLoggingOut,
            onDismiss = { activeSettingsSection = null },
            onUpdateSettings = onUpdateSettings,
            onLanguageSelected = onLanguageSelected,
            onLoadSelfProfile = { messengerViewModel.loadSelfProfile(strings) },
            onCheckSelfUsername = messengerViewModel::checkSelfUsernameAvailability,
            onResetSelfUsernameCheck = messengerViewModel::resetSelfUsernameCheck,
            onSaveSelfProfile = { first, last, bio, username, onDone ->
                messengerViewModel.saveSelfProfile(
                    firstName = first,
                    lastName = last,
                    bio = bio,
                    username = username,
                    strings = strings,
                    onUserUpdated = onUserProfileUpdated,
                    onSaved = onDone,
                )
            },
            onUploadProfilePhoto = { cropped ->
                messengerViewModel.uploadSelfProfilePhoto(
                    croppedBitmap = cropped,
                    strings = strings,
                    onUserUpdated = onUserProfileUpdated,
                )
            },
            onDeleteProfilePhoto = { photoRef ->
                messengerViewModel.deleteSelfProfilePhoto(
                    photoRef = photoRef,
                    strings = strings,
                    onUserUpdated = onUserProfileUpdated,
                )
            },
            onRequestPhotoMedia = messengerViewModel::requestPhotoMedia,
            onSaveCustomWallpaperUri = messengerViewModel::saveCustomWallpaperFromUri,
            onLoadWallpaperBitmap = messengerViewModel::loadWallpaperPreviewBitmap,
            onLoadStorageBreakdown = messengerViewModel::loadStorageBreakdown,
            onClearCache = { messengerViewModel.clearAllMediaCache(strings) },
            onLoadActiveSessions = { messengerViewModel.loadActiveSessions(strings) },
            onTerminateSession = { hash -> messengerViewModel.terminateSession(hash, strings) },
            onTerminateAllOtherSessions = { messengerViewModel.terminateAllOtherSessions(strings) },
            onLoadScopeNotifySettings = messengerViewModel::loadScopeNotifySettings,
            onToggleScopeNotify = messengerViewModel::toggleScopeNotify,
            onLoadInstalledStickers = { messengerViewModel.loadStickerSets(strings, forceRefresh = true) },
            onLoadFeaturedStickers = messengerViewModel::loadFeaturedStickerSets,
            onSearchStickerSets = messengerViewModel::searchStickerSets,
            onReorderStickerSets = messengerViewModel::reorderStickerSets,
            onInstallStickerSet = { ref, archived -> messengerViewModel.installStickerSet(ref, archived, strings) },
            onUninstallStickerSet = { ref -> messengerViewModel.uninstallStickerSet(ref, strings) },
            onPreviewStickerSet = { ref -> messengerViewModel.openStickerSetPreview(ref, strings) },
            onDismissStickerSetPreview = messengerViewModel::dismissStickerSetPreview,
            onSendSticker = { sticker ->
                messengerViewModel.dismissStickerSetPreview()
                activeSettingsSection = null
                messengerViewModel.sendSticker(sticker, strings)
            },
            onToggleFaveSticker = { sticker -> messengerViewModel.toggleFaveSticker(sticker, strings) },
            onAutoDownloadMedia = { docRef, name, mime, size ->
                messengerViewModel.downloadDocumentToCache(docRef, name, mime, size, strings, showErrorToast = false)
            },
            onRequestDocumentThumbnail = messengerViewModel::requestDocumentThumbnail,
            onDecodeStickerBitmap = messengerViewModel::decodeStickerBitmap,
            onLoadTgsJson = messengerViewModel::loadStickerTgsJson,
            onShowToast = messengerViewModel::showSnackbar,
            onLogOut = onLogOut,
        )
    }
}

@Composable
private fun EmptyConversationState(
    strings: AFgramStrings,
    themeMode: ThemeMode,
    appSettings: AppSettings,
    wallpaperBitmap: android.graphics.Bitmap?,
    modifier: Modifier = Modifier,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("empty_conversation_state"),
        contentAlignment = Alignment.Center,
    ) {
        ChatWallpaperBackground(
            wallpaper = appSettings.wallpaper,
            isDarkTheme = isDark,
            customBitmap = wallpaperBitmap,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier.size(96.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.afgram_launcher_fg_1797387404028),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            ) {
                Text(
                    text = strings.selectChatEmptyTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = strings.unofficialNotice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
