package com.example.ui.messenger

import android.graphics.Bitmap
import android.net.Uri
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.i18n.AFgramStrings
import com.example.services.telegram.MediaKind
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.TelegramDocumentRef
import com.example.ui.theme.TelegramBlue
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private val VideoPlaybackSpeeds = listOf(1f, 1.5f, 2f)

@Composable
fun InlineVideoBubbleCard(
    media: MediaPlaceholder,
    docRef: TelegramDocumentRef,
    fullThumbBitmap: Bitmap?,
    blurredThumbBitmap: Bitmap?,
    transferState: MediaTransferState?,
    strings: AFgramStrings,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit,
    onDownloadVideo: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenFullscreen: (Long) -> Unit,
) {
    LaunchedEffect(docRef.cacheKey) {
        onRequestThumbnail(docRef, media.title)
        onCheckCachedMedia(docRef, media.title, media.mimeType)
    }

    val localPath = transferState?.localFilePath?.takeIf { File(it).exists() }
    val isDownloading = transferState?.isDownloading == true

    var inlinePlayerActive by remember(docRef.cacheKey) { mutableStateOf(false) }
    var pendingAutoPlayAfterDownload by remember(docRef.cacheKey) { mutableStateOf(false) }

    LaunchedEffect(localPath, pendingAutoPlayAfterDownload) {
        if (localPath != null && pendingAutoPlayAfterDownload) {
            pendingAutoPlayAfterDownload = false
            inlinePlayerActive = true
        }
    }

    val ratio = if ((media.width ?: 0) > 0 && (media.height ?: 0) > 0) {
        (media.width!!.toFloat() / media.height!!.toFloat()).coerceIn(0.65f, 1.8f)
    } else {
        16f / 9f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 150.dp, max = 280.dp)
            .aspectRatio(ratio, matchHeightConstraintsFirst = false)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .testTag("video_media_${docRef.id}"),
        contentAlignment = Alignment.Center,
    ) {
        if (inlinePlayerActive && localPath != null) {
            ControlledExoPlayerBox(
                filePath = localPath,
                initialSeekMs = 0L,
                initialDurationMs = ((media.durationSeconds ?: 0) * 1000L).coerceAtLeast(0L),
                isFullscreenMode = false,
                strings = strings,
                docId = docRef.id,
                onToggleFullscreen = { posMs ->
                    inlinePlayerActive = false
                    onOpenFullscreen(posMs)
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val displayThumb = fullThumbBitmap ?: blurredThumbBitmap
            Crossfade(targetState = displayThumb, label = "videoThumbFade") { bmp ->
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = strings.mediaVideo,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF141E28)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = strings.mediaVideo,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }

            // Duration & Size pill on thumbnail
            val durLabel = media.durationSeconds?.takeIf { it > 0 }?.let { formatVideoSeconds(it) }
            val sizeLabel = media.fileSizeBytes?.takeIf { it > 0L }?.let { formatVideoByteSize(it) }
            val badgeText = listOfNotNull(durLabel, sizeLabel).joinToString(" • ")
            if (badgeText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }

            // Fullscreen quick action
            IconButton(
                onClick = { onOpenFullscreen(0L) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(48.dp)
                    .testTag("video_fullscreen_thumb_${docRef.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = strings.fullscreenDesc,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Center Play / Download / Cancel button
            if (isDownloading) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.64f),
                    modifier = Modifier
                        .size(56.dp)
                        .clickable {
                            pendingAutoPlayAfterDownload = false
                            onCancelDownload(docRef.cacheKey)
                        }
                        .testTag("video_cancel_download_${docRef.id}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { (transferState?.progress ?: 0.05f).coerceIn(0.05f, 1f) },
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(42.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.cancelButton,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .size(56.dp)
                        .clickable {
                            if (localPath != null) {
                                inlinePlayerActive = true
                            } else {
                                pendingAutoPlayAfterDownload = true
                                onDownloadVideo(docRef, media.title, media.mimeType, media.fileSizeBytes)
                            }
                        }
                        .testTag("video_play_button_${docRef.id}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (localPath != null) Icons.Rounded.PlayArrow else Icons.Rounded.Download,
                            contentDescription = strings.tapToPlayVideo,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ControlledExoPlayerBox(
    filePath: String,
    initialSeekMs: Long,
    initialDurationMs: Long,
    isFullscreenMode: Boolean,
    strings: AFgramStrings,
    docId: Long,
    onToggleFullscreen: (currentPosMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(filePath))))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
            if (initialSeekMs > 0L) {
                seekTo(initialSeekMs)
            }
            playWhenReady = true
        }
    }

    var isPlaying by remember(filePath) { mutableStateOf(true) }
    var isMuted by remember(filePath) { mutableStateOf(false) }
    var speedIdx by remember(filePath) { mutableIntStateOf(0) }
    var positionMs by remember(filePath) { mutableLongStateOf(initialSeekMs) }
    var durationMs by remember(filePath) { mutableLongStateOf(initialDurationMs) }
    var showControls by remember(filePath) { mutableStateOf(true) }
    var isScrubbing by remember(filePath) { mutableStateOf(false) }

    LaunchedEffect(player, isMuted) {
        player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(player, speedIdx) {
        player.setPlaybackSpeed(VideoPlaybackSpeeds[speedIdx])
    }

    LaunchedEffect(player) {
        while (true) {
            if (!isScrubbing) {
                val dur = player.duration.takeIf { it > 0L } ?: durationMs
                if (dur > 0L) durationMs = dur
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            isPlaying = player.isPlaying
            delay(200L)
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                    showControls = true
                    player.seekTo(0L)
                    player.pause()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable { showControls = !showControls },
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { tv -> player.setVideoTextureView(tv) }
            },
            update = { tv -> player.setVideoTextureView(tv) },
            onRelease = { tv -> player.clearVideoTextureView(tv) },
            modifier = Modifier.fillMaxSize(),
        )

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Center Play / Pause button
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(52.dp)
                        .clickable {
                            if (player.isPlaying) {
                                player.pause()
                                isPlaying = false
                            } else {
                                player.play()
                                isPlaying = true
                            }
                        }
                        .testTag("video_toggle_play_${docId}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = strings.tapToPlayVideo,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                // Bottom Control Bar: Seek bar + time + mute + speed (1x/1.5x/2x) + fullscreen
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            ),
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    val safeMax = durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                        onValueChange = { next ->
                            isScrubbing = true
                            positionMs = next.toLong()
                        },
                        onValueChangeFinished = {
                            player.seekTo(positionMs)
                            isScrubbing = false
                        },
                        valueRange = 0f..safeMax,
                        colors = SliderDefaults.colors(
                            thumbColor = TelegramBlue,
                            activeTrackColor = TelegramBlue,
                            inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .testTag("video_seek_slider_${docId}"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${formatVideoSeconds((positionMs / 1000L).toInt())} / ${formatVideoSeconds((durationMs / 1000L).toInt())}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 4.dp),
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        // Speed Control (1x / 1.5x / 2x)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier
                                .clickable { speedIdx = (speedIdx + 1) % VideoPlaybackSpeeds.size }
                                .padding(horizontal = 2.dp)
                                .testTag("video_speed_button_${docId}"),
                        ) {
                            Text(
                                text = formatSpeedLabel(VideoPlaybackSpeeds[speedIdx]),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }

                        // Mute Toggle
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_mute_button_${docId}"),
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = if (isMuted) strings.unmuteButtonDesc else strings.muteButtonDesc,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }

                        // Fullscreen Toggle
                        IconButton(
                            onClick = {
                                val current = player.currentPosition.coerceAtLeast(0L)
                                player.pause()
                                onToggleFullscreen(current)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_fullscreen_button_${docId}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = if (isFullscreenMode) strings.exitFullscreenDesc else strings.fullscreenDesc,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inline auto-looping, muted, control-free player for GIFs and round video messages (video notes).
 */
@Composable
fun AutoLoopingGifOrVideoNoteCard(
    media: MediaPlaceholder,
    docRef: TelegramDocumentRef,
    fullThumbBitmap: Bitmap?,
    blurredThumbBitmap: Bitmap?,
    transferState: MediaTransferState?,
    strings: AFgramStrings,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onRequestAutoDownload: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
) {
    LaunchedEffect(docRef.cacheKey) {
        onRequestThumbnail(docRef, media.title)
        onRequestAutoDownload(docRef, media.title, media.mimeType, media.fileSizeBytes)
    }

    val isVideoNote = media.kind == MediaKind.VIDEO_NOTE
    val localPath = transferState?.localFilePath?.takeIf { File(it).exists() }
    val isDownloading = transferState?.isDownloading == true

    val containerModifier = if (isVideoNote) {
        Modifier
            .size(210.dp)
            .clip(CircleShape)
            .border(2.dp, TelegramBlue.copy(alpha = 0.65f), CircleShape)
            .background(Color.Black.copy(alpha = 0.2f))
            .testTag("video_note_media_${docRef.id}")
    } else {
        val ratio = if ((media.width ?: 0) > 0 && (media.height ?: 0) > 0) {
            (media.width!!.toFloat() / media.height!!.toFloat()).coerceIn(0.65f, 1.85f)
        } else {
            4f / 3f
        }
        Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 260.dp)
            .aspectRatio(ratio, matchHeightConstraintsFirst = false)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.2f))
            .testTag("gif_media_${docRef.id}")
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center,
    ) {
        if (localPath != null) {
            val context = LocalContext.current
            val player = remember(localPath) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(File(localPath))))
                    repeatMode = Player.REPEAT_MODE_ONE
                    volume = 0f
                    prepare()
                    playWhenReady = true
                }
            }

            DisposableEffect(player) {
                onDispose { player.release() }
            }

            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).also { tv -> player.setVideoTextureView(tv) }
                },
                update = { tv -> player.setVideoTextureView(tv) },
                onRelease = { tv -> player.clearVideoTextureView(tv) },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val displayThumb = fullThumbBitmap ?: blurredThumbBitmap
            if (displayThumb != null) {
                Image(
                    bitmap = displayThumb.asImageBitmap(),
                    contentDescription = if (isVideoNote) strings.mediaVideoNote else strings.mediaGif,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = if (isVideoNote) Icons.Rounded.Videocam else Icons.Rounded.GifBox,
                    contentDescription = if (isVideoNote) strings.mediaVideoNote else strings.mediaGif,
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(36.dp),
                )
            }

            if (isDownloading) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { (transferState?.progress ?: 0.08f).coerceIn(0.08f, 1f) },
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun formatSpeedLabel(speed: Float): String = when (speed) {
    1.5f -> "1.5x"
    2f -> "2x"
    else -> "1x"
}

fun formatVideoSeconds(seconds: Int): String {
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

private fun formatVideoByteSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024f * 1024f * 1024f))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
    else -> "$bytes B"
}
