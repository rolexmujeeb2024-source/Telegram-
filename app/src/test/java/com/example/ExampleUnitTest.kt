package com.example

import com.example.services.telegram.DialogItem
import com.example.services.telegram.MtProtoCrypto
import com.example.services.telegram.PeerKind
import com.example.services.telegram.RealtimeTelegramEvent
import com.example.services.telegram.TelegramApiException
import com.example.services.telegram.TelegramErrorCode
import com.example.services.telegram.TelegramPeerRef
import com.example.services.telegram.TelegramTlParsers
import com.example.services.telegram.TlIds
import com.example.services.telegram.TlReader
import com.example.services.telegram.TlWriter
import com.example.services.telegram.hexToBytes
import com.example.ui.messenger.MessengerUiState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class ExampleUnitTest {

    @Test
    fun telegramProductionRsaKeyFingerprintMatchesSpec() {
        val key = MtProtoCrypto.knownRsaKeys.first()
        val actualHex = key.fingerprint.toULong().toString(16).padStart(16, '0')
        assertEquals("c3b42b026ce86b21", actualHex)
    }

    @Test
    fun factorizePqReturnsOrderedPrimeFactors() {
        // Real-world style 64-bit semiprime (p = 1229739323, q = 179424673)
        val p = BigInteger.valueOf(179424673L)
        val q = BigInteger.valueOf(1229739323L)
        val pq = p.multiply(q).toByteArray()
        val (fp, fq) = MtProtoCrypto.factorizePq(pq)
        val pRes = BigInteger(1, fp)
        val qRes = BigInteger(1, fq)
        assertTrue(pRes < qRes)
        assertEquals(p, pRes)
        assertEquals(q, qRes)
    }

    @Test
    fun aesIgeEncryptAndDecryptRoundTrip() {
        val key = MtProtoCrypto.randomBytes(32)
        val iv = MtProtoCrypto.randomBytes(32)
        val plain = MtProtoCrypto.randomBytes(64)
        val enc = MtProtoCrypto.aesIgeEncrypt(plain, key, iv)
        val dec = MtProtoCrypto.aesIgeDecrypt(enc, key, iv)
        assertArrayEquals(plain, dec)
    }

    @Test
    fun tlCodecRoundTripsPrimitivesAndStrings() {
        val longString = "AFgram — یک کلاینت غیررسمی تلگرام — پښتو".repeat(12)
        val bytes = TlWriter()
            .writeInt(0x12345678)
            .writeLong(9876543210123L)
            .writeString("short")
            .writeString(longString)
            .toByteArray()

        val reader = TlReader(bytes)
        assertEquals(0x12345678, reader.readInt())
        assertEquals(9876543210123L, reader.readLong())
        assertEquals("short", reader.readString())
        assertEquals(longString, reader.readString())
        assertEquals(0, reader.remaining)
    }

    @Test
    fun rpcErrorMappingHandlesAuthErrorsAndFloodWait() {
        val flood = TelegramApiException.fromRpcError(420, "FLOOD_WAIT_125")
        assertEquals(TelegramErrorCode.FLOOD_WAIT, flood.code)
        assertEquals(125, flood.waitSeconds)

        val migrate = TelegramApiException.fromRpcError(303, "PHONE_MIGRATE_4")
        assertEquals(TelegramErrorCode.PHONE_MIGRATE, migrate.code)
        assertEquals(4, migrate.targetDc)

        assertEquals(
            TelegramErrorCode.PHONE_NUMBER_INVALID,
            TelegramApiException.fromRpcError(400, "PHONE_NUMBER_INVALID").code,
        )
        assertEquals(
            TelegramErrorCode.PHONE_CODE_INVALID,
            TelegramApiException.fromRpcError(400, "PHONE_CODE_INVALID").code,
        )
        assertEquals(
            TelegramErrorCode.PASSWORD_HASH_INVALID,
            TelegramApiException.fromRpcError(400, "PASSWORD_HASH_INVALID").code,
        )
        assertEquals(
            TelegramErrorCode.SESSION_PASSWORD_NEEDED,
            TelegramApiException.fromRpcError(401, "SESSION_PASSWORD_NEEDED").code,
        )
    }

    @Test
    fun rsaEncryptPadProduces256ByteCiphertext() {
        val key = MtProtoCrypto.knownRsaKeys.first()
        val sampleInner = hexToBytes("0102030405060708090a0b0c0d0e0f10")
        val encrypted = MtProtoCrypto.rsaEncryptPad(sampleInner, key)
        assertEquals(256, encrypted.size)
    }

    @Test
    fun parseUpdateShortSentMessageAndShortMessage() {
        val sentPayload = TlWriter()
            .writeInt(TlIds.UPDATE_SHORT_SENT_MESSAGE)
            .writeInt(1 shl 1) // out
            .writeInt(42099) // id
            .writeInt(100) // pts
            .writeInt(1) // pts_count
            .writeInt(1700000000) // date
            .toByteArray()
        assertEquals(42099, TelegramTlParsers.parseSentMessageId(sentPayload))

        val incomingPayload = TlWriter()
            .writeInt(TlIds.UPDATE_SHORT_MESSAGE)
            .writeInt(0) // incoming
            .writeInt(555) // msgId
            .writeLong(777123L) // userId
            .writeString("Salam AFgram!")
            .writeInt(1700000100) // date
            .writeInt(101) // pts
            .writeInt(1) // pts_count
            .toByteArray()
        val events = TelegramTlParsers.parseUpdates(incomingPayload, selfUserId = 999L)
        assertEquals(1, events.size)
        val newMsg = events.first() as RealtimeTelegramEvent.NewMessage
        assertEquals(555, newMsg.message.id)
        assertEquals("USER:777123", newMsg.message.peerKey)
        assertEquals("Salam AFgram!", newMsg.message.text)
    }

    @Test
    fun parseDialogFiltersExtractsCustomFolders() {
        val payload = TlWriter()
            .writeInt(TlIds.MESSAGES_DIALOG_FILTERS)
            .writeInt(0) // flags
            .writeInt(TlIds.VECTOR)
            .writeInt(1)
            .writeInt(TlIds.DIALOG_FILTER)
            .writeInt((1 shl 0) or (1 shl 2)) // contacts + groups
            .writeInt(10) // folder id
            .writeString("Work")
            .writeInt(TlIds.VECTOR).writeInt(0) // pinned
            .writeInt(TlIds.VECTOR).writeInt(0) // include
            .writeInt(TlIds.VECTOR).writeInt(0) // exclude
            .toByteArray()

        val folders = TelegramTlParsers.parseDialogFilters(payload)
        assertEquals(1, folders.size)
        assertEquals(10, folders.first().id)
        assertEquals("Work", folders.first().title)
        assertTrue(folders.first().includeContacts)
        assertTrue(folders.first().includeGroups)
    }

    @Test
    fun folderFilteringSeparatesPersonalGroupsAndChannels() {
        val personal = DialogItem(
            peer = TelegramPeerRef(PeerKind.USER, 1L),
            title = "Ahmad",
            initials = "AH",
            avatarColorIndex = 0,
            lastMessageDate = 100,
        )
        val group = DialogItem(
            peer = TelegramPeerRef(PeerKind.CHAT, 2L),
            title = "Kabul Devs",
            initials = "KD",
            avatarColorIndex = 1,
            lastMessageDate = 200,
            isGroup = true,
            pinned = true,
        )
        val channel = DialogItem(
            peer = TelegramPeerRef(PeerKind.CHANNEL, 3L),
            title = "News Channel",
            initials = "NC",
            avatarColorIndex = 2,
            lastMessageDate = 300,
            isChannel = true,
        )

        val base = MessengerUiState(dialogs = listOf(personal, group, channel))
        // Pinned group should appear first in All
        assertEquals("CHAT:2", base.filteredDialogs().first().peer.key)
        assertEquals(1, base.copy(selectedFolderId = MessengerUiState.FOLDER_ID_PERSONAL).filteredDialogs().size)
        assertEquals(1, base.copy(selectedFolderId = MessengerUiState.FOLDER_ID_GROUPS).filteredDialogs().size)
        assertEquals(1, base.copy(selectedFolderId = MessengerUiState.FOLDER_ID_CHANNELS).filteredDialogs().size)
        assertEquals(1, base.copy(searchQuery = "kabul").filteredDialogs().size)
    }

    @Test
    fun strippedThumbDecoderInflatesValidJpegHeaderAndFooter() {
        val stripped = byteArrayOf(0x01, 24, 32, 0x10, 0x20, 0x30)
        val jpeg = com.example.services.telegram.StrippedThumbDecoder.inflate(stripped)
        assertTrue(jpeg != null && jpeg.size == 623 + 3 + 2)
        // SOI 0xFF 0xD8 and EOI 0xFF 0xD9
        assertEquals(0xFF.toByte(), jpeg!![0])
        assertEquals(0xD8.toByte(), jpeg[1])
        assertEquals(24.toByte(), jpeg[164])
        assertEquals(32.toByte(), jpeg[166])
        assertEquals(0xFF.toByte(), jpeg[jpeg.size - 2])
        assertEquals(0xD9.toByte(), jpeg[jpeg.size - 1])
        // Reject invalid marker version
        assertEquals(null, com.example.services.telegram.StrippedThumbDecoder.inflate(byteArrayOf(0x02, 10, 10, 1)))
    }

    @Test
    fun mediaErrorMappingRecognizesFileAndUploadErrors() {
        assertEquals(
            TelegramErrorCode.FILE_TOO_BIG,
            TelegramApiException.fromRpcError(400, "FILE_TOO_BIG").code,
        )
        assertEquals(
            TelegramErrorCode.MEDIA_EMPTY,
            TelegramApiException.fromRpcError(400, "MEDIA_EMPTY").code,
        )
        assertEquals(
            TelegramErrorCode.FILE_PARTS_INVALID,
            TelegramApiException.fromRpcError(400, "FILE_PARTS_INVALID").code,
        )
        val fileMigrate = TelegramApiException.fromRpcError(303, "FILE_MIGRATE_2")
        assertEquals(TelegramErrorCode.FILE_MIGRATE, fileMigrate.code)
        assertEquals(2, fileMigrate.targetDc)
    }

    @Test
    fun parseMessageWithDocumentAndPhotoExtractsRefsAndMetadata() {
        // Build messages.messages with 1 message carrying messageMediaDocument (PDF file)
        val mediaDocPayload = TlWriter()
            .writeInt(TlIds.MESSAGES_MESSAGES)
            .writeInt(TlIds.VECTOR)
            .writeInt(1)
            // message#94345242
            .writeInt(TlIds.MESSAGE_L181)
            .writeInt(1 shl 9) // flags: media present
            .writeInt(0) // flags2
            .writeInt(1001) // id
            .writeInt(TlIds.PEER_USER).writeLong(55L) // peer_id
            .writeInt(1700000500) // date
            .writeString("Here is the report")
            // media: messageMediaDocument#4cf4d72d
            .writeInt(0x4cf4d72d)
            .writeInt(1 shl 0) // document present
            .writeInt(0x8fd4c4d8.toInt()) // document#8fd4c4d8
            .writeInt(0) // doc flags
            .writeLong(99887766L) // id
            .writeLong(11223344L) // access_hash
            .writeBytes(byteArrayOf(1, 2, 3, 4)) // file_reference
            .writeInt(1700000400) // date
            .writeString("application/pdf")
            .writeLong(250_000L) // size
            .writeInt(4) // dc_id
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.DOCUMENT_ATTRIBUTE_FILENAME).writeString("AFgram_Spec.pdf")
            // chats & users vectors
            .writeInt(TlIds.VECTOR).writeInt(0)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .toByteArray()

        val page = TelegramTlParsers.parseMessagesPage(mediaDocPayload, "USER:55", readOutboxMaxId = 0, pageLimit = 40)
        assertEquals(1, page.messages.size)
        val msg = page.messages.first()
        assertEquals(com.example.services.telegram.MediaKind.FILE, msg.media?.kind)
        assertEquals("AFgram_Spec.pdf", msg.media?.title)
        assertEquals(250_000L, msg.media?.fileSizeBytes)
        assertEquals(99887766L, msg.media?.documentRef?.id)
        assertEquals(4, msg.media?.documentRef?.dcId)
    }

    @Test
    fun buildChatDisplayEntriesGroupsAlbumsChronologicallyAndKeepsSingles() {
        fun sampleMsg(id: Int, kind: com.example.services.telegram.MediaKind, groupedId: Long? = null) =
            com.example.services.telegram.ChatMessage(
                id = id,
                peerKey = "USER:55",
                date = 1700000000 + id,
                text = if (id == 101) "Album caption" else "",
                isOutgoing = true,
                groupedId = groupedId,
                media = com.example.services.telegram.MediaPlaceholder(kind = kind),
            )

        // Messages stored newest-first (descending)
        val desc = listOf(
            sampleMsg(105, com.example.services.telegram.MediaKind.VIDEO, groupedId = null),
            sampleMsg(103, com.example.services.telegram.MediaKind.VIDEO, groupedId = 9001L),
            sampleMsg(102, com.example.services.telegram.MediaKind.PHOTO, groupedId = 9001L),
            sampleMsg(101, com.example.services.telegram.MediaKind.PHOTO, groupedId = 9001L),
            sampleMsg(99, com.example.services.telegram.MediaKind.FILE, groupedId = 9002L),
        )

        val entries = com.example.ui.messenger.buildChatDisplayEntries(desc)
        assertEquals(3, entries.size)
        assertTrue(entries[0] is com.example.ui.messenger.ChatDisplayEntry.Single)
        assertEquals(105, entries[0].anchorMessage.id)

        val album = entries[1] as com.example.ui.messenger.ChatDisplayEntry.Album
        assertEquals(9001L, album.groupedId)
        assertEquals(listOf(101, 102, 103), album.messages.map { it.id })
        assertEquals(103, album.anchorMessage.id)

        assertTrue(entries[2] is com.example.ui.messenger.ChatDisplayEntry.Single)
        assertEquals(99, entries[2].anchorMessage.id)
    }

    @Test
    fun partitionAlbumRowsCoversAllAlbumSizes() {
        fun dummy(id: Int) = com.example.services.telegram.ChatMessage(
            id = id,
            peerKey = "USER:1",
            date = 1000 + id,
            text = "",
            isOutgoing = true,
        )
        for (count in 2..10) {
            val items = (1..count).map(::dummy)
            val rows = com.example.ui.messenger.partitionAlbumRows(items)
            assertTrue("Expected rows for $count", rows.isNotEmpty())
            assertTrue("No empty rows for $count", rows.none { it.isEmpty() })
            assertEquals(items.map { it.id }, rows.flatten().map { it.id })
        }
    }

    @Test
    fun parseMessageRecognizesVideoGifAndVideoNote() {
        fun buildDocMsg(
            msgId: Int,
            mime: String,
            attrs: List<TlWriter.() -> Unit>,
        ): ByteArray = TlWriter()
            .writeInt(TlIds.MESSAGES_MESSAGES)
            .writeInt(TlIds.VECTOR)
            .writeInt(1)
            .writeInt(TlIds.MESSAGE_L181)
            .writeInt(1 shl 9) // media
            .writeInt(0) // flags2
            .writeInt(msgId)
            .writeInt(TlIds.PEER_USER).writeLong(55L)
            .writeInt(1700000500)
            .writeString("")
            .writeInt(0x4cf4d72d) // messageMediaDocument
            .writeInt(1 shl 0)
            .writeInt(0x8fd4c4d8.toInt()) // document
            .writeInt(0) // doc flags
            .writeLong(msgId.toLong() * 100L)
            .writeLong(555L)
            .writeBytes(byteArrayOf(1, 2))
            .writeInt(1700000400)
            .writeString(mime)
            .writeLong(123_456L)
            .writeInt(2)
            .writeInt(TlIds.VECTOR)
            .writeInt(attrs.size)
            .apply { attrs.forEach { it() } }
            .writeInt(TlIds.VECTOR).writeInt(0)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .toByteArray()

        // 1) Normal Video
        val videoBytes = buildDocMsg(
            msgId = 201,
            mime = "video/mp4",
            attrs = listOf {
                writeInt(TlIds.DOCUMENT_ATTRIBUTE_VIDEO)
                writeInt(1 shl 1) // supports_streaming
                writeDouble(24.0)
                writeInt(1280)
                writeInt(720)
            },
        )
        val videoMsg = TelegramTlParsers.parseMessagesPage(videoBytes, "USER:55", 0, 20).messages.first()
        assertEquals(com.example.services.telegram.MediaKind.VIDEO, videoMsg.media?.kind)
        assertEquals(24, videoMsg.media?.durationSeconds)
        assertEquals(1280, videoMsg.media?.width)
        assertEquals(720, videoMsg.media?.height)

        // 2) Looping GIF (video + animated)
        val gifBytes = buildDocMsg(
            msgId = 202,
            mime = "video/mp4",
            attrs = listOf(
                {
                    writeInt(TlIds.DOCUMENT_ATTRIBUTE_VIDEO)
                    writeInt(1 shl 1)
                    writeDouble(4.0)
                    writeInt(480)
                    writeInt(360)
                },
                {
                    writeInt(TlIds.DOCUMENT_ATTRIBUTE_ANIMATED)
                },
            ),
        )
        val gifMsg = TelegramTlParsers.parseMessagesPage(gifBytes, "USER:55", 0, 20).messages.first()
        assertEquals(com.example.services.telegram.MediaKind.GIF, gifMsg.media?.kind)

        // 3) Round Video Note (round_message flag 1 shl 0)
        val noteBytes = buildDocMsg(
            msgId = 203,
            mime = "video/mp4",
            attrs = listOf {
                writeInt(TlIds.DOCUMENT_ATTRIBUTE_VIDEO)
                writeInt(1 shl 0) // round_message
                writeDouble(12.0)
                writeInt(384)
                writeInt(384)
            },
        )
        val noteMsg = TelegramTlParsers.parseMessagesPage(noteBytes, "USER:55", 0, 20).messages.first()
        assertEquals(com.example.services.telegram.MediaKind.VIDEO_NOTE, noteMsg.media?.kind)
        assertEquals(12, noteMsg.media?.durationSeconds)
    }

    @Test
    fun waveformPackAndUnpackPreservesAmplitudesAndResampling() {
        val rawSamples = listOf(0.1f, 0.45f, 0.9f, 0.25f, 0.75f, 1.0f, 0.15f, 0.6f)
        val resampled = com.example.services.telegram.VoiceRecorderManager.resampleWaveform(rawSamples, targetBars = 36)
        assertEquals(36, resampled.size)
        assertTrue(resampled.all { it in 0.08f..1.0f })

        val packed = TelegramTlParsers.packTelegramWaveform(resampled)
        // 36 samples * 5 bits = 180 bits = 23 bytes
        assertEquals(23, packed.size)
        val unpacked = TelegramTlParsers.unpackTelegramWaveform(packed, targetBars = 36)
        assertEquals(36, unpacked.size)
        for (i in resampled.indices) {
            assertTrue(
                "Sample $i mismatch: expected ${resampled[i]} got ${unpacked[i]}",
                kotlin.math.abs(resampled[i] - unpacked[i]) <= 0.08f,
            )
        }
    }

    @Test
    fun parseStickerSetsAndLayer181StickerPackParsesThumbsKeywordsAndDocuments() {
        fun TlWriter.writeStickerSetHeader(
            id: Long,
            title: String,
            shortName: String,
            includeThumbFlag4: Boolean,
            includeThumbDocFlag8: Boolean,
            isAnimatedFlag5: Boolean,
            count: Int,
        ) {
            var flags = 0
            if (includeThumbFlag4) flags = flags or (1 shl 4)
            if (isAnimatedFlag5) flags = flags or (1 shl 5)
            if (includeThumbDocFlag8) flags = flags or (1 shl 8)
            writeInt(TlIds.STICKER_SET)
            writeInt(flags)
            writeLong(id)
            writeLong(777888L) // access_hash
            writeString(title)
            writeString(shortName)
            if (includeThumbFlag4) {
                writeInt(TlIds.VECTOR).writeInt(1)
                writeInt(0x75c78e60) // photoSize
                writeString("s")
                writeInt(100)
                writeInt(100)
                writeInt(512)
                writeInt(2) // thumb_dc_id
                writeInt(1) // thumb_version
            }
            if (includeThumbDocFlag8) {
                writeLong(99001122L) // thumb_document_id
            }
            writeInt(count)
            writeInt(123456) // hash
        }

        val allStickersPayload = TlWriter()
            .writeInt(TlIds.MESSAGES_ALL_STICKERS)
            .writeLong(999L) // hash
            .writeInt(TlIds.VECTOR).writeInt(1)
            .apply {
                writeStickerSetHeader(
                    id = 5001L,
                    title = "Kabul Cats",
                    shortName = "kabul_cats",
                    includeThumbFlag4 = true,
                    includeThumbDocFlag8 = true,
                    isAnimatedFlag5 = true,
                    count = 2,
                )
            }
            .toByteArray()

        val sets = TelegramTlParsers.parseStickerSets(allStickersPayload)
        assertEquals(1, sets.size)
        assertEquals(5001L, sets.first().id)
        assertEquals("Kabul Cats", sets.first().title)
        assertTrue(sets.first().isAnimated)
        assertEquals(2, sets.first().count)

        val packPayload = TlWriter()
            .writeInt(TlIds.MESSAGES_STICKER_SET)
            .apply {
                writeStickerSetHeader(
                    id = 5001L,
                    title = "Kabul Cats",
                    shortName = "kabul_cats",
                    includeThumbFlag4 = true,
                    includeThumbDocFlag8 = false,
                    isAnimatedFlag5 = true,
                    count = 2,
                )
            }
            // packs:Vector<StickerPack>
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(0x12b299d4) // stickerPack
            .writeString("😺")
            .writeInt(TlIds.VECTOR).writeInt(2)
            .writeLong(101L)
            .writeLong(102L)
            // keywords:Vector<StickerKeyword>
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(0xfcfeb29c.toInt()) // stickerKeyword
            .writeLong(101L)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeString("cat")
            // documents:Vector<Document>
            .writeInt(TlIds.VECTOR).writeInt(2)
            // Doc 1: animated TGS
            .writeInt(0x8fd4c4d8.toInt())
            .writeInt(0)
            .writeLong(101L)
            .writeLong(1111L)
            .writeBytes(byteArrayOf(1))
            .writeInt(1700000000)
            .writeString("application/x-tgsticker")
            .writeLong(4096L)
            .writeInt(2)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(0x6319d612) // documentAttributeSticker
            .writeInt(0)
            .writeString("😺")
            .writeInt(0x9de7a269.toInt()).writeLong(5001L).writeLong(777888L)
            // Doc 2: static WebP
            .writeInt(0x8fd4c4d8.toInt())
            .writeInt(0)
            .writeLong(102L)
            .writeLong(2222L)
            .writeBytes(byteArrayOf(2))
            .writeInt(1700000001)
            .writeString("image/webp")
            .writeLong(8192L)
            .writeInt(2)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(0x6319d612) // documentAttributeSticker
            .writeInt(0)
            .writeString("😻")
            .writeInt(0x9de7a269.toInt()).writeLong(5001L).writeLong(777888L)
            .toByteArray()

        val pack = TelegramTlParsers.parseStickerPack(packPayload)
        assertTrue(pack != null)
        assertEquals(2, pack!!.stickers.size)
        assertEquals(101L, pack.stickers[0].documentRef.id)
        assertTrue(pack.stickers[0].isAnimatedTgs)
        assertEquals("😺", pack.stickers[0].emoji)
        assertEquals(102L, pack.stickers[1].documentRef.id)
        assertTrue(!pack.stickers[1].isAnimatedTgs)
        assertEquals("😻", pack.stickers[1].emoji)
    }

    @Test
    fun parseMessagesWebPageAndRichMediaCardsExtractMetadata() {
        val webPagePayload = TlWriter()
            .writeInt(TlIds.MESSAGES_WEB_PAGE)
            .writeInt(0xe89c45b2.toInt()) // webPage
            .writeInt((1 shl 1) or (1 shl 2) or (1 shl 3)) // site_name + title + description
            .writeLong(888111L)
            .writeString("https://telegram.org/blog")
            .writeString("telegram.org/blog")
            .writeInt(42)
            .writeString("Telegram")
            .writeString("Telegram Blog")
            .writeString("Official updates and features")
            .toByteArray()

        val preview = TelegramTlParsers.parseMessagesWebPage(webPagePayload)
        assertTrue(preview != null)
        assertEquals("Telegram", preview!!.siteName)
        assertEquals("Telegram Blog", preview.title)
        assertEquals("Official updates and features", preview.description)

        val packedWave = TelegramTlParsers.packTelegramWaveform(List(16) { 0.5f })
        val richMessagesPayload = TlWriter()
            .writeInt(TlIds.MESSAGES_MESSAGES)
            .writeInt(TlIds.VECTOR)
            .writeInt(4)
            // 1) Voice note
            .writeInt(TlIds.MESSAGE_L181)
            .writeInt(1 shl 9).writeInt(0).writeInt(301)
            .writeInt(TlIds.PEER_USER).writeLong(55L)
            .writeInt(1700000100).writeString("")
            .writeInt(0x4cf4d72d).writeInt(1 shl 0)
            .writeInt(0x8fd4c4d8.toInt()).writeInt(0)
            .writeLong(7001L).writeLong(11L).writeBytes(byteArrayOf(1))
            .writeInt(1700000100).writeString("audio/ogg").writeLong(9000L).writeInt(2)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.DOCUMENT_ATTRIBUTE_AUDIO)
            .writeInt((1 shl 10) or (1 shl 2)) // voice + waveform
            .writeInt(7) // duration
            .writeBytes(packedWave)
            // 2) Music/audio file
            .writeInt(TlIds.MESSAGE_L181)
            .writeInt(1 shl 9).writeInt(0).writeInt(302)
            .writeInt(TlIds.PEER_USER).writeLong(55L)
            .writeInt(1700000101).writeString("")
            .writeInt(0x4cf4d72d).writeInt(1 shl 0)
            .writeInt(0x8fd4c4d8.toInt()).writeInt(0)
            .writeLong(7002L).writeLong(12L).writeBytes(byteArrayOf(2))
            .writeInt(1700000101).writeString("audio/mpeg").writeLong(3_200_000L).writeInt(2)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.DOCUMENT_ATTRIBUTE_AUDIO)
            .writeInt((1 shl 0) or (1 shl 1)) // title + performer
            .writeInt(185)
            .writeString("Rubab Improvisation")
            .writeString("Kabul Ensemble")
            // 3) Geo location
            .writeInt(TlIds.MESSAGE_L181)
            .writeInt(1 shl 9).writeInt(0).writeInt(303)
            .writeInt(TlIds.PEER_USER).writeLong(55L)
            .writeInt(1700000102).writeString("")
            .writeInt(0x56e0d474) // messageMediaGeo
            .writeInt(0xb2a2f663.toInt()) // geoPoint
            .writeInt(0)
            .writeDouble(69.2075) // long
            .writeDouble(34.5553) // lat
            .writeLong(1L)
            // 4) Contact card
            .writeInt(TlIds.MESSAGE_L181)
            .writeInt(1 shl 9).writeInt(0).writeInt(304)
            .writeInt(TlIds.PEER_USER).writeLong(55L)
            .writeInt(1700000103).writeString("")
            .writeInt(0x70322949) // messageMediaContact
            .writeString("+93700123456")
            .writeString("Farid")
            .writeString("Karimi")
            .writeString("")
            .writeLong(8888L)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .toByteArray()

        val msgs = TelegramTlParsers.parseMessagesPage(richMessagesPayload, "USER:55", 0, 20).messages
        assertEquals(4, msgs.size)
        val byId = msgs.associateBy { it.id }

        val voiceMsg = byId[301]!!
        assertEquals(com.example.services.telegram.MediaKind.VOICE, voiceMsg.media?.kind)
        assertEquals(7, voiceMsg.media?.durationSeconds)
        assertTrue(voiceMsg.media?.waveformBars?.isNotEmpty() == true)

        val audioMsg = byId[302]!!
        assertEquals(com.example.services.telegram.MediaKind.AUDIO, audioMsg.media?.kind)
        assertEquals("Kabul Ensemble - Rubab Improvisation", audioMsg.media?.title)
        assertEquals(185, audioMsg.media?.durationSeconds)

        val locMsg = byId[303]!!
        assertEquals(com.example.services.telegram.MediaKind.LOCATION, locMsg.media?.kind)
        assertEquals(34.5553, locMsg.media?.location?.latitude ?: 0.0, 0.0001)
        assertEquals(69.2075, locMsg.media?.location?.longitude ?: 0.0, 0.0001)

        val contactMsg = byId[304]!!
        assertEquals(com.example.services.telegram.MediaKind.CONTACT, contactMsg.media?.kind)
        assertEquals("Farid Karimi", contactMsg.media?.contact?.fullName)
        assertEquals("+93700123456", contactMsg.media?.contact?.phoneNumber)
    }

    @Test
    fun findNextVoiceMessageSelectsNextChronologicalVoiceOnly() {
        fun voice(id: Int) = com.example.services.telegram.ChatMessage(
            id = id,
            peerKey = "USER:55",
            date = 1700000000 + id,
            text = "",
            isOutgoing = false,
            media = com.example.services.telegram.MediaPlaceholder(
                kind = com.example.services.telegram.MediaKind.VOICE,
                documentRef = com.example.services.telegram.TelegramDocumentRef(id.toLong(), 1L, byteArrayOf(), 2),
            ),
        )
        fun textMsg(id: Int) = com.example.services.telegram.ChatMessage(
            id = id,
            peerKey = "USER:55",
            date = 1700000000 + id,
            text = "hi",
            isOutgoing = false,
        )

        // Stored newest-first (descending)
        val desc = listOf(voice(50), textMsg(40), voice(30), voice(10))
        assertEquals(30, com.example.ui.messenger.findNextVoiceMessage(desc, 10)?.id)
        assertEquals(50, com.example.ui.messenger.findNextVoiceMessage(desc, 30)?.id)
        assertEquals(null, com.example.ui.messenger.findNextVoiceMessage(desc, 50))
    }

    @Test
    fun channelAndAdminRpcErrorsMapToSpecificCodes() {
        assertEquals(
            TelegramErrorCode.CHAT_ADMIN_REQUIRED,
            TelegramApiException.fromRpcError(400, "CHAT_ADMIN_REQUIRED").code,
        )
        assertEquals(
            TelegramErrorCode.USERNAME_OCCUPIED,
            TelegramApiException.fromRpcError(400, "USERNAME_OCCUPIED").code,
        )
        assertEquals(
            TelegramErrorCode.INVITE_HASH_EXPIRED,
            TelegramApiException.fromRpcError(400, "INVITE_HASH_EXPIRED").code,
        )
        assertEquals(
            TelegramErrorCode.USER_ALREADY_PARTICIPANT,
            TelegramApiException.fromRpcError(400, "USER_ALREADY_PARTICIPANT").code,
        )
        assertEquals(
            TelegramErrorCode.CHAT_WRITE_FORBIDDEN,
            TelegramApiException.fromRpcError(403, "CHAT_WRITE_FORBIDDEN").code,
        )
    }

    @Test
    fun adminAndBannedRightsRoundTripFlagsAccurately() {
        val admin = com.example.services.telegram.ChatAdminRights(
            changeInfo = true,
            postMessages = true,
            editMessages = false,
            deleteMessages = true,
            banUsers = true,
            inviteUsers = false,
            pinMessages = true,
            addAdmins = true,
            manageCall = true,
        )
        val roundTrippedAdmin = com.example.services.telegram.ChatAdminRights.fromFlags(admin.toFlags())
        assertEquals(admin, roundTrippedAdmin)

        val banned = com.example.services.telegram.ChatBannedRights(
            viewMessagesDenied = false,
            sendMessagesDenied = true,
            sendMediaDenied = true,
            sendStickersDenied = true,
            sendGifsDenied = false,
            embedLinksDenied = true,
            sendPollsDenied = true,
            changeInfoDenied = false,
            inviteUsersDenied = true,
            pinMessagesDenied = true,
            untilDate = 1800000000,
        )
        val roundTrippedBanned = com.example.services.telegram.ChatBannedRights.fromFlags(
            banned.toFlags(),
            untilDate = 1800000000,
        )
        assertEquals(banned, roundTrippedBanned)
    }

    @Test
    fun parseQuizPollMessageAndPollResultsUpdate() {
        val pollMsgPayload = TlWriter()
            .writeInt(TlIds.MESSAGES_MESSAGES)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.MESSAGE_L181)
            .writeInt((1 shl 9) or (1 shl 23)) // media + replies
            .writeInt(0) // flags2
            .writeInt(401)
            .writeInt(TlIds.PEER_CHANNEL).writeLong(9001L)
            .writeInt(1700001000)
            .writeString("")
            // messageMediaPoll
            .writeInt(TlIds.MESSAGE_MEDIA_POLL)
            // poll#58747131
            .writeInt(TlIds.POLL)
            .writeLong(5550001L)
            .writeInt(1 shl 3) // quiz = bit 3
            .writeTextWithEntities("Capital of Afghanistan?")
            .writeInt(TlIds.VECTOR).writeInt(2)
            .writeInt(TlIds.POLL_ANSWER)
            .writeTextWithEntities("Kabul")
            .writeBytes(byteArrayOf(0))
            .writeInt(TlIds.POLL_ANSWER)
            .writeTextWithEntities("Herat")
            .writeBytes(byteArrayOf(1))
            // pollResults#7adf2420
            .writeInt(TlIds.POLL_RESULTS)
            .writeInt((1 shl 1) or (1 shl 2) or (1 shl 4)) // results + total_voters + solution
            .writeInt(TlIds.VECTOR).writeInt(2)
            .writeInt(TlIds.POLL_ANSWER_VOTERS)
            .writeInt((1 shl 0) or (1 shl 1)) // chosen + correct
            .writeBytes(byteArrayOf(0))
            .writeInt(42)
            .writeInt(TlIds.POLL_ANSWER_VOTERS)
            .writeInt(0)
            .writeBytes(byteArrayOf(1))
            .writeInt(3)
            .writeInt(45) // total_voters
            .writeString("Kabul is the capital city.")
            .writeInt(TlIds.VECTOR).writeInt(0) // solution_entities
            // messageReplies#83d60fc2
            .writeInt(TlIds.MESSAGE_REPLIES)
            .writeInt(1 shl 0) // comments + channel_id
            .writeInt(12) // replies count
            .writeInt(100) // replies_pts
            .writeLong(7777L) // channel_id (discussion group)
            // chats & users
            .writeInt(TlIds.VECTOR).writeInt(0)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .toByteArray()

        val msgs = TelegramTlParsers.parseMessagesPage(pollMsgPayload, "CHANNEL:9001", 0, 20).messages
        assertEquals(1, msgs.size)
        val msg = msgs.first()
        assertEquals(12, msg.repliesCount)
        assertEquals(7777L, msg.repliesChannelId)

        val poll = msg.media?.poll!!
        assertEquals(5550001L, poll.id)
        assertEquals("Capital of Afghanistan?", poll.question)
        assertTrue(poll.isQuiz)
        assertEquals(45, poll.totalVoters)
        assertEquals("Kabul is the capital city.", poll.solution)
        assertEquals(2, poll.options.size)
        assertTrue(poll.options[0].isChosen)
        assertTrue(poll.options[0].isCorrect)
        assertEquals(42, poll.options[0].votersCount)
    }

    @Test
    fun parseChannelParticipantsAdminLogAndExportedInvite() {
        val inviteBytes = TlWriter()
            .writeInt(TlIds.CHAT_INVITE_EXPORTED)
            .writeInt(0)
            .writeString("https://t.me/+SecretHash123")
            .writeLong(100L)
            .writeInt(1700000000)
            .toByteArray()
        assertEquals("https://t.me/+SecretHash123", TelegramTlParsers.parseExportedChatInvite(inviteBytes))

        val participantsBytes = TlWriter()
            .writeInt(TlIds.CHANNELS_CHANNEL_PARTICIPANTS)
            .writeInt(2) // count
            .writeInt(TlIds.VECTOR).writeInt(2)
            // Creator
            .writeInt(TlIds.CHANNEL_PARTICIPANT_CREATOR)
            .writeInt(0)
            .writeLong(11L)
            .writeInt(TlIds.CHAT_ADMIN_RIGHTS).writeInt(ChatAdminRightsTestHelperFlags)
            // Admin
            .writeInt(TlIds.CHANNEL_PARTICIPANT_ADMIN)
            .writeInt((1 shl 0) or (1 shl 2)) // can_edit + rank
            .writeLong(22L)
            .writeLong(11L) // promoted_by
            .writeInt(1700000500)
            .writeInt(TlIds.CHAT_ADMIN_RIGHTS).writeInt(com.example.services.telegram.ChatAdminRights(deleteMessages = true, banUsers = true).toFlags())
            .writeString("Moderator")
            // chats vector
            .writeInt(TlIds.VECTOR).writeInt(0)
            // users vector
            .writeInt(TlIds.VECTOR).writeInt(2)
            .writeInt(TlIds.USER_L181).writeInt((1 shl 1) or (1 shl 3)).writeInt(0).writeLong(11L).writeString("Founder").writeString("founder")
            .writeInt(TlIds.USER_L181).writeInt((1 shl 1) or (1 shl 3)).writeInt(0).writeLong(22L).writeString("Zainab").writeString("zainab")
            .toByteArray()

        val page = TelegramTlParsers.parseChannelParticipantsPage(participantsBytes)
        assertEquals(2, page.items.size)
        assertEquals(com.example.services.telegram.ParticipantRole.CREATOR, page.items[0].role)
        assertEquals(com.example.services.telegram.ParticipantRole.ADMIN, page.items[1].role)
        assertEquals("Moderator", page.items[1].rank)
        assertTrue(page.items[1].canEditAdmin)
        assertTrue(page.items[1].adminRights?.banUsers == true)

        val adminLogBytes = TlWriter()
            .writeInt(TlIds.CHANNELS_ADMIN_LOG_RESULTS)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.CHANNEL_ADMIN_LOG_EVENT)
            .writeLong(88888L)
            .writeInt(1700002000)
            .writeLong(11L)
            .writeInt(TlIds.ADMIN_LOG_CHANGE_TITLE)
            .writeString("Old Title")
            .writeString("AFgram News")
            .writeInt(TlIds.VECTOR).writeInt(0) // chats
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.USER_L181).writeInt(1 shl 1).writeInt(0).writeLong(11L).writeString("Founder")
            .toByteArray()

        val logEvents = TelegramTlParsers.parseAdminLogResults(adminLogBytes)
        assertEquals(1, logEvents.size)
        assertEquals("Founder", logEvents[0].actorName)
        assertTrue(logEvents[0].actionDetail?.contains("AFgram News") == true)
    }

    @Test
    fun profileErrorsAndSettingsHelpersWorkAsExpected() {
        assertEquals(
            TelegramErrorCode.FIRSTNAME_INVALID,
            TelegramApiException.fromRpcError(400, "FIRSTNAME_INVALID").code,
        )
        assertEquals(
            TelegramErrorCode.ABOUT_TOO_LONG,
            TelegramApiException.fromRpcError(400, "ABOUT_TOO_LONG").code,
        )

        val suggestions = com.example.ui.settings.EmojiSuggestionsCatalog.suggestForInput("Hello :lov")
        assertTrue(suggestions.contains("❤️"))
        assertTrue(com.example.ui.settings.EmojiSuggestionsCatalog.isPureLargeEmojiMessage("🔥"))
        assertTrue(com.example.ui.settings.EmojiSuggestionsCatalog.isPureLargeEmojiMessage("❤️🎉👍"))
        assertTrue(!com.example.ui.settings.EmojiSuggestionsCatalog.isPureLargeEmojiMessage("Hello 😊"))
        assertEquals(8, com.example.ui.settings.AccentPalette.Presets.size)
        assertEquals(0xFF2AABEE, com.example.ui.settings.AccentPalette.Presets.first().primaryHex)
    }

    @Test
    fun parseUsersUserFullAndAuthorizations() {
        val fullPayload = TlWriter()
            .writeInt(TlIds.USERS_USER_FULL)
            .writeInt(0) // userFull ctor
            .writeInt(1 shl 1) // flags (bit 1 = about)
            .writeInt(0) // flags2
            .writeLong(77L)
            .writeString("Kabul developer building AFgram")
            .writeInt(0) // notify_settings placeholder
            .writeInt(0) // chats vector placeholder
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.USER_L181)
            .writeInt((1 shl 1) or (1 shl 3) or (1 shl 4))
            .writeInt(0)
            .writeLong(77L)
            .writeString("Ahmad")
            .writeString("ahmad_af")
            .writeString("93700112233")
            .toByteArray()

        val parsedFull = TelegramTlParsers.parseUsersUserFull(fullPayload)
        assertTrue(parsedFull != null)
        assertEquals("Kabul developer building AFgram", parsedFull!!.about)
        assertEquals("Ahmad", parsedFull.user.firstName)
        assertEquals("ahmad_af", parsedFull.user.username)

        val authPayload = TlWriter()
            .writeInt(TlIds.ACCOUNT_AUTHORIZATIONS)
            .writeInt(15) // authorization_ttl_days
            .writeInt(TlIds.VECTOR).writeInt(2)
            // Current session
            .writeInt(TlIds.AUTHORIZATION)
            .writeInt(1 shl 0) // current = bit 0
            .writeLong(0L) // hash
            .writeString("Pixel 8 Pro")
            .writeString("Android")
            .writeString("15")
            .writeInt(2040) // api_id
            .writeString("AFgram Android")
            .writeString("1.0")
            .writeInt(1700000000)
            .writeInt(1700005000)
            .writeString("198.51.100.1")
            .writeString("Afghanistan")
            .writeString("Kabul")
            // Other session
            .writeInt(TlIds.AUTHORIZATION)
            .writeInt(0)
            .writeLong(123456789L)
            .writeString("MacBook Pro")
            .writeString("macOS")
            .writeString("14.6")
            .writeInt(2040)
            .writeString("Telegram Desktop")
            .writeString("5.1.0")
            .writeInt(1700000100)
            .writeInt(1700004000)
            .writeString("198.51.100.2")
            .writeString("Afghanistan")
            .writeString("Herat")
            .toByteArray()

        val sessions = TelegramTlParsers.parseAccountAuthorizations(authPayload)
        assertEquals(2, sessions.size)
        assertTrue(sessions[0].isCurrent)
        assertEquals("Pixel 8 Pro", sessions[0].deviceModel)
        assertEquals(123456789L, sessions[1].hash)
        assertEquals("MacBook Pro", sessions[1].deviceModel)
        assertEquals("Herat", sessions[1].region)
    }

    @Test
    fun searchAndStickerErrorCodesAreMappedCorrectly() {
        assertEquals(
            TelegramErrorCode.SEARCH_QUERY_EMPTY,
            TelegramApiException.fromRpcError(400, "SEARCH_QUERY_EMPTY").code,
        )
        assertEquals(
            TelegramErrorCode.STICKERSET_INVALID,
            TelegramApiException.fromRpcError(400, "STICKERSET_INVALID").code,
        )
        val flood = TelegramApiException.fromRpcError(420, "FLOOD_WAIT_19")
        assertEquals(TelegramErrorCode.FLOOD_WAIT, flood.code)
        assertEquals(19, flood.waitSeconds)
    }

    @Test
    fun parseTopPeersAndContactsFound() {
        val topPeersPayload = TlWriter()
            .writeInt(TlIds.CONTACTS_TOP_PEERS)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.TOP_PEER_CATEGORY_PEERS)
            .writeInt(0x637b7ed) // topPeerCategoryCorrespondents
            .writeInt(1) // count
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.TOP_PEER)
            .writeInt(TlIds.PEER_USER).writeLong(301L)
            .writeDouble(95.5)
            .writeInt(TlIds.VECTOR).writeInt(0) // chats
            .writeInt(TlIds.VECTOR).writeInt(1) // users
            .writeInt(TlIds.USER_L181)
            .writeInt((1 shl 1) or (1 shl 3))
            .writeInt(0)
            .writeLong(301L)
            .writeString("Farhad")
            .writeString("farhad_kbl")
            .toByteArray()

        val (topHits, topUsers) = TelegramTlParsers.parseTopPeers(topPeersPayload)
        assertEquals(1, topHits.size)
        assertEquals("Farhad", topHits[0].title)
        assertEquals("@farhad_kbl", topHits[0].subtitle)
        assertEquals(301L, topUsers[301L]?.id)

        val contactsFoundPayload = TlWriter()
            .writeInt(TlIds.CONTACTS_FOUND)
            .writeInt(TlIds.VECTOR).writeInt(1) // my_results
            .writeInt(TlIds.PEER_USER).writeLong(401L)
            .writeInt(TlIds.VECTOR).writeInt(1) // results (global)
            .writeInt(TlIds.PEER_CHANNEL).writeLong(501L)
            .writeInt(TlIds.VECTOR).writeInt(1) // chats
            .writeInt(TlIds.CHANNEL_L181)
            .writeInt((1 shl 5) or (1 shl 6) or (1 shl 13) or (1 shl 17)) // broadcast + username + access_hash + participants_count
            .writeInt(0) // flags2
            .writeLong(501L)
            .writeLong(9999L)
            .writeString("Kabul Tech")
            .writeString("kabul_tech")
            .writeInt(0x37c1011c) // chatPhotoEmpty
            .writeInt(1700000000)
            .writeInt(1250)
            .writeInt(TlIds.VECTOR).writeInt(1) // users
            .writeInt(TlIds.USER_L181)
            .writeInt((1 shl 1) or (1 shl 3) or (1 shl 17)) // first_name + username + verified
            .writeInt(0)
            .writeLong(401L)
            .writeString("Mariam")
            .writeString("mariam_af")
            .toByteArray()

        val found = TelegramTlParsers.parseContactsFound(contactsFoundPayload)
        assertEquals(1, found.myResults.size)
        assertEquals("Mariam", found.myResults[0].title)
        assertTrue(found.myResults[0].isVerified)
        assertEquals(false, found.myResults[0].isGlobalResult)
        assertEquals(1, found.globalResults.size)
        assertEquals("Kabul Tech", found.globalResults[0].title)
        assertTrue(found.globalResults[0].isGlobalResult)
        assertTrue(found.globalResults[0].isChannel)
    }

    @Test
    fun parsePeerNotifySettingsFeaturedStickersSavedGifsAndInlineResults() {
        val notifyBytes = TlWriter()
            .writeInt(TlIds.PEER_NOTIFY_SETTINGS)
            .writeInt((1 shl 0) or (1 shl 1) or (1 shl 2))
            .writeBool(false) // show_previews
            .writeBool(true) // silent
            .writeInt(Int.MAX_VALUE) // mute_until
            .toByteArray()
        val notifyState = TelegramTlParsers.parsePeerNotifySettings(notifyBytes)
        assertEquals(false, notifyState.showPreviews)
        assertTrue(notifyState.silent)
        assertTrue(notifyState.isMutedNow(1700000000))

        val featuredBytes = TlWriter()
            .writeInt(TlIds.MESSAGES_FEATURED_STICKERS)
            .writeInt(0) // flags
            .writeLong(123L) // hash
            .writeInt(1) // count
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.STICKER_SET_COVERED)
            .writeInt(TlIds.STICKER_SET)
            .writeInt(0) // flags (not installed/archived/thumbs)
            .writeLong(9001L)
            .writeLong(888L)
            .writeString("Kabul Vibes")
            .writeString("kabul_vibes")
            .writeInt(24) // count
            .writeInt(42) // hash
            .writeInt(0x8fd4c4d8.toInt())
            .writeInt(0)
            .writeLong(7001L)
            .writeLong(6001L)
            .writeBytes(byteArrayOf(1, 2, 3))
            .writeInt(1700000000)
            .writeString("image/webp")
            .writeLong(14000L)
            .writeInt(2)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .writeInt(TlIds.VECTOR).writeInt(1).writeLong(9001L) // unread ids
            .toByteArray()

        val featured = TelegramTlParsers.parseFeaturedStickers(featuredBytes)
        assertEquals(1, featured.size)
        assertEquals("Kabul Vibes", featured[0].summary.title)
        assertEquals(24, featured[0].summary.count)
        assertTrue(featured[0].isUnread)
        assertEquals(1, featured[0].covers.size)
        assertEquals(7001L, featured[0].covers[0].documentRef.id)

        val savedGifsBytes = TlWriter()
            .writeInt(TlIds.MESSAGES_SAVED_GIFS)
            .writeLong(99L)
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(0x8fd4c4d8.toInt())
            .writeInt(0)
            .writeLong(8001L)
            .writeLong(5001L)
            .writeBytes(byteArrayOf(4, 5))
            .writeInt(1700000000)
            .writeString("video/mp4")
            .writeLong(48000L)
            .writeInt(2)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .toByteArray()

        val savedGifs = TelegramTlParsers.parseSavedGifs(savedGifsBytes)
        assertEquals(1, savedGifs.size)
        assertEquals(8001L, savedGifs[0].documentRef.id)
        assertEquals("video/mp4", savedGifs[0].mimeType)

        val inlineBytes = TlWriter()
            .writeInt(TlIds.MESSAGES_BOT_RESULTS)
            .writeInt(1 shl 1) // next_offset present
            .writeLong(777888L) // query_id
            .writeString("next_20")
            .writeInt(TlIds.VECTOR).writeInt(1)
            .writeInt(TlIds.BOT_INLINE_MEDIA_RESULT)
            .writeInt((1 shl 1) or (1 shl 2)) // document + title
            .writeString("gif_res_1")
            .writeString("gif")
            .writeInt(0x8fd4c4d8.toInt())
            .writeInt(0)
            .writeLong(9100L)
            .writeLong(3200L)
            .writeBytes(byteArrayOf(7, 8))
            .writeInt(1700000000)
            .writeString("video/mp4")
            .writeLong(31000L)
            .writeInt(2)
            .writeInt(TlIds.VECTOR).writeInt(0)
            .writeString("Funny Cat")
            .writeInt(0x764cf810) // botInlineMessageMediaAuto
            .writeInt(0)
            .writeString("")
            .toByteArray()

        val (inlineItems, nextOff) = TelegramTlParsers.parseInlineGifResults(inlineBytes)
        assertEquals("next_20", nextOff)
        assertEquals(1, inlineItems.size)
        assertEquals(777888L, inlineItems[0].queryId)
        assertEquals("gif_res_1", inlineItems[0].resultId)
        assertEquals("Funny Cat", inlineItems[0].title)
        assertEquals(9100L, inlineItems[0].documentRef?.id)
    }

    companion object {
        private val ChatAdminRightsTestHelperFlags = com.example.services.telegram.ChatAdminRights(
            changeInfo = true,
            postMessages = true,
            deleteMessages = true,
        ).toFlags()
    }
}


