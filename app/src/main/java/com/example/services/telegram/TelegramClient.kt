package com.example.services.telegram

import android.os.Build

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * High-level Telegram Layer 181 MTProto authentication and session client.
 * Communicates directly with official Telegram production data centers (DC1-DC5).
 */
class TelegramClient(
    private val langCodeProvider: () -> String = { "en" },
    private val onDcMigrating: ((Int) -> Unit)? = null,
) {
    private var transport = MtProtoTransport(dcId = TelegramConfig.DEFAULT_DC_ID)
    private val mediaTransports = ConcurrentHashMap<Int, MtProtoTransport>()
    private val mediaTransportMutex = Mutex()

    fun restoreSession(session: TelegramSession) {
        mediaTransports.clear()
        transport = MtProtoTransport(
            dcId = session.dcId,
            initialAuthKey = session.authKey,
            initialSalt = session.serverSalt,
            initialTimeOffset = session.timeOffsetSeconds,
        )
    }

    fun exportSession(user: TelegramUser? = null): TelegramSession? =
        transport.exportSession(user)

    val currentDcId: Int get() = transport.currentDcId

    val connectionState: kotlinx.coroutines.flow.StateFlow<ConnectionBannerState>
        get() = transport.connectionState

    val incomingUpdates: kotlinx.coroutines.flow.SharedFlow<ByteArray>
        get() = transport.incomingUpdates

    fun startRealtime() {
        transport.startRealtime()
    }

    fun stopRealtime() {
        transport.stopRealtime()
    }

    internal suspend fun invokeRaw(query: ByteArray): ByteArray = invokeWithAutoMigrate(query)

    /**
     * Executes a media RPC on a specific Telegram DC (handling cross-DC auth export/import).
     */
    internal suspend fun invokeRawOnDc(targetDc: Int, query: ByteArray): ByteArray {
        if (targetDc !in 1..5 || targetDc == transport.currentDcId) {
            return invokeWithAutoMigrate(query)
        }
        requireApiCredentials()
        val dcTransport = getOrAuthorizeMediaTransport(targetDc)
        val payload = wrapWithInitForTransport(dcTransport, query)
        val result = dcTransport.invokeRpc(payload)
        dcTransport.markConnectionInitialized()
        return result
    }

    private suspend fun getOrAuthorizeMediaTransport(targetDc: Int): MtProtoTransport {
        mediaTransports[targetDc]?.let { return it }
        return mediaTransportMutex.withLock {
            mediaTransports[targetDc]?.let { return@withLock it }

            val exportQuery = TlWriter()
                .writeInt(TlIds.AUTH_EXPORT_AUTHORIZATION)
                .writeInt(targetDc)
                .toByteArray()
            val exportResp = invokeWithAutoMigrate(exportQuery)
            val exportReader = TlReader(exportResp)
            val exportCtor = exportReader.readInt()
            if (exportCtor != TlIds.AUTH_EXPORTED_AUTHORIZATION) {
                throw TelegramApiException(
                    code = TelegramErrorCode.UNKNOWN,
                    rawMessage = "Unexpected auth.ExportedAuthorization 0x${exportCtor.toUInt().toString(16)}",
                )
            }
            val exportedId = exportReader.readLong()
            val exportedBytes = exportReader.readBytes()

            val newTransport = MtProtoTransport(dcId = targetDc)
            val importQuery = TlWriter()
                .writeInt(TlIds.AUTH_IMPORT_AUTHORIZATION)
                .writeLong(exportedId)
                .writeBytes(exportedBytes)
                .toByteArray()
            val wrappedImport = wrapWithInitForTransport(newTransport, importQuery)
            newTransport.invokeRpc(wrappedImport)
            newTransport.markConnectionInitialized()

            mediaTransports[targetDc] = newTransport
            newTransport
        }
    }

    private fun requireApiCredentials() {
        if (!TelegramConfig.isConfigured) {
            throw TelegramApiException(
                code = TelegramErrorCode.MISSING_API_CREDENTIALS,
                rawMessage = "TELEGRAM_API_ID and TELEGRAM_API_HASH are not configured",
            )
        }
    }

    private fun wrapWithInitIfNeeded(query: ByteArray): ByteArray =
        wrapWithInitForTransport(transport, query)

    private fun wrapWithInitForTransport(targetTransport: MtProtoTransport, query: ByteArray): ByteArray {
        if (targetTransport.isConnectionInitialized) return query
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android" }
        val systemVersion = "Android ${Build.VERSION.RELEASE ?: "14"}"
        val langCode = langCodeProvider().ifBlank { "en" }

        return TlWriter(query.size + 128)
            .writeInt(TlIds.INVOKE_WITH_LAYER)
            .writeInt(TelegramConfig.API_LAYER)
            .writeInt(TlIds.INIT_CONNECTION)
            .writeInt(0) // flags
            .writeInt(TelegramConfig.apiId)
            .writeString(deviceModel)
            .writeString(systemVersion)
            .writeString(TelegramConfig.APP_VERSION)
            .writeString(langCode)
            .writeString("") // lang_pack
            .writeString(langCode)
            .writeRaw(query)
            .toByteArray()
    }

    private suspend fun invokeWithAutoMigrate(query: ByteArray): ByteArray {
        requireApiCredentials()
        var migrations = 0
        while (true) {
            try {
                val payload = wrapWithInitIfNeeded(query)
                val response = transport.invokeRpc(payload)
                transport.markConnectionInitialized()
                return response
            } catch (e: TelegramApiException) {
                val shouldMigrate = e.code == TelegramErrorCode.PHONE_MIGRATE ||
                    e.code == TelegramErrorCode.NETWORK_MIGRATE ||
                    e.code == TelegramErrorCode.USER_MIGRATE
                if (shouldMigrate && e.targetDc in 1..5 && migrations < 3) {
                    migrations++
                    onDcMigrating?.invoke(e.targetDc)
                    transport.switchDc(e.targetDc)
                    continue
                }
                throw e
            }
        }
    }

    /**
     * Step 1: Sends verification code to a real Telegram phone number (auth.sendCode).
     */
    suspend fun sendCode(phoneNumber: String): SentCodeInfo {
        requireApiCredentials()
        val query = TlWriter()
            .writeInt(TlIds.AUTH_SEND_CODE)
            .writeString(phoneNumber)
            .writeInt(TelegramConfig.apiId)
            .writeString(TelegramConfig.apiHash)
            .writeInt(TlIds.CODE_SETTINGS)
            .writeInt(0) // flags = 0 (standard app / SMS code delivery)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        return parseSentCode(phoneNumber, response)
    }

    /**
     * Resends the verification code via auth.resendCode after timeout expires.
     */
    suspend fun resendCode(phoneNumber: String, phoneCodeHash: String): SentCodeInfo {
        requireApiCredentials()
        val query = TlWriter()
            .writeInt(TlIds.AUTH_RESEND_CODE)
            .writeInt(0) // flags
            .writeString(phoneNumber)
            .writeString(phoneCodeHash)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        return parseSentCode(phoneNumber, response)
    }

    /**
     * Step 2: Verifies 5-digit OTP code via auth.signIn.
     * Throws TelegramApiException(SESSION_PASSWORD_NEEDED) if 2FA cloud password is enabled.
     */
    suspend fun signIn(phoneNumber: String, phoneCodeHash: String, code: String): TelegramUser {
        requireApiCredentials()
        val query = TlWriter()
            .writeInt(TlIds.AUTH_SIGN_IN)
            .writeInt(1) // flags bit 0 = phone_code present
            .writeString(phoneNumber)
            .writeString(phoneCodeHash)
            .writeString(code)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        return parseAuthorization(response)
    }

    /**
     * Step 3a: Fetches 2FA SRP parameters & optional password hint via account.getPassword.
     */
    suspend fun getPasswordInfo(): TwoFaPasswordInfo {
        requireApiCredentials()
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_GET_PASSWORD)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        return parseAccountPassword(response)
    }

    /**
     * Step 3b: Computes SRP-6a proof and submits via auth.checkPassword.
     */
    suspend fun checkPassword(password: String, info: TwoFaPasswordInfo): TelegramUser {
        requireApiCredentials()
        val proof = MtProtoCrypto.computeSrpCheck(password, info)
        val query = TlWriter()
            .writeInt(TlIds.AUTH_CHECK_PASSWORD)
            .writeInt(TlIds.INPUT_CHECK_PASSWORD_SRP)
            .writeLong(proof.srpId)
            .writeBytes(proof.aBytes)
            .writeBytes(proof.m1Bytes)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        return parseAuthorization(response)
    }

    /**
     * QR Login: Exports a login token (auth.exportLoginToken) and handles DC migration
     * (auth.loginTokenMigrateTo -> auth.importLoginToken) or immediate auth.loginTokenSuccess.
     */
    suspend fun exportLoginToken(exceptUserIds: List<Long> = emptyList()): QrExportResult {
        requireApiCredentials()
        val query = TlWriter()
            .writeInt(TlIds.AUTH_EXPORT_LOGIN_TOKEN)
            .writeInt(TelegramConfig.apiId)
            .writeString(TelegramConfig.apiHash)
            .writeLongVector(exceptUserIds)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        val reader = TlReader(response)
        return when (val ctor = reader.readInt()) {
            TlIds.AUTH_LOGIN_TOKEN -> {
                val expires = reader.readInt().toLong()
                val token = reader.readBytes()
                QrExportResult.Token(tokenBytes = token, expiresAtEpochSeconds = expires)
            }

            TlIds.AUTH_LOGIN_TOKEN_MIGRATE_TO -> {
                val targetDc = reader.readInt()
                val token = reader.readBytes()
                onDcMigrating?.invoke(targetDc)
                transport.switchDc(targetDc)
                importLoginToken(token)
            }

            TlIds.AUTH_LOGIN_TOKEN_SUCCESS -> {
                val authBytes = reader.readRemaining()
                QrExportResult.Authorized(parseAuthorization(authBytes))
            }

            else -> throw TelegramApiException(
                code = TelegramErrorCode.UNKNOWN,
                rawMessage = "Unexpected exportLoginToken response 0x${ctor.toUInt().toString(16)}",
            )
        }
    }

    private suspend fun importLoginToken(token: ByteArray): QrExportResult {
        val query = TlWriter()
            .writeInt(TlIds.AUTH_IMPORT_LOGIN_TOKEN)
            .writeBytes(token)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        val reader = TlReader(response)
        return when (val ctor = reader.readInt()) {
            TlIds.AUTH_LOGIN_TOKEN_SUCCESS -> {
                QrExportResult.Authorized(parseAuthorization(reader.readRemaining()))
            }

            TlIds.AUTH_LOGIN_TOKEN -> {
                val expires = reader.readInt().toLong()
                val nextToken = reader.readBytes()
                QrExportResult.Token(nextToken, expires)
            }

            else -> throw TelegramApiException(
                code = TelegramErrorCode.UNKNOWN,
                rawMessage = "Unexpected importLoginToken response 0x${ctor.toUInt().toString(16)}",
            )
        }
    }

    /**
     * Verifies a restored session against Telegram servers using users.getUsers(inputUserSelf).
     */
    suspend fun getCurrentUser(): TelegramUser? {
        if (!TelegramConfig.isConfigured) return null
        val query = TlWriter()
            .writeInt(TlIds.USERS_GET_USERS)
            .writeInt(TlIds.VECTOR)
            .writeInt(1)
            .writeInt(TlIds.INPUT_USER_SELF)
            .toByteArray()

        val response = invokeWithAutoMigrate(query)
        val reader = TlReader(response)
        val vecCtor = reader.readInt()
        if (vecCtor != TlIds.VECTOR) return null
        val count = reader.readInt()
        if (count <= 0) return null
        return parseUser(reader)
    }

    /**
     * Logs out cleanly from Telegram servers and resets local MTProto transport state.
     */
    suspend fun logOut() {
        try {
            if (TelegramConfig.isConfigured) {
                val query = TlWriter()
                    .writeInt(TlIds.AUTH_LOG_OUT)
                    .toByteArray()
                invokeWithAutoMigrate(query)
            }
        } catch (_: Exception) {
            // Always clear local transport even if network is offline during logout
        } finally {
            mediaTransports.values.forEach { runCatching { it.resetSession() } }
            mediaTransports.clear()
            transport.resetSession()
        }
    }

    suspend fun disconnect() {
        mediaTransports.values.forEach { runCatching { it.disconnect() } }
        mediaTransports.clear()
        transport.disconnect()
    }

    // --- TL Response Parsers ---

    private fun parseSentCode(phoneNumber: String, data: ByteArray): SentCodeInfo {
        val reader = TlReader(data)
        return when (val ctor = reader.readInt()) {
            TlIds.AUTH_SENT_CODE, TlIds.AUTH_SENT_CODE_ALT -> {
                val flags = reader.readInt()
                val (delivery, codeLen) = parseSentCodeType(reader)
                val phoneCodeHash = reader.readString()
                if ((flags and (1 shl 1)) != 0) {
                    // next_type: auth.CodeType (4-byte constructor ID only)
                    reader.readInt()
                }
                val timeout = if ((flags and (1 shl 2)) != 0) reader.readInt() else 60
                SentCodeInfo(
                    phoneNumber = phoneNumber,
                    phoneCodeHash = phoneCodeHash,
                    delivery = delivery,
                    codeLength = codeLen.coerceIn(4, 8),
                    timeoutSeconds = timeout.coerceIn(30, 300),
                )
            }

            TlIds.AUTH_SENT_CODE_SUCCESS -> {
                throw TelegramApiException(
                    code = TelegramErrorCode.UNKNOWN,
                    rawMessage = "Immediate code authorization returned",
                )
            }

            else -> throw TelegramApiException(
                code = TelegramErrorCode.UNKNOWN,
                rawMessage = "Unexpected auth.SentCode constructor 0x${ctor.toUInt().toString(16)}",
            )
        }
    }

    private fun parseSentCodeType(reader: TlReader): Pair<SentCodeDelivery, Int> {
        return when (reader.readInt()) {
            TlIds.AUTH_SENT_CODE_TYPE_APP -> SentCodeDelivery.APP to reader.readInt()
            TlIds.AUTH_SENT_CODE_TYPE_SMS -> SentCodeDelivery.SMS to reader.readInt()
            TlIds.AUTH_SENT_CODE_TYPE_CALL -> SentCodeDelivery.CALL to reader.readInt()
            TlIds.AUTH_SENT_CODE_TYPE_FLASH_CALL -> {
                reader.readString() // pattern
                SentCodeDelivery.CALL to 5
            }

            TlIds.AUTH_SENT_CODE_TYPE_MISSED_CALL -> {
                reader.readString() // prefix
                SentCodeDelivery.CALL to reader.readInt()
            }

            TlIds.AUTH_SENT_CODE_TYPE_FRAGMENT_SMS -> {
                reader.readString() // url
                SentCodeDelivery.SMS to reader.readInt()
            }

            TlIds.AUTH_SENT_CODE_TYPE_EMAIL -> {
                reader.readInt() // flags
                reader.readString() // email_pattern
                val length = reader.readInt()
                SentCodeDelivery.OTHER to length
            }

            TlIds.AUTH_SENT_CODE_TYPE_SETUP_EMAIL -> {
                reader.readInt() // flags
                SentCodeDelivery.OTHER to 5
            }

            else -> SentCodeDelivery.OTHER to 5
        }
    }

    private fun parseAuthorization(data: ByteArray): TelegramUser {
        val reader = TlReader(data)
        return when (val ctor = reader.readInt()) {
            TlIds.AUTH_AUTHORIZATION -> {
                val flags = reader.readInt()
                if ((flags and (1 shl 1)) != 0) reader.readInt() // otherwise_relogin_days
                if ((flags and (1 shl 0)) != 0) reader.readInt() // tmp_sessions
                if ((flags and (1 shl 2)) != 0) reader.readBytes() // future_auth_token
                parseUser(reader)
            }

            TlIds.AUTH_AUTHORIZATION_SIGN_UP_REQUIRED -> {
                throw TelegramApiException(
                    code = TelegramErrorCode.SIGN_UP_REQUIRED,
                    rawMessage = "AUTH_SIGN_UP_REQUIRED",
                )
            }

            else -> throw TelegramApiException(
                code = TelegramErrorCode.UNKNOWN,
                rawMessage = "Unexpected auth.Authorization constructor 0x${ctor.toUInt().toString(16)}",
            )
        }
    }

    private fun parseUser(reader: TlReader): TelegramUser {
        // Supports Layer 181 user#20b1422 / user#83314fca / userEmpty#d3bc4b7a
        val ctor = reader.readInt()
        if (ctor == 0xd3bc4b7a.toInt()) {
            val id = reader.readLong()
            return TelegramUser(id = id, firstName = "Telegram User", lastName = null, username = null, phone = null)
        }
        val flags = reader.readInt()
        // Modern layers (150+) include flags2 right after flags
        reader.readInt() // flags2
        val id = reader.readLong()
        if ((flags and (1 shl 0)) != 0) reader.readLong() // access_hash
        val firstName = if ((flags and (1 shl 1)) != 0) reader.readString() else ""
        val lastName = if ((flags and (1 shl 2)) != 0) reader.readString() else null
        val username = if ((flags and (1 shl 3)) != 0) reader.readString() else null
        val phone = if ((flags and (1 shl 4)) != 0) reader.readString() else null

        return TelegramUser(
            id = id,
            firstName = firstName,
            lastName = lastName,
            username = username,
            phone = phone,
        )
    }

    private fun parseAccountPassword(data: ByteArray): TwoFaPasswordInfo {
        val reader = TlReader(data)
        val ctor = reader.readInt()
        if (ctor != TlIds.ACCOUNT_PASSWORD) {
            throw TelegramApiException(
                code = TelegramErrorCode.UNKNOWN,
                rawMessage = "Unexpected account.Password constructor 0x${ctor.toUInt().toString(16)}",
            )
        }
        val flags = reader.readInt()
        val hasCurrentPassword = (flags and (1 shl 2)) != 0
        if (!hasCurrentPassword) {
            throw TelegramApiException(
                code = TelegramErrorCode.UNKNOWN,
                rawMessage = "No 2FA cloud password configured on this account",
            )
        }
        val algoCtor = reader.readInt()
        if (algoCtor != TlIds.PASSWORD_KDF_SHA256_PBKDF2_MODPOW) {
            throw TelegramApiException(
                code = TelegramErrorCode.UNKNOWN,
                rawMessage = "Unsupported 2FA KDF algorithm 0x${algoCtor.toUInt().toString(16)}",
            )
        }
        val salt1 = reader.readBytes()
        val salt2 = reader.readBytes()
        val g = reader.readInt()
        val p = reader.readBytes()
        val srpB = reader.readBytes()
        val srpId = reader.readLong()
        val hint = if ((flags and (1 shl 3)) != 0) reader.readString() else null

        return TwoFaPasswordInfo(
            srpId = srpId,
            srpB = srpB,
            salt1 = salt1,
            salt2 = salt2,
            g = g,
            p = p,
            hint = hint?.takeIf { it.isNotBlank() },
        )
    }
}
