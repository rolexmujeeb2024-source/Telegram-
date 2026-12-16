package com.example.ui.messenger

import android.graphics.Bitmap
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.i18n.AFgramStrings
import com.example.services.telegram.InlineGifResultItem
import com.example.services.telegram.InputStickerSetRef
import com.example.services.telegram.MediaPlaceholder
import com.example.services.telegram.MediaTransferState
import com.example.services.telegram.SavedGifItem
import com.example.services.telegram.StickerItem
import com.example.services.telegram.StickerSetPack
import com.example.services.telegram.StickerSetSummary
import com.example.services.telegram.TelegramDocumentRef
import com.example.ui.theme.TelegramBlue
import java.io.File

private data class EmojiEntry(val emoji: String, val keywords: String)

private val PickerEmojiCategories: List<Pair<String, List<EmojiEntry>>> = listOf(
    "😀" to listOf(
        EmojiEntry("😀", "grin smile happy"), EmojiEntry("😃", "smile joy"), EmojiEntry("😄", "laugh happy"),
        EmojiEntry("😁", "grin teeth"), EmojiEntry("😆", "laugh haha"), EmojiEntry("😅", "sweat relief"),
        EmojiEntry("🤣", "rofl laugh"), EmojiEntry("😂", "tears joy cry laugh"), EmojiEntry("🙂", "slightly smile"),
        EmojiEntry("😊", "blush smile"), EmojiEntry("😇", "angel halo"), EmojiEntry("🥰", "love hearts"),
        EmojiEntry("😍", "heart eyes love"), EmojiEntry("🤩", "star struck"), EmojiEntry("😘", "kiss love"),
        EmojiEntry("😋", "yummy tongue"), EmojiEntry("😛", "tongue"), EmojiEntry("😜", "wink tongue"),
        EmojiEntry("🤪", "zany crazy"), EmojiEntry("🤔", "think hmm"), EmojiEntry("😎", "cool sunglasses"),
        EmojiEntry("🥳", "party celebrate"), EmojiEntry("😏", "smirk"), EmojiEntry("😒", "unamused"),
        EmojiEntry("😢", "sad cry"), EmojiEntry("😭", "sob cry"), EmojiEntry("😡", "angry mad"),
        EmojiEntry("🤯", "mind blown"), EmojiEntry("😳", "flushed shy"), EmojiEntry("🥺", "pleading puppy"),
        EmojiEntry("😱", "scream shock"), EmojiEntry("😴", "sleep tired"),
    ),
    "🐻" to listOf(
        EmojiEntry("🐶", "dog puppy"), EmojiEntry("🐱", "cat kitty"), EmojiEntry("🐭", "mouse"),
        EmojiEntry("🐹", "hamster"), EmojiEntry("🐰", "rabbit bunny"), EmojiEntry("🦊", "fox"),
        EmojiEntry("🐻", "bear"), EmojiEntry("🐼", "panda"), EmojiEntry("🦁", "lion"),
        EmojiEntry("🐯", "tiger"), EmojiEntry("🐸", "frog"), EmojiEntry("🐵", "monkey"),
        EmojiEntry("🦅", "eagle"), EmojiEntry("🦉", "owl"), EmojiEntry("🦋", "butterfly"),
        EmojiEntry("🌸", "flower blossom"), EmojiEntry("🌹", "rose flower love"), EmojiEntry("🌻", "sunflower"),
        EmojiEntry("🌴", "palm tree"), EmojiEntry("🌙", "moon night"), EmojiEntry("☀️", "sun sunny"),
    ),
    "🍕" to listOf(
        EmojiEntry("🍎", "apple fruit"), EmojiEntry("🍉", "watermelon"), EmojiEntry("🍇", "grapes"),
        EmojiEntry("🍓", "strawberry"), EmojiEntry("🍑", "peach"), EmojiEntry("🍕", "pizza food"),
        EmojiEntry("🍔", "burger"), EmojiEntry("🍟", "fries"), EmojiEntry("🌮", "taco"),
        EmojiEntry("🍣", "sushi"), EmojiEntry("🍜", "noodles"), EmojiEntry("🍚", "rice"),
        EmojiEntry("🎂", "cake birthday"), EmojiEntry("🍪", "cookie"), EmojiEntry("🍫", "chocolate"),
        EmojiEntry("☕", "coffee tea"), EmojiEntry("🍵", "green tea chai"), EmojiEntry("🥤", "drink"),
    ),
    "⚽" to listOf(
        EmojiEntry("⚽", "soccer football"), EmojiEntry("🏀", "basketball"), EmojiEntry("🏈", "football"),
        EmojiEntry("🎾", "tennis"), EmojiEntry("🏐", "volleyball"), EmojiEntry("🎮", "game gaming"),
        EmojiEntry("🎲", "dice game"), EmojiEntry("🎯", "target bullseye"), EmojiEntry("🏆", "trophy win"),
        EmojiEntry("🥇", "gold medal first"), EmojiEntry("🎉", "party confetti"), EmojiEntry("🎈", "balloon"),
        EmojiEntry("🎁", "gift present"), EmojiEntry("🎵", "music note"), EmojiEntry("🎸", "guitar"),
    ),
    "🚗" to listOf(
        EmojiEntry("🚗", "car drive"), EmojiEntry("🚕", "taxi"), EmojiEntry("🚌", "bus"),
        EmojiEntry("✈️", "plane airplane travel"), EmojiEntry("🚀", "rocket space launch"), EmojiEntry("🚢", "ship boat"),
        EmojiEntry("🚲", "bike bicycle"), EmojiEntry("🏠", "home house"), EmojiEntry("🏢", "office building"),
        EmojiEntry("🕌", "mosque"), EmojiEntry("⛰️", "mountain"), EmojiEntry("🌍", "earth world globe"),
        EmojiEntry("🗺️", "map travel"), EmojiEntry("🏖️", "beach"),
    ),
    "💡" to listOf(
        EmojiEntry("💡", "idea bulb light"), EmojiEntry("📱", "phone mobile"), EmojiEntry("💻", "laptop computer"),
        EmojiEntry("📸", "camera photo"), EmojiEntry("🎬", "video movie"), EmojiEntry("📚", "books study"),
        EmojiEntry("📝", "note write memo"), EmojiEntry("📌", "pin"), EmojiEntry("🔑", "key lock"),
        EmojiEntry("🔒", "lock secure"), EmojiEntry("🔔", "bell notification"), EmojiEntry("⏰", "alarm clock time"),
        EmojiEntry("💰", "money cash"), EmojiEntry("💎", "diamond gem"),
    ),
    "❤️" to listOf(
        EmojiEntry("❤️", "heart love red"), EmojiEntry("🧡", "orange heart"), EmojiEntry("💛", "yellow heart"),
        EmojiEntry("💚", "green heart"), EmojiEntry("💙", "blue heart"), EmojiEntry("💜", "purple heart"),
        EmojiEntry("🖤", "black heart"), EmojiEntry("💔", "broken heart"), EmojiEntry("❤️‍🔥", "fire heart"),
        EmojiEntry("👍", "thumbs up yes ok like"), EmojiEntry("👎", "thumbs down no"), EmojiEntry("👏", "clap applause"),
        EmojiEntry("🙌", "celebrate hands"), EmojiEntry("🤝", "handshake agree"), EmojiEntry("🙏", "pray thanks please"),
        EmojiEntry("✌️", "peace victory"), EmojiEntry("💪", "strong muscle"), EmojiEntry("🔥", "fire hot lit"),
        EmojiEntry("✨", "sparkles magic"), EmojiEntry("⭐", "star"), EmojiEntry("💯", "100 percent"),
        EmojiEntry("✅", "check done yes"), EmojiEntry("❌", "cross no"), EmojiEntry("🇦🇫", "afghanistan flag"),
    ),
)

private val AllEmojiCatalog: List<EmojiEntry> = PickerEmojiCategories.flatMap { it.second }

@Composable
fun StickerBubbleView(
    media: MediaPlaceholder,
    docRef: TelegramDocumentRef,
    transferState: MediaTransferState?,
    blurredThumbBitmap: Bitmap?,
    onAutoDownloadSticker: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
    sizeDp: Dp = 168.dp,
    modifier: Modifier = Modifier,
) {
    StickerMediaSurface(
        docRef = docRef,
        fileName = media.title,
        mimeType = media.mimeType ?: "image/webp",
        sizeBytes = media.fileSizeBytes,
        emojiFallback = media.stickerEmoji ?: "✨",
        isAnimatedTgs = media.isAnimatedSticker,
        isVideoWebm = media.isVideoSticker,
        transferState = transferState,
        blurredThumbBitmap = blurredThumbBitmap,
        onAutoDownloadSticker = onAutoDownloadSticker,
        onRequestThumbnail = onRequestThumbnail,
        onDecodeStickerBitmap = onDecodeStickerBitmap,
        onLoadTgsJson = onLoadTgsJson,
        sizeDp = sizeDp,
        modifier = modifier.testTag("sticker_media_${docRef.id}"),
    )
}

@Composable
fun StickerItemThumbView(
    item: StickerItem,
    transferState: MediaTransferState?,
    blurredThumbBitmap: Bitmap?,
    onAutoDownloadSticker: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
    sizeDp: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    StickerMediaSurface(
        docRef = item.documentRef,
        fileName = null,
        mimeType = item.mimeType,
        sizeBytes = null,
        emojiFallback = item.emoji,
        isAnimatedTgs = item.isAnimatedTgs,
        isVideoWebm = item.isVideoWebm,
        transferState = transferState,
        blurredThumbBitmap = blurredThumbBitmap,
        onAutoDownloadSticker = onAutoDownloadSticker,
        onRequestThumbnail = onRequestThumbnail,
        onDecodeStickerBitmap = onDecodeStickerBitmap,
        onLoadTgsJson = onLoadTgsJson,
        sizeDp = sizeDp,
        modifier = modifier,
    )
}

@Composable
private fun StickerMediaSurface(
    docRef: TelegramDocumentRef,
    fileName: String?,
    mimeType: String,
    sizeBytes: Long?,
    emojiFallback: String,
    isAnimatedTgs: Boolean,
    isVideoWebm: Boolean,
    transferState: MediaTransferState?,
    blurredThumbBitmap: Bitmap?,
    onAutoDownloadSticker: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
    sizeDp: Dp,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(docRef.cacheKey) {
        onRequestThumbnail(docRef, fileName)
        onAutoDownloadSticker(docRef, fileName, mimeType, sizeBytes)
    }

    val localPath = transferState?.localFilePath?.takeIf { File(it).exists() }
    var webpBitmap by remember(docRef.cacheKey) { mutableStateOf<Bitmap?>(null) }
    var tgsJson by remember(docRef.cacheKey) { mutableStateOf<String?>(null) }

    LaunchedEffect(localPath, isAnimatedTgs, isVideoWebm) {
        val path = localPath ?: return@LaunchedEffect
        val file = File(path)
        if (isAnimatedTgs) {
            tgsJson = onLoadTgsJson(docRef.cacheKey, file)
        } else if (!isVideoWebm) {
            webpBitmap = onDecodeStickerBitmap(docRef.cacheKey, file)
        }
    }

    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isAnimatedTgs && !tgsJson.isNullOrBlank() -> {
                val composition by rememberLottieComposition(
                    LottieCompositionSpec.JsonString(tgsJson!!),
                )
                if (composition != null) {
                    LottieAnimation(
                        composition = composition,
                        iterations = LottieConstants.IterateForever,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(text = emojiFallback, fontSize = (sizeDp.value * 0.42f).sp)
                }
            }

            isVideoWebm && localPath != null -> {
                VideoLoopSurface(
                    filePath = localPath,
                    isOpaque = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            webpBitmap != null -> {
                Image(
                    bitmap = webpBitmap!!.asImageBitmap(),
                    contentDescription = emojiFallback,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            blurredThumbBitmap != null -> {
                Image(
                    bitmap = blurredThumbBitmap.asImageBitmap(),
                    contentDescription = emojiFallback,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            else -> {
                Text(
                    text = emojiFallback,
                    fontSize = (sizeDp.value * 0.40f).sp,
                )
            }
        }
    }
}

@Composable
private fun VideoLoopSurface(
    filePath: String,
    isOpaque: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(filePath))))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose {
            runCatching { player.release() }
        }
    }
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                this.isOpaque = isOpaque
                player.setVideoTextureView(this)
            }
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiAndStickerPickerPanel(
    strings: AFgramStrings,
    recentEmojis: List<String>,
    stickerSets: List<StickerSetSummary>,
    stickerPacksById: Map<Long, StickerSetPack>,
    recentStickers: List<StickerItem>,
    favedStickers: List<StickerItem>,
    savedGifs: List<SavedGifItem>,
    inlineGifResults: List<InlineGifResultItem>,
    isLoadingSavedGifs: Boolean,
    isSearchingInlineGifs: Boolean,
    isLoadingStickerSets: Boolean,
    loadingPackId: Long?,
    mediaTransfers: Map<String, MediaTransferState>,
    blurredThumbs: Map<String, Bitmap>,
    onEmojiSelected: (String) -> Unit,
    onLoadStickerSets: () -> Unit,
    onSelectStickerSet: (StickerSetSummary) -> Unit,
    onSendSticker: (StickerItem) -> Unit,
    onToggleFaveSticker: (StickerItem) -> Unit,
    onLoadSavedGifs: () -> Unit,
    onSearchInlineGifs: (String) -> Unit,
    onSendSavedGif: (SavedGifItem) -> Unit,
    onSendInlineGif: (InlineGifResultItem) -> Unit,
    onToggleSaveGif: (SavedGifItem, Boolean) -> Unit,
    onAutoDownloadSticker: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Emoji, 1 = Stickers, 2 = GIFs
    var selectedCategoryIdx by remember { mutableIntStateOf(0) }
    var emojiSearchQuery by remember { mutableStateOf("") }
    var stickerTabKey by remember { mutableStateOf<Long?>(null) } // -1L = Recent, -2L = Favorites, else set.id
    var gifSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            1 -> onLoadStickerSets()
            2 -> onLoadSavedGifs()
        }
    }

    LaunchedEffect(stickerSets) {
        if (stickerTabKey == null) {
            when {
                stickerSets.isNotEmpty() -> {
                    stickerTabKey = stickerSets.first().id
                    onSelectStickerSet(stickerSets.first())
                }
                favedStickers.isNotEmpty() -> stickerTabKey = -2L
                recentStickers.isNotEmpty() -> stickerTabKey = -1L
            }
        }
    }

    LaunchedEffect(gifSearchQuery) {
        onSearchInlineGifs(gifSearchQuery)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(290.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .testTag("emoji_sticker_picker_panel"),
    ) {
        // Primary Tabs: Emoji / Stickers / GIFs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PickerTabChip(
                selected = activeTab == 0,
                icon = Icons.Rounded.EmojiEmotions,
                label = strings.emojiTabLabel,
                testTag = "picker_tab_emoji",
                onClick = { activeTab = 0 },
                modifier = Modifier.weight(1f),
            )
            PickerTabChip(
                selected = activeTab == 1,
                icon = Icons.Rounded.AutoAwesome,
                label = strings.stickersTabLabel,
                testTag = "picker_tab_stickers",
                onClick = { activeTab = 1 },
                modifier = Modifier.weight(1f),
            )
            PickerTabChip(
                selected = activeTab == 2,
                icon = Icons.Rounded.GifBox,
                label = strings.gifsTabLabel,
                testTag = "picker_tab_gifs",
                onClick = { activeTab = 2 },
                modifier = Modifier.weight(1f),
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

        when (activeTab) {
            0 -> {
                // Emoji Search Bar + Categories + Recent & Grid
                InlinePickerSearchBar(
                    value = emojiSearchQuery,
                    hint = strings.searchEmojiHint,
                    onValueChange = { emojiSearchQuery = it },
                    testTag = "emoji_search_input",
                )
                if (emojiSearchQuery.isBlank()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(PickerEmojiCategories.indices.toList()) { idx ->
                            val (iconEmoji, _) = PickerEmojiCategories[idx]
                            val active = idx == selectedCategoryIdx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) TelegramBlue.copy(alpha = 0.18f) else Color.Transparent)
                                    .clickable { selectedCategoryIdx = idx }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(text = iconEmoji, fontSize = 17.sp)
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                val filteredEmojis = remember(emojiSearchQuery, selectedCategoryIdx) {
                    val q = emojiSearchQuery.trim().lowercase()
                    if (q.isNotEmpty()) {
                        AllEmojiCatalog.filter { it.keywords.contains(q) || it.emoji.contains(q) }.map { it.emoji }
                    } else {
                        PickerEmojiCategories[selectedCategoryIdx].second.map { it.emoji }
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 44.dp),
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (emojiSearchQuery.isBlank() && recentEmojis.isNotEmpty() && selectedCategoryIdx == 0) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "recent_emoji_hdr") {
                            Text(
                                text = strings.recentEmojisTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                        items(recentEmojis.take(16), key = { "rec_$it" }) { emoji ->
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onEmojiSelected(emoji) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = emoji, fontSize = 23.sp)
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }, key = "emoji_cat_divider") {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            )
                        }
                    }
                    items(filteredEmojis, key = { "cat_$it" }) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEmojiSelected(emoji) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 23.sp)
                        }
                    }
                }
            }

            1 -> {
                // Stickers Tab: Recent + Favorites + Installed Packs
                if (isLoadingStickerSets && stickerSets.isEmpty() && recentStickers.isEmpty() && favedStickers.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = TelegramBlue,
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.loadingStickersLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else if (stickerSets.isEmpty() && recentStickers.isEmpty() && favedStickers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = strings.noStickersFoundLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (recentStickers.isNotEmpty()) {
                            item(key = "pack_recent") {
                                StickerChip(
                                    label = strings.recentStickersTitle,
                                    selected = stickerTabKey == -1L,
                                    testTag = "sticker_pack_tab_recent",
                                    onClick = { stickerTabKey = -1L },
                                )
                            }
                        }
                        if (favedStickers.isNotEmpty()) {
                            item(key = "pack_faves") {
                                StickerChip(
                                    label = strings.faveStickersTitle,
                                    selected = stickerTabKey == -2L,
                                    testTag = "sticker_pack_tab_faves",
                                    onClick = { stickerTabKey = -2L },
                                )
                            }
                        }
                        items(stickerSets, key = { it.id }) { set ->
                            StickerChip(
                                label = set.title,
                                selected = stickerTabKey == set.id,
                                testTag = "sticker_pack_tab_${set.id}",
                                onClick = {
                                    stickerTabKey = set.id
                                    onSelectStickerSet(set)
                                },
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

                    val favedIds = remember(favedStickers) { favedStickers.map { it.documentRef.id }.toSet() }
                    val stickersToDisplay: List<StickerItem>? = when (stickerTabKey) {
                        -1L -> recentStickers
                        -2L -> favedStickers
                        else -> stickerTabKey?.let { stickerPacksById[it]?.stickers }
                    }
                    if (stickersToDisplay == null || (stickerTabKey ?: 0L) == loadingPackId) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                color = TelegramBlue,
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 68.dp),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(stickersToDisplay, key = { it.documentRef.id }) { item ->
                                val thumbKey = item.documentRef.thumbCacheKey
                                    ?: "doc_local_thumb_${item.documentRef.id}"
                                val isFaved = item.documentRef.id in favedIds
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            onClick = { onSendSticker(item) },
                                            onLongClick = { onToggleFaveSticker(item) },
                                        )
                                        .padding(4.dp)
                                        .testTag("sticker_item_${item.documentRef.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    StickerItemThumbView(
                                        item = item,
                                        transferState = mediaTransfers[item.documentRef.cacheKey],
                                        blurredThumbBitmap = blurredThumbs[thumbKey],
                                        onAutoDownloadSticker = onAutoDownloadSticker,
                                        onRequestThumbnail = onRequestThumbnail,
                                        onDecodeStickerBitmap = onDecodeStickerBitmap,
                                        onLoadTgsJson = onLoadTgsJson,
                                        sizeDp = 58.dp,
                                    )
                                    if (isFaved) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFFC107),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(13.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // GIFs Tab: Search @gif bot + Saved GIFs
                InlinePickerSearchBar(
                    value = gifSearchQuery,
                    hint = strings.searchGifsHint,
                    onValueChange = { gifSearchQuery = it },
                    testTag = "gif_search_input",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

                val savedIds = remember(savedGifs) { savedGifs.map { it.documentRef.id }.toSet() }
                if (gifSearchQuery.isBlank()) {
                    if (isLoadingSavedGifs && savedGifs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                        }
                    } else if (savedGifs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.noGifsFoundLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(savedGifs, key = { it.documentRef.id }) { gif ->
                                GifGridTile(
                                    docRef = gif.documentRef,
                                    mimeType = gif.mimeType,
                                    transferState = mediaTransfers[gif.documentRef.cacheKey],
                                    thumbBitmap = blurredThumbs[gif.documentRef.thumbCacheKey ?: "doc_local_thumb_${gif.documentRef.id}"],
                                    onAutoDownload = onAutoDownloadSticker,
                                    onRequestThumb = onRequestThumbnail,
                                    onClick = { onSendSavedGif(gif) },
                                    onLongClick = { onToggleSaveGif(gif, gif.documentRef.id in savedIds) },
                                )
                            }
                        }
                    }
                } else {
                    if (isSearchingInlineGifs && inlineGifResults.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                        }
                    } else if (inlineGifResults.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.noGifsFoundLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(inlineGifResults, key = { it.resultId }) { result ->
                                val ref = result.documentRef
                                if (ref != null) {
                                    GifGridTile(
                                        docRef = ref,
                                        mimeType = result.mimeType,
                                        transferState = mediaTransfers[ref.cacheKey],
                                        thumbBitmap = blurredThumbs[ref.thumbCacheKey ?: "doc_local_thumb_${ref.id}"],
                                        onAutoDownload = onAutoDownloadSticker,
                                        onRequestThumb = onRequestThumbnail,
                                        onClick = { onSendInlineGif(result) },
                                        onLongClick = {
                                            val asSaved = SavedGifItem(ref, result.mimeType)
                                            onToggleSaveGif(asSaved, ref.id in savedIds)
                                        },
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GifGridTile(
    docRef: TelegramDocumentRef,
    mimeType: String,
    transferState: MediaTransferState?,
    thumbBitmap: Bitmap?,
    onAutoDownload: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumb: (TelegramDocumentRef, String?) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    LaunchedEffect(docRef.cacheKey) {
        onRequestThumb(docRef, null)
        onAutoDownload(docRef, null, mimeType, null)
    }
    val localPath = transferState?.localFilePath?.takeIf { File(it).exists() }

    Box(
        modifier = Modifier
            .aspectRatio(1.25f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("gif_tile_${docRef.id}"),
        contentAlignment = Alignment.Center,
    ) {
        when {
            localPath != null && mimeType.contains("video", ignoreCase = true) -> {
                VideoLoopSurface(filePath = localPath, isOpaque = true, modifier = Modifier.fillMaxSize())
            }
            thumbBitmap != null -> {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = "GIF",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Text(
                    text = "GIF",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StickerSetPreviewModalSheet(
    pack: StickerSetPack?,
    isLoading: Boolean,
    isInstalled: Boolean,
    strings: AFgramStrings,
    mediaTransfers: Map<String, MediaTransferState>,
    blurredThumbs: Map<String, Bitmap>,
    onInstall: (InputStickerSetRef) -> Unit,
    onUninstall: (InputStickerSetRef) -> Unit,
    onSendSticker: (StickerItem) -> Unit,
    onToggleFaveSticker: (StickerItem) -> Unit,
    onAutoDownloadSticker: (TelegramDocumentRef, String?, String?, Long?) -> Unit,
    onRequestThumbnail: (TelegramDocumentRef, String?) -> Unit,
    onDecodeStickerBitmap: suspend (String, File) -> Bitmap?,
    onLoadTgsJson: suspend (String, File) -> String?,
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
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .testTag("sticker_set_preview_sheet"),
        ) {
            if (isLoading && pack == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = TelegramBlue)
                }
            } else if (pack != null) {
                val ref = InputStickerSetRef(pack.summary.id, pack.summary.accessHash, pack.summary.shortName)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pack.summary.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${pack.stickers.size} stickers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isInstalled) {
                        OutlinedButton(
                            onClick = { onUninstall(ref) },
                            modifier = Modifier.testTag("preview_remove_stickers_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.removeStickersButton)
                        }
                    } else {
                        Button(
                            onClick = { onInstall(ref) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("preview_add_stickers_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addStickersButton)
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                ) {
                    items(pack.stickers, key = { it.documentRef.id }) { item ->
                        val thumbKey = item.documentRef.thumbCacheKey ?: "doc_local_thumb_${item.documentRef.id}"
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = {
                                        onSendSticker(item)
                                        onDismiss()
                                    },
                                    onLongClick = { onToggleFaveSticker(item) },
                                )
                                .padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            StickerItemThumbView(
                                item = item,
                                transferState = mediaTransfers[item.documentRef.cacheKey],
                                blurredThumbBitmap = blurredThumbs[thumbKey],
                                onAutoDownloadSticker = onAutoDownloadSticker,
                                onRequestThumbnail = onRequestThumbnail,
                                onDecodeStickerBitmap = onDecodeStickerBitmap,
                                onLoadTgsJson = onLoadTgsJson,
                                sizeDp = 62.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlinePickerSearchBar(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onValueChange("") },
            )
        }
    }
}

@Composable
private fun StickerChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) TelegramBlue else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun PickerTabChip(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) TelegramBlue.copy(alpha = 0.16f) else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) TelegramBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) TelegramBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
