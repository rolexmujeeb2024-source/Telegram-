package com.example.ui.messenger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AFgramStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuteDurationBottomSheet(
    chatTitle: String,
    strings: AFgramStrings,
    onSelectSeconds: (Int) -> Unit,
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
                .padding(bottom = 24.dp)
                .testTag("mute_duration_sheet"),
        ) {
            Text(
                text = chatTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            MuteOptionRow(
                icon = Icons.Rounded.Schedule,
                label = strings.notifMute1Hour,
                testTag = "mute_1h",
                onClick = { onSelectSeconds(3600) },
            )
            MuteOptionRow(
                icon = Icons.Rounded.Schedule,
                label = strings.notifMute8Hours,
                testTag = "mute_8h",
                onClick = { onSelectSeconds(8 * 3600) },
            )
            MuteOptionRow(
                icon = Icons.Rounded.Schedule,
                label = strings.notifMute2Days,
                testTag = "mute_2d",
                onClick = { onSelectSeconds(2 * 86400) },
            )
            MuteOptionRow(
                icon = Icons.Rounded.NotificationsOff,
                label = strings.notifMuteForever,
                testTag = "mute_forever",
                onClick = { onSelectSeconds(Int.MAX_VALUE) },
            )
            MuteOptionRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                label = strings.notifUnmute,
                testTag = "mute_unmute",
                onClick = { onSelectSeconds(0) },
            )
        }
    }
}

@Composable
private fun MuteOptionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
