package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.DialogItem
import com.example.services.telegram.DiscussionThreadState
import com.example.services.telegram.MediaKind
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPhotoRef
import com.example.services.telegram.WebPagePreview
import com.example.services.telegram.avatarColorIndexFor
import com.example.services.telegram.computeInitials
import java.io.File
import java.util.Locale

private const val CHANNEL_URL_TAG = "SAFE_URL"

@Composable
fun PinnedMessageTopBar(
    pinnedMessages: List<ChatMessage>,
    strings: AFgramStrings,
    onJumpToMessage: (Int) -> Unit,
    onOpenPinnedList: () -> Unit,
) {
    val latestPinned = pinnedMessages.firstOrNull() ?: return
    val count = pinnedMessages.size
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onJumpToMessage(latestPinned.id) }
            .testTag("pinned_message_top_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (count > 1) {
                            String.format(strings.pinnedCountFormat, count)
                        } else {
                            strings.pinnedMessageLabel
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = latestPinned.previewSummary().ifBlank { strings.pinnedMessageLabel },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onOpenPinnedList,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_pinned_list_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = strings.pinnedMessagesTitle,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinnedMessagesListSheet(
    pinnedMessages: List<ChatMessage>,
    canUnpin: Boolean,
    strings: AFgramStrings,
    onJumpToMessage: (Int) -> Unit,
    onUnpinMessage: (ChatMessage) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(bottom = 24.dp)
                .testTag("pinned_messages_list_sheet"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = String.format(strings.pinnedCountFormat, pinnedMessages.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                items(pinnedMessages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onJumpToMessage(msg.id)
                            }
                            .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                            .testTag("pinned_list_item_${msg.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = msg.previewSummary().ifBlank { strings.pinnedMessageLabel },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatDialogTime(msg.date),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (canUnpin) {
                            IconButton(
                                onClick = { onUnpinMessage(msg) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("unpin_item_${msg.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.actionUnpinMessage,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelPostCard(
    channelDialog: DialogItem,
    channelAvatar: Bitmap?,
    message: ChatMessage,
    hasDiscussionGroup: Boolean,
    isDarkTheme: Boolean,
    strings: AFgramStrings,
    photoBitmaps: Map<String, Bitmap>,
    blurredThumbs: Map<String, Bitmap>,
    mediaTransfers: Map<String, MediaTransferState>,
    audioState: AudioPlaybackUiState,
    webPreviewsByUrl: Map<String, WebPagePreview>,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    onPhotoClick: (ChatMessage, TelegramPhotoRef) -> Unit,
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit,
    onDownloadVideo: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onAutoDownloadLoopMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onVideoFullscreenClick: (ChatMessage, Long) -> Unit,
    onTogglePlayVoiceOrAudio: (Int, TelegramDocumentRef, MediaPlaceholder) -> Unit,
    onSeekAudioFraction: (Float) -> Unit,
    onCycleAudioSpeed: () -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
    onRequestWebPagePreview: (String) -> Unit,
    onDownloadOrOpenFile: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onCancelFileDownload: (String) -> Unit,
    onVotePoll: (ChatMessage, List<ByteArray>) -> Unit,
    onReactionClick: (ChatMessage, String) -> Unit,
    onSharePost: (ChatMessage) -> Unit,
    onOpenComments: (ChatMessage) -> Unit,
    onLongPress: (ChatMessage) -> Unit,
    messageTextSizeSp: Int = 15,
    bubbleCornerRadiusDp: Int = 18,
    searchHighlightQuery: String = "",
    isSearchHighlighted: Boolean = false,
    onStickerClick: (MediaPlaceholder) -> Unit = {},
) {
    if (message.isService) {
        ServiceMessagePill(text = message.text.ifBlank { "Service event" })
        return
    }

    val context = LocalContext.current
    val cardBg = if (isDarkTheme) Color(0xFF182533) else Color.White
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFEAF1F6)
    val metaColor = MaterialTheme.colorScheme.onSurfaceVariant

    val formattedText = remember(message.text, message.entities, isDarkTheme, searchHighlightQuery) {
        buildFormattedMessageText(
            rawText = message.text,
            entities = message.entities,
            linkColor = linkColor,
            codeBg = codeBg,
            highlightQuery = searchHighlightQuery,
            highlightBg = linkColor.copy(alpha = 0.25f),
        )
    }
    val firstTextUrl = remember(message.text, message.entities) {
        extractFirstMessageUrl(message.text, message.entities)
    }
    val resolvedWebPage = message.media?.takeIf { it.kind == MediaKind.WEBPAGE }?.webPage
        ?: firstTextUrl?.let { webPreviewsByUrl[it] }
    androidx.compose.runtime.LaunchedEffect(firstTextUrl, resolvedWebPage) {
        if (firstTextUrl != null && resolvedWebPage == null) {
            onRequestWebPagePreview(firstTextUrl)
        }
    }

    val postShape = RoundedCornerShape(bubbleCornerRadiusDp.coerceIn(4, 24).dp)
    Surface(
        shape = postShape,
        color = if (isSearchHighlighted) androidx.compose.ui.graphics.lerp(cardBg, linkColor, 0.16f) else cardBg,
        shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(postShape)
            .combinedClickable(
                onClick = { onLongPress(message) },
                onLongClick = { onLongPress(message) },
            )
            .testTag("channel_post_card_${message.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // Channel Header row inside post card
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    PeerAvatar(
                        title = channelDialog.title,
                        initials = channelDialog.initials,
                        colorIndex = channelDialog.avatarColorIndex,
                        bitmap = channelAvatar,
                        size = 28.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = channelDialog.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!message.postAuthor.isNullOrBlank()) {
                        Text(
                            text = message.postAuthor,
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Media / Poll / Audio / Document
                message.media?.let { media ->
                    BubbleMediaSection(
                        messageId = message.id,
                        media = media,
                        isOutgoing = false,
                        photoBitmaps = photoBitmaps,
                        blurredThumbs = blurredThumbs,
                        mediaTransfers = mediaTransfers,
                        audioState = audioState,
                        strings = strings,
                        onRequestPhotoMedia = onRequestPhotoMedia,
                        onPhotoClick = { ref -> onPhotoClick(message, ref) },
                        onRequestDocumentThumbnail = onRequestDocumentThumbnail,
                        onCheckCachedMedia = onCheckCachedMedia,
                        onDownloadVideo = onDownloadVideo,
                        onAutoDownloadLoopMedia = onAutoDownloadLoopMedia,
                        onVideoFullscreenClick = { seekMs -> onVideoFullscreenClick(message, seekMs) },
                        onTogglePlayVoiceOrAudio = onTogglePlayVoiceOrAudio,
                        onSeekAudioFraction = onSeekAudioFraction,
                        onCycleAudioSpeed = onCycleAudioSpeed,
                        onDecodeStickerBitmap = onDecodeStickerBitmap,
                        onLoadTgsJson = onLoadTgsJson,
                        onDownloadOrOpenFile = onDownloadOrOpenFile,
                        onCancelFileDownload = onCancelFileDownload,
                        onVotePoll = { chosen -> onVotePoll(message, chosen) },
                        onStickerClick = onStickerClick,
                    )
                    if (message.text.isNotBlank() && media.kind != MediaKind.WEBPAGE) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Post body text
                if (message.text.isNotBlank()) {
                    val sizeSp = messageTextSizeSp.coerceIn(12, 20)
                    @Suppress("DEPRECATION")
                    ClickableText(
                        text = formattedText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = sizeSp.sp,
                            lineHeight = (sizeSp + 5).sp,
                        ),
                        onClick = { offset ->
                            val url = formattedText
                                .getStringAnnotations(CHANNEL_URL_TAG, offset, offset)
                                .firstOrNull()
                                ?.item
                            if (url != null) {
                                openSafeHttpUrl(context, url)
                            } else {
                                onLongPress(message)
                            }
                        },
                    )
                }

                if (resolvedWebPage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    WebPagePreviewCard(
                        webPage = resolvedWebPage,
                        isOutgoing = false,
                        photoBitmaps = photoBitmaps,
                        blurredThumbs = blurredThumbs,
                        strings = strings,
                        onRequestPhotoMedia = onRequestPhotoMedia,
                    )
                }

                if (message.reactions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        message.reactions.forEach { reaction ->
                            ReactionPill(
                                item = reaction,
                                isOutgoing = false,
                                onClick = { onReactionClick(message, reaction.emoji) },
                            )
                        }
                    }
                }

                // Footer: Views, Edited, Pin, Time, Share
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSharePost(message) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("channel_share_post_${message.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = strings.sharePostButton,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = strings.sharePostButton,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (message.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = strings.pinnedMessageLabel,
                                tint = metaColor,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        message.viewsCount?.takeIf { it > 0 }?.let { views ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = metaColor,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = formatCompactCount(views),
                                    fontSize = 11.5.sp,
                                    color = metaColor,
                                )
                            }
                        }
                        if (message.isEdited) {
                            Text(
                                text = strings.editedLabel,
                                fontSize = 11.sp,
                                fontStyle = FontStyle.Italic,
                                color = metaColor,
                            )
                        }
                        Text(
                            text = formatMessageTime(message.date),
                            fontSize = 11.5.sp,
                            color = metaColor,
                        )
                    }
                }
            }

            // Comments Footer when discussion group exists
            if (hasDiscussionGroup || message.repliesCount != null || message.repliesChannelId != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenComments(message) }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                        .testTag("channel_comments_button_${message.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Comment,
                        contentDescription = strings.commentsButtonLabel,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val count = message.repliesCount ?: 0
                    Text(
                        text = if (count > 0) {
                            String.format(strings.commentsCountFormat, count)
                        } else {
                            strings.commentsButtonLabel
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelSubscriberBottomBar(
    dialog: DialogItem,
    strings: AFgramStrings,
    onToggleMute: () -> Unit,
    onSubscribe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (dialog.left) {
                    Button(
                        onClick = onSubscribe,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("channel_subscribe_bottom_button"),
                    ) {
                        Text(strings.subscribeButton, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("channel_mute_bottom_button"),
                    ) {
                        Icon(
                            imageVector = if (dialog.muted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (dialog.muted) strings.actionUnmute else strings.actionMute,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PostCommentsModalSheet(
    thread: DiscussionThreadState,
    strings: AFgramStrings,
    onSendComment: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var commentText by remember { mutableStateOf("") }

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
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .heightIn(min = 380.dp, max = 740.dp)
                .testTag("post_comments_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Comment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.commentsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("comments_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.closeButtonDesc)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Original Post Header Snippet
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = thread.postMessage.previewSummary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when {
                        thread.isLoading -> {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        thread.replyMessages.isEmpty() -> {
                            Text(
                                text = strings.noCommentsYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(thread.replyMessages, key = { it.id }) { reply ->
                                    val author = reply.senderName
                                        ?: reply.senderId?.let { thread.users[it]?.displayName }
                                        ?: if (reply.isOutgoing) "You" else "Member"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        PeerAvatar(
                                            title = author,
                                            initials = computeInitials(author),
                                            colorIndex = avatarColorIndexFor(reply.senderId ?: reply.id.toLong()),
                                            bitmap = null,
                                            size = 34.dp,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = author,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = formatMessageTime(reply.date),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = reply.text.ifBlank { reply.previewSummary() },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text(strings.writeCommentHint) },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("comment_reply_input"),
                    )
                    IconButton(
                        onClick = {
                            val trimmed = commentText.trim()
                            if (trimmed.isNotEmpty()) {
                                onSendComment(trimmed)
                                commentText = ""
                            }
                        },
                        enabled = commentText.isNotBlank() && !thread.isSending,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (commentText.isNotBlank()) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .testTag("comment_send_button"),
                    ) {
                        if (thread.isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = strings.sendButtonDesc,
                                tint = if (commentText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f)
    count >= 10_000 -> String.format(Locale.US, "%.0fK", count / 1_000f)
    count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000f)
    else -> count.toString()
}
