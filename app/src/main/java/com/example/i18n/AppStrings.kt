package com.example.i18n

import androidx.compose.runtime.Immutable

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val shortLabel: String,
    val isRtl: Boolean,
) {
    ENGLISH("en", "English", "EN", false),
    DARI("fa", "فارسی (دری)", "دری", true),
    PASHTO("ps", "پښتو", "پښتو", true);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

@Immutable
interface AFgramStrings {
    val appName: String
    val unofficialNotice: String
    val signInTitle: String
    val signInSubtitle: String
    val countryLabel: String
    val searchCountryPlaceholder: String
    val phoneNumberLabel: String
    val phoneNumberPlaceholder: String
    val nextButton: String
    val logInWithQrButton: String
    val logInWithPhoneButton: String
    val connectingToTelegram: String
    val migratingDc: String
    // Code screen
    val verifyCodeTitle: String
    val codeSentViaApp: String
    val codeSentViaSms: String
    val codeSentViaCall: String
    val codeSentGeneric: String
    val editPhoneNumber: String
    val resendCodeIn: String
    val resendCodeButton: String
    val verifyButton: String
    // 2FA screen
    val twoFaTitle: String
    val twoFaSubtitle: String
    val passwordLabel: String
    val passwordHintPrefix: String
    val signInButton: String
    val backButton: String
    // QR screen
    val qrTitle: String
    val qrSubtitle: String
    val qrStep1: String
    val qrStep2: String
    val qrStep3: String
    val qrRefreshing: String
    val qrExpiresIn: String
    val qrRefreshButton: String
    val qrWaitingApproval: String
    // Errors
    val errPhoneInvalid: String
    val errCodeInvalid: String
    val errCodeExpired: String
    val errPasswordInvalid: String
    val errFloodWait: String
    val errSignUpRequired: String
    val errNetwork: String
    val errMissingApiTitle: String
    val errMissingApiBody: String
    val errGenericPrefix: String
    // Theme & Language
    val lightTheme: String
    val darkTheme: String
    val languageLabel: String
    // Authenticated Foundation Shell
    val sessionActiveBadge: String
    val foundationChatsTitle: String
    val foundationSearchHint: String
    val foundationWelcomeTitle: String
    val foundationWelcomeSubtitle: String
    val foundationConnectedDc: String
    val foundationSessionSaved: String
    val foundationChatPlaceholderTitle: String
    val foundationChatPlaceholderBody: String
    val logOutButton: String
    val loggingOut: String
    val restoringSession: String
    val stepPhone: String
    val stepCode: String
    val stepTwoFa: String
    // Messenger — Chat List & Folders
    val searchChatsPlaceholder: String
    val folderAll: String
    val folderPersonal: String
    val folderGroups: String
    val folderChannels: String
    val connectingBanner: String
    val reconnectingBanner: String
    val noChatsInFolder: String
    val noSearchMatches: String
    val retryButton: String
    val savedMessagesTitle: String
    // Dialog context actions
    val actionPin: String
    val actionUnpin: String
    val actionMute: String
    val actionUnmute: String
    val actionArchive: String
    val actionMarkAsRead: String
    val actionDeleteChat: String
    val deleteChatConfirmTitle: String
    val deleteChatConfirmBody: String
    // Presence & Status
    val statusOnline: String
    val statusLastSeenRecently: String
    val statusLastSeenWeek: String
    val statusLastSeenMonth: String
    val statusLastSeenPrefix: String
    val statusTyping: String
    val statusMembersCount: String
    val statusSubscribersCount: String
    // Chat Screen & Bubbles
    val selectChatEmptyTitle: String
    val selectChatEmptySubtitle: String
    val noMessagesYet: String
    val messageInputPlaceholder: String
    val editedLabel: String
    val forwardedFromPrefix: String
    val replyingToPrefix: String
    val editingMessageLabel: String
    val todayLabel: String
    val yesterdayLabel: String
    val scrollToBottomDesc: String
    val sendButtonDesc: String
    val emojiButtonDesc: String
    val menuButtonDesc: String
    val closeButtonDesc: String
    // Message Actions
    val actionReply: String
    val actionCopy: String
    val actionEdit: String
    val actionDelete: String
    val actionForward: String
    val actionPinMessage: String
    val actionUnpinMessage: String
    val actionReact: String
    val deleteMessageTitle: String
    val deleteForMe: String
    val deleteForEveryone: String
    val cancelButton: String
    val forwardToTitle: String
    val copiedToClipboard: String
    val messageDeletedFeedback: String
    val messageForwardedFeedback: String
    val messagePinnedFeedback: String
    val chatArchivedFeedback: String
    val chatDeletedFeedback: String
    // Media Placeholders
    val mediaPhoto: String
    val mediaVideo: String
    val mediaVoice: String
    val mediaFile: String
    val mediaSticker: String
    val mediaPoll: String
    val mediaLocation: String
    val mediaContact: String
    val mediaComingSoonHint: String
    // Attach Menu, Send Preview, Download & Fullscreen Viewer
    val attachButtonDesc: String
    val attachMenuTitle: String
    val attachPhotoOrVideo: String
    val attachFile: String
    val previewModalTitle: String
    val previewAddCaptionHint: String
    val previewSendAsFile: String
    val previewRemoveItemDesc: String
    val previewSendItemsButton: String
    val uploadingProgressLabel: String
    val uploadCanceledFeedback: String
    val downloadFileButton: String
    val openFileButton: String
    val downloadingLabel: String
    val downloadCanceledFeedback: String
    val downloadFailedFeedback: String
    val saveToGalleryButton: String
    val savedToGalleryFeedback: String
    val saveFailedFeedback: String
    val resetZoomHint: String
    val errFileTooBig: String
    val errMediaEmpty: String
    val errFilePartsInvalid: String
    // Video, Album, GIF, Video Note & Retry
    val uploadFailedLabel: String
    val tapToPlayVideo: String
    val fullscreenDesc: String
    val exitFullscreenDesc: String
    val muteButtonDesc: String
    val unmuteButtonDesc: String
    val playbackSpeedDesc: String
    val mediaCounterFormat: String
    val albumSummaryPrefix: String
    val mediaGif: String
    val mediaVideoNote: String
    val savedVideoToGalleryFeedback: String
    val saveVideoFailedFeedback: String
    // Voice Recording, Audio Player, Stickers, Link Previews, Location & Contact
    val micButtonDesc: String
    val micPermissionDenied: String
    val voiceSlideToCancel: String
    val voiceSlideUpToLock: String
    val voiceRecordingTooShort: String
    val voiceLockedLabel: String
    val voiceSendButtonDesc: String
    val playVoiceDesc: String
    val pauseVoiceDesc: String
    val mediaAudio: String
    val emojiTabLabel: String
    val stickersTabLabel: String
    val loadingStickersLabel: String
    val noStickersFoundLabel: String
    val sendStickerFailed: String
    val openLinkDesc: String
    val openInMapsButton: String
    val callContactButton: String
    // Navigation Drawer / Account Menu
    val drawerAccountTitle: String
    val drawerAppearance: String
    val drawerSavedMessages: String
    val refreshChatsAction: String
    // Channels & Join/Leave
    val newChannelAction: String
    val joinChannelAction: String
    val newChannelTitle: String
    val channelSetupStep2Title: String
    val channelNameLabel: String
    val channelDescriptionLabel: String
    val channelAddPhotoLabel: String
    val channelTypePublic: String
    val channelTypePublicDesc: String
    val channelTypePrivate: String
    val channelTypePrivateDesc: String
    val channelUsernameLabel: String
    val channelUsernameChecking: String
    val channelUsernameAvailable: String
    val channelInviteLinkLabel: String
    val copyInviteLinkButton: String
    val linkCopiedFeedback: String
    val createChannelButton: String
    val creatingChannelLabel: String
    val joinChannelTitle: String
    val joinChannelHint: String
    val joinChannelButton: String
    val leaveChannelButton: String
    val leaveChannelConfirmBody: String
    val subscribeButton: String
    val channelInfoTitle: String
    val groupInfoTitle: String
    val descriptionSectionLabel: String
    val subscribersTabLabel: String
    val membersTabLabel: String
    val sharedMediaTabLabel: String
    val sharedFilesTabLabel: String
    val sharedAudioTabLabel: String
    val sharedLinksTabLabel: String
    val noSharedItemsLabel: String
    val commentsButtonLabel: String
    val commentsCountFormat: String
    val commentsTitle: String
    val noCommentsYet: String
    val writeCommentHint: String
    val sharePostButton: String
    // Admin Permissions, Banned/Restricted, Default Permissions, Slow Mode & Admin Log
    val administratorsTitle: String
    val addAdminButton: String
    val editAdminRightsTitle: String
    val ownerBadgeLabel: String
    val adminBadgeLabel: String
    val removeAdminButton: String
    val adminRankLabel: String
    val permChangeInfo: String
    val permPostMessages: String
    val permEditMessages: String
    val permDeleteMessages: String
    val permBanUsers: String
    val permInviteUsers: String
    val permPinMessages: String
    val permManageCall: String
    val permAddAdmins: String
    val bannedUsersTitle: String
    val banUserAction: String
    val restrictUserTitle: String
    val unbanUserButton: String
    val noBannedUsersLabel: String
    val defaultPermissionsTitle: String
    val permSendMessages: String
    val permSendMedia: String
    val permSendStickersGifs: String
    val permEmbedLinks: String
    val permSendPolls: String
    val permAddMembers: String
    val slowModeTitle: String
    val slowModeOff: String
    val adminLogTitle: String
    val noAdminLogEvents: String
    val saveChangesButton: String
    val changesSavedFeedback: String
    // Pinned Messages & Polls
    val pinnedMessageLabel: String
    val pinnedMessagesTitle: String
    val pinnedCountFormat: String
    val attachPoll: String
    val createPollTitle: String
    val pollQuestionLabel: String
    val pollOptionsLabel: String
    val addOptionButton: String
    val pollOptionHint: String
    val pollAnonymousToggle: String
    val pollMultipleToggle: String
    val pollQuizToggle: String
    val pollExplanationLabel: String
    val pollSelectCorrectHint: String
    val pollSendButton: String
    val pollVotesFormat: String
    val pollNoVotesYet: String
    val pollQuizLabel: String
    val pollAnonymousLabel: String
    val pollClosedLabel: String
    val pollRetractVote: String
    // Channel / Admin / Poll Errors
    val errChatAdminRequired: String
    val errUsernameOccupied: String
    val errUsernameInvalid: String
    val errChannelsPublicTooMuch: String
    val errUserAdminInvalid: String
    val errInviteInvalid: String
    val errInviteExpired: String
    val errAlreadyParticipant: String
    val errChatWriteForbidden: String
    // Settings & Profile
    val settingsTitle: String
    val myProfileTitle: String
    val notificationsTitle: String
    val privacySecurityTitle: String
    val chatSettingsTitle: String
    val dataStorageTitle: String
    val devicesTitle: String
    val aboutTitle: String
    val uiPreviewNotice: String
    val firstNameLabel: String
    val lastNameLabel: String
    val bioLabel: String
    val bioHint: String
    val usernameLabel: String
    val usernameChecking: String
    val usernameAvailable: String
    val phoneLabel: String
    val tapToCopyHint: String
    val changePhotoAction: String
    val cropPhotoTitle: String
    val applyCropButton: String
    val profilePhotoHistoryTitle: String
    val deletePhotoButton: String
    val profileSavedFeedback: String
    val errFirstNameInvalid: String
    val errAboutTooLong: String
    // Chat Settings & Themes
    val themeSectionTitle: String
    val themeLight: String
    val themeDark: String
    val themeAuto: String
    val accentColorTitle: String
    val chatWallpaperTitle: String
    val wallpaperDefault: String
    val wallpaperSolids: String
    val wallpaperGradients: String
    val wallpaperPatterns: String
    val wallpaperUploadCustom: String
    val wallpaperBlurToggle: String
    val wallpaperPreviewTitle: String
    val applyWallpaperButton: String
    val messageTextSizeTitle: String
    val bubbleRadiusTitle: String
    val sendWithEnterToggle: String
    val animationsToggle: String
    val emojiSuggestionsToggle: String
    val largeEmojiToggle: String
    val previewIncomingSample: String
    val previewOutgoingSample: String
    // Language, Storage, Devices, Logout, About
    val languageSubtitle: String
    val storageUsageTitle: String
    val clearCacheButton: String
    val clearCacheConfirmBody: String
    val cacheClearedFeedback: String
    val wifiAutoDownloadTitle: String
    val mobileAutoDownloadTitle: String
    val maxFileSizeFormat: String
    val photosLabel: String
    val videosLabel: String
    val filesLabel: String
    val voiceLabel: String
    val otherCacheLabel: String
    val currentSessionBadge: String
    val otherSessionsTitle: String
    val noOtherSessions: String
    val terminateSessionButton: String
    val terminateAllOtherButton: String
    val terminateAllConfirmBody: String
    val sessionTerminatedFeedback: String
    val lastActivePrefix: String
    val logoutConfirmTitle: String
    val logoutConfirmBody: String
    val versionLabel: String
    val mtprotoLayerLabel: String
    // Global Search & In-Chat Search
    val recentSearchesTitle: String
    val clearAllButton: String
    val peopleSuggestionsTitle: String
    val chatsAndContactsSection: String
    val globalResultsSection: String
    val messagesSection: String
    val filterAll: String
    val filterChats: String
    val filterMedia: String
    val filterLinks: String
    val filterFiles: String
    val filterMusic: String
    val filterVoice: String
    val noGlobalResultsHint: String
    val searchInChatDesc: String
    val searchInChatHint: String
    val searchResultCounterFormat: String
    val searchNoResultsInChat: String
    val filterBySenderLabel: String
    val allSendersLabel: String
    val errSearchQueryEmpty: String
    // Notifications & Mute Durations
    val notifPermissionTitle: String
    val notifPermissionBody: String
    val enableNotificationsButton: String
    val notNowButton: String
    val notifPermissionDeniedMsg: String
    val notifPermissionGrantedBadge: String
    val notifPrivateChats: String
    val notifGroups: String
    val notifChannels: String
    val notifMessagePreview: String
    val notifSound: String
    val notifPreviewFallback: String
    val notifMute1Hour: String
    val notifMute8Hours: String
    val notifMute2Days: String
    val notifMuteForever: String
    val notifUnmute: String
    // Stickers, GIFs & Emoji Management
    val stickersManageTitle: String
    val trendingStickersTab: String
    val installedStickersTab: String
    val searchStickersHint: String
    val addStickersButton: String
    val removeStickersButton: String
    val archiveStickersButton: String
    val unarchiveStickersButton: String
    val reorderUpDesc: String
    val reorderDownDesc: String
    val stickerSetAddedFeedback: String
    val stickerSetRemovedFeedback: String
    val stickerSetArchivedFeedback: String
    val recentStickersTitle: String
    val faveStickersTitle: String
    val faveStickerAction: String
    val unfaveStickerAction: String
    val gifsTabLabel: String
    val savedGifsTitle: String
    val searchGifsHint: String
    val saveGifAction: String
    val removeGifAction: String
    val gifSavedFeedback: String
    val noGifsFoundLabel: String
    val searchEmojiHint: String
    val recentEmojisTitle: String
    val errStickerSetInvalid: String
}

object Translations {
    fun get(language: AppLanguage): AFgramStrings = when (language) {
        AppLanguage.ENGLISH -> EnglishStrings
        AppLanguage.DARI -> DariStrings
        AppLanguage.PASHTO -> PashtoStrings
    }

    private object EnglishStrings : AFgramStrings {
        override val appName = "AFgram"
        override val unofficialNotice = "AFgram is an unofficial Telegram client."
        override val signInTitle = "Sign in to AFgram"
        override val signInSubtitle = "Please confirm your country code and enter your Telegram phone number."
        override val countryLabel = "Country"
        override val searchCountryPlaceholder = "Search country or dial code..."
        override val phoneNumberLabel = "Phone number"
        override val phoneNumberPlaceholder = "70 123 4567"
        override val nextButton = "Next"
        override val logInWithQrButton = "Log in with QR code"
        override val logInWithPhoneButton = "Log in by phone number"
        override val connectingToTelegram = "Connecting to Telegram MTProto..."
        override val migratingDc = "Switching to your Telegram data center..."
        override val verifyCodeTitle = "Enter verification code"
        override val codeSentViaApp = "We sent a 5-digit code to your Telegram app on another device."
        override val codeSentViaSms = "We sent an SMS with an activation code to your phone."
        override val codeSentViaCall = "Telegram is calling your phone to deliver the verification code."
        override val codeSentGeneric = "Enter the 5-digit verification code sent by Telegram."
        override val editPhoneNumber = "Edit phone"
        override val resendCodeIn = "Resend code in %ds"
        override val resendCodeButton = "Resend code"
        override val verifyButton = "Verify"
        override val twoFaTitle = "Two-Step Verification"
        override val twoFaSubtitle = "Your Telegram account is protected with an additional cloud password."
        override val passwordLabel = "Cloud password"
        override val passwordHintPrefix = "Hint: "
        override val signInButton = "Sign in"
        override val backButton = "Back"
        override val qrTitle = "Log in with QR code"
        override val qrSubtitle = "Scan this code from your official Telegram app to sign in instantly."
        override val qrStep1 = "Open Telegram on your phone"
        override val qrStep2 = "Go to Settings → Devices → Link Desktop Device"
        override val qrStep3 = "Point your camera at this QR code to confirm login"
        override val qrRefreshing = "Generating secure login token..."
        override val qrExpiresIn = "Refreshes in %ds"
        override val qrRefreshButton = "Refresh QR code"
        override val qrWaitingApproval = "Waiting for confirmation from Telegram..."
        override val errPhoneInvalid = "Invalid phone number. Please check the country code and digits."
        override val errCodeInvalid = "Invalid verification code. Please double-check and try again."
        override val errCodeExpired = "This verification code has expired. Tap Resend to request a new one."
        override val errPasswordInvalid = "Incorrect two-step verification password. Please try again."
        override val errFloodWait = "Too many attempts. Please wait %s before trying again."
        override val errSignUpRequired = "No Telegram account is registered with this number yet. Please sign up in the official Telegram app first."
        override val errNetwork = "Could not reach Telegram servers. Check your internet connection and retry."
        override val errMissingApiTitle = "Telegram API Credentials Required"
        override val errMissingApiBody = "Add TELEGRAM_API_ID and TELEGRAM_API_HASH (from my.telegram.org) in the AI Studio Secrets panel, then rebuild to connect to Telegram servers."
        override val errGenericPrefix = "Telegram error: "
        override val lightTheme = "Light"
        override val darkTheme = "Dark"
        override val languageLabel = "Language"
        override val sessionActiveBadge = "Connected to Telegram"
        override val foundationChatsTitle = "Chats"
        override val foundationSearchHint = "Search"
        override val foundationWelcomeTitle = "Signed in with Telegram"
        override val foundationWelcomeSubtitle = "Your real Telegram MTProto session is encrypted and persisted on this device."
        override val foundationConnectedDc = "Data Center DC%d • MTProto 2.0"
        override val foundationSessionSaved = "Session saved securely"
        override val foundationChatPlaceholderTitle = "Chat Workspace Ready"
        override val foundationChatPlaceholderBody = "Select any conversation from the sidebar to read and send real Telegram messages."
        override val logOutButton = "Log out"
        override val loggingOut = "Signing out..."
        override val restoringSession = "Restoring your Telegram session..."
        override val stepPhone = "Phone"
        override val stepCode = "Code"
        override val stepTwoFa = "2FA"
        // Messenger
        override val searchChatsPlaceholder = "Search"
        override val folderAll = "All"
        override val folderPersonal = "Personal"
        override val folderGroups = "Groups"
        override val folderChannels = "Channels"
        override val connectingBanner = "Connecting..."
        override val reconnectingBanner = "Reconnecting..."
        override val noChatsInFolder = "No chats in this folder yet"
        override val noSearchMatches = "No chats match your search"
        override val retryButton = "Retry"
        override val savedMessagesTitle = "Saved Messages"
        override val actionPin = "Pin"
        override val actionUnpin = "Unpin"
        override val actionMute = "Mute"
        override val actionUnmute = "Unmute"
        override val actionArchive = "Archive"
        override val actionMarkAsRead = "Mark as read"
        override val actionDeleteChat = "Delete chat"
        override val deleteChatConfirmTitle = "Delete chat?"
        override val deleteChatConfirmBody = "This will clear the chat history for %s on Telegram."
        override val statusOnline = "online"
        override val statusLastSeenRecently = "last seen recently"
        override val statusLastSeenWeek = "last seen within a week"
        override val statusLastSeenMonth = "last seen within a month"
        override val statusLastSeenPrefix = "last seen "
        override val statusTyping = "typing..."
        override val statusMembersCount = "%d members"
        override val statusSubscribersCount = "%d subscribers"
        override val selectChatEmptyTitle = "Select a chat to start messaging"
        override val selectChatEmptySubtitle = "Connected directly to Telegram MTProto servers"
        override val noMessagesYet = "No messages here yet. Say hello!"
        override val messageInputPlaceholder = "Message"
        override val editedLabel = "edited"
        override val forwardedFromPrefix = "Forwarded from "
        override val replyingToPrefix = "Replying to "
        override val editingMessageLabel = "Editing message"
        override val todayLabel = "Today"
        override val yesterdayLabel = "Yesterday"
        override val scrollToBottomDesc = "Scroll to bottom"
        override val sendButtonDesc = "Send message"
        override val emojiButtonDesc = "Open emoji picker"
        override val menuButtonDesc = "Open menu"
        override val closeButtonDesc = "Close"
        override val actionReply = "Reply"
        override val actionCopy = "Copy"
        override val actionEdit = "Edit"
        override val actionDelete = "Delete"
        override val actionForward = "Forward"
        override val actionPinMessage = "Pin"
        override val actionUnpinMessage = "Unpin"
        override val actionReact = "React"
        override val deleteMessageTitle = "Delete message"
        override val deleteForMe = "Delete for me"
        override val deleteForEveryone = "Delete for everyone"
        override val cancelButton = "Cancel"
        override val forwardToTitle = "Forward to..."
        override val copiedToClipboard = "Copied to clipboard"
        override val messageDeletedFeedback = "Message deleted"
        override val messageForwardedFeedback = "Message forwarded"
        override val messagePinnedFeedback = "Pinned status updated"
        override val chatArchivedFeedback = "Chat archived"
        override val chatDeletedFeedback = "Chat deleted"
        override val mediaPhoto = "Photo"
        override val mediaVideo = "Video"
        override val mediaVoice = "Voice message"
        override val mediaFile = "File"
        override val mediaSticker = "Sticker"
        override val mediaPoll = "Poll"
        override val mediaLocation = "Location"
        override val mediaContact = "Contact"
        override val mediaComingSoonHint = "Media preview in next update"
        override val attachButtonDesc = "Attach media or file"
        override val attachMenuTitle = "Attach"
        override val attachPhotoOrVideo = "Photo or Video"
        override val attachFile = "File"
        override val previewModalTitle = "Send Media"
        override val previewAddCaptionHint = "Add a caption..."
        override val previewSendAsFile = "Send as file (uncompressed)"
        override val previewRemoveItemDesc = "Remove item"
        override val previewSendItemsButton = "Send (%d)"
        override val uploadingProgressLabel = "Uploading %d%%"
        override val uploadCanceledFeedback = "Upload canceled"
        override val downloadFileButton = "Download"
        override val openFileButton = "Open"
        override val downloadingLabel = "Downloading %d%%"
        override val downloadCanceledFeedback = "Download canceled"
        override val downloadFailedFeedback = "Download failed. Please try again."
        override val saveToGalleryButton = "Save"
        override val savedToGalleryFeedback = "Saved to gallery"
        override val saveFailedFeedback = "Could not save photo"
        override val resetZoomHint = "Pinch or double-tap to zoom"
        override val errFileTooBig = "File is too large (2 GB limit, 4 GB for Telegram Premium)."
        override val errMediaEmpty = "Selected file is empty or cannot be read."
        override val errFilePartsInvalid = "Upload failed due to an interrupted transfer. Please retry."
        override val uploadFailedLabel = "Upload failed"
        override val tapToPlayVideo = "Tap to play"
        override val fullscreenDesc = "Fullscreen"
        override val exitFullscreenDesc = "Exit fullscreen"
        override val muteButtonDesc = "Mute"
        override val unmuteButtonDesc = "Unmute"
        override val playbackSpeedDesc = "Playback speed"
        override val mediaCounterFormat = "%d / %d"
        override val albumSummaryPrefix = "Album"
        override val mediaGif = "GIF"
        override val mediaVideoNote = "Video message"
        override val savedVideoToGalleryFeedback = "Video saved to gallery"
        override val saveVideoFailedFeedback = "Could not save video"
        override val micButtonDesc = "Hold to record voice"
        override val micPermissionDenied = "Microphone permission is needed to record voice messages."
        override val voiceSlideToCancel = "Slide left to cancel"
        override val voiceSlideUpToLock = "Slide up to lock"
        override val voiceRecordingTooShort = "Hold longer to record a voice message"
        override val voiceLockedLabel = "Recording locked"
        override val voiceSendButtonDesc = "Send voice message"
        override val playVoiceDesc = "Play voice message"
        override val pauseVoiceDesc = "Pause voice message"
        override val mediaAudio = "Audio"
        override val emojiTabLabel = "Emoji"
        override val stickersTabLabel = "Stickers"
        override val loadingStickersLabel = "Loading stickers..."
        override val noStickersFoundLabel = "No sticker sets found on your account yet"
        override val sendStickerFailed = "Could not send sticker"
        override val openLinkDesc = "Open link"
        override val openInMapsButton = "Open in Maps"
        override val callContactButton = "Call"
        override val drawerAccountTitle = "Account"
        override val drawerAppearance = "Appearance"
        override val drawerSavedMessages = "Saved Messages"
        override val refreshChatsAction = "Refresh chats"
        override val newChannelAction = "New Channel"
        override val joinChannelAction = "Join Channel"
        override val newChannelTitle = "New Channel"
        override val channelSetupStep2Title = "Channel Type"
        override val channelNameLabel = "Channel name"
        override val channelDescriptionLabel = "Description (optional)"
        override val channelAddPhotoLabel = "Set photo"
        override val channelTypePublic = "Public Channel"
        override val channelTypePublicDesc = "Anyone can find the channel in search and join"
        override val channelTypePrivate = "Private Channel"
        override val channelTypePrivateDesc = "Only people with the invite link can join"
        override val channelUsernameLabel = "Public link (t.me/...)"
        override val channelUsernameChecking = "Checking availability..."
        override val channelUsernameAvailable = "@%s is available"
        override val channelInviteLinkLabel = "Invite link"
        override val copyInviteLinkButton = "Copy link"
        override val linkCopiedFeedback = "Link copied to clipboard"
        override val createChannelButton = "Create Channel"
        override val creatingChannelLabel = "Creating channel..."
        override val joinChannelTitle = "Join Channel or Group"
        override val joinChannelHint = "@username or t.me/..."
        override val joinChannelButton = "Join"
        override val leaveChannelButton = "Leave Channel"
        override val leaveChannelConfirmBody = "Are you sure you want to leave %s?"
        override val subscribeButton = "Subscribe"
        override val channelInfoTitle = "Channel Info"
        override val groupInfoTitle = "Group Info"
        override val descriptionSectionLabel = "Description"
        override val subscribersTabLabel = "Subscribers"
        override val membersTabLabel = "Members"
        override val sharedMediaTabLabel = "Media"
        override val sharedFilesTabLabel = "Files"
        override val sharedAudioTabLabel = "Audio"
        override val sharedLinksTabLabel = "Links"
        override val noSharedItemsLabel = "Nothing shared here yet"
        override val commentsButtonLabel = "Leave a comment"
        override val commentsCountFormat = "%d comments"
        override val commentsTitle = "Comments"
        override val noCommentsYet = "No comments yet. Start the discussion!"
        override val writeCommentHint = "Write a comment..."
        override val sharePostButton = "Share"
        override val administratorsTitle = "Administrators"
        override val addAdminButton = "Add Admin"
        override val editAdminRightsTitle = "Admin Permissions"
        override val ownerBadgeLabel = "Owner"
        override val adminBadgeLabel = "Admin"
        override val removeAdminButton = "Dismiss admin"
        override val adminRankLabel = "Custom title (optional)"
        override val permChangeInfo = "Change channel/group info"
        override val permPostMessages = "Post messages"
        override val permEditMessages = "Edit messages"
        override val permDeleteMessages = "Delete messages"
        override val permBanUsers = "Ban users"
        override val permInviteUsers = "Invite users via link"
        override val permPinMessages = "Pin messages"
        override val permManageCall = "Manage live streams & voice chats"
        override val permAddAdmins = "Add new admins"
        override val bannedUsersTitle = "Removed & Restricted Users"
        override val banUserAction = "Restrict / Ban"
        override val restrictUserTitle = "User Restrictions"
        override val unbanUserButton = "Unban / Restore"
        override val noBannedUsersLabel = "No banned or restricted users"
        override val defaultPermissionsTitle = "Permissions"
        override val permSendMessages = "Send messages"
        override val permSendMedia = "Send media"
        override val permSendStickersGifs = "Send stickers & GIFs"
        override val permEmbedLinks = "Embed links"
        override val permSendPolls = "Send polls"
        override val permAddMembers = "Add members"
        override val slowModeTitle = "Slow Mode"
        override val slowModeOff = "Off"
        override val adminLogTitle = "Recent Actions"
        override val noAdminLogEvents = "No recent admin actions in the last 48 hours"
        override val saveChangesButton = "Save"
        override val changesSavedFeedback = "Changes saved"
        override val pinnedMessageLabel = "Pinned message"
        override val pinnedMessagesTitle = "Pinned Messages"
        override val pinnedCountFormat = "%d pinned messages"
        override val attachPoll = "Poll"
        override val createPollTitle = "New Poll"
        override val pollQuestionLabel = "Ask a question"
        override val pollOptionsLabel = "Answer options"
        override val addOptionButton = "Add an option"
        override val pollOptionHint = "Option %d"
        override val pollAnonymousToggle = "Anonymous voting"
        override val pollMultipleToggle = "Multiple answers"
        override val pollQuizToggle = "Quiz mode"
        override val pollExplanationLabel = "Explanation (optional)"
        override val pollSelectCorrectHint = "Tap the circle next to the correct answer"
        override val pollSendButton = "Create Poll"
        override val pollVotesFormat = "%d votes"
        override val pollNoVotesYet = "No votes yet"
        override val pollQuizLabel = "Quiz"
        override val pollAnonymousLabel = "Anonymous Poll"
        override val pollClosedLabel = "Final results"
        override val pollRetractVote = "Retract vote"
        override val errChatAdminRequired = "Admin permission is required for this action."
        override val errUsernameOccupied = "This username is already taken."
        override val errUsernameInvalid = "Invalid username. Use 5–32 letters, digits, or underscores."
        override val errChannelsPublicTooMuch = "You have reached the limit of public channels/groups."
        override val errUserAdminInvalid = "Cannot modify this user's admin permissions."
        override val errInviteInvalid = "This invite link is invalid or does not exist."
        override val errInviteExpired = "This invite link has expired or reached its usage limit."
        override val errAlreadyParticipant = "You are already a member of this chat."
        override val errChatWriteForbidden = "You don't have permission to send messages here."
        override val settingsTitle = "Settings"
        override val myProfileTitle = "My Profile"
        override val notificationsTitle = "Notifications"
        override val privacySecurityTitle = "Privacy and Security"
        override val chatSettingsTitle = "Chat Settings"
        override val dataStorageTitle = "Data and Storage"
        override val devicesTitle = "Devices"
        override val aboutTitle = "About"
        override val uiPreviewNotice = "Preview only — backend controls will arrive in a future update."
        override val firstNameLabel = "First Name"
        override val lastNameLabel = "Last Name (optional)"
        override val bioLabel = "Bio"
        override val bioHint = "Add a few words about yourself"
        override val usernameLabel = "Username"
        override val usernameChecking = "Checking availability..."
        override val usernameAvailable = "@%s is available"
        override val phoneLabel = "Phone Number"
        override val tapToCopyHint = "Tap to copy"
        override val changePhotoAction = "Change Photo"
        override val cropPhotoTitle = "Crop Profile Photo"
        override val applyCropButton = "Use Photo"
        override val profilePhotoHistoryTitle = "Profile Photo History"
        override val deletePhotoButton = "Delete Photo"
        override val profileSavedFeedback = "Profile updated"
        override val errFirstNameInvalid = "First name is invalid or cannot be empty."
        override val errAboutTooLong = "Bio exceeds the 70-character limit."
        override val themeSectionTitle = "Theme"
        override val themeLight = "Light"
        override val themeDark = "Dark"
        override val themeAuto = "Auto"
        override val accentColorTitle = "Accent Color"
        override val chatWallpaperTitle = "Chat Wallpaper"
        override val wallpaperDefault = "Default"
        override val wallpaperSolids = "Solids"
        override val wallpaperGradients = "Gradients"
        override val wallpaperPatterns = "Patterns"
        override val wallpaperUploadCustom = "Choose Photo"
        override val wallpaperBlurToggle = "Blur wallpaper"
        override val wallpaperPreviewTitle = "Wallpaper Preview"
        override val applyWallpaperButton = "Set Wallpaper"
        override val messageTextSizeTitle = "Message Text Size"
        override val bubbleRadiusTitle = "Bubble Corner Radius"
        override val sendWithEnterToggle = "Send with Enter"
        override val animationsToggle = "Animations"
        override val emojiSuggestionsToggle = "Show emoji suggestions"
        override val largeEmojiToggle = "Large emoji"
        override val previewIncomingSample = "Hey! How does this look with your theme?"
        override val previewOutgoingSample = "Super clean — love the colors!"
        override val languageSubtitle = "Instant switch with full RTL layout support"
        override val storageUsageTitle = "Disk Media Cache"
        override val clearCacheButton = "Clear Cache"
        override val clearCacheConfirmBody = "Remove all cached photos, videos, files, and voice messages from device storage?"
        override val cacheClearedFeedback = "Cache cleared"
        override val wifiAutoDownloadTitle = "Auto-download on Wi-Fi"
        override val mobileAutoDownloadTitle = "Auto-download on Mobile Data"
        override val maxFileSizeFormat = "Max file size: %d MB"
        override val photosLabel = "Photos"
        override val videosLabel = "Videos"
        override val filesLabel = "Files"
        override val voiceLabel = "Voice"
        override val otherCacheLabel = "Other"
        override val currentSessionBadge = "This Device"
        override val otherSessionsTitle = "Active Sessions"
        override val noOtherSessions = "No other active sessions"
        override val terminateSessionButton = "Terminate"
        override val terminateAllOtherButton = "Terminate All Other Sessions"
        override val terminateAllConfirmBody = "Log out all other devices connected to your Telegram account?"
        override val sessionTerminatedFeedback = "Session terminated"
        override val lastActivePrefix = "Active:"
        override val logoutConfirmTitle = "Log out of AFgram?"
        override val logoutConfirmBody = "This will sign out of Telegram and clear your local session and media cache."
        override val versionLabel = "Version %s"
        override val mtprotoLayerLabel = "Telegram MTProto Layer 181"
        override val recentSearchesTitle = "Recent"
        override val clearAllButton = "Clear All"
        override val peopleSuggestionsTitle = "People"
        override val chatsAndContactsSection = "Chats & Contacts"
        override val globalResultsSection = "Global Search"
        override val messagesSection = "Messages"
        override val filterAll = "All"
        override val filterChats = "Chats"
        override val filterMedia = "Media"
        override val filterLinks = "Links"
        override val filterFiles = "Files"
        override val filterMusic = "Music"
        override val filterVoice = "Voice"
        override val noGlobalResultsHint = "No results found"
        override val searchInChatDesc = "Search in chat"
        override val searchInChatHint = "Search messages..."
        override val searchResultCounterFormat = "%d of %d"
        override val searchNoResultsInChat = "No matches"
        override val filterBySenderLabel = "From sender"
        override val allSendersLabel = "All senders"
        override val errSearchQueryEmpty = "Please enter something to search for."
        override val notifPermissionTitle = "Turn on Notifications"
        override val notifPermissionBody = "Get instant alerts for new messages and replies, while respecting muted chats."
        override val enableNotificationsButton = "Allow Notifications"
        override val notNowButton = "Not Now"
        override val notifPermissionDeniedMsg = "Notification permission was denied. Enable notifications in Android Settings."
        override val notifPermissionGrantedBadge = "System notifications enabled"
        override val notifPrivateChats = "Private chats"
        override val notifGroups = "Groups"
        override val notifChannels = "Channels"
        override val notifMessagePreview = "Message preview"
        override val notifSound = "Notification sound"
        override val notifPreviewFallback = "New message"
        override val notifMute1Hour = "Mute for 1 hour"
        override val notifMute8Hours = "Mute for 8 hours"
        override val notifMute2Days = "Mute for 2 days"
        override val notifMuteForever = "Mute forever"
        override val notifUnmute = "Unmute notifications"
        override val stickersManageTitle = "Stickers & Emoji"
        override val trendingStickersTab = "Trending"
        override val installedStickersTab = "Installed"
        override val searchStickersHint = "Search sticker sets..."
        override val addStickersButton = "Add Stickers"
        override val removeStickersButton = "Remove"
        override val archiveStickersButton = "Archive"
        override val unarchiveStickersButton = "Unarchive"
        override val reorderUpDesc = "Move up"
        override val reorderDownDesc = "Move down"
        override val stickerSetAddedFeedback = "Sticker set added"
        override val stickerSetRemovedFeedback = "Sticker set removed"
        override val stickerSetArchivedFeedback = "Sticker set archived"
        override val recentStickersTitle = "Recent"
        override val faveStickersTitle = "Favorites"
        override val faveStickerAction = "Add to Favorites"
        override val unfaveStickerAction = "Remove from Favorites"
        override val gifsTabLabel = "GIFs"
        override val savedGifsTitle = "Saved GIFs"
        override val searchGifsHint = "Search GIFs via @gif..."
        override val saveGifAction = "Save GIF"
        override val removeGifAction = "Remove GIF"
        override val gifSavedFeedback = "GIF saved"
        override val noGifsFoundLabel = "No GIFs found"
        override val searchEmojiHint = "Search emoji..."
        override val recentEmojisTitle = "Frequently Used"
        override val errStickerSetInvalid = "This sticker set is invalid or no longer available."
    }

    private object DariStrings : AFgramStrings {
        override val appName = "AFgram"
        override val unofficialNotice = "AFgram یک کلاینت غیررسمی تلگرام است."
        override val signInTitle = "ورود به AFgram"
        override val signInSubtitle = "لطفاً کد کشور خود را تأیید کرده و شماره تلگرام خود را وارد نمایید."
        override val countryLabel = "کشور"
        override val searchCountryPlaceholder = "جستجوی کشور یا کد کشور..."
        override val phoneNumberLabel = "شماره تلفن"
        override val phoneNumberPlaceholder = "70 123 4567"
        override val nextButton = "ادامه"
        override val logInWithQrButton = "ورود با کد QR"
        override val logInWithPhoneButton = "ورود با شماره تلفن"
        override val connectingToTelegram = "در حال اتصال به سرورهای تلگرام..."
        override val migratingDc = "در حال انتقال به دیتاسنتر تلگرام شما..."
        override val verifyCodeTitle = "کد تأیید را وارد کنید"
        override val codeSentViaApp = "کد ۵ رقمی به برنامه تلگرام شما در دستگاه دیگر ارسال شد."
        override val codeSentViaSms = "پیامک حاوی کد فعال‌سازی به شماره شما ارسال شد."
        override val codeSentViaCall = "تلگرام برای اعلام کد تأیید با شماره شما تماس می‌گیرد."
        override val codeSentGeneric = "کد تأیید ۵ رقمی ارسال‌شده از سوی تلگرام را وارد نمایید."
        override val editPhoneNumber = "ویرایش شماره"
        override val resendCodeIn = "ارسال مجدد کد تا %d ثانیه دیگر"
        override val resendCodeButton = "ارسال مجدد کد"
        override val verifyButton = "تأیید"
        override val twoFaTitle = "تأیید دو مرحله‌ای"
        override val twoFaSubtitle = "حساب تلگرام شما با رمز عبور ابری محافظت شده است."
        override val passwordLabel = "رمز عبور ابری"
        override val passwordHintPrefix = "راهنمایی: "
        override val signInButton = "ورود"
        override val backButton = "بازگشت"
        override val qrTitle = "ورود با کد QR"
        override val qrSubtitle = "برای ورود فوری، این کد را با برنامه رسمی تلگرام خود اسکن کنید."
        override val qrStep1 = "تلگرام را در تلفن خود باز کنید"
        override val qrStep2 = "به تنظیمات ← دستگاه‌ها ← اتصال دستگاه جدید بروید"
        override val qrStep3 = "کمره تلفن را به سمت این کد QR بگیرید تا ورود تأیید شود"
        override val qrRefreshing = "در حال ساختن توکن امن ورود..."
        override val qrExpiresIn = "تازه‌سازی تا %d ثانیه دیگر"
        override val qrRefreshButton = "تازه‌سازی کد QR"
        override val qrWaitingApproval = "در انتظار تأیید از طرف تلگرام..."
        override val errPhoneInvalid = "شماره تلفن نامعتبر است. لطفاً کد کشور و ارقام را بررسی کنید."
        override val errCodeInvalid = "کد تأیید نادرست است. لطفاً دوباره بررسی و تلاش کنید."
        override val errCodeExpired = "این کد تأیید منقضی شده است. برای دریافت کد جدید، ارسال مجدد را بزنید."
        override val errPasswordInvalid = "رمز عبور تأیید دو مرحله‌ای نادرست است. لطفاً دوباره تلاش کنید."
        override val errFloodWait = "تلاش‌های بیش از حد انجام شده است. لطفاً %s صبر کنید."
        override val errSignUpRequired = "هنوز حساب تلگرامی با این شماره ثبت نشده است. لطفاً ابتدا در برنامه رسمی تلگرام ثبت‌نام کنید."
        override val errNetwork = "اتصال به سرورهای تلگرام برقرار نشد. اینترنت خود را بررسی کرده و دوباره تلاش کنید."
        override val errMissingApiTitle = "نیاز به کلیدهای API تلگرام"
        override val errMissingApiBody = "مقادیر TELEGRAM_API_ID و TELEGRAM_API_HASH (از my.telegram.org) را در بخش Secrets استودیو اضافه کرده و دوباره اجرا کنید."
        override val errGenericPrefix = "خطای تلگرام: "
        override val lightTheme = "روشن"
        override val darkTheme = "تاریک"
        override val languageLabel = "زبان"
        override val sessionActiveBadge = "متصل به تلگرام"
        override val foundationChatsTitle = "گفتگوها"
        override val foundationSearchHint = "جستجو"
        override val foundationWelcomeTitle = "با حساب تلگرام وارد شدید"
        override val foundationWelcomeSubtitle = "نشست واقعی MTProto تلگرام شما به صورت رمزنگاری‌شده در این دستگاه ذخیره شده است."
        override val foundationConnectedDc = "دیتاسنتر DC%d • MTProto 2.0"
        override val foundationSessionSaved = "نشست با امنیت ذخیره شد"
        override val foundationChatPlaceholderTitle = "فضای گفتگو آماده است"
        override val foundationChatPlaceholderBody = "یک گفتگو را برای شروع پیام‌رسانی انتخاب کنید."
        override val logOutButton = "خروج از حساب"
        override val loggingOut = "در حال خروج..."
        override val restoringSession = "در حال بازیابی نشست تلگرام شما..."
        override val stepPhone = "شماره"
        override val stepCode = "کد"
        override val stepTwoFa = "دو مرحله‌ای"
        // Messenger
        override val searchChatsPlaceholder = "جستجو..."
        override val folderAll = "همه"
        override val folderPersonal = "شخصی"
        override val folderGroups = "گروه‌ها"
        override val folderChannels = "کانال‌ها"
        override val connectingBanner = "در حال اتصال..."
        override val reconnectingBanner = "در حال اتصال مجدد..."
        override val noChatsInFolder = "هیچ گفتگویی در این پوشه وجود ندارد"
        override val noSearchMatches = "گفتگویی با جستجوی شما یافت نشد"
        override val retryButton = "تلاش مجدد"
        override val savedMessagesTitle = "پیام‌های ذخیره‌شده"
        override val actionPin = "سنجاق کردن"
        override val actionUnpin = "برداشتن سنجاق"
        override val actionMute = "بی‌صدا کردن"
        override val actionUnmute = "باصدا کردن"
        override val actionArchive = "بایگانی"
        override val actionMarkAsRead = "علامت‌گذاری به عنوان خوانده‌شده"
        override val actionDeleteChat = "حذف گفتگو"
        override val deleteChatConfirmTitle = "حذف گفتگو؟"
        override val deleteChatConfirmBody = "تاریخچه گفتگو با %s در تلگرام پاک خواهد شد."
        override val statusOnline = "آنلاین"
        override val statusLastSeenRecently = "آخرین بازدید اخیراً"
        override val statusLastSeenWeek = "آخرین بازدید در هفته گذشته"
        override val statusLastSeenMonth = "آخرین بازدید در ماه گذشته"
        override val statusLastSeenPrefix = "آخرین بازدید "
        override val statusTyping = "در حال نوشتن..."
        override val statusMembersCount = "%d عضو"
        override val statusSubscribersCount = "%d مشترک"
        override val selectChatEmptyTitle = "برای شروع پیام‌رسانی یک گفتگو انتخاب کنید"
        override val selectChatEmptySubtitle = "متصل به سرورهای مستقیم MTProto تلگرام"
        override val noMessagesYet = "هنوز پیامی وجود ندارد. اولین پیام را بفرستید!"
        override val messageInputPlaceholder = "پیام"
        override val editedLabel = "ویرایش‌شده"
        override val forwardedFromPrefix = "هدایت‌شده از "
        override val replyingToPrefix = "پاسخ به "
        override val editingMessageLabel = "ویرایش پیام"
        override val todayLabel = "امروز"
        override val yesterdayLabel = "دیروز"
        override val scrollToBottomDesc = "رفتن به پایین"
        override val sendButtonDesc = "ارسال پیام"
        override val emojiButtonDesc = "انتخاب ایموجی"
        override val menuButtonDesc = "باز کردن منو"
        override val closeButtonDesc = "بستن"
        override val actionReply = "پاسخ"
        override val actionCopy = "کاپی"
        override val actionEdit = "ویرایش"
        override val actionDelete = "حذف"
        override val actionForward = "هدایت"
        override val actionPinMessage = "سنجاق"
        override val actionUnpinMessage = "برداشتن سنجاق"
        override val actionReact = "واکنش"
        override val deleteMessageTitle = "حذف پیام"
        override val deleteForMe = "حذف برای من"
        override val deleteForEveryone = "حذف برای همه"
        override val cancelButton = "لغو"
        override val forwardToTitle = "هدایت به..."
        override val copiedToClipboard = "در حافظه کاپی شد"
        override val messageDeletedFeedback = "پیام حذف شد"
        override val messageForwardedFeedback = "پیام هدایت شد"
        override val messagePinnedFeedback = "وضعیت سنجاق به‌روزرسانی شد"
        override val chatArchivedFeedback = "گفتگو بایگانی شد"
        override val chatDeletedFeedback = "گفتگو حذف شد"
        override val mediaPhoto = "عکس"
        override val mediaVideo = "ویدیو"
        override val mediaVoice = "پیام صوتی"
        override val mediaFile = "فایل"
        override val mediaSticker = "استیکر"
        override val mediaPoll = "نظرسنجی"
        override val mediaLocation = "موقعیت مکانی"
        override val mediaContact = "مخاطب"
        override val mediaComingSoonHint = "پیش‌نمایش رسانه در به‌روزرسانی بعدی"
        override val attachButtonDesc = "پیوست رسانه یا فایل"
        override val attachMenuTitle = "پیوست"
        override val attachPhotoOrVideo = "عکس یا ویدیو"
        override val attachFile = "فایل"
        override val previewModalTitle = "ارسال رسانه"
        override val previewAddCaptionHint = "نوشتن توضیح..."
        override val previewSendAsFile = "ارسال به عنوان فایل (بدون فشرده‌سازی)"
        override val previewRemoveItemDesc = "حذف مورد"
        override val previewSendItemsButton = "ارسال (%d)"
        override val uploadingProgressLabel = "در حال بارگذاری %d٪"
        override val uploadCanceledFeedback = "بارگذاری لغو شد"
        override val downloadFileButton = "دانلود"
        override val openFileButton = "باز کردن"
        override val downloadingLabel = "در حال دانلود %d٪"
        override val downloadCanceledFeedback = "دانلود لغو شد"
        override val downloadFailedFeedback = "دانلود ناموفق بود. لطفاً دوباره تلاش کنید."
        override val saveToGalleryButton = "ذخیره"
        override val savedToGalleryFeedback = "در گالری ذخیره شد"
        override val saveFailedFeedback = "ذخیره عکس ناموفق بود"
        override val resetZoomHint = "برای بزرگنمایی دو بار لمس کنید یا زوم نمایید"
        override val errFileTooBig = "حجم فایل بیش از حد مجاز است (محدودیت ۲ گیگابایت، یا ۴ گیگابایت برای پرمیوم)."
        override val errMediaEmpty = "فایل انتخاب‌شده خالی یا غیرقابل خواندن است."
        override val errFilePartsInvalid = "بارگذاری به دلیل قطع اتصال متوقف شد. لطفاً دوباره تلاش کنید."
        override val uploadFailedLabel = "بارگذاری ناموفق بود"
        override val tapToPlayVideo = "برای پخش لمس کنید"
        override val fullscreenDesc = "تمام‌صفحه"
        override val exitFullscreenDesc = "خروج از تمام‌صفحه"
        override val muteButtonDesc = "بی‌صدا کردن"
        override val unmuteButtonDesc = "باصدا کردن"
        override val playbackSpeedDesc = "سرعت پخش"
        override val mediaCounterFormat = "%d / %d"
        override val albumSummaryPrefix = "آلبوم"
        override val mediaGif = "گیف"
        override val mediaVideoNote = "پیام ویدیویی"
        override val savedVideoToGalleryFeedback = "ویدیو در گالری ذخیره شد"
        override val saveVideoFailedFeedback = "ذخیره ویدیو ناموفق بود"
        override val micButtonDesc = "برای ضبط پیام صوتی نگه دارید"
        override val micPermissionDenied = "برای ضبط پیام صوتی اجازه دسترسی به مایکروفون لازم است."
        override val voiceSlideToCancel = "برای لغو به چپ بکشید"
        override val voiceSlideUpToLock = "برای قفل به بالا بکشید"
        override val voiceRecordingTooShort = "برای ضبط پیام صوتی کمی بیشتر نگه دارید"
        override val voiceLockedLabel = "ضبط قفل شد"
        override val voiceSendButtonDesc = "ارسال پیام صوتی"
        override val playVoiceDesc = "پخش پیام صوتی"
        override val pauseVoiceDesc = "توقف پیام صوتی"
        override val mediaAudio = "فایل صوتی"
        override val emojiTabLabel = "ایموجی"
        override val stickersTabLabel = "استیکرها"
        override val loadingStickersLabel = "در حال بارگذاری استیکرها..."
        override val noStickersFoundLabel = "هنوز بسته استیکری در حساب شما نصب نیست"
        override val sendStickerFailed = "ارسال استیکر ناموفق بود"
        override val openLinkDesc = "باز کردن پیوند"
        override val openInMapsButton = "باز کردن در نقشه"
        override val callContactButton = "تماس"
        override val drawerAccountTitle = "حساب کاربری"
        override val drawerAppearance = "ظاهر برنامه"
        override val drawerSavedMessages = "پیام‌های ذخیره‌شده"
        override val refreshChatsAction = "تازه‌سازی گفتگوها"
        override val newChannelAction = "کانال جدید"
        override val joinChannelAction = "پیوستن به کانال"
        override val newChannelTitle = "ایجاد کانال جدید"
        override val channelSetupStep2Title = "نوع کانال"
        override val channelNameLabel = "نام کانال"
        override val channelDescriptionLabel = "توضیحات (اختیاری)"
        override val channelAddPhotoLabel = "انتخاب تصویر"
        override val channelTypePublic = "کانال عمومی"
        override val channelTypePublicDesc = "همه می‌توانند در جستجو کانال را پیدا کرده و عضو شوند"
        override val channelTypePrivate = "کانال خصوصی"
        override val channelTypePrivateDesc = "فقط افراد دارای لینک دعوت می‌توانند عضو شوند"
        override val channelUsernameLabel = "نام کاربری عمومی (t.me/...)"
        override val channelUsernameChecking = "در حال بررسی دسترس‌پذیری..."
        override val channelUsernameAvailable = "@%s آزاد است"
        override val channelInviteLinkLabel = "لینک دعوت"
        override val copyInviteLinkButton = "کاپی لینک"
        override val linkCopiedFeedback = "لینک در حافظه کاپی شد"
        override val createChannelButton = "ساختن کانال"
        override val creatingChannelLabel = "در حال ساختن کانال..."
        override val joinChannelTitle = "پیوستن به کانال یا گروه"
        override val joinChannelHint = "@username یا لینک t.me/..."
        override val joinChannelButton = "پیوستن"
        override val leaveChannelButton = "ترک کانال"
        override val leaveChannelConfirmBody = "آیا مطمئن هستید که می‌خواهید %s را ترک کنید؟"
        override val subscribeButton = "عضویت در کانال"
        override val channelInfoTitle = "مشخصات کانال"
        override val groupInfoTitle = "مشخصات گروه"
        override val descriptionSectionLabel = "توضیحات"
        override val subscribersTabLabel = "مشترکین"
        override val membersTabLabel = "اعضا"
        override val sharedMediaTabLabel = "رسانه‌ها"
        override val sharedFilesTabLabel = "فایل‌ها"
        override val sharedAudioTabLabel = "صوت"
        override val sharedLinksTabLabel = "پیوندها"
        override val noSharedItemsLabel = "هنوز موردی اشتراک‌گذاری نشده است"
        override val commentsButtonLabel = "ثبت نظر"
        override val commentsCountFormat = "%d نظر"
        override val commentsTitle = "نظرات"
        override val noCommentsYet = "هنوز نظری ثبت نشده است. اولین نفر باشید!"
        override val writeCommentHint = "نظر خود را بنویسید..."
        override val sharePostButton = "اشتراک"
        override val administratorsTitle = "مدیران"
        override val addAdminButton = "افزودن مدیر"
        override val editAdminRightsTitle = "دسترسی‌های مدیر"
        override val ownerBadgeLabel = "مالک"
        override val adminBadgeLabel = "مدیر"
        override val removeAdminButton = "برکناری مدیر"
        override val adminRankLabel = "عنوان سفارشی (اختیاری)"
        override val permChangeInfo = "تغییر مشخصات"
        override val permPostMessages = "ارسال پست"
        override val permEditMessages = "ویرایش پیام‌ها"
        override val permDeleteMessages = "حذف پیام‌ها"
        override val permBanUsers = "مسدود کردن کاربران"
        override val permInviteUsers = "دعوت کاربران با لینک"
        override val permPinMessages = "سنجاق کردن پیام‌ها"
        override val permManageCall = "مدیریت تماس و پخش زنده"
        override val permAddAdmins = "افزودن مدیران جدید"
        override val bannedUsersTitle = "کاربران مسدود و محدودشده"
        override val banUserAction = "محدود / مسدود کردن"
        override val restrictUserTitle = "محدودیت‌های کاربر"
        override val unbanUserButton = "رفع مسدودیت"
        override val noBannedUsersLabel = "کاربر مسدود یا محدودشده‌ای وجود ندارد"
        override val defaultPermissionsTitle = "مجوزهای پیش‌فرض گروه"
        override val permSendMessages = "ارسال پیام"
        override val permSendMedia = "ارسال رسانه"
        override val permSendStickersGifs = "ارسال استیکر و گیف"
        override val permEmbedLinks = "پیش‌نمایش پیوندها"
        override val permSendPolls = "ایجاد نظرسنجی"
        override val permAddMembers = "افزودن اعضا"
        override val slowModeTitle = "حالت آهسته"
        override val slowModeOff = "خاموش"
        override val adminLogTitle = "گزارش فعالیت مدیران"
        override val noAdminLogEvents = "در ۴۸ ساعت گذشته فعالیت مدیریتی ثبت نشده است"
        override val saveChangesButton = "ذخیره"
        override val changesSavedFeedback = "تغییرات ذخیره شد"
        override val pinnedMessageLabel = "پیام سنجاق‌شده"
        override val pinnedMessagesTitle = "پیام‌های سنجاق‌شده"
        override val pinnedCountFormat = "%d پیام سنجاق‌شده"
        override val attachPoll = "نظرسنجی"
        override val createPollTitle = "نظرسنجی جدید"
        override val pollQuestionLabel = "پرسش خود را بنویسید"
        override val pollOptionsLabel = "گزینه‌های پاسخ"
        override val addOptionButton = "افزودن گزینه"
        override val pollOptionHint = "گزینه %d"
        override val pollAnonymousToggle = "رأی‌گیری ناشناس"
        override val pollMultipleToggle = "پاسخ‌های چندگانه"
        override val pollQuizToggle = "حالت آزمون (کوئیز)"
        override val pollExplanationLabel = "توضیح پاسخ (اختیاری)"
        override val pollSelectCorrectHint = "دایره کنار گزینه درست را انتخاب کنید"
        override val pollSendButton = "ایجاد نظرسنجی"
        override val pollVotesFormat = "%d رأی"
        override val pollNoVotesYet = "هنوز رأیی ثبت نشده است"
        override val pollQuizLabel = "آزمون"
        override val pollAnonymousLabel = "نظرسنجی ناشناس"
        override val pollClosedLabel = "نتایج نهایی"
        override val pollRetractVote = "پس گرفتن رأی"
        override val errChatAdminRequired = "برای این کار به دسترسی مدیر نیاز است."
        override val errUsernameOccupied = "این نام کاربری قبلاً گرفته شده است."
        override val errUsernameInvalid = "نام کاربری نامعتبر است. از ۵ تا ۳۲ حرف یا عدد انگلیسی استفاده کنید."
        override val errChannelsPublicTooMuch = "به سقف مجاز کانال‌ها یا گروه‌های عمومی رسیده‌اید."
        override val errUserAdminInvalid = "تغییر دسترسی‌های این کاربر مجاز نیست."
        override val errInviteInvalid = "این لینک دعوت نامعتبر است یا وجود ندارد."
        override val errInviteExpired = "این لینک دعوت منقضی شده یا ظرفیت آن تکمیل شده است."
        override val errAlreadyParticipant = "شما هم‌اکنون عضو این گفتگو هستید."
        override val errChatWriteForbidden = "شما اجازه ارسال پیام در این گفتگو را ندارید."
        override val settingsTitle = "تنظیمات"
        override val myProfileTitle = "پروفایل من"
        override val notificationsTitle = "اعلان‌ها"
        override val privacySecurityTitle = "حریم خصوصی و امنیت"
        override val chatSettingsTitle = "تنظیمات گفتگو"
        override val dataStorageTitle = "داده و حافظه"
        override val devicesTitle = "دستگاه‌ها"
        override val aboutTitle = "درباره برنامه"
        override val uiPreviewNotice = "فعلاً فقط نمایش ظاهری است — امکانات کامل به‌زودی اضافه می‌شود."
        override val firstNameLabel = "نام"
        override val lastNameLabel = "تخلص (اختیاری)"
        override val bioLabel = "بیوگرافی"
        override val bioHint = "چند کلمه درباره خودتان بنویسید"
        override val usernameLabel = "نام کاربری"
        override val usernameChecking = "در حال بررسی..."
        override val usernameAvailable = "@%s آزاد است"
        override val phoneLabel = "شماره تماس"
        override val tapToCopyHint = "برای کاپی لمس کنید"
        override val changePhotoAction = "تغییر عکس"
        override val cropPhotoTitle = "برش عکس پروفایل"
        override val applyCropButton = "انتخاب عکس"
        override val profilePhotoHistoryTitle = "تاریخچه عکس‌های پروفایل"
        override val deletePhotoButton = "حذف عکس"
        override val profileSavedFeedback = "پروفایل به‌روزرسانی شد"
        override val errFirstNameInvalid = "نام نامعتبر است یا نمی‌تواند خالی باشد."
        override val errAboutTooLong = "بیوگرافی بیش از حد مجاز ۷۰ کاراکتر است."
        override val themeSectionTitle = "ظاهر و تم"
        override val themeLight = "روشن"
        override val themeDark = "تاریک"
        override val themeAuto = "خودکار"
        override val accentColorTitle = "رنگ اصلی"
        override val chatWallpaperTitle = "تصویر پس‌زمینه گفتگو"
        override val wallpaperDefault = "پیش‌فرض"
        override val wallpaperSolids = "رنگ‌های ساده"
        override val wallpaperGradients = "گرادیانت‌ها"
        override val wallpaperPatterns = "طرح‌دار"
        override val wallpaperUploadCustom = "انتخاب عکس"
        override val wallpaperBlurToggle = "تار کردن پس‌زمینه"
        override val wallpaperPreviewTitle = "پیش‌نمایش پس‌زمینه"
        override val applyWallpaperButton = "اعمال پس‌زمینه"
        override val messageTextSizeTitle = "اندازه متن پیام"
        override val bubbleRadiusTitle = "گردی گوشه پیام‌ها"
        override val sendWithEnterToggle = "ارسال با کلید Enter"
        override val animationsToggle = "انیمیشن‌ها"
        override val emojiSuggestionsToggle = "پیشنهاد ایموجی"
        override val largeEmojiToggle = "ایموجی بزرگ"
        override val previewIncomingSample = "سلام! این تم و پس‌زمینه چطور به نظر می‌رسد؟"
        override val previewOutgoingSample = "خیلی زیبا و تمیز است!"
        override val languageSubtitle = "تغییر فوری زبان همراه با راست‌چین کامل"
        override val storageUsageTitle = "حافظه کش رسانه‌ها"
        override val clearCacheButton = "پاک کردن کش"
        override val clearCacheConfirmBody = "آیا همه عکس‌ها، ویدیوها، فایل‌ها و پیام‌های صوتی ذخیره‌شده پاک شوند؟"
        override val cacheClearedFeedback = "کش پاک شد"
        override val wifiAutoDownloadTitle = "دانلود خودکار با وای‌فای"
        override val mobileAutoDownloadTitle = "دانلود خودکار با اینترنت موبایل"
        override val maxFileSizeFormat = "حداکثر حجم فایل: %d مگابایت"
        override val photosLabel = "عکس‌ها"
        override val videosLabel = "ویدیوها"
        override val filesLabel = "فایل‌ها"
        override val voiceLabel = "صوت"
        override val otherCacheLabel = "سایر"
        override val currentSessionBadge = "این دستگاه"
        override val otherSessionsTitle = "نشست‌های فعال"
        override val noOtherSessions = "نشست فعال دیگری وجود ندارد"
        override val terminateSessionButton = "خاتمه نشست"
        override val terminateAllOtherButton = "خاتمه همه نشست‌های دیگر"
        override val terminateAllConfirmBody = "آیا از خروج همه دستگاه‌های دیگر متصل به حساب تلگرام مطمئن هستید؟"
        override val sessionTerminatedFeedback = "نشست بسته شد"
        override val lastActivePrefix = "آخرین فعالیت:"
        override val logoutConfirmTitle = "خروج از AFgram؟"
        override val logoutConfirmBody = "با خروج، نشست محلی و کش رسانه‌ها از این دستگاه پاک می‌شود."
        override val versionLabel = "نسخه %s"
        override val mtprotoLayerLabel = "پروتکل تلگرام MTProto لایه ۱۸۱"
        override val recentSearchesTitle = "جستجوهای اخیر"
        override val clearAllButton = "پاک کردن همه"
        override val peopleSuggestionsTitle = "افراد"
        override val chatsAndContactsSection = "گفتگوها و مخاطبین"
        override val globalResultsSection = "جستجوی سراسری"
        override val messagesSection = "پیام‌ها"
        override val filterAll = "همه"
        override val filterChats = "گفتگوها"
        override val filterMedia = "رسانه"
        override val filterLinks = "لینک‌ها"
        override val filterFiles = "فایل‌ها"
        override val filterMusic = "موسیقی"
        override val filterVoice = "صوت"
        override val noGlobalResultsHint = "نتیجه‌ای یافت نشد"
        override val searchInChatDesc = "جستجو در گفتگو"
        override val searchInChatHint = "جستجوی پیام‌ها..."
        override val searchResultCounterFormat = "%d از %d"
        override val searchNoResultsInChat = "موردی یافت نشد"
        override val filterBySenderLabel = "از فرستنده"
        override val allSendersLabel = "همه فرستندگان"
        override val errSearchQueryEmpty = "لطفاً عبارتی برای جستجو وارد کنید."
        override val notifPermissionTitle = "فعال‌سازی اعلان‌ها"
        override val notifPermissionBody = "اعلان پیام‌ها و پاسخ‌های جدید را دریافت کنید؛ گفتگوهای بی‌صدا بی‌صدا می‌مانند."
        override val enableNotificationsButton = "اجازه دادن به اعلان‌ها"
        override val notNowButton = "فعلاً نه"
        override val notifPermissionDeniedMsg = "دسترسی اعلان‌ها رد شد. می‌توانید آن را در تنظیمات اندروید فعال کنید."
        override val notifPermissionGrantedBadge = "اعلان‌های سیستم فعال است"
        override val notifPrivateChats = "گفتگوهای خصوصی"
        override val notifGroups = "گروه‌ها"
        override val notifChannels = "کانال‌ها"
        override val notifMessagePreview = "پیش‌نمایش پیام"
        override val notifSound = "صدای اعلان"
        override val notifPreviewFallback = "پیام جدید"
        override val notifMute1Hour = "بی‌صدا برای ۱ ساعت"
        override val notifMute8Hours = "بی‌صدا برای ۸ ساعت"
        override val notifMute2Days = "بی‌صدا برای ۲ روز"
        override val notifMuteForever = "بی‌صدا برای همیشه"
        override val notifUnmute = "با صدا کردن اعلان‌ها"
        override val stickersManageTitle = "استیکرها و ایموجی"
        override val trendingStickersTab = "پربازدید"
        override val installedStickersTab = "نصب‌شده"
        override val searchStickersHint = "جستجوی بسته‌های استیکر..."
        override val addStickersButton = "افزودن استیکرها"
        override val removeStickersButton = "حذف"
        override val archiveStickersButton = "آرشیو"
        override val unarchiveStickersButton = "خروج از آرشیو"
        override val reorderUpDesc = "انتقال به بالا"
        override val reorderDownDesc = "انتقال به پایین"
        override val stickerSetAddedFeedback = "بسته استیکر اضافه شد"
        override val stickerSetRemovedFeedback = "بسته استیکر حذف شد"
        override val stickerSetArchivedFeedback = "بسته استیکر آرشیو شد"
        override val recentStickersTitle = "اخیر"
        override val faveStickersTitle = "برگزیده‌ها"
        override val faveStickerAction = "افزودن به برگزیده‌ها"
        override val unfaveStickerAction = "حذف از برگزیده‌ها"
        override val gifsTabLabel = "GIF"
        override val savedGifsTitle = "GIF های ذخیره‌شده"
        override val searchGifsHint = "جستجوی GIF با @gif..."
        override val saveGifAction = "ذخیره GIF"
        override val removeGifAction = "حذف GIF"
        override val gifSavedFeedback = "GIF ذخیره شد"
        override val noGifsFoundLabel = "GIF ای یافت نشد"
        override val searchEmojiHint = "جستجوی ایموجی..."
        override val recentEmojisTitle = "پرکاربرد"
        override val errStickerSetInvalid = "این بسته استیکر نامعتبر است یا دیگر در دسترس نیست."
    }

    private object PashtoStrings : AFgramStrings {
        override val appName = "AFgram"
        override val unofficialNotice = "AFgram د ټیلیګرام یو غیر رسمي کاریال دی."
        override val signInTitle = "AFgram ته ننوتل"
        override val signInSubtitle = "مهرباني وکړئ د خپل هېواد کوډ تایید کړئ او د ټیلیګرام شمېره دننه کړئ."
        override val countryLabel = "هېواد"
        override val searchCountryPlaceholder = "هېواد یا د هېواد کوډ ولټوئ..."
        override val phoneNumberLabel = "د تلیفون شمېره"
        override val phoneNumberPlaceholder = "70 123 4567"
        override val nextButton = "بل"
        override val logInWithQrButton = "د QR کوډ له لارې ننوتل"
        override val logInWithPhoneButton = "د تلیفون شمېرې له لارې ننوتل"
        override val connectingToTelegram = "د ټیلیګرام سرورونو سره نښلول کېږي..."
        override val migratingDc = "ستاسو د ټیلیګرام ډیټا سنټر ته لېږدول کېږي..."
        override val verifyCodeTitle = "د تایید کوډ دننه کړئ"
        override val codeSentViaApp = "۵ عددي کوډ ستاسو په بل وسیله کې د ټیلیګرام کاریال ته ولېږل شو."
        override val codeSentViaSms = "ستاسو شمېرې ته د SMS له لارې د فعالولو کوډ ولېږل شو."
        override val codeSentViaCall = "ټیلیګرام ستاسو شمېرې ته د کوډ ویلو لپاره زنګ وهي."
        override val codeSentGeneric = "د ټیلیګرام لخوا لېږل شوی ۵ عددي تایید کوډ دننه کړئ."
        override val editPhoneNumber = "شمېره سمول"
        override val resendCodeIn = "کوډ بیا لېږل په %d ثانیو کې"
        override val resendCodeButton = "کوډ بیا ولېږئ"
        override val verifyButton = "تایید"
        override val twoFaTitle = "دوه پړاویز تایید"
        override val twoFaSubtitle = "ستاسو د ټیلیګرام حساب په اضافي پټنوم خوندي شوی دی."
        override val passwordLabel = "پټنوم"
        override val passwordHintPrefix = "اشاره: "
        override val signInButton = "ننوتل"
        override val backButton = "شاته"
        override val qrTitle = "د QR کوډ له لارې ننوتل"
        override val qrSubtitle = "د چټک ننوتلو لپاره دا کوډ د ټیلیګرام رسمي کاریال سره سکین کړئ."
        override val qrStep1 = "په خپل تلیفون کې ټیلیګرام پرانیزئ"
        override val qrStep2 = "تنظیمات ← وسیلې ← د نوي وسیلې نښلول ته لاړ شئ"
        override val qrStep3 = "د ننوتلو تایید لپاره خپله کمره دې QR کوډ ته ونیسئ"
        override val qrRefreshing = "د خوندي ننوتلو کوډ جوړېږي..."
        override val qrExpiresIn = "نوی کېدل په %d ثانیو کې"
        override val qrRefreshButton = "QR کوډ تازه کړئ"
        override val qrWaitingApproval = "د ټیلیګرام لخوا د تایید په تمه..."
        override val errPhoneInvalid = "د تلیفون شمېره ناسمه ده. مهرباني وکړئ د هېواد کوډ او شمېره وګورئ."
        override val errCodeInvalid = "د تایید کوډ ناسم دی. مهرباني وکړئ بیا هڅه وکړئ."
        override val errCodeExpired = "د تایید کوډ وخت پای ته رسېدلی. د نوي کوډ لپاره بیا لېږل کلیک کړئ."
        override val errPasswordInvalid = "د دوه پړاویز تایید پټنوم ناسم دی. مهرباني وکړئ بیا هڅه وکړئ."
        override val errFloodWait = "ډېرې هڅې شوې دي. مهرباني وکړئ %s انتظار وکړئ."
        override val errSignUpRequired = "په دې شمېره تر اوسه د ټیلیګرام حساب نشته. مهرباني وکړئ لومړی په رسمي ټیلیګرام کې نوملیکنه وکړئ."
        override val errNetwork = "د ټیلیګرام سرورونو سره اړیکه ونه نیول شوه. خپل انټرنیټ وګورئ او بیا هڅه وکړئ."
        override val errMissingApiTitle = "د ټیلیګرام API کیلي اړین دي"
        override val errMissingApiBody = "مهرباني وکړئ TELEGRAM_API_ID او TELEGRAM_API_HASH (له my.telegram.org څخه) د AI Studio Secrets برخې کې اضافه کړئ."
        override val errGenericPrefix = "د ټیلیګرام تېروتنه: "
        override val lightTheme = "روښانه"
        override val darkTheme = "تیاره"
        override val languageLabel = "ژبه"
        override val sessionActiveBadge = "ټیلیګرام سره وصل دی"
        override val foundationChatsTitle = "خبرې اترې"
        override val foundationSearchHint = "لټون"
        override val foundationWelcomeTitle = "ټیلیګرام ته بریالی ننوتل"
        override val foundationWelcomeSubtitle = "ستاسو د ټیلیګرام ریښتینې MTProto ناسته په خوندي ډول په دې وسیله کې خوندي شوه."
        override val foundationConnectedDc = "ډیټا سنټر DC%d • MTProto 2.0"
        override val foundationSessionSaved = "ناسته خوندي شوه"
        override val foundationChatPlaceholderTitle = "د خبرو اترو فضا چمتو ده"
        override val foundationChatPlaceholderBody = "د پیغام استولو لپاره یوه خبره اتره وټاکئ."
        override val logOutButton = "وتل"
        override val loggingOut = "د وتلو په حال کې..."
        override val restoringSession = "ستاسو د ټیلیګرام ناسته بېرته راوستل کېږي..."
        override val stepPhone = "شمېره"
        override val stepCode = "کوډ"
        override val stepTwoFa = "دوه پړاویز"
        // Messenger
        override val searchChatsPlaceholder = "لټون..."
        override val folderAll = "ټول"
        override val folderPersonal = "شخصي"
        override val folderGroups = "ګروپونه"
        override val folderChannels = "چینلونه"
        override val connectingBanner = "نښلول کېږي..."
        override val reconnectingBanner = "بیا نښلول کېږي..."
        override val noChatsInFolder = "په دې پوشه کې هېڅ خبرې اترې نشته"
        override val noSearchMatches = "ستاسو له لټون سره هېڅ خبرې اترې ونه موندل شوې"
        override val retryButton = "بیا هڅه"
        override val savedMessagesTitle = "خوندي پیغامونه"
        override val actionPin = "سنجاق کول"
        override val actionUnpin = "سنجاق لرې کول"
        override val actionMute = "غلی کول"
        override val actionUnmute = "غږ فعالول"
        override val actionArchive = "آرشیف"
        override val actionMarkAsRead = "لوستل شوی نښه کول"
        override val actionDeleteChat = "خبرې اترې پاکول"
        override val deleteChatConfirmTitle = "خبرې اترې پاکې شي؟"
        override val deleteChatConfirmBody = "د %s سره د خبرو اترو تاریخچه به په ټیلیګرام کې پاکه شي."
        override val statusOnline = "آنلاین"
        override val statusLastSeenRecently = "وروستی ځل لږ وړاندې"
        override val statusLastSeenWeek = "وروستی ځل تېره اوونۍ"
        override val statusLastSeenMonth = "وروستی ځل تېره میاشت"
        override val statusLastSeenPrefix = "وروستی ځل "
        override val statusTyping = "لیکل کوي..."
        override val statusMembersCount = "%d غړي"
        override val statusSubscribersCount = "%d ګډونوال"
        override val selectChatEmptyTitle = "د پیغام استولو لپاره یوه خبره اتره وټاکئ"
        override val selectChatEmptySubtitle = "مستقیم د ټیلیګرام MTProto سرورونو سره وصل دی"
        override val noMessagesYet = "تر اوسه پیغام نشته. لومړی پیغام واستوئ!"
        override val messageInputPlaceholder = "پیغام"
        override val editedLabel = "سمول شوی"
        override val forwardedFromPrefix = "لېږدول شوی له "
        override val replyingToPrefix = "ځواب ته "
        override val editingMessageLabel = "د پیغام سمول"
        override val todayLabel = "نن"
        override val yesterdayLabel = "پرون"
        override val scrollToBottomDesc = "لاندې تلل"
        override val sendButtonDesc = "پیغام استول"
        override val emojiButtonDesc = "ایموجي ټاکل"
        override val menuButtonDesc = "مینو پرانیستل"
        override val closeButtonDesc = "تړل"
        override val actionReply = "ځواب"
        override val actionCopy = "کاپي"
        override val actionEdit = "سمول"
        override val actionDelete = "پاکول"
        override val actionForward = "لېږدول"
        override val actionPinMessage = "سنجاق"
        override val actionUnpinMessage = "سنجاق لرې کول"
        override val actionReact = "غبرګون"
        override val deleteMessageTitle = "پیغام پاکول"
        override val deleteForMe = "زما لپاره پاکول"
        override val deleteForEveryone = "د ټولو لپاره پاکول"
        override val cancelButton = "لغوه"
        override val forwardToTitle = "لېږدول و..."
        override val copiedToClipboard = "کاپي شو"
        override val messageDeletedFeedback = "پیغام پاک شو"
        override val messageForwardedFeedback = "پیغام ولېږدول شو"
        override val messagePinnedFeedback = "د سنجاق حالت تازه شو"
        override val chatArchivedFeedback = "خبرې اترې آرشیف شوې"
        override val chatDeletedFeedback = "خبرې اترې پاکې شوې"
        override val mediaPhoto = "انځور"
        override val mediaVideo = "ویډیو"
        override val mediaVoice = "غږیز پیغام"
        override val mediaFile = "فایل"
        override val mediaSticker = "سټیکر"
        override val mediaPoll = "نظرپوښتنه"
        override val mediaLocation = "موقعیت"
        override val mediaContact = "اړیکه"
        override val mediaComingSoonHint = "د رسنۍ بشپړ لید په راتلونکي پړاو کې"
        override val attachButtonDesc = "انځور یا فایل ضمیمه کول"
        override val attachMenuTitle = "ضمیمه"
        override val attachPhotoOrVideo = "انځور یا ویډیو"
        override val attachFile = "فایل"
        override val previewModalTitle = "رسنۍ استول"
        override val previewAddCaptionHint = "توضیح ولیکئ..."
        override val previewSendAsFile = "د فایل په توګه استول (بې له کمولو)"
        override val previewRemoveItemDesc = "توکی لرې کول"
        override val previewSendItemsButton = "استول (%d)"
        override val uploadingProgressLabel = "پورته کېږي %d٪"
        override val uploadCanceledFeedback = "پورته کول لغوه شول"
        override val downloadFileButton = "ډاونلوډ"
        override val openFileButton = "پرانیستل"
        override val downloadingLabel = "ډاونلوډ کېږي %d٪"
        override val downloadCanceledFeedback = "ډاونلوډ لغوه شو"
        override val downloadFailedFeedback = "ډاونلوډ ناکام شو. مهرباني وکړئ بیا هڅه وکړئ."
        override val saveToGalleryButton = "خوندي کول"
        override val savedToGalleryFeedback = "په ګالري کې خوندي شو"
        override val saveFailedFeedback = "انځور خوندي نه شو"
        override val resetZoomHint = "د لویولو لپاره دوه ځله ټپ یا زوم وکړئ"
        override val errFileTooBig = "فایل ډېر لوی دی (۲ جیګابایټ حد، د ټیلیګرام پریمیم لپاره ۴ جیګابایټ)."
        override val errMediaEmpty = "ټاکل شوی فایل تش دی یا نه لوستل کېږي."
        override val errFilePartsInvalid = "پورته کول د اړیکې د پرې کېدو له امله ناکام شول. مهرباني وکړئ بیا هڅه وکړئ."
        override val uploadFailedLabel = "پورته کول ناکام شول"
        override val tapToPlayVideo = "د غږولو لپاره ټپ کړئ"
        override val fullscreenDesc = "بشپړ سکرین"
        override val exitFullscreenDesc = "له بشپړ سکرین وتل"
        override val muteButtonDesc = "غږ بندول"
        override val unmuteButtonDesc = "غږ فعالول"
        override val playbackSpeedDesc = "د غږولو چټکتیا"
        override val mediaCounterFormat = "%d / %d"
        override val albumSummaryPrefix = "البوم"
        override val mediaGif = "GIF"
        override val mediaVideoNote = "ویډیویي پیغام"
        override val savedVideoToGalleryFeedback = "ویډیو په ګالري کې خوندي شوه"
        override val saveVideoFailedFeedback = "ویډیو خوندي نه شوه"
        override val micButtonDesc = "د غږ ثبتولو لپاره یې ونیسئ"
        override val micPermissionDenied = "د غږیز پیغام ثبتولو لپاره د مایکروفون اجازه اړینه ده."
        override val voiceSlideToCancel = "د لغوه کولو لپاره چپ خوا ته کش کړئ"
        override val voiceSlideUpToLock = "د قلفولو لپاره پورته کش کړئ"
        override val voiceRecordingTooShort = "د غږ ثبتولو لپاره لږ نور وخت ونیسئ"
        override val voiceLockedLabel = "ثبت قلف شو"
        override val voiceSendButtonDesc = "غږیز پیغام استول"
        override val playVoiceDesc = "غږیز پیغام غږول"
        override val pauseVoiceDesc = "غږیز پیغام درول"
        override val mediaAudio = "غږیز فایل"
        override val emojiTabLabel = "ایموجي"
        override val stickersTabLabel = "سټیکرونه"
        override val loadingStickersLabel = "سټیکرونه بارېږي..."
        override val noStickersFoundLabel = "ستاسو په حساب کې لا کوم د سټیکر بنډل نشته"
        override val sendStickerFailed = "سټیکر ونه لېږل شو"
        override val openLinkDesc = "لینک پرانیستل"
        override val openInMapsButton = "په نقشه کې پرانیستل"
        override val callContactButton = "زنګ وهل"
        override val drawerAccountTitle = "حساب"
        override val drawerAppearance = "بڼه"
        override val drawerSavedMessages = "خوندي پیغامونه"
        override val refreshChatsAction = "خبرې اترې تازه کول"
        override val newChannelAction = "نوی چینل"
        override val joinChannelAction = "چینل ته ننوتل"
        override val newChannelTitle = "نوی چینل جوړول"
        override val channelSetupStep2Title = "د چینل ډول"
        override val channelNameLabel = "د چینل نوم"
        override val channelDescriptionLabel = "تشریح (اختیاري)"
        override val channelAddPhotoLabel = "انځور ټاکل"
        override val channelTypePublic = "عامه چینل"
        override val channelTypePublicDesc = "هر څوک کولای شي په لټون کې چینل ومومي او ګډون وکړي"
        override val channelTypePrivate = "خصوصي چینل"
        override val channelTypePrivateDesc = "یوازې د بلنې لینک لرونکي کسان ګډون کولای شي"
        override val channelUsernameLabel = "عامه لینک (t.me/...)"
        override val channelUsernameChecking = "د شتون چک روان دی..."
        override val channelUsernameAvailable = "@%s شتون لري"
        override val channelInviteLinkLabel = "د بلنې لینک"
        override val copyInviteLinkButton = "لینک کاپي کول"
        override val linkCopiedFeedback = "لینک کاپي شو"
        override val createChannelButton = "چینل جوړول"
        override val creatingChannelLabel = "چینل جوړېږي..."
        override val joinChannelTitle = "چینل یا ګروپ ته ننوتل"
        override val joinChannelHint = "@username یا د t.me/... لینک"
        override val joinChannelButton = "ګډون کول"
        override val leaveChannelButton = "چینل پرېښودل"
        override val leaveChannelConfirmBody = "ایا ډاډه یاست چې %s پرېږدئ؟"
        override val subscribeButton = "ګډون کول"
        override val channelInfoTitle = "د چینل معلومات"
        override val groupInfoTitle = "د ګروپ معلومات"
        override val descriptionSectionLabel = "تشریح"
        override val subscribersTabLabel = "ګډونوال"
        override val membersTabLabel = "غړي"
        override val sharedMediaTabLabel = "رسنۍ"
        override val sharedFilesTabLabel = "فایلونه"
        override val sharedAudioTabLabel = "غږیز"
        override val sharedLinksTabLabel = "لینکونه"
        override val noSharedItemsLabel = "تر اوسه کوم شریک شوی توکی نشته"
        override val commentsButtonLabel = "نظر لیکل"
        override val commentsCountFormat = "%d نظرونه"
        override val commentsTitle = "نظرونه"
        override val noCommentsYet = "تر اوسه نظر نشته. لومړی نظر ولیکئ!"
        override val writeCommentHint = "خپل نظر ولیکئ..."
        override val sharePostButton = "شریکول"
        override val administratorsTitle = "مدیران"
        override val addAdminButton = "مدیر زیاتول"
        override val editAdminRightsTitle = "د مدیر واکونه"
        override val ownerBadgeLabel = "څښتن"
        override val adminBadgeLabel = "مدیر"
        override val removeAdminButton = "مدیر لرې کول"
        override val adminRankLabel = "ځانګړی سرلیک (اختیاري)"
        override val permChangeInfo = "معلومات بدلول"
        override val permPostMessages = "پیغامونه خپرول"
        override val permEditMessages = "پیغامونه سمول"
        override val permDeleteMessages = "پیغامونه پاکول"
        override val permBanUsers = "کاروونکي بندول"
        override val permInviteUsers = "د لینک له لارې بلنه"
        override val permPinMessages = "پیغامونه سنجاق کول"
        override val permManageCall = "ژوندۍ اړیکې مدیریت کول"
        override val permAddAdmins = "نوي مدیران زیاتول"
        override val bannedUsersTitle = "بند او محدود شوي کاروونکي"
        override val banUserAction = "محدود / بندول"
        override val restrictUserTitle = "د کاروونکي محدودیتونه"
        override val unbanUserButton = "بندیز لرې کول"
        override val noBannedUsersLabel = "بند یا محدود شوي کاروونکي نشته"
        override val defaultPermissionsTitle = "د ګروپ اساسي اجازې"
        override val permSendMessages = "پیغامونه استول"
        override val permSendMedia = "رسنۍ استول"
        override val permSendStickersGifs = "سټیکر او GIF استول"
        override val permEmbedLinks = "لینکونه ښودل"
        override val permSendPolls = "نظرپوښتنې جوړول"
        override val permAddMembers = "غړي زیاتول"
        override val slowModeTitle = "ورو حالت"
        override val slowModeOff = "بند"
        override val adminLogTitle = "وروستي مدیریتي فعالیتونه"
        override val noAdminLogEvents = "په تېرو ۴۸ ساعتونو کې کوم مدیریتي فعالیت نه دی ثبت شوی"
        override val saveChangesButton = "خوندي کول"
        override val changesSavedFeedback = "بدلونونه خوندي شول"
        override val pinnedMessageLabel = "سنجاق شوی پیغام"
        override val pinnedMessagesTitle = "سنجاق شوي پیغامونه"
        override val pinnedCountFormat = "%d سنجاق شوي پیغامونه"
        override val attachPoll = "نظرپوښتنه"
        override val createPollTitle = "نوې نظرپوښتنه"
        override val pollQuestionLabel = "پوښتنه ولیکئ"
        override val pollOptionsLabel = "د ځواب اختیارونه"
        override val addOptionButton = "اختیار زیاتول"
        override val pollOptionHint = "اختیار %d"
        override val pollAnonymousToggle = "پټه رایه اچونه"
        override val pollMultipleToggle = "څو ځوابونه"
        override val pollQuizToggle = "آزموینې حالت (Quiz)"
        override val pollExplanationLabel = "تشریح (اختیاري)"
        override val pollSelectCorrectHint = "د سم ځواب تر څنګ دایره وټاکئ"
        override val pollSendButton = "نظرپوښتنه جوړول"
        override val pollVotesFormat = "%d رایې"
        override val pollNoVotesYet = "تر اوسه رایه نه ده ورکړل شوې"
        override val pollQuizLabel = "آزموینه"
        override val pollAnonymousLabel = "پټه نظرپوښتنه"
        override val pollClosedLabel = "وروستۍ پایلې"
        override val pollRetractVote = "رایه بېرته اخیستل"
        override val errChatAdminRequired = "د دې عمل لپاره د مدیر واک ته اړتیا ده."
        override val errUsernameOccupied = "دا کارن-نوم مخکې نیول شوی دی."
        override val errUsernameInvalid = "ناسم کارن-نوم. له ۵ تر ۳۲ انګلیسي توري یا عددونه وکاروئ."
        override val errChannelsPublicTooMuch = "تاسو د عامه چینلونو یا ګروپونو حد ته رسېدلي یاست."
        override val errUserAdminInvalid = "د دې کاروونکي د مدیر واکونه نشي بدلېدای."
        override val errInviteInvalid = "دا د بلنې لینک ناسم دی یا شتون نلري."
        override val errInviteExpired = "دا د بلنې لینک ختم شوی یا یې حد پوره شوی دی."
        override val errAlreadyParticipant = "تاسو لا دمخه د دې خبرو اترو غړي یاست."
        override val errChatWriteForbidden = "تاسو دلته د پیغام استولو اجازه نه لرئ."
        override val settingsTitle = "تنظیمات"
        override val myProfileTitle = "زما پروفایل"
        override val notificationsTitle = "خبرتیاوې"
        override val privacySecurityTitle = "محرمیت او امنیت"
        override val chatSettingsTitle = "د خبرو اترو تنظیمات"
        override val dataStorageTitle = "ډېټا او حافظه"
        override val devicesTitle = "وسایل"
        override val aboutTitle = "د کاریال په اړه"
        override val uiPreviewNotice = "دا برخه اوس یوازې د بڼې لپاره ده — بشپړ امکانات به وروسته زیات شي."
        override val firstNameLabel = "نوم"
        override val lastNameLabel = "تخلص (اختیاري)"
        override val bioLabel = "پېژندنه (بیو)"
        override val bioHint = "د ځان په اړه لنډ ولیکئ"
        override val usernameLabel = "کارن-نوم"
        override val usernameChecking = "کتل کېږي..."
        override val usernameAvailable = "@%s شتون لري"
        override val phoneLabel = "د تلیفون شمېره"
        override val tapToCopyHint = "د کاپي لپاره ووهئ"
        override val changePhotoAction = "انځور بدلول"
        override val cropPhotoTitle = "د پروفایل انځور پرې کول"
        override val applyCropButton = "انځور کارول"
        override val profilePhotoHistoryTitle = "د پروفایل پخواني انځورونه"
        override val deletePhotoButton = "انځور پاکول"
        override val profileSavedFeedback = "پروفایل تازه شو"
        override val errFirstNameInvalid = "لومړی نوم ناسم دی یا خالي نشي پاتې کېدای."
        override val errAboutTooLong = "پېژندنه تر ۷۰ تورو زیاته ده."
        override val themeSectionTitle = "بڼه (تیم)"
        override val themeLight = "روښانه"
        override val themeDark = "تیاره"
        override val themeAuto = "خپلکاره"
        override val accentColorTitle = "اصلي رنګ"
        override val chatWallpaperTitle = "د خبرو پس‌منظر"
        override val wallpaperDefault = "اصلي"
        override val wallpaperSolids = "ساده رنګونه"
        override val wallpaperGradients = "رنګا-رنګ"
        override val wallpaperPatterns = "نقش لرونکي"
        override val wallpaperUploadCustom = "انځور ټاکل"
        override val wallpaperBlurToggle = "پس‌منظر تتول"
        override val wallpaperPreviewTitle = "د پس‌منظر مخکتنه"
        override val applyWallpaperButton = "پس‌منظر ټاکل"
        override val messageTextSizeTitle = "د پیغام متن اندازه"
        override val bubbleRadiusTitle = "د پیغام بکس ګردوالی"
        override val sendWithEnterToggle = "د Enter له لارې لېږل"
        override val animationsToggle = "خوځښتونه (انیمیشن)"
        override val emojiSuggestionsToggle = "د ایموجي وړاندیزونه"
        override val largeEmojiToggle = "لوی ایموجي"
        override val previewIncomingSample = "سلام! دا نوی رنګ او پس‌منظر څنګه ښکاري؟"
        override val previewOutgoingSample = "ډېر ښکلی او پاک ښکاري!"
        override val languageSubtitle = "سملاسي بدلېدل له بشپړ RTL ملاتړ سره"
        override val storageUsageTitle = "د رسنیو زیرمه شوې حافظه"
        override val clearCacheButton = "حافظه پاکول"
        override val clearCacheConfirmBody = "ایا ټول زیرمه شوي انځورونه، ویډیوګانې، فایلونه او غږیز پیغامونه پاک شي؟"
        override val cacheClearedFeedback = "حافظه پاکه شوه"
        override val wifiAutoDownloadTitle = "په وای‌فای خپلکاره ډاونلوډ"
        override val mobileAutoDownloadTitle = "په موبایل انټرنېټ خپلکاره ډاونلوډ"
        override val maxFileSizeFormat = "د فایل اعظمي اندازه: %d MB"
        override val photosLabel = "انځورونه"
        override val videosLabel = "ویډیوګانې"
        override val filesLabel = "فایلونه"
        override val voiceLabel = "غږیز"
        override val otherCacheLabel = "نور"
        override val currentSessionBadge = "دا وسیله"
        override val otherSessionsTitle = "فعال ناستې"
        override val noOtherSessions = "بله فعاله ناسته نشته"
        override val terminateSessionButton = "بندول"
        override val terminateAllOtherButton = "نورې ټولې ناستې بندول"
        override val terminateAllConfirmBody = "ایا غواړئ نور ټول وسایل له خپل ټیلیګرام حساب څخه وباسئ؟"
        override val sessionTerminatedFeedback = "ناسته بنده شوه"
        override val lastActivePrefix = "وروستی فعالیت:"
        override val logoutConfirmTitle = "له AFgram ووځئ؟"
        override val logoutConfirmBody = "دا به ستاسو حساب وباسي او سیمه‌ییزه حافظه به پاکه کړي."
        override val versionLabel = "نسخه %s"
        override val mtprotoLayerLabel = "د ټیلیګرام MTProto لایه ۱۸۱"
        override val recentSearchesTitle = "وروستۍ لټونې"
        override val clearAllButton = "ټول پاکول"
        override val peopleSuggestionsTitle = "خلک"
        override val chatsAndContactsSection = "خبرې اترې او اړیکې"
        override val globalResultsSection = "نړیوال لټون"
        override val messagesSection = "پیغامونه"
        override val filterAll = "ټول"
        override val filterChats = "خبرې اترې"
        override val filterMedia = "رسنۍ"
        override val filterLinks = "لینکونه"
        override val filterFiles = "فایلونه"
        override val filterMusic = "موسیقي"
        override val filterVoice = "غږ"
        override val noGlobalResultsHint = "هېڅ پایله ونه موندل شوه"
        override val searchInChatDesc = "په خبرو کې لټون"
        override val searchInChatHint = "پیغامونه ولټوئ..."
        override val searchResultCounterFormat = "%d له %d"
        override val searchNoResultsInChat = "هېڅ ونه موندل شول"
        override val filterBySenderLabel = "د استوونکي له مخې"
        override val allSendersLabel = "ټول استوونکي"
        override val errSearchQueryEmpty = "مهرباني وکړئ د لټون لپاره یو څه ولیکئ."
        override val notifPermissionTitle = "خبرتیاوې فعالې کړئ"
        override val notifPermissionBody = "د نویو پیغامونو لپاره سملاسي خبرتیاوې ترلاسه کړئ؛ غلي شوي چیټونه به غلي پاتې شي."
        override val enableNotificationsButton = "خبرتیاو ته اجازه ورکړئ"
        override val notNowButton = "اوس نه"
        override val notifPermissionDeniedMsg = "د خبرتیا اجازه رد شوه. مهرباني وکړئ د انډرایډ تنظیماتو کې یې فعاله کړئ."
        override val notifPermissionGrantedBadge = "د سیستم خبرتیاوې فعالې دي"
        override val notifPrivateChats = "شخصي خبرې اترې"
        override val notifGroups = "ګروپونه"
        override val notifChannels = "چینلونه"
        override val notifMessagePreview = "د پیغام مخکتنه"
        override val notifSound = "د خبرتیا غږ"
        override val notifPreviewFallback = "نوی پیغام"
        override val notifMute1Hour = "د ۱ ساعت لپاره غلی کول"
        override val notifMute8Hours = "د ۸ ساعتونو لپاره غلی کول"
        override val notifMute2Days = "د ۲ ورځو لپاره غلی کول"
        override val notifMuteForever = "د تل لپاره غلی کول"
        override val notifUnmute = "خبرتیاوې بېرته فعالول"
        override val stickersManageTitle = "سټیکرونه او ایموجي"
        override val trendingStickersTab = "مشهور"
        override val installedStickersTab = "نصب شوي"
        override val searchStickersHint = "د سټیکر بنډلونه ولټوئ..."
        override val addStickersButton = "سټیکرونه زیاتول"
        override val removeStickersButton = "لرې کول"
        override val archiveStickersButton = "آرشیف"
        override val unarchiveStickersButton = "له آرشیف ایستل"
        override val reorderUpDesc = "پورته وړل"
        override val reorderDownDesc = "لاندې وړل"
        override val stickerSetAddedFeedback = "د سټیکر بنډل زیات شو"
        override val stickerSetRemovedFeedback = "د سټیکر بنډل لرې شو"
        override val stickerSetArchivedFeedback = "د سټیکر بنډل آرشیف شو"
        override val recentStickersTitle = "وروستي"
        override val faveStickersTitle = "خوښ شوي"
        override val faveStickerAction = "خوښ شوو ته زیاتول"
        override val unfaveStickerAction = "له خوښ شوو لرې کول"
        override val gifsTabLabel = "GIF"
        override val savedGifsTitle = "خوندي شوي GIFونه"
        override val searchGifsHint = "د @gif له لارې GIF ولټوئ..."
        override val saveGifAction = "GIF خوندي کول"
        override val removeGifAction = "GIF لرې کول"
        override val gifSavedFeedback = "GIF خوندي شو"
        override val noGifsFoundLabel = "هېڅ GIF ونه موندل شو"
        override val searchEmojiHint = "ایموجي ولټوئ..."
        override val recentEmojisTitle = "ډېر کارول شوي"
        override val errStickerSetInvalid = "دا د سټیکر بنډل ناسم دی یا نور شتون نلري."
    }
}
