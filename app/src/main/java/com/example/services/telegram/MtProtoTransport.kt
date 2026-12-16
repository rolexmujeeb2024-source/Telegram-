package com.example.services.telegram

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * MTProto 2.0 TCP Abridged transport supporting both synchronous login RPCs
 * and full-duplex real-time update streaming with automatic reconnect and keepalive.
 */
class MtProtoTransport(
    private var dcId: Int,
    initialAuthKey: ByteArray? = null,
    initialSalt: Long = 0L,
    initialTimeOffset: Int = 0,
) {
    private val sendMutex = Mutex()
    private val connectMutex = Mutex()
    private val transportScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var socket: Socket? = null
    @Volatile private var input: DataInputStream? = null
    @Volatile private var output: BufferedOutputStream? = null

    @Volatile private var authKey: ByteArray? = initialAuthKey?.copyOf()
    @Volatile private var authKeyId: Long = initialAuthKey?.let { MtProtoCrypto.computeAuthKeyId(it) } ?: 0L
    @Volatile private var serverSalt: Long = initialSalt
    @Volatile private var timeOffsetSeconds: Int = initialTimeOffset

    @Volatile private var sessionId: Long = newRandomSessionId()
    @Volatile private var lastMessageId: Long = 0L
    @Volatile private var contentSeqNo: Int = 0
    @Volatile private var connectionInitialized: Boolean = false

    private val realtimeEnabled = AtomicBoolean(false)
    private var readerJob: Job? = null
    private var keepAliveJob: Job? = null

    private val pendingRpcs = ConcurrentHashMap<Long, CompletableDeferred<ByteArray>>()

    private val _incomingUpdates = MutableSharedFlow<ByteArray>(extraBufferCapacity = 128)
    val incomingUpdates: SharedFlow<ByteArray> = _incomingUpdates.asSharedFlow()

    private val _connectionState = MutableStateFlow(ConnectionBannerState.CONNECTED)
    val connectionState: StateFlow<ConnectionBannerState> = _connectionState.asStateFlow()

    val currentDcId: Int get() = dcId
    val isConnectionInitialized: Boolean get() = connectionInitialized

    fun markConnectionInitialized() {
        connectionInitialized = true
    }

    fun exportSession(user: TelegramUser? = null): TelegramSession? {
        val key = authKey ?: return null
        return TelegramSession(
            dcId = dcId,
            authKey = key.copyOf(),
            serverSalt = serverSalt,
            timeOffsetSeconds = timeOffsetSeconds,
            user = user,
        )
    }

    /**
     * Activates full-duplex real-time receiving + automatic reconnect loop after login.
     */
    fun startRealtime() {
        if (realtimeEnabled.getAndSet(true)) return
        readerJob?.cancel()
        keepAliveJob?.cancel()

        readerJob = transportScope.launch {
            var backoffMs = 1_000L
            while (isActive && realtimeEnabled.get()) {
                try {
                    _connectionState.value = if (backoffMs == 1_000L) {
                        ConnectionBannerState.CONNECTING
                    } else {
                        ConnectionBannerState.RECONNECTING
                    }
                    connectMutex.withLock {
                        ensureConnectedAndAuthorizedLocked(readTimeoutMs = 90_000)
                    }
                    _connectionState.value = ConnectionBannerState.CONNECTED
                    backoffMs = 1_000L
                    readLoopUntilError()
                } catch (_: AuthKeyResetException) {
                    connectMutex.withLock {
                        closeSocketLocked()
                        authKey = null
                        authKeyId = 0L
                        serverSalt = 0L
                        sessionId = newRandomSessionId()
                        contentSeqNo = 0
                        connectionInitialized = false
                    }
                    failAllPending(IOException("Auth key reset"))
                } catch (e: Exception) {
                    connectMutex.withLock { closeSocketLocked() }
                    failAllPending(e)
                    if (!realtimeEnabled.get()) break
                    _connectionState.value = ConnectionBannerState.RECONNECTING
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
                }
            }
        }

        keepAliveJob = transportScope.launch {
            while (isActive && realtimeEnabled.get()) {
                delay(45_000L)
                if (_connectionState.value == ConnectionBannerState.CONNECTED && authKey != null) {
                    runCatching {
                        val pingId = ByteBuffer.wrap(MtProtoCrypto.randomBytes(8)).long
                        val pingBody = TlWriter().writeInt(TlIds.PING).writeLong(pingId).toByteArray()
                        sendMutex.withLock {
                            if (socket?.isConnected == true) {
                                sendEncryptedLocked(pingBody, contentRelated = false)
                            }
                        }
                    }
                }
            }
        }
    }

    fun stopRealtime() {
        realtimeEnabled.set(false)
        readerJob?.cancel()
        readerJob = null
        keepAliveJob?.cancel()
        keepAliveJob = null
    }

    suspend fun switchDc(newDcId: Int) = connectMutex.withLock {
        if (newDcId == dcId && authKey != null) return@withLock
        closeSocketLocked()
        dcId = newDcId
        authKey = null
        authKeyId = 0L
        serverSalt = 0L
        sessionId = newRandomSessionId()
        lastMessageId = 0L
        contentSeqNo = 0
        connectionInitialized = false
    }

    suspend fun disconnect() {
        stopRealtime()
        connectMutex.withLock {
            closeSocketLocked()
        }
        failAllPending(IOException("Disconnected"))
    }

    suspend fun resetSession() {
        stopRealtime()
        connectMutex.withLock {
            closeSocketLocked()
            authKey = null
            authKeyId = 0L
            serverSalt = 0L
            sessionId = newRandomSessionId()
            lastMessageId = 0L
            contentSeqNo = 0
            connectionInitialized = false
        }
        failAllPending(IOException("Session reset"))
    }

    /**
     * Invokes an encrypted MTProto 2.0 RPC method.
     * Seamlessly uses the full-duplex reader when real-time mode is active, or direct blocking read during login.
     */
    suspend fun invokeRpc(payload: ByteArray, readTimeoutMs: Int = 20_000): ByteArray =
        withContext(Dispatchers.IO) {
            if (realtimeEnabled.get()) {
                return@withContext invokeRpcFullDuplex(payload, readTimeoutMs)
            }
            invokeRpcBlocking(payload, readTimeoutMs)
        }

    private suspend fun invokeRpcFullDuplex(payload: ByteArray, readTimeoutMs: Int): ByteArray {
        var attempts = 0
        while (attempts < 4) {
            attempts++
            var sentMsgId = 0L
            try {
                connectMutex.withLock {
                    ensureConnectedAndAuthorizedLocked(readTimeoutMs = 90_000)
                }
                val deferred = CompletableDeferred<ByteArray>()
                sendMutex.withLock {
                    sentMsgId = sendEncryptedLocked(payload, contentRelated = true)
                    pendingRpcs[sentMsgId] = deferred
                }
                return withTimeout(readTimeoutMs.toLong()) { deferred.await() }
            } catch (e: TelegramApiException) {
                pendingRpcs.remove(sentMsgId)
                throw e
            } catch (_: RetryRpcException) {
                pendingRpcs.remove(sentMsgId)
                // Salt updated; retry cleanly
            } catch (e: Exception) {
                pendingRpcs.remove(sentMsgId)
                if (attempts >= 3) {
                    throw TelegramApiException(
                        code = TelegramErrorCode.NETWORK_ERROR,
                        rawMessage = e.message ?: "Network error",
                        cause = e,
                    )
                }
                delay(400L * attempts)
            }
        }
        throw TelegramApiException(
            code = TelegramErrorCode.NETWORK_ERROR,
            rawMessage = "Timed out waiting for Telegram DC$dcId",
        )
    }

    private suspend fun invokeRpcBlocking(payload: ByteArray, readTimeoutMs: Int): ByteArray =
        connectMutex.withLock {
            var attempts = 0
            while (attempts < 4) {
                attempts++
                try {
                    ensureConnectedAndAuthorizedLocked(readTimeoutMs)
                    val sentMsgId = sendMutex.withLock {
                        sendEncryptedLocked(payload, contentRelated = true)
                    }
                    val result = awaitRpcResultLocked(sentMsgId)
                    if (result != null) {
                        return@withLock result
                    }
                } catch (e: TelegramApiException) {
                    throw e
                } catch (_: AuthKeyResetException) {
                    closeSocketLocked()
                    authKey = null
                    authKeyId = 0L
                    serverSalt = 0L
                    sessionId = newRandomSessionId()
                    contentSeqNo = 0
                    connectionInitialized = false
                } catch (_: RetryRpcException) {
                    // Salt or time offset adjusted; retry cleanly
                } catch (e: IOException) {
                    closeSocketLocked()
                    if (attempts >= 3) {
                        throw TelegramApiException(
                            code = TelegramErrorCode.NETWORK_ERROR,
                            rawMessage = e.message ?: "Network I/O error",
                            cause = e,
                        )
                    }
                }
            }
            throw TelegramApiException(
                code = TelegramErrorCode.NETWORK_ERROR,
                rawMessage = "Failed to receive response from Telegram DC$dcId",
            )
        }

    private suspend fun readLoopUntilError() {
        val ackIds = mutableListOf<Long>()
        while (realtimeEnabled.get()) {
            val key = authKey ?: throw AuthKeyResetException()
            val frame = readAbridgedFrameLocked()
            if (frame.size == 4) {
                val errCode = ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN).int
                if (errCode == -404) throw AuthKeyResetException()
                throw IOException("MTProto transport error $errCode")
            }

            val body = decryptAndVerifyFrame(frame, key, ackIds)
            dispatchIncomingBodyFullDuplex(body, ackIds)

            if (ackIds.isNotEmpty()) {
                val toAck = ackIds.toList()
                ackIds.clear()
                sendMutex.withLock { sendAckLocked(toAck) }
            }
        }
    }

    private fun decryptAndVerifyFrame(
        frame: ByteArray,
        key: ByteArray,
        ackIds: MutableList<Long>,
    ): ByteArray {
        val outerReader = TlReader(frame)
        val incomingKeyId = outerReader.readLong()
        if (incomingKeyId != authKeyId) throw AuthKeyResetException()
        val incomingMsgKey = outerReader.readRaw(16)
        val encrypted = outerReader.readRemaining()
        val (aesKey, aesIv) = MtProtoCrypto.deriveAesKeyIv(key, incomingMsgKey, fromClient = false)
        val plaintext = MtProtoCrypto.aesIgeDecrypt(encrypted, aesKey, aesIv)

        val expectedMsgKey = MtProtoCrypto.computeMsgKey(key, plaintext, fromClient = false)
        if (!MessageDigest.isEqual(incomingMsgKey, expectedMsgKey)) {
            throw IOException("MTProto 2.0 msg_key integrity check failed")
        }

        val innerReader = TlReader(plaintext)
        innerReader.readLong() // salt
        val respSessionId = innerReader.readLong()
        if (respSessionId != sessionId) throw IOException("Session ID mismatch")
        val msgId = innerReader.readLong()
        val seqNo = innerReader.readInt()
        val dataLen = innerReader.readInt()
        val body = innerReader.readRaw(dataLen)
        if (seqNo and 1 != 0) ackIds.add(msgId)
        return body
    }

    private fun dispatchIncomingBodyFullDuplex(body: ByteArray, ackIds: MutableList<Long>) {
        if (body.size < 4) return
        val reader = TlReader(body)
        when (val ctor = reader.readInt()) {
            TlIds.GZIP_PACKED -> {
                val unpacked = TlReader.gunzipBounded(reader.readBytes())
                dispatchIncomingBodyFullDuplex(unpacked, ackIds)
            }

            TlIds.MSG_CONTAINER -> {
                val count = reader.readInt()
                repeat(count) {
                    val innerMsgId = reader.readLong()
                    val innerSeqNo = reader.readInt()
                    val innerLen = reader.readInt()
                    val innerBody = reader.readRaw(innerLen)
                    if (innerSeqNo and 1 != 0) ackIds.add(innerMsgId)
                    dispatchIncomingBodyFullDuplex(innerBody, ackIds)
                }
            }

            TlIds.RPC_RESULT -> {
                val reqMsgId = reader.readLong()
                val rawResult = reader.readRemaining()
                val unwrapped = if (rawResult.size >= 4 && TlReader(rawResult).peekInt() == TlIds.GZIP_PACKED) {
                    val gzReader = TlReader(rawResult)
                    gzReader.readInt()
                    TlReader.gunzipBounded(gzReader.readBytes())
                } else {
                    rawResult
                }
                val deferred = pendingRpcs.remove(reqMsgId)
                if (unwrapped.size >= 4 && TlReader(unwrapped).peekInt() == TlIds.RPC_ERROR) {
                    val errReader = TlReader(unwrapped)
                    errReader.readInt()
                    val errCode = errReader.readInt()
                    val errMsg = errReader.readString()
                    deferred?.completeExceptionally(TelegramApiException.fromRpcError(errCode, errMsg))
                } else {
                    deferred?.complete(unwrapped)
                }
            }

            TlIds.BAD_SERVER_SALT -> {
                val badMsgId = reader.readLong()
                reader.readInt()
                reader.readInt()
                serverSalt = reader.readLong()
                pendingRpcs.remove(badMsgId)?.completeExceptionally(RetryRpcException("Updated server salt"))
            }

            TlIds.BAD_MSG_NOTIFICATION -> {
                val badMsgId = reader.readLong()
                reader.readInt()
                val errorCode = reader.readInt()
                if (errorCode == 16 || errorCode == 17) lastMessageId = 0L
                pendingRpcs.remove(badMsgId)?.completeExceptionally(RetryRpcException("Bad msg $errorCode"))
            }

            TlIds.NEW_SESSION_CREATED -> {
                reader.readLong()
                reader.readLong()
                serverSalt = reader.readLong()
            }

            TlIds.MSGS_ACK, TlIds.PONG -> Unit

            TlIds.UPDATES,
            TlIds.UPDATES_COMBINED,
            TlIds.UPDATE_SHORT,
            TlIds.UPDATE_SHORT_MESSAGE,
            TlIds.UPDATE_SHORT_CHAT_MESSAGE,
            TlIds.UPDATE_SHORT_SENT_MESSAGE,
            TlIds.UPDATES_TOO_LONG,
            -> {
                _incomingUpdates.tryEmit(body)
            }

            else -> {
                // Emit unknown constructors cautiously only if updates-like
                if (ctor != 0) _incomingUpdates.tryEmit(body)
            }
        }
    }

    private fun failAllPending(cause: Throwable) {
        val entries = pendingRpcs.entries.toList()
        pendingRpcs.clear()
        entries.forEach { (_, d) -> d.completeExceptionally(cause) }
    }

    private fun ensureConnectedAndAuthorizedLocked(readTimeoutMs: Int) {
        val current = socket
        if (current == null || current.isClosed || !current.isConnected) {
            openSocketLocked(readTimeoutMs)
        } else {
            current.soTimeout = readTimeoutMs
        }
        if (authKey == null) {
            performDhHandshakeLocked()
        }
    }

    private fun openSocketLocked(readTimeoutMs: Int) {
        closeSocketLocked()
        val endpoint = TelegramConfig.endpointFor(dcId)
        val sock = Socket()
        sock.connect(InetSocketAddress(endpoint.host, endpoint.port), 12_000)
        sock.soTimeout = readTimeoutMs
        sock.tcpNoDelay = true
        val inStream = DataInputStream(BufferedInputStream(sock.getInputStream()))
        val outStream = BufferedOutputStream(sock.getOutputStream())
        outStream.write(0xEF)
        outStream.flush()
        socket = sock
        input = inStream
        output = outStream
    }

    private fun closeSocketLocked() {
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        input = null
        output = null
    }

    private fun performDhHandshakeLocked() {
        val nonce = MtProtoCrypto.randomBytes(16)
        val reqPq = TlWriter()
            .writeInt(TlIds.REQ_PQ_MULTI)
            .writeRaw(nonce)
            .toByteArray()
        sendUnencryptedLocked(reqPq)

        val resPqBytes = readUnencryptedLocked()
        val resReader = TlReader(resPqBytes)
        val resCtor = resReader.readInt()
        if (resCtor != TlIds.RES_PQ) {
            throw IOException("Expected resPQ, got 0x${resCtor.toUInt().toString(16)}")
        }
        if (!resReader.readRaw(16).contentEquals(nonce)) throw IOException("resPQ nonce mismatch")
        val serverNonce = resReader.readRaw(16)
        val pqBytes = resReader.readBytes()
        if (resReader.readInt() != TlIds.VECTOR) throw IOException("Expected vector of RSA fingerprints")
        val fpCount = resReader.readInt()
        val serverFingerprints = List(fpCount) { resReader.readLong() }

        val matchedKey = MtProtoCrypto.knownRsaKeys.firstOrNull { key ->
            serverFingerprints.contains(key.fingerprint)
        } ?: MtProtoCrypto.knownRsaKeys.first()

        val (pBytes, qBytes) = MtProtoCrypto.factorizePq(pqBytes)
        val newNonce = MtProtoCrypto.randomBytes(32)

        val innerPq = TlWriter()
            .writeInt(TlIds.PQ_INNER_DATA_DC)
            .writeBytes(pqBytes)
            .writeBytes(pBytes)
            .writeBytes(qBytes)
            .writeRaw(nonce)
            .writeRaw(serverNonce)
            .writeRaw(newNonce)
            .writeInt(dcId)
            .toByteArray()

        val encryptedData = if (matchedKey.useRsaPad) {
            MtProtoCrypto.rsaEncryptPad(innerPq, matchedKey)
        } else {
            MtProtoCrypto.rsaEncryptLegacy(innerPq, matchedKey)
        }

        val reqDh = TlWriter()
            .writeInt(TlIds.REQ_DH_PARAMS)
            .writeRaw(nonce)
            .writeRaw(serverNonce)
            .writeBytes(pBytes)
            .writeBytes(qBytes)
            .writeLong(matchedKey.fingerprint)
            .writeBytes(encryptedData)
            .toByteArray()
        sendUnencryptedLocked(reqDh)

        val dhParamsBytes = readUnencryptedLocked()
        val dhReader = TlReader(dhParamsBytes)
        if (dhReader.readInt() != TlIds.SERVER_DH_PARAMS_OK) {
            throw IOException("Expected server_DH_params_ok")
        }
        if (!dhReader.readRaw(16).contentEquals(nonce)) throw IOException("server_DH_params nonce mismatch")
        if (!dhReader.readRaw(16).contentEquals(serverNonce)) throw IOException("server_DH_params server_nonce mismatch")
        val encryptedAnswer = dhReader.readBytes()

        val tmpAesKey = MtProtoCrypto.sha1(newNonce, serverNonce) +
            MtProtoCrypto.sha1(serverNonce, newNonce).copyOfRange(0, 12)
        val tmpAesIv = MtProtoCrypto.sha1(serverNonce, newNonce).copyOfRange(12, 20) +
            MtProtoCrypto.sha1(newNonce, newNonce) +
            newNonce.copyOfRange(0, 4)

        val answerWithHash = MtProtoCrypto.aesIgeDecrypt(encryptedAnswer, tmpAesKey, tmpAesIv)
        val answerReader = TlReader(answerWithHash.copyOfRange(20, answerWithHash.size))
        if (answerReader.readInt() != TlIds.SERVER_DH_INNER_DATA) {
            throw IOException("Expected server_DH_inner_data")
        }
        if (!answerReader.readRaw(16).contentEquals(nonce)) throw IOException("DH inner nonce mismatch")
        if (!answerReader.readRaw(16).contentEquals(serverNonce)) throw IOException("DH inner server_nonce mismatch")
        val g = answerReader.readInt()
        val dhPrimeBytes = answerReader.readBytes()
        val gABytes = answerReader.readBytes()
        val serverTime = answerReader.readInt()

        val localSec = (System.currentTimeMillis() / 1000L).toInt()
        timeOffsetSeconds = serverTime - localSec

        val dhPrime = BigInteger(1, dhPrimeBytes)
        val gA = BigInteger(1, gABytes)
        require(dhPrime.bitLength() == 2048) { "Invalid DH prime bit length" }
        require(g in listOf(2, 3, 4, 5, 6, 7)) { "Unexpected DH generator $g" }
        val minBound = BigInteger.ONE.shiftLeft(2048 - 64)
        require(gA > minBound && gA < dhPrime.subtract(minBound)) { "DH g_a out of safe range" }

        val b = BigInteger(1, MtProtoCrypto.randomBytes(256))
        val gB = BigInteger.valueOf(g.toLong()).modPow(b, dhPrime)
        require(gB > minBound && gB < dhPrime.subtract(minBound)) { "DH g_b out of safe range" }
        val gBBytes = gB.toUnsignedBytes()

        val clientDhInner = TlWriter()
            .writeInt(TlIds.CLIENT_DH_INNER_DATA)
            .writeRaw(nonce)
            .writeRaw(serverNonce)
            .writeLong(0L)
            .writeBytes(gBBytes)
            .toByteArray()

        val clientInnerHash = MtProtoCrypto.sha1(clientDhInner)
        val rawClientPayload = clientInnerHash + clientDhInner
        val padLen = (16 - (rawClientPayload.size % 16)) % 16
        val paddedClientPayload = if (padLen > 0) rawClientPayload + MtProtoCrypto.randomBytes(padLen) else rawClientPayload
        val encryptedClientDh = MtProtoCrypto.aesIgeEncrypt(paddedClientPayload, tmpAesKey, tmpAesIv)

        val setClientDh = TlWriter()
            .writeInt(TlIds.SET_CLIENT_DH_PARAMS)
            .writeRaw(nonce)
            .writeRaw(serverNonce)
            .writeBytes(encryptedClientDh)
            .toByteArray()
        sendUnencryptedLocked(setClientDh)

        val dhGenBytes = readUnencryptedLocked()
        val genReader = TlReader(dhGenBytes)
        if (genReader.readInt() != TlIds.DH_GEN_OK) {
            throw IOException("DH key exchange rejected by server")
        }
        if (!genReader.readRaw(16).contentEquals(nonce)) throw IOException("dh_gen_ok nonce mismatch")
        if (!genReader.readRaw(16).contentEquals(serverNonce)) throw IOException("dh_gen_ok server_nonce mismatch")
        val newNonceHash1 = genReader.readRaw(16)

        val sharedKey = gA.modPow(b, dhPrime).toFixedBytes(256)
        val authKeyAuxHash = MtProtoCrypto.sha1(sharedKey).copyOfRange(0, 8)
        val expectedHash1 = MtProtoCrypto.sha1(newNonce, byteArrayOf(1), authKeyAuxHash).copyOfRange(4, 20)
        if (!MessageDigest.isEqual(newNonceHash1, expectedHash1)) {
            throw IOException("dh_gen_ok new_nonce_hash1 verification failed")
        }

        val saltBytes = ByteArray(8) { i -> (newNonce[i].toInt() xor serverNonce[i].toInt()).toByte() }
        serverSalt = ByteBuffer.wrap(saltBytes).order(ByteOrder.LITTLE_ENDIAN).long
        authKey = sharedKey
        authKeyId = MtProtoCrypto.computeAuthKeyId(sharedKey)
        sessionId = newRandomSessionId()
        lastMessageId = 0L
        contentSeqNo = 0
        connectionInitialized = false
    }

    private fun sendUnencryptedLocked(body: ByteArray) {
        val msgId = nextMessageIdLocked()
        val packet = TlWriter(20 + body.size)
            .writeLong(0L)
            .writeLong(msgId)
            .writeInt(body.size)
            .writeRaw(body)
            .toByteArray()
        writeAbridgedFrameLocked(packet)
    }

    private fun readUnencryptedLocked(): ByteArray {
        val frame = readAbridgedFrameLocked()
        val reader = TlReader(frame)
        if (reader.readLong() != 0L) throw IOException("Expected unencrypted message")
        reader.readLong()
        val len = reader.readInt()
        return reader.readRaw(len)
    }

    private fun sendEncryptedLocked(body: ByteArray, contentRelated: Boolean): Long {
        val key = authKey ?: throw AuthKeyResetException()
        val msgId = nextMessageIdLocked()
        val seqNo = if (contentRelated) {
            val s = contentSeqNo * 2 + 1
            contentSeqNo++
            s
        } else {
            contentSeqNo * 2
        }

        val baseLen = 8 + 8 + 8 + 4 + 4 + body.size
        val minPad = 12
        val rem = (baseLen + minPad) % 16
        val padLen = minPad + if (rem == 0) 0 else (16 - rem)

        val plaintext = TlWriter(baseLen + padLen)
            .writeLong(serverSalt)
            .writeLong(sessionId)
            .writeLong(msgId)
            .writeInt(seqNo)
            .writeInt(body.size)
            .writeRaw(body)
            .writeRaw(MtProtoCrypto.randomBytes(padLen))
            .toByteArray()

        val msgKey = MtProtoCrypto.computeMsgKey(key, plaintext, fromClient = true)
        val (aesKey, aesIv) = MtProtoCrypto.deriveAesKeyIv(key, msgKey, fromClient = true)
        val encrypted = MtProtoCrypto.aesIgeEncrypt(plaintext, aesKey, aesIv)

        val outer = TlWriter(8 + 16 + encrypted.size)
            .writeLong(authKeyId)
            .writeRaw(msgKey)
            .writeRaw(encrypted)
            .toByteArray()
        writeAbridgedFrameLocked(outer)
        return msgId
    }

    private fun awaitRpcResultLocked(targetMsgId: Long): ByteArray? {
        val key = authKey ?: throw AuthKeyResetException()
        val ackIds = mutableListOf<Long>()

        repeat(24) {
            val frame = readAbridgedFrameLocked()
            if (frame.size == 4) {
                val errCode = ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN).int
                if (errCode == -404) throw AuthKeyResetException()
                throw IOException("MTProto transport error code: $errCode")
            }

            val body = decryptAndVerifyFrame(frame, key, ackIds)
            val extracted = processIncomingMessageLocked(body, targetMsgId, ackIds)
            if (ackIds.isNotEmpty()) {
                sendAckLocked(ackIds.toList())
                ackIds.clear()
            }
            if (extracted != null) return extracted
        }
        return null
    }

    private fun processIncomingMessageLocked(
        body: ByteArray,
        targetMsgId: Long,
        ackIds: MutableList<Long>,
    ): ByteArray? {
        if (body.size < 4) return null
        val reader = TlReader(body)
        return when (reader.readInt()) {
            TlIds.GZIP_PACKED -> {
                val unpacked = TlReader.gunzipBounded(reader.readBytes())
                processIncomingMessageLocked(unpacked, targetMsgId, ackIds)
            }

            TlIds.MSG_CONTAINER -> {
                val count = reader.readInt()
                var matched: ByteArray? = null
                repeat(count) {
                    val innerMsgId = reader.readLong()
                    val innerSeqNo = reader.readInt()
                    val innerLen = reader.readInt()
                    val innerBody = reader.readRaw(innerLen)
                    if (innerSeqNo and 1 != 0) ackIds.add(innerMsgId)
                    val res = processIncomingMessageLocked(innerBody, targetMsgId, ackIds)
                    if (res != null) matched = res
                }
                matched
            }

            TlIds.RPC_RESULT -> {
                val reqMsgId = reader.readLong()
                val rawResult = reader.readRemaining()
                val unwrapped = if (rawResult.size >= 4 && TlReader(rawResult).peekInt() == TlIds.GZIP_PACKED) {
                    val gzReader = TlReader(rawResult)
                    gzReader.readInt()
                    TlReader.gunzipBounded(gzReader.readBytes())
                } else {
                    rawResult
                }
                if (reqMsgId == targetMsgId) {
                    if (unwrapped.size >= 4 && TlReader(unwrapped).peekInt() == TlIds.RPC_ERROR) {
                        val errReader = TlReader(unwrapped)
                        errReader.readInt()
                        val errCode = errReader.readInt()
                        val errMsg = errReader.readString()
                        throw TelegramApiException.fromRpcError(errCode, errMsg)
                    }
                    unwrapped
                } else {
                    null
                }
            }

            TlIds.BAD_SERVER_SALT -> {
                val badMsgId = reader.readLong()
                reader.readInt()
                reader.readInt()
                serverSalt = reader.readLong()
                if (badMsgId == targetMsgId) throw RetryRpcException("Updated server salt")
                null
            }

            TlIds.BAD_MSG_NOTIFICATION -> {
                val badMsgId = reader.readLong()
                reader.readInt()
                val errorCode = reader.readInt()
                if (errorCode == 16 || errorCode == 17) lastMessageId = 0L
                if (badMsgId == targetMsgId) throw RetryRpcException("Bad message notification $errorCode")
                null
            }

            TlIds.NEW_SESSION_CREATED -> {
                reader.readLong()
                reader.readLong()
                serverSalt = reader.readLong()
                null
            }

            else -> null
        }
    }

    private fun sendAckLocked(msgIds: List<Long>) {
        try {
            val ack = TlWriter()
                .writeInt(TlIds.MSGS_ACK)
                .writeLongVector(msgIds)
                .toByteArray()
            sendEncryptedLocked(ack, contentRelated = false)
        } catch (_: Exception) {
        }
    }

    private fun writeAbridgedFrameLocked(payload: ByteArray) {
        val out = output ?: throw IOException("Socket not connected")
        require(payload.size % 4 == 0) { "MTProto payload length must be divisible by 4" }
        val words = payload.size / 4
        if (words < 0x7F) {
            out.write(words)
        } else {
            out.write(0x7F)
            out.write(words and 0xFF)
            out.write((words ushr 8) and 0xFF)
            out.write((words ushr 16) and 0xFF)
        }
        out.write(payload)
        out.flush()
    }

    private fun readAbridgedFrameLocked(): ByteArray {
        val inp = input ?: throw IOException("Socket not connected")
        val first = inp.readUnsignedByte()
        val words = if (first < 0x7F) {
            first
        } else {
            val b0 = inp.readUnsignedByte()
            val b1 = inp.readUnsignedByte()
            val b2 = inp.readUnsignedByte()
            b0 or (b1 shl 8) or (b2 shl 16)
        }
        val byteLen = words * 4
        if (byteLen <= 0 || byteLen > MAX_FRAME_BYTES) {
            throw IOException("Invalid MTProto frame length: $byteLen")
        }
        val buf = ByteArray(byteLen)
        try {
            inp.readFully(buf)
        } catch (e: EOFException) {
            throw IOException("Connection closed by Telegram server", e)
        }
        return buf
    }

    private fun nextMessageIdLocked(): Long {
        val nowMs = System.currentTimeMillis() + timeOffsetSeconds * 1000L
        val sec = nowMs / 1000L
        val ms = nowMs % 1000L
        var candidate = (sec shl 32) or ((ms shl 22) and 0xFFFFFFFCL)
        if (candidate <= lastMessageId) {
            candidate = lastMessageId + 4L
        }
        lastMessageId = candidate
        return candidate
    }

    private class RetryRpcException(msg: String) : Exception(msg)
    private class AuthKeyResetException : Exception("Auth key reset required")

    companion object {
        private const val MAX_FRAME_BYTES = 16 * 1024 * 1024

        private fun newRandomSessionId(): Long =
            ByteBuffer.wrap(MtProtoCrypto.randomBytes(8)).order(ByteOrder.LITTLE_ENDIAN).long
    }
}
