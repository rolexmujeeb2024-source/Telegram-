package com.example.ui.messenger

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.DialogItem
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TelegramBlue
import kotlinx.coroutines.delay

@Composable
fun NewChannelModal(
    strings: AFgramStrings,
    isSubmitting: Boolean,
    isCheckingUsername: Boolean,
    usernameAvailable: Boolean?,
    decodeLocalPreview: suspend (Uri) -> Bitmap?,
    onCheckUsername: (String) -> Unit,
    onResetUsernameCheck: () -> Unit,
    onCreateChannel: (
        title: String,
        description: String,
        photoUri: Uri?,
        isPublic: Boolean,
        publicUsername: String,
        onCreated: (DialogItem, String?) -> Unit,
    ) -> Unit,
    onCopyFeedback: () -> Unit,
    onDismiss: () -> Unit,
) {
    var step by remember { mutableIntStateOf(1) } // 1 = info, 2 = public/private, 3 = private link ready
    var channelName by remember { mutableStateOf("") }
    var channelDescription by remember { mutableStateOf("") }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isPublic by remember { mutableStateOf(true) }
    var usernameInput by remember { mutableStateOf("") }
    var createdInviteLink by remember { mutableStateOf<String?>(null) }

    val clipboard = LocalClipboardManager.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
        }
    }

    LaunchedEffect(selectedPhotoUri) {
        photoBitmap = selectedPhotoUri?.let { decodeLocalPreview(it) }
    }

    LaunchedEffect(step, isPublic, usernameInput) {
        if (step == 2 && isPublic) {
            val clean = usernameInput.trim().removePrefix("@")
            if (clean.length >= 5) {
                delay(420L)
                onCheckUsername(clean)
            } else {
                onResetUsernameCheck()
            }
        } else {
            onResetUsernameCheck()
        }
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 460.dp)
                .testTag("new_channel_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step == 2 && !isSubmitting) {
                        IconButton(
                            onClick = { step = 1 },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("new_channel_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backButton,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(TelegramBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = TelegramBlue,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (step == 1) strings.newChannelTitle else strings.channelSetupStep2Title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { if (!isSubmitting) onDismiss() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("new_channel_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeButtonDesc,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                when (step) {
                    1 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // Photo picker + Channel name
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(TelegramBlue.copy(alpha = 0.14f))
                                        .clickable {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        }
                                        .testTag("new_channel_photo_picker"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val bmp = photoBitmap
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = strings.channelAddPhotoLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = strings.channelAddPhotoLabel,
                                            tint = TelegramBlue,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = channelName,
                                    onValueChange = { if (it.length <= 128) channelName = it },
                                    label = { Text(strings.channelNameLabel) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_channel_name_input"),
                                )
                            }

                            OutlinedTextField(
                                value = channelDescription,
                                onValueChange = { if (it.length <= 255) channelDescription = it },
                                label = { Text(strings.channelDescriptionLabel) },
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_channel_description_input"),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("new_channel_cancel_button"),
                                ) {
                                    Text(strings.cancelButton)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { step = 2 },
                                    enabled = channelName.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                                    modifier = Modifier.testTag("new_channel_next_button"),
                                ) {
                                    Text(strings.nextButton)
                                }
                            }
                        }
                    }

                    2 -> {
                        val cleanUsername = usernameInput.trim().removePrefix("@")
                        val canCreate = if (isPublic) {
                            cleanUsername.length >= 5 && usernameAvailable == true && !isCheckingUsername
                        } else {
                            true
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ChannelTypeOptionRow(
                                selected = isPublic,
                                icon = Icons.Rounded.Public,
                                title = strings.channelTypePublic,
                                subtitle = strings.channelTypePublicDesc,
                                testTag = "channel_type_public_option",
                                onClick = { if (!isSubmitting) isPublic = true },
                            )
                            ChannelTypeOptionRow(
                                selected = !isPublic,
                                icon = Icons.Rounded.Lock,
                                title = strings.channelTypePrivate,
                                subtitle = strings.channelTypePrivateDesc,
                                testTag = "channel_type_private_option",
                                onClick = { if (!isSubmitting) isPublic = false },
                            )

                            if (isPublic) {
                                OutlinedTextField(
                                    value = usernameInput,
                                    onValueChange = { raw ->
                                        val sanitized = raw.removePrefix("@").filter {
                                            it.isLetterOrDigit() || it == '_'
                                        }
                                        usernameInput = sanitized
                                    },
                                    enabled = !isSubmitting,
                                    label = { Text(strings.channelUsernameLabel) },
                                    prefix = { Text("t.me/") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("new_channel_username_input"),
                                )

                                if (cleanUsername.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    ) {
                                        when {
                                            isCheckingUsername -> {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = TelegramBlue,
                                                )
                                                Text(
                                                    text = strings.channelUsernameChecking,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            cleanUsername.length < 5 -> {
                                                Icon(
                                                    imageVector = Icons.Rounded.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = strings.errUsernameInvalid,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                            usernameAvailable == true -> {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = SuccessGreen,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = String.format(strings.channelUsernameAvailable, cleanUsername),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = SuccessGreen,
                                                )
                                            }
                                            usernameAvailable == false -> {
                                                Icon(
                                                    imageVector = Icons.Rounded.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = strings.errUsernameOccupied,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    onCreateChannel(
                                        channelName,
                                        channelDescription,
                                        selectedPhotoUri,
                                        isPublic,
                                        cleanUsername,
                                    ) { _, exportedLink ->
                                        if (!isPublic && !exportedLink.isNullOrBlank()) {
                                            createdInviteLink = exportedLink
                                            step = 3
                                        } else {
                                            onDismiss()
                                        }
                                    }
                                },
                                enabled = canCreate && !isSubmitting,
                                colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_channel_confirm_button"),
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(strings.creatingChannelLabel)
                                } else {
                                    Text(strings.createChannelButton)
                                }
                            }
                        }
                    }

                    else -> {
                        val invite = createdInviteLink.orEmpty()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = strings.channelInviteLinkLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = TelegramBlue,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = invite,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(invite))
                                        onCopyFeedback()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("copy_new_channel_invite_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = strings.copyInviteLinkButton,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.copyInviteLinkButton)
                                }
                                Button(
                                    onClick = onDismiss,
                                    colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("done_new_channel_button"),
                                ) {
                                    Text(strings.createChannelButton)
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
private fun ChannelTypeOptionRow(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) TelegramBlue else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp),
            )
            .background(if (selected) TelegramBlue.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (selected) TelegramBlue else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RadioButton(
            selected = selected,
            onClick = onClick,
        )
    }
}

@Composable
fun JoinChannelDialog(
    strings: AFgramStrings,
    isJoining: Boolean,
    onJoin: (String, onDone: () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isJoining) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = TelegramBlue,
                )
                Text(strings.joinChannelTitle)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    enabled = !isJoining,
                    label = { Text(strings.joinChannelTitle) },
                    placeholder = { Text(strings.joinChannelHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_channel_input"),
                )
                Text(
                    text = strings.joinChannelHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(input, onDismiss) },
                enabled = input.isNotBlank() && !isJoining,
                colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                modifier = Modifier.testTag("join_channel_confirm_button"),
            ) {
                if (isJoining) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(strings.joinChannelButton)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (!isJoining) onDismiss() },
                enabled = !isJoining,
                modifier = Modifier.testTag("join_channel_cancel_button"),
            ) {
                Text(strings.cancelButton)
            }
        },
    )
}
