package com.example.ui.messenger

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.MediaKind
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.MessageEntitySpan
import com.example.services.telegram.MessageEntityType
import com.example.services.telegram.ReactionCountItem
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPhotoRef
import com.example.services.telegram.WebPagePreview
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import com.example.ui.settings.EmojiSuggestionsCatalog
import java.io.File
import java.util.Locale

private const val URL_ANNOTATION_TAG = "SAFE_URL"

@Composable
fun DateSeparatorChip(
    label: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun ServiceMessagePill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MessageBubbleRow(
    message: ChatMessage,
    repliedMessage: ChatMessage?,
    showSenderName: Boolean,
    hasTail: Boolean,
    isDarkTheme: Boolean,
    strings: AFgramStrings,
    photoBitmaps: Map<String, Bitmap> = emptyMap(),
    blurredThumbs: Map<String, Bitmap> = emptyMap(),
    mediaTransfers: Map<String, MediaTransferState> = emptyMap(),
    audioState: AudioPlaybackUiState = AudioPlaybackUiState(),
    webPreviewsByUrl: Map<String, WebPagePreview> = emptyMap(),
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit = {},
    onPhotoClick: (ChatMessage, TelegramPhotoRef) -> Unit = { _, _ -> },
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit = { _, _ -> },
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit = { _, _, _ -> },
    onDownloadVideo: (TelegramDocumentRef, String?, String?, Long?) -> Unit = { _, _, _, _ -> },
    onAutoDownloadLoopMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit = { _, _, _, _ -> },
    onVideoFullscreenClick: (ChatMessage, Long) -> Unit = { _, _ -> },
    onTogglePlayVoiceOrAudio: (Int, TelegramDocumentRef, MediaPlaceholder) -> Unit = { _, _, _ -> },
    onSeekAudioFraction: (Float) -> Unit = {},
    onCycleAudioSpeed: () -> Unit = {},
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap? = { _, _ -> null },
    onLoadTgsJson: suspend (String, File) -> String? = { _, _ -> null },
    onRequestWebPagePreview: (String) -> Unit = {},
    onDownloadOrOpenFile: (TelegramDocumentRef, String?, String?, Long?) -> Unit = { _, _, _, _ -> },
    onCancelFileDownload: (String) -> Unit = {},
    onLongPress: (ChatMessage) -> Unit,
    onReplyClick: (Int) -> Unit,
    onReactionClick: (ChatMessage, String) -> Unit,
    onVotePoll: (ChatMessage, List<ByteArray>) -> Unit = { _, _ -> },
    messageTextSizeSp: Int = 15,
    bubbleCornerRadiusDp: Int = 18,
    largeEmojiEnabled: Boolean = true,
    searchHighlightQuery: String = "",
    isSearchHighlighted: Boolean = false,
    onStickerClick: (MediaPlaceholder) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (message.isService) {
        ServiceMessagePill(text = message.text.ifBlank { "Service event" }, modifier = modifier)
        return
    }

    val context = LocalContext.current
    val isOut = message.isOutgoing
    val accentColor = MaterialTheme.colorScheme.primary
    val isStandaloneSticker = message.media?.kind == MediaKind.STICKER &&
        message.text.isBlank() &&
        message.replyToMsgId == null &&
        message.forwardInfo == null
    val isLargeEmojiBubble = largeEmojiEnabled &&
        message.media == null &&
        message.replyToMsgId == null &&
        message.forwardInfo == null &&
        EmojiSuggestionsCatalog.isPureLargeEmojiMessage(message.text)

    val bubbleBg = when {
        isStandaloneSticker || isLargeEmojiBubble -> Color.Transparent
        isOut && isDarkTheme -> lerp(Color(0xFF182533), accentColor, 0.50f)
        isOut -> accentColor
        isDarkTheme -> Color(0xFF182533)
        else -> Color(0xFFFFFFFF)
    }
    val textColor = when {
        isOut -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    val metaColor = when {
        isStandaloneSticker || isLargeEmojiBubble -> Color.White
        isOut -> Color.White.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val linkColor = when {
        isOut -> Color(0xFFE6F6FF)
        else -> accentColor
    }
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

    val formattedText = remember(message.text, message.entities, isOut, isDarkTheme, searchHighlightQuery) {
        buildFormattedMessageText(
            rawText = message.text,
            entities = message.entities,
            linkColor = linkColor,
            codeBg = codeBg,
            highlightQuery = searchHighlightQuery,
            highlightBg = if (isOut) Color.White.copy(alpha = 0.34f) else accentColor.copy(alpha = 0.28f),
        )
    }
    val firstTextUrl = remember(message.text, message.entities) {
        extractFirstMessageUrl(message.text, message.entities)
    }
    val resolvedWebPage = message.media?.takeIf { it.kind == MediaKind.WEBPAGE }?.webPage
        ?: firstTextUrl?.let { webPreviewsByUrl[it] }
    LaunchedEffect(firstTextUrl, resolvedWebPage) {
        if (firstTextUrl != null && resolvedWebPage == null) {
            onRequestWebPagePreview(firstTextUrl)
        }
    }

    val rowHighlightColor by animateColorAsState(
        targetValue = if (isSearchHighlighted) accentColor.copy(alpha = 0.24f) else Color.Transparent,
        animationSpec = tween(durationMillis = 320),
        label = "msgRowHighlight",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowHighlightColor)
            .padding(
                horizontal = 10.dp,
                vertical = if (hasTail) 3.dp else 1.5.dp,
            ),
        horizontalArrangement = if (isOut) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = bubbleShape,
            color = bubbleBg,
            shadowElevation = if (isDarkTheme || isStandaloneSticker || isLargeEmojiBubble) 0.dp else 1.dp,
            modifier = Modifier
                .widthIn(min = 72.dp, max = 320.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = { onLongPress(message) },
                    onLongClick = { onLongPress(message) },
                )
                .testTag("message_bubble_${message.id}"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                // Sender name in groups
                if (showSenderName && !isOut && !message.senderName.isNullOrBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = senderColorForId(message.senderId ?: message.id.toLong()),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Forwarded from header
                message.forwardInfo?.let { fwd ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shortcut,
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

                // Reply quote block
                if (message.replyToMsgId != null) {
                    val replyAuthor = repliedMessage?.senderName
                        ?: if (repliedMessage?.isOutgoing == true) "You" else "#${message.replyToMsgId}"
                    val replySnippet = repliedMessage?.previewSummary() ?: "Message #${message.replyToMsgId}"
                    val quoteBarColor = if (isOut) Color.White else accentColor
                    val quoteBg = if (isOut) {
                        Color.White.copy(alpha = 0.14f)
                    } else {
                        accentColor.copy(alpha = 0.10f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(quoteBg)
                            .clickable { onReplyClick(message.replyToMsgId) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(30.dp)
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

                // Media Content (Photo, Video, GIF/VideoNote, Voice, Audio, Sticker, Location, Contact, File)
                message.media?.let { media ->
                    BubbleMediaSection(
                        messageId = message.id,
                        media = media,
                        isOutgoing = isOut,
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
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                // Message text with formatted entities & safe clickable links (or oversized pure emoji)
                if (message.text.isNotBlank()) {
                    if (isLargeEmojiBubble) {
                        Text(
                            text = message.text.trim(),
                            fontSize = 42.sp,
                            lineHeight = 48.sp,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                        )
                    } else {
                        val sizeSp = messageTextSizeSp.coerceIn(12, 20)
                        @Suppress("DEPRECATION")
                        ClickableText(
                            text = formattedText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = textColor,
                                fontSize = sizeSp.sp,
                                lineHeight = (sizeSp + 5).sp,
                            ),
                            onClick = { offset ->
                                val url = formattedText
                                    .getStringAnnotations(URL_ANNOTATION_TAG, offset, offset)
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
                }

                // Web page link preview card under messages containing URLs
                if (resolvedWebPage != null) {
                    if (message.text.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    WebPagePreviewCard(
                        webPage = resolvedWebPage,
                        isOutgoing = isOut,
                        photoBitmaps = photoBitmaps,
                        blurredThumbs = blurredThumbs,
                        strings = strings,
                        onRequestPhotoMedia = onRequestPhotoMedia,
                    )
                }

                // Reactions row
                if (message.reactions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        message.reactions.forEach { reaction ->
                            ReactionPill(
                                item = reaction,
                                isOutgoing = isOut,
                                onClick = { onReactionClick(message, reaction.emoji) },
                            )
                        }
                    }
                }

                // Timestamp, edited label, pin icon, outgoing ticks
                Spacer(modifier = Modifier.height(3.dp))
                val metaModifier = Modifier.align(Alignment.End)
                val metaRow: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (message.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = strings.actionPinMessage,
                                tint = metaColor,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        if (message.isEdited) {
                            Text(
                                text = strings.editedLabel,
                                fontSize = 10.5.sp,
                                fontStyle = FontStyle.Italic,
                                color = metaColor,
                            )
                        }
                        Text(
                            text = formatMessageTime(message.date),
                            fontSize = 11.sp,
                            color = metaColor,
                        )
                        if (isOut) {
                            val tickTint = if (message.id < 0) {
                                metaColor.copy(alpha = 0.6f)
                            } else if (message.isRead) {
                                Color.White
                            } else {
                                metaColor
                            }
                            MessageStatusTicks(
                                isRead = message.isRead,
                                tint = tickTint,
                                size = 14.dp,
                            )
                        }
                    }
                }
                if (isStandaloneSticker || isLargeEmojiBubble) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.35f),
                        modifier = metaModifier,
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)) {
                            metaRow()
                        }
                    }
                } else {
                    Box(modifier = metaModifier) {
                        metaRow()
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReactionPill(
    item: ReactionCountItem,
    isOutgoing: Boolean,
    onClick: () -> Unit,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val bg = when {
        item.chosenByMe && isOutgoing -> Color.White.copy(alpha = 0.30f)
        item.chosenByMe -> accentColor.copy(alpha = 0.22f)
        isOutgoing -> Color.White.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = if (item.chosenByMe) {
        if (isOutgoing) Color.White.copy(alpha = 0.65f) else accentColor
    } else {
        Color.Transparent
    }
    val countColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = item.emoji, fontSize = 13.sp)
        Text(
            text = item.count.toString(),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = countColor,
        )
    }
}

fun buildFormattedMessageText(
    rawText: String,
    entities: List<MessageEntitySpan>,
    linkColor: Color,
    codeBg: Color,
    highlightQuery: String = "",
    highlightBg: Color = Color(0x552AABEE),
): AnnotatedString = buildAnnotatedString {
    append(rawText)
    val len = rawText.length
    var hasExplicitUrls = false

    entities.forEach { entity ->
        val start = entity.offset.coerceIn(0, len)
        val end = (entity.offset + entity.length).coerceIn(start, len)
        if (start >= end) return@forEach

        when (entity.type) {
            MessageEntityType.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
            MessageEntityType.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
            MessageEntityType.UNDERLINE -> addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start, end)
            MessageEntityType.STRIKE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, end)
            MessageEntityType.CODE, MessageEntityType.PRE -> addStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg),
                start,
                end,
            )

            MessageEntityType.MENTION, MessageEntityType.HASHTAG -> addStyle(
                SpanStyle(color = linkColor, fontWeight = FontWeight.Medium),
                start,
                end,
            )

            MessageEntityType.URL -> {
                hasExplicitUrls = true
                val targetUrl = rawText.substring(start, end)
                addStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    start,
                    end,
                )
                addStringAnnotation(URL_ANNOTATION_TAG, targetUrl, start, end)
            }

            MessageEntityType.TEXT_URL -> {
                hasExplicitUrls = true
                addStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    start,
                    end,
                )
                entity.url?.let { targetUrl ->
                    addStringAnnotation(URL_ANNOTATION_TAG, targetUrl, start, end)
                }
            }
        }
    }

    // Fallback link highlighting for newly sent local messages before server returns entities
    if (!hasExplicitUrls && rawText.contains("http", ignoreCase = true)) {
        val urlRegex = Regex("""https?://[^\s<>()]+""")
        urlRegex.findAll(rawText).forEach { match ->
            val start = match.range.first
            val end = match.range.last + 1
            addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), start, end)
            addStringAnnotation(URL_ANNOTATION_TAG, match.value, start, end)
        }
    }

    val cleanQuery = highlightQuery.trim()
    if (cleanQuery.isNotEmpty()) {
        val lowerText = rawText.lowercase()
        val lowerQuery = cleanQuery.lowercase()
        var idx = 0
        while (idx < lowerText.length) {
            val found = lowerText.indexOf(lowerQuery, idx)
            if (found < 0) break
            val end = found + lowerQuery.length
            addStyle(
                SpanStyle(background = highlightBg, fontWeight = FontWeight.Bold),
                found,
                end,
            )
            idx = end
        }
    }
}

internal fun extractFirstMessageUrl(
    rawText: String,
    entities: List<MessageEntitySpan>,
): String? {
    for (entity in entities) {
        when (entity.type) {
            MessageEntityType.TEXT_URL -> {
                val u = entity.url?.trim()
                if (!u.isNullOrBlank()) return normalizePreviewUrl(u)
            }
            MessageEntityType.URL -> {
                val start = entity.offset.coerceIn(0, rawText.length)
                val end = (entity.offset + entity.length).coerceIn(start, rawText.length)
                if (end > start) {
                    val u = rawText.substring(start, end).trim()
                    if (u.isNotBlank()) return normalizePreviewUrl(u)
                }
            }
            else -> Unit
        }
    }
    if (rawText.contains("http", ignoreCase = true)) {
        val match = Regex("""https?://[^\s<>()]+""").find(rawText)
        if (match != null) return match.value
    }
    return null
}

private fun normalizePreviewUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

internal fun openSafeHttpUrl(context: android.content.Context, rawUrl: String) {
    val normalized = normalizePreviewUrl(rawUrl)
    val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return
    val scheme = uri.scheme?.lowercase(Locale.US)
    if (scheme != "http" && scheme != "https") return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}
