package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddModerator
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.AdminLogEventItem
import com.example.services.telegram.CachedUser
import com.example.services.telegram.ChannelParticipantItem
import com.example.services.telegram.ChatAdminRights
import com.example.services.telegram.ChatBannedRights
import com.example.services.telegram.DialogItem
import com.example.services.telegram.ParticipantRole
import com.example.services.telegram.avatarColorIndexFor
import com.example.ui.theme.TelegramBlue

@Composable
fun AdminListModal(
    dialog: DialogItem,
    admins: List<ChannelParticipantItem>,
    members: List<ChannelParticipantItem>,
    isLoading: Boolean,
    avatarBitmaps: Map<String, Bitmap>,
    strings: AFgramStrings,
    onLoadAdmins: () -> Unit,
    onLoadMembers: () -> Unit,
    onSaveAdmin: (CachedUser, ChatAdminRights, String) -> Unit,
    onRemoveAdmin: (CachedUser) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(dialog.peer.key) {
        onLoadAdmins()
        onLoadMembers()
    }

    var editingTarget by remember { mutableStateOf<ChannelParticipantItem?>(null) }
    var showAddAdminPicker by remember { mutableStateOf(false) }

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
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 500.dp)
                .heightIn(max = 680.dp)
                .testTag("admin_list_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModalTitleBar(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = strings.administratorsTitle,
                    closeDesc = strings.closeButtonDesc,
                    onClose = onDismiss,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (dialog.isCreator || dialog.adminRights?.addAdmins == true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAddAdminPicker = true }
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                            .testTag("add_admin_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = strings.addAdminButton,
                            tint = TelegramBlue,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = strings.addAdminButton,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TelegramBlue,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                if (isLoading && admins.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = TelegramBlue)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        items(admins, key = { it.user.id }) { item ->
                            val isOwner = item.role == ParticipantRole.CREATOR
                            val canEdit = !isOwner && (dialog.isCreator || item.canEditAdmin || dialog.adminRights?.addAdmins == true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = canEdit) { editingTarget = item }
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                                    .testTag("admin_row_${item.user.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PeerAvatar(
                                    title = item.user.displayName,
                                    initials = item.user.initials,
                                    colorIndex = avatarColorIndexFor(item.user.id),
                                    bitmap = item.user.photoId?.let { avatarBitmaps["u_${item.user.id}_$it"] },
                                    size = 42.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.user.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = item.user.username?.let { "@$it" }
                                        ?: item.rank?.takeIf { it.isNotBlank() }
                                        ?: strings.adminBadgeLabel
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isOwner) TelegramBlue.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Text(
                                        text = if (isOwner) strings.ownerBadgeLabel else (item.rank?.takeIf { it.isNotBlank() } ?: strings.adminBadgeLabel),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isOwner) TelegramBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddAdminPicker) {
        val adminIds = admins.map { it.user.id }.toSet()
        val candidates = members.filterNot { it.user.id in adminIds }
        MemberPickerDialog(
            title = strings.addAdminButton,
            candidates = candidates,
            avatarBitmaps = avatarBitmaps,
            strings = strings,
            onPickUser = { picked ->
                showAddAdminPicker = false
                editingTarget = ChannelParticipantItem(
                    user = picked.user,
                    role = ParticipantRole.ADMIN,
                    adminRights = ChatAdminRights.defaultForNewAdmin(isChannel = dialog.isBroadcastChannel),
                    canEditAdmin = true,
                )
            },
            onDismiss = { showAddAdminPicker = false },
        )
    }

    editingTarget?.let { target ->
        AdminPermissionsEditorModal(
            dialog = dialog,
            participant = target,
            strings = strings,
            onSave = { rights, rank ->
                editingTarget = null
                onSaveAdmin(target.user, rights, rank)
            },
            onRemoveAdmin = {
                editingTarget = null
                onRemoveAdmin(target.user)
            },
            onDismiss = { editingTarget = null },
        )
    }
}

@Composable
fun AdminPermissionsEditorModal(
    dialog: DialogItem,
    participant: ChannelParticipantItem,
    strings: AFgramStrings,
    onSave: (ChatAdminRights, String) -> Unit,
    onRemoveAdmin: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isChannelOrSupergroup = dialog.peer.kind == com.example.services.telegram.PeerKind.CHANNEL
    val initial = participant.adminRights ?: ChatAdminRights.defaultForNewAdmin(dialog.isBroadcastChannel)
    var rights by remember(participant.user.id) { mutableStateOf(initial) }
    var rank by remember(participant.user.id) { mutableStateOf(participant.rank.orEmpty()) }
    var basicAdminEnabled by remember(participant.user.id) {
        mutableStateOf(participant.role == ParticipantRole.ADMIN || initial.hasAnyRight)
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
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .heightIn(max = 720.dp)
                .testTag("admin_permissions_editor_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModalTitleBar(
                    icon = Icons.Rounded.Shield,
                    title = "${strings.editAdminRightsTitle} • ${participant.user.displayName}",
                    closeDesc = strings.closeButtonDesc,
                    onClose = onDismiss,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isChannelOrSupergroup) {
                        PermissionSwitchRow(strings.permChangeInfo, rights.changeInfo) {
                            rights = rights.copy(changeInfo = it)
                        }
                        if (dialog.isBroadcastChannel) {
                            PermissionSwitchRow(strings.permPostMessages, rights.postMessages) {
                                rights = rights.copy(postMessages = it)
                            }
                            PermissionSwitchRow(strings.permEditMessages, rights.editMessages) {
                                rights = rights.copy(editMessages = it)
                            }
                        }
                        PermissionSwitchRow(strings.permDeleteMessages, rights.deleteMessages) {
                            rights = rights.copy(deleteMessages = it)
                        }
                        PermissionSwitchRow(strings.permBanUsers, rights.banUsers) {
                            rights = rights.copy(banUsers = it)
                        }
                        PermissionSwitchRow(strings.permInviteUsers, rights.inviteUsers) {
                            rights = rights.copy(inviteUsers = it)
                        }
                        if (!dialog.isBroadcastChannel) {
                            PermissionSwitchRow(strings.permPinMessages, rights.pinMessages) {
                                rights = rights.copy(pinMessages = it)
                            }
                        }
                        PermissionSwitchRow(strings.permManageCall, rights.manageCall) {
                            rights = rights.copy(manageCall = it)
                        }
                        PermissionSwitchRow(strings.permAddAdmins, rights.addAdmins) {
                            rights = rights.copy(addAdmins = it)
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = rank,
                            onValueChange = { if (it.length <= 16) rank = it },
                            label = { Text(strings.adminRankLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_rank_input"),
                        )
                    } else {
                        PermissionSwitchRow(strings.adminBadgeLabel, basicAdminEnabled) {
                            basicAdminEnabled = it
                        }
                    }

                    if (participant.role == ParticipantRole.ADMIN) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onRemoveAdmin,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("remove_admin_button"),
                        ) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.removeAdminButton)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancelButton)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isChannelOrSupergroup) {
                                onSave(rights, rank.trim())
                            } else {
                                onSave(
                                    if (basicAdminEnabled) ChatAdminRights.defaultForNewAdmin(false) else ChatAdminRights(),
                                    "",
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_admin_rights_button"),
                    ) {
                        Text(strings.saveChangesButton)
                    }
                }
            }
        }
    }
}

@Composable
fun BannedUsersModal(
    dialog: DialogItem,
    banned: List<ChannelParticipantItem>,
    members: List<ChannelParticipantItem>,
    isLoading: Boolean,
    avatarBitmaps: Map<String, Bitmap>,
    strings: AFgramStrings,
    onLoadBanned: () -> Unit,
    onLoadMembers: () -> Unit,
    onEditBanned: (CachedUser, ChatBannedRights) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(dialog.peer.key) {
        onLoadBanned()
        onLoadMembers()
    }

    var restrictTarget by remember { mutableStateOf<ChannelParticipantItem?>(null) }
    var showBanMemberPicker by remember { mutableStateOf(false) }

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
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 500.dp)
                .heightIn(max = 680.dp)
                .testTag("banned_users_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModalTitleBar(
                    icon = Icons.Rounded.Block,
                    title = strings.bannedUsersTitle,
                    closeDesc = strings.closeButtonDesc,
                    onClose = onDismiss,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBanMemberPicker = true }
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .testTag("ban_user_picker_button"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = strings.banUserAction,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = strings.banUserAction,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                when {
                    isLoading && banned.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = TelegramBlue)
                        }
                    }
                    banned.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = strings.noBannedUsersLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            contentPadding = PaddingValues(vertical = 6.dp),
                        ) {
                            items(banned, key = { it.user.id }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { restrictTarget = item }
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                        .testTag("banned_row_${item.user.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PeerAvatar(
                                        title = item.user.displayName,
                                        initials = item.user.initials,
                                        colorIndex = avatarColorIndexFor(item.user.id),
                                        bitmap = item.user.photoId?.let { avatarBitmaps["u_${item.user.id}_$it"] },
                                        size = 42.dp,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.user.displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val isFullBan = item.bannedRights?.viewMessagesDenied == true ||
                                            item.role == ParticipantRole.BANNED
                                        Text(
                                            text = if (isFullBan) strings.banUserAction else strings.restrictUserTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    TextButton(
                                        onClick = { onEditBanned(item.user, ChatBannedRights.unban()) },
                                        modifier = Modifier.testTag("unban_user_${item.user.id}"),
                                    ) {
                                        Text(strings.unbanUserButton, color = TelegramBlue)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBanMemberPicker) {
        val candidates = members.filter { it.role == ParticipantRole.MEMBER }
        MemberPickerDialog(
            title = strings.banUserAction,
            candidates = candidates,
            avatarBitmaps = avatarBitmaps,
            strings = strings,
            onPickUser = { picked ->
                showBanMemberPicker = false
                restrictTarget = picked
            },
            onDismiss = { showBanMemberPicker = false },
        )
    }

    restrictTarget?.let { target ->
        RestrictUserModal(
            participant = target,
            strings = strings,
            onSave = { rights ->
                restrictTarget = null
                onEditBanned(target.user, rights)
            },
            onDismiss = { restrictTarget = null },
        )
    }
}

@Composable
fun RestrictUserModal(
    participant: ChannelParticipantItem,
    strings: AFgramStrings,
    onSave: (ChatBannedRights) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = participant.bannedRights ?: ChatBannedRights()
    var fullBan by remember(participant.user.id) { mutableStateOf(initial.viewMessagesDenied) }
    var rights by remember(participant.user.id) { mutableStateOf(initial) }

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
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .heightIn(max = 700.dp)
                .testTag("restrict_user_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModalTitleBar(
                    icon = Icons.Rounded.Block,
                    title = "${strings.restrictUserTitle} • ${participant.user.displayName}",
                    closeDesc = strings.closeButtonDesc,
                    onClose = onDismiss,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PermissionSwitchRow(strings.banUserAction, fullBan) { fullBan = it }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (!fullBan) {
                        PermissionSwitchRow(strings.permSendMessages, !rights.sendMessagesDenied) {
                            rights = rights.copy(sendMessagesDenied = !it)
                        }
                        PermissionSwitchRow(strings.permSendMedia, !rights.sendMediaDenied) {
                            rights = rights.copy(sendMediaDenied = !it)
                        }
                        PermissionSwitchRow(strings.permSendStickersGifs, !rights.sendStickersDenied) {
                            rights = rights.copy(sendStickersDenied = !it, sendGifsDenied = !it)
                        }
                        PermissionSwitchRow(strings.permEmbedLinks, !rights.embedLinksDenied) {
                            rights = rights.copy(embedLinksDenied = !it)
                        }
                        PermissionSwitchRow(strings.permSendPolls, !rights.sendPollsDenied) {
                            rights = rights.copy(sendPollsDenied = !it)
                        }
                        PermissionSwitchRow(strings.permAddMembers, !rights.inviteUsersDenied) {
                            rights = rights.copy(inviteUsersDenied = !it)
                        }
                        PermissionSwitchRow(strings.permPinMessages, !rights.pinMessagesDenied) {
                            rights = rights.copy(pinMessagesDenied = !it)
                        }
                        PermissionSwitchRow(strings.permChangeInfo, !rights.changeInfoDenied) {
                            rights = rights.copy(changeInfoDenied = !it)
                        }
                    }

                    if (participant.role == ParticipantRole.BANNED || participant.role == ParticipantRole.RESTRICTED) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onSave(ChatBannedRights.unban()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.unbanUserButton)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancelButton)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val result = if (fullBan) ChatBannedRights.fullBan() else rights.copy(viewMessagesDenied = false)
                            onSave(result)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (fullBan) MaterialTheme.colorScheme.error else TelegramBlue),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_restrict_user_button"),
                    ) {
                        Text(strings.saveChangesButton)
                    }
                }
            }
        }
    }
}

@Composable
fun DefaultPermissionsModal(
    initialRights: ChatBannedRights?,
    strings: AFgramStrings,
    onSave: (ChatBannedRights) -> Unit,
    onDismiss: () -> Unit,
) {
    var rights by remember(initialRights) { mutableStateOf(initialRights ?: ChatBannedRights()) }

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
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .heightIn(max = 680.dp)
                .testTag("default_permissions_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModalTitleBar(
                    icon = Icons.Rounded.AddModerator,
                    title = strings.defaultPermissionsTitle,
                    closeDesc = strings.closeButtonDesc,
                    onClose = onDismiss,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PermissionSwitchRow(strings.permSendMessages, !rights.sendMessagesDenied) {
                        rights = rights.copy(sendMessagesDenied = !it)
                    }
                    PermissionSwitchRow(strings.permSendMedia, !rights.sendMediaDenied) {
                        rights = rights.copy(sendMediaDenied = !it)
                    }
                    PermissionSwitchRow(strings.permSendStickersGifs, !rights.sendStickersDenied) {
                        rights = rights.copy(sendStickersDenied = !it, sendGifsDenied = !it)
                    }
                    PermissionSwitchRow(strings.permEmbedLinks, !rights.embedLinksDenied) {
                        rights = rights.copy(embedLinksDenied = !it)
                    }
                    PermissionSwitchRow(strings.permSendPolls, !rights.sendPollsDenied) {
                        rights = rights.copy(sendPollsDenied = !it)
                    }
                    PermissionSwitchRow(strings.permAddMembers, !rights.inviteUsersDenied) {
                        rights = rights.copy(inviteUsersDenied = !it)
                    }
                    PermissionSwitchRow(strings.permPinMessages, !rights.pinMessagesDenied) {
                        rights = rights.copy(pinMessagesDenied = !it)
                    }
                    PermissionSwitchRow(strings.permChangeInfo, !rights.changeInfoDenied) {
                        rights = rights.copy(changeInfoDenied = !it)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancelButton)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(rights) },
                        colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_default_permissions_button"),
                    ) {
                        Text(strings.saveChangesButton)
                    }
                }
            }
        }
    }
}

@Composable
fun SlowModePickerDialog(
    currentSeconds: Int,
    strings: AFgramStrings,
    onSelectSeconds: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(0, 10, 30, 60, 300, 900, 3600)
    var selected by remember(currentSeconds) { mutableIntStateOf(currentSeconds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = TelegramBlue)
                Text(strings.slowModeTitle)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { sec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selected = sec }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("slow_mode_option_$sec"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == sec, onClick = { selected = sec })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatSlowModeLabel(sec, strings),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectSeconds(selected) },
                colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                modifier = Modifier.testTag("save_slow_mode_button"),
            ) {
                Text(strings.saveChangesButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelButton)
            }
        },
    )
}

fun formatSlowModeLabel(seconds: Int, strings: AFgramStrings): String = when (seconds) {
    0 -> strings.slowModeOff
    10 -> "10s"
    30 -> "30s"
    60 -> "1m"
    300 -> "5m"
    900 -> "15m"
    3600 -> "1h"
    else -> "${seconds}s"
}

@Composable
fun AdminLogModal(
    dialog: DialogItem,
    events: List<AdminLogEventItem>,
    isLoading: Boolean,
    strings: AFgramStrings,
    onLoadLog: () -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(dialog.peer.key) {
        onLoadLog()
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
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .testTag("admin_log_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModalTitleBar(
                    icon = Icons.Rounded.History,
                    title = strings.adminLogTitle,
                    closeDesc = strings.closeButtonDesc,
                    onClose = onDismiss,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                when {
                    isLoading && events.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = TelegramBlue)
                        }
                    }
                    events.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = strings.noAdminLogEvents,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(events, key = { it.id }) { event ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = event.actorName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TelegramBlue,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = formatDialogTime(event.date),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = event.actionTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (!event.actionDetail.isNullOrBlank()) {
                                            Text(
                                                text = event.actionDetail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 4,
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

@Composable
private fun MemberPickerDialog(
    title: String,
    candidates: List<ChannelParticipantItem>,
    avatarBitmaps: Map<String, Bitmap>,
    strings: AFgramStrings,
    onPickUser: (ChannelParticipantItem) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    text = strings.noChatsInFolder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    items(candidates, key = { it.user.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPickUser(item) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PeerAvatar(
                                title = item.user.displayName,
                                initials = item.user.initials,
                                colorIndex = avatarColorIndexFor(item.user.id),
                                bitmap = item.user.photoId?.let { avatarBitmaps["u_${item.user.id}_$it"] },
                                size = 38.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.user.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                item.user.username?.let { handle ->
                                    Text(
                                        text = "@$handle",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelButton)
            }
        },
    )
}

@Composable
private fun PermissionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = TelegramBlue),
        )
    }
}

@Composable
private fun ModalTitleBar(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    closeDesc: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TelegramBlue,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = closeDesc)
        }
    }
}
