package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Shortcut
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.MediaKind
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPhotoRef
import androidx.compose.ui.graphics.lerp

sealed interface ChatDisplayEntry {
    val anchorMessage: ChatMessage
    val itemKey: String

    data class Single(val message: ChatMessage) : ChatDisplayEntry {
        override val anchorMessage: ChatMessage get() = message
        override val itemKey: String get() = "msg_${message.id}"
    }

    data class Album(
        val groupedId: Long,
        val messages: List<ChatMessage>,
    ) : ChatDisplayEntry {
        override val anchorMessage: ChatMessage get() = messages.last()
        override val itemKey: String get() = "album_${groupedId}_${messages.first().id}"
    }
}

/**
 * Groups consecutive or matching `groupedId` photo/video messages (ordered newest-first for
 * reversed LazyColumn, with each album's internal items ordered chronologically ascending).
 */
fun buildChatDisplayEntries(messagesDescending: List<ChatMessage>): List<ChatDisplayEntry> {
    if (messagesDescending.isEmpty()) return emptyList()

    val countsByGroup = mutableMapOf<Long, Int>()
    messagesDescending.forEach { msg ->
        val gid = msg.groupedId
        val kind = msg.media?.kind
        if (gid != null && gid != 0L && (kind == MediaKind.PHOTO || kind == MediaKind.VIDEO)) {
            countsByGroup[gid] = (countsByGroup[gid] ?: 0) + 1
        }
    }

    val emittedGroups = HashSet<Long>()
    val result = ArrayList<ChatDisplayEntry>(messagesDescending.size)
    val byGroup = messagesDescending
        .filter { it.groupedId != null && it.groupedId != 0L }
        .groupBy { it.groupedId!! }

    for (msg in messagesDescending) {
        val gid = msg.groupedId
        val kind = msg.media?.kind
        val isAlbumMember = gid != null &&
            gid != 0L &&
            (kind == MediaKind.PHOTO || kind == MediaKind.VIDEO) &&
            (countsByGroup[gid] ?: 0) >= 2

        if (isAlbumMember && gid != null) {
            if (emittedGroups.add(gid)) {
                val groupItems = byGroup[gid].orEmpty()
                    .filter { it.media?.kind == MediaKind.PHOTO || it.media?.kind == MediaKind.VIDEO }
                    .sortedBy { it.id }
                if (groupItems.size >= 2) {
                    result.add(ChatDisplayEntry.Album(groupedId = gid, messages = groupItems))
                } else {
                    result.add(ChatDisplayEntry.Single(msg))
                }
            }
        } else {
            result.add(ChatDisplayEntry.Single(msg))
        }
    }
    return result
}

fun partitionAlbumRows(items: List<ChatMessage>): List<List<ChatMessage>> {
    return when (items.size) {
        0 -> emptyList()
        1 -> listOf(items)
        2 -> listOf(items)
        3 -> listOf(items.subList(0, 1), items.subList(1, 3))
        4 -> listOf(items.subList(0, 2), items.subList(2, 4))
        5 -> listOf(items.subList(0, 2), items.subList(2, 5))
        6 -> listOf(items.subList(0, 2), items.subList(2, 4), items.subList(4, 6))
        7 -> listOf(items.subList(0, 1), items.subList(1, 4), items.subList(4, 7))
        8 -> listOf(items.subList(0, 2), items.subList(2, 5), items.subList(5, 8))
        9 -> listOf(items.subList(0, 3), items.subList(3, 6), items.subList(6, 9))
        else -> {
            val rows = mutableListOf<List<ChatMessage>>()
            var idx = 0
            while (idx < items.size) {
                val remaining = items.size - idx
                val take = if (remaining == 4) 2 else minOf(3, remaining)
                rows.add(items.subList(idx, idx + take))
                idx += take
            }
            rows
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun AlbumMessageBubbleRow(
    album: ChatDisplayEntry.Album,
    repliedMessage: ChatMessage?,
    showSenderName: Boolean,
    hasTail: Boolean,
    isDarkTheme: Boolean,
    strings: AFgramStrings,
    photoBitmaps: Map<String, Bitmap>,
    blurredThumbs: Map<String, Bitmap>,
    mediaTransfers: Map<String, MediaTransferState>,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onAlbumTileClick: (List<ChatMessage>, Int) -> Unit,
    onLongPress: (ChatMessage) -> Unit,
    onReplyClick: (Int) -> Unit,
    onReactionClick: (ChatMessage, String) -> Unit,
    messageTextSizeSp: Int = 15,
    bubbleCornerRadiusDp: Int = 18,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val leadMessage = album.messages.firstOrNull { it.text.isNotBlank() } ?: album.messages.first()
    val tailMessage = album.messages.last()
    val isOut = leadMessage.isOutgoing
    val accentColor = MaterialTheme.colorScheme.primary

    val bubbleBg = when {
        isOut && isDarkTheme -> lerp(Color(0xFF182533), accentColor, 0.50f)
        isOut -> accentColor
        isDarkTheme -> Color(0xFF182533)
        else -> Color(0xFFFFFFFF)
    }
    val textColor = if (isOut) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isOut) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val linkColor = if (isOut) Color(0xFFE6F6FF) else accentColor
    val codeBg = when {
        isOut -> Color.Black.copy(alpha = 0.18f)
        isDarkTheme -> Color.White.copy(alpha = 0.08f)
        else -> Color(0xFFEAF1F6)
    }

    val radius = bubbleCornerRadiusDp.coerceIn(4, 24).dp
    val tailRadius = minOf(4, bubbleCornerRadiusDp).coerceAtLeast(2).dp
    val bubbleShape = RoundedCornerShape(
        topStart = radius,
        topEnd = radius,
        bottomStart = if (!isOut && hasTail) tailRadius else radius,
        bottomEnd = if (isOut && hasTail) tailRadius else radius,
    )

    val rows = remember(album.messages) { partitionAlbumRows(album.messages) }
    val captionText = leadMessage.text
    val formattedText = remember(captionText, leadMessage.entities, isOut, isDarkTheme) {
        buildFormattedMessageText(
            rawText = captionText,
            entities = leadMessage.entities,
            linkColor = linkColor,
            codeBg = codeBg,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = 10.dp,
                vertical = if (hasTail) 3.dp else 1.5.dp,
            ),
        horizontalArrangement = if (isOut) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = bubbleShape,
            color = bubbleBg,
            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
            modifier = Modifier
                .widthIn(min = 210.dp, max = 320.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = { onLongPress(leadMessage) },
                    onLongClick = { onLongPress(leadMessage) },
                )
                .testTag("album_bubble_${album.groupedId}"),
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                if (showSenderName && !isOut && !leadMessage.senderName.isNullOrBlank()) {
                    Text(
                        text = leadMessage.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = senderColorForId(leadMessage.senderId ?: leadMessage.id.toLong()),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }

                leadMessage.forwardInfo?.let { fwd ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Shortcut,
                            contentDescription = null,
                            tint = if (isOut) Color.White.copy(alpha = 0.85f) else accentColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${strings.forwardedFromPrefix}${fwd.fromName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isOut) Color.White.copy(alpha = 0.9f) else accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (leadMessage.replyToMsgId != null) {
                    val replyAuthor = repliedMessage?.senderName
                        ?: if (repliedMessage?.isOutgoing == true) "You" else "#${leadMessage.replyToMsgId}"
                    val replySnippet = repliedMessage?.previewSummary() ?: "Message #${leadMessage.replyToMsgId}"
                    val quoteBarColor = if (isOut) Color.White else accentColor
                    val quoteBg = if (isOut) Color.White.copy(alpha = 0.14f) else accentColor.copy(alpha = 0.10f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(quoteBg)
                            .clickable { onReplyClick(leadMessage.replyToMsgId) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(28.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(quoteBarColor),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = replyAuthor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isOut) Color.White else accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = replySnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOut) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Tidy Telegram-like Album Grid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    var runningIdx = 0
                    rows.forEach { rowItems ->
                        val rowHeight = when {
                            rowItems.size == 1 -> 175.dp
                            rowItems.size == 2 -> 128.dp
                            else -> 98.dp
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            rowItems.forEach { item ->
                                val itemIdx = runningIdx++
                                AlbumGridTile(
                                    message = item,
                                    photoBitmaps = photoBitmaps,
                                    blurredThumbs = blurredThumbs,
                                    mediaTransfers = mediaTransfers,
                                    strings = strings,
                                    onRequestPhotoMedia = onRequestPhotoMedia,
                                    onRequestDocumentThumbnail = onRequestDocumentThumbnail,
                                    onClick = { onAlbumTileClick(album.messages, itemIdx) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                                )
                            }
                        }
                    }
                }

                if (captionText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val sizeSp = messageTextSizeSp.coerceIn(12, 20)
                    @Suppress("DEPRECATION")
                    ClickableText(
                        text = formattedText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = textColor,
                            fontSize = sizeSp.sp,
                            lineHeight = (sizeSp + 5).sp,
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp),
                        onClick = { offset ->
                            val url = formattedText
                                .getStringAnnotations("SAFE_URL", offset, offset)
                                .firstOrNull()
                                ?.item
                            if (url != null) {
                                openSafeHttpUrl(context, url)
                            } else {
                                onLongPress(leadMessage)
                            }
                        },
                    )
                }

                if (leadMessage.reactions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    ) {
                        leadMessage.reactions.forEach { reaction ->
                            val bg = when {
                                reaction.chosenByMe && isOut -> Color.White.copy(alpha = 0.30f)
                                reaction.chosenByMe -> accentColor.copy(alpha = 0.22f)
                                isOut -> Color.White.copy(alpha = 0.14f)
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                modifier = Modifier.clickable { onReactionClick(leadMessage, reaction.emoji) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(text = reaction.emoji, fontSize = 13.sp)
                                    Text(
                                        text = reaction.count.toString(),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isOut) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (leadMessage.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = strings.actionPinMessage,
                            tint = metaColor,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    if (leadMessage.isEdited) {
                        Text(
                            text = strings.editedLabel,
                            fontSize = 10.5.sp,
                            fontStyle = FontStyle.Italic,
                            color = metaColor,
                        )
                    }
                    Text(
                        text = formatMessageTime(tailMessage.date),
                        fontSize = 11.sp,
                        color = metaColor,
                    )
                    if (isOut) {
                        val allRead = album.messages.all { it.isRead }
                        val tickTint = if (tailMessage.id < 0) {
                            metaColor.copy(alpha = 0.6f)
                        } else if (allRead) {
                            Color.White
                        } else {
                            metaColor
                        }
                        MessageStatusTicks(
                            isRead = allRead,
                            tint = tickTint,
                            size = 14.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumGridTile(
    message: ChatMessage,
    photoBitmaps: Map<String, Bitmap>,
    blurredThumbs: Map<String, Bitmap>,
    mediaTransfers: Map<String, MediaTransferState>,
    strings: AFgramStrings,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val media = message.media ?: return
    val photoRef = media.photoRef
    val docRef = media.documentRef

    LaunchedEffect(photoRef?.cacheKey, docRef?.cacheKey) {
        if (photoRef != null) {
            onRequestPhotoMedia(photoRef)
        } else if (docRef != null) {
            onRequestDocumentThumbnail(docRef, media.title)
        }
    }

    val cacheKey = photoRef?.cacheKey ?: (docRef?.thumbCacheKey ?: docRef?.let { "doc_local_thumb_${it.id}" })
    val fullBmp = cacheKey?.let { photoBitmaps[it] }
    val blurBmp = cacheKey?.let { blurredThumbs[it] }
    val displayBmp = fullBmp ?: blurBmp
    val isVideo = media.kind == MediaKind.VIDEO
    val transfer = docRef?.let { mediaTransfers[it.cacheKey] }

    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.18f))
            .clickable(onClick = onClick)
            .testTag("album_tile_${message.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = displayBmp, label = "albumTileFade") { bmp ->
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = if (isVideo) strings.mediaVideo else strings.mediaPhoto,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Image,
                    contentDescription = if (isVideo) strings.mediaVideo else strings.mediaPhoto,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        if (isVideo) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (transfer?.isDownloading == true) {
                        CircularProgressIndicator(
                            progress = { transfer.progress.coerceIn(0.08f, 1f) },
                            strokeWidth = 2.dp,
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = strings.tapToPlayVideo,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            media.durationSeconds?.takeIf { it > 0 }?.let { sec ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.60f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp),
                ) {
                    Text(
                        text = formatVideoSeconds(sec),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}
