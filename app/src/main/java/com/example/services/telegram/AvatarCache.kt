package com.example.services.telegram

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Two-tier avatar cache (memory LruCache + path-confined app disk cache) backed by
 * Telegram upload.getFile profile photo downloads.
 */
class AvatarCache(context: Context) {

    private val cacheDir: File = File(context.cacheDir, "afgram_avatars").apply {
        if (!exists()) mkdirs()
    }

    private val memoryCache = object : LruCache<String, Bitmap>(MAX_MEMORY_ENTRIES) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    private val inFlightMutexes = ConcurrentHashMap<String, Mutex>()
    private val failedKeys = ConcurrentHashMap.newKeySet<String>()

    fun getMemoryCached(cacheKey: String): Bitmap? = memoryCache.get(sanitizeKey(cacheKey))

    suspend fun getOrFetch(
        peer: TelegramPeerRef,
        photoId: Long,
        downloader: suspend (TelegramPeerRef, Long) -> ByteArray?,
    ): Bitmap? {
        val rawKey = "${peer.kind.name}_${peer.id}_$photoId"
        val key = sanitizeKey(rawKey)

        memoryCache.get(key)?.let { return it }
        if (failedKeys.contains(key)) return null

        val lock = inFlightMutexes.computeIfAbsent(key) { Mutex() }
        return lock.withLock {
            memoryCache.get(key)?.let { return@withLock it }
            if (failedKeys.contains(key)) return@withLock null

            // Check confined disk cache first
            val diskBitmap = readFromDisk(key)
            if (diskBitmap != null) {
                memoryCache.put(key, diskBitmap)
                return@withLock diskBitmap
            }

            // Download from Telegram MTProto
            val bytes = runCatching { downloader(peer, photoId) }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                failedKeys.add(key)
                return@withLock null
            }

            val decoded = decodeSafeBitmap(bytes)
            if (decoded != null) {
                memoryCache.put(key, decoded)
                writeToDisk(key, bytes)
            } else {
                failedKeys.add(key)
            }
            decoded
        }
    }

    fun clearMemory() {
        memoryCache.evictAll()
        failedKeys.clear()
    }

    fun clearAllDiskCache() {
        clearMemory()
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private suspend fun readFromDisk(safeKey: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile(safeKey) ?: return@withContext null
            if (!file.exists() || file.length() <= 0L || file.length() > MAX_AVATAR_BYTES) {
                return@withContext null
            }
            decodeSafeBitmap(file.readBytes())
        }.getOrNull()
    }

    private suspend fun writeToDisk(safeKey: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        if (bytes.size > MAX_AVATAR_BYTES) return@withContext
        runCatching {
            val file = resolveSafeFile(safeKey) ?: return@withContext
            file.writeBytes(bytes)
        }
    }

    private fun resolveSafeFile(safeKey: String): File? {
        val candidate = File(cacheDir, "$safeKey.jpg")
        val rootCanonical = cacheDir.canonicalPath
        val fileCanonical = candidate.canonicalPath
        return if (fileCanonical.startsWith("$rootCanonical${File.separator}")) candidate else null
    }

    private fun decodeSafeBitmap(bytes: ByteArray): Bitmap? {
        if (bytes.size > MAX_AVATAR_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / sampleSize > TARGET_AVATAR_PX * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun sanitizeKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80)

    companion object {
        private const val MAX_MEMORY_ENTRIES = 120
        private const val MAX_AVATAR_BYTES = 2 * 1024 * 1024
        private const val TARGET_AVATAR_PX = 160
    }
}
