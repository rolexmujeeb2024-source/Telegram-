package com.example.services.telegram

import android.util.Base64

data class TelegramUser(
    val id: Long,
    val firstName: String,
    val lastName: String?,
    val username: String?,
    val phone: String?,
    val photoId: Long? = null,
) {
    val displayName: String
        get() = listOfNotNull(firstName.takeIf { it.isNotBlank() }, lastName?.takeIf { it.isNotBlank() })
            .joinToString(" ")
            .ifBlank { username?.let { "@$it" } ?: "Telegram User" }

    val initials: String
        get() {
            val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "AF"
            }
        }
}

data class TelegramSession(
    val dcId: Int,
    val authKey: ByteArray,
    val serverSalt: Long,
    val timeOffsetSeconds: Int = 0,
    val user: TelegramUser? = null,
) {
    /**
     * Compact StringSession representation (dcId + base64 authKey) similar to GramJS StringSession.
     */
    fun toStringSession(): String {
        val raw = ByteArray(1 + authKey.size)
        raw[0] = dcId.toByte()
        System.arraycopy(authKey, 0, raw, 1, authKey.size)
        return "1" + Base64.encodeToString(raw, Base64.URL_SAFE or Base64.NO_WRAP)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TelegramSession) return false
        return dcId == other.dcId && authKey.contentEquals(other.authKey) && user == other.user
    }

    override fun hashCode(): Int {
        var result = dcId
        result = 31 * result + authKey.contentHashCode()
        result = 31 * result + (user?.hashCode() ?: 0)
        return result
    }
}

enum class SentCodeDelivery {
    APP,
    SMS,
    CALL,
    OTHER,
}

data class SentCodeInfo(
    val phoneNumber: String,
    val phoneCodeHash: String,
    val delivery: SentCodeDelivery,
    val codeLength: Int = 5,
    val timeoutSeconds: Int = 60,
)

data class TwoFaPasswordInfo(
    val srpId: Long,
    val srpB: ByteArray,
    val salt1: ByteArray,
    val salt2: ByteArray,
    val g: Int,
    val p: ByteArray,
    val hint: String?,
)

sealed interface QrExportResult {
    data class Token(
        val tokenBytes: ByteArray,
        val expiresAtEpochSeconds: Long,
    ) : QrExportResult {
        val loginUrl: String
            get() {
                val encoded = Base64.encodeToString(
                    tokenBytes,
                    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
                )
                return "tg://login?token=$encoded"
            }
    }

    data class Authorized(val user: TelegramUser) : QrExportResult
}

enum class TelegramErrorCode {
    PHONE_NUMBER_INVALID,
    PHONE_CODE_INVALID,
    PHONE_CODE_EXPIRED,
    PASSWORD_HASH_INVALID,
    FLOOD_WAIT,
    SESSION_PASSWORD_NEEDED,
    PHONE_MIGRATE,
    NETWORK_MIGRATE,
    USER_MIGRATE,
    FILE_MIGRATE,
    FILE_PARTS_INVALID,
    MEDIA_EMPTY,
    FILE_TOO_BIG,
    CHAT_ADMIN_REQUIRED,
    USERNAME_OCCUPIED,
    USERNAME_INVALID,
    CHANNELS_ADMIN_PUBLIC_TOO_MUCH,
    CHANNELS_TOO_MUCH,
    USER_ADMIN_INVALID,
    USER_PRIVACY_RESTRICTED,
    INVITE_HASH_INVALID,
    INVITE_HASH_EXPIRED,
    USER_ALREADY_PARTICIPANT,
    CHAT_WRITE_FORBIDDEN,
    FIRSTNAME_INVALID,
    LASTNAME_INVALID,
    ABOUT_TOO_LONG,
    SEARCH_QUERY_EMPTY,
    STICKERSET_INVALID,
    SIGN_UP_REQUIRED,
    API_ID_INVALID,
    MISSING_API_CREDENTIALS,
    NETWORK_ERROR,
    UNKNOWN,
}

class TelegramApiException(
    val code: TelegramErrorCode,
    val rawMessage: String,
    val rpcCode: Int = 0,
    val waitSeconds: Int = 0,
    val targetDc: Int = 0,
    cause: Throwable? = null,
) : Exception(rawMessage, cause) {
    companion object {
        fun fromRpcError(rpcCode: Int, message: String): TelegramApiException {
            val upper = message.uppercase()
            return when {
                upper.startsWith("FLOOD_WAIT_") -> {
                    val secs = upper.removePrefix("FLOOD_WAIT_").toIntOrNull() ?: 60
                    TelegramApiException(TelegramErrorCode.FLOOD_WAIT, message, rpcCode, waitSeconds = secs)
                }
                upper.startsWith("PHONE_MIGRATE_") -> {
                    val dc = upper.removePrefix("PHONE_MIGRATE_").toIntOrNull() ?: TelegramConfig.DEFAULT_DC_ID
                    TelegramApiException(TelegramErrorCode.PHONE_MIGRATE, message, rpcCode, targetDc = dc)
                }
                upper.startsWith("NETWORK_MIGRATE_") -> {
                    val dc = upper.removePrefix("NETWORK_MIGRATE_").toIntOrNull() ?: TelegramConfig.DEFAULT_DC_ID
                    TelegramApiException(TelegramErrorCode.NETWORK_MIGRATE, message, rpcCode, targetDc = dc)
                }
                upper.startsWith("USER_MIGRATE_") -> {
                    val dc = upper.removePrefix("USER_MIGRATE_").toIntOrNull() ?: TelegramConfig.DEFAULT_DC_ID
                    TelegramApiException(TelegramErrorCode.USER_MIGRATE, message, rpcCode, targetDc = dc)
                }
                upper.startsWith("FILE_MIGRATE_") -> {
                    val dc = upper.removePrefix("FILE_MIGRATE_").toIntOrNull() ?: TelegramConfig.DEFAULT_DC_ID
                    TelegramApiException(TelegramErrorCode.FILE_MIGRATE, message, rpcCode, targetDc = dc)
                }
                upper.contains("CHAT_ADMIN_REQUIRED") || upper.contains("CHAT_RESTRICTED") ->
                    TelegramApiException(TelegramErrorCode.CHAT_ADMIN_REQUIRED, message, rpcCode)
                upper.contains("USERNAME_OCCUPIED") ->
                    TelegramApiException(TelegramErrorCode.USERNAME_OCCUPIED, message, rpcCode)
                upper.contains("USERNAME_INVALID") || upper.contains("USERNAME_NOT_MODIFIED") ->
                    TelegramApiException(TelegramErrorCode.USERNAME_INVALID, message, rpcCode)
                upper.contains("CHANNELS_ADMIN_PUBLIC_TOO_MUCH") ->
                    TelegramApiException(TelegramErrorCode.CHANNELS_ADMIN_PUBLIC_TOO_MUCH, message, rpcCode)
                upper.contains("CHANNELS_TOO_MUCH") ->
                    TelegramApiException(TelegramErrorCode.CHANNELS_TOO_MUCH, message, rpcCode)
                upper.contains("USER_ADMIN_INVALID") || upper.contains("USER_CREATOR") ->
                    TelegramApiException(TelegramErrorCode.USER_ADMIN_INVALID, message, rpcCode)
                upper.contains("USER_PRIVACY_RESTRICTED") ->
                    TelegramApiException(TelegramErrorCode.USER_PRIVACY_RESTRICTED, message, rpcCode)
                upper.contains("INVITE_HASH_EXPIRED") ->
                    TelegramApiException(TelegramErrorCode.INVITE_HASH_EXPIRED, message, rpcCode)
                upper.contains("INVITE_HASH_INVALID") || upper.contains("INVITE_HASH_EMPTY") ->
                    TelegramApiException(TelegramErrorCode.INVITE_HASH_INVALID, message, rpcCode)
                upper.contains("USER_ALREADY_PARTICIPANT") ->
                    TelegramApiException(TelegramErrorCode.USER_ALREADY_PARTICIPANT, message, rpcCode)
                upper.contains("CHAT_WRITE_FORBIDDEN") ->
                    TelegramApiException(TelegramErrorCode.CHAT_WRITE_FORBIDDEN, message, rpcCode)
                upper.contains("FIRSTNAME_INVALID") ->
                    TelegramApiException(TelegramErrorCode.FIRSTNAME_INVALID, message, rpcCode)
                upper.contains("LASTNAME_INVALID") ->
                    TelegramApiException(TelegramErrorCode.LASTNAME_INVALID, message, rpcCode)
                upper.contains("ABOUT_TOO_LONG") ->
                    TelegramApiException(TelegramErrorCode.ABOUT_TOO_LONG, message, rpcCode)
                upper.contains("SEARCH_QUERY_EMPTY") ->
                    TelegramApiException(TelegramErrorCode.SEARCH_QUERY_EMPTY, message, rpcCode)
                upper.contains("STICKERSET_INVALID") ->
                    TelegramApiException(TelegramErrorCode.STICKERSET_INVALID, message, rpcCode)
                upper.contains("FILE_PARTS_INVALID") || upper.contains("FILE_PART_") ->
                    TelegramApiException(TelegramErrorCode.FILE_PARTS_INVALID, message, rpcCode)
                upper.contains("MEDIA_EMPTY") || upper.contains("MEDIA_INVALID") ->
                    TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, message, rpcCode)
                upper.contains("FILE_TOO_BIG") || upper.contains("FILE_PART_SIZE_INVALID") ->
                    TelegramApiException(TelegramErrorCode.FILE_TOO_BIG, message, rpcCode)
                upper.contains("PHONE_NUMBER_INVALID") || upper.contains("PHONE_NUMBER_BANNED") ->
                    TelegramApiException(TelegramErrorCode.PHONE_NUMBER_INVALID, message, rpcCode)
                upper.contains("PHONE_CODE_INVALID") || upper.contains("PHONE_CODE_EMPTY") ->
                    TelegramApiException(TelegramErrorCode.PHONE_CODE_INVALID, message, rpcCode)
                upper.contains("PHONE_CODE_EXPIRED") ->
                    TelegramApiException(TelegramErrorCode.PHONE_CODE_EXPIRED, message, rpcCode)
                upper.contains("PASSWORD_HASH_INVALID") ->
                    TelegramApiException(TelegramErrorCode.PASSWORD_HASH_INVALID, message, rpcCode)
                upper.contains("SESSION_PASSWORD_NEEDED") ->
                    TelegramApiException(TelegramErrorCode.SESSION_PASSWORD_NEEDED, message, rpcCode)
                upper.contains("API_ID_INVALID") || upper.contains("API_ID_PUBLISHED_FLOOD") ->
                    TelegramApiException(TelegramErrorCode.API_ID_INVALID, message, rpcCode)
                else -> TelegramApiException(TelegramErrorCode.UNKNOWN, message, rpcCode)
            }
        }
    }
}
