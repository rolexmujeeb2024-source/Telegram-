package com.example.ui.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSettingsScreen(
    settings: AppSettings,
    isDarkTheme: Boolean,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onSaveCustomWallpaperUri: suspend (Uri) -> String?,
    onLoadWallpaperBitmap: suspend (String?, Boolean) -> Bitmap?,
) {
    val scope = rememberCoroutineScope()
    var activeWallpaperBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewCandidate by remember { mutableStateOf<ChatWallpaperConfig?>(null) }

    LaunchedEffect(settings.wallpaper.customImagePath, settings.wallpaper.blurred, settings.wallpaper.type) {
        activeWallpaperBitmap = if (settings.wallpaper.type == WallpaperType.CUSTOM_IMAGE &&
            !settings.wallpaper.customImagePath.isNullOrBlank()
        ) {
            onLoadWallpaperBitmap(settings.wallpaper.customImagePath, settings.wallpaper.blurred)
        } else {
            null
        }
    }

    val customWallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = onSaveCustomWallpaperUri(uri)
                if (savedPath != null) {
                    previewCandidate = ChatWallpaperConfig(
                        type = WallpaperType.CUSTOM_IMAGE,
                        presetId = WallpaperCatalog.DefaultPreset.id,
                        customImagePath = savedPath,
                        blurred = settings.wallpaper.blurred,
                    )
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.chatSettingsTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_settings_back_button"),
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
                // Live Bubble & Wallpaper Preview
                item(key = "live_preview") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .testTag("chat_settings_live_preview"),
                        ) {
                            ChatWallpaperBackground(
                                wallpaper = settings.wallpaper,
                                isDarkTheme = isDarkTheme,
                                customBitmap = activeWallpaperBitmap,
                            )
                            PreviewChatBubblesColumn(
                                settings = settings,
                                isDarkTheme = isDarkTheme,
                                strings = strings,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                            )
                        }
                    }
                }

                // Theme Picker (Light, Dark, Auto)
                item(key = "theme_picker") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = strings.themeSectionTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ThemeChoiceChip(
                                    label = strings.themeLight,
                                    icon = Icons.Rounded.LightMode,
                                    selected = settings.themeMode == ThemeMode.LIGHT,
                                    testTag = "theme_mode_light",
                                    onClick = { onUpdateSettings(settings.copy(themeMode = ThemeMode.LIGHT)) },
                                    modifier = Modifier.weight(1f),
                                )
                                ThemeChoiceChip(
                                    label = strings.themeDark,
                                    icon = Icons.Rounded.DarkMode,
                                    selected = settings.themeMode == ThemeMode.DARK,
                                    testTag = "theme_mode_dark",
                                    onClick = { onUpdateSettings(settings.copy(themeMode = ThemeMode.DARK)) },
                                    modifier = Modifier.weight(1f),
                                )
                                ThemeChoiceChip(
                                    label = strings.themeAuto,
                                    icon = Icons.Rounded.BrightnessAuto,
                                    selected = settings.themeMode == ThemeMode.SYSTEM,
                                    testTag = "theme_mode_auto",
                                    onClick = { onUpdateSettings(settings.copy(themeMode = ThemeMode.SYSTEM)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 8-Preset Accent Color Picker
                item(key = "accent_picker") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = strings.accentColorTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(AccentPalette.Presets.indices.toList()) { idx ->
                                    val preset = AccentPalette.Presets[idx]
                                    val selected = settings.accentColorIndex == idx
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(preset.primary)
                                            .border(
                                                width = if (selected) 3.dp else 0.dp,
                                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                shape = CircleShape,
                                            )
                                            .clickable {
                                                onUpdateSettings(settings.copy(accentColorIndex = idx))
                                            }
                                            .testTag("accent_swatch_$idx"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = preset.label,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Chat Wallpaper Picker (Default, Solids, Gradients, Patterns, Custom Photo, Blur toggle)
                item(key = "wallpaper_picker") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = strings.chatWallpaperTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                OutlinedButton(
                                    onClick = {
                                        customWallpaperLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("upload_custom_wallpaper_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.wallpaperUploadCustom, style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            WallpaperCategoryRow(
                                label = "${strings.wallpaperDefault} & ${strings.wallpaperSolids}",
                                presets = listOf(WallpaperCatalog.DefaultPreset) + WallpaperCatalog.SolidPresets,
                                activeWallpaper = settings.wallpaper,
                                isDarkTheme = isDarkTheme,
                                onSelectPreset = { preset ->
                                    previewCandidate = ChatWallpaperConfig(
                                        type = preset.type,
                                        presetId = preset.id,
                                        customImagePath = null,
                                        blurred = settings.wallpaper.blurred,
                                    )
                                },
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            WallpaperCategoryRow(
                                label = strings.wallpaperGradients,
                                presets = WallpaperCatalog.GradientPresets,
                                activeWallpaper = settings.wallpaper,
                                isDarkTheme = isDarkTheme,
                                onSelectPreset = { preset ->
                                    previewCandidate = ChatWallpaperConfig(
                                        type = preset.type,
                                        presetId = preset.id,
                                        customImagePath = null,
                                        blurred = settings.wallpaper.blurred,
                                    )
                                },
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            WallpaperCategoryRow(
                                label = strings.wallpaperPatterns,
                                presets = WallpaperCatalog.PatternPresets,
                                activeWallpaper = settings.wallpaper,
                                isDarkTheme = isDarkTheme,
                                onSelectPreset = { preset ->
                                    previewCandidate = ChatWallpaperConfig(
                                        type = preset.type,
                                        presetId = preset.id,
                                        customImagePath = null,
                                        blurred = settings.wallpaper.blurred,
                                    )
                                },
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            SettingsSwitchRow(
                                label = strings.wallpaperBlurToggle,
                                checked = settings.wallpaper.blurred,
                                testTag = "wallpaper_blur_toggle",
                                onCheckedChange = { blurred ->
                                    onUpdateSettings(
                                        settings.copy(
                                            wallpaper = settings.wallpaper.copy(blurred = blurred),
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }

                // Message Text Size & Bubble Corner Radius Sliders
                item(key = "typography_bubbles") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = strings.messageTextSizeTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${settings.messageTextSizeSp} px",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = settings.messageTextSizeSp.toFloat(),
                                onValueChange = { value ->
                                    onUpdateSettings(settings.copy(messageTextSizeSp = value.roundToInt().coerceIn(12, 20)))
                                },
                                valueRange = 12f..20f,
                                steps = 7,
                                modifier = Modifier.testTag("text_size_slider"),
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = strings.bubbleRadiusTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${settings.bubbleCornerRadiusDp} dp",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = settings.bubbleCornerRadiusDp.toFloat(),
                                onValueChange = { value ->
                                    onUpdateSettings(settings.copy(bubbleCornerRadiusDp = value.roundToInt().coerceIn(4, 24)))
                                },
                                valueRange = 4f..24f,
                                steps = 9,
                                modifier = Modifier.testTag("bubble_radius_slider"),
                            )
                        }
                    }
                }

                // Behavior Toggles
                item(key = "behavior_toggles") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingsSwitchRow(
                                label = strings.sendWithEnterToggle,
                                checked = settings.sendWithEnter,
                                testTag = "toggle_send_with_enter",
                                onCheckedChange = { onUpdateSettings(settings.copy(sendWithEnter = it)) },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            SettingsSwitchRow(
                                label = strings.animationsToggle,
                                checked = settings.animationsEnabled,
                                testTag = "toggle_animations",
                                onCheckedChange = { onUpdateSettings(settings.copy(animationsEnabled = it)) },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            SettingsSwitchRow(
                                label = strings.emojiSuggestionsToggle,
                                checked = settings.showEmojiSuggestions,
                                testTag = "toggle_emoji_suggestions",
                                onCheckedChange = { onUpdateSettings(settings.copy(showEmojiSuggestions = it)) },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            SettingsSwitchRow(
                                label = strings.largeEmojiToggle,
                                checked = settings.largeEmoji,
                                testTag = "toggle_large_emoji",
                                onCheckedChange = { onUpdateSettings(settings.copy(largeEmoji = it)) },
                            )
                        }
                    }
                }
            }
        }
    }

    previewCandidate?.let { candidate ->
        WallpaperPreviewModal(
            candidate = candidate,
            settings = settings,
            isDarkTheme = isDarkTheme,
            strings = strings,
            onLoadWallpaperBitmap = onLoadWallpaperBitmap,
            onDismiss = { previewCandidate = null },
            onApply = { finalConfig ->
                previewCandidate = null
                onUpdateSettings(settings.copy(wallpaper = finalConfig))
            },
        )
    }
}

@Composable
private fun PreviewChatBubblesColumn(
    settings: AppSettings,
    isDarkTheme: Boolean,
    strings: AFgramStrings,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val radius = settings.bubbleCornerRadiusDp.coerceIn(4, 24).dp
    val tail = minOf(4, settings.bubbleCornerRadiusDp).coerceAtLeast(2).dp
    val textSp = settings.messageTextSizeSp.coerceIn(12, 20).sp
    val lineSp = (settings.messageTextSizeSp + 5).sp

    val incomingBg = if (isDarkTheme) Color(0xFF182533) else Color.White
    val outgoingBg = if (isDarkTheme) lerp(Color(0xFF182533), accent, 0.50f) else accent

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = tail, bottomEnd = radius),
            color = incomingBg,
            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 260.dp),
        ) {
            Text(
                text = strings.previewIncomingSample,
                fontSize = textSp,
                lineHeight = lineSp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = radius, bottomEnd = tail),
                color = outgoingBg,
                shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                modifier = Modifier.widthIn(max = 260.dp),
            ) {
                Text(
                    text = strings.previewOutgoingSample,
                    fontSize = textSp,
                    lineHeight = lineSp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ThemeChoiceChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun WallpaperCategoryRow(
    label: String,
    presets: List<WallpaperPreset>,
    activeWallpaper: ChatWallpaperConfig,
    isDarkTheme: Boolean,
    onSelectPreset: (WallpaperPreset) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(presets, key = { it.id }) { preset ->
                val isSelected = activeWallpaper.type != WallpaperType.CUSTOM_IMAGE &&
                    activeWallpaper.presetId == preset.id
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 94.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onSelectPreset(preset) }
                        .testTag("wallpaper_preset_${preset.id}"),
                ) {
                    ChatWallpaperBackground(
                        wallpaper = ChatWallpaperConfig(
                            type = preset.type,
                            presetId = preset.id,
                            blurred = false,
                        ),
                        isDarkTheme = isDarkTheme,
                        customBitmap = null,
                    )
                    if (isSelected) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .size(22.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperPreviewModal(
    candidate: ChatWallpaperConfig,
    settings: AppSettings,
    isDarkTheme: Boolean,
    strings: AFgramStrings,
    onLoadWallpaperBitmap: suspend (String?, Boolean) -> Bitmap?,
    onDismiss: () -> Unit,
    onApply: (ChatWallpaperConfig) -> Unit,
) {
    var localConfig by remember(candidate) { mutableStateOf(candidate) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(localConfig.customImagePath, localConfig.blurred, localConfig.type) {
        previewBitmap = if (localConfig.type == WallpaperType.CUSTOM_IMAGE &&
            !localConfig.customImagePath.isNullOrBlank()
        ) {
            onLoadWallpaperBitmap(localConfig.customImagePath, localConfig.blurred)
        } else {
            null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .testTag("wallpaper_preview_dialog"),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = strings.wallpaperPreviewTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(18.dp)),
                ) {
                    ChatWallpaperBackground(
                        wallpaper = localConfig,
                        isDarkTheme = isDarkTheme,
                        customBitmap = previewBitmap,
                    )
                    PreviewChatBubblesColumn(
                        settings = settings,
                        isDarkTheme = isDarkTheme,
                        strings = strings,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                SettingsSwitchRow(
                    label = strings.wallpaperBlurToggle,
                    checked = localConfig.blurred,
                    testTag = "wallpaper_preview_blur_toggle",
                    onCheckedChange = { localConfig = localConfig.copy(blurred = it) },
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancelButton)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(localConfig) },
                        modifier = Modifier.testTag("wallpaper_preview_apply_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.applyWallpaperButton)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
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
