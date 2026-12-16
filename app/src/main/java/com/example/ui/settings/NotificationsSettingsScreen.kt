package com.example.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.NotificationHelper
import com.example.services.telegram.TlIds
import com.example.ui.messenger.MessengerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSettingsScreen(
    state: MessengerUiState,
    settings: AppSettings,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onLoadScopeSettings: () -> Unit,
    onToggleScope: (Int, Boolean) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var showPrePermissionDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (!granted) {
            onShowToast(strings.notifPermissionDeniedMsg)
        }
    }

    LaunchedEffect(Unit) {
        hasPermission = NotificationHelper.hasNotificationPermission(context)
        onLoadScopeSettings()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.notificationsTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notifications_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.backButton,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("notifications_settings_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.isLoadingNotifySettings) {
                    item(key = "notif_loading") {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                // System Permission Status Card
                item(key = "notif_permission_card") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (hasPermission) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (hasPermission) {
                                        Icons.Rounded.NotificationsActive
                                    } else {
                                        Icons.Rounded.NotificationsOff
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (hasPermission) {
                                        strings.notifPermissionGrantedBadge
                                    } else {
                                        strings.notifPermissionTitle
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasPermission) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                )
                            }
                            if (!hasPermission) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = strings.notifPermissionBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            showPrePermissionDialog = true
                                        }
                                    },
                                    modifier = Modifier.testTag("notifications_request_permission_button"),
                                ) {
                                    Text(strings.enableNotificationsButton)
                                }
                            }
                        }
                    }
                }

                // Telegram Scope Toggles (account.getNotifySettings / updateNotifySettings)
                item(key = "notif_scopes_card") {
                    val privateEnabled = !state.scopeNotifyUsersMuted && settings.notifications.privateChats
                    val groupsEnabled = !state.scopeNotifyChatsMuted && settings.notifications.groups
                    val channelsEnabled = !state.scopeNotifyChannelsMuted && settings.notifications.channels

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            NotifSwitchRow(
                                label = strings.notifPrivateChats,
                                checked = privateEnabled,
                                testTag = "notif_toggle_private",
                                onCheckedChange = { enabled ->
                                    onToggleScope(TlIds.INPUT_NOTIFY_USERS, enabled)
                                    onUpdateSettings(
                                        settings.copy(
                                            notifications = settings.notifications.copy(privateChats = enabled),
                                        ),
                                    )
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            NotifSwitchRow(
                                label = strings.notifGroups,
                                checked = groupsEnabled,
                                testTag = "notif_toggle_groups",
                                onCheckedChange = { enabled ->
                                    onToggleScope(TlIds.INPUT_NOTIFY_CHATS, enabled)
                                    onUpdateSettings(
                                        settings.copy(
                                            notifications = settings.notifications.copy(groups = enabled),
                                        ),
                                    )
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            NotifSwitchRow(
                                label = strings.notifChannels,
                                checked = channelsEnabled,
                                testTag = "notif_toggle_channels",
                                onCheckedChange = { enabled ->
                                    onToggleScope(TlIds.INPUT_NOTIFY_BROADCASTS, enabled)
                                    onUpdateSettings(
                                        settings.copy(
                                            notifications = settings.notifications.copy(channels = enabled),
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }

                // Message Preview & Sound Toggles
                item(key = "notif_behavior_card") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            NotifSwitchRow(
                                label = strings.notifMessagePreview,
                                checked = settings.notifications.messagePreview,
                                testTag = "notif_toggle_preview",
                                onCheckedChange = { enabled ->
                                    onUpdateSettings(
                                        settings.copy(
                                            notifications = settings.notifications.copy(messagePreview = enabled),
                                        ),
                                    )
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            NotifSwitchRow(
                                label = strings.notifSound,
                                checked = settings.notifications.soundEnabled,
                                testTag = "notif_toggle_sound",
                                onCheckedChange = { enabled ->
                                    onUpdateSettings(
                                        settings.copy(
                                            notifications = settings.notifications.copy(soundEnabled = enabled),
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPrePermissionDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AlertDialog(
            onDismissRequest = { showPrePermissionDialog = false },
            title = { Text(strings.notifPermissionTitle) },
            text = { Text(strings.notifPermissionBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPrePermissionDialog = false
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                ) {
                    Text(strings.enableNotificationsButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrePermissionDialog = false }) {
                    Text(strings.notNowButton)
                }
            },
        )
    }
}

@Composable
private fun NotifSwitchRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
