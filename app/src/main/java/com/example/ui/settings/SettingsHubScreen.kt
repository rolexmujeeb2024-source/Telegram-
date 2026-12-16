package com.example.ui.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.i18n.AppLanguage
import com.example.services.telegram.InputStickerSetRef
import com.example.services.telegram.StickerItem
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPhotoRef
import com.example.services.telegram.TelegramUser
import com.example.ui.messenger.MessengerUiState
import com.example.ui.messenger.PeerAvatar
import com.example.ui.messenger.StickerSetPreviewModalSheet
import com.example.ui.theme.ThemeMode
import java.io.File

@Composable
fun SettingsRootModal(
    initialSection: SettingsSection,
    state: MessengerUiState,
    strings: AFgramStrings,
    language: AppLanguage,
    settings: AppSettings,
    isLoggingOut: Boolean,
    onDismiss: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onLoadSelfProfile: () -> Unit,
    onCheckSelfUsername: (String, String?) -> Unit,
    onResetSelfUsernameCheck: () -> Unit,
    onSaveSelfProfile: (String, String, String, String, () -> Unit) -> Unit,
    onUploadProfilePhoto: (Bitmap) -> Unit,
    onDeleteProfilePhoto: (TelegramPhotoRef) -> Unit,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    onSaveCustomWallpaperUri: suspend (Uri) -> String?,
    onLoadWallpaperBitmap: suspend (String?, Boolean) -> Bitmap?,
    onLoadStorageBreakdown: () -> Unit,
    onClearCache: () -> Unit,
    onLoadActiveSessions: () -> Unit,
    onTerminateSession: (Long) -> Unit,
    onTerminateAllOtherSessions: () -> Unit,
    onLoadScopeNotifySettings: () -> Unit = {},
    onToggleScopeNotify: (Int, Boolean) -> Unit = { _, _ -> },
    onLoadInstalledStickers: () -> Unit = {},
    onLoadFeaturedStickers: () -> Unit = {},
    onSearchStickerSets: (String) -> Unit = {},
    onReorderStickerSets: (List<Long>) -> Unit = {},
    onInstallStickerSet: (InputStickerSetRef, Boolean) -> Unit = { _, _ -> },
    onUninstallStickerSet: (InputStickerSetRef) -> Unit = {},
    onPreviewStickerSet: (InputStickerSetRef) -> Unit = {},
    onDismissStickerSetPreview: () -> Unit = {},
    onSendSticker: (StickerItem) -> Unit = {},
    onToggleFaveSticker: (StickerItem) -> Unit = {},
    onAutoDownloadMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit = { _, _, _, _ -> },
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit = { _, _ -> },
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap? = { _, _ -> null },
    onLoadTgsJson: suspend (String, File) -> String? = { _, _ -> null },
    onShowToast: (String) -> Unit,
    onLogOut: () -> Unit,
) {
    var currentSection by remember(initialSection) { mutableStateOf(initialSection) }
    var showLogOutConfirm by remember { mutableStateOf(false) }

    val navigateBack: () -> Unit = {
        if (currentSection == SettingsSection.HUB) {
            onDismiss()
        } else {
            currentSection = SettingsSection.HUB
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(onBack = navigateBack)

        val isDark = when (settings.themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
        }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_root_container"),
        ) {
            val animDuration = if (settings.animationsEnabled) 220 else 0
            AnimatedContent(
                targetState = currentSection,
                transitionSpec = {
                    if (targetState == SettingsSection.HUB) {
                        (slideInHorizontally(tween(animDuration)) { -it / 3 } + fadeIn(tween(animDuration))) togetherWith
                            (slideOutHorizontally(tween(animDuration)) { it / 2 } + fadeOut(tween(animDuration)))
                    } else {
                        (slideInHorizontally(tween(animDuration)) { it / 2 } + fadeIn(tween(animDuration))) togetherWith
                            (slideOutHorizontally(tween(animDuration)) { -it / 3 } + fadeOut(tween(animDuration)))
                    }
                },
                label = "settings_section_transition",
            ) { section ->
                when (section) {
                    SettingsSection.HUB -> SettingsHubScreen(
                        state = state,
                        strings = strings,
                        language = language,
                        isLoggingOut = isLoggingOut,
                        onBack = onDismiss,
                        onNavigate = { currentSection = it },
                        onRequestLogOut = { showLogOutConfirm = true },
                    )

                    SettingsSection.MY_PROFILE -> MyProfileScreen(
                        state = state,
                        strings = strings,
                        onBack = navigateBack,
                        onLoadProfile = onLoadSelfProfile,
                        onCheckUsername = onCheckSelfUsername,
                        onResetUsernameCheck = onResetSelfUsernameCheck,
                        onSaveProfile = { first, last, bio, username ->
                            onSaveSelfProfile(first, last, bio, username) {
                                currentSection = SettingsSection.HUB
                            }
                        },
                        onUploadPhoto = onUploadProfilePhoto,
                        onDeletePhoto = onDeleteProfilePhoto,
                        onRequestPhotoMedia = onRequestPhotoMedia,
                        onShowCopiedFeedback = { onShowToast(strings.copiedToClipboard) },
                    )

                    SettingsSection.NOTIFICATIONS -> NotificationsSettingsScreen(
                        state = state,
                        settings = settings,
                        strings = strings,
                        onBack = navigateBack,
                        onLoadScopeSettings = onLoadScopeNotifySettings,
                        onToggleScope = onToggleScopeNotify,
                        onUpdateSettings = onUpdateSettings,
                        onShowToast = onShowToast,
                    )

                    SettingsSection.PRIVACY_SECURITY -> UiPreviewSettingsScreen(
                        title = strings.privacySecurityTitle,
                        notice = strings.uiPreviewNotice,
                        items = listOf(
                            "Hide phone number from non-contacts" to true,
                            "Show last seen & online status" to true,
                            "Profile photo visibility (Everyone)" to false,
                            "Read receipts" to true,
                        ),
                        strings = strings,
                        onBack = navigateBack,
                    )

                    SettingsSection.CHAT_SETTINGS -> ChatSettingsScreen(
                        settings = settings,
                        isDarkTheme = isDark,
                        strings = strings,
                        onBack = navigateBack,
                        onUpdateSettings = onUpdateSettings,
                        onSaveCustomWallpaperUri = onSaveCustomWallpaperUri,
                        onLoadWallpaperBitmap = onLoadWallpaperBitmap,
                    )

                    SettingsSection.STICKERS -> StickerSettingsScreen(
                        state = state,
                        strings = strings,
                        onBack = navigateBack,
                        onLoadInstalled = onLoadInstalledStickers,
                        onLoadFeatured = onLoadFeaturedStickers,
                        onSearchStickerSets = onSearchStickerSets,
                        onReorderInstalled = onReorderStickerSets,
                        onInstallStickerSet = onInstallStickerSet,
                        onUninstallStickerSet = onUninstallStickerSet,
                        onPreviewStickerSet = onPreviewStickerSet,
                        onAutoDownloadMedia = onAutoDownloadMedia,
                        onRequestThumbnail = onRequestDocumentThumbnail,
                        onDecodeStickerBitmap = onDecodeStickerBitmap,
                        onLoadTgsJson = onLoadTgsJson,
                    )

                    SettingsSection.DATA_STORAGE -> DataAndStorageScreen(
                        state = state,
                        settings = settings,
                        strings = strings,
                        onBack = navigateBack,
                        onLoadStorageBreakdown = onLoadStorageBreakdown,
                        onClearCache = onClearCache,
                        onUpdateSettings = onUpdateSettings,
                    )

                    SettingsSection.LANGUAGE -> LanguageSettingsScreen(
                        selectedLanguage = language,
                        strings = strings,
                        onBack = navigateBack,
                        onLanguageSelected = onLanguageSelected,
                    )

                    SettingsSection.DEVICES -> DevicesSettingsScreen(
                        state = state,
                        strings = strings,
                        onBack = navigateBack,
                        onLoadSessions = onLoadActiveSessions,
                        onTerminateSession = onTerminateSession,
                        onTerminateAllOtherSessions = onTerminateAllOtherSessions,
                    )

                    SettingsSection.ABOUT -> AboutSettingsScreen(
                        strings = strings,
                        onBack = navigateBack,
                    )
                }
            }

            if (state.previewedStickerSet != null || state.isLoadingPreviewStickerSet) {
                val installedIds = remember(state.stickerSets) { state.stickerSets.map { it.id }.toSet() }
                val pack = state.previewedStickerSet
                StickerSetPreviewModalSheet(
                    pack = pack,
                    isLoading = state.isLoadingPreviewStickerSet,
                    isInstalled = pack != null && pack.summary.id in installedIds,
                    strings = strings,
                    mediaTransfers = state.mediaTransfers,
                    blurredThumbs = state.blurredThumbs,
                    onInstall = { ref -> onInstallStickerSet(ref, false) },
                    onUninstall = onUninstallStickerSet,
                    onSendSticker = onSendSticker,
                    onToggleFaveSticker = onToggleFaveSticker,
                    onAutoDownloadSticker = onAutoDownloadMedia,
                    onRequestThumbnail = onRequestDocumentThumbnail,
                    onDecodeStickerBitmap = onDecodeStickerBitmap,
                    onLoadTgsJson = onLoadTgsJson,
                    onDismiss = onDismissStickerSetPreview,
                )
            }
        }
    }

    if (showLogOutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogOutConfirm = false },
            title = { Text(strings.logoutConfirmTitle) },
            text = { Text(strings.logoutConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogOutConfirm = false
                        onDismiss()
                        onLogOut()
                    },
                    modifier = Modifier.testTag("confirm_logout_button"),
                ) {
                    Text(strings.logOutButton, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogOutConfirm = false }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsHubScreen(
    state: MessengerUiState,
    strings: AFgramStrings,
    language: AppLanguage,
    isLoggingOut: Boolean,
    onBack: () -> Unit,
    onNavigate: (SettingsSection) -> Unit,
    onRequestLogOut: () -> Unit,
) {
    val user = state.selfProfile?.user ?: state.currentUser
    val selfAvatar = remember(user?.id, user?.photoId, state.avatarBitmaps) {
        val u = user ?: return@remember null
        u.photoId?.let { state.avatarBitmaps["u:${u.id}_$it"] }
            ?: state.avatarBitmaps.entries.firstOrNull { it.key.startsWith("u:${u.id}_") }?.value
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.backButton,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "user_card") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onNavigate(SettingsSection.MY_PROFILE) }
                            .testTag("settings_profile_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val displayName = user?.displayName ?: strings.appName
                            PeerAvatar(
                                title = displayName,
                                initials = displayName.take(2).uppercase(),
                                colorIndex = (user?.id ?: 4L).toInt(),
                                bitmap = selfAvatar,
                                size = 64.dp,
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                if (!user?.phone.isNullOrBlank()) {
                                    Text(
                                        text = formatPhoneDisplay(user?.phone),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!user?.username.isNullOrBlank()) {
                                    Text(
                                        text = "@${user?.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = strings.myProfileTitle,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item(key = "account_section") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsNavRow(
                                icon = Icons.Rounded.Person,
                                iconBg = MaterialTheme.colorScheme.primary,
                                title = strings.myProfileTitle,
                                testTag = "settings_row_profile",
                                onClick = { onNavigate(SettingsSection.MY_PROFILE) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            SettingsNavRow(
                                icon = Icons.Rounded.Notifications,
                                iconBg = Color(0xFFEF5350),
                                title = strings.notificationsTitle,
                                testTag = "settings_row_notifications",
                                onClick = { onNavigate(SettingsSection.NOTIFICATIONS) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            SettingsNavRow(
                                icon = Icons.Rounded.Lock,
                                iconBg = Color(0xFF78909C),
                                title = strings.privacySecurityTitle,
                                testTag = "settings_row_privacy",
                                onClick = { onNavigate(SettingsSection.PRIVACY_SECURITY) },
                            )
                        }
                    }
                }

                item(key = "preferences_section") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsNavRow(
                                icon = Icons.Rounded.Palette,
                                iconBg = Color(0xFF42A5F5),
                                title = strings.chatSettingsTitle,
                                testTag = "settings_row_chat_settings",
                                onClick = { onNavigate(SettingsSection.CHAT_SETTINGS) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            SettingsNavRow(
                                icon = Icons.Rounded.EmojiEmotions,
                                iconBg = Color(0xFFFF7043),
                                title = strings.stickersManageTitle,
                                testTag = "settings_row_stickers",
                                onClick = { onNavigate(SettingsSection.STICKERS) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            SettingsNavRow(
                                icon = Icons.Rounded.Storage,
                                iconBg = Color(0xFF26A69A),
                                title = strings.dataStorageTitle,
                                testTag = "settings_row_data_storage",
                                onClick = { onNavigate(SettingsSection.DATA_STORAGE) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            SettingsNavRow(
                                icon = Icons.Rounded.Language,
                                iconBg = Color(0xFFAB47BC),
                                title = strings.languageLabel,
                                trailingText = language.nativeLabel,
                                testTag = "settings_row_language",
                                onClick = { onNavigate(SettingsSection.LANGUAGE) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            SettingsNavRow(
                                icon = Icons.Rounded.Devices,
                                iconBg = Color(0xFFFFA726),
                                title = strings.devicesTitle,
                                testTag = "settings_row_devices",
                                onClick = { onNavigate(SettingsSection.DEVICES) },
                            )
                        }
                    }
                }

                item(key = "about_logout_section") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsNavRow(
                                icon = Icons.Rounded.Info,
                                iconBg = Color(0xFF5C6BC0),
                                title = strings.aboutTitle,
                                testTag = "settings_row_about",
                                onClick = { onNavigate(SettingsSection.ABOUT) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            SettingsNavRow(
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                iconBg = MaterialTheme.colorScheme.error,
                                title = if (isLoggingOut) strings.loggingOut else strings.logOutButton,
                                titleColor = MaterialTheme.colorScheme.error,
                                showChevron = false,
                                testTag = "settings_row_logout",
                                onClick = { if (!isLoggingOut) onRequestLogOut() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    trailingText: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    showChevron: Boolean = true,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = titleColor,
            modifier = Modifier.weight(1f),
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UiPreviewSettingsScreen(
    title: String,
    notice: String,
    items: List<Pair<String, Boolean>>,
    strings: AFgramStrings,
    onBack: () -> Unit,
) {
    val toggles = remember(items) { items.map { mutableStateOf(it.second) } }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backButton)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                        )
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            items.forEachIndexed { idx, (label, _) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { toggles[idx].value = !toggles[idx].value }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = toggles[idx].value,
                                        onCheckedChange = { toggles[idx].value = it },
                                    )
                                }
                                if (idx < items.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun formatPhoneDisplay(rawPhone: String?): String {
    val clean = rawPhone?.trim().orEmpty()
    if (clean.isEmpty()) return ""
    return if (clean.startsWith("+")) clean else "+$clean"
}
