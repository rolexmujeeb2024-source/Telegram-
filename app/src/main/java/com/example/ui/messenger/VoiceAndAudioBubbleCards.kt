package com.example.ui.messenger

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.TelegramDocumentRef
import com.example.ui.theme.TelegramBlue
import java.io.File
import java.util.Locale

data class AudioPlaybackUiState(
    val activeMessageId: Int? = null,
    val activeCacheKey: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
)

@Composable
fun VoiceMessageBubbleCard(
    messageId: Int,
    media: MediaPlaceholder,
    docRef: TelegramDocumentRef,
    isOutgoing: Boolean,
    transferState: MediaTransferState?,
    audioState: AudioPlaybackUiState,
    strings: AFgramStrings,
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit,
    onTogglePlayVoice: (Int, TelegramDocumentRef, MediaPlaceholder) -> Unit,
    onCancelDownload: (String) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
) {
    LaunchedEffect(docRef.cacheKey) {
        onCheckCachedMedia(docRef, media.title, media.mimeType ?: "audio/ogg")
    }

    val isDownloading = transferState?.isDownloading == true
    val isCached = transferState?.localFilePath?.let { File(it).exists() } == true
    val isThisActive = audioState.activeMessageId == messageId
    val isPlayingNow = isThisActive && audioState.isPlaying

    val totalMs = when {
        isThisActive && audioState.durationMs > 0L -> audioState.durationMs
        (media.durationSeconds ?: 0) > 0 -> media.durationSeconds!!.toLong() * 1000L
        else -> 1000L
    }
    val currentMs = if (isThisActive) audioState.positionMs.coerceIn(0L, totalMs) else 0L
    val progress = if (isThisActive && totalMs > 0L) (currentMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f

    val circleBg = if (isOutgoing) Color.White else TelegramBlue
    val circleTint = if (isOutgoing) TelegramBlue else Color.White
    val activeBarColor = if (isOutgoing) Color.White else TelegramBlue
    val inactiveBarColor = if (isOutgoing) Color.White.copy(alpha = 0.36f) else TelegramBlue.copy(alpha = 0.28f)
    val subColor = if (isOutgoing) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant

    val bars = if (media.waveformBars.isNotEmpty()) {
        media.waveformBars
    } else {
        List(32) { idx ->
            0.25f + 0.55f * kotlin.math.abs(kotlin.math.sin(idx * 0.45f))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("voice_media_${docRef.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(circleBg)
                .clickable {
                    if (isDownloading) {
                        onCancelDownload(docRef.cacheKey)
                    } else {
                        onTogglePlayVoice(messageId, docRef, media)
                    }
                }
                .testTag("voice_play_button_$messageId"),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isDownloading -> {
                    CircularProgressIndicator(
                        progress = { (transferState?.progress ?: 0.08f).coerceIn(0.08f, 1f) },
                        color = circleTint,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.cancelButton,
                        tint = circleTint,
                        modifier = Modifier.size(16.dp),
                    )
                }

                isPlayingNow -> {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = strings.pauseVoiceDesc,
                        tint = circleTint,
                        modifier = Modifier.size(24.dp),
                    )
                }

                !isCached -> {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = strings.playVoiceDesc,
                        tint = circleTint,
                        modifier = Modifier.size(24.dp),
                    )
                }

                else -> {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = strings.playVoiceDesc,
                        tint = circleTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            WaveformProgressBar(
                bars = bars,
                progress = progress,
                activeColor = activeBarColor,
                inactiveColor = inactiveBarColor,
                interactive = isThisActive,
                onSeekFraction = onSeekFraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val timeText = if (isThisActive) {
                    "${formatAudioSeconds((currentMs / 1000L).toInt())} / ${formatAudioSeconds((totalMs / 1000L).toInt())}"
                } else {
                    formatAudioSeconds((totalMs / 1000L).toInt())
                }
                Text(
                    text = timeText,
                    fontSize = 11.5.sp,
                    color = subColor,
                )

                if (isThisActive || isCached) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isOutgoing) Color.White.copy(alpha = 0.22f) else TelegramBlue.copy(alpha = 0.14f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCycleSpeed)
                            .testTag("voice_speed_toggle_$messageId"),
                    ) {
                        Text(
                            text = formatAudioSpeed(audioState.speed),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOutgoing) Color.White else TelegramBlue,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AudioMusicBubbleCard(
    messageId: Int,
    media: MediaPlaceholder,
    docRef: TelegramDocumentRef,
    isOutgoing: Boolean,
    transferState: MediaTransferState?,
    audioState: AudioPlaybackUiState,
    strings: AFgramStrings,
    onCheckCachedMedia: (TelegramDocumentRef, String?, String?) -> Unit,
    onTogglePlayAudio: (Int, TelegramDocumentRef, MediaPlaceholder) -> Unit,
    onCancelDownload: (String) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
) {
    LaunchedEffect(docRef.cacheKey) {
        onCheckCachedMedia(docRef, media.title, media.mimeType ?: "audio/mpeg")
    }

    val isDownloading = transferState?.isDownloading == true
    val isCached = transferState?.localFilePath?.let { File(it).exists() } == true
    val isThisActive = audioState.activeMessageId == messageId
    val isPlayingNow = isThisActive && audioState.isPlaying

    val totalMs = when {
        isThisActive && audioState.durationMs > 0L -> audioState.durationMs
        (media.durationSeconds ?: 0) > 0 -> media.durationSeconds!!.toLong() * 1000L
        else -> 1000L
    }
    val currentMs = if (isThisActive) audioState.positionMs.coerceIn(0L, totalMs) else 0L
    val sliderFraction = if (isThisActive && totalMs > 0L) {
        (currentMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val cardBg = if (isOutgoing) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer
    val circleBg = if (isOutgoing) Color.White else TelegramBlue
    val circleTint = if (isOutgoing) TelegramBlue else Color.White
    val primaryText = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryText = if (isOutgoing) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("audio_media_${docRef.id}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(circleBg)
                    .clickable {
                        if (isDownloading) {
                            onCancelDownload(docRef.cacheKey)
                        } else {
                            onTogglePlayAudio(messageId, docRef, media)
                        }
                    }
                    .testTag("audio_play_button_$messageId"),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isDownloading -> {
                        CircularProgressIndicator(
                            progress = { (transferState?.progress ?: 0.08f).coerceIn(0.08f, 1f) },
                            color = circleTint,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.cancelButton,
                            tint = circleTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    isPlayingNow -> {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = strings.pauseVoiceDesc,
                            tint = circleTint,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    !isCached -> {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = strings.downloadFileButton,
                            tint = circleTint,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = strings.playVoiceDesc,
                            tint = circleTint,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Audiotrack,
                        contentDescription = null,
                        tint = if (isOutgoing) Color.White.copy(alpha = 0.85f) else TelegramBlue,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = media.title?.takeIf { it.isNotBlank() } ?: strings.mediaAudio,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val durLabel = media.durationSeconds?.takeIf { it > 0 }?.let { formatAudioSeconds(it) }
                val sizeLabel = media.fileSizeBytes?.takeIf { it > 0L }?.let { formatAudioBytes(it) }
                val sub = when {
                    isThisActive -> "${formatAudioSeconds((currentMs / 1000L).toInt())} / ${formatAudioSeconds((totalMs / 1000L).toInt())}"
                    else -> listOfNotNull(durLabel, sizeLabel).joinToString(" • ").ifBlank { strings.mediaAudio }
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isThisActive || isCached) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isOutgoing) Color.White.copy(alpha = 0.22f) else TelegramBlue.copy(alpha = 0.14f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCycleSpeed)
                        .testTag("audio_speed_toggle_$messageId"),
                ) {
                    Text(
                        text = formatAudioSpeed(audioState.speed),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOutgoing) Color.White else TelegramBlue,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
        }

        if (isThisActive) {
            Slider(
                value = sliderFraction,
                onValueChange = { frac -> onSeekFraction(frac) },
                colors = SliderDefaults.colors(
                    thumbColor = if (isOutgoing) Color.White else TelegramBlue,
                    activeTrackColor = if (isOutgoing) Color.White else TelegramBlue,
                    inactiveTrackColor = if (isOutgoing) Color.White.copy(alpha = 0.3f) else TelegramBlue.copy(alpha = 0.25f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
            )
        }
    }
}

@Composable
private fun WaveformProgressBar(
    bars: List<Float>,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    interactive: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.then(
            if (interactive) {
                Modifier.pointerInput(bars) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekFraction(frac)
                    }
                }
            } else {
                Modifier
            },
        ),
    ) {
        val count = bars.size.coerceAtLeast(1)
        val totalW = size.width
        val barW = (totalW / (count * 1.75f)).coerceAtLeast(2.2f)
        val gap = if (count > 1) (totalW - barW * count) / (count - 1) else 0f
        val playedThreshold = progress * count

        for (i in 0 until count) {
            val amp = bars[i].coerceIn(0.10f, 1f)
            val barH = (size.height * amp).coerceIn(size.height * 0.16f, size.height)
            val x = i * (barW + gap)
            val y = (size.height - barH) / 2f
            val color = if (i < playedThreshold) activeColor else inactiveColor
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

fun findNextVoiceMessage(messagesDescending: List<ChatMessage>, currentMessageId: Int): ChatMessage? {
    val chronologicalVoices = messagesDescending
        .filter { it.media?.kind == com.example.services.telegram.MediaKind.VOICE && it.media.documentRef != null }
        .sortedBy { it.id }
    val idx = chronologicalVoices.indexOfFirst { it.id == currentMessageId }
    if (idx < 0 || idx + 1 >= chronologicalVoices.size) return null
    return chronologicalVoices[idx + 1]
}

private fun formatAudioSeconds(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", safe / 60, safe % 60)
}

private fun formatAudioSpeed(speed: Float): String = when {
    speed >= 1.9f -> "2x"
    speed >= 1.4f -> "1.5x"
    else -> "1x"
}

private fun formatAudioBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
    else -> "$bytes B"
}
