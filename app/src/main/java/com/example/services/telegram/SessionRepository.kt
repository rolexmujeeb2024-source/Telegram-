package com.example.services.telegram

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.settings.AppSettings
import com.example.ui.settings.AutoDownloadRule
import com.example.ui.settings.ChatWallpaperConfig
import com.example.ui.settings.WallpaperCatalog
import com.example.ui.settings.WallpaperType
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.afgramDataStore by preferencesDataStore(name = "afgram_prefs")

/**
 * Encrypted persistent session and preferences store using Android Keystore (AES-256-GCM)
 * backed by Jetpack DataStore Preferences.
 */
class SessionRepository(private val context: Context) {

    private object Keys {
        val DC_ID = intPreferencesKey("session_dc_id")
        val AUTH_KEY_ENC = stringPreferencesKey("session_auth_key_enc")
        val SERVER_SALT = longPreferencesKey("session_server_salt")
        val TIME_OFFSET = intPreferencesKey("session_time_offset")
        val USER_ID = longPreferencesKey("user_id")
        val USER_FIRST_NAME = stringPreferencesKey("user_first_name")
        val USER_LAST_NAME = stringPreferencesKey("user_last_name")
        val USER_USERNAME = stringPreferencesKey("user_username")
        val USER_PHONE = stringPreferencesKey("user_phone")
        val USER_PHOTO_ID = longPreferencesKey("user_photo_id")
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val ACCENT_COLOR_INDEX = intPreferencesKey("app_accent_color_index")
        val WALLPAPER_TYPE = stringPreferencesKey("chat_wallpaper_type")
        val WALLPAPER_PRESET_ID = stringPreferencesKey("chat_wallpaper_preset_id")
        val WALLPAPER_CUSTOM_PATH = stringPreferencesKey("chat_wallpaper_custom_path")
        val WALLPAPER_BLURRED = booleanPreferencesKey("chat_wallpaper_blurred")
        val MSG_TEXT_SIZE_SP = intPreferencesKey("msg_text_size_sp")
        val BUBBLE_RADIUS_DP = intPreferencesKey("bubble_corner_radius_dp")
        val SEND_WITH_ENTER = booleanPreferencesKey("send_with_enter")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val EMOJI_SUGGESTIONS = booleanPreferencesKey("show_emoji_suggestions")
        val LARGE_EMOJI = booleanPreferencesKey("large_emoji")
        val WIFI_PHOTOS = booleanPreferencesKey("ad_wifi_photos")
        val WIFI_VIDEOS = booleanPreferencesKey("ad_wifi_videos")
        val WIFI_FILES = booleanPreferencesKey("ad_wifi_files")
        val WIFI_VOICE = booleanPreferencesKey("ad_wifi_voice")
        val WIFI_MAX_MB = intPreferencesKey("ad_wifi_max_mb")
        val MOBILE_PHOTOS = booleanPreferencesKey("ad_mobile_photos")
        val MOBILE_VIDEOS = booleanPreferencesKey("ad_mobile_videos")
        val MOBILE_FILES = booleanPreferencesKey("ad_mobile_files")
        val MOBILE_VOICE = booleanPreferencesKey("ad_mobile_voice")
        val MOBILE_MAX_MB = intPreferencesKey("ad_mobile_max_mb")
        val NOTIF_PRIVATE = booleanPreferencesKey("notif_private_chats")
        val NOTIF_GROUPS = booleanPreferencesKey("notif_groups")
        val NOTIF_CHANNELS = booleanPreferencesKey("notif_channels")
        val NOTIF_PREVIEW = booleanPreferencesKey("notif_message_preview")
        val NOTIF_SOUND = booleanPreferencesKey("notif_sound_enabled")
        val NOTIF_PROMPT_DISMISSED = booleanPreferencesKey("notif_prompt_dismissed")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_joined")
        val RECENT_EMOJIS = stringPreferencesKey("recent_emojis_joined")
    }

    val languageFlow: Flow<AppLanguage> = context.afgramDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val themeModeFlow: Flow<ThemeMode> = context.afgramDataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val settingsFlow: Flow<AppSettings> = context.afgramDataStore.data.map { prefs ->
        val themeMode = when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
        val wallpaperType = runCatching {
            prefs[Keys.WALLPAPER_TYPE]?.let { WallpaperType.valueOf(it) }
        }.getOrNull() ?: WallpaperType.DEFAULT
        AppSettings(
            themeMode = themeMode,
            accentColorIndex = (prefs[Keys.ACCENT_COLOR_INDEX] ?: 0).coerceIn(0, 7),
            wallpaper = ChatWallpaperConfig(
                type = wallpaperType,
                presetId = prefs[Keys.WALLPAPER_PRESET_ID] ?: WallpaperCatalog.DefaultPreset.id,
                customImagePath = prefs[Keys.WALLPAPER_CUSTOM_PATH],
                blurred = prefs[Keys.WALLPAPER_BLURRED] ?: false,
            ),
            messageTextSizeSp = (prefs[Keys.MSG_TEXT_SIZE_SP] ?: 15).coerceIn(12, 20),
            bubbleCornerRadiusDp = (prefs[Keys.BUBBLE_RADIUS_DP] ?: 18).coerceIn(4, 24),
            sendWithEnter = prefs[Keys.SEND_WITH_ENTER] ?: true,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            showEmojiSuggestions = prefs[Keys.EMOJI_SUGGESTIONS] ?: true,
            largeEmoji = prefs[Keys.LARGE_EMOJI] ?: true,
            notifications = com.example.ui.settings.NotificationSettings(
                privateChats = prefs[Keys.NOTIF_PRIVATE] ?: true,
                groups = prefs[Keys.NOTIF_GROUPS] ?: true,
                channels = prefs[Keys.NOTIF_CHANNELS] ?: true,
                messagePreview = prefs[Keys.NOTIF_PREVIEW] ?: true,
                soundEnabled = prefs[Keys.NOTIF_SOUND] ?: true,
                promptDismissed = prefs[Keys.NOTIF_PROMPT_DISMISSED] ?: false,
            ),
            autoDownloadWifi = AutoDownloadRule(
                photos = prefs[Keys.WIFI_PHOTOS] ?: true,
                videos = prefs[Keys.WIFI_VIDEOS] ?: true,
                files = prefs[Keys.WIFI_FILES] ?: false,
                voice = prefs[Keys.WIFI_VOICE] ?: true,
                maxFileSizeMb = (prefs[Keys.WIFI_MAX_MB] ?: 30).coerceIn(1, 200),
            ),
            autoDownloadMobile = AutoDownloadRule(
                photos = prefs[Keys.MOBILE_PHOTOS] ?: true,
                videos = prefs[Keys.MOBILE_VIDEOS] ?: false,
                files = prefs[Keys.MOBILE_FILES] ?: false,
                voice = prefs[Keys.MOBILE_VOICE] ?: true,
                maxFileSizeMb = (prefs[Keys.MOBILE_MAX_MB] ?: 10).coerceIn(1, 200),
            ),
        )
    }

    val recentSearchesFlow: Flow<List<String>> = context.afgramDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_SEARCHES].orEmpty()
        if (raw.isBlank()) emptyList() else raw.split("\u001F").filter { it.isNotBlank() }
    }

    val recentEmojisFlow: Flow<List<String>> = context.afgramDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_EMOJIS].orEmpty()
        if (raw.isBlank()) emptyList() else raw.split("\u001F").filter { it.isNotBlank() }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.afgramDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES].orEmpty()
                .split("\u001F")
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            val next = (listOf(clean) + current).take(12)
            prefs[Keys.RECENT_SEARCHES] = next.joinToString("\u001F")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.afgramDataStore.edit { prefs ->
            val next = prefs[Keys.RECENT_SEARCHES].orEmpty()
                .split("\u001F")
                .filter { it.isNotBlank() && !it.equals(query, ignoreCase = true) }
            if (next.isEmpty()) prefs.remove(Keys.RECENT_SEARCHES)
            else prefs[Keys.RECENT_SEARCHES] = next.joinToString("\u001F")
        }
    }

    suspend fun clearRecentSearches() {
        context.afgramDataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun recordRecentEmoji(emoji: String) {
        val clean = emoji.trim()
        if (clean.isEmpty()) return
        context.afgramDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_EMOJIS].orEmpty()
                .split("\u001F")
                .filter { it.isNotBlank() && it != clean }
            val next = (listOf(clean) + current).take(24)
            prefs[Keys.RECENT_EMOJIS] = next.joinToString("\u001F")
        }
    }

    suspend fun saveLanguage(language: AppLanguage) {
        context.afgramDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun saveThemeMode(themeMode: ThemeMode) {
        context.afgramDataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun saveSettings(settings: AppSettings) {
        context.afgramDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.ACCENT_COLOR_INDEX] = settings.accentColorIndex
            prefs[Keys.WALLPAPER_TYPE] = settings.wallpaper.type.name
            prefs[Keys.WALLPAPER_PRESET_ID] = settings.wallpaper.presetId
            if (settings.wallpaper.customImagePath != null) {
                prefs[Keys.WALLPAPER_CUSTOM_PATH] = settings.wallpaper.customImagePath
            } else {
                prefs.remove(Keys.WALLPAPER_CUSTOM_PATH)
            }
            prefs[Keys.WALLPAPER_BLURRED] = settings.wallpaper.blurred
            prefs[Keys.MSG_TEXT_SIZE_SP] = settings.messageTextSizeSp
            prefs[Keys.BUBBLE_RADIUS_DP] = settings.bubbleCornerRadiusDp
            prefs[Keys.SEND_WITH_ENTER] = settings.sendWithEnter
            prefs[Keys.ANIMATIONS_ENABLED] = settings.animationsEnabled
            prefs[Keys.EMOJI_SUGGESTIONS] = settings.showEmojiSuggestions
            prefs[Keys.LARGE_EMOJI] = settings.largeEmoji
            prefs[Keys.WIFI_PHOTOS] = settings.autoDownloadWifi.photos
            prefs[Keys.WIFI_VIDEOS] = settings.autoDownloadWifi.videos
            prefs[Keys.WIFI_FILES] = settings.autoDownloadWifi.files
            prefs[Keys.WIFI_VOICE] = settings.autoDownloadWifi.voice
            prefs[Keys.WIFI_MAX_MB] = settings.autoDownloadWifi.maxFileSizeMb
            prefs[Keys.MOBILE_PHOTOS] = settings.autoDownloadMobile.photos
            prefs[Keys.MOBILE_VIDEOS] = settings.autoDownloadMobile.videos
            prefs[Keys.MOBILE_FILES] = settings.autoDownloadMobile.files
            prefs[Keys.MOBILE_VOICE] = settings.autoDownloadMobile.voice
            prefs[Keys.MOBILE_MAX_MB] = settings.autoDownloadMobile.maxFileSizeMb
            prefs[Keys.NOTIF_PRIVATE] = settings.notifications.privateChats
            prefs[Keys.NOTIF_GROUPS] = settings.notifications.groups
            prefs[Keys.NOTIF_CHANNELS] = settings.notifications.channels
            prefs[Keys.NOTIF_PREVIEW] = settings.notifications.messagePreview
            prefs[Keys.NOTIF_SOUND] = settings.notifications.soundEnabled
            prefs[Keys.NOTIF_PROMPT_DISMISSED] = settings.notifications.promptDismissed
        }
    }

    suspend fun saveUpdatedUser(user: TelegramUser) {
        context.afgramDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = user.id
            prefs[Keys.USER_FIRST_NAME] = user.firstName
            if (user.lastName != null) prefs[Keys.USER_LAST_NAME] = user.lastName else prefs.remove(Keys.USER_LAST_NAME)
            if (user.username != null) prefs[Keys.USER_USERNAME] = user.username else prefs.remove(Keys.USER_USERNAME)
            if (user.phone != null) prefs[Keys.USER_PHONE] = user.phone else prefs.remove(Keys.USER_PHONE)
            if (user.photoId != null) prefs[Keys.USER_PHOTO_ID] = user.photoId else prefs.remove(Keys.USER_PHOTO_ID)
        }
    }

    suspend fun saveSession(session: TelegramSession) {
        val encryptedAuthKey = encryptBytes(session.authKey)
        context.afgramDataStore.edit { prefs ->
            prefs[Keys.DC_ID] = session.dcId
            prefs[Keys.AUTH_KEY_ENC] = encryptedAuthKey
            prefs[Keys.SERVER_SALT] = session.serverSalt
            prefs[Keys.TIME_OFFSET] = session.timeOffsetSeconds
            val user = session.user
            if (user != null) {
                prefs[Keys.USER_ID] = user.id
                prefs[Keys.USER_FIRST_NAME] = user.firstName
                if (user.lastName != null) prefs[Keys.USER_LAST_NAME] = user.lastName else prefs.remove(Keys.USER_LAST_NAME)
                if (user.username != null) prefs[Keys.USER_USERNAME] = user.username else prefs.remove(Keys.USER_USERNAME)
                if (user.phone != null) prefs[Keys.USER_PHONE] = user.phone else prefs.remove(Keys.USER_PHONE)
                if (user.photoId != null) prefs[Keys.USER_PHOTO_ID] = user.photoId else prefs.remove(Keys.USER_PHOTO_ID)
            }
        }
    }

    suspend fun loadSession(): TelegramSession? {
        val prefs = context.afgramDataStore.data.first()
        val dcId = prefs[Keys.DC_ID] ?: return null
        val encKey = prefs[Keys.AUTH_KEY_ENC] ?: return null
        val authKey = decryptBytes(encKey) ?: return null
        if (authKey.size != 256) return null

        val userId = prefs[Keys.USER_ID]
        val user = if (userId != null) {
            TelegramUser(
                id = userId,
                firstName = prefs[Keys.USER_FIRST_NAME].orEmpty(),
                lastName = prefs[Keys.USER_LAST_NAME],
                username = prefs[Keys.USER_USERNAME],
                phone = prefs[Keys.USER_PHONE],
                photoId = prefs[Keys.USER_PHOTO_ID],
            )
        } else {
            null
        }

        return TelegramSession(
            dcId = dcId,
            authKey = authKey,
            serverSalt = prefs[Keys.SERVER_SALT] ?: 0L,
            timeOffsetSeconds = prefs[Keys.TIME_OFFSET] ?: 0,
            user = user,
        )
    }

    suspend fun clearSession() {
        context.afgramDataStore.edit { prefs ->
            prefs.remove(Keys.DC_ID)
            prefs.remove(Keys.AUTH_KEY_ENC)
            prefs.remove(Keys.SERVER_SALT)
            prefs.remove(Keys.TIME_OFFSET)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_FIRST_NAME)
            prefs.remove(Keys.USER_LAST_NAME)
            prefs.remove(Keys.USER_USERNAME)
            prefs.remove(Keys.USER_PHONE)
            prefs.remove(Keys.USER_PHOTO_ID)
        }
    }

    // --- Android Keystore AES-256-GCM encryption for auth_key at rest ---

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptBytes(plain: ByteArray): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain)
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptBytes(encoded: String): ByteArray? {
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 16) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen < 12 || combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "afgram_mtproto_session_key_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
