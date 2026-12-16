package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.MediaKind
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.TelegramDocumentRef
import com.example.services.telegram.TelegramPhotoRef
import java.io.File
import java.util.Locale

data class FullscreenMediaViewerRequest(
    val items: List<ChatMessage>,
    val initialIndex: Int = 0,
    val initialSeekMs: Long = 0L,
)

@Composable
fun FullscreenMediaViewerDialog(
    request: FullscreenMediaViewerRequest,
    photoBitmaps: Map<String, Bitmap>,
    blurredThumbs: Map<String, Bitmap>,
    mediaTransfers: Map<String, MediaTransferState>,
    strings: AFgramStrings,
    onRequestFullPhoto: (TelegramPhotoRef) -> Unit,
    onRequestDocumentThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit,
    onDownloadVideo: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onCancelDownload: (String) -> Unit,
    onSaveMediaToGallery: (ChatMessage) -> Unit,
    onDismiss: () -> Unit,
) {
    if (request.items.isEmpty()) return

    val safeInitial = request.initialIndex.coerceIn(0, request.items.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeInitial,
        pageCount = { request.items.size },
    )
    val zoomedPages = remember { mutableStateMapOf<Int, Boolean>() }
    val currentMessage = request.items[pagerState.currentPage]
    val isCurrentZoomed = zoomedPages[pagerState.currentPage] == true

    val currentTransferKey = currentMessage.media?.photoRef?.cacheKey
        ?: currentMessage.media?.documentRef?.cacheKey
    val currentTransfer = currentTransferKey?.let { mediaTransfers[it] }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("fullscreen_media_viewer"),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isCurrentZoomed && request.items.size > 1,
                key = { idx -> request.items[idx].id },
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val msg = request.items[page]
                val media = msg.media
                val photoRef = media?.photoRef
                val docRef = media?.documentRef

                when {
                    media?.kind == MediaKind.VIDEO && docRef != null -> {
                        FullscreenVideoPage(
                            msg = msg,
                            docRef = docRef,
                            isCurrentPage = page == pagerState.currentPage,
                            initialSeekMs = if (page == safeInitial) request.initialSeekMs else 0L,
                            thumbBitmap = photoBitmaps[docRef.thumbCacheKey ?: "doc_local_thumb_${docRef.id}"]
                                ?: blurredThumbs[docRef.thumbCacheKey ?: "doc_local_thumb_${docRef.id}"],
                            transferState = mediaTransfers[docRef.cacheKey],
                            strings = strings,
                            onRequestThumbnail = onRequestDocumentThumbnail,
                            onCheckCachedMedia = onCheckCachedMedia,
                            onDownloadVideo = onDownloadVideo,
                            onCancelDownload = onCancelDownload,
                            onExitFullscreen = onDismiss,
                        )
                    }

                    photoRef != null -> {
                        FullscreenZoomablePhotoPage(
                            photoRef = photoRef,
                            fullBitmap = photoBitmaps[photoRef.cacheKey],
                            blurredBitmap = blurredThumbs[photoRef.cacheKey],
                            strings = strings,
                            onRequestFullImage = onRequestFullPhoto,
                            onZoomStateChanged = { zoomed -> zoomedPages[page] = zoomed },
                        )
                    }
                }
            }

            // Top Chrome (Back + Sender + Counter + Save)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.56f))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fullscreen_viewer_close"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = strings.backButton,
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val headerTitle = if (request.items.size > 1) {
                        String.format(
                            Locale.US,
                            strings.mediaCounterFormat,
                            pagerState.currentPage + 1,
                            request.items.size,
                        )
                    } else {
                        currentMessage.senderName ?: strings.mediaPhoto
                    }
                    val headerSubtitle = if (request.items.size > 1) {
                        currentMessage.senderName ?: strings.albumSummaryPrefix
                    } else if (currentMessage.media?.kind == MediaKind.VIDEO) {
                        strings.mediaVideo
                    } else {
                        strings.resetZoomHint
                    }
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("fullscreen_viewer_counter"),
                    )
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = { onSaveMediaToGallery(currentMessage) },
                    enabled = currentTransfer?.isDownloading != true,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fullscreen_viewer_download"),
                ) {
                    if (currentTransfer?.isDownloading == true) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = strings.saveToGalleryButton,
                            tint = Color.White,
                        )
                    }
                }
            }

            // Bottom Caption Overlay (shown for photos; video has bottom controls)
            val activeCaption = currentMessage.text.ifBlank {
                request.items.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
            }
            if (activeCaption.isNotBlank() && currentMessage.media?.kind != MediaKind.VIDEO) {
                Surface(
                    color = Color.Black.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Text(
                        text = activeCaption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenZoomablePhotoPage(
    photoRef: TelegramPhotoRef,
    fullBitmap: Bitmap?,
    blurredBitmap: Bitmap?,
    strings: AFgramStrings,
    onRequestFullImage: (TelegramPhotoRef) -> Unit,
    onZoomStateChanged: (Boolean) -> Unit,
) {
    LaunchedEffect(photoRef.cacheKey) {
        if (fullBitmap == null) {
            onRequestFullImage(photoRef)
        }
    }

    var scale by remember(photoRef.cacheKey) { mutableFloatStateOf(1f) }
    var offsetX by remember(photoRef.cacheKey) { mutableFloatStateOf(0f) }
    var offsetY by remember(photoRef.cacheKey) { mutableFloatStateOf(0f) }

    LaunchedEffect(scale) {
        onZoomStateChanged(scale > 1.05f)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val activeBmp = fullBitmap ?: blurredBitmap
        if (activeBmp != null) {
            Image(
                bitmap = activeBmp.asImageBitmap(),
                contentDescription = strings.mediaPhoto,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(photoRef.cacheKey) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    }
                    .pointerInput(photoRef.cacheKey) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = nextScale
                            if (nextScale <= 1.01f) {
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                offsetX += pan.x
                                offsetY += pan.y
                            }
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY,
                    ),
            )
        }

        if (fullBitmap == null) {
            CircularProgressIndicator(color = Color.White)
        }
    }
}

@Composable
private fun FullscreenVideoPage(
    msg: ChatMessage,
    docRef: TelegramDocumentRef,
    isCurrentPage: Boolean,
    initialSeekMs: Long,
    thumbBitmap: Bitmap?,
    transferState: MediaTransferState?,
    strings: AFgramStrings,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit,
    onDownloadVideo: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onCancelDownload: (String) -> Unit,
    onExitFullscreen: () -> Unit,
) {
    val media = msg.media ?: return
    LaunchedEffect(docRef.cacheKey, isCurrentPage) {
        onRequestThumbnail(docRef, media.title)
        onCheckCachedMedia(docRef, media.title, media.mimeType)
        if (isCurrentPage) {
            val local = transferState?.localFilePath?.takeIf { File(it).exists() }
            if (local == null && transferState?.isDownloading != true) {
                onDownloadVideo(docRef, media.title, media.mimeType, media.fileSizeBytes)
            }
        }
    }

    val localPath = transferState?.localFilePath?.takeIf { File(it).exists() }
    val isDownloading = transferState?.isDownloading == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        if (localPath != null && isCurrentPage) {
            ControlledExoPlayerBox(
                filePath = localPath,
                initialSeekMs = initialSeekMs,
                initialDurationMs = ((media.durationSeconds ?: 0) * 1000L).coerceAtLeast(0L),
                isFullscreenMode = true,
                strings = strings,
                docId = docRef.id,
                onToggleFullscreen = { onExitFullscreen() },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = strings.mediaVideo,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (isDownloading) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(64.dp)
                        .clickable { onCancelDownload(docRef.cacheKey) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { (transferState?.progress ?: 0.05f).coerceIn(0.05f, 1f) },
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(48.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.cancelButton,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            } else {
                CircularProgressIndicator(color = Color.White)
            }
        }
    }
}
