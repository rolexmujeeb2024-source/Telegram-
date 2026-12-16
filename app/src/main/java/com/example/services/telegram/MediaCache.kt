package com.example.services.telegram

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Memory + path-confined disk cache for AFgram media (photos, thumbnails, and downloaded files),
 * plus attachment inspection, compression, gallery export, and FileProvider viewing helpers.
 */
class MediaCache(private val context: Context) {

    private val cacheDir: File = File(context.cacheDir, "afgram_media").apply {
        if (!exists()) mkdirs()
    }

    private val memoryPhotos = object : LruCache<String, Bitmap>(MAX_MEMORY_ENTRIES) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    private val blurredThumbs = object : LruCache<String, Bitmap>(MAX_MEMORY_ENTRIES) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    private val tgsJsonCache = object : LruCache<String, String>(40) {
        override fun sizeOf(key: String, value: String): Int = 1
    }

    fun getCachedPhotoBitmap(cacheKey: String): Bitmap? =
        memoryPhotos.get(sanitizeKey(cacheKey))

    fun getCachedBlurredThumb(cacheKey: String): Bitmap? =
        blurredThumbs.get(sanitizeKey(cacheKey))

    fun getOrCreateBlurredThumb(cacheKey: String, strippedJpeg: ByteArray?): Bitmap? {
        if (strippedJpeg == null || strippedJpeg.isEmpty()) return null
        val key = sanitizeKey(cacheKey)
        blurredThumbs.get(key)?.let { return it }
        val raw = runCatching {
            BitmapFactory.decodeByteArray(strippedJpeg, 0, strippedJpeg.size)
        }.getOrNull() ?: return null
        val blurred = fastBoxBlur(raw, radius = 3)
        blurredThumbs.put(key, blurred)
        return blurred
    }

    suspend fun getPhotoBitmapFromDisk(cacheKey: String, maxDimPx: Int = 1600): Bitmap? =
        withContext(Dispatchers.IO) {
            val key = sanitizeKey(cacheKey)
            memoryPhotos.get(key)?.let { return@withContext it }
            val file = resolveSafeFile(key, "jpg") ?: return@withContext null
            if (!file.exists() || file.length() <= 0L) return@withContext null
            val bmp = decodeSampledFile(file, maxDimPx) ?: return@withContext null
            memoryPhotos.put(key, bmp)
            bmp
        }

    fun getCachedPhotoFileIfExists(cacheKey: String): File? {
        val file = resolveSafeFile(sanitizeKey(cacheKey), "jpg") ?: return null
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    fun getCachedDocumentFileIfExists(cacheKey: String, fileName: String?): File? {
        val ext = safeExtension(fileName)
        val file = resolveSafeFile(sanitizeKey(cacheKey), ext) ?: return null
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    fun effectiveDocumentFileName(fileName: String?, mimeType: String?, id: Long): String {
        val trimmed = fileName?.trim()?.takeIf { it.isNotBlank() }
        if (trimmed != null && trimmed.contains('.')) return trimmed
        val ext = when {
            !mimeType.isNullOrBlank() -> {
                MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.lowercase(Locale.US))
                    ?: when {
                        mimeType.startsWith("video/", ignoreCase = true) -> "mp4"
                        mimeType.equals("image/gif", ignoreCase = true) -> "gif"
                        mimeType.startsWith("audio/", ignoreCase = true) -> "ogg"
                        else -> "bin"
                    }
            }
            else -> "bin"
        }
        val base = trimmed ?: "media_$id"
        return "$base.$ext"
    }

    fun allocateTempDownloadFile(cacheKey: String, ext: String): File? =
        resolveSafeFile("${sanitizeKey(cacheKey)}_part_${System.currentTimeMillis()}", ext)

    fun allocateVoiceRecordingFile(ext: String = "ogg"): File? =
        resolveSafeFile("voice_rec_${UUID.randomUUID()}", ext)

    fun commitPhotoFile(cacheKey: String, tempFile: File, maxDimPx: Int = 1600): Bitmap? {
        val key = sanitizeKey(cacheKey)
        val target = resolveSafeFile(key, "jpg") ?: return null
        if (!tempFile.exists() || tempFile.length() <= 0L) {
            tempFile.delete()
            return null
        }
        if (target.exists()) target.delete()
        if (!tempFile.renameTo(target)) {
            tempFile.copyTo(target, overwrite = true)
            tempFile.delete()
        }
        val bmp = decodeSampledFile(target, maxDimPx) ?: return null
        memoryPhotos.put(key, bmp)
        return bmp
    }

    fun commitDocumentFile(cacheKey: String, fileName: String?, tempFile: File): File? {
        val ext = safeExtension(fileName)
        val target = resolveSafeFile(sanitizeKey(cacheKey), ext) ?: return null
        if (!tempFile.exists() || tempFile.length() <= 0L) {
            tempFile.delete()
            return null
        }
        if (target.exists()) target.delete()
        if (!tempFile.renameTo(target)) {
            tempFile.copyTo(target, overwrite = true)
            tempFile.delete()
        }
        return target
    }

    suspend fun inspectAttachmentUri(
        uri: Uri,
        forceAsFile: Boolean,
    ): DraftAttachmentItem? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName: String? = null
        var sizeBytes = -1L

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
        }

        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "attachment_${System.currentTimeMillis()}"

        val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() }
            ?: MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(resolvedName.substringAfterLast('.', "").lowercase(Locale.US))
            ?: "application/octet-stream"

        if (sizeBytes < 0L) {
            sizeBytes = runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
        }
        if (sizeBytes < 0L) {
            // Measure stream size when OpenableColumns.SIZE is unavailable
            sizeBytes = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        total += n
                    }
                    total
                } ?: 0L
            }.getOrDefault(0L)
        }

        val kind = when {
            forceAsFile -> DraftAttachmentKind.FILE
            mime.startsWith("image/", ignoreCase = true) && !mime.equals("image/gif", ignoreCase = true) ->
                DraftAttachmentKind.PHOTO
            mime.startsWith("video/", ignoreCase = true) ->
                DraftAttachmentKind.VIDEO
            else -> DraftAttachmentKind.FILE
        }

        var width = 0
        var height = 0
        var durationSeconds = 0
        if (mime.startsWith("image/", ignoreCase = true)) {
            runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, bounds)
                    width = bounds.outWidth.coerceAtLeast(0)
                    height = bounds.outHeight.coerceAtLeast(0)
                }
            }
        } else if (mime.startsWith("video/", ignoreCase = true)) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                durationSeconds = if (durMs > 0L) (durMs / 1000L).toInt().coerceAtLeast(1) else 0
                val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                if (rotation == 90 || rotation == 270) {
                    width = rawH.coerceAtLeast(0)
                    height = rawW.coerceAtLeast(0)
                } else {
                    width = rawW.coerceAtLeast(0)
                    height = rawH.coerceAtLeast(0)
                }
            } catch (_: Throwable) {
                // Keep defaults if container metadata cannot be read
            } finally {
                runCatching { retriever.release() }
            }
        }

        DraftAttachmentItem(
            localId = UUID.randomUUID().toString(),
            uri = uri,
            displayName = resolvedName,
            mimeType = mime,
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            kind = kind,
            width = width,
            height = height,
            durationSeconds = durationSeconds,
        )
    }

    suspend fun decodeLocalPreviewBitmap(uri: Uri, maxDimPx: Int = 360): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri).orEmpty()
                if (mime.startsWith("video/", ignoreCase = true)) {
                    val retriever = MediaMetadataRetriever()
                    return@runCatching try {
                        retriever.setDataSource(context, uri)
                        val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: retriever.frameAtTime
                        frame?.let { scaleDownBitmapIfNeeded(it, maxDimPx) }
                    } finally {
                        runCatching { retriever.release() }
                    }
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                var sample = 1
                val largest = maxOf(bounds.outWidth, bounds.outHeight)
                while (largest / sample > maxDimPx * 2) sample *= 2

                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
        }

    suspend fun extractVideoFileThumbnail(
        cacheKey: String,
        videoFile: File,
        maxDimPx: Int = 640,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = sanitizeKey(cacheKey)
        memoryPhotos.get(key)?.let { return@withContext it }
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null
        val retriever = MediaMetadataRetriever()
        val bmp = try {
            retriever.setDataSource(videoFile.absolutePath)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            frame?.let { scaleDownBitmapIfNeeded(it, maxDimPx) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
        if (bmp != null) {
            memoryPhotos.put(key, bmp)
        }
        bmp
    }

    suspend fun decodeStickerBitmap(
        cacheKey: String,
        stickerFile: File,
        maxDimPx: Int = 512,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = sanitizeKey(cacheKey)
        memoryPhotos.get(key)?.let { return@withContext it }
        if (!stickerFile.exists() || stickerFile.length() <= 0L) return@withContext null
        val bmp = runCatching { decodeSampledFile(stickerFile, maxDimPx) }.getOrNull()
        if (bmp != null) {
            memoryPhotos.put(key, bmp)
        }
        bmp
    }

    suspend fun loadStickerTgsJson(
        cacheKey: String,
        tgsFile: File,
    ): String? = withContext(Dispatchers.IO) {
        val key = sanitizeKey(cacheKey)
        tgsJsonCache.get(key)?.let { return@withContext it }
        if (!tgsFile.exists() || tgsFile.length() <= 0L) return@withContext null
        val json = runCatching {
            val raw = tgsFile.readBytes()
            if (raw.size >= 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()) {
                TlReader.gunzipBounded(raw).toString(Charsets.UTF_8)
            } else {
                raw.toString(Charsets.UTF_8)
            }
        }.getOrNull()?.takeIf { it.isNotBlank() && it.trimStart().startsWith("{") }
        if (json != null) {
            tgsJsonCache.put(key, json)
        }
        json
    }

    private fun scaleDownBitmapIfNeeded(src: Bitmap, maxDimPx: Int): Bitmap {
        val maxCurrent = maxOf(src.width, src.height)
        if (maxCurrent <= maxDimPx) return src
        val ratio = maxDimPx.toFloat() / maxCurrent.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true).also {
            if (it !== src) src.recycle()
        }
    }

    data class PreparedUploadPayload(
        val tempFile: File,
        val fileName: String,
        val mimeType: String,
        val isCompressedPhoto: Boolean,
    )

    suspend fun prepareUploadPayload(
        item: DraftAttachmentItem,
        sendAsFile: Boolean,
    ): PreparedUploadPayload = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val isCompressiblePhoto = !sendAsFile &&
            item.kind == DraftAttachmentKind.PHOTO &&
            item.mimeType.startsWith("image/", ignoreCase = true)

        val uploadFile = resolveSafeFile("up_${UUID.randomUUID()}", if (isCompressiblePhoto) "jpg" else safeExtension(item.displayName))
            ?: throw IllegalStateException("Cannot allocate upload temp file")

        if (isCompressiblePhoto) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                var sample = 1
                val largest = maxOf(bounds.outWidth, bounds.outHeight)
                while (largest / sample > COMPRESS_MAX_DIM_PX * 2) sample *= 2
                val decoded = resolver.openInputStream(item.uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
                if (decoded != null) {
                    val maxCurrent = maxOf(decoded.width, decoded.height)
                    val scaled = if (maxCurrent > COMPRESS_MAX_DIM_PX) {
                        val ratio = COMPRESS_MAX_DIM_PX.toFloat() / maxCurrent.toFloat()
                        val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
                        val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(decoded, w, h, true).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else {
                        decoded
                    }
                    FileOutputStream(uploadFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                    scaled.recycle()
                    val cleanBase = item.displayName.substringBeforeLast('.').ifBlank { "photo" }
                    return@withContext PreparedUploadPayload(
                        tempFile = uploadFile,
                        fileName = "$cleanBase.jpg",
                        mimeType = "image/jpeg",
                        isCompressedPhoto = true,
                    )
                }
            }
        }

        // Raw un-modified copy (supports large files and "Send as file")
        val input = resolver.openInputStream(item.uri)
            ?: throw TelegramApiException(TelegramErrorCode.MEDIA_EMPTY, "MEDIA_EMPTY")
        input.use { stream ->
            FileOutputStream(uploadFile).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                }
            }
        }
        PreparedUploadPayload(
            tempFile = uploadFile,
            fileName = item.displayName,
            mimeType = item.mimeType,
            isCompressedPhoto = false,
        )
    }

    suspend fun saveCachedPhotoToGallery(cacheKey: String, displayName: String): Boolean =
        withContext(Dispatchers.IO) {
            val sourceFile = getCachedPhotoFileIfExists(cacheKey) ?: return@withContext false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AFgram")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val destUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    resolver.openOutputStream(destUri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(destUri, values, null, null)
                    true
                }.getOrDefault(false)
            } else {
                // Share sheet fallback on Android 7.0 - 9 without requiring WRITE_EXTERNAL_STORAGE
                withContext(Dispatchers.Main) {
                    shareFileViaProvider(sourceFile, "image/jpeg")
                }
                true
            }
        }

    suspend fun saveCachedVideoToGallery(
        cacheKey: String,
        fileName: String?,
        mimeType: String?,
        id: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        val resolvedName = effectiveDocumentFileName(fileName, mimeType ?: "video/mp4", id)
        val sourceFile = getCachedDocumentFileIfExists(cacheKey, resolvedName) ?: return@withContext false
        val safeMime = mimeType?.takeIf { it.startsWith("video/", ignoreCase = true) } ?: "video/mp4"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "AFgram_$resolvedName")
                    put(MediaStore.Video.Media.MIME_TYPE, safeMime)
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AFgram")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                resolver.openOutputStream(destUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(destUri, values, null, null)
                true
            }.getOrDefault(false)
        } else {
            withContext(Dispatchers.Main) {
                shareFileViaProvider(sourceFile, safeMime)
            }
            true
        }
    }

    fun openFileViaProvider(file: File, mimeType: String?) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val safeMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, safeMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(viewIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            shareFileViaProvider(file, safeMime)
        }
    }

    private fun shareFileViaProvider(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, file.name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun clearMemory() {
        memoryPhotos.evictAll()
        blurredThumbs.evictAll()
        tgsJsonCache.evictAll()
    }

    suspend fun computeCacheBreakdown(): com.example.ui.settings.MediaCacheBreakdown =
        withContext(Dispatchers.IO) {
            var photos = 0L
            var videos = 0L
            var files = 0L
            var voice = 0L
            var other = 0L

            cacheDir.listFiles()?.forEach { f ->
                if (f.isFile) {
                    val len = f.length().coerceAtLeast(0L)
                    when (f.extension.lowercase(Locale.US)) {
                        "jpg", "jpeg", "png", "webp" -> photos += len
                        "mp4", "mov", "mkv", "webm", "gif" -> videos += len
                        "ogg", "opus", "m4a", "mp3", "wav", "aac" -> voice += len
                        else -> files += len
                    }
                }
            }
            val avatarsDir = File(context.cacheDir, "afgram_avatars")
            avatarsDir.listFiles()?.forEach { f ->
                if (f.isFile) other += f.length().coerceAtLeast(0L)
            }
            com.example.ui.settings.MediaCacheBreakdown(
                photosBytes = photos,
                videosBytes = videos,
                filesBytes = files,
                voiceBytes = voice,
                otherBytes = other,
            )
        }

    suspend fun clearAllDiskCache() = withContext(Dispatchers.IO) {
        clearMemory()
        cacheDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        val avatarsDir = File(context.cacheDir, "afgram_avatars")
        avatarsDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    }

    suspend fun saveCustomWallpaper(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val wallDir = File(context.filesDir, "afgram_wallpapers").apply {
                if (!exists()) mkdirs()
            }
            val outFile = File(wallDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
            wallDir.listFiles()?.filter { it.name != outFile.name }?.forEach { it.delete() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sample > 1920) sample *= 2
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching null
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            bmp.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun loadWallpaperBitmap(path: String, blurred: Boolean): Bitmap? =
        withContext(Dispatchers.IO) {
            val cacheKey = "wp_${path.hashCode()}_$blurred"
            memoryPhotos.get(cacheKey)?.let { return@withContext it }
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return@withContext null
            val raw = runCatching {
                decodeSampledFile(file, if (blurred) 280 else 1440)
            }.getOrNull() ?: return@withContext null
            val result = if (blurred) {
                fastBoxBlur(raw, radius = 8).also { if (it !== raw) raw.recycle() }
            } else {
                raw
            }
            memoryPhotos.put(cacheKey, result)
            result
        }

    suspend fun writeCroppedBitmapTempFile(bitmap: Bitmap): File? = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveSafeFile("avatar_crop_${UUID.randomUUID()}", "jpg") ?: return@runCatching null
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            file
        }.getOrNull()
    }

    private fun resolveSafeFile(safeKey: String, ext: String): File? {
        val cleanExt = ext.replace(Regex("[^a-zA-Z0-9]"), "").take(10).ifBlank { "bin" }
        val candidate = File(cacheDir, "${sanitizeKey(safeKey)}.$cleanExt")
        val rootCanonical = cacheDir.canonicalPath
        val fileCanonical = candidate.canonicalPath
        return if (fileCanonical.startsWith("$rootCanonical${File.separator}")) candidate else null
    }

    private fun decodeSampledFile(file: File, maxDimPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / sample > maxDimPx * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 2 || h <= 2 || radius <= 0) return src
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val div = radius * 2 + 1

        // Horizontal pass
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                var r = 0
                var g = 0
                var b = 0
                for (dx in -radius..radius) {
                    val sx = (x + dx).coerceIn(0, w - 1)
                    val p = pixels[rowOffset + sx]
                    r += (p ushr 16) and 0xFF
                    g += (p ushr 8) and 0xFF
                    b += p and 0xFF
                }
                temp[rowOffset + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
            }
        }
        // Vertical pass
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0
                var g = 0
                var b = 0
                for (dy in -radius..radius) {
                    val sy = (y + dy).coerceIn(0, h - 1)
                    val p = temp[sy * w + x]
                    r += (p ushr 16) and 0xFF
                    g += (p ushr 8) and 0xFF
                    b += p and 0xFF
                }
                pixels[y * w + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun safeExtension(fileName: String?): String =
        fileName?.substringAfterLast('.', "")
            ?.lowercase(Locale.US)
            ?.replace(Regex("[^a-z0-9]"), "")
            ?.take(10)
            ?.ifBlank { "bin" }
            ?: "bin"

    private fun sanitizeKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(88)

    companion object {
        private const val MAX_MEMORY_ENTRIES = 60
        private const val COMPRESS_MAX_DIM_PX = 1280
    }
}
