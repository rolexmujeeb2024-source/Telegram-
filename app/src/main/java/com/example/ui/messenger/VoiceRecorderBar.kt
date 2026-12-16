package com.example.ui.messenger

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.i18n.AFgramStrings
import com.example.services.telegram.VoiceRecordingUiState
import com.example.ui.theme.TelegramBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VoiceHoldToRecordButton(
    strings: AFgramStrings,
    isRecording: Boolean,
    isLocked: Boolean,
    onPermissionDenied: () -> Unit,
    onStartRecording: () -> Boolean,
    onLockRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onFinishAndSend: () -> Unit,
    onTooShortHint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cancelThresholdPx = with(density) { 88.dp.toPx() }
    val lockThresholdPx = with(density) { 68.dp.toPx() }

    val currentStart by rememberUpdatedState(onStartRecording)
    val currentLock by rememberUpdatedState(onLockRecording)
    val currentCancel by rememberUpdatedState(onCancelRecording)
    val currentFinish by rememberUpdatedState(onFinishAndSend)
    val currentTooShort by rememberUpdatedState(onTooShortHint)
    val currentDenied by rememberUpdatedState(onPermissionDenied)
    val currentIsLocked by rememberUpdatedState(isLocked)

    var pendingAfterGrant by remember { androidx.compose.runtime.mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            pendingAfterGrant = false
            currentDenied()
        } else if (pendingAfterGrant) {
            pendingAfterGrant = false
            // User can now hold to record cleanly
        }
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (isRecording) Color(0xFFE53935) else Color.Transparent)
            .scale(if (isRecording) 1.12f else 1f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        pendingAfterGrant = true
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@awaitEachGesture
                    }

                    var recordingStarted = false
                    var canceledOrLocked = false
                    var dragX by mutableFloatStateOf(0f)
                    var dragY by mutableFloatStateOf(0f)

                    val startJob = scope.launch {
                        delay(115L)
                        if (currentStart()) {
                            recordingStarted = true
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }
                        val delta = change.position - change.previousPosition
                        dragX += delta.x
                        dragY += delta.y

                        if (recordingStarted && !canceledOrLocked) {
                            if (dragX < -cancelThresholdPx) {
                                canceledOrLocked = true
                                currentCancel()
                                break
                            } else if (dragY < -lockThresholdPx) {
                                canceledOrLocked = true
                                currentLock()
                                break
                            }
                        }
                    }

                    startJob.cancel()
                    if (!canceledOrLocked) {
                        if (!recordingStarted) {
                            currentTooShort()
                        } else if (!currentIsLocked) {
                            currentFinish()
                        }
                    }
                }
            }
            .testTag("voice_mic_button"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = strings.micButtonDesc,
            tint = if (isRecording) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ActiveVoiceRecordingBar(
    recordingState: VoiceRecordingUiState,
    strings: AFgramStrings,
    onCancelRecording: () -> Unit,
    onSendRecording: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "voicePulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "dotAlpha",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("active_voice_recording_bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(Color(0xFFE53935)),
        )
        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = formatVoiceElapsed(recordingState.elapsedMs),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.width(10.dp))

        LiveRecordingWaveformStrip(
            amplitudes = recordingState.liveAmplitudes,
            modifier = Modifier
                .weight(1f)
                .height(26.dp),
        )

        Spacer(modifier = Modifier.width(8.dp))

        if (recordingState.isLocked) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TelegramBlue.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = strings.voiceLockedLabel,
                        tint = TelegramBlue,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            TextButton(
                onClick = onCancelRecording,
                modifier = Modifier.testTag("voice_cancel_locked_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.cancelButton,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(strings.cancelButton, color = MaterialTheme.colorScheme.error)
            }
            IconButton(
                onClick = onSendRecording,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(TelegramBlue)
                    .testTag("voice_send_locked_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = strings.voiceSendButtonDesc,
                    tint = Color.White,
                )
            }
        } else {
            Text(
                text = "◀ ${strings.voiceSlideToCancel}  •  ▲ ${strings.voiceSlideUpToLock}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
    }
}

@Composable
private fun LiveRecordingWaveformStrip(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barsCount = 24
        val barWidth = (size.width / (barsCount * 1.65f)).coerceAtLeast(2.5f)
        val gap = (size.width - barWidth * barsCount) / (barsCount - 1).coerceAtLeast(1)
        val startIdx = (barsCount - amplitudes.size).coerceAtLeast(0)

        for (i in 0 until barsCount) {
            val amp = if (i >= startIdx && (i - startIdx) < amplitudes.size) {
                amplitudes[i - startIdx]
            } else {
                0.15f
            }
            val barH = (size.height * amp).coerceIn(size.height * 0.14f, size.height)
            val x = i * (barWidth + gap)
            val y = (size.height - barH) / 2f
            drawRoundRect(
                color = TelegramBlue,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

private fun formatVoiceElapsed(ms: Long): String {
    val totalSec = (ms / 1000L).toInt().coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}
