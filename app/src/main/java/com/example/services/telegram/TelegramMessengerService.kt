package com.example.services.telegram

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.transform
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * High-level Telegram messenger operations built on top of the authenticated TelegramClient.
 */
class TelegramMessengerService(
    private val client: TelegramClient,
    private val selfUserIdProvider: () -> Long?,
) {
    val connectionState: StateFlow<ConnectionBannerState>
        get() = client.connectionState

    val realtimeEvents: Flow<RealtimeTelegramEvent>
        get() = client.incomingUpdates.transform { raw ->
            val events = TelegramTlParsers.parseUpdates(raw, selfUserIdProvider())
            events.forEach { emit(it) }
        }

    fun startRealtime() {
        client.startRealtime()
    }

    fun stopRealtime() {
        client.stopRealtime()
    }

    suspend fun getDialogs(
        offsetDate: Int = 0,
        offsetId: Int = 0,
        offsetPeer: TelegramPeerRef? = null,
        limit: Int = 30,
        folderId: Int? = null,
    ): DialogsPage {
        val flags = if (folderId != null) (1 shl 1) else 0
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_DIALOGS)
            .writeInt(flags)
        if (folderId != null) writer.writeInt(folderId)
        writer.writeInt(offsetDate)
        writer.writeInt(offsetId)
        if (offsetPeer != null) {
            writer.writeInputPeer(offsetPeer)
        } else {
            writer.writeInt(TlIds.INPUT_PEER_EMPTY)
        }
        writer.writeInt(limit)
        writer.writeLong(0L) // hash

        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.parseDialogsPage(response, pageLimit = limit)
    }

    suspend fun getDialogFilters(): List<ChatFolder> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_DIALOG_FILTERS)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseDialogFilters(response)
    }

    suspend fun getHistory(
        peer: TelegramPeerRef,
        readOutboxMaxId: Int,
        offsetId: Int = 0,
        limit: Int = 40,
    ): MessagesPage {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_HISTORY)
            .writeInputPeer(peer)
            .writeInt(offsetId)
            .writeInt(0) // offset_date
            .writeInt(0) // add_offset
            .writeInt(limit)
            .writeInt(0) // max_id
            .writeInt(0) // min_id
            .writeLong(0L) // hash
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseMessagesPage(
            data = response,
            peerKey = peer.key,
            readOutboxMaxId = readOutboxMaxId,
            pageLimit = limit,
        )
    }

    data class SentMessageResult(
        val messageId: Int?,
        val events: List<RealtimeTelegramEvent>,
    )

    suspend fun sendMessage(
        peer: TelegramPeerRef,
        text: String,
        replyToMsgId: Int? = null,
        randomId: Long = newRandomId(),
    ): SentMessageResult {
        var flags = 1 shl 7 // clear_draft
        if (replyToMsgId != null) flags = flags or (1 shl 0)

        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_MESSAGE)
            .writeInt(flags)
            .writeInputPeer(peer)

        if (replyToMsgId != null) {
            writer.writeInt(TlIds.INPUT_REPLY_TO_MESSAGE)
                .writeInt(0) // flags
                .writeInt(replyToMsgId)
        }

        writer.writeString(text)
            .writeLong(randomId)

        val response = client.invokeRaw(writer.toByteArray())
        val msgId = TelegramTlParsers.parseSentMessageId(response)
        val events = TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
        return SentMessageResult(messageId = msgId, events = events)
    }

    suspend fun editMessage(
        peer: TelegramPeerRef,
        messageId: Int,
        newText: String,
    ): List<RealtimeTelegramEvent> {
        val flags = 1 shl 11 // message present
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_EDIT_MESSAGE)
            .writeInt(flags)
            .writeInputPeer(peer)
            .writeInt(messageId)
            .writeString(newText)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
    }

    suspend fun deleteMessages(
        peer: TelegramPeerRef,
        messageIds: List<Int>,
        revokeForEveryone: Boolean,
    ) {
        val query = if (peer.kind == PeerKind.CHANNEL) {
            TlWriter()
                .writeInt(TlIds.CHANNELS_DELETE_MESSAGES)
                .writeInt(TlIds.INPUT_CHANNEL)
                .writeLong(peer.id)
                .writeLong(peer.accessHash)
                .writeIntVector(messageIds)
                .toByteArray()
        } else {
            val flags = if (revokeForEveryone) (1 shl 0) else 0
            TlWriter()
                .writeInt(TlIds.MESSAGES_DELETE_MESSAGES)
                .writeInt(flags)
                .writeIntVector(messageIds)
                .toByteArray()
        }
        client.invokeRaw(query)
    }

    suspend fun forwardMessage(
        fromPeer: TelegramPeerRef,
        toPeer: TelegramPeerRef,
        messageId: Int,
    ): List<RealtimeTelegramEvent> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_FORWARD_MESSAGES)
            .writeInt(0) // flags
            .writeInputPeer(fromPeer)
            .writeIntVector(listOf(messageId))
            .writeLongVector(listOf(newRandomId()))
            .writeInputPeer(toPeer)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
    }

    suspend fun pinMessage(
        peer: TelegramPeerRef,
        messageId: Int,
        unpin: Boolean = false,
    ) {
        val flags = if (unpin) (1 shl 1) else 0
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_UPDATE_PINNED_MESSAGE)
            .writeInt(flags)
            .writeInputPeer(peer)
            .writeInt(messageId)
            .toByteArray()
        client.invokeRaw(query)
    }

    suspend fun sendReaction(
        peer: TelegramPeerRef,
        messageId: Int,
        emoji: String?,
    ) {
        val flags = if (emoji != null) (1 shl 0) or (1 shl 2) else (1 shl 0)
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_REACTION)
            .writeInt(flags)
            .writeInputPeer(peer)
            .writeInt(messageId)
            .writeInt(TlIds.VECTOR)

        if (emoji != null) {
            writer.writeInt(1)
                .writeInt(TlIds.REACTION_EMOJI)
                .writeString(emoji)
        } else {
            writer.writeInt(0)
        }
        client.invokeRaw(writer.toByteArray())
    }

    suspend fun setTyping(peer: TelegramPeerRef) {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_SET_TYPING)
            .writeInt(0) // flags
            .writeInputPeer(peer)
            .writeInt(TlIds.SEND_MESSAGE_TYPING_ACTION)
            .toByteArray()
        client.invokeRaw(query)
    }

    suspend fun readHistory(peer: TelegramPeerRef, maxId: Int) {
        val query = if (peer.kind == PeerKind.CHANNEL) {
            TlWriter()
                .writeInt(TlIds.CHANNELS_READ_HISTORY)
                .writeInt(TlIds.INPUT_CHANNEL)
                .writeLong(peer.id)
                .writeLong(peer.accessHash)
                .writeInt(maxId)
                .toByteArray()
        } else {
            TlWriter()
                .writeInt(TlIds.MESSAGES_READ_HISTORY)
                .writeInputPeer(peer)
                .writeInt(maxId)
                .toByteArray()
        }
        client.invokeRaw(query)
    }

    suspend fun toggleDialogPin(peer: TelegramPeerRef, pinned: Boolean) {
        val flags = if (pinned) (1 shl 0) else 0
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_TOGGLE_DIALOG_PIN)
            .writeInt(flags)
            .writeInt(TlIds.INPUT_DIALOG_PEER)
            .writeInputPeer(peer)
            .toByteArray()
        client.invokeRaw(query)
    }

    suspend fun setDialogMuted(peer: TelegramPeerRef, muted: Boolean) {
        setDialogMuteUntil(peer, if (muted) Int.MAX_VALUE else 0)
    }

    suspend fun setDialogMuteUntil(peer: TelegramPeerRef, muteUntilEpochSec: Int) {
        val settingsFlags = (1 shl 2) // mute_until present
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_UPDATE_NOTIFY_SETTINGS)
            .writeInt(TlIds.INPUT_NOTIFY_PEER)
            .writeInputPeer(peer)
            .writeInt(TlIds.INPUT_PEER_NOTIFY_SETTINGS)
            .writeInt(settingsFlags)
            .writeInt(muteUntilEpochSec)
            .toByteArray()
        client.invokeRaw(query)
    }

    suspend fun archiveDialog(peer: TelegramPeerRef, archive: Boolean) {
        val folderId = if (archive) 1 else 0
        val query = TlWriter()
            .writeInt(TlIds.FOLDERS_EDIT_PEER_FOLDERS)
            .writeInt(TlIds.VECTOR)
            .writeInt(1)
            .writeInt(TlIds.INPUT_FOLDER_PEER)
            .writeInputPeer(peer)
            .writeInt(folderId)
            .toByteArray()
        client.invokeRaw(query)
    }

    suspend fun markDialogUnread(peer: TelegramPeerRef, unread: Boolean) {
        val flags = if (unread) (1 shl 0) else 0
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_MARK_DIALOG_UNREAD)
            .writeInt(flags)
            .writeInt(TlIds.INPUT_DIALOG_PEER)
            .writeInputPeer(peer)
            .toByteArray()
        client.invokeRaw(query)
    }

    suspend fun deleteChat(peer: TelegramPeerRef) {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_DELETE_HISTORY)
            .writeInt(0) // flags
            .writeInputPeer(peer)
            .writeInt(0) // max_id
            .toByteArray()
        client.invokeRaw(query)
    }

    /**
     * Downloads a peer's profile photo bytes via upload.getFile + inputPeerPhotoFileLocation.
     */
    suspend fun downloadProfilePhoto(peer: TelegramPeerRef, photoId: Long): ByteArray? {
        return runCatching {
            val out = ByteArrayOutputStream()
            var offset = 0L
            val chunkSize = 64 * 1024
            repeat(6) {
                val query = TlWriter()
                    .writeInt(TlIds.UPLOAD_GET_FILE)
                    .writeInt(0) // flags
                    .writeInt(TlIds.INPUT_PEER_PHOTO_FILE_LOCATION)
                    .writeInt(0) // flags (small photo thumbnail for fast avatar load)
                    .writeInputPeer(peer)
                    .writeLong(photoId)
                    .writeLong(offset)
                    .writeInt(chunkSize)
                    .toByteArray()

                val response = client.invokeRaw(query)
                val reader = TlReader(response)
                if (reader.readInt() != TlIds.UPLOAD_FILE) return@runCatching null
                reader.readInt() // storage.FileType ctor
                reader.readInt() // mtime
                val chunk = reader.readBytes()
                if (chunk.isEmpty()) return@runCatching out.toByteArray().takeIf { it.isNotEmpty() }
                out.write(chunk)
                offset += chunk.size
                if (chunk.size < chunkSize) {
                    return@runCatching out.toByteArray()
                }
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    // --- Media Upload & Download ---

    data class UploadedInputFile(
        val fileId: Long,
        val parts: Int,
        val name: String,
        val md5Checksum: String,
        val isBig: Boolean,
    )

    sealed interface MediaDocumentSpec {
        data object Photo : MediaDocumentSpec
        data class GenericFile(val fileName: String, val mimeType: String, val forceFile: Boolean) : MediaDocumentSpec
        data class Video(
            val fileName: String,
            val mimeType: String,
            val durationSeconds: Int,
            val width: Int,
            val height: Int,
        ) : MediaDocumentSpec

        data class Voice(
            val fileName: String,
            val mimeType: String,
            val durationSeconds: Int,
            val waveformBars: List<Float>,
        ) : MediaDocumentSpec
    }

    suspend fun uploadFile(
        bytesStream: java.io.InputStream,
        fileName: String,
        totalBytes: Long,
        isPremiumUser: Boolean = false,
        onProgress: (Float) -> Unit,
    ): UploadedInputFile {
        if (totalBytes <= 0L) {
            throw TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, "MEDIA_EMPTY")
        }
        val maxAllowed = if (isPremiumUser) MAX_PREMIUM_FILE_BYTES else MAX_STANDARD_FILE_BYTES
        if (totalBytes > maxAllowed) {
            throw TelegramApiException(TelegramErrorCode.FILE_TOO_BIG, "FILE_TOO_BIG")
        }

        val chunkSize = if (totalBytes > 512L * 1024L * 1024L) 512 * 1024 else 256 * 1024
        val totalParts = ((totalBytes + chunkSize - 1) / chunkSize).toInt().coerceAtLeast(1)
        val isBig = totalBytes > 10L * 1024L * 1024L
        val fileId = newRandomId()
        val md5 = if (!isBig) java.security.MessageDigest.getInstance("MD5") else null
        val buffer = ByteArray(chunkSize)
        var partIndex = 0
        var uploadedBytes = 0L

        while (true) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            var readTotal = 0
            while (readTotal < chunkSize) {
                val n = bytesStream.read(buffer, readTotal, chunkSize - readTotal)
                if (n <= 0) break
                readTotal += n
            }
            if (readTotal <= 0) break

            val chunk = if (readTotal == chunkSize) buffer else buffer.copyOf(readTotal)
            md5?.update(chunk)

            val query = if (isBig) {
                TlWriter(chunk.size + 32)
                    .writeInt(TlIds.UPLOAD_SAVE_BIG_FILE_PART)
                    .writeLong(fileId)
                    .writeInt(partIndex)
                    .writeInt(totalParts)
                    .writeBytes(chunk)
                    .toByteArray()
            } else {
                TlWriter(chunk.size + 32)
                    .writeInt(TlIds.UPLOAD_SAVE_FILE_PART)
                    .writeLong(fileId)
                    .writeInt(partIndex)
                    .writeBytes(chunk)
                    .toByteArray()
            }

            val resp = client.invokeRaw(query)
            val ok = runCatching { TlReader(resp).readBool() }.getOrDefault(false)
            if (!ok) {
                throw TelegramApiException(TelegramErrorCode.FILE_PARTS_INVALID, "FILE_PARTS_INVALID")
            }

            partIndex++
            uploadedBytes += chunk.size
            onProgress((uploadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
        }

        if (partIndex == 0) {
            throw TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, "MEDIA_EMPTY")
        }

        val md5Hex = md5?.digest()?.joinToString("") { "%02x".format(it) }.orEmpty()
        return UploadedInputFile(
            fileId = fileId,
            parts = partIndex,
            name = fileName.ifBlank { "file.bin" },
            md5Checksum = md5Hex,
            isBig = isBig,
        )
    }

    suspend fun sendUploadedMedia(
        peer: TelegramPeerRef,
        uploaded: UploadedInputFile,
        spec: MediaDocumentSpec,
        caption: String = "",
        replyToMsgId: Int? = null,
    ): SentMessageResult {
        var flags = 1 shl 7 // clear_draft
        if (replyToMsgId != null) flags = flags or (1 shl 0)

        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_MEDIA)
            .writeInt(flags)
            .writeInputPeer(peer)

        if (replyToMsgId != null) {
            writer.writeInt(TlIds.INPUT_REPLY_TO_MESSAGE)
                .writeInt(0)
                .writeInt(replyToMsgId)
        }

        writeUploadedInputMedia(writer, uploaded, spec)
        writer.writeString(caption)
            .writeLong(newRandomId())

        val response = client.invokeRaw(writer.toByteArray())
        val msgId = TelegramTlParsers.parseSentMessageId(response)
        val events = TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
        return SentMessageResult(messageId = msgId, events = events)
    }

    suspend fun sendAlbum(
        peer: TelegramPeerRef,
        items: List<Pair<UploadedInputFile, MediaDocumentSpec>>,
        caption: String = "",
        replyToMsgId: Int? = null,
    ): List<RealtimeTelegramEvent> {
        if (items.isEmpty()) return emptyList()
        if (items.size == 1) {
            val (up, spec) = items.first()
            return sendUploadedMedia(peer, up, spec, caption, replyToMsgId).events
        }

        val allEvents = mutableListOf<RealtimeTelegramEvent>()
        val batches = items.chunked(10)
        for ((batchIdx, batch) in batches.withIndex()) {
            if (batch.size == 1) {
                val (up, spec) = batch.first()
                allEvents += sendUploadedMedia(
                    peer = peer,
                    uploaded = up,
                    spec = spec,
                    caption = if (batchIdx == 0) caption else "",
                    replyToMsgId = if (batchIdx == 0) replyToMsgId else null,
                ).events
                continue
            }

            val prepared = batch.map { (uploaded, spec) ->
                val uploadMediaQuery = TlWriter()
                    .writeInt(TlIds.MESSAGES_UPLOAD_MEDIA)
                    .writeInt(0) // flags
                    .writeInputPeer(peer)
                writeUploadedInputMedia(uploadMediaQuery, uploaded, spec)
                val mediaResp = client.invokeRaw(uploadMediaQuery.toByteArray())
                TelegramTlParsers.parseUploadedMediaToInputMedia(mediaResp)
                    ?: throw TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, "MEDIA_INVALID")
            }

            var flags = 1 shl 7 // clear_draft
            if (batchIdx == 0 && replyToMsgId != null) flags = flags or (1 shl 0)

            val writer = TlWriter()
                .writeInt(TlIds.MESSAGES_SEND_MULTI_MEDIA)
                .writeInt(flags)
                .writeInputPeer(peer)

            if (batchIdx == 0 && replyToMsgId != null) {
                writer.writeInt(TlIds.INPUT_REPLY_TO_MESSAGE)
                    .writeInt(0)
                    .writeInt(replyToMsgId)
            }

            writer.writeInt(TlIds.VECTOR)
                .writeInt(prepared.size)

            prepared.forEachIndexed { idx, inputMedia ->
                writer.writeInt(TlIds.INPUT_SINGLE_MEDIA)
                    .writeInt(0) // flags
                when (inputMedia) {
                    is TelegramTlParsers.UploadedMediaInput.Photo -> {
                        writer.writeInt(TlIds.INPUT_MEDIA_PHOTO)
                            .writeInt(0)
                            .writeInt(TlIds.INPUT_PHOTO)
                            .writeLong(inputMedia.id)
                            .writeLong(inputMedia.accessHash)
                            .writeBytes(inputMedia.fileReference)
                    }

                    is TelegramTlParsers.UploadedMediaInput.Document -> {
                        writer.writeInt(TlIds.INPUT_MEDIA_DOCUMENT)
                            .writeInt(0)
                            .writeInt(TlIds.INPUT_DOCUMENT)
                            .writeLong(inputMedia.id)
                            .writeLong(inputMedia.accessHash)
                            .writeBytes(inputMedia.fileReference)
                    }
                }
                writer.writeLong(newRandomId())
                    .writeString(if (batchIdx == 0 && idx == 0) caption else "")
            }

            val response = client.invokeRaw(writer.toByteArray())
            allEvents += TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
        }
        return allEvents
    }

    suspend fun sendSticker(
        peer: TelegramPeerRef,
        sticker: StickerItem,
        replyToMsgId: Int? = null,
    ): SentMessageResult {
        var flags = 1 shl 7 // clear_draft
        if (replyToMsgId != null) flags = flags or (1 shl 0)

        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_MEDIA)
            .writeInt(flags)
            .writeInputPeer(peer)

        if (replyToMsgId != null) {
            writer.writeInt(TlIds.INPUT_REPLY_TO_MESSAGE)
                .writeInt(0)
                .writeInt(replyToMsgId)
        }

        writer.writeInt(TlIds.INPUT_MEDIA_DOCUMENT)
            .writeInt(0) // flags
            .writeInt(TlIds.INPUT_DOCUMENT)
            .writeLong(sticker.documentRef.id)
            .writeLong(sticker.documentRef.accessHash)
            .writeBytes(sticker.documentRef.fileReference)
            .writeString("")
            .writeLong(newRandomId())

        val response = client.invokeRaw(writer.toByteArray())
        val msgId = TelegramTlParsers.parseSentMessageId(response)
        val events = TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
        return SentMessageResult(messageId = msgId, events = events)
    }

    suspend fun downloadPhotoToStream(
        ref: TelegramPhotoRef,
        thumbType: String = ref.largestThumbType,
        outStream: java.io.OutputStream,
        expectedBytes: Long = 0L,
        onProgress: (Float) -> Unit = {},
    ) {
        downloadLocationChunks(
            initialDcId = ref.dcId,
            outStream = outStream,
            expectedBytes = expectedBytes,
            onProgress = onProgress,
        ) { writer ->
            writer.writeInt(TlIds.INPUT_PHOTO_FILE_LOCATION)
                .writeLong(ref.id)
                .writeLong(ref.accessHash)
                .writeBytes(ref.fileReference)
                .writeString(thumbType)
        }
    }

    suspend fun downloadDocumentToStream(
        ref: TelegramDocumentRef,
        thumbType: String = "",
        outStream: java.io.OutputStream,
        expectedBytes: Long = 0L,
        onProgress: (Float) -> Unit = {},
    ) {
        downloadLocationChunks(
            initialDcId = ref.dcId,
            outStream = outStream,
            expectedBytes = expectedBytes,
            onProgress = onProgress,
        ) { writer ->
            writer.writeInt(TlIds.INPUT_DOCUMENT_FILE_LOCATION)
                .writeLong(ref.id)
                .writeLong(ref.accessHash)
                .writeBytes(ref.fileReference)
                .writeString(thumbType)
        }
    }

    suspend fun getAllStickers(): List<StickerSetSummary> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_ALL_STICKERS)
            .writeLong(0L) // hash
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseStickerSets(response)
    }

    suspend fun getStickerSet(setId: Long, accessHash: Long): StickerSetPack? {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_STICKER_SET)
            .writeInt(TlIds.INPUT_STICKER_SET_ID)
            .writeLong(setId)
            .writeLong(accessHash)
            .writeInt(0) // hash
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseStickerPack(response)
    }

    suspend fun getWebPagePreview(url: String): WebPagePreview? {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_WEB_PAGE)
            .writeString(url)
            .writeInt(0) // hash
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseMessagesWebPage(response)
    }

    private fun writeUploadedInputMedia(
        writer: TlWriter,
        uploaded: UploadedInputFile,
        spec: MediaDocumentSpec,
    ) {
        fun writeInputFile() {
            if (uploaded.isBig) {
                writer.writeInt(TlIds.INPUT_FILE_BIG)
                    .writeLong(uploaded.fileId)
                    .writeInt(uploaded.parts)
                    .writeString(uploaded.name)
            } else {
                writer.writeInt(TlIds.INPUT_FILE)
                    .writeLong(uploaded.fileId)
                    .writeInt(uploaded.parts)
                    .writeString(uploaded.name)
                    .writeString(uploaded.md5Checksum)
            }
        }

        when (spec) {
            MediaDocumentSpec.Photo -> {
                writer.writeInt(TlIds.INPUT_MEDIA_UPLOADED_PHOTO)
                    .writeInt(0) // flags
                writeInputFile()
            }

            is MediaDocumentSpec.GenericFile -> {
                val flags = if (spec.forceFile) (1 shl 4) else 0
                writer.writeInt(TlIds.INPUT_MEDIA_UPLOADED_DOCUMENT)
                    .writeInt(flags)
                writeInputFile()
                writer.writeString(spec.mimeType)
                    .writeInt(TlIds.VECTOR)
                    .writeInt(1)
                    .writeInt(TlIds.DOCUMENT_ATTRIBUTE_FILENAME)
                    .writeString(spec.fileName)
            }

            is MediaDocumentSpec.Video -> {
                writer.writeInt(TlIds.INPUT_MEDIA_UPLOADED_DOCUMENT)
                    .writeInt(0)
                writeInputFile()
                writer.writeString(spec.mimeType)
                    .writeInt(TlIds.VECTOR)
                    .writeInt(2)
                    .writeInt(TlIds.DOCUMENT_ATTRIBUTE_VIDEO)
                    .writeInt(1 shl 1) // supports_streaming
                    .writeDouble(spec.durationSeconds.toDouble())
                    .writeInt(spec.width.coerceAtLeast(1))
                    .writeInt(spec.height.coerceAtLeast(1))
                    .writeInt(TlIds.DOCUMENT_ATTRIBUTE_FILENAME)
                    .writeString(spec.fileName)
            }

            is MediaDocumentSpec.Voice -> {
                val packedWave = TelegramTlParsers.packTelegramWaveform(spec.waveformBars)
                val audioFlags = (1 shl 10) or (1 shl 2) // voice + waveform
                writer.writeInt(TlIds.INPUT_MEDIA_UPLOADED_DOCUMENT)
                    .writeInt(0)
                writeInputFile()
                writer.writeString(spec.mimeType)
                    .writeInt(TlIds.VECTOR)
                    .writeInt(2)
                    .writeInt(TlIds.DOCUMENT_ATTRIBUTE_AUDIO)
                    .writeInt(audioFlags)
                    .writeInt(spec.durationSeconds.coerceAtLeast(1))
                    .writeBytes(packedWave)
                    .writeInt(TlIds.DOCUMENT_ATTRIBUTE_FILENAME)
                    .writeString(spec.fileName)
            }
        }
    }

    private suspend fun downloadLocationChunks(
        initialDcId: Int,
        outStream: java.io.OutputStream,
        expectedBytes: Long,
        onProgress: (Float) -> Unit,
        writeLocation: (TlWriter) -> Unit,
    ) {
        var activeDc = if (initialDcId in 1..5) initialDcId else client.currentDcId
        var offset = 0L
        val chunkSize = 128 * 1024
        var migrations = 0

        while (true) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val queryWriter = TlWriter()
                .writeInt(TlIds.UPLOAD_GET_FILE)
                .writeInt(0) // flags
            writeLocation(queryWriter)
            queryWriter.writeLong(offset)
                .writeInt(chunkSize)

            val response = try {
                client.invokeRawOnDc(activeDc, queryWriter.toByteArray())
            } catch (e: TelegramApiException) {
                if (e.code == TelegramErrorCode.FILE_MIGRATE && e.targetDc in 1..5 && migrations < 3) {
                    activeDc = e.targetDc
                    migrations++
                    continue
                }
                throw e
            }

            val reader = TlReader(response)
            when (val ctor = reader.readInt()) {
                TlIds.UPLOAD_FILE -> {
                    reader.readInt() // storage.FileType ctor
                    reader.readInt() // mtime
                    val chunk = reader.readBytes()
                    if (chunk.isEmpty()) break
                    outStream.write(chunk)
                    offset += chunk.size
                    if (expectedBytes > 0L) {
                        onProgress((offset.toFloat() / expectedBytes.toFloat()).coerceIn(0f, 1f))
                    }
                    if (chunk.size < chunkSize) break
                }

                TlIds.UPLOAD_FILE_CDN_REDIRECT -> {
                    val dc = reader.readInt()
                    if (dc in 1..5 && migrations < 3) {
                        activeDc = dc
                        migrations++
                        continue
                    }
                    break
                }

                else -> throw IllegalStateException("Unexpected upload.getFile response 0x${ctor.toUInt().toString(16)}")
            }
        }
        outStream.flush()
    }

    // --- Channels, Admins, Pinned Messages, Shared Media, Comments & Polls ---

    enum class ParticipantFilterKind {
        RECENT,
        ADMINS,
        BANNED,
        KICKED,
        SEARCH,
    }

    suspend fun createChannel(
        title: String,
        about: String,
        broadcast: Boolean = true,
    ): TelegramTlParsers.UpdatesChatExtraction {
        val flags = if (broadcast) (1 shl 0) else (1 shl 1)
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_CREATE_CHANNEL)
            .writeInt(flags)
            .writeString(title)
            .writeString(about)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.extractUpdatesWithChats(response, selfUserIdProvider())
    }

    suspend fun checkChannelUsername(
        channelPeer: TelegramPeerRef?,
        username: String,
    ): Boolean {
        val writer = TlWriter()
            .writeInt(TlIds.CHANNELS_CHECK_USERNAME)
        if (channelPeer != null && channelPeer.kind == PeerKind.CHANNEL) {
            writer.writeInputChannel(channelPeer)
        } else {
            writer.writeInt(TlIds.INPUT_CHANNEL_EMPTY)
        }
        writer.writeString(username.trim().removePrefix("@"))
        val response = client.invokeRaw(writer.toByteArray())
        return TlReader(response).readBool()
    }

    suspend fun updateChannelUsername(
        channelPeer: TelegramPeerRef,
        username: String,
    ): Boolean {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_UPDATE_USERNAME)
            .writeInputChannel(channelPeer)
            .writeString(username.trim().removePrefix("@"))
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun editChannelPhoto(
        channelPeer: TelegramPeerRef,
        uploaded: UploadedInputFile,
    ): TelegramTlParsers.UpdatesChatExtraction {
        val writer = TlWriter()
            .writeInt(TlIds.CHANNELS_EDIT_PHOTO)
            .writeInputChannel(channelPeer)
            .writeInt(TlIds.INPUT_CHAT_UPLOADED_PHOTO)
            .writeInt(1 shl 0) // file present
        if (uploaded.isBig) {
            writer.writeInt(TlIds.INPUT_FILE_BIG)
                .writeLong(uploaded.fileId)
                .writeInt(uploaded.parts)
                .writeString(uploaded.name)
        } else {
            writer.writeInt(TlIds.INPUT_FILE)
                .writeLong(uploaded.fileId)
                .writeInt(uploaded.parts)
                .writeString(uploaded.name)
                .writeString(uploaded.md5Checksum)
        }
        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.extractUpdatesWithChats(response, selfUserIdProvider())
    }

    suspend fun exportChatInvite(peer: TelegramPeerRef): String? {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_EXPORT_CHAT_INVITE)
            .writeInt(0) // flags
            .writeInputPeer(peer)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseExportedChatInvite(response)
    }

    suspend fun resolveUsername(username: String): TelegramTlParsers.ResolvedPeerResult? {
        val clean = username.trim().removePrefix("@")
        val query = TlWriter()
            .writeInt(TlIds.CONTACTS_RESOLVE_USERNAME)
            .writeString(clean)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseResolvedPeer(response)
    }

    suspend fun checkChatInvite(hash: String): InviteCheckResult? {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_CHECK_CHAT_INVITE)
            .writeString(hash)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseCheckChatInvite(response)
    }

    suspend fun importChatInvite(hash: String): TelegramTlParsers.UpdatesChatExtraction {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_IMPORT_CHAT_INVITE)
            .writeString(hash)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.extractUpdatesWithChats(response, selfUserIdProvider())
    }

    suspend fun joinChannel(channelPeer: TelegramPeerRef): TelegramTlParsers.UpdatesChatExtraction {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_JOIN_CHANNEL)
            .writeInputChannel(channelPeer)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.extractUpdatesWithChats(response, selfUserIdProvider())
    }

    suspend fun leaveChannel(channelPeer: TelegramPeerRef): TelegramTlParsers.UpdatesChatExtraction {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_LEAVE_CHANNEL)
            .writeInputChannel(channelPeer)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.extractUpdatesWithChats(response, selfUserIdProvider())
    }

    suspend fun getFullChannel(channelPeer: TelegramPeerRef): TelegramTlParsers.FullChatResult? {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_GET_FULL_CHANNEL)
            .writeInputChannel(channelPeer)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseMessagesChatFull(response, channelPeer.key)
    }

    suspend fun getFullChat(chatId: Long): TelegramTlParsers.FullChatResult? {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_FULL_CHAT)
            .writeLong(chatId)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseMessagesChatFull(response, "${PeerKind.CHAT.name}:$chatId")
    }

    suspend fun getDiscussionMessage(
        channelPeer: TelegramPeerRef,
        msgId: Int,
    ): TelegramTlParsers.DiscussionMessageResult? {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_DISCUSSION_MESSAGE)
            .writeInputPeer(channelPeer)
            .writeInt(msgId)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseDiscussionMessageResult(response)
    }

    suspend fun getReplies(
        channelPeer: TelegramPeerRef,
        msgId: Int,
        offsetId: Int = 0,
        limit: Int = 40,
    ): MessagesPage {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_REPLIES)
            .writeInputPeer(channelPeer)
            .writeInt(msgId)
            .writeInt(offsetId)
            .writeInt(0) // offset_date
            .writeInt(0) // add_offset
            .writeInt(limit)
            .writeInt(0) // max_id
            .writeInt(0) // min_id
            .writeLong(0L) // hash
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseMessagesPage(
            data = response,
            peerKey = channelPeer.key,
            readOutboxMaxId = Int.MAX_VALUE,
            pageLimit = limit,
        )
    }

    suspend fun getChannelParticipants(
        channelPeer: TelegramPeerRef,
        filterKind: ParticipantFilterKind,
        queryText: String = "",
        offset: Int = 0,
        limit: Int = 50,
    ): TelegramTlParsers.ChannelParticipantsPage {
        val writer = TlWriter()
            .writeInt(TlIds.CHANNELS_GET_PARTICIPANTS)
            .writeInputChannel(channelPeer)
        when (filterKind) {
            ParticipantFilterKind.RECENT -> writer.writeInt(TlIds.CHANNEL_PARTICIPANTS_RECENT)
            ParticipantFilterKind.ADMINS -> writer.writeInt(TlIds.CHANNEL_PARTICIPANTS_ADMINS)
            ParticipantFilterKind.BANNED -> writer.writeInt(TlIds.CHANNEL_PARTICIPANTS_BANNED).writeString(queryText)
            ParticipantFilterKind.KICKED -> writer.writeInt(TlIds.CHANNEL_PARTICIPANTS_KICKED).writeString(queryText)
            ParticipantFilterKind.SEARCH -> writer.writeInt(TlIds.CHANNEL_PARTICIPANTS_SEARCH).writeString(queryText)
        }
        writer.writeInt(offset)
            .writeInt(limit)
            .writeLong(0L) // hash
        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.parseChannelParticipantsPage(response)
    }

    suspend fun editChannelAdmin(
        channelPeer: TelegramPeerRef,
        user: CachedUser,
        rights: ChatAdminRights,
        rank: String = "",
    ): List<RealtimeTelegramEvent> {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_EDIT_ADMIN)
            .writeInputChannel(channelPeer)
            .writeInputUser(user.id, user.accessHash)
            .writeInt(TlIds.CHAT_ADMIN_RIGHTS)
            .writeInt(rights.toFlags())
            .writeString(rank.take(16))
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
    }

    suspend fun editBasicChatAdmin(
        chatId: Long,
        user: CachedUser,
        isAdmin: Boolean,
    ): Boolean {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_EDIT_CHAT_ADMIN)
            .writeLong(chatId)
            .writeInputUser(user.id, user.accessHash)
            .writeBool(isAdmin)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun editBannedParticipant(
        channelPeer: TelegramPeerRef,
        user: CachedUser,
        rights: ChatBannedRights,
    ): List<RealtimeTelegramEvent> {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_EDIT_BANNED)
            .writeInputChannel(channelPeer)
            .writeInputPeer(user.peerRef)
            .writeInt(TlIds.CHAT_BANNED_RIGHTS)
            .writeInt(rights.toFlags())
            .writeInt(rights.untilDate)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
    }

    suspend fun editDefaultBannedRights(
        peer: TelegramPeerRef,
        rights: ChatBannedRights,
    ): List<RealtimeTelegramEvent> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_EDIT_CHAT_DEFAULT_BANNED_RIGHTS)
            .writeInputPeer(peer)
            .writeInt(TlIds.CHAT_BANNED_RIGHTS)
            .writeInt(rights.toFlags())
            .writeInt(0) // until_date (forever for default rights)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
    }

    suspend fun toggleSlowMode(
        channelPeer: TelegramPeerRef,
        seconds: Int,
    ): List<RealtimeTelegramEvent> {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_TOGGLE_SLOW_MODE)
            .writeInputChannel(channelPeer)
            .writeInt(seconds)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
    }

    suspend fun getAdminLog(
        channelPeer: TelegramPeerRef,
        queryText: String = "",
        maxId: Long = 0L,
        limit: Int = 50,
    ): List<AdminLogEventItem> {
        val query = TlWriter()
            .writeInt(TlIds.CHANNELS_GET_ADMIN_LOG)
            .writeInt(0) // flags (all events)
            .writeInputChannel(channelPeer)
            .writeString(queryText)
            .writeLong(maxId)
            .writeLong(0L) // min_id
            .writeInt(limit)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseAdminLogResults(response)
    }

    suspend fun searchMessages(
        peer: TelegramPeerRef,
        filterCtor: Int,
        offsetId: Int = 0,
        limit: Int = 40,
        queryText: String = "",
        fromPeer: TelegramPeerRef? = null,
    ): MessagesPage {
        val flags = if (fromPeer != null) (1 shl 0) else 0
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEARCH)
            .writeInt(flags)
            .writeInputPeer(peer)
            .writeString(queryText)
        if (fromPeer != null) {
            writer.writeInputPeer(fromPeer)
        }
        writer.writeInt(filterCtor)
            .writeInt(0) // min_date
            .writeInt(0) // max_date
            .writeInt(offsetId)
            .writeInt(0) // add_offset
            .writeInt(limit)
            .writeInt(0) // max_id
            .writeInt(0) // min_id
            .writeLong(0L) // hash
        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.parseMessagesPage(
            data = response,
            peerKey = peer.key,
            readOutboxMaxId = Int.MAX_VALUE,
            pageLimit = limit,
        )
    }

    suspend fun sendPoll(
        peer: TelegramPeerRef,
        draft: PollDraft,
        replyToMsgId: Int? = null,
    ): SentMessageResult {
        var flags = 1 shl 7 // clear_draft
        if (replyToMsgId != null) flags = flags or (1 shl 0)

        var pollFlags = 0
        if (!draft.isAnonymous) pollFlags = pollFlags or (1 shl 1) // public_voters
        if (draft.isMultipleChoice && !draft.isQuiz) pollFlags = pollFlags or (1 shl 2) // multiple_choice
        if (draft.isQuiz) pollFlags = pollFlags or (1 shl 3) // quiz

        var inputMediaFlags = 0
        val correctIdx = draft.correctOptionIndex
        if (draft.isQuiz && correctIdx != null && correctIdx in draft.options.indices) {
            inputMediaFlags = inputMediaFlags or (1 shl 0) // correct_answers
            if (!draft.solution.isNullOrBlank()) {
                inputMediaFlags = inputMediaFlags or (1 shl 1) // solution + solution_entities
            }
        }

        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_MEDIA)
            .writeInt(flags)
            .writeInputPeer(peer)

        if (replyToMsgId != null) {
            writer.writeInt(TlIds.INPUT_REPLY_TO_MESSAGE)
                .writeInt(0)
                .writeInt(replyToMsgId)
        }

        writer.writeInt(TlIds.INPUT_MEDIA_POLL)
            .writeInt(inputMediaFlags)
            .writeInt(TlIds.POLL)
            .writeLong(0L) // id (assigned by server)
            .writeInt(pollFlags)
            .writeTextWithEntities(draft.question.trim())
            .writeInt(TlIds.VECTOR)
            .writeInt(draft.options.size)

        draft.options.forEachIndexed { idx, optText ->
            val optBytes = byteArrayOf(('0'.code + idx).toByte())
            writer.writeInt(TlIds.POLL_ANSWER)
                .writeTextWithEntities(optText.trim())
                .writeBytes(optBytes)
        }

        if ((inputMediaFlags and (1 shl 0)) != 0 && correctIdx != null) {
            writer.writeInt(TlIds.VECTOR)
                .writeInt(1)
                .writeBytes(byteArrayOf(('0'.code + correctIdx).toByte()))
        }
        if ((inputMediaFlags and (1 shl 1)) != 0) {
            writer.writeString(draft.solution?.trim().orEmpty())
                .writeInt(TlIds.VECTOR)
                .writeInt(0) // solution_entities
        }

        writer.writeString("") // message caption
            .writeLong(newRandomId())

        val response = client.invokeRaw(writer.toByteArray())
        val msgId = TelegramTlParsers.parseSentMessageId(response)
        val events = TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
        return SentMessageResult(messageId = msgId, events = events)
    }

    suspend fun sendVote(
        peer: TelegramPeerRef,
        msgId: Int,
        chosenOptions: List<ByteArray>,
    ): List<RealtimeTelegramEvent> {
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_VOTE)
            .writeInputPeer(peer)
            .writeInt(msgId)
            .writeInt(TlIds.VECTOR)
            .writeInt(chosenOptions.size)
        chosenOptions.forEach { writer.writeBytes(it) }
        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
    }

    // --- Profile, Username, Profile Photos & Active Sessions (Settings) ---

    suspend fun getFullSelfUser(): UserFullProfile? {
        val query = TlWriter()
            .writeInt(TlIds.USERS_GET_FULL_USER)
            .writeInt(TlIds.INPUT_USER_SELF)
            .toByteArray()
        val response = client.invokeRaw(query)
        val profile = TelegramTlParsers.parseUsersUserFull(response) ?: return null
        val photos = runCatching { getUserProfilePhotos(limit = 20) }.getOrDefault(emptyList())
        return profile.copy(profilePhotos = photos)
    }

    suspend fun updateProfile(
        firstName: String,
        lastName: String,
        about: String,
    ): Pair<TelegramUser, Long?>? {
        val flags = (1 shl 0) or (1 shl 1) or (1 shl 2)
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_UPDATE_PROFILE)
            .writeInt(flags)
            .writeString(firstName.trim())
            .writeString(lastName.trim())
            .writeString(about.trim())
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseSingleUser(response)
    }

    suspend fun checkAccountUsername(username: String): Boolean {
        val clean = username.trim().removePrefix("@")
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_CHECK_USERNAME)
            .writeString(clean)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun updateAccountUsername(username: String): Pair<TelegramUser, Long?>? {
        val clean = username.trim().removePrefix("@")
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_UPDATE_USERNAME)
            .writeString(clean)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseSingleUser(response)
    }

    suspend fun getUserProfilePhotos(limit: Int = 20): List<TelegramPhotoRef> {
        val query = TlWriter()
            .writeInt(TlIds.PHOTOS_GET_USER_PHOTOS)
            .writeInt(TlIds.INPUT_USER_SELF)
            .writeInt(0) // offset
            .writeLong(0L) // max_id
            .writeInt(limit)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseUserPhotosResponse(response)
    }

    suspend fun uploadProfilePhoto(uploaded: UploadedInputFile): TelegramPhotoRef? {
        val writer = TlWriter()
            .writeInt(TlIds.PHOTOS_UPLOAD_PROFILE_PHOTO)
            .writeInt(1 shl 0) // file present
        if (uploaded.isBig) {
            writer.writeInt(TlIds.INPUT_FILE_BIG)
                .writeLong(uploaded.fileId)
                .writeInt(uploaded.parts)
                .writeString(uploaded.name)
        } else {
            writer.writeInt(TlIds.INPUT_FILE)
                .writeLong(uploaded.fileId)
                .writeInt(uploaded.parts)
                .writeString(uploaded.name)
                .writeString(uploaded.md5Checksum)
        }
        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.parseUserPhotosResponse(response).firstOrNull()
    }

    suspend fun deleteProfilePhotos(photos: List<TelegramPhotoRef>): List<Long> {
        if (photos.isEmpty()) return emptyList()
        val writer = TlWriter()
            .writeInt(TlIds.PHOTOS_DELETE_PHOTOS)
            .writeInt(TlIds.VECTOR)
            .writeInt(photos.size)
        photos.forEach { photo ->
            writer.writeInt(TlIds.INPUT_PHOTO)
                .writeLong(photo.id)
                .writeLong(photo.accessHash)
                .writeBytes(photo.fileReference)
        }
        val response = client.invokeRaw(writer.toByteArray())
        val reader = TlReader(response)
        if (reader.readInt() != TlIds.VECTOR) return emptyList()
        val count = reader.readInt().coerceAtLeast(0)
        return List(count) { reader.readLong() }
    }

    suspend fun getAuthorizations(): List<ActiveSessionInfo> {
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_GET_AUTHORIZATIONS)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseAccountAuthorizations(response)
    }

    suspend fun resetAuthorization(hash: Long): Boolean {
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_RESET_AUTHORIZATION)
            .writeLong(hash)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun resetAllOtherAuthorizations(): Boolean {
        val query = TlWriter()
            .writeInt(TlIds.AUTH_RESET_AUTHORIZATIONS)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    // --- Global Search, Top Peers, Notify Settings, Sticker Management & GIFs ---

    suspend fun getTopPeers(limit: Int = 15): Pair<List<PeerSearchHit>, Map<Long, CachedUser>> {
        val flags = (1 shl 0) // correspondents
        val query = TlWriter()
            .writeInt(TlIds.CONTACTS_GET_TOP_PEERS)
            .writeInt(flags)
            .writeInt(0) // offset
            .writeInt(limit)
            .writeLong(0L) // hash
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseTopPeers(response)
    }

    suspend fun searchContactsAndGlobal(queryText: String, limit: Int = 25): GlobalSearchPeerResults {
        val query = TlWriter()
            .writeInt(TlIds.CONTACTS_SEARCH)
            .writeString(queryText.trim())
            .writeInt(limit)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseContactsFound(response)
    }

    suspend fun searchGlobalMessages(
        queryText: String,
        filterCtor: Int = TlIds.INPUT_MESSAGES_FILTER_EMPTY,
        offsetRate: Int = 0,
        offsetPeer: TelegramPeerRef? = null,
        offsetId: Int = 0,
        limit: Int = 30,
    ): MessagesPage {
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEARCH_GLOBAL)
            .writeInt(0) // flags
            .writeString(queryText)
            .writeInt(filterCtor)
            .writeInt(0) // min_date
            .writeInt(0) // max_date
            .writeInt(offsetRate)
        if (offsetPeer != null) {
            writer.writeInputPeer(offsetPeer)
        } else {
            writer.writeInt(TlIds.INPUT_PEER_EMPTY)
        }
        writer.writeInt(offsetId)
            .writeInt(limit)
        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.parseMessagesPage(
            data = response,
            peerKey = "",
            readOutboxMaxId = Int.MAX_VALUE,
            pageLimit = limit,
        )
    }

    suspend fun getPeerNotifySettings(peer: TelegramPeerRef): TelegramPeerNotifyState {
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_GET_NOTIFY_SETTINGS)
            .writeInt(TlIds.INPUT_NOTIFY_PEER)
            .writeInputPeer(peer)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parsePeerNotifySettings(response)
    }

    suspend fun getScopeNotifySettings(scopeCtor: Int): TelegramPeerNotifyState {
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_GET_NOTIFY_SETTINGS)
            .writeInt(scopeCtor)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parsePeerNotifySettings(response)
    }

    suspend fun updateScopeNotifySettings(
        scopeCtor: Int,
        enabled: Boolean,
        showPreviews: Boolean,
        soundEnabled: Boolean,
    ): Boolean {
        val muteUntil = if (enabled) 0 else Int.MAX_VALUE
        val settingsFlags = (1 shl 0) or (1 shl 1) or (1 shl 2)
        val query = TlWriter()
            .writeInt(TlIds.ACCOUNT_UPDATE_NOTIFY_SETTINGS)
            .writeInt(scopeCtor)
            .writeInt(TlIds.INPUT_PEER_NOTIFY_SETTINGS)
            .writeInt(settingsFlags)
            .writeBool(showPreviews)
            .writeBool(!soundEnabled) // silent = !soundEnabled
            .writeInt(muteUntil)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun getStickerSetByRef(ref: InputStickerSetRef): StickerSetPack? {
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_STICKER_SET)
        when {
            ref.id != null && ref.id != 0L -> {
                writer.writeInt(TlIds.INPUT_STICKER_SET_ID)
                    .writeLong(ref.id)
                    .writeLong(ref.accessHash)
            }
            !ref.shortName.isNullOrBlank() -> {
                writer.writeInt(TlIds.INPUT_STICKER_SET_SHORT_NAME)
                    .writeString(ref.shortName)
            }
            else -> return null
        }
        writer.writeInt(0) // hash
        val response = client.invokeRaw(writer.toByteArray())
        return TelegramTlParsers.parseStickerPack(response)
    }

    suspend fun reorderStickerSets(orderIds: List<Long>): Boolean {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_REORDER_STICKER_SETS)
            .writeInt(0) // flags (masks=false, emojis=false)
            .writeLongVector(orderIds)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun installStickerSet(ref: InputStickerSetRef, archived: Boolean = false): Boolean {
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_INSTALL_STICKER_SET)
        when {
            ref.id != null && ref.id != 0L -> {
                writer.writeInt(TlIds.INPUT_STICKER_SET_ID)
                    .writeLong(ref.id)
                    .writeLong(ref.accessHash)
            }
            !ref.shortName.isNullOrBlank() -> {
                writer.writeInt(TlIds.INPUT_STICKER_SET_SHORT_NAME)
                    .writeString(ref.shortName)
            }
            else -> return false
        }
        writer.writeBool(archived)
        val response = client.invokeRaw(writer.toByteArray())
        val ctor = TlReader(response).readInt()
        return ctor == TlIds.MESSAGES_STICKER_SET_INSTALL_RESULT_SUCCESS ||
            ctor == TlIds.MESSAGES_STICKER_SET_INSTALL_RESULT_ARCHIVE
    }

    suspend fun uninstallStickerSet(ref: InputStickerSetRef): Boolean {
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_UNINSTALL_STICKER_SET)
        when {
            ref.id != null && ref.id != 0L -> {
                writer.writeInt(TlIds.INPUT_STICKER_SET_ID)
                    .writeLong(ref.id)
                    .writeLong(ref.accessHash)
            }
            !ref.shortName.isNullOrBlank() -> {
                writer.writeInt(TlIds.INPUT_STICKER_SET_SHORT_NAME)
                    .writeString(ref.shortName)
            }
            else -> return false
        }
        val response = client.invokeRaw(writer.toByteArray())
        return TlReader(response).readBool()
    }

    suspend fun getFeaturedStickers(): List<CoveredStickerSet> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_FEATURED_STICKERS)
            .writeLong(0L)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseFeaturedStickers(response)
    }

    suspend fun searchStickerSets(queryText: String): List<CoveredStickerSet> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_SEARCH_STICKER_SETS)
            .writeInt(0)
            .writeString(queryText.trim())
            .writeLong(0L)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseFoundStickerSets(response)
    }

    suspend fun getRecentStickers(): List<StickerItem> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_RECENT_STICKERS)
            .writeInt(0) // attached=false
            .writeLong(0L)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseRecentStickers(response)
    }

    suspend fun getFavedStickers(): List<StickerItem> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_FAVED_STICKERS)
            .writeLong(0L)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseFavedStickers(response)
    }

    suspend fun faveSticker(docRef: TelegramDocumentRef, unfave: Boolean = false): Boolean {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_FAVE_STICKER)
            .writeInt(TlIds.INPUT_DOCUMENT)
            .writeLong(docRef.id)
            .writeLong(docRef.accessHash)
            .writeBytes(docRef.fileReference)
            .writeBool(unfave)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun getSavedGifs(): List<SavedGifItem> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_SAVED_GIFS)
            .writeLong(0L)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseSavedGifs(response)
    }

    suspend fun saveGif(docRef: TelegramDocumentRef, unsave: Boolean = false): Boolean {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_SAVE_GIF)
            .writeInt(TlIds.INPUT_DOCUMENT)
            .writeLong(docRef.id)
            .writeLong(docRef.accessHash)
            .writeBytes(docRef.fileReference)
            .writeBool(unsave)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TlReader(response).readBool()
    }

    suspend fun getInlineBotResults(
        botUserId: Long,
        botAccessHash: Long,
        peer: TelegramPeerRef,
        queryText: String,
        offset: String = "",
    ): Pair<List<InlineGifResultItem>, String?> {
        val query = TlWriter()
            .writeInt(TlIds.MESSAGES_GET_INLINE_BOT_RESULTS)
            .writeInt(0) // flags
            .writeInputUser(botUserId, botAccessHash)
            .writeInputPeer(peer)
            .writeString(queryText)
            .writeString(offset)
            .toByteArray()
        val response = client.invokeRaw(query)
        return TelegramTlParsers.parseInlineGifResults(response)
    }

    suspend fun sendInlineBotResult(
        peer: TelegramPeerRef,
        queryId: Long,
        resultId: String,
        replyToMsgId: Int? = null,
    ): SentMessageResult {
        var flags = 1 shl 7 // clear_draft
        if (replyToMsgId != null) flags = flags or (1 shl 0)
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_INLINE_BOT_RESULT)
            .writeInt(flags)
            .writeInputPeer(peer)
        if (replyToMsgId != null) {
            writer.writeInt(TlIds.INPUT_REPLY_TO_MESSAGE)
                .writeInt(0)
                .writeInt(replyToMsgId)
        }
        writer.writeLong(newRandomId())
            .writeLong(queryId)
            .writeString(resultId)
        val response = client.invokeRaw(writer.toByteArray())
        val msgId = TelegramTlParsers.parseSentMessageId(response)
        val events = TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
        return SentMessageResult(messageId = msgId, events = events)
    }

    suspend fun sendGif(
        peer: TelegramPeerRef,
        docRef: TelegramDocumentRef,
        replyToMsgId: Int? = null,
    ): SentMessageResult {
        var flags = 1 shl 7 // clear_draft
        if (replyToMsgId != null) flags = flags or (1 shl 0)
        val writer = TlWriter()
            .writeInt(TlIds.MESSAGES_SEND_MEDIA)
            .writeInt(flags)
            .writeInputPeer(peer)
        if (replyToMsgId != null) {
            writer.writeInt(TlIds.INPUT_REPLY_TO_MESSAGE)
                .writeInt(0)
                .writeInt(replyToMsgId)
        }
        writer.writeInt(TlIds.INPUT_MEDIA_DOCUMENT)
            .writeInt(0)
            .writeInt(TlIds.INPUT_DOCUMENT)
            .writeLong(docRef.id)
            .writeLong(docRef.accessHash)
            .writeBytes(docRef.fileReference)
            .writeString("")
            .writeLong(newRandomId())
        val response = client.invokeRaw(writer.toByteArray())
        val msgId = TelegramTlParsers.parseSentMessageId(response)
        val events = TelegramTlParsers.parseUpdates(response, selfUserIdProvider())
        return SentMessageResult(messageId = msgId, events = events)
    }

    companion object {
        const val MAX_STANDARD_FILE_BYTES = 2_000_000_000L
        const val MAX_PREMIUM_FILE_BYTES = 4_000_000_000L

        fun newRandomId(): Long = ByteBuffer.wrap(MtProtoCrypto.randomBytes(8)).long
    }
}
