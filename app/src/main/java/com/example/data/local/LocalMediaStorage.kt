package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object LocalMediaStorage {

    private const val DIR_TIMELINE = "timeline_photos"
    private const val DIR_LEGACY_IDEAS = "idea_images"
    private const val DIR_BACKGROUNDS = "backgrounds"

    fun parsePhotoRefs(photoPathsJson: String?, legacyImageUri: String?): List<String> {
        val result = LinkedHashSet<String>()
        if (!photoPathsJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(photoPathsJson)
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) result += item
                }
            }
        }
        val legacy = legacyImageUri?.trim().orEmpty()
        if (legacy.isNotEmpty()) {
            result += legacy
        }
        return result.toList()
    }

    fun encodePhotoRefs(refs: List<String>): String {
        val arr = JSONArray()
        refs.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { arr.put(it) }
        return arr.toString()
    }

    fun saveTimelinePhoto(context: Context, sourceUri: Uri): String? {
        return saveScaledImage(
            context = context,
            sourceUri = sourceUri,
            subDir = DIR_TIMELINE,
            prefix = "tl",
            maxLongEdge = 1600,
            quality = 86
        )
    }

    fun saveBackgroundPhoto(context: Context, sourceUri: Uri, tag: String): String? {
        val safeTag = tag.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "custom" }
        val newRel = saveScaledImage(
            context = context,
            sourceUri = sourceUri,
            subDir = DIR_BACKGROUNDS,
            prefix = "bg_$safeTag",
            maxLongEdge = 1920,
            quality = 88
        ) ?: return null

        // Remove older saved files with the same background tag so cache doesn't grow indefinitely
        val dir = File(context.filesDir, DIR_BACKGROUNDS)
        val newName = newRel.substringAfterLast('/')
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith("bg_${safeTag}_") && file.name != newName) {
                runCatching { file.delete() }
            }
        }
        return newRel
    }

    private fun saveScaledImage(
        context: Context,
        sourceUri: Uri,
        subDir: String,
        prefix: String,
        maxLongEdge: Int,
        quality: Int
    ): String? {
        return runCatching {
            val cr = context.contentResolver

            val orientation = cr.openInputStream(sourceUri)?.use { input ->
                runCatching {
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: return null

            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) {
                // Fallback stream copy for non-standard formats
                val dir = File(context.filesDir, subDir).apply { if (!exists()) mkdirs() }
                val fileName = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
                val dest = File(dir, fileName)
                cr.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                } ?: return null
                return "$subDir/$fileName"
            }

            var sampleSize = 1
            val longest = maxOf(rawW, rawH)
            while (longest / (sampleSize * 2) >= maxLongEdge) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bitmap = cr.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return null

            bitmap = applyExifAndResize(bitmap, orientation, maxLongEdge)

            val dir = File(context.filesDir, subDir).apply { if (!exists()) mkdirs() }
            val fileName = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            bitmap.recycle()
            "$subDir/$fileName"
        }.getOrNull()
    }

    private fun applyExifAndResize(src: Bitmap, orientation: Int, maxLongEdge: Int): Bitmap {
        val matrix = Matrix()
        var transformed = false
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> {
                matrix.postRotate(90f)
                transformed = true
            }
            ExifInterface.ORIENTATION_ROTATE_180 -> {
                matrix.postRotate(180f)
                transformed = true
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> {
                matrix.postRotate(270f)
                transformed = true
            }
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                matrix.preScale(-1f, 1f)
                transformed = true
            }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.preScale(1f, -1f)
                transformed = true
            }
        }

        var current = if (transformed) {
            val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            if (rotated !== src) src.recycle()
            rotated
        } else {
            src
        }

        val maxSide = maxOf(current.width, current.height)
        if (maxSide > maxLongEdge) {
            val ratio = maxLongEdge.toFloat() / maxSide.toFloat()
            val targetW = (current.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (current.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(current, targetW, targetH, true)
            if (scaled !== current) current.recycle()
            current = scaled
        }
        return current
    }

    fun resolveStoredFile(context: Context, storedRef: String?): File? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("file://")) {
            val path = Uri.parse(raw).path ?: return null
            val candidate = File(path)
            return candidate.takeIf { it.exists() && isInsideAppFiles(context, it) }
                ?: resolveByKnownSubdir(context, candidate.parentFile?.name, candidate.name)
        }
        if (raw.startsWith("content://")) {
            return null
        }
        val rel = sanitizeBackupRelativePath(raw)
        if (rel != null) {
            val f = File(context.filesDir, rel)
            if (f.exists()) return f
        }
        val direct = File(raw)
        if (direct.isAbsolute && direct.exists() && isInsideAppFiles(context, direct)) {
            return direct
        }
        return null
    }

    private fun resolveByKnownSubdir(context: Context, parentName: String?, fileName: String): File? {
        if (fileName.isBlank()) return null
        val sub = when (parentName) {
            DIR_TIMELINE, DIR_LEGACY_IDEAS, DIR_BACKGROUNDS -> parentName
            else -> return null
        }
        val candidate = File(File(context.filesDir, sub), File(fileName).name)
        return candidate.takeIf { it.exists() }
    }

    private fun isInsideAppFiles(context: Context, file: File): Boolean {
        return runCatching {
            val root = context.filesDir.canonicalPath
            file.canonicalPath.startsWith(root)
        }.getOrDefault(false)
    }

    fun toCoilModel(context: Context, storedRef: String?): Any? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return resolveStoredFile(context, raw) ?: raw
    }

    fun toShareUri(context: Context, storedRef: String?): Uri? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val localFile = resolveStoredFile(context, raw)
        if (localFile != null && localFile.exists()) {
            return runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
            }.getOrNull()
        }
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    fun sanitizeBackupRelativePath(rawPath: String?): String? {
        val clean = rawPath?.trim()?.replace('\\', '/')?.trimStart('/') ?: return null
        if (clean.isEmpty() || clean.contains("..")) return null
        val fileName = clean.substringAfterLast('/')
        if (fileName.isBlank() || fileName.contains('/')) return null
        val subDir = when {
            clean.startsWith("$DIR_TIMELINE/") -> DIR_TIMELINE
            clean.startsWith("$DIR_LEGACY_IDEAS/") -> DIR_LEGACY_IDEAS
            clean.startsWith("$DIR_BACKGROUNDS/") -> DIR_BACKGROUNDS
            else -> return null
        }
        return "$subDir/$fileName"
    }

    fun toExportRelativePath(context: Context, storedRef: String?): String? {
        val raw = storedRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        sanitizeBackupRelativePath(raw)?.let { rel ->
            if (File(context.filesDir, rel).exists()) return rel
        }
        val file = resolveStoredFile(context, raw) ?: return null
        val filesRoot = context.filesDir.canonicalPath.trimEnd(File.separatorChar) + File.separatorChar
        val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return null
        if (!canonical.startsWith(filesRoot)) return null
        val rel = canonical.removePrefix(filesRoot).replace(File.separatorChar, '/')
        return sanitizeBackupRelativePath(rel)
    }

    fun normalizeRestoredRef(context: Context, rawRef: String?): String? {
        val raw = rawRef?.trim().orEmpty()
        if (raw.isEmpty()) return null
        sanitizeBackupRelativePath(raw)?.let { return it }
        if (raw.startsWith("file://")) {
            val f = Uri.parse(raw).path?.let { File(it) }
            val sub = f?.parentFile?.name
            val name = f?.name
            if (!name.isNullOrBlank() && (sub == DIR_TIMELINE || sub == DIR_LEGACY_IDEAS || sub == DIR_BACKGROUNDS)) {
                return "$sub/$name"
            }
        }
        return raw
    }

    fun cleanupOrphanedTimelinePhotos(context: Context, allIdeas: List<IdeaEntity>) {
        runCatching {
            val activeFiles = HashSet<String>()
            allIdeas.forEach { idea ->
                parsePhotoRefs(idea.photoPathsJson, idea.imageUri).forEach { ref ->
                    resolveStoredFile(context, ref)?.let { file ->
                        activeFiles += file.canonicalPath
                    }
                }
            }
            listOf(DIR_TIMELINE, DIR_LEGACY_IDEAS).forEach { dirName ->
                val dir = File(context.filesDir, dirName)
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.canonicalPath !in activeFiles) {
                        file.delete()
                    }
                }
            }
        }
    }
}
