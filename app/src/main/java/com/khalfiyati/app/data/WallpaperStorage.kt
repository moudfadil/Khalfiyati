package com.khalfiyati.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class ImportedImage(
    val localPath: String,
    val displayName: String
)

class WallpaperStorage(private val context: Context) {

    private val wallpapersDir: File by lazy {
        File(context.filesDir, "wallpapers").apply { mkdirs() }
    }

    private val onlineCacheDir: File by lazy {
        File(context.filesDir, "online_cache").apply { mkdirs() }
    }

    suspend fun importFromUri(uri: Uri): Result<ImportedImage> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val originalName = queryDisplayName(uri) ?: "صورة_${System.currentTimeMillis() % 10000}"
            val ext = guessExtension(resolver.getType(uri))
            val targetFile = File(wallpapersDir, "wp_${UUID.randomUUID()}.$ext")

            resolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("تعذّر قراءة الصورة المختارة")

            if (!targetFile.exists() || targetFile.length() == 0L) {
                targetFile.delete()
                error("الصورة فارغة أو غير صالحة")
            }

            ImportedImage(
                localPath = targetFile.absolutePath,
                displayName = originalName.substringBeforeLast('.')
                    .ifBlank { "صورة من الجهاز" }
            )
        }
    }

    fun newOnlineCacheFile(extension: String = "jpg"): File {
        cleanupOldCache()
        return File(onlineCacheDir, "online_${System.currentTimeMillis()}.$extension")
    }

    fun deleteIfOwnedLocalFile(path: String) {
        runCatching {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(wallpapersDir.canonicalPath)) {
                file.delete()
            }
        }
    }

    private fun cleanupOldCache(maxKeep: Int = 10) {
        val files = onlineCacheDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > maxKeep) {
            files.drop(maxKeep).forEach { runCatching { it.delete() } }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun guessExtension(mimeType: String?): String = when (mimeType?.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "jpg"
    }
}
