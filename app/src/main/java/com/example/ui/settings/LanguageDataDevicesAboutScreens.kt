package com.example.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.i18n.AFgramStrings
import com.example.i18n.AppLanguage
import com.example.services.telegram.ActiveSessionInfo
import com.example.ui.messenger.MessengerUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSettingsScreen(
    selectedLanguage: AppLanguage,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.languageLabel, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("language_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backButton)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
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
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = strings.languageSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AppLanguage.entries.forEachIndexed { idx, lang ->
                                val active = lang == selectedLanguage
                                val subtitle = when (lang) {
                                    AppLanguage.ENGLISH -> "English • LTR"
                                    AppLanguage.DARI -> "دری / فارسی • RTL"
                                    AppLanguage.PASHTO -> "پښتو • RTL"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onLanguageSelected(lang) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("settings_lang_option_${lang.code}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = lang.nativeLabel,
                                        tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = lang.nativeLabel,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (idx < AppLanguage.entries.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataAndStorageScreen(
    state: MessengerUiState,
    settings: AppSettings,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onLoadStorageBreakdown: () -> Unit,
    onClearCache: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
) {
    LaunchedEffect(Unit) {
        onLoadStorageBreakdown()
    }
    var showClearConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.dataStorageTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("storage_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backButton)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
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
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Disk Media Cache Card
                item(key = "cache_card") {
                    val breakdown = state.cacheBreakdown
                    val total = breakdown.totalBytes
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = strings.storageUsageTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = formatBytesReadable(total),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("storage_total_size_text"),
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            StorageBreakdownBar(breakdown = breakdown)
                            Spacer(modifier = Modifier.height(12.dp))

                            StorageTypeRow(strings.photosLabel, Color(0xFF2AABEE), breakdown.photosBytes)
                            StorageTypeRow(strings.videosLabel, Color(0xFF8B5CF6), breakdown.videosBytes)
                            StorageTypeRow(strings.filesLabel, Color(0xFF10B981), breakdown.filesBytes)
                            StorageTypeRow(strings.voiceLabel, Color(0xFFF59E0B), breakdown.voiceBytes)
                            if (breakdown.otherBytes > 0L) {
                                StorageTypeRow(strings.otherCacheLabel, Color(0xFF94A3B8), breakdown.otherBytes)
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { showClearConfirm = true },
                                enabled = !state.isLoadingCache && total > 0L,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("clear_cache_button"),
                            ) {
                                if (state.isLoadingCache) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteSweep,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.clearCacheButton)
                                }
                            }
                        }
                    }
                }

                // Auto-download on Wi-Fi
                item(key = "wifi_auto_download") {
                    AutoDownloadRuleCard(
                        title = strings.wifiAutoDownloadTitle,
                        rule = settings.autoDownloadWifi,
                        strings = strings,
                        tagPrefix = "wifi",
                        onRuleChanged = { nextRule ->
                            onUpdateSettings(settings.copy(autoDownloadWifi = nextRule))
                        },
                    )
                }

                // Auto-download on Mobile Data
                item(key = "mobile_auto_download") {
                    AutoDownloadRuleCard(
                        title = strings.mobileAutoDownloadTitle,
                        rule = settings.autoDownloadMobile,
                        strings = strings,
                        tagPrefix = "mobile",
                        onRuleChanged = { nextRule ->
                            onUpdateSettings(settings.copy(autoDownloadMobile = nextRule))
                        },
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(strings.clearCacheButton) },
            text = { Text(strings.clearCacheConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearCache()
                    },
                    modifier = Modifier.testTag("confirm_clear_cache_button"),
                ) {
                    Text(strings.clearCacheButton, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }
}

@Composable
private fun StorageBreakdownBar(breakdown: MediaCacheBreakdown) {
    val total = breakdown.totalBytes.coerceAtLeast(1L).toFloat()
    val segments = listOf(
        breakdown.photosBytes / total to Color(0xFF2AABEE),
        breakdown.videosBytes / total to Color(0xFF8B5CF6),
        breakdown.filesBytes / total to Color(0xFF10B981),
        breakdown.voiceBytes / total to Color(0xFFF59E0B),
        breakdown.otherBytes / total to Color(0xFF94A3B8),
    ).filter { it.first > 0.01f }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        if (segments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize())
        } else {
            segments.forEach { (fraction, color) ->
                Box(
                    modifier = Modifier
                        .weight(fraction)
                        .height(10.dp)
                        .background(color),
                )
            }
        }
    }
}

@Composable
private fun StorageTypeRow(label: String, dotColor: Color, bytes: Long) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatBytesReadable(bytes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AutoDownloadRuleCard(
    title: String,
    rule: AutoDownloadRule,
    strings: AFgramStrings,
    tagPrefix: String,
    onRuleChanged: (AutoDownloadRule) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsSwitchRow(
                label = strings.photosLabel,
                checked = rule.photos,
                testTag = "${tagPrefix}_auto_photos",
                onCheckedChange = { onRuleChanged(rule.copy(photos = it)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsSwitchRow(
                label = strings.videosLabel,
                checked = rule.videos,
                testTag = "${tagPrefix}_auto_videos",
                onCheckedChange = { onRuleChanged(rule.copy(videos = it)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsSwitchRow(
                label = strings.filesLabel,
                checked = rule.files,
                testTag = "${tagPrefix}_auto_files",
                onCheckedChange = { onRuleChanged(rule.copy(files = it)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SettingsSwitchRow(
                label = strings.voiceLabel,
                checked = rule.voice,
                testTag = "${tagPrefix}_auto_voice",
                onCheckedChange = { onRuleChanged(rule.copy(voice = it)) },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = String.format(strings.maxFileSizeFormat, rule.maxFileSizeMb),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Slider(
                value = rule.maxFileSizeMb.toFloat(),
                onValueChange = { onRuleChanged(rule.copy(maxFileSizeMb = it.roundToInt().coerceIn(1, 100))) },
                valueRange = 1f..100f,
                modifier = Modifier.testTag("${tagPrefix}_max_size_slider"),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesSettingsScreen(
    state: MessengerUiState,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onLoadSessions: () -> Unit,
    onTerminateSession: (Long) -> Unit,
    onTerminateAllOtherSessions: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onLoadSessions()
    }
    var showTerminateAllConfirm by remember { mutableStateOf(false) }

    val currentSession = state.activeSessions.firstOrNull { it.isCurrent }
    val otherSessions = state.activeSessions.filterNot { it.isCurrent }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.devicesTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("devices_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backButton)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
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
            if (state.isLoadingSessions && state.activeSessions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    currentSession?.let { current ->
                        item(key = "current_session") {
                            SessionCard(
                                session = current,
                                strings = strings,
                                onTerminate = null,
                            )
                        }
                    }

                    if (otherSessions.isNotEmpty()) {
                        item(key = "terminate_all_button") {
                            OutlinedButton(
                                onClick = { showTerminateAllConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("terminate_all_sessions_button"),
                            ) {
                                Text(strings.terminateAllOtherButton)
                            }
                        }

                        item(key = "other_sessions_header") {
                            Text(
                                text = strings.otherSessionsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }

                        items(otherSessions, key = { it.hash }) { session ->
                            SessionCard(
                                session = session,
                                strings = strings,
                                onTerminate = { onTerminateSession(session.hash) },
                            )
                        }
                    } else {
                        item(key = "no_other_sessions") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = strings.noOtherSessions,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTerminateAllConfirm) {
        AlertDialog(
            onDismissRequest = { showTerminateAllConfirm = false },
            title = { Text(strings.terminateAllOtherButton) },
            text = { Text(strings.terminateAllConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTerminateAllConfirm = false
                        onTerminateAllOtherSessions()
                    },
                    modifier = Modifier.testTag("confirm_terminate_all_sessions"),
                ) {
                    Text(strings.terminateSessionButton, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTerminateAllConfirm = false }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }
}

@Composable
private fun SessionCard(
    session: ActiveSessionInfo,
    strings: AFgramStrings,
    onTerminate: (() -> Unit)?,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_card_${session.hash}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (session.isCurrent) Icons.Rounded.PhoneAndroid else Icons.Rounded.Devices,
                            contentDescription = session.deviceModel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = session.deviceModel.ifBlank { session.platform },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (session.isCurrent) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = strings.currentSessionBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(session.appName)
                            if (session.appVersion.isNotBlank()) append(" ${session.appVersion}")
                            if (session.systemVersion.isNotBlank()) append(" • ${session.systemVersion}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = buildString {
                            if (session.country.isNotBlank()) append(session.country)
                            if (session.region.isNotBlank()) append(", ${session.region}")
                            if (session.ip.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(session.ip)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!session.isCurrent && session.dateActive > 0) {
                        Text(
                            text = "${strings.lastActivePrefix} ${formatSessionDate(session.dateActive)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (onTerminate != null) {
                    TextButton(
                        onClick = onTerminate,
                        modifier = Modifier.testTag("terminate_session_${session.hash}"),
                    ) {
                        Text(strings.terminateSessionButton, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSettingsScreen(
    strings: AFgramStrings,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.aboutTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("about_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backButton)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("about_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = strings.appName,
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format(strings.versionLabel, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.unofficialNotice,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.mtprotoLayerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun formatBytesReadable(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

private fun formatSessionDate(epochSeconds: Int): String {
    if (epochSeconds <= 0) return ""
    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return fmt.format(Date(epochSeconds.toLong() * 1000L))
}
