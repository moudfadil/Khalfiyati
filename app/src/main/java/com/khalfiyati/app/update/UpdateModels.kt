package com.khalfiyati.app.update

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val fileSizeBytes: Long = 0L,
    val publishedAt: String = ""
) {
    fun formattedSize(): String {
        if (fileSizeBytes <= 0L) return ""
        val mb = fileSizeBytes.toDouble() / (1024.0 * 1024.0)
        return "%.1f MB".format(mb)
    }
}

sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersionName: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object VersionParser {

    /**
     * Parses our lightweight version.json published with every GitHub Release.
     */
    fun parseVersionJson(jsonText: String): UpdateInfo? {
        return runCatching {
            val obj = MiniJson.parse(jsonText) as? Map<*, *> ?: return null
            val code = (obj["versionCode"] as? Number)?.toInt() ?: 0
            val name = (obj["versionName"] as? String)?.trim().orEmpty()
            val url = (obj["apkUrl"] as? String)?.trim().orEmpty()
            if (name.isEmpty() || !url.startsWith("https://", ignoreCase = true)) return null
            UpdateInfo(
                versionCode = code,
                versionName = name.removePrefix("v").removePrefix("V"),
                notes = (obj["notes"] as? String)?.trim().takeUnless { it.isNullOrBlank() }
                    ?: "تحسينات وإصلاحات جديدة.",
                apkUrl = url,
                fileSizeBytes = (obj["fileSizeBytes"] as? Number)?.toLong() ?: 0L,
                publishedAt = (obj["publishedAt"] as? String)?.trim().orEmpty()
            )
        }.getOrNull()
    }

    /**
     * Parses the standard GitHub Releases REST API response (/releases/latest).
     */
    fun parseGitHubReleaseJson(jsonText: String): UpdateInfo? {
        return runCatching {
            val obj = MiniJson.parse(jsonText) as? Map<*, *> ?: return null
            val tagName = (obj["tag_name"] as? String)?.trim().orEmpty()
            val body = (obj["body"] as? String)?.trim().orEmpty()
            val publishedAt = (obj["published_at"] as? String)?.trim().orEmpty()
            val assets = obj["assets"] as? List<*> ?: return null

            var apkUrl: String? = null
            var apkSize = 0L
            for (rawAsset in assets) {
                val asset = rawAsset as? Map<*, *> ?: continue
                val assetName = (asset["name"] as? String)?.lowercase().orEmpty()
                if (assetName.endsWith(".apk")) {
                    apkUrl = (asset["browser_download_url"] as? String)?.trim()
                    apkSize = (asset["size"] as? Number)?.toLong() ?: 0L
                    break
                }
            }
            val finalUrl = apkUrl ?: return null
            if (!finalUrl.startsWith("https://", ignoreCase = true)) return null

            val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()
            val parsedCode = extractVersionCodeFromBody(body) ?: 0

            UpdateInfo(
                versionCode = parsedCode,
                versionName = cleanVersion.ifBlank { "0.0.0" },
                notes = body.ifBlank { "إصدار جديد متاح للتحميل." },
                apkUrl = finalUrl,
                fileSizeBytes = apkSize,
                publishedAt = publishedAt
            )
        }.getOrNull()
    }

    fun isNewer(
        remote: UpdateInfo,
        currentVersionCode: Int,
        currentVersionName: String
    ): Boolean {
        if (remote.versionCode > 0 && currentVersionCode > 0) {
            if (remote.versionCode > currentVersionCode) return true
            if (remote.versionCode < currentVersionCode) return false
        }
        return compareSemver(remote.versionName, currentVersionName) > 0
    }

    fun compareSemver(a: String, b: String): Int {
        val partsA = a.removePrefix("v").removePrefix("V")
            .substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val partsB = b.removePrefix("v").removePrefix("V")
            .substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun extractVersionCodeFromBody(body: String): Int? {
        val regex = Regex("""versionCode\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }
}

/**
 * Tiny pure-Kotlin JSON parser so VersionParser works identically on Android runtime
 * and plain JVM unit tests without stub org.json errors or extra dependencies.
 */
internal object MiniJson {
    fun parse(input: String): Any? = Parser(input).parseValue()

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected EOF")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> expect("true", true)
                'f' -> expect("false", false)
                'n' -> expect("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (pos >= src.length || src[pos] != ':') error("Expected ':'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos >= src.length) error("Unterminated object")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}'")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= src.length) error("Unterminated array")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']'")
                }
            }
        }

        private fun parseString(): String {
            if (src[pos] != '"') error("Expected '\"'")
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun expect(literal: String, value: Any?): Any? {
            if (!src.startsWith(literal, pos)) error("Expected $literal")
            pos += literal.length
            return value
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
