package com.example.ui.settings

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ThemeMode

enum class SettingsSection {
    HUB,
    MY_PROFILE,
    NOTIFICATIONS,
    PRIVACY_SECURITY,
    CHAT_SETTINGS,
    DATA_STORAGE,
    LANGUAGE,
    DEVICES,
    STICKERS,
    ABOUT,
}

@Immutable
data class AccentPreset(
    val id: String,
    val label: String,
    val primaryHex: Long,
    val darkHex: Long,
    val lightHex: Long,
    val softContainerHex: Long,
    val darkContainerHex: Long,
) {
    val primary: Color get() = Color(primaryHex)
    val dark: Color get() = Color(darkHex)
    val light: Color get() = Color(lightHex)
    val softContainer: Color get() = Color(softContainerHex)
    val darkContainer: Color get() = Color(darkContainerHex)
}

object AccentPalette {
    val Presets: List<AccentPreset> = listOf(
        AccentPreset(
            id = "telegram_blue",
            label = "Telegram Blue",
            primaryHex = 0xFF2AABEE,
            darkHex = 0xFF229ED9,
            lightHex = 0xFF56C1F7,
            softContainerHex = 0xFFE3F5FD,
            darkContainerHex = 0xFF0E3952,
        ),
        AccentPreset(
            id = "royal_indigo",
            label = "Indigo",
            primaryHex = 0xFF4F46E5,
            darkHex = 0xFF4338CA,
            lightHex = 0xFF818CF8,
            softContainerHex = 0xFFE0E7FF,
            darkContainerHex = 0xFF1E1B4B,
        ),
        AccentPreset(
            id = "emerald_green",
            label = "Emerald",
            primaryHex = 0xFF10B981,
            darkHex = 0xFF059669,
            lightHex = 0xFF34D399,
            softContainerHex = 0xFFD1FAE5,
            darkContainerHex = 0xFF064E3B,
        ),
        AccentPreset(
            id = "sunset_coral",
            label = "Coral",
            primaryHex = 0xFFF43F5E,
            darkHex = 0xFFE11D48,
            lightHex = 0xFFFB7185,
            softContainerHex = 0xFFFFE4E6,
            darkContainerHex = 0xFF4C0519,
        ),
        AccentPreset(
            id = "amber_gold",
            label = "Amber",
            primaryHex = 0xFFF59E0B,
            darkHex = 0xFFD97706,
            lightHex = 0xFFFBBF24,
            softContainerHex = 0xFFFEF3C7,
            darkContainerHex = 0xFF451A03,
        ),
        AccentPreset(
            id = "violet_orchid",
            label = "Violet",
            primaryHex = 0xFF8B5CF6,
            darkHex = 0xFF7C3AED,
            lightHex = 0xFFA78BFA,
            softContainerHex = 0xFFEDE9FE,
            darkContainerHex = 0xFF2E1065,
        ),
        AccentPreset(
            id = "teal_mint",
            label = "Teal",
            primaryHex = 0xFF0D9488,
            darkHex = 0xFF0F766E,
            lightHex = 0xFF2DD4BF,
            softContainerHex = 0xFFCCFBF1,
            darkContainerHex = 0xFF134E4A,
        ),
        AccentPreset(
            id = "cobalt_sky",
            label = "Cobalt",
            primaryHex = 0xFF3B82F6,
            darkHex = 0xFF2563EB,
            lightHex = 0xFF60A5FA,
            softContainerHex = 0xFFDBEAFE,
            darkContainerHex = 0xFF1E3A8A,
        ),
    )

    fun presetAt(index: Int): AccentPreset = Presets.getOrElse(index) { Presets.first() }
}

enum class WallpaperType {
    DEFAULT,
    SOLID,
    GRADIENT,
    PATTERN,
    CUSTOM_IMAGE,
}

@Immutable
data class WallpaperPreset(
    val id: String,
    val type: WallpaperType,
    val lightColors: List<Long>,
    val darkColors: List<Long>,
)

object WallpaperCatalog {
    val DefaultPreset = WallpaperPreset(
        id = "default_telegram",
        type = WallpaperType.DEFAULT,
        lightColors = listOf(0xFFE7EFF6, 0xFFD9E8F5),
        darkColors = listOf(0xFF0E1621, 0xFF111C2A),
    )

    val SolidPresets = listOf(
        WallpaperPreset("solid_sky", WallpaperType.SOLID, listOf(0xFFE5F2FB), listOf(0xFF0F1926)),
        WallpaperPreset("solid_mint", WallpaperType.SOLID, listOf(0xFFE4F4EE), listOf(0xFF0D1D1A)),
        WallpaperPreset("solid_sand", WallpaperType.SOLID, listOf(0xFFF6EFE6), listOf(0xFF1E1A16)),
        WallpaperPreset("solid_lavender", WallpaperType.SOLID, listOf(0xFFEDEAF8), listOf(0xFF171526)),
    )

    val GradientPresets = listOf(
        WallpaperPreset("grad_aurora", WallpaperType.GRADIENT, listOf(0xFFD5F3FE, 0xFFCDEBD8, 0xFFEAE3FB), listOf(0xFF0C1E2E, 0xFF0F2928, 0xFF1B1933)),
        WallpaperPreset("grad_ocean", WallpaperType.GRADIENT, listOf(0xFFD2ECFA, 0xFFE8F6FE), listOf(0xFF091724, 0xFF142A3E)),
        WallpaperPreset("grad_sunset", WallpaperType.GRADIENT, listOf(0xFFFEE5DF, 0xFFFDF0D5), listOf(0xFF29141C, 0xFF261E14)),
        WallpaperPreset("grad_dusk", WallpaperType.GRADIENT, listOf(0xFFE2E6FA, 0xFFF3E4F8), listOf(0xFF14182C, 0xFF23172B)),
    )

    val PatternPresets = listOf(
        WallpaperPreset("pattern_doodles", WallpaperType.PATTERN, listOf(0xFFDFEDF7, 0xFFD0E4F3), listOf(0xFF0D1722, 0xFF132232)),
        WallpaperPreset("pattern_geo", WallpaperType.PATTERN, listOf(0xFFE3F2EA, 0xFFD5EBE0), listOf(0xFF0E1D19, 0xFF132924)),
        WallpaperPreset("pattern_stars", WallpaperType.PATTERN, listOf(0xFFECE8FA, 0xFFE1DCF6), listOf(0xFF121324, 0xFF1D1D36)),
    )

    val AllPresets: List<WallpaperPreset> = listOf(DefaultPreset) + SolidPresets + GradientPresets + PatternPresets

    fun findPreset(id: String): WallpaperPreset = AllPresets.firstOrNull { it.id == id } ?: DefaultPreset
}

@Immutable
data class ChatWallpaperConfig(
    val type: WallpaperType = WallpaperType.DEFAULT,
    val presetId: String = WallpaperCatalog.DefaultPreset.id,
    val customImagePath: String? = null,
    val blurred: Boolean = false,
)

@Immutable
data class AutoDownloadRule(
    val photos: Boolean = true,
    val videos: Boolean = false,
    val files: Boolean = false,
    val voice: Boolean = true,
    val maxFileSizeMb: Int = 20,
)

@Immutable
data class NotificationSettings(
    val privateChats: Boolean = true,
    val groups: Boolean = true,
    val channels: Boolean = true,
    val messagePreview: Boolean = true,
    val soundEnabled: Boolean = true,
    val promptDismissed: Boolean = false,
)

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColorIndex: Int = 0,
    val wallpaper: ChatWallpaperConfig = ChatWallpaperConfig(),
    val messageTextSizeSp: Int = 15,
    val bubbleCornerRadiusDp: Int = 18,
    val sendWithEnter: Boolean = true,
    val animationsEnabled: Boolean = true,
    val showEmojiSuggestions: Boolean = true,
    val largeEmoji: Boolean = true,
    val notifications: NotificationSettings = NotificationSettings(),
    val autoDownloadWifi: AutoDownloadRule = AutoDownloadRule(
        photos = true,
        videos = true,
        files = false,
        voice = true,
        maxFileSizeMb = 30,
    ),
    val autoDownloadMobile: AutoDownloadRule = AutoDownloadRule(
        photos = true,
        videos = false,
        files = false,
        voice = true,
        maxFileSizeMb = 10,
    ),
) {
    val accentPreset: AccentPreset get() = AccentPalette.presetAt(accentColorIndex)
}

@Immutable
data class MediaCacheBreakdown(
    val photosBytes: Long = 0L,
    val videosBytes: Long = 0L,
    val filesBytes: Long = 0L,
    val voiceBytes: Long = 0L,
    val otherBytes: Long = 0L,
) {
    val totalBytes: Long get() = photosBytes + videosBytes + filesBytes + voiceBytes + otherBytes
}

object EmojiSuggestionsCatalog {
    private val keywordMap: List<Pair<List<String>, List<String>>> = listOf(
        listOf("smile", "happy", "joy", "glad", "grin", "khosh") to listOf("😊", "😄", "😁", "🥳"),
        listOf("laugh", "lol", "haha", "funny") to listOf("😂", "🤣", "😆"),
        listOf("love", "heart", "ishq", "meena", "jan") to listOf("❤️", "😍", "🥰", "💕"),
        listOf("sad", "cry", "sorry", "gham") to listOf("😢", "😔", "😭", "💔"),
        listOf("fire", "hot", "lit", "awesome") to listOf("🔥", "✨", "⚡", "💥"),
        listOf("ok", "good", "yes", "great", "nice", "bale", "khoob") to listOf("👍", "👌", "✅", "🙌"),
        listOf("thanks", "thank", "tashakor", "manana") to listOf("🙏", "💐", "🤝", "❤️"),
        listOf("party", "congrats", "celebrate", "eid", "nowruz") to listOf("🎉", "🥳", "🎊", "🌟"),
        listOf("star", "cool", "wow") to listOf("🤩", "⭐", "✨", "😎"),
        listOf("tea", "chai", "coffee", "food") to listOf("☕", "🫖", "🍽️", "🥐"),
        listOf("hi", "hello", "salam", "salaam", "wave") to listOf("👋", "😊", "🤝"),
        listOf("clap", "bravo", "afarin") to listOf("👏", "🎉", "💪"),
        listOf("check", "done", "verified") to listOf("✅", "☑️", "💯"),
        listOf("think", "hmm", "what") to listOf("🤔", "🧐", "💭"),
        listOf("sleep", "night", "shab") to listOf("😴", "🌙", "✨"),
        listOf("sun", "morning", "sobh") to listOf("☀️", "🌅", "🌻"),
    )

    fun suggestForInput(text: String): List<String> {
        val lastToken = text.trimEnd().substringAfterLast(' ').substringAfterLast('\n').lowercase()
        if (lastToken.isBlank()) return emptyList()
        val query = lastToken.removePrefix(":")
        if (query.length < 2) return emptyList()
        val results = LinkedHashSet<String>()
        for ((keys, emojis) in keywordMap) {
            if (keys.any { it.startsWith(query) || (lastToken.startsWith(":") && it.contains(query)) }) {
                results.addAll(emojis)
            }
        }
        return results.take(8)
    }

    fun isPureLargeEmojiMessage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 16) return false
        var emojiClusterCount = 0
        var i = 0
        while (i < trimmed.length) {
            val cp = trimmed.codePointAt(i)
            val charCount = Character.charCount(cp)
            val isEmojiLike = cp in 0x1F300..0x1FAFF ||
                cp in 0x2600..0x27BF ||
                cp in 0x1F1E6..0x1F1FF ||
                cp == 0x200D ||
                cp == 0xFE0F
            if (!isEmojiLike && !Character.isWhitespace(cp)) return false
            if (cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF) {
                emojiClusterCount++
            }
            i += charCount
        }
        return emojiClusterCount in 1..3
    }
}
