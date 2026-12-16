package com.example.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.CoveredStickerSet
import com.example.services.telegram.InputStickerSetRef
import com.example.services.telegram.StickerItem
import com.example.services.telegram.StickerSetSummary
import com.example.services.telegram.TelegramDocumentRef
import com.example.ui.messenger.MessengerUiState
import com.example.ui.messenger.StickerItemThumbView
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerSettingsScreen(
    state: MessengerUiState,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onLoadInstalled: () -> Unit,
    onLoadFeatured: () -> Unit,
    onSearchStickerSets: (String) -> Unit,
    onReorderInstalled: (List<Long>) -> Unit,
    onInstallStickerSet: (InputStickerSetRef, Boolean) -> Unit,
    onUninstallStickerSet: (InputStickerSetRef) -> Unit,
    onPreviewStickerSet: (InputStickerSetRef) -> Unit,
    onAutoDownloadMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Installed, 1 = Trending/Search
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onLoadInstalled()
        onLoadFeatured()
    }

    LaunchedEffect(searchQuery) {
        onSearchStickerSets(searchQuery)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.stickersManageTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sticker_settings_back_button"),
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(strings.installedStickersTab) },
                        modifier = Modifier.testTag("sticker_tab_installed"),
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(strings.trendingStickersTab) },
                        modifier = Modifier.testTag("sticker_tab_trending"),
                    )
                }

                if (selectedTab == 0) {
                    InstalledStickerSetsTab(
                        state = state,
                        strings = strings,
                        onReorderInstalled = onReorderInstalled,
                        onArchiveToggle = { summary ->
                            val ref = InputStickerSetRef(summary.id, summary.accessHash, summary.shortName)
                            onInstallStickerSet(ref, !summary.isArchived)
                        },
                        onRemove = { summary ->
                            val ref = InputStickerSetRef(summary.id, summary.accessHash, summary.shortName)
                            onUninstallStickerSet(ref)
                        },
                        onPreviewPack = { summary ->
                            onPreviewStickerSet(
                                InputStickerSetRef(summary.id, summary.accessHash, summary.shortName),
                            )
                        },
                    )
                } else {
                    TrendingAndSearchStickersTab(
                        state = state,
                        strings = strings,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onInstall = { summary ->
                            onInstallStickerSet(
                                InputStickerSetRef(summary.id, summary.accessHash, summary.shortName),
                                false,
                            )
                        },
                        onUninstall = { summary ->
                            onUninstallStickerSet(
                                InputStickerSetRef(summary.id, summary.accessHash, summary.shortName),
                            )
                        },
                        onPreview = { summary ->
                            onPreviewStickerSet(
                                InputStickerSetRef(summary.id, summary.accessHash, summary.shortName),
                            )
                        },
                        onAutoDownloadMedia = onAutoDownloadMedia,
                        onRequestThumbnail = onRequestThumbnail,
                        onDecodeStickerBitmap = onDecodeStickerBitmap,
                        onLoadTgsJson = onLoadTgsJson,
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledStickerSetsTab(
    state: MessengerUiState,
    strings: AFgramStrings,
    onReorderInstalled: (List<Long>) -> Unit,
    onArchiveToggle: (StickerSetSummary) -> Unit,
    onRemove: (StickerSetSummary) -> Unit,
    onPreviewPack: (StickerSetSummary) -> Unit,
) {
    if (state.isLoadingStickerSets && state.stickerSets.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (state.stickerSets.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = strings.noStickersFoundLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val itemHeightPx = with(LocalDensity.current) { 78.dp.toPx() }
    var draggingIdx by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("installed_sticker_sets_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(state.stickerSets, key = { _, set -> set.id }) { index, summary ->
            val isDragging = draggingIdx == index
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDragging) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .offset {
                        IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0)
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPreviewPack(summary) }
                    .testTag("installed_sticker_set_row_${summary.id}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(32.dp)
                            .pointerInput(state.stickerSets) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingIdx = index
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        if (draggingIdx >= 0) {
                                            val shift = (dragOffsetY / itemHeightPx).roundToInt()
                                            val targetIdx = (draggingIdx + shift).coerceIn(0, state.stickerSets.lastIndex)
                                            if (targetIdx != draggingIdx) {
                                                val mutable = state.stickerSets.map { it.id }.toMutableList()
                                                val moved = mutable.removeAt(draggingIdx)
                                                mutable.add(targetIdx, moved)
                                                onReorderInstalled(mutable)
                                            }
                                        }
                                        draggingIdx = -1
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingIdx = -1
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                    },
                                )
                            }
                            .padding(4.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = summary.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${summary.count} stickers" + if (summary.isArchived) " • Archived" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (index > 0) {
                                val mutable = state.stickerSets.map { it.id }.toMutableList()
                                val moved = mutable.removeAt(index)
                                mutable.add(index - 1, moved)
                                onReorderInstalled(mutable)
                            }
                        },
                        enabled = index > 0,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = strings.reorderUpDesc,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (index < state.stickerSets.lastIndex) {
                                val mutable = state.stickerSets.map { it.id }.toMutableList()
                                val moved = mutable.removeAt(index)
                                mutable.add(index + 1, moved)
                                onReorderInstalled(mutable)
                            }
                        },
                        enabled = index < state.stickerSets.lastIndex,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = strings.reorderDownDesc,
                        )
                    }
                    IconButton(
                        onClick = { onArchiveToggle(summary) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (summary.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                            contentDescription = if (summary.isArchived) strings.unarchiveStickersButton else strings.archiveStickersButton,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = { onRemove(summary) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("remove_sticker_set_${summary.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.removeStickersButton,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendingAndSearchStickersTab(
    state: MessengerUiState,
    strings: AFgramStrings,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onInstall: (StickerSetSummary) -> Unit,
    onUninstall: (StickerSetSummary) -> Unit,
    onPreview: (StickerSetSummary) -> Unit,
    onAutoDownloadMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
) {
    val installedIds = remember(state.stickerSets) { state.stickerSets.map { it.id }.toSet() }
    val itemsToShow = if (searchQuery.isNotBlank()) state.searchedStickerSets else state.featuredStickerSets
    val isLoading = if (searchQuery.isNotBlank()) state.isSearchingStickers else state.isLoadingFeaturedStickers

    Column(modifier = Modifier.fillMaxSize()) {
        // Search box
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(44.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = strings.searchStickersHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sticker_search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeButtonDesc,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)

        if (isLoading && itemsToShow.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (itemsToShow.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = strings.noStickersFoundLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(itemsToShow, key = { it.summary.id }) { covered ->
                    val isInstalled = covered.summary.id in installedIds
                    CoveredStickerSetCard(
                        covered = covered,
                        isInstalled = isInstalled,
                        strings = strings,
                        mediaTransfers = state.mediaTransfers,
                        blurredThumbs = state.blurredThumbs,
                        onClick = { onPreview(covered.summary) },
                        onToggleInstall = {
                            if (isInstalled) onUninstall(covered.summary) else onInstall(covered.summary)
                        },
                        onAutoDownloadMedia = onAutoDownloadMedia,
                        onRequestThumbnail = onRequestThumbnail,
                        onDecodeStickerBitmap = onDecodeStickerBitmap,
                        onLoadTgsJson = onLoadTgsJson,
                    )
                }
            }
        }
    }
}

@Composable
private fun CoveredStickerSetCard(
    covered: CoveredStickerSet,
    isInstalled: Boolean,
    strings: AFgramStrings,
    mediaTransfers: Map<String, com.example.services.telegram.MediaTransferState>,
    blurredThumbs: Map<String, Bitmap>,
    onClick: () -> Unit,
    onToggleInstall: () -> Unit,
    onAutoDownloadMedia: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("featured_sticker_card_${covered.summary.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = covered.summary.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${covered.summary.count} stickers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (isInstalled) {
                    OutlinedButton(
                        onClick = onToggleInstall,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.removeStickersButton)
                    }
                } else {
                    Button(
                        onClick = onToggleInstall,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addStickersButton)
                    }
                }
            }
            if (covered.covers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(covered.covers.take(5), key = { it.documentRef.id }) { cover ->
                        val thumbKey = cover.documentRef.thumbCacheKey
                            ?: "doc_local_thumb_${cover.documentRef.id}"
                        StickerItemThumbView(
                            item = cover,
                            transferState = mediaTransfers[cover.documentRef.cacheKey],
                            blurredThumbBitmap = blurredThumbs[thumbKey],
                            onAutoDownloadSticker = onAutoDownloadMedia,
                            onRequestThumbnail = onRequestThumbnail,
                            onDecodeStickerBitmap = onDecodeStickerBitmap,
                            onLoadTgsJson = onLoadTgsJson,
                            sizeDp = 52.dp,
                        )
                    }
                }
            }
        }
    }
}
