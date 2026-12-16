package com.example.ui.messenger

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.AFgramStrings
import com.example.i18n.AppLanguage
import com.example.services.telegram.BuiltinFolderKind
import com.example.services.telegram.ChatFolder
import com.example.services.telegram.ConnectionBannerState
import com.example.services.telegram.DialogItem
import com.example.services.telegram.PeerKind
import com.example.services.telegram.TelegramPeerRef
import com.example.ui.settings.SettingsSection
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListPane(
    state: MessengerUiState,
    strings: AFgramStrings,
    language: AppLanguage,
    themeMode: ThemeMode,
    connectedDcId: Int,
    isLoggingOut: Boolean,
    onSelectFolder: (Int) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSelectChat: (String) -> Unit,
    onRefreshDialogs: () -> Unit,
    onLoadMoreDialogs: () -> Unit,
    onRequestAvatar: (TelegramPeerRef, Long?) -> Unit,
    onTogglePin: (DialogItem) -> Unit,
    onToggleMute: (DialogItem) -> Unit,
    onArchiveDialog: (DialogItem) -> Unit,
    onMarkDialogRead: (DialogItem) -> Unit,
    onDeleteDialog: (DialogItem) -> Unit,
    onOpenSavedMessages: () -> Unit,
    onOpenNewChannel: () -> Unit = {},
    onOpenJoinChannel: () -> Unit = {},
    onOpenSettings: (SettingsSection) -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onMuteWithDuration: (DialogItem, Int) -> Unit = { _, _ -> },
    showNotificationPrompt: Boolean = false,
    onRequestNotificationPermission: () -> Unit = {},
    onDismissNotificationPrompt: () -> Unit = {},
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var showAccountSheet by remember { mutableStateOf(false) }
    var contextMenuDialog by remember { mutableStateOf<DialogItem?>(null) }
    var muteDurationTarget by remember { mutableStateOf<DialogItem?>(null) }
    var deleteConfirmDialog by remember { mutableStateOf<DialogItem?>(null) }

    val filteredDialogs = remember(
        state.dialogs,
        state.selectedFolderId,
        state.searchQuery,
        state.folders,
        state.usersCache,
    ) {
        state.filteredDialogs()
    }

    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 5
        }
    }

    LaunchedEffect(shouldLoadMore, state.hasMoreDialogs, state.isLoadingMoreDialogs) {
        if (shouldLoadMore && state.hasMoreDialogs && !state.isLoadingMoreDialogs && state.searchQuery.isBlank()) {
            onLoadMoreDialogs()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Top header: Hamburger Menu + Search Pill + Quick Channel Menu
            ChatListHeader(
                searchQuery = state.searchQuery,
                unreadTotalCount = state.dialogs.filter { !it.archived }.sumOf { it.unreadCount },
                strings = strings,
                onSearchQueryChanged = onSearchQueryChanged,
                onOpenGlobalSearch = onOpenGlobalSearch,
                onMenuClick = { showAccountSheet = true },
                onNewChannelClick = onOpenNewChannel,
                onJoinChannelClick = onOpenJoinChannel,
            )

            // Friendly in-app Notification Permission Prompt Banner
            AnimatedVisibility(
                visible = showNotificationPrompt,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("notif_permission_prompt_banner"),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = strings.notifPermissionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = strings.notifPermissionBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = onDismissNotificationPrompt,
                                modifier = Modifier.testTag("notif_prompt_not_now"),
                            ) {
                                Text(strings.notNowButton)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                onClick = onRequestNotificationPermission,
                                modifier = Modifier.testTag("notif_prompt_allow"),
                            ) {
                                Text(
                                    text = strings.enableNotificationsButton,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Real-time Connection Banner ("Connecting..." / "Reconnecting...")
            ConnectionStatusBanner(
                connectionState = state.connectionState,
                strings = strings,
            )

            // Folder Tabs (All, Personal, Groups, Channels + Real Telegram Folders)
            FolderTabsRow(
                folders = state.folders,
                selectedFolderId = state.selectedFolderId,
                state = state,
                strings = strings,
                onSelectFolder = onSelectFolder,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)

            // Main Dialog List with Pull-to-Refresh & Skeleton Loading
            PullToRefreshBox(
                isRefreshing = state.isRefreshingDialogs,
                onRefresh = onRefreshDialogs,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("chat_list_pull_refresh"),
            ) {
                when {
                    state.isLoadingDialogs && state.dialogs.isEmpty() -> {
                        ChatListSkeleton()
                    }

                    state.dialogsError != null && state.dialogs.isEmpty() -> {
                        ChatListErrorState(
                            errorText = state.dialogsError,
                            strings = strings,
                            onRetry = onRefreshDialogs,
                        )
                    }

                    filteredDialogs.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (state.searchQuery.isNotBlank()) {
                                    strings.noSearchMatches
                                } else {
                                    strings.noChatsInFolder
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_list_lazy_column"),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(
                                items = filteredDialogs,
                                key = { it.peer.key },
                            ) { dialog ->
                                val isSelfChat = dialog.peer.kind == PeerKind.USER &&
                                    dialog.peer.id == state.currentUser?.id
                                val avatarKey = dialog.photoId?.let { "${dialog.peer.key}_$it" }
                                val avatarBitmap = avatarKey?.let { state.avatarBitmaps[it] }

                                LaunchedEffect(dialog.peer.key, dialog.photoId) {
                                    if (dialog.photoId != null && avatarBitmap == null) {
                                        onRequestAvatar(dialog.peer, dialog.photoId)
                                    }
                                }

                                DialogRow(
                                    dialog = dialog,
                                    displayTitle = if (isSelfChat) strings.savedMessagesTitle else dialog.title,
                                    isSavedMessages = isSelfChat,
                                    isSelected = dialog.peer.key == state.activePeerKey,
                                    typing = state.typingByChat[dialog.peer.key],
                                    avatarBitmap = avatarBitmap,
                                    strings = strings,
                                    onClick = { onSelectChat(dialog.peer.key) },
                                    onLongClick = { contextMenuDialog = dialog },
                                )
                            }

                            if (state.isLoadingMoreDialogs) {
                                item(key = "loading_more_dialogs") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.5.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Long-press Dialog Action Sheet
    contextMenuDialog?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { contextMenuDialog = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                DialogActionSheetRow(
                    icon = Icons.Rounded.PushPin,
                    label = if (target.pinned) strings.actionUnpin else strings.actionPin,
                    testTag = "dialog_action_pin",
                    onClick = {
                        contextMenuDialog = null
                        onTogglePin(target)
                    },
                )
                DialogActionSheetRow(
                    icon = if (target.muted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (target.muted) strings.notifUnmute else strings.actionMute,
                    testTag = "dialog_action_mute",
                    onClick = {
                        contextMenuDialog = null
                        if (target.muted) {
                            onMuteWithDuration(target, 0)
                        } else {
                            muteDurationTarget = target
                        }
                    },
                )
                DialogActionSheetRow(
                    icon = Icons.Rounded.Archive,
                    label = strings.actionArchive,
                    testTag = "dialog_action_archive",
                    onClick = {
                        contextMenuDialog = null
                        onArchiveDialog(target)
                    },
                )
                if (target.unreadCount > 0 || target.unreadMark) {
                    DialogActionSheetRow(
                        icon = Icons.Rounded.MarkChatRead,
                        label = strings.actionMarkAsRead,
                        testTag = "dialog_action_mark_read",
                        onClick = {
                            contextMenuDialog = null
                            onMarkDialogRead(target)
                        },
                    )
                }
                DialogActionSheetRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = strings.actionDeleteChat,
                    tint = MaterialTheme.colorScheme.error,
                    testTag = "dialog_action_delete",
                    onClick = {
                        contextMenuDialog = null
                        deleteConfirmDialog = target
                    },
                )
            }
        }
    }

    // Mute Duration Selector Sheet
    muteDurationTarget?.let { target ->
        MuteDurationBottomSheet(
            chatTitle = target.title,
            strings = strings,
            onSelectSeconds = { durationSec ->
                muteDurationTarget = null
                onMuteWithDuration(target, durationSec)
            },
            onDismiss = { muteDurationTarget = null },
        )
    }

    // Confirm Delete Chat Dialog
    deleteConfirmDialog?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmDialog = null },
            title = { Text(strings.deleteChatConfirmTitle) },
            text = { Text(String.format(strings.deleteChatConfirmBody, target.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteConfirmDialog = null
                        onDeleteDialog(target)
                    },
                    modifier = Modifier.testTag("confirm_delete_chat_button"),
                ) {
                    Text(strings.actionDelete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmDialog = null }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }

    // Account & Settings Drawer Sheet
    if (showAccountSheet) {
        AccountMenuSheet(
            state = state,
            strings = strings,
            language = language,
            isDark = isDark,
            connectedDcId = connectedDcId,
            isLoggingOut = isLoggingOut,
            onDismiss = { showAccountSheet = false },
            onOpenSavedMessages = {
                showAccountSheet = false
                onOpenSavedMessages()
            },
            onOpenNewChannel = {
                showAccountSheet = false
                onOpenNewChannel()
            },
            onOpenJoinChannel = {
                showAccountSheet = false
                onOpenJoinChannel()
            },
            onOpenSettings = { section ->
                showAccountSheet = false
                onOpenSettings(section)
            },
            onRefreshChats = {
                showAccountSheet = false
                onRefreshDialogs()
            },
            onToggleTheme = { onToggleTheme(isDark) },
            onLanguageSelected = onLanguageSelected,
            onLogOut = {
                showAccountSheet = false
                onLogOut()
            },
        )
    }
}

@Composable
private fun ChatListHeader(
    searchQuery: String,
    unreadTotalCount: Int,
    strings: AFgramStrings,
    onSearchQueryChanged: (String) -> Unit,
    onOpenGlobalSearch: () -> Unit,
    onMenuClick: () -> Unit,
    onNewChannelClick: () -> Unit,
    onJoinChannelClick: () -> Unit,
) {
    var showChannelMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("hamburger_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = strings.menuButtonDesc,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (unreadTotalCount > 0) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp, end = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                        .testTag("header_total_unread_badge"),
                ) {
                    Text(
                        text = if (unreadTotalCount > 99) "99+" else unreadTotalCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .padding(end = 4.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onOpenGlobalSearch)
                .testTag("chat_search_input"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = strings.searchChatsPlaceholder,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (searchQuery.isEmpty()) strings.searchChatsPlaceholder else searchQuery,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (searchQuery.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChanged("") },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeButtonDesc,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }

        Box {
            IconButton(
                onClick = { showChannelMenu = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_list_channel_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = strings.newChannelAction,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            DropdownMenu(
                expanded = showChannelMenu,
                onDismissRequest = { showChannelMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text(strings.newChannelAction) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    onClick = {
                        showChannelMenu = false
                        onNewChannelClick()
                    },
                    modifier = Modifier.testTag("header_new_channel_item"),
                )
                DropdownMenuItem(
                    text = { Text(strings.joinChannelAction) },
                    leadingIcon = {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    onClick = {
                        showChannelMenu = false
                        onJoinChannelClick()
                    },
                    modifier = Modifier.testTag("header_join_channel_item"),
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusBanner(
    connectionState: ConnectionBannerState,
    strings: AFgramStrings,
) {
    val visible = connectionState != ConnectionBannerState.CONNECTED
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
    ) {
        val label = when (connectionState) {
            ConnectionBannerState.CONNECTING -> strings.connectingBanner
            ConnectionBannerState.RECONNECTING, ConnectionBannerState.OFFLINE -> strings.reconnectingBanner
            ConnectionBannerState.CONNECTED -> ""
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                .padding(horizontal = 16.dp, vertical = 7.dp)
                .testTag("connection_status_banner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun FolderTabsRow(
    folders: List<ChatFolder>,
    selectedFolderId: Int,
    state: MessengerUiState,
    strings: AFgramStrings,
    onSelectFolder: (Int) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("folder_tabs_row"),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(folders, key = { it.id }) { folder ->
            val selected = folder.id == selectedFolderId
            val label = when (folder.kind) {
                BuiltinFolderKind.ALL -> strings.folderAll
                BuiltinFolderKind.PERSONAL -> strings.folderPersonal
                BuiltinFolderKind.GROUPS -> strings.folderGroups
                BuiltinFolderKind.CHANNELS -> strings.folderChannels
                BuiltinFolderKind.CUSTOM -> folder.title
            }
            val unread = remember(state.dialogs, folder.id) {
                state.unreadCountForFolder(folder)
            }

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .clickable { onSelectFolder(folder.id) }
                    .padding(horizontal = 12.dp)
                    .testTag("folder_tab_${folder.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (unread > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (unread > 99) "99+" else unread.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialogRow(
    dialog: DialogItem,
    displayTitle: String,
    isSavedMessages: Boolean,
    isSelected: Boolean,
    typing: TypingNotice?,
    avatarBitmap: android.graphics.Bitmap?,
    strings: AFgramStrings,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        Color.Transparent
    }
    val titleColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("dialog_row_${dialog.peer.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PeerAvatar(
            title = displayTitle,
            initials = dialog.initials,
            colorIndex = dialog.avatarColorIndex,
            bitmap = avatarBitmap,
            size = 52.dp,
            isOnline = dialog.isOnline,
            isSavedMessages = isSavedMessages,
            onlineRingColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            // Top line: Name + Verified + Muted + Outgoing Ticks + Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (dialog.isVerified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    VerifiedBadge(size = 15.dp)
                }
                if (dialog.muted) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = strings.actionMute,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (dialog.lastMessageOutgoing && dialog.lastMessageDate > 0) {
                    MessageStatusTicks(
                        isRead = dialog.lastMessageRead,
                        tint = if (dialog.lastMessageRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 15.dp,
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text(
                    text = formatDialogTime(dialog.lastMessageDate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Bottom line: Last Message Preview / Typing + Pinned / Unread Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val previewText = when {
                    typing != null -> if (dialog.isGroup && !typing.senderName.isNullOrBlank()) {
                        "${typing.senderName} ${strings.statusTyping}"
                    } else {
                        strings.statusTyping
                    }
                    dialog.lastMessagePreview.isNotBlank() -> dialog.lastMessagePreview
                    else -> ""
                }

                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (typing != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (typing != null) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                if (dialog.unreadCount > 0 || dialog.unreadMark) {
                    val badgeColor = if (dialog.muted) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    Box(
                        modifier = Modifier
                            .widthIn(min = 22.dp)
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (dialog.unreadCount > 0) {
                                if (dialog.unreadCount > 999) "999+" else dialog.unreadCount.toString()
                            } else {
                                ""
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else if (dialog.pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = strings.actionPin,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatListSkeleton() {
    val infinite = rememberInfiniteTransition(label = "chatSkeleton")
    val pulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val placeholderColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(9) { idx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(pulse),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(placeholderColor),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 2 == 0) 0.48f else 0.62f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(placeholderColor),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 3 == 0) 0.85f else 0.72f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(placeholderColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatListErrorState(
    errorText: String,
    strings: AFgramStrings,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(38.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = errorText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(
            onClick = onRetry,
            modifier = Modifier.testTag("retry_dialogs_button"),
        ) {
            Text(strings.retryButton, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun DialogActionSheetRow(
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
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountMenuSheet(
    state: MessengerUiState,
    strings: AFgramStrings,
    language: AppLanguage,
    isDark: Boolean,
    connectedDcId: Int,
    isLoggingOut: Boolean,
    onDismiss: () -> Unit,
    onOpenSavedMessages: () -> Unit,
    onOpenNewChannel: () -> Unit,
    onOpenJoinChannel: () -> Unit,
    onOpenSettings: (SettingsSection) -> Unit,
    onRefreshChats: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onLogOut: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            // User Profile Banner
            val user = state.currentUser
            val selfAvatar = remember(user?.id, user?.photoId, state.avatarBitmaps) {
                val u = user ?: return@remember null
                u.photoId?.let { state.avatarBitmaps["u:${u.id}_$it"] }
                    ?: state.avatarBitmaps.entries.firstOrNull { it.key.startsWith("u:${u.id}_") }?.value
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSettings(SettingsSection.MY_PROFILE) }
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("drawer_profile_header"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val name = user?.displayName ?: strings.appName
                PeerAvatar(
                    title = name,
                    initials = name.take(2).uppercase(),
                    colorIndex = (user?.id ?: 4L).toInt(),
                    bitmap = selfAvatar,
                    size = 54.dp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val handle = buildString {
                        if (!user?.username.isNullOrBlank()) append("@${user?.username}")
                        if (!user?.phone.isNullOrBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("+${user?.phone}")
                        }
                    }
                    if (handle.isNotBlank()) {
                        Text(
                            text = handle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = String.format(strings.foundationConnectedDc, connectedDcId),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DialogActionSheetRow(
                icon = Icons.Rounded.Settings,
                label = strings.settingsTitle,
                testTag = "drawer_settings_button",
                onClick = { onOpenSettings(SettingsSection.HUB) },
            )
            DialogActionSheetRow(
                icon = Icons.Rounded.Campaign,
                label = strings.newChannelAction,
                testTag = "drawer_new_channel",
                onClick = onOpenNewChannel,
            )
            DialogActionSheetRow(
                icon = Icons.Rounded.GroupAdd,
                label = strings.joinChannelAction,
                testTag = "drawer_join_channel",
                onClick = onOpenJoinChannel,
            )
            DialogActionSheetRow(
                icon = Icons.Rounded.Bookmark,
                label = strings.drawerSavedMessages,
                testTag = "drawer_saved_messages",
                onClick = onOpenSavedMessages,
            )
            DialogActionSheetRow(
                icon = Icons.Rounded.Refresh,
                label = strings.refreshChatsAction,
                testTag = "drawer_refresh_chats",
                onClick = onRefreshChats,
            )
            DialogActionSheetRow(
                icon = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                label = "${strings.drawerAppearance}: ${if (isDark) strings.darkTheme else strings.lightTheme}",
                testTag = "drawer_toggle_theme",
                onClick = onToggleTheme,
            )

            // Language Switcher Row (English / Dari / Pashto)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = strings.languageLabel,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        val active = lang == language
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onLanguageSelected(lang) }
                                .testTag("drawer_lang_${lang.code}"),
                        ) {
                            Text(
                                text = lang.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )

            DialogActionSheetRow(
                icon = Icons.AutoMirrored.Rounded.Logout,
                label = if (isLoggingOut) strings.loggingOut else strings.logOutButton,
                tint = MaterialTheme.colorScheme.error,
                testTag = "drawer_logout_button",
                onClick = onLogOut,
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.unofficialNotice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}
