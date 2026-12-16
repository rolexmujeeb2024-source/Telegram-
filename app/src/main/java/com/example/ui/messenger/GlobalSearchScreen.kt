package com.example.ui.messenger

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.CachedChat
import com.example.services.telegram.CachedUser
import com.example.services.telegram.ChatMessage
import com.example.services.telegram.DialogItem
import com.example.services.telegram.GlobalSearchFilter
import com.example.services.telegram.PeerKind
import com.example.services.telegram.PeerSearchHit
import com.example.services.telegram.TelegramPeerRef
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchScreen(
    state: MessengerUiState,
    strings: AFgramStrings,
    onClose: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectFilter: (GlobalSearchFilter) -> Unit,
    onSelectRecentSearch: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onSelectPeerHit: (PeerSearchHit) -> Unit,
    onSelectMessageHit: (ChatMessage) -> Unit,
    onLoadMoreMessages: () -> Unit,
    onRequestAvatar: (TelegramPeerRef, Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldLoadMore, state.hasMoreGlobalMessages, state.isLoadingMoreGlobalMessages) {
        if (shouldLoadMore &&
            state.hasMoreGlobalMessages &&
            !state.isLoadingMoreGlobalMessages &&
            state.globalSearchQuery.isNotBlank() &&
            state.globalSearchFilter != GlobalSearchFilter.CHATS
        ) {
            onLoadMoreMessages()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("global_search_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top Search Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("global_search_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backButton,
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (state.globalSearchQuery.isEmpty()) {
                                Text(
                                    text = strings.searchChatsPlaceholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = state.globalSearchQuery,
                                onValueChange = onQueryChanged,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                                    .testTag("global_search_input"),
                            )
                        }

                        if (state.globalSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChanged("") },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("global_search_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.closeButtonDesc,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Filter Tabs Row
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("global_search_filters_row"),
                    ) {
                        items(GlobalSearchFilter.entries, key = { it.name }) { filter ->
                            val selected = filter == state.globalSearchFilter
                            val label = when (filter) {
                                GlobalSearchFilter.ALL -> strings.filterAll
                                GlobalSearchFilter.CHATS -> strings.filterChats
                                GlobalSearchFilter.MEDIA -> strings.filterMedia
                                GlobalSearchFilter.LINKS -> strings.filterLinks
                                GlobalSearchFilter.FILES -> strings.filterFiles
                                GlobalSearchFilter.MUSIC -> strings.filterMusic
                                GlobalSearchFilter.VOICE -> strings.filterVoice
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectFilter(filter) }
                                    .testTag("global_search_filter_${filter.name.lowercase()}"),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
                }
            }

            val trimmedQuery = state.globalSearchQuery.trim()
            if (trimmedQuery.isEmpty()) {
                // Pre-query state: People (topPeers) + Recent searches
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    if (state.topPeers.isNotEmpty() || state.isLoadingTopPeers) {
                        item(key = "people_header") {
                            SectionLabelHeader(title = strings.peopleSuggestionsTitle)
                        }
                        item(key = "people_carousel") {
                            if (state.isLoadingTopPeers && state.topPeers.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                    )
                                }
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.testTag("global_search_top_peers"),
                                ) {
                                    items(state.topPeers, key = { it.peer.key }) { hit ->
                                        val avatarKey = hit.photoId?.let { "${hit.peer.key}_$it" }
                                        val avatarBitmap = avatarKey?.let { state.avatarBitmaps[it] }
                                        LaunchedEffect(hit.peer.key, hit.photoId) {
                                            if (hit.photoId != null && avatarBitmap == null) {
                                                onRequestAvatar(hit.peer, hit.photoId)
                                            }
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(68.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onSelectPeerHit(hit) }
                                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                                .testTag("top_peer_item_${hit.peer.id}"),
                                        ) {
                                            PeerAvatar(
                                                title = hit.title,
                                                initials = hit.initials,
                                                colorIndex = hit.avatarColorIndex,
                                                bitmap = avatarBitmap,
                                                size = 52.dp,
                                                isOnline = hit.isOnline,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = hit.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.recentSearches.isNotEmpty()) {
                        item(key = "recent_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = strings.recentSearchesTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onClearRecentSearches,
                                    modifier = Modifier.testTag("global_search_clear_recent_button"),
                                ) {
                                    Text(strings.clearAllButton)
                                }
                            }
                        }
                        item(key = "recent_chips") {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.recentSearches.forEach { term ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.clip(RoundedCornerShape(20.dp)),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clickable { onSelectRecentSearch(term) }
                                                .padding(start = 12.dp, end = 4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = term,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onRemoveRecentSearch(term) },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = strings.closeButtonDesc,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Search results view
                val showChatsSection = state.globalSearchFilter == GlobalSearchFilter.ALL ||
                    state.globalSearchFilter == GlobalSearchFilter.CHATS
                val showMessagesSection = state.globalSearchFilter != GlobalSearchFilter.CHATS

                val myHits = if (showChatsSection) state.globalContactResults.myResults else emptyList()
                val globalHits = if (showChatsSection) state.globalContactResults.globalResults else emptyList()
                val msgHits = if (showMessagesSection) state.globalMessageResults else emptyList()

                if (state.isSearchingGlobal && myHits.isEmpty() && globalHits.isEmpty() && msgHits.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (!state.isSearchingGlobal && myHits.isEmpty() && globalHits.isEmpty() && msgHits.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.noGlobalResultsHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("global_search_results_list"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        if (myHits.isNotEmpty()) {
                            item(key = "section_chats_contacts") {
                                SectionLabelHeader(title = strings.chatsAndContactsSection)
                            }
                            items(myHits, key = { "my_${it.peer.key}" }) { hit ->
                                PeerSearchHitRow(
                                    hit = hit,
                                    query = trimmedQuery,
                                    avatarBitmaps = state.avatarBitmaps,
                                    onRequestAvatar = onRequestAvatar,
                                    onClick = { onSelectPeerHit(hit) },
                                )
                            }
                        }

                        if (globalHits.isNotEmpty()) {
                            item(key = "section_global_peers") {
                                SectionLabelHeader(title = strings.globalResultsSection)
                            }
                            items(globalHits, key = { "global_${it.peer.key}" }) { hit ->
                                PeerSearchHitRow(
                                    hit = hit,
                                    query = trimmedQuery,
                                    avatarBitmaps = state.avatarBitmaps,
                                    onRequestAvatar = onRequestAvatar,
                                    onClick = { onSelectPeerHit(hit) },
                                )
                            }
                        }

                        if (msgHits.isNotEmpty()) {
                            item(key = "section_messages") {
                                val title = state.globalMessagesTotalCount?.let { count ->
                                    "${strings.messagesSection} ($count)"
                                } ?: strings.messagesSection
                                SectionLabelHeader(title = title)
                            }
                            items(msgHits, key = { "msg_${it.peerKey}_${it.id}" }) { message ->
                                GlobalMessageResultRow(
                                    message = message,
                                    query = trimmedQuery,
                                    dialogs = state.dialogs,
                                    usersCache = state.usersCache,
                                    chatsCache = state.chatsCache,
                                    avatarBitmaps = state.avatarBitmaps,
                                    onRequestAvatar = onRequestAvatar,
                                    onClick = { onSelectMessageHit(message) },
                                )
                            }
                        }

                        if (state.isLoadingMoreGlobalMessages) {
                            item(key = "loading_more_global_msgs") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabelHeader(title: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun PeerSearchHitRow(
    hit: PeerSearchHit,
    query: String,
    avatarBitmaps: Map<String, Bitmap>,
    onRequestAvatar: (TelegramPeerRef, Long?) -> Unit,
    onClick: () -> Unit,
) {
    val avatarKey = hit.photoId?.let { "${hit.peer.key}_$it" }
    val avatarBitmap = avatarKey?.let { avatarBitmaps[it] }
    LaunchedEffect(hit.peer.key, hit.photoId) {
        if (hit.photoId != null && avatarBitmap == null) {
            onRequestAvatar(hit.peer, hit.photoId)
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val highlightBg = accent.copy(alpha = 0.22f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("search_peer_hit_${hit.peer.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PeerAvatar(
            title = hit.title,
            initials = hit.initials,
            colorIndex = hit.avatarColorIndex,
            bitmap = avatarBitmap,
            size = 48.dp,
            isOnline = hit.isOnline,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = highlightQueryMatches(hit.title, query, accent, highlightBg),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hit.isVerified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    VerifiedBadge(size = 15.dp)
                }
            }
            if (hit.subtitle.isNotBlank()) {
                Text(
                    text = highlightQueryMatches(hit.subtitle, query, accent, highlightBg),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GlobalMessageResultRow(
    message: ChatMessage,
    query: String,
    dialogs: List<DialogItem>,
    usersCache: Map<Long, CachedUser>,
    chatsCache: Map<Long, CachedChat>,
    avatarBitmaps: Map<String, Bitmap>,
    onRequestAvatar: (TelegramPeerRef, Long?) -> Unit,
    onClick: () -> Unit,
) {
    val existingDialog = dialogs.firstOrNull { it.peer.key == message.peerKey }
    val parts = message.peerKey.split(":")
    val kind = runCatching { PeerKind.valueOf(parts.getOrNull(0).orEmpty()) }.getOrDefault(PeerKind.USER)
    val peerId = parts.getOrNull(1)?.toLongOrNull() ?: 0L
    val cachedUser = if (kind == PeerKind.USER) usersCache[peerId] else null
    val cachedChat = if (kind != PeerKind.USER) chatsCache[peerId] else null

    val title = existingDialog?.title
        ?: cachedUser?.displayName
        ?: cachedChat?.title
        ?: message.senderName
        ?: "Chat $peerId"
    val photoId = existingDialog?.photoId ?: cachedUser?.photoId ?: cachedChat?.photoId
    val peerRef = existingDialog?.peer ?: TelegramPeerRef(
        kind = kind,
        id = peerId,
        accessHash = cachedUser?.accessHash ?: cachedChat?.accessHash ?: 0L,
    )
    val avatarKey = photoId?.let { "${peerRef.key}_$it" }
    val avatarBitmap = avatarKey?.let { avatarBitmaps[it] }
    LaunchedEffect(peerRef.key, photoId) {
        if (photoId != null && avatarBitmap == null) {
            onRequestAvatar(peerRef, photoId)
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val highlightBg = accent.copy(alpha = 0.24f)
    val snippet = message.previewSummary().ifBlank { message.text }
    val timeText = remember(message.date) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(message.date * 1000L))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("search_msg_hit_${message.peerKey}_${message.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PeerAvatar(
            title = title,
            initials = title.take(2).uppercase(),
            colorIndex = existingDialog?.avatarColorIndex ?: (peerId % 7).toInt(),
            bitmap = avatarBitmap,
            size = 48.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            val previewWithSender = if (!message.senderName.isNullOrBlank() && kind != PeerKind.USER) {
                "${message.senderName}: $snippet"
            } else {
                snippet
            }
            Text(
                text = highlightQueryMatches(previewWithSender, query, accent, highlightBg),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun highlightQueryMatches(
    text: String,
    query: String,
    highlightColor: Color,
    highlightBackground: Color,
): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val lowerText = text.lowercase()
    val lowerQuery = cleanQuery.lowercase()
    return buildAnnotatedString {
        append(text)
        var startIdx = 0
        while (startIdx < lowerText.length) {
            val found = lowerText.indexOf(lowerQuery, startIdx)
            if (found < 0) break
            val end = found + lowerQuery.length
            addStyle(
                SpanStyle(
                    color = highlightColor,
                    background = highlightBackground,
                    fontWeight = FontWeight.Bold,
                ),
                found,
                end,
            )
            startIdx = end
        }
    }
}
