package com.example.services.telegram

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

/**
 * Type Language (TL) binary serializer for Telegram MTProto 2.0.
 */
class TlWriter(initialCapacity: Int = 256) {
    private val out = ByteArrayOutputStream(initialCapacity)

    fun writeInt(value: Int): TlWriter {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
        return this
    }

    fun writeLong(value: Long): TlWriter {
        for (shift in 0..56 step 8) {
            out.write(((value ushr shift) and 0xFFL).toInt())
        }
        return this
    }

    fun writeDouble(value: Double): TlWriter =
        writeLong(java.lang.Double.doubleToRawLongBits(value))

    fun writeBool(value: Boolean): TlWriter =
        writeInt(if (value) TlIds.BOOL_TRUE else TlIds.BOOL_FALSE)

    fun writeRaw(bytes: ByteArray): TlWriter {
        out.write(bytes)
        return this
    }

    fun writeBytes(bytes: ByteArray): TlWriter {
        val len = bytes.size
        val headerLen: Int
        if (len < 254) {
            out.write(len)
            headerLen = 1
        } else {
            out.write(254)
            out.write(len and 0xFF)
            out.write((len ushr 8) and 0xFF)
            out.write((len ushr 16) and 0xFF)
            headerLen = 4
        }
        out.write(bytes)
        val remainder = (headerLen + len) % 4
        if (remainder != 0) {
            repeat(4 - remainder) { out.write(0) }
        }
        return this
    }

    fun writeString(value: String): TlWriter = writeBytes(value.toByteArray(Charsets.UTF_8))

    fun writeIntVector(items: List<Int>): TlWriter {
        writeInt(TlIds.VECTOR)
        writeInt(items.size)
        items.forEach { writeInt(it) }
        return this
    }

    fun writeLongVector(items: List<Long>): TlWriter {
        writeInt(TlIds.VECTOR)
        writeInt(items.size)
        items.forEach { writeLong(it) }
        return this
    }

    fun writeInputPeer(peer: TelegramPeerRef): TlWriter {
        when (peer.kind) {
            PeerKind.USER -> {
                writeInt(TlIds.INPUT_PEER_USER)
                writeLong(peer.id)
                writeLong(peer.accessHash)
            }

            PeerKind.CHAT -> {
                writeInt(TlIds.INPUT_PEER_CHAT)
                writeLong(peer.id)
            }

            PeerKind.CHANNEL -> {
                writeInt(TlIds.INPUT_PEER_CHANNEL)
                writeLong(peer.id)
                writeLong(peer.accessHash)
            }
        }
        return this
    }

    fun writeInputChannel(peer: TelegramPeerRef): TlWriter {
        writeInt(TlIds.INPUT_CHANNEL)
        writeLong(peer.id)
        writeLong(peer.accessHash)
        return this
    }

    fun writeInputUser(userId: Long, accessHash: Long): TlWriter {
        writeInt(TlIds.INPUT_USER)
        writeLong(userId)
        writeLong(accessHash)
        return this
    }

    fun writeTextWithEntities(text: String): TlWriter {
        writeInt(TlIds.TEXT_WITH_ENTITIES)
        writeString(text)
        writeInt(TlIds.VECTOR)
        writeInt(0)
        return this
    }

    fun toByteArray(): ByteArray = out.toByteArray()
}

/**
 * Bounds-checked Type Language (TL) binary deserializer for Telegram MTProto 2.0.
 */
class TlReader(private val data: ByteArray) {
    private val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)

    val remaining: Int get() = buffer.remaining()
    val position: Int get() = buffer.position()

    fun seek(pos: Int) {
        if (pos < 0 || pos > data.size) {
            throw IllegalStateException("Seek position out of bounds: $pos")
        }
        buffer.position(pos)
    }

    private fun requireBytes(count: Int) {
        if (count < 0 || buffer.remaining() < count) {
            throw IllegalStateException("Unexpected end of TL stream (needed $count, have ${buffer.remaining()})")
        }
    }

    fun peekInt(): Int {
        requireBytes(4)
        val pos = buffer.position()
        val v = buffer.int
        buffer.position(pos)
        return v
    }

    fun readInt(): Int {
        requireBytes(4)
        return buffer.int
    }

    fun readLong(): Long {
        requireBytes(8)
        return buffer.long
    }

    fun readDouble(): Double {
        requireBytes(8)
        return buffer.double
    }

    fun readBool(): Boolean = readInt() == TlIds.BOOL_TRUE

    fun readRaw(length: Int): ByteArray {
        requireBytes(length)
        val result = ByteArray(length)
        buffer.get(result)
        return result
    }

    fun readBytes(): ByteArray {
        requireBytes(1)
        val first = buffer.get().toInt() and 0xFF
        val len: Int
        val headerLen: Int
        if (first < 254) {
            len = first
            headerLen = 1
        } else {
            requireBytes(3)
            val b1 = buffer.get().toInt() and 0xFF
            val b2 = buffer.get().toInt() and 0xFF
            val b3 = buffer.get().toInt() and 0xFF
            len = b1 or (b2 shl 8) or (b3 shl 16)
            headerLen = 4
        }
        requireBytes(len)
        val result = ByteArray(len)
        buffer.get(result)
        val remainder = (headerLen + len) % 4
        if (remainder != 0) {
            val pad = 4 - remainder
            requireBytes(pad)
            buffer.position(buffer.position() + pad)
        }
        return result
    }

    fun readString(): String = readBytes().toString(Charsets.UTF_8)

    fun readRemaining(): ByteArray = readRaw(buffer.remaining())

    companion object {
        private const val MAX_DECOMPRESSED_BYTES = 16 * 1024 * 1024

        fun gunzipBounded(compressed: ByteArray): ByteArray {
            GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = gzip.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_DECOMPRESSED_BYTES) {
                        throw IllegalStateException("GZIP payload exceeded safety limit")
                    }
                    out.write(buf, 0, read)
                }
                return out.toByteArray()
            }
        }
    }
}

object TlIds {
    // Primitives
    const val VECTOR = 0x1cb5c415
    const val BOOL_TRUE = 0x997275b5.toInt()
    const val BOOL_FALSE = 0xbc799737.toInt()

    // Core MTProto transport / handshake
    const val REQ_PQ_MULTI = 0xbe7e8ef1.toInt()
    const val RES_PQ = 0x05162463
    const val PQ_INNER_DATA_DC = 0xa9f55f95.toInt()
    const val REQ_DH_PARAMS = 0xd712e4be.toInt()
    const val SERVER_DH_PARAMS_OK = 0xd0e8075c.toInt()
    const val SERVER_DH_PARAMS_FAIL = 0x79cb045d
    const val SERVER_DH_INNER_DATA = 0xb5890dba.toInt()
    const val CLIENT_DH_INNER_DATA = 0x6643b654
    const val SET_CLIENT_DH_PARAMS = 0xf5045f1f.toInt()
    const val DH_GEN_OK = 0x3bcbf734
    const val DH_GEN_RETRY = 0x46dc1fb9
    const val DH_GEN_FAIL = 0xa69dae02.toInt()

    // MTProto service containers
    const val MSG_CONTAINER = 0x73f1f8dc
    const val GZIP_PACKED = 0x3072cfa1
    const val RPC_RESULT = 0xf35c6d01.toInt()
    const val RPC_ERROR = 0x2144ca19
    const val BAD_MSG_NOTIFICATION = 0xa7eff811.toInt()
    const val BAD_SERVER_SALT = 0xedab447b.toInt()
    const val NEW_SESSION_CREATED = 0x9ec20908.toInt()
    const val MSGS_ACK = 0x62d6b459
    const val PING = 0x7abe77ec
    const val PONG = 0x347773c5

    // Telegram API Layer 181 wrappers & auth methods
    const val INVOKE_WITH_LAYER = 0xda9b0d0d.toInt()
    const val INIT_CONNECTION = 0xc1cd5ea9.toInt()
    const val CODE_SETTINGS = 0xad253d78.toInt()
    const val AUTH_SEND_CODE = 0xa677244f.toInt()
    const val AUTH_RESEND_CODE = 0xcae47523.toInt()
    const val AUTH_SIGN_IN = 0x8d52a951.toInt()
    const val AUTH_LOG_OUT = 0x3e72ba19
    const val ACCOUNT_GET_PASSWORD = 0x548a30f5
    const val AUTH_CHECK_PASSWORD = 0xd18b4d16.toInt()
    const val INPUT_CHECK_PASSWORD_SRP = 0xd27ff082.toInt()
    const val AUTH_EXPORT_LOGIN_TOKEN = 0xb7e085fe.toInt()
    const val AUTH_IMPORT_LOGIN_TOKEN = 0x95ac5ce4.toInt()
    const val USERS_GET_USERS = 0x0d91a548
    const val INPUT_USER_SELF = 0xf7c1b13f.toInt()

    // Auth response constructors
    const val AUTH_SENT_CODE = 0x5e002502
    const val AUTH_SENT_CODE_ALT = 0x5e002515
    const val AUTH_SENT_CODE_SUCCESS = 0x2390fe44
    const val AUTH_SENT_CODE_TYPE_APP = 0x3dbb5986
    const val AUTH_SENT_CODE_TYPE_SMS = 0xc000bba2.toInt()
    const val AUTH_SENT_CODE_TYPE_CALL = 0x5353e5a7
    const val AUTH_SENT_CODE_TYPE_FLASH_CALL = 0xab03c6d9.toInt()
    const val AUTH_SENT_CODE_TYPE_MISSED_CALL = 0x82006484.toInt()
    const val AUTH_SENT_CODE_TYPE_EMAIL = 0xf450f59b.toInt()
    const val AUTH_SENT_CODE_TYPE_SETUP_EMAIL = 0xa5491dea.toInt()
    const val AUTH_SENT_CODE_TYPE_FRAGMENT_SMS = 0xd9565c39.toInt()

    const val AUTH_AUTHORIZATION = 0x2ea2c0d4
    const val AUTH_AUTHORIZATION_SIGN_UP_REQUIRED = 0x44747e9a
    const val AUTH_LOGIN_TOKEN = 0x629f1980
    const val AUTH_LOGIN_TOKEN_MIGRATE_TO = 0x068e9916
    const val AUTH_LOGIN_TOKEN_SUCCESS = 0x390d5c5e

    const val ACCOUNT_PASSWORD = 0x957b50fb.toInt()
    const val PASSWORD_KDF_SHA256_PBKDF2_MODPOW = 0x3a912d4a
    const val PASSWORD_KDF_UNKNOWN = 0xd45ab096.toInt()

    // Peers & InputPeers
    const val PEER_USER = 0x59511722
    const val PEER_CHAT = 0x36c6019a
    const val PEER_CHANNEL = 0xa2a5371e.toInt()
    const val INPUT_PEER_EMPTY = 0x7f3b18ea
    const val INPUT_PEER_SELF = 0x7da07ec9
    const val INPUT_PEER_CHAT = 0x35a95cb9
    const val INPUT_PEER_USER = 0xdde8a54c.toInt()
    const val INPUT_PEER_CHANNEL = 0x27bcbbfc
    const val INPUT_CHANNEL = 0xf35aec28.toInt()
    const val INPUT_DIALOG_PEER = 0xfcaafeb7.toInt()
    const val INPUT_NOTIFY_PEER = 0xb8bc5b0c.toInt()
    const val INPUT_PEER_NOTIFY_SETTINGS = 0xcacb6ae2.toInt()
    const val INPUT_FOLDER_PEER = 0xfbd2c296.toInt()
    const val INPUT_REPLY_TO_MESSAGE = 0x22c0f6d5
    const val SEND_MESSAGE_TYPING_ACTION = 0x16bf744e
    const val REACTION_EMOJI = 0x1b2286b8
    const val REACTION_CUSTOM_EMOJI = 0x8935fc73.toInt()
    const val REACTION_EMPTY = 0x79f5d419

    // Messenger API Methods (Layer 181)
    const val MESSAGES_GET_DIALOGS = 0xa0f4cb4f.toInt()
    const val MESSAGES_GET_DIALOG_FILTERS = 0xefd48c89.toInt()
    const val MESSAGES_GET_HISTORY = 0x4423e6c5
    const val MESSAGES_SEND_MESSAGE = 0x983f9745.toInt()
    const val MESSAGES_EDIT_MESSAGE = 0xdfd14005.toInt()
    const val MESSAGES_DELETE_MESSAGES = 0xe58e95d2.toInt()
    const val CHANNELS_DELETE_MESSAGES = 0x84c1fd4e.toInt()
    const val MESSAGES_FORWARD_MESSAGES = 0xd5039208.toInt()
    const val MESSAGES_UPDATE_PINNED_MESSAGE = 0xd2aaf7ec.toInt()
    const val MESSAGES_SEND_REACTION = 0xd30d78d4.toInt()
    const val MESSAGES_SET_TYPING = 0x58943ee2
    const val MESSAGES_READ_HISTORY = 0x0e306d3a
    const val CHANNELS_READ_HISTORY = 0xcc104937.toInt()
    const val MESSAGES_TOGGLE_DIALOG_PIN = 0xa731e257.toInt()
    const val ACCOUNT_UPDATE_NOTIFY_SETTINGS = 0x84be5b93.toInt()
    const val FOLDERS_EDIT_PEER_FOLDERS = 0x6847d0ab
    const val MESSAGES_DELETE_HISTORY = 0xb08f922a.toInt()
    const val MESSAGES_MARK_DIALOG_UNREAD = 0xc286d98f.toInt()
    const val UPLOAD_GET_FILE = 0xbe5335be.toInt()
    const val INPUT_PEER_PHOTO_FILE_LOCATION = 0x37257e99
    const val UPLOAD_FILE = 0x096a18d5
    const val UPLOAD_FILE_CDN_REDIRECT = 0xf18cda44.toInt()

    // Dialogs & Filters responses
    const val MESSAGES_DIALOGS = 0x15ba6c40
    const val MESSAGES_DIALOGS_SLICE = 0x71e094f3
    const val MESSAGES_DIALOGS_NOT_MODIFIED = 0xf0e3e596.toInt()
    const val DIALOG = 0xd58a08c6.toInt()
    const val DIALOG_FOLDER = 0x71bd134c
    const val MESSAGES_DIALOG_FILTERS = 0x2ad93719
    const val DIALOG_FILTER = 0x7438f7e8
    const val DIALOG_FILTER_NEW = 0xaa472651.toInt()
    const val DIALOG_FILTER_DEFAULT = 0x363293ae
    const val DIALOG_FILTER_CHATLIST = 0x96537bd7.toInt()
    const val TEXT_WITH_ENTITIES = 0x751f3146

    // Messages responses
    const val MESSAGES_MESSAGES = 0x8c718e87.toInt()
    const val MESSAGES_MESSAGES_SLICE = 0x3a54685e
    const val MESSAGES_CHANNEL_MESSAGES = 0xc776ba4e.toInt()
    const val MESSAGES_NOT_MODIFIED = 0x74535f21
    const val MESSAGE_EMPTY = 0x90a6ca84.toInt()
    const val MESSAGE_L181 = 0x94345242.toInt()
    const val MESSAGE_L170 = 0x76bec211
    const val MESSAGE_SERVICE = 0x2b085862

    // Users / Chats / Statuses
    const val USER_EMPTY = 0xd3bc4b7a.toInt()
    const val USER_L181 = 0x20b1422
    const val USER_ALT = 0x83314fca.toInt()
    const val USER_STATUS_EMPTY = 0x09d05049
    const val USER_STATUS_ONLINE = 0xedb93949.toInt()
    const val USER_STATUS_OFFLINE = 0x008c703f
    const val USER_STATUS_RECENTLY = 0x7b197dc8
    const val USER_STATUS_RECENTLY_OLD = 0xe26f42f1.toInt()
    const val USER_STATUS_LAST_WEEK = 0x541a1d1a
    const val USER_STATUS_LAST_WEEK_OLD = 0x07bf09fc
    const val USER_STATUS_LAST_MONTH = 0x65899777
    const val USER_STATUS_LAST_MONTH_OLD = 0x77ebc742
    const val USER_PROFILE_PHOTO_EMPTY = 0x4f11bae1
    const val USER_PROFILE_PHOTO = 0x82d1f706.toInt()
    const val CHAT_PHOTO_EMPTY = 0x37c1011c
    const val CHAT_PHOTO = 0x1c6e1c11

    const val CHAT_EMPTY = 0x29562865
    const val CHAT = 0x41cbf256
    const val CHAT_FORBIDDEN = 0x6592a1a7
    const val CHANNEL = 0x0aadfc8f
    const val CHANNEL_L181 = 0xa14dca52.toInt()
    const val CHANNEL_ALT = 0xfe685355.toInt()
    const val CHANNEL_FORBIDDEN = 0x17d493d5

    // Message Entities
    const val ENTITY_MENTION = 0xfa04579d.toInt()
    const val ENTITY_HASHTAG = 0x6f635b0d
    const val ENTITY_BOT_COMMAND = 0x6cef8ac7
    const val ENTITY_URL = 0x6ed02538
    const val ENTITY_EMAIL = 0x64e475c2
    const val ENTITY_BOLD = 0xbd610bc9.toInt()
    const val ENTITY_ITALIC = 0x826f8b60.toInt()
    const val ENTITY_CODE = 0x28a20571
    const val ENTITY_PRE = 0x73924be0
    const val ENTITY_TEXT_URL = 0x76a6d327
    const val ENTITY_MENTION_NAME = 0xdc7b1140.toInt()
    const val ENTITY_PHONE = 0x9b69e34b.toInt()
    const val ENTITY_CASHTAG = 0x4c4e743f
    const val ENTITY_UNDERLINE = 0x9c4e7e8b.toInt()
    const val ENTITY_STRIKE = 0xbf0693d4.toInt()
    const val ENTITY_SPOILER = 0x32ca960f
    const val ENTITY_CUSTOM_EMOJI = 0xc8cf05f8.toInt()
    const val ENTITY_BLOCKQUOTE = 0xf1ccaaac.toInt()

    // Real-time Updates
    const val UPDATES_TOO_LONG = 0xe317af7e.toInt()
    const val UPDATE_SHORT_MESSAGE = 0x313bc7f8
    const val UPDATE_SHORT_CHAT_MESSAGE = 0x4d6deea5
    const val UPDATE_SHORT = 0x78d4dec1
    const val UPDATES_COMBINED = 0x725b04c3
    const val UPDATES = 0x74ae4240
    const val UPDATE_SHORT_SENT_MESSAGE = 0x9015e101.toInt()

    const val UPDATE_NEW_MESSAGE = 0x1f2b0afd
    const val UPDATE_NEW_CHANNEL_MESSAGE = 0x62ba04d9
    const val UPDATE_EDIT_MESSAGE = 0xe40370a3.toInt()
    const val UPDATE_EDIT_CHANNEL_MESSAGE = 0x1b3f4df7
    const val UPDATE_DELETE_MESSAGES = 0xa20db0e5.toInt()
    const val UPDATE_DELETE_CHANNEL_MESSAGES = 0xc32d5b12.toInt()
    const val UPDATE_USER_STATUS = 0xe5bdf8de.toInt()
    const val UPDATE_USER_TYPING = 0xc01e857f.toInt()
    const val UPDATE_CHAT_USER_TYPING = 0x83487af0.toInt()
    const val UPDATE_CHANNEL_USER_TYPING = 0x8c88c923.toInt()
    const val UPDATE_READ_HISTORY_INBOX = 0x9c974fdf.toInt()
    const val UPDATE_READ_HISTORY_OUTBOX = 0x2f2f21bf
    const val UPDATE_READ_CHANNEL_INBOX = 0x922e6e10.toInt()
    const val UPDATE_READ_CHANNEL_OUTBOX = 0xb75f99a9.toInt()
    const val UPDATE_DIALOG_PINNED = 0x6e6fe51c
    const val UPDATE_MESSAGE_REACTIONS = 0x5e1b3cb8
    const val UPDATE_MESSAGE_ID = 0x4e90bfd6
    const val UPDATE_LOGIN_TOKEN = 0x564fe691

    // Upload, Media Sending, Stickers & Cross-DC Transfer (Layer 181)
    const val UPLOAD_SAVE_FILE_PART = 0xb304a621.toInt()
    const val UPLOAD_SAVE_BIG_FILE_PART = 0xde7b673d.toInt()
    const val INPUT_FILE = 0xf52ff27f.toInt()
    const val INPUT_FILE_BIG = 0xfa4f0bb5.toInt()
    const val MESSAGES_SEND_MEDIA = 0x72ccc23d
    const val MESSAGES_SEND_MULTI_MEDIA = 0x37b74355
    const val MESSAGES_UPLOAD_MEDIA = 0x14967978
    const val INPUT_SINGLE_MEDIA = 0x1cc6e91f
    const val INPUT_MEDIA_UPLOADED_PHOTO = 0x1e287d04
    const val INPUT_MEDIA_UPLOADED_DOCUMENT = 0x5b38c6c1
    const val INPUT_MEDIA_PHOTO = 0xb3ba0635.toInt()
    const val INPUT_PHOTO = 0x3bb3b94a
    const val INPUT_MEDIA_DOCUMENT = 0x33473058
    const val INPUT_DOCUMENT = 0x1abfb575
    const val INPUT_PHOTO_FILE_LOCATION = 0x40181ffe
    const val INPUT_DOCUMENT_FILE_LOCATION = 0xbad07584.toInt()
    const val DOCUMENT_ATTRIBUTE_FILENAME = 0x15590068
    const val DOCUMENT_ATTRIBUTE_VIDEO = 0xd38ff1c2.toInt()
    const val DOCUMENT_ATTRIBUTE_AUDIO = 0x9852f9c6.toInt()
    const val DOCUMENT_ATTRIBUTE_ANIMATED = 0x11b58939
    const val DOCUMENT_ATTRIBUTE_IMAGE_SIZE = 0x6c37c15c
    const val MESSAGES_GET_ALL_STICKERS = 0xb8a0a1a8.toInt()
    const val MESSAGES_ALL_STICKERS = 0xcdbbcebb.toInt()
    const val MESSAGES_ALL_STICKERS_NOT_MODIFIED = 0xe86602c3.toInt()
    const val MESSAGES_GET_STICKER_SET = 0xc8a0ec74.toInt()
    const val MESSAGES_STICKER_SET = 0x6e153f16
    const val STICKER_SET = 0x2dd14edc
    const val INPUT_STICKER_SET_ID = 0x9de7a269.toInt()
    const val AUTH_EXPORT_AUTHORIZATION = 0xe5bfffcd.toInt()
    const val AUTH_EXPORTED_AUTHORIZATION = 0xb434e2b8.toInt()
    const val AUTH_IMPORT_AUTHORIZATION = 0xa57a7dad.toInt()
    const val MESSAGES_GET_WEB_PAGE = 0x8d9692a3.toInt()
    const val MESSAGES_WEB_PAGE = 0xfd5e12bd.toInt()

    // Channels, Invites, Username Resolution & Discussion Comments (Layer 181)
    const val CHANNELS_CREATE_CHANNEL = 0x91006707.toInt()
    const val CHANNELS_CHECK_USERNAME = 0x10e6bd2c
    const val CHANNELS_UPDATE_USERNAME = 0x3514b3de
    const val CHANNELS_EDIT_PHOTO = 0xf12e57c9.toInt()
    const val CHANNELS_JOIN_CHANNEL = 0x24b524c5
    const val CHANNELS_LEAVE_CHANNEL = 0xf836aa95.toInt()
    const val CHANNELS_GET_FULL_CHANNEL = 0x08736a09
    const val MESSAGES_GET_FULL_CHAT = 0xaeb00b34.toInt()
    const val MESSAGES_CHAT_FULL = 0xe5d7d19c.toInt()
    const val CHAT_FULL = 0x2633421b
    const val CHAT_FULL_ALT = 0xc9d31138.toInt()
    const val CHANNEL_FULL = 0x0f2bcb6f
    const val CHANNEL_FULL_ALT = 0xe4e0b29d.toInt()
    const val CHANNEL_FULL_V2 = 0xbbab348d.toInt()
    const val CONTACTS_RESOLVE_USERNAME = 0xf93ccba3.toInt()
    const val CONTACTS_RESOLVED_PEER = 0x7f077ad9
    const val MESSAGES_EXPORT_CHAT_INVITE = 0xa02ce5d5.toInt()
    const val CHAT_INVITE_EXPORTED = 0x0ab4a819
    const val CHAT_INVITE_EXPORTED_ALT = 0xa22cbd96.toInt()
    const val MESSAGES_IMPORT_CHAT_INVITE = 0x6c50051c
    const val MESSAGES_CHECK_CHAT_INVITE = 0x3eadb1bb
    const val CHAT_INVITE = 0x5c9d3702
    const val CHAT_INVITE_ALREADY = 0x5a686d7c
    const val INPUT_CHANNEL_EMPTY = 0xee8c1e86.toInt()
    const val INPUT_CHAT_UPLOADED_PHOTO = 0xbdcdaec0.toInt()
    const val INPUT_CHAT_PHOTO_EMPTY = 0x1ca48f57
    const val INPUT_USER = 0xf21158c6.toInt()
    const val MESSAGES_GET_DISCUSSION_MESSAGE = 0x446972fd
    const val MESSAGES_DISCUSSION_MESSAGE = 0xa6341782.toInt()
    const val MESSAGES_GET_REPLIES = 0x22ddd30c
    const val MESSAGE_REPLIES = 0x83d60fc2.toInt()

    // Admin Permissions, Banned/Restricted Users, Default Permissions, Slow Mode & Admin Log
    const val CHANNELS_GET_PARTICIPANTS = 0x77ced9d0
    const val CHANNELS_CHANNEL_PARTICIPANTS = 0x9ab0feaf.toInt()
    const val CHANNEL_PARTICIPANTS_RECENT = 0xde3f3c79.toInt()
    const val CHANNEL_PARTICIPANTS_ADMINS = 0xb4608969.toInt()
    const val CHANNEL_PARTICIPANTS_BANNED = 0x1427a5e1
    const val CHANNEL_PARTICIPANTS_KICKED = 0xa3b54985.toInt()
    const val CHANNEL_PARTICIPANTS_SEARCH = 0x0656ac4b
    const val CHANNEL_PARTICIPANT = 0xc00c07c0.toInt()
    const val CHANNEL_PARTICIPANT_ALT = 0xcb397619.toInt()
    const val CHANNEL_PARTICIPANT_SELF = 0x35a8bfa7
    const val CHANNEL_PARTICIPANT_SELF_ALT = 0x4f607bef
    const val CHANNEL_PARTICIPANT_SELF_V2 = 0xa9478a1a.toInt()
    const val CHANNEL_PARTICIPANT_CREATOR = 0x2fe601d3
    const val CHANNEL_PARTICIPANT_ADMIN = 0x34c3bb53
    const val CHANNEL_PARTICIPANT_BANNED = 0x6df8014e
    const val CHANNEL_PARTICIPANT_BANNED_ALT = 0xd5f0ad91.toInt()
    const val CHANNEL_PARTICIPANT_LEFT = 0x1b03f006
    const val CHAT_PARTICIPANTS = 0x3cbc93f8
    const val CHAT_PARTICIPANTS_FORBIDDEN = 0x8763d3e1.toInt()
    const val CHAT_PARTICIPANT = 0xc02d4007.toInt()
    const val CHAT_PARTICIPANT_CREATOR = 0xe46bcee4.toInt()
    const val CHAT_PARTICIPANT_ADMIN = 0xa0933f5b.toInt()
    const val CHAT_ADMIN_RIGHTS = 0x5fb224d5
    const val CHAT_BANNED_RIGHTS = 0x9f120418.toInt()
    const val CHANNELS_EDIT_ADMIN = 0xd33c8902.toInt()
    const val CHANNELS_EDIT_BANNED = 0x96e6cd81.toInt()
    const val MESSAGES_EDIT_CHAT_DEFAULT_BANNED_RIGHTS = 0xa5866b41.toInt()
    const val MESSAGES_EDIT_CHAT_ADMIN = 0xa85bd1c2.toInt()
    const val CHANNELS_TOGGLE_SLOW_MODE = 0xedd49ef0.toInt()
    const val CHANNELS_GET_ADMIN_LOG = 0x33ddf480
    const val CHANNELS_ADMIN_LOG_RESULTS = 0xed8af74d.toInt()
    const val CHANNEL_ADMIN_LOG_EVENT = 0x1fad68cd
    const val CHANNEL_ADMIN_LOG_EVENTS_FILTER = 0xea107ae4.toInt()

    // Admin Log Event Actions
    const val ADMIN_LOG_CHANGE_TITLE = 0xe6dfb825.toInt()
    const val ADMIN_LOG_CHANGE_ABOUT = 0x55188a2e
    const val ADMIN_LOG_CHANGE_USERNAME = 0x6a4afc38
    const val ADMIN_LOG_CHANGE_PHOTO = 0x434bd2af
    const val ADMIN_LOG_TOGGLE_INVITES = 0x1b7907ae
    const val ADMIN_LOG_TOGGLE_SIGNATURES = 0x26ae0971
    const val ADMIN_LOG_UPDATE_PINNED = 0xe9e82c18.toInt()
    const val ADMIN_LOG_EDIT_MESSAGE = 0x709b2405
    const val ADMIN_LOG_DELETE_MESSAGE = 0x42e047bb
    const val ADMIN_LOG_PARTICIPANT_JOIN = 0x183040d3
    const val ADMIN_LOG_PARTICIPANT_LEAVE = 0xf89777f2.toInt()
    const val ADMIN_LOG_PARTICIPANT_INVITE = 0xe31c34d8.toInt()
    const val ADMIN_LOG_TOGGLE_BAN = 0xe6d83d7e.toInt()
    const val ADMIN_LOG_TOGGLE_ADMIN = 0xd5676710.toInt()
    const val ADMIN_LOG_DEFAULT_BANNED_RIGHTS = 0x2df5fc0a
    const val ADMIN_LOG_TOGGLE_SLOW_MODE = 0x53909779
    const val ADMIN_LOG_JOIN_BY_INVITE = 0xfe9fc158.toInt()
    const val ADMIN_LOG_EXPORTED_INVITE_DELETE = 0x5a50fca4
    const val ADMIN_LOG_EXPORTED_INVITE_REVOKE = 0x410a134e
    const val ADMIN_LOG_EXPORTED_INVITE_EDIT = 0xe90ebb59.toInt()
    const val ADMIN_LOG_TOGGLE_PREHISTORY_HIDDEN = 0x5f5c95f1
    const val ADMIN_LOG_CHANGE_LINKED_CHAT = 0x050c7ac8

    // Message Search Filters & Polls
    const val MESSAGES_SEARCH = 0x29ee847a
    const val INPUT_MESSAGES_FILTER_PINNED = 0x1bb00451
    const val INPUT_MESSAGES_FILTER_PHOTO_VIDEO = 0x56e9f0e4
    const val INPUT_MESSAGES_FILTER_DOCUMENT = 0x9eddf188.toInt()
    const val INPUT_MESSAGES_FILTER_MUSIC = 0x3751b49e
    const val INPUT_MESSAGES_FILTER_VOICE = 0x50f5c392
    const val INPUT_MESSAGES_FILTER_URL = 0x7ef0dd87
    const val INPUT_MEDIA_POLL = 0x0f94e5f1
    const val MESSAGE_MEDIA_POLL = 0x4bd6e798
    const val POLL = 0x58747131
    const val POLL_ANSWER = 0xff16e2ca.toInt()
    const val POLL_RESULTS = 0x7adf2420
    const val POLL_ANSWER_VOTERS = 0x3b6ddad2
    const val MESSAGES_SEND_VOTE = 0x10ea6184
    const val UPDATE_MESSAGE_POLL = 0xaca1657b.toInt()

    // Account Profile, User Photos & Active Sessions (Layer 181)
    const val ACCOUNT_UPDATE_PROFILE = 0x78515775
    const val ACCOUNT_CHECK_USERNAME = 0x2714d86c
    const val ACCOUNT_UPDATE_USERNAME = 0x3e0bdd7c
    const val USERS_GET_FULL_USER = 0xb60f5918.toInt()
    const val USERS_USER_FULL = 0x3b6d152e
    const val PHOTOS_GET_USER_PHOTOS = 0x91cd32a8.toInt()
    const val PHOTOS_PHOTOS = 0x8dca6aa5.toInt()
    const val PHOTOS_PHOTOS_SLICE = 0x15051f54
    const val PHOTOS_UPLOAD_PROFILE_PHOTO = 0x0388a3b5
    const val PHOTOS_PHOTO = 0x20212ca8
    const val PHOTOS_DELETE_PHOTOS = 0x87cf7f2f.toInt()
    const val ACCOUNT_GET_AUTHORIZATIONS = 0xe320c158.toInt()
    const val ACCOUNT_AUTHORIZATIONS = 0x4bff8ea0
    const val AUTHORIZATION = 0xad01d61d.toInt()
    const val ACCOUNT_RESET_AUTHORIZATION = 0xdf77f3bc.toInt()
    const val AUTH_RESET_AUTHORIZATIONS = 0x9fab0d1a.toInt()

    // Global Search, Top Peers & Notification Settings (Layer 181)
    const val CONTACTS_GET_TOP_PEERS = 0x973478b6.toInt()
    const val CONTACTS_TOP_PEERS = 0x70b772a8
    const val CONTACTS_TOP_PEERS_NOT_MODIFIED = 0xde266ef5.toInt()
    const val CONTACTS_TOP_PEERS_DISABLED = 0xb52c939d.toInt()
    const val TOP_PEER_CATEGORY_PEERS = 0xfb834291.toInt()
    const val TOP_PEER = 0xedcdc05b.toInt()
    const val CONTACTS_SEARCH = 0x11f812d8
    const val CONTACTS_FOUND = 0xb3134d9d.toInt()
    const val MESSAGES_SEARCH_GLOBAL = 0x4bc6589a
    const val INPUT_MESSAGES_FILTER_EMPTY = 0x57e2f66c
    const val ACCOUNT_GET_NOTIFY_SETTINGS = 0x12b3ad31
    const val INPUT_NOTIFY_USERS = 0x193b4417
    const val INPUT_NOTIFY_CHATS = 0x4a95e84e
    const val INPUT_NOTIFY_BROADCASTS = 0xb1db7c7e.toInt()
    const val PEER_NOTIFY_SETTINGS = 0x99622c0c.toInt()

    // Sticker Management, Recent/Faved Stickers, Saved GIFs & Inline Bot Results (Layer 181)
    const val INPUT_STICKER_SET_SHORT_NAME = 0x861cc8a0.toInt()
    const val MESSAGES_REORDER_STICKER_SETS = 0x78337739
    const val MESSAGES_INSTALL_STICKER_SET = 0xc78fe460.toInt()
    const val MESSAGES_STICKER_SET_INSTALL_RESULT_SUCCESS = 0x38641628
    const val MESSAGES_STICKER_SET_INSTALL_RESULT_ARCHIVE = 0x35e410a8
    const val MESSAGES_UNINSTALL_STICKER_SET = 0xf96e55de.toInt()
    const val MESSAGES_GET_FEATURED_STICKERS = 0x64780b14
    const val MESSAGES_FEATURED_STICKERS = 0xbe382906.toInt()
    const val MESSAGES_FEATURED_STICKERS_NOT_MODIFIED = 0xc6dc0c66.toInt()
    const val STICKER_SET_COVERED = 0x6410a5d2
    const val STICKER_SET_MULTI_COVERED = 0x3407e51b
    const val STICKER_SET_FULL_COVERED = 0x40d13c0e
    const val STICKER_SET_NO_COVERED = 0x77b15d1c
    const val MESSAGES_SEARCH_STICKER_SETS = 0x35705b8a
    const val MESSAGES_FOUND_STICKER_SETS = 0x8af09dd2.toInt()
    const val MESSAGES_FOUND_STICKER_SETS_NOT_MODIFIED = 0x0d54b65d
    const val MESSAGES_GET_RECENT_STICKERS = 0x9da9403b.toInt()
    const val MESSAGES_RECENT_STICKERS = 0x88d37c56.toInt()
    const val MESSAGES_RECENT_STICKERS_NOT_MODIFIED = 0x0b17f890
    const val MESSAGES_GET_FAVED_STICKERS = 0x04f1aaa9
    const val MESSAGES_FAVED_STICKERS = 0x2cb51097
    const val MESSAGES_FAVED_STICKERS_NOT_MODIFIED = 0x9e8fa6d3.toInt()
    const val MESSAGES_FAVE_STICKER = 0xb9ffc55b.toInt()
    const val MESSAGES_GET_SAVED_GIFS = 0x5cf09635
    const val MESSAGES_SAVED_GIFS = 0x84a02a0d.toInt()
    const val MESSAGES_SAVED_GIFS_NOT_MODIFIED = 0xe8025ca2.toInt()
    const val MESSAGES_SAVE_GIF = 0x327a30cb
    const val MESSAGES_GET_INLINE_BOT_RESULTS = 0x514e999d
    const val MESSAGES_BOT_RESULTS = 0xe021f2f6.toInt()
    const val BOT_INLINE_RESULT = 0x11965f3a
    const val BOT_INLINE_MEDIA_RESULT = 0x17db940b
    const val MESSAGES_SEND_INLINE_BOT_RESULT = 0xc0cf7646.toInt()
}
