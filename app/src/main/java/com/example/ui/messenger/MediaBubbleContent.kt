package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.MediaKind
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPhotoRef
import com.example.ui.theme.TelegramBlue
import java.util.Locale

@Composable
fun BubbleMediaSection(
    messageId: Int,
    media: MediaPlaceholder,
    isOutgoing: Boolean,
    photoBitmaps: Map<String, Bitmap>,
    blurredThumbs: Map<String, Bitmap>,
    mediaTransfers: Map<String, MediaTransferState>,
    audioState: AudioPlaybackUiState,
    strings: AFgramStrings,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    onPhotoClick: (TelegramPhotoRef) -> Unit,
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit,
    onDownloadVideo: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onAutoDownloadLoopMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onVideoFullscreenClick: (Long) -> Unit,
    onTogglePlayVoiceOrAudio: (Int, TelegramDocumentRef, MediaPlaceholder) -> Unit,
    onSeekAudioFraction: (Float) -> Unit,
    onCycleAudioSpeed: () -> Unit,
    onDecodeStickerBitmap: suspend (String, java.io.File) -> Bitmap?,
    onLoadTgsJson: suspend (String, java.io.File) -> String?,
    onDownloadOrOpenFile: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onCancelFileDownload: (String) -> Unit,
    onVotePoll: (List<ByteArray>) -> Unit = {},
    onStickerClick: (MediaPlaceholder) -> Unit = {},
) {
    when {
        media.kind == MediaKind.PHOTO && media.photoRef != null -> {
            PhotoMediaBubbleCard(
                media = media,
                photoRef = media.photoRef,
                fullBitmap = photoBitmaps[media.photoRef.cacheKey],
                blurredBitmap = blurredThumbs[media.photoRef.cacheKey],
                transferState = mediaTransfers[media.photoRef.cacheKey],
                strings = strings,
                onRequestPhoto = { onRequestPhotoMedia(media.photoRef) },
                onClick = { onPhotoClick(media.photoRef) },
            )
        }

        media.kind == MediaKind.VIDEO && media.documentRef != null -> {
            val thumbKey = media.documentRef.thumbCacheKey ?: "doc_local_thumb_${media.documentRef.id}"
            InlineVideoBubbleCard(
                media = media,
                docRef = media.documentRef,
                fullThumbBitmap = photoBitmaps[thumbKey],
                blurredThumbBitmap = blurredThumbs[thumbKey],
                transferState = mediaTransfers[media.documentRef.cacheKey],
                strings = strings,
                onRequestThumbnail = onRequestDocumentThumbnail,
                onCheckCachedMedia = onCheckCachedMedia,
                onDownloadVideo = onDownloadVideo,
                onCancelDownload = onCancelFileDownload,
                onOpenFullscreen = onVideoFullscreenClick,
            )
        }

        (media.kind == MediaKind.GIF || media.kind == MediaKind.VIDEO_NOTE) && media.documentRef != null -> {
            val thumbKey = media.documentRef.thumbCacheKey ?: "doc_local_thumb_${media.documentRef.id}"
            AutoLoopingGifOrVideoNoteCard(
                media = media,
                docRef = media.documentRef,
                fullThumbBitmap = photoBitmaps[thumbKey],
                blurredThumbBitmap = blurredThumbs[thumbKey],
                transferState = mediaTransfers[media.documentRef.cacheKey],
                strings = strings,
                onRequestThumbnail = onRequestDocumentThumbnail,
                onRequestAutoDownload = onAutoDownloadLoopMedia,
            )
        }

        media.kind == MediaKind.VOICE && media.documentRef != null -> {
            VoiceMessageBubbleCard(
                messageId = messageId,
                media = media,
                docRef = media.documentRef,
                isOutgoing = isOutgoing,
                transferState = mediaTransfers[media.documentRef.cacheKey],
                audioState = audioState,
                strings = strings,
                onCheckCachedMedia = onCheckCachedMedia,
                onTogglePlayVoice = onTogglePlayVoiceOrAudio,
                onCancelDownload = onCancelFileDownload,
                onSeekFraction = onSeekAudioFraction,
                onCycleSpeed = onCycleAudioSpeed,
            )
        }

        media.kind == MediaKind.AUDIO && media.documentRef != null -> {
            AudioMusicBubbleCard(
                messageId = messageId,
                media = media,
                docRef = media.documentRef,
                isOutgoing = isOutgoing,
                transferState = mediaTransfers[media.documentRef.cacheKey],
                audioState = audioState,
                strings = strings,
                onCheckCachedMedia = onCheckCachedMedia,
                onTogglePlayAudio = onTogglePlayVoiceOrAudio,
                onCancelDownload = onCancelFileDownload,
                onSeekFraction = onSeekAudioFraction,
                onCycleSpeed = onCycleAudioSpeed,
            )
        }

        media.kind == MediaKind.STICKER && media.documentRef != null -> {
            val thumbKey = media.documentRef.thumbCacheKey ?: "doc_local_thumb_${media.documentRef.id}"
            StickerBubbleView(
                media = media,
                docRef = media.documentRef,
                transferState = mediaTransfers[media.documentRef.cacheKey],
                blurredThumbBitmap = blurredThumbs[thumbKey],
                onAutoDownloadSticker = onAutoDownloadLoopMedia,
                onRequestThumbnail = onRequestDocumentThumbnail,
                onDecodeStickerBitmap = onDecodeStickerBitmap,
                onLoadTgsJson = onLoadTgsJson,
                modifier = if (media.stickerSetRef != null) {
                    Modifier.clickable { onStickerClick(media) }
                } else {
                    Modifier
                },
            )
        }

        media.kind == MediaKind.LOCATION && media.location != null -> {
            LocationMessageCard(
                location = media.location,
                isOutgoing = isOutgoing,
                strings = strings,
            )
        }

        media.kind == MediaKind.CONTACT && media.contact != null -> {
            ContactMessageCard(
                contact = media.contact,
                isOutgoing = isOutgoing,
                strings = strings,
            )
        }

        media.kind == MediaKind.FILE && media.documentRef != null -> {
            FileMediaBubbleCard(
                media = media,
                docRef = media.documentRef,
                isOutgoing = isOutgoing,
                transferState = mediaTransfers[media.documentRef.cacheKey],
                strings = strings,
                onDownloadOrOpen = {
                    onDownloadOrOpenFile(
                        media.documentRef,
                        media.title,
                        media.mimeType,
                        media.fileSizeBytes,
                    )
                },
                onCancel = { onCancelFileDownload(media.documentRef.cacheKey) },
            )
        }

        media.kind == MediaKind.POLL && media.poll != null -> {
            PollMessageCard(
                poll = media.poll,
                isOutgoing = isOutgoing,
                strings = strings,
                onVote = onVotePoll,
            )
        }

        media.kind == MediaKind.WEBPAGE -> {
            // Link preview cards are rendered directly under the message text in MessageBubbleRow
        }

        else -> {
            CompactPlaceholderMediaCard(
                media = media,
                isOutgoing = isOutgoing,
                strings = strings,
            )
        }
    }
}

@Composable
private fun PhotoMediaBubbleCard(
    media: MediaPlaceholder,
    photoRef: TelegramPhotoRef,
    fullBitmap: Bitmap?,
    blurredBitmap: Bitmap?,
    transferState: MediaTransferState?,
    strings: AFgramStrings,
    onRequestPhoto: () -> Unit,
    onClick: () -> Unit,
) {
    LaunchedEffect(photoRef.cacheKey) {
        onRequestPhoto()
    }

    val ratio = if ((media.width ?: 0) > 0 && (media.height ?: 0) > 0) {
        (media.width!!.toFloat() / media.height!!.toFloat()).coerceIn(0.65f, 1.75f)
    } else {
        4f / 3f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 270.dp)
            .aspectRatio(ratio, matchHeightConstraintsFirst = false)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .testTag("photo_media_${photoRef.id}"),
        contentAlignment = Alignment.Center,
    ) {
        val displayState = when {
            fullBitmap != null -> fullBitmap to true
            blurredBitmap != null -> blurredBitmap to false
            else -> null
        }

        Crossfade(targetState = displayState, label = "photoBlurToFull") { pair ->
            if (pair != null) {
                Image(
                    bitmap = pair.first.asImageBitmap(),
                    contentDescription = strings.mediaPhoto,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = strings.mediaPhoto,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }

        if (fullBitmap == null && (transferState?.isDownloading == true || blurredBitmap != null)) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val progress = transferState?.progress ?: 0f
                    if (progress > 0.05f) {
                        CircularProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileMediaBubbleCard(
    media: MediaPlaceholder,
    docRef: TelegramDocumentRef,
    isOutgoing: Boolean,
    transferState: MediaTransferState?,
    strings: AFgramStrings,
    onDownloadOrOpen: () -> Unit,
    onCancel: () -> Unit,
) {
    val fileName = media.title?.takeIf { it.isNotBlank() } ?: strings.mediaFile
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    val (fileIcon, badgeColor) = fileBadgeStyle(ext, isOutgoing)

    val cardBg = if (isOutgoing) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer
    val primaryText = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryText = if (isOutgoing) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    val isDownloading = transferState?.isDownloading == true
    val isDownloaded = !transferState?.localFilePath.isNullOrBlank()
    val sizeText = media.fileSizeBytes?.takeIf { it > 0L }?.let { formatMediaByteSize(it) }.orEmpty()
    val statusText = when {
        isDownloading -> String.format(
            Locale.US,
            strings.downloadingLabel,
            ((transferState?.progress ?: 0f) * 100).toInt().coerceIn(0, 100),
        )
        isDownloaded -> listOfNotNull(sizeText.takeIf { it.isNotBlank() }, strings.openFileButton).joinToString(" • ")
        else -> sizeText.ifBlank { ext.uppercase(Locale.US).ifBlank { strings.mediaFile } }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .clickable { if (isDownloading) onCancel() else onDownloadOrOpen() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("file_media_${docRef.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isDownloading -> {
                    CircularProgressIndicator(
                        progress = { (transferState?.progress ?: 0.08f).coerceIn(0.08f, 1f) },
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.cancelButton,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }

                isDownloaded -> {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = strings.openFileButton,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                else -> {
                    Icon(
                        imageVector = fileIcon,
                        contentDescription = fileName,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isDownloading) {
            IconButton(
                onClick = onDownloadOrOpen,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(if (isDownloaded) "file_open_${docRef.id}" else "file_download_${docRef.id}"),
            ) {
                Icon(
                    imageVector = if (isDownloaded) Icons.Rounded.FolderOpen else Icons.Rounded.Download,
                    contentDescription = if (isDownloaded) strings.openFileButton else strings.downloadFileButton,
                    tint = if (isOutgoing) Color.White else TelegramBlue,
                )
            }
        }
    }
}

@Composable
private fun CompactPlaceholderMediaCard(
    media: MediaPlaceholder,
    isOutgoing: Boolean,
    strings: AFgramStrings,
) {
    val (icon, typeLabel) = when (media.kind) {
        MediaKind.PHOTO -> Icons.Rounded.Image to strings.mediaPhoto
        MediaKind.VIDEO -> Icons.Rounded.Videocam to strings.mediaVideo
        MediaKind.GIF -> Icons.Rounded.GifBox to "GIF"
        MediaKind.VIDEO_NOTE -> Icons.Rounded.Videocam to strings.mediaVideo
        MediaKind.VOICE -> Icons.Rounded.GraphicEq to strings.mediaVoice
        MediaKind.AUDIO -> Icons.Rounded.Audiotrack to (media.title ?: "Audio")
        MediaKind.FILE -> Icons.AutoMirrored.Rounded.InsertDriveFile to strings.mediaFile
        MediaKind.STICKER -> Icons.Rounded.EmojiEmotions to strings.mediaSticker
        MediaKind.POLL -> Icons.Rounded.Poll to strings.mediaPoll
        MediaKind.LOCATION -> Icons.Rounded.LocationOn to strings.mediaLocation
        MediaKind.CONTACT -> Icons.Rounded.ContactPhone to strings.mediaContact
        MediaKind.WEBPAGE -> Icons.Rounded.Link to (media.webPage?.siteName ?: "Link")
    }

    val cardBg = if (isOutgoing) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer
    val iconBg = if (isOutgoing) Color.White.copy(alpha = 0.24f) else TelegramBlue.copy(alpha = 0.15f)
    val iconTint = if (isOutgoing) Color.White else TelegramBlue
    val primaryText = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryText = if (isOutgoing) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    val subtitleParts = buildList {
        media.stickerEmoji?.takeIf { it.isNotBlank() }?.let { add(it) }
        media.title?.takeIf { it.isNotBlank() }?.let { add(it) }
        media.durationSeconds?.takeIf { it > 0 }?.let { sec ->
            add(String.format(Locale.US, "%d:%02d", sec / 60, sec % 60))
        }
        media.fileSizeBytes?.takeIf { it > 0L }?.let { add(formatMediaByteSize(it)) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = typeLabel,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitleParts.isNotEmpty()) {
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun fileBadgeStyle(ext: String, isOutgoing: Boolean): Pair<ImageVector, Color> {
    if (isOutgoing) {
        val icon = when (ext) {
            "pdf" -> Icons.Rounded.PictureAsPdf
            "zip", "rar", "7z", "tar", "gz" -> Icons.Rounded.Archive
            "apk" -> Icons.Rounded.Android
            "mp3", "ogg", "wav", "flac", "m4a" -> Icons.Rounded.Audiotrack
            "doc", "docx", "txt", "rtf", "md" -> Icons.Rounded.Description
            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
        }
        return icon to Color.White.copy(alpha = 0.25f)
    }
    return when (ext) {
        "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE53935)
        "zip", "rar", "7z", "tar", "gz" -> Icons.Rounded.Archive to Color(0xFFF59E0B)
        "apk" -> Icons.Rounded.Android to Color(0xFF10B981)
        "mp3", "ogg", "wav", "flac", "m4a" -> Icons.Rounded.Audiotrack to Color(0xFF8B5CF6)
        "doc", "docx", "txt", "rtf", "md" -> Icons.Rounded.Description to Color(0xFF3B82F6)
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile to TelegramBlue
    }
}

internal fun formatMediaByteSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024f * 1024f * 1024f))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
    else -> "$bytes B"
}
