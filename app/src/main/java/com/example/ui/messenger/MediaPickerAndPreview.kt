package com.example.ui.messenger

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.DraftAttachmentItem
import com.example.services.telegram.DraftAttachmentKind
import com.example.services.telegram.UploadProgressItem
import com.example.services.telegram.UploadTaskStatus
import com.example.ui.theme.TelegramBlue
import java.util.Locale

@Composable
fun AttachMediaDropdownMenu(
    expanded: Boolean,
    strings: AFgramStrings,
    onDismiss: () -> Unit,
    onPickPhotoOrVideo: () -> Unit,
    onPickFile: () -> Unit,
    onCreatePoll: (() -> Unit)? = null,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("attach_menu_dropdown"),
    ) {
        DropdownMenuItem(
            text = { Text(strings.attachPhotoOrVideo) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = strings.attachPhotoOrVideo,
                    tint = TelegramBlue,
                )
            },
            onClick = {
                onDismiss()
                onPickPhotoOrVideo()
            },
            modifier = Modifier.testTag("attach_menu_photo_video"),
        )
        DropdownMenuItem(
            text = { Text(strings.attachFile) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.AttachFile,
                    contentDescription = strings.attachFile,
                    tint = TelegramBlue,
                )
            },
            onClick = {
                onDismiss()
                onPickFile()
            },
            modifier = Modifier.testTag("attach_menu_file"),
        )
        if (onCreatePoll != null) {
            DropdownMenuItem(
                text = { Text(strings.attachPoll) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Poll,
                        contentDescription = strings.attachPoll,
                        tint = TelegramBlue,
                    )
                },
                onClick = {
                    onDismiss()
                    onCreatePoll()
                },
                modifier = Modifier.testTag("attach_menu_poll"),
            )
        }
    }
}

@Composable
fun SendMediaPreviewModal(
    items: List<DraftAttachmentItem>,
    strings: AFgramStrings,
    decodeThumbnail: suspend (Uri) -> Bitmap?,
    onRemoveItem: (String) -> Unit,
    onDismiss: () -> Unit,
    onSend: (caption: String, sendAsFile: Boolean) -> Unit,
) {
    if (items.isEmpty()) return

    var caption by remember { mutableStateOf("") }
    var sendAsFile by remember(items.size) {
        mutableStateOf(items.none { it.kind == DraftAttachmentKind.PHOTO || it.kind == DraftAttachmentKind.VIDEO })
    }
    val hasMediaCandidate = items.any { it.kind == DraftAttachmentKind.PHOTO || it.kind == DraftAttachmentKind.VIDEO }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 480.dp)
                .testTag("send_media_preview_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.previewModalTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("preview_modal_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeButtonDesc,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Thumbnails Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(items, key = { it.localId }) { item ->
                        PreviewThumbnailCard(
                            item = item,
                            strings = strings,
                            decodeThumbnail = decodeThumbnail,
                            onRemove = { onRemoveItem(item.localId) },
                        )
                    }
                }

                // "Send as file" toggle (for photos or videos)
                if (hasMediaCandidate) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.previewSendAsFile,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = sendAsFile,
                            onCheckedChange = { sendAsFile = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = TelegramBlue),
                            modifier = Modifier.testTag("preview_send_as_file_switch"),
                        )
                    }
                }

                // Caption input
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = { Text(strings.previewAddCaptionHint) },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .heightIn(min = 52.dp)
                        .testTag("preview_caption_input"),
                )

                // Action Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("preview_cancel_button"),
                    ) {
                        Text(strings.cancelButton)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSend(caption.trim(), sendAsFile) },
                        colors = ButtonDefaults.buttonColors(containerColor = TelegramBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("preview_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(String.format(Locale.US, strings.previewSendItemsButton, items.size))
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewThumbnailCard(
    item: DraftAttachmentItem,
    strings: AFgramStrings,
    decodeThumbnail: suspend (Uri) -> Bitmap?,
    onRemove: () -> Unit,
) {
    var thumbBitmap by remember(item.localId) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.localId) {
        if (item.mimeType.startsWith("image/", ignoreCase = true) ||
            item.mimeType.startsWith("video/", ignoreCase = true)
        ) {
            thumbBitmap = decodeThumbnail(item.uri)
        }
    }

    Box(
        modifier = Modifier
            .width(126.dp)
            .height(144.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        val bmp = thumbBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(TelegramBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                        contentDescription = null,
                        tint = TelegramBlue,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Video duration badge (top-start)
        if (item.kind == DraftAttachmentKind.VIDEO) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.66f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                    if (item.durationSeconds > 0) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = formatDurationMmSs(item.durationSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Size pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.62f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
        ) {
            Text(
                text = formatReadableSize(item.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        // Remove button (minimum touch target respected via Box container)
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .testTag("preview_remove_${item.localId}"),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.previewRemoveItemDesc,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun ActiveUploadProgressStrip(
    tasks: List<UploadProgressItem>,
    strings: AFgramStrings,
    onCancelUpload: (String) -> Unit,
    onRetryUpload: (String) -> Unit = {},
    onDismissFailedUpload: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val visible = tasks.filter {
        it.status == UploadTaskStatus.QUEUED ||
            it.status == UploadTaskStatus.UPLOADING ||
            it.status == UploadTaskStatus.FAILED
    }
    if (visible.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        visible.forEach { task ->
            if (task.status == UploadTaskStatus.FAILED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("failed_upload_${task.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = task.errorMessage ?: strings.uploadFailedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (task.canRetry) {
                        TextButton(
                            onClick = { onRetryUpload(task.id) },
                            modifier = Modifier.testTag("retry_upload_${task.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = TelegramBlue,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.retryButton, color = TelegramBlue)
                        }
                    }
                    IconButton(
                        onClick = { onDismissFailedUpload(task.id) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dismiss_failed_upload_${task.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeButtonDesc,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                val pct = (task.progress * 100).toInt().coerceIn(0, 100)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(30.dp)) {
                        CircularProgressIndicator(
                            progress = { task.progress.coerceIn(0.05f, 1f) },
                            strokeWidth = 2.5.dp,
                            color = TelegramBlue,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LinearProgressIndicator(
                            progress = { task.progress.coerceIn(0f, 1f) },
                            color = TelegramBlue,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 3.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = String.format(Locale.US, strings.uploadingProgressLabel, pct),
                        style = MaterialTheme.typography.labelSmall,
                        color = TelegramBlue,
                    )
                    IconButton(
                        onClick = { onCancelUpload(task.id) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cancel_upload_${task.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.cancelButton,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun formatDurationMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

private fun formatReadableSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024f * 1024f * 1024f))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
    else -> "$bytes B"
}
