package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddModerator
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.CachedUser
import com.example.services.telegram.ChannelFullInfo
import com.example.services.telegram.ChannelParticipantItem
import com.example.services.telegram.ChatAdminRights
import com.example.services.telegram.ChatBannedRights
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.MediaKind
import com.example.services.telegram.DialogItem
import com.example.services.telegram.ParticipantRole
import com.example.services.telegram.PeerKind
import com.example.services.telegram.SharedMediaTab
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPhotoRef
import com.example.services.telegram.avatarColorIndexFor
import com.example.ui.theme.TelegramBlue

private enum class InfoSectionTab {
    MEMBERS,
    MEDIA,
    FILES,
    AUDIO,
    LINKS,
}

@Composable
fun ChannelAndGroupInfoSheet(
    dialog: DialogItem,
    state: MessengerUiState,
    strings: AFgramStrings,
    onLoadFullInfo: () -> Unit,
    onLoadMembers: () -> Unit,
    onLoadSharedMedia: (SharedMediaTab) -> Unit,
    onToggleMute: () -> Unit,
    onLeaveChannel: () -> Unit,
    onCopyFeedback: () -> Unit,
    onOpenAdmins: () -> Unit,
    onOpenBannedUsers: () -> Unit,
    onOpenDefaultPermissions: () -> Unit,
    onOpenSlowMode: () -> Unit,
    onOpenAdminLog: () -> Unit,
    onPromoteOrEditMember: (ChannelParticipantItem) -> Unit,
    onRestrictOrBanMember: (ChannelParticipantItem) -> Unit,
    onOpenFullscreenMedia: (List<ChatMessage>, Int, Long) -> Unit,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDownloadOrOpenFile: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val fullInfo = state.channelFullByPeer[dialog.peer.key]
    val members = state.participantsByChat[dialog.peer.key].orEmpty()
    val sharedMap = state.sharedMediaByChatAndTab[dialog.peer.key].orEmpty()
    val isAdmin = dialog.isCreator || dialog.adminRights != null
    val canSeeMembers = dialog.isGroup || isAdmin || (fullInfo?.canViewParticipants == true)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var activeTab by remember(dialog.peer.key) {
        mutableStateOf(if (canSeeMembers) InfoSectionTab.MEMBERS else InfoSectionTab.MEDIA)
    }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var selectedMemberForAdminActions by remember { mutableStateOf<ChannelParticipantItem?>(null) }

    LaunchedEffect(dialog.peer.key) {
        onLoadFullInfo()
        if (canSeeMembers) {
            onLoadMembers()
        } else {
            onLoadSharedMedia(SharedMediaTab.MEDIA)
        }
    }

    LaunchedEffect(dialog.peer.key, activeTab) {
        when (activeTab) {
            InfoSectionTab.MEMBERS -> onLoadMembers()
            InfoSectionTab.MEDIA -> onLoadSharedMedia(SharedMediaTab.MEDIA)
            InfoSectionTab.FILES -> onLoadSharedMedia(SharedMediaTab.FILES)
            InfoSectionTab.AUDIO -> onLoadSharedMedia(SharedMediaTab.AUDIO)
            InfoSectionTab.LINKS -> onLoadSharedMedia(SharedMediaTab.LINKS)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .widthIn(max = 540.dp)
                .heightIn(max = 760.dp)
                .testTag("channel_group_info_sheet"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (dialog.isBroadcastChannel) strings.channelInfoTitle else strings.groupInfoTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("info_sheet_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.closeButtonDesc)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    contentPadding = PaddingValues(bottom = 18.dp),
                ) {
                    // Header Avatar + Name + Quick Actions
                    item(key = "info_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PeerAvatar(
                                    title = dialog.title,
                                    initials = dialog.initials,
                                    colorIndex = dialog.avatarColorIndex,
                                    bitmap = dialog.photoId?.let { state.avatarBitmaps["${dialog.peer.key}_$it"] },
                                    size = 62.dp,
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = dialog.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (dialog.isVerified) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            VerifiedBadge(size = 18.dp)
                                        }
                                    }
                                    val count = fullInfo?.participantsCount ?: dialog.participantsCount
                                    if (count != null && count > 0) {
                                        val label = if (dialog.isBroadcastChannel) {
                                            String.format(strings.statusSubscribersCount, count)
                                        } else {
                                            String.format(strings.statusMembersCount, count)
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TelegramBlue,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onToggleMute,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("info_mute_button"),
                                ) {
                                    Icon(
                                        imageVector = if (dialog.muted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (dialog.muted) strings.actionUnmute else strings.actionMute)
                                }
                                if (dialog.peer.kind == PeerKind.CHANNEL && !dialog.left) {
                                    OutlinedButton(
                                        onClick = { showLeaveConfirm = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("info_leave_channel_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.leaveChannelButton,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Description & Link
                    val aboutText = fullInfo?.about.orEmpty()
                    val shareLink = dialog.username?.let { "https://t.me/$it" }
                        ?: fullInfo?.exportedInviteLink
                    if (aboutText.isNotBlank() || !shareLink.isNullOrBlank()) {
                        item(key = "info_about_link") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (aboutText.isNotBlank()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = strings.descriptionSectionLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TelegramBlue,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = aboutText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    if (!shareLink.isNullOrBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    clipboard.setText(AnnotatedString(shareLink))
                                                    onCopyFeedback()
                                                }
                                                .padding(vertical = 4.dp)
                                                .testTag("info_copy_link_row"),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = strings.channelInviteLinkLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TelegramBlue,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    text = shareLink,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = strings.copyInviteLinkButton,
                                                tint = TelegramBlue,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Admin Management Section
                    if (isAdmin) {
                        item(key = "info_admin_controls") {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            ) {
                                Column {
                                    InfoSettingRow(
                                        icon = Icons.Rounded.AdminPanelSettings,
                                        title = strings.administratorsTitle,
                                        trailingValue = fullInfo?.adminsCount?.toString(),
                                        testTag = "info_open_admins",
                                        onClick = onOpenAdmins,
                                    )
                                    if (dialog.peer.kind == PeerKind.CHANNEL) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        InfoSettingRow(
                                            icon = Icons.Rounded.Block,
                                            title = strings.bannedUsersTitle,
                                            trailingValue = fullInfo?.bannedCount?.toString(),
                                            testTag = "info_open_banned",
                                            onClick = onOpenBannedUsers,
                                        )
                                    }
                                    if (dialog.isGroup) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        InfoSettingRow(
                                            icon = Icons.Rounded.AddModerator,
                                            title = strings.defaultPermissionsTitle,
                                            trailingValue = null,
                                            testTag = "info_open_default_permissions",
                                            onClick = onOpenDefaultPermissions,
                                        )
                                    }
                                    if (dialog.isSupergroup) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        InfoSettingRow(
                                            icon = Icons.Rounded.Timer,
                                            title = strings.slowModeTitle,
                                            trailingValue = formatSlowModeLabel(fullInfo?.slowmodeSeconds ?: 0, strings),
                                            testTag = "info_open_slow_mode",
                                            onClick = onOpenSlowMode,
                                        )
                                    }
                                    if (dialog.peer.kind == PeerKind.CHANNEL) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        InfoSettingRow(
                                            icon = Icons.Rounded.History,
                                            title = strings.adminLogTitle,
                                            trailingValue = null,
                                            testTag = "info_open_admin_log",
                                            onClick = onOpenAdminLog,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tabs Row (Members/Subscribers + Media/Files/Audio/Links)
                    item(key = "info_tabs") {
                        val tabs = buildList {
                            if (canSeeMembers) add(InfoSectionTab.MEMBERS)
                            add(InfoSectionTab.MEDIA)
                            add(InfoSectionTab.FILES)
                            add(InfoSectionTab.AUDIO)
                            add(InfoSectionTab.LINKS)
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(tabs) { tab ->
                                val selected = activeTab == tab
                                val label = when (tab) {
                                    InfoSectionTab.MEMBERS -> if (dialog.isBroadcastChannel) {
                                        strings.subscribersTabLabel
                                    } else {
                                        strings.membersTabLabel
                                    }
                                    InfoSectionTab.MEDIA -> strings.sharedMediaTabLabel
                                    InfoSectionTab.FILES -> strings.sharedFilesTabLabel
                                    InfoSectionTab.AUDIO -> strings.sharedAudioTabLabel
                                    InfoSectionTab.LINKS -> strings.sharedLinksTabLabel
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) TelegramBlue else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { activeTab = tab }
                                        .testTag("info_tab_${tab.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    // Active Tab Content
                    when (activeTab) {
                        InfoSectionTab.MEMBERS -> {
                            if (state.isLoadingParticipants && members.isEmpty()) {
                                item(key = "loading_members") {
                                    LoadingCenteredRow()
                                }
                            } else if (members.isEmpty()) {
                                item(key = "empty_members") {
                                    EmptyTabMessage(strings.noSharedItemsLabel)
                                }
                            } else {
                                items(members, key = { "member_${it.user.id}" }) { participant ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = isAdmin && participant.role != ParticipantRole.CREATOR) {
                                                selectedMemberForAdminActions = participant
                                            }
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PeerAvatar(
                                            title = participant.user.displayName,
                                            initials = participant.user.initials,
                                            colorIndex = avatarColorIndexFor(participant.user.id),
                                            bitmap = participant.user.photoId?.let { state.avatarBitmaps["u_${participant.user.id}_$it"] },
                                            size = 42.dp,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = participant.user.displayName,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            participant.user.username?.let { handle ->
                                                Text(
                                                    text = "@$handle",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        if (participant.role == ParticipantRole.CREATOR || participant.role == ParticipantRole.ADMIN) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = TelegramBlue.copy(alpha = 0.14f),
                                            ) {
                                                Text(
                                                    text = if (participant.role == ParticipantRole.CREATOR) {
                                                        strings.ownerBadgeLabel
                                                    } else {
                                                        participant.rank?.takeIf { it.isNotBlank() } ?: strings.adminBadgeLabel
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TelegramBlue,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        InfoSectionTab.MEDIA -> {
                            val list = sharedMap[SharedMediaTab.MEDIA].orEmpty()
                            if (state.isLoadingSharedMedia && list.isEmpty()) {
                                item(key = "loading_media") { LoadingCenteredRow() }
                            } else if (list.isEmpty()) {
                                item(key = "empty_media") { EmptyTabMessage(strings.noSharedItemsLabel) }
                            } else {
                                val rows = list.chunked(3)
                                items(rows.size, key = { "media_row_$it" }) { rowIdx ->
                                    val rowItems = rows[rowIdx]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        rowItems.forEach { msg ->
                                            val photoRef = msg.media?.photoRef
                                            val docRef = msg.media?.documentRef
                                            val bmp = when {
                                                photoRef != null -> state.photoBitmaps[photoRef.cacheKey] ?: state.blurredThumbs[photoRef.cacheKey]
                                                docRef != null -> {
                                                    val tk = docRef.thumbCacheKey ?: "doc_local_thumb_${docRef.id}"
                                                    state.photoBitmaps[tk] ?: state.blurredThumbs[tk]
                                                }
                                                else -> null
                                            }
                                            LaunchedEffect(msg.id) {
                                                if (photoRef != null) onRequestPhotoMedia(photoRef)
                                                else if (docRef != null) onRequestDocumentThumbnail(docRef, docRef.thumbType)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                                    .clickable {
                                                        val idx = list.indexOfFirst { it.id == msg.id }.coerceAtLeast(0)
                                                        onOpenFullscreenMedia(list, idx, 0L)
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = msg.previewSummary(),
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PhotoLibrary,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                if (msg.media?.kind == MediaKind.VIDEO) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(RoundedCornerShape(15.dp))
                                                            .background(Color.Black.copy(alpha = 0.55f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.PlayArrow,
                                                            contentDescription = strings.mediaVideo,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        InfoSectionTab.FILES -> {
                            val list = sharedMap[SharedMediaTab.FILES].orEmpty()
                            if (state.isLoadingSharedMedia && list.isEmpty()) {
                                item(key = "loading_files") { LoadingCenteredRow() }
                            } else if (list.isEmpty()) {
                                item(key = "empty_files") { EmptyTabMessage(strings.noSharedItemsLabel) }
                            } else {
                                items(list, key = { "file_${it.id}" }) { msg ->
                                    val doc = msg.media?.documentRef
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = doc != null) {
                                                if (doc != null) {
                                                    onDownloadOrOpenFile(doc, msg.media.title, msg.media.mimeType, msg.media.fileSizeBytes)
                                                }
                                            }
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = strings.mediaFile,
                                            tint = TelegramBlue,
                                            modifier = Modifier.size(26.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = msg.media?.title ?: strings.mediaFile,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = listOfNotNull(
                                                msg.media?.fileSizeBytes?.takeIf { it > 0L }?.let(::formatMediaByteSize),
                                                formatDialogTime(msg.date).takeIf { it.isNotBlank() },
                                            ).joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        InfoSectionTab.AUDIO -> {
                            val list = sharedMap[SharedMediaTab.AUDIO].orEmpty()
                            if (state.isLoadingSharedMedia && list.isEmpty()) {
                                item(key = "loading_audio") { LoadingCenteredRow() }
                            } else if (list.isEmpty()) {
                                item(key = "empty_audio") { EmptyTabMessage(strings.noSharedItemsLabel) }
                            } else {
                                items(list, key = { "audio_${it.id}" }) { msg ->
                                    val doc = msg.media?.documentRef
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = doc != null) {
                                                if (doc != null) {
                                                    onDownloadOrOpenFile(doc, msg.media.title, msg.media.mimeType, msg.media.fileSizeBytes)
                                                }
                                            }
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Audiotrack,
                                            contentDescription = strings.mediaAudio,
                                            tint = TelegramBlue,
                                            modifier = Modifier.size(26.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = msg.media?.title ?: strings.mediaAudio,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            msg.media?.durationSeconds?.let { sec ->
                                                Text(
                                                    text = String.format("%d:%02d", sec / 60, sec % 60),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        InfoSectionTab.LINKS -> {
                            val list = sharedMap[SharedMediaTab.LINKS].orEmpty()
                            if (state.isLoadingSharedMedia && list.isEmpty()) {
                                item(key = "loading_links") { LoadingCenteredRow() }
                            } else if (list.isEmpty()) {
                                item(key = "empty_links") { EmptyTabMessage(strings.noSharedItemsLabel) }
                            } else {
                                items(list, key = { "link_${it.id}" }) { msg ->
                                    val url = msg.media?.webPage?.url ?: extractFirstMessageUrl(msg.text, msg.entities)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !url.isNullOrBlank()) {
                                                if (!url.isNullOrBlank()) openSafeHttpUrl(context, url)
                                            }
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = strings.openLinkDesc,
                                            tint = TelegramBlue,
                                            modifier = Modifier.size(24.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = msg.media?.webPage?.title ?: url ?: msg.previewSummary(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (!url.isNullOrBlank()) {
                                                Text(
                                                    text = url,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TelegramBlue,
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
            }
        }
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text(strings.leaveChannelButton) },
            text = { Text(String.format(strings.leaveChannelConfirmBody, dialog.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveConfirm = false
                        onDismiss()
                        onLeaveChannel()
                    },
                    modifier = Modifier.testTag("confirm_leave_channel_button"),
                ) {
                    Text(strings.leaveChannelButton, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }

    selectedMemberForAdminActions?.let { target ->
        AlertDialog(
            onDismissRequest = { selectedMemberForAdminActions = null },
            title = { Text(target.user.displayName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            selectedMemberForAdminActions = null
                            onPromoteOrEditMember(target)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(strings.editAdminRightsTitle)
                    }
                    if (dialog.peer.kind == PeerKind.CHANNEL) {
                        OutlinedButton(
                            onClick = {
                                selectedMemberForAdminActions = null
                                onRestrictOrBanMember(target)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(strings.restrictUserTitle, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMemberForAdminActions = null }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }
}

@Composable
private fun InfoSettingRow(
    icon: ImageVector,
    title: String,
    trailingValue: String?,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = TelegramBlue,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodyMedium,
                color = TelegramBlue,
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LoadingCenteredRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            strokeWidth = 2.5.dp,
            color = TelegramBlue,
        )
    }
}

@Composable
private fun EmptyTabMessage(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
