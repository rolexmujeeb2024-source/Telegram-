package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.DialogItem
import com.example.services.telegram.UserPresence
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramBlueDark
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val AvatarGradients: List<Pair<Color, Color>> = listOf(
    Color(0xFFFF845E) to Color(0xFFD45246), // Coral Red
    Color(0xFFFFB25E) to Color(0xFFE07A2F), // Warm Amber
    Color(0xFFB694F9) to Color(0xFF6C61DF), // Royal Violet
    Color(0xFF8BE27B) to Color(0xFF3CAE5E), // Emerald Leaf
    Color(0xFF63D0F9) to Color(0xFF2AABEE), // Telegram Sky
    Color(0xFF65B9F5) to Color(0xFF2A7DE1), // Ocean Blue
    Color(0xFFF681A6) to Color(0xFFD64B7B), // Rose Pink
)

private val GroupSenderColors: List<Color> = listOf(
    Color(0xFFE15D50),
    Color(0xFFE08B33),
    Color(0xFF8E6CE8),
    Color(0xFF39A85B),
    Color(0xFF2697D4),
    Color(0xFFD94F83),
    Color(0xFF2CA6A4),
)

fun senderColorForId(senderId: Long): Color =
    GroupSenderColors[(abs(senderId) % GroupSenderColors.size).toInt()]

@Composable
fun PeerAvatar(
    title: String,
    initials: String,
    colorIndex: Int,
    bitmap: Bitmap?,
    size: Dp = 50.dp,
    isOnline: Boolean = false,
    isSavedMessages: Boolean = false,
    onlineRingColor: Color = MaterialTheme.colorScheme.surface,
    modifier: Modifier = Modifier,
) {
    val pair = AvatarGradients[abs(colorIndex) % AvatarGradients.size]
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (isSavedMessages) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(TelegramBlue, TelegramBlueDark))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.48f),
                )
            }
        } else if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(pair.first, pair.second))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.36f).sp,
                    maxLines = 1,
                )
            }
        }

        if (isOnline && !isSavedMessages) {
            val dotSize = (size.value * 0.27f).dp.coerceIn(11.dp, 15.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(onlineRingColor)
                    .border(2.dp, onlineRingColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize - 4.dp)
                        .clip(CircleShape)
                        .background(SuccessGreen),
                )
            }
        }
    }
}

@Composable
fun VerifiedBadge(
    contentDescription: String = "Verified",
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = contentDescription,
        tint = TelegramBlue,
        modifier = modifier.size(size),
    )
}

@Composable
fun MessageStatusTicks(
    isRead: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    Icon(
        imageVector = if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
        contentDescription = if (isRead) "Read" else "Sent",
        tint = tint,
        modifier = modifier.size(size),
    )
}

fun formatDialogTime(epochSeconds: Int): String {
    if (epochSeconds <= 0) return ""
    val msgCal = Calendar.getInstance().apply { timeInMillis = epochSeconds * 1000L }
    val nowCal = Calendar.getInstance()
    val date = Date(epochSeconds * 1000L)

    return when {
        isSameDayCal(msgCal, nowCal) -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        nowCal.timeInMillis - msgCal.timeInMillis < 6 * 24 * 3600 * 1000L ->
            SimpleDateFormat("EEE", Locale.getDefault()).format(date)
        msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) ->
            SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(date)
    }
}

fun formatMessageTime(epochSeconds: Int): String {
    if (epochSeconds <= 0) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochSeconds * 1000L))
}

fun formatDateSeparator(epochSeconds: Int, strings: AFgramStrings): String {
    val msgCal = Calendar.getInstance().apply { timeInMillis = epochSeconds * 1000L }
    val nowCal = Calendar.getInstance()
    if (isSameDayCal(msgCal, nowCal)) return strings.todayLabel

    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (isSameDayCal(msgCal, yesterdayCal)) return strings.yesterdayLabel

    val date = Date(epochSeconds * 1000L)
    return if (msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)) {
        SimpleDateFormat("MMMM d", Locale.getDefault()).format(date)
    } else {
        SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(date)
    }
}

fun isSameDay(epochSecA: Int, epochSecB: Int): Boolean {
    val calA = Calendar.getInstance().apply { timeInMillis = epochSecA * 1000L }
    val calB = Calendar.getInstance().apply { timeInMillis = epochSecB * 1000L }
    return isSameDayCal(calA, calB)
}

private fun isSameDayCal(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

fun formatDialogSubtitle(
    dialog: DialogItem,
    typing: TypingNotice?,
    strings: AFgramStrings,
): String {
    if (typing != null) {
        return if (dialog.isGroup && !typing.senderName.isNullOrBlank()) {
            "${typing.senderName} ${strings.statusTyping}"
        } else {
            strings.statusTyping
        }
    }
    if (dialog.isChannel && !dialog.isGroup) {
        val count = dialog.participantsCount
        return if (count != null && count > 0) {
            String.format(strings.statusSubscribersCount, count)
        } else {
            strings.folderChannels
        }
    }
    if (dialog.isGroup) {
        val count = dialog.participantsCount
        return if (count != null && count > 0) {
            String.format(strings.statusMembersCount, count)
        } else {
            strings.folderGroups
        }
    }
    return when (val p = dialog.presence) {
        is UserPresence.Online -> strings.statusOnline
        is UserPresence.Offline -> "${strings.statusLastSeenPrefix}${formatDialogTime(p.wasOnline)}"
        UserPresence.Recently -> strings.statusLastSeenRecently
        UserPresence.LastWeek -> strings.statusLastSeenWeek
        UserPresence.LastMonth -> strings.statusLastSeenMonth
        UserPresence.Unknown -> strings.statusLastSeenRecently
    }
}
