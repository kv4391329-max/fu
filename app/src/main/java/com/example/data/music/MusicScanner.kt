package com.example.data.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.data.local.AudioTrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class MusicScanStatus(
    val hasMediaPermission: Boolean,
    val safFolderCount: Int,
    val scannedCount: Int
)

class MusicScanner(private val context: Context) {

    fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scanAllSources(
        safTreeUris: Set<String>,
        existingByUri: Map<String, AudioTrackEntity> = emptyMap()
    ): Pair<List<AudioTrackEntity>, MusicScanStatus> =
        withContext(Dispatchers.IO) {
            val resultMap = LinkedHashMap<String, AudioTrackEntity>()
            val hasPerm = hasAudioPermission()

            if (hasPerm) {
                scanMediaStore(resultMap, existingByUri)
            }

            safTreeUris.forEach { treeUriStr ->
                runCatching {
                    val treeUri = Uri.parse(treeUriStr)
                    scanSafTree(treeUri, resultMap, existingByUri)
                }
            }

            val list = resultMap.values.sortedBy { it.title.lowercase() }
            list to MusicScanStatus(
                hasMediaPermission = hasPerm,
                safFolderCount = safTreeUris.size,
                scannedCount = list.size
            )
        }

    private fun scanMediaStore(
        out: MutableMap<String, AudioTrackEntity>,
        existingByUri: Map<String, AudioTrackEntity>
    ) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.IS_MUSIC
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 3000"
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val duration = cursor.getLong(durCol)

                val fallbackTitle = cursor.getString(titleCol).orEmpty().ifBlank { "Без названия" }
                val fallbackArtist = cursor.getString(artistCol).orEmpty().let {
                    if (it == "<unknown>" || it.isBlank()) "Неизвестный исполнитель" else it
                }
                val fallbackAlbum = cursor.getString(albumCol).orEmpty()

                val cached = existingByUri[contentUri.toString()]
                val cacheValid = cached != null &&
                    cached.durationMs > 0L &&
                    (cached.artCachePath == null || File(cached.artCachePath).exists())
                val track = if (cacheValid) {
                    cached
                } else {
                    extractMetadataAndCacheArt(
                        uri = contentUri,
                        fallbackTitle = fallbackTitle,
                        fallbackArtist = fallbackArtist,
                        fallbackAlbum = fallbackAlbum,
                        fallbackDurationMs = duration
                    )
                }
                if (track.durationMs >= 1000L || duration == 0L) {
                    out[track.uri] = track
                }
            }
        }
    }

    private fun scanSafTree(
        treeUri: Uri,
        out: MutableMap<String, AudioTrackEntity>,
        existingByUri: Map<String, AudioTrackEntity>
    ) {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<String>()
        queue.add(rootDocId)
        var guard = 0

        while (queue.isNotEmpty() && guard < 300) {
            guard++
            val parentDocId = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx)
                    val name = cursor.getString(nameIdx) ?: "track"
                    val mime = cursor.getString(mimeIdx) ?: ""

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        queue.add(docId)
                    } else if (mime.startsWith("audio/") || isAudioExtension(name)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val cached = existingByUri[docUri.toString()]
                        val cacheValid = cached != null &&
                            cached.durationMs > 0L &&
                            (cached.artCachePath == null || File(cached.artCachePath).exists())
                        val track = if (cacheValid) {
                            cached
                        } else {
                            val cleanName = name.substringBeforeLast('.')
                            extractMetadataAndCacheArt(
                                uri = docUri,
                                fallbackTitle = cleanName.ifBlank { "Без названия" },
                                fallbackArtist = "Неизвестный исполнитель",
                                fallbackAlbum = "",
                                fallbackDurationMs = 0L
                            )
                        }
                        out[track.uri] = track
                    }
                }
            }
        }
    }

    private fun extractMetadataAndCacheArt(
        uri: Uri,
        fallbackTitle: String,
        fallbackArtist: String,
        fallbackAlbum: String,
        fallbackDurationMs: Long
    ): AudioTrackEntity {
        val uriString = uri.toString()
        val retriever = MediaMetadataRetriever()
        var title = fallbackTitle
        var artist = fallbackArtist
        var album = fallbackAlbum
        var duration = fallbackDurationMs
        var artPath: String? = getCachedArtFile(uriString).takeIf { it.exists() }?.absolutePath

        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it.trim() }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it.trim() }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it.trim() }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { if (it > 0L) duration = it }

            if (artPath == null) {
                val pic = retriever.embeddedPicture
                if (pic != null && pic.isNotEmpty()) {
                    artPath = saveThumbnail(uriString, pic)
                }
            }
        } catch (_: Exception) {
            // Keep fallbacks cleanly if file is unreadable
        } finally {
            runCatching { retriever.release() }
        }

        return AudioTrackEntity(
            uri = uriString,
            title = title,
            artist = artist,
            album = album,
            durationMs = duration,
            artCachePath = artPath
        )
    }

    private fun getCachedArtFile(uriString: String): File {
        val dir = File(context.cacheDir, "album_art").apply { if (!exists()) mkdirs() }
        val hash = MessageDigest.getInstance("SHA-1")
            .digest(uriString.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.jpg")
    }

    private fun saveThumbnail(uriString: String, rawBytes: ByteArray): String? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            val maxDim = maxOf(opts.outWidth, opts.outHeight)
            val sampleSize = if (maxDim > 256) (maxDim / 256).coerceAtLeast(1) else 1
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
            val outFile = getCachedArtFile(uriString)
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            bmp.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    private fun isAudioExtension(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".mp3") || lower.endsWith(".flac") ||
            lower.endsWith(".m4a") || lower.endsWith(".wav") ||
            lower.endsWith(".ogg") || lower.endsWith(".aac") ||
            lower.endsWith(".opus")
    }
}
