package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Local scoped storage manager for generated 3D character portraits, scene frames,
 * Hindi narration WAVs, and exported MP4 videos. Never requires broad storage permissions.
 */
class StoryMediaStore(private val context: Context) {

    private fun projectDir(projectId: String): File {
        val safeId = projectId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }
        return File(context.filesDir, "projects/$safeId").also { it.mkdirs() }
    }

    fun exportsDir(): File = File(context.filesDir, "exports").also { it.mkdirs() }

    fun audioCacheDir(projectId: String): File =
        File(projectDir(projectId), "audio").also { it.mkdirs() }

    fun getFile(projectId: String, fileName: String): File? {
        if (fileName.isBlank()) return null
        val file = File(projectDir(projectId), fileName)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun getExportFile(fileName: String): File? {
        if (fileName.isBlank()) return null
        val file = File(exportsDir(), fileName)
        return if (file.exists() && file.length() > 0L) file else null
    }

    suspend fun saveBitmap(
        projectId: String,
        fileName: String,
        bitmap: Bitmap,
        quality: Int = 92
    ): File = withContext(Dispatchers.IO) {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9_.-]"), "_")
        val file = File(projectDir(projectId), safeName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        file
    }

    suspend fun loadBitmap(
        projectId: String,
        fileName: String,
        maxDimension: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = getFile(projectId, fileName) ?: return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteProjectMedia(projectId: String) = withContext(Dispatchers.IO) {
        val dir = projectDir(projectId)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }
}
