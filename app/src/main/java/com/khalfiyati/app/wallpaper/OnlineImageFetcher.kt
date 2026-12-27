package com.khalfiyati.app.wallpaper

import com.khalfiyati.app.data.WallpaperStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class PresetOnlineSource(
    val title: String,
    val subtitle: String,
    val url: String,
    val isApi: Boolean = false,
    val jsonField: String? = null,
    val isDefaultStarter: Boolean = false
)

object OnlinePresets {
    val SUGGESTIONS = listOf(
        PresetOnlineSource(
            title = "صورة عالية الدقة للهاتف (Picsum 1080×2400)",
            subtitle = "مقاس طولي مثالي لشاشات الموبايل الحديثة — تتجدد كل مرة",
            url = "https://picsum.photos/1080/2400",
            isApi = false,
            isDefaultStarter = true
        ),
        PresetOnlineSource(
            title = "صورة عشوائية عالية الدقة (Picsum 1080×1920)",
            subtitle = "تتغير كل مرة تلقائياً بدقة 1080×1920",
            url = "https://picsum.photos/1080/1920",
            isApi = false
        ),
        PresetOnlineSource(
            title = "طبيعة ومنتجات مختارة (Picsum Blur خفيف)",
            subtitle = "خلفية ناعمة ومريحة لأيقونات الشاشة",
            url = "https://picsum.photos/1080/2400?blur=2",
            isApi = false
        ),
        PresetOnlineSource(
            title = "تباين أبيض وأسود (Picsum Monochrome)",
            subtitle = "خلفية كلاسيكية أنيقة تتجدد في كل مرة",
            url = "https://picsum.photos/1080/2400?grayscale",
            isApi = false
        ),
        PresetOnlineSource(
            title = "صورة من قائمة Picsum API (JSON)",
            subtitle = "مثال لاستخدام JSON API وتحديد حقل download_url",
            url = "https://picsum.photos/v2/list?page=1&limit=30",
            isApi = true,
            jsonField = "download_url"
        )
    )

    fun defaultStarter(): PresetOnlineSource =
        SUGGESTIONS.firstOrNull { it.isDefaultStarter } ?: SUGGESTIONS.first()
}

class OnlineImageFetcher(
    private val storage: WallpaperStorage,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun downloadToFile(
        url: String,
        isApi: Boolean = false,
        jsonFieldPath: String? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("https://", ignoreCase = true)) {
                "يرجى استخدام رابط آمن يبدأ بـ https://"
            }

            val resolvedImageUrl = if (isApi) {
                resolveImageUrlFromApi(trimmed, jsonFieldPath)
            } else {
                // Check if URL directly returns JSON even if user didn't flip the API toggle.
                trimmed
            }

            downloadBinaryImage(resolvedImageUrl, allowJsonAutoFallback = !isApi, jsonFieldPath = jsonFieldPath)
        }
    }

    private fun resolveImageUrlFromApi(apiUrl: String, jsonFieldPath: String?): String {
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/json, image/*")
            .header("User-Agent", "Khalfiyati-Android/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("فشل الاتصال بالـ API (رمز ${response.code})")
            }
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (contentType.startsWith("image/")) {
                return response.request.url.toString()
            }
            val bodyStr = response.body?.string().orEmpty()
            return extractImageUrlFromJson(bodyStr, jsonFieldPath)
                ?: error("لم يُعثر على رابط صورة داخل استجابة JSON")
        }
    }

    private fun downloadBinaryImage(
        imageUrl: String,
        allowJsonAutoFallback: Boolean,
        jsonFieldPath: String?
    ): File {
        val request = Request.Builder()
            .url(imageUrl)
            .header("Accept", "image/*, application/json")
            .header("User-Agent", "Khalfiyati-Android/1.0")
            .build()

        var nestedJsonUrl: String? = null
        val downloadedFile: File? = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("فشل تحميل الصورة (رمز ${response.code})")
            }

            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val body = response.body ?: error("الاستجابة فارغة")

            if (contentType.contains("application/json") && allowJsonAutoFallback) {
                val jsonText = body.string()
                nestedJsonUrl = extractImageUrlFromJson(jsonText, jsonFieldPath)
                    ?: error("الرابط يعيد JSON بدون رابط صورة واضح")
                null
            } else {
                val extension = when {
                    contentType.contains("png") -> "png"
                    contentType.contains("webp") -> "webp"
                    else -> "jpg"
                }

                val target = storage.newOnlineCacheFile(extension)
                body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                if (!target.exists() || target.length() < 512L) {
                    target.delete()
                    error("الملف المحمّل غير صالح كصورة")
                }

                target
            }
        }

        if (downloadedFile != null) return downloadedFile
        val nextUrl = nestedJsonUrl ?: error("تعذّر استخراج رابط الصورة")
        return downloadBinaryImage(nextUrl, allowJsonAutoFallback = false, jsonFieldPath = jsonFieldPath)
    }

    companion object {
        private val COMMON_URL_KEYS = listOf(
            "urls.full",
            "urls.regular",
            "download_url",
            "image_url",
            "imageUrl",
            "url",
            "image",
            "src.portrait",
            "src.original",
            "src.large2x",
            "hdurl"
        )

        fun extractImageUrlFromJson(jsonText: String, preferredPath: String? = null): String? {
            val trimmed = jsonText.trim()
            if (trimmed.isEmpty()) return null

            val rootObject: JSONObject = when {
                trimmed.startsWith("[") -> {
                    val arr = JSONArray(trimmed)
                    if (arr.length() == 0) return null
                    val index = (System.currentTimeMillis() / 1000L % arr.length()).toInt()
                    arr.optJSONObject(index) ?: arr.optJSONObject(0) ?: return null
                }
                trimmed.startsWith("{") -> JSONObject(trimmed)
                else -> return null
            }

            val candidates = buildList {
                if (!preferredPath.isNullOrBlank()) add(preferredPath.trim())
                addAll(COMMON_URL_KEYS)
            }

            for (path in candidates) {
                val value = resolveDotPath(rootObject, path)
                if (!value.isNullOrBlank() && value.startsWith("https://", ignoreCase = true)) {
                    return value
                }
            }

            // Fallback: check common wrapper arrays (e.g. Unsplash "results", Pexels "photos", "data")
            for (arrayKey in listOf("results", "photos", "data", "items", "images")) {
                val arr = rootObject.optJSONArray(arrayKey)
                if (arr != null && arr.length() > 0) {
                    val pick = arr.optJSONObject((System.currentTimeMillis() % arr.length()).toInt())
                        ?: arr.optJSONObject(0)
                    if (pick != null) {
                        val nested = extractImageUrlFromJson(pick.toString(), preferredPath)
                        if (nested != null) return nested
                    }
                }
            }

            return null
        }

        private fun resolveDotPath(obj: JSONObject, path: String): String? {
            val parts = path.split(".")
            var current: Any? = obj
            for (part in parts) {
                current = when (current) {
                    is JSONObject -> current.opt(part)
                    is JSONArray -> part.toIntOrNull()?.let { idx -> current.opt(idx) }
                    else -> null
                } ?: return null
            }
            return current as? String
        }
    }
}
