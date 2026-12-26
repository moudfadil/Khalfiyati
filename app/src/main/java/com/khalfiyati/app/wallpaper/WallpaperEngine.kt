package com.khalfiyati.app.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import com.khalfiyati.app.data.WallpaperStorage
import com.khalfiyati.app.data.local.HistoryDao
import com.khalfiyati.app.data.local.HistoryEntity
import com.khalfiyati.app.data.local.WallpaperEntity
import com.khalfiyati.app.data.preferences.SettingsRepository
import com.khalfiyati.app.domain.model.ScaleMode
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.domain.model.WallpaperSourceType
import com.khalfiyati.app.scheduler.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

class WallpaperEngine(
    private val context: Context,
    private val storage: WallpaperStorage,
    private val fetcher: OnlineImageFetcher,
    private val historyDao: HistoryDao,
    private val settingsRepository: SettingsRepository
) {

    suspend fun applyWallpaperEntity(
        wallpaper: WallpaperEntity,
        targetOverride: TargetScreen? = null,
        triggerLabel: String = "تطبيق يدوي"
    ): Result<String> {
        val target = targetOverride ?: wallpaper.targetEnum()
        return when (wallpaper.sourceEnum()) {
            WallpaperSourceType.LOCAL -> applyLocalFile(
                filePath = wallpaper.pathOrUrl,
                title = wallpaper.title,
                target = target,
                sourceSummary = "$triggerLabel • من الجهاز"
            )
            WallpaperSourceType.ONLINE_URL -> applyOnlineUrl(
                url = wallpaper.pathOrUrl,
                title = wallpaper.title,
                target = target,
                isApi = false,
                jsonField = null,
                sourceSummary = "$triggerLabel • رابط أونلاين"
            )
            WallpaperSourceType.ONLINE_API -> applyOnlineUrl(
                url = wallpaper.pathOrUrl,
                title = wallpaper.title,
                target = target,
                isApi = true,
                jsonField = wallpaper.apiJsonField,
                sourceSummary = "$triggerLabel • API أونلاين"
            )
        }
    }

    suspend fun applyOnlineUrl(
        url: String,
        title: String,
        target: TargetScreen,
        isApi: Boolean = false,
        jsonField: String? = null,
        sourceSummary: String = "رابط أونلاين"
    ): Result<String> = withContext(Dispatchers.IO) {
        val downloadResult = fetcher.downloadToFile(url = url, isApi = isApi, jsonFieldPath = jsonField)
        downloadResult.fold(
            onSuccess = { cachedFile ->
                applyLocalFile(
                    filePath = cachedFile.absolutePath,
                    title = title,
                    target = target,
                    sourceSummary = sourceSummary,
                    previewPathOverride = cachedFile.absolutePath
                )
            },
            onFailure = { error ->
                val message = error.message ?: "تعذّر تحميل الصورة من الإنترنت"
                recordFailure(title, target, sourceSummary, message)
                Result.failure(error)
            }
        )
    }

    suspend fun applyLocalFile(
        filePath: String,
        title: String,
        target: TargetScreen,
        sourceSummary: String = "من الجهاز",
        previewPathOverride: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            require(file.exists() && file.length() > 0L) {
                "ملف الصورة غير موجود على الجهاز"
            }

            val settings = settingsRepository.getSnapshot()
            val (screenW, screenH) = getTargetScreenSize()
            val rawBitmap = decodeSampledBitmap(file.absolutePath, screenW, screenH)
                ?: error("تعذّر فك ترميز الصورة")

            val finalBitmap = scaleBitmapForScreen(rawBitmap, screenW, screenH, settings.scaleMode)
            if (finalBitmap !== rawBitmap) {
                rawBitmap.recycle()
            }

            try {
                val manager = WallpaperManager.getInstance(context)
                manager.setBitmap(finalBitmap, null, true, target.toWallpaperFlags())
            } finally {
                finalBitmap.recycle()
            }

            val previewPath = previewPathOverride ?: file.absolutePath
            settingsRepository.recordLastApplied(title, previewPath, target)
            historyDao.insert(
                HistoryEntity(
                    title = title,
                    targetScreen = target.name,
                    sourceSummary = sourceSummary,
                    success = true,
                    message = "تم التطبيق على ${target.labelAr}"
                )
            )
            if (settings.notifyOnChange) {
                NotificationHelper.showUpdateNotification(
                    context = context,
                    title = "تم تغيير الخلفية ✨",
                    message = "$title • ${target.labelAr}"
                )
            }
            "تم تطبيق \"$title\" على ${target.labelAr}"
        }.onFailure { error ->
            val msg = error.message ?: "حدث خطأ أثناء تغيير الخلفية"
            recordFailure(title, target, sourceSummary, msg)
        }
    }

    private suspend fun recordFailure(
        title: String,
        target: TargetScreen,
        sourceSummary: String,
        message: String
    ) {
        historyDao.insert(
            HistoryEntity(
                title = title,
                targetScreen = target.name,
                sourceSummary = sourceSummary,
                success = false,
                message = message
            )
        )
        val settings = settingsRepository.getSnapshot()
        if (settings.notifyOnChange) {
            NotificationHelper.showUpdateNotification(
                context = context,
                title = "تعذّر تغيير الخلفية",
                message = "$title: $message",
                isError = true
            )
        }
    }

    private fun getTargetScreenSize(): Pair<Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            Pair(bounds.width().coerceAtLeast(720), bounds.height().coerceAtLeast(1280))
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            Pair(metrics.widthPixels.coerceAtLeast(720), metrics.heightPixels.coerceAtLeast(1280))
        }
    }

    private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(boundsOpts, reqWidth, reqHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height, width) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleBitmapForScreen(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        mode: ScaleMode
    ): Bitmap {
        if (source.width == targetW && source.height == targetH) return source

        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.BLACK)

        val scaleX = targetW.toFloat() / source.width.toFloat()
        val scaleY = targetH.toFloat() / source.height.toFloat()
        val scale = when (mode) {
            ScaleMode.CENTER_CROP -> max(scaleX, scaleY)
            ScaleMode.FIT_CENTER -> min(scaleX, scaleY)
        }

        val dx = (targetW - source.width * scale) / 2f
        val dy = (targetH - source.height * scale) / 2f

        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }
}
