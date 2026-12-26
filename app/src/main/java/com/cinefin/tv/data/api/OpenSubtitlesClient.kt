package com.cinefin.tv.data.api

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

data class OpenSubtitleResult(
    val id: String,
    val fileName: String,
    val releaseName: String,
    val language: String,
    val format: String,
    val downloadUrl: String,
    val downloads: Int,
    val rating: Double,
    val matchedBy: String,
    val isExactHashMatch: Boolean,
    val isExactReleaseMatch: Boolean
) {
    val isExactMatch: Boolean get() = isExactHashMatch || isExactReleaseMatch
}

/**
 * Lightweight client for OpenSubtitles' public REST search endpoint (rest.opensubtitles.org).
 * Supports exact moviehash computation over HTTP Range (for Elementum streams) so automatic
 * downloads only trigger on verified exact matches.
 */
object OpenSubtitlesClient {

    private const val USER_AGENT = "TemporaryUserAgent"
    private const val CHUNK_SIZE = 65536L

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * Computes the standard OpenSubtitles 64-bit moviehash over an HTTP Range-capable stream URL.
     * Returns Pair(hexHash16, fileSizeBytes) or null if the server does not report length/range.
     */
    suspend fun computeStreamHash(streamUrl: String): Pair<String, Long>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val headReq = Request.Builder().url(streamUrl).head().build()
                val totalSize = client.newCall(headReq).execute().use { resp ->
                    resp.header("Content-Length")?.toLongOrNull() ?: 0L
                }
                if (totalSize < CHUNK_SIZE * 2) return@runCatching null

                val first = fetchRange(streamUrl, 0L, CHUNK_SIZE - 1) ?: return@runCatching null
                val last = fetchRange(streamUrl, totalSize - CHUNK_SIZE, totalSize - 1) ?: return@runCatching null
                if (first.size.toLong() != CHUNK_SIZE || last.size.toLong() != CHUNK_SIZE) return@runCatching null

                var hash = totalSize
                hash += sumLongsLittleEndian(first)
                hash += sumLongsLittleEndian(last)

                val hex = java.lang.String.format(java.util.Locale.US, "%016x", hash)
                hex to totalSize
            }.getOrNull()
        }

    private fun fetchRange(url: String, start: Long, end: Long): ByteArray? {
        val req = Request.Builder()
            .url(url)
            .header("Range", "bytes=$start-$end")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 206) null else resp.body?.bytes()
        }
    }

    private fun sumLongsLittleEndian(bytes: ByteArray): Long {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var sum = 0L
        while (buf.remaining() >= 8) {
            sum += buf.long
        }
        return sum
    }

    private fun normalizeReleaseName(raw: String): String {
        return raw.lowercase()
            .replace(Regex("\\.(mkv|mp4|avi|mov|m4v|srt|sub|ass|vtt)$"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }

    private fun parseResults(
        body: String,
        expectedRelease: String?,
        forceHashExact: Boolean
    ): List<OpenSubtitleResult> {
        val arr = JSONArray(body)
        val normExpected = expectedRelease?.let(::normalizeReleaseName)?.takeIf { it.length >= 6 }

        return (0 until arr.length()).mapNotNull { i ->
            val j = arr.optJSONObject(i) ?: return@mapNotNull null
            val dl = j.optString("SubDownloadLink", "").trim()
            if (dl.isBlank()) return@mapNotNull null
            val fileName = j.optString("SubFileName", "subtitle.srt")
            val releaseName = j.optString("MovieReleaseName", "").ifBlank { fileName }
            val matchedBy = j.optString("MatchedBy", "")
            val hashMatch = forceHashExact || matchedBy.equals("moviehash", ignoreCase = true)
            val normSub = normalizeReleaseName(releaseName)
            val normFile = normalizeReleaseName(fileName)
            val relMatch = normExpected != null && (normSub == normExpected || normFile == normExpected)

            OpenSubtitleResult(
                id = j.optString("IDSubtitleFile", "${i}"),
                fileName = fileName,
                releaseName = releaseName,
                language = j.optString("SubLanguageID", "spa"),
                format = j.optString("SubFormat", "srt").ifBlank { "srt" },
                downloadUrl = dl,
                downloads = j.optString("SubDownloadsCnt", "0").toIntOrNull() ?: 0,
                rating = j.optString("SubRating", "0").toDoubleOrNull() ?: 0.0,
                matchedBy = matchedBy,
                isExactHashMatch = hashMatch,
                isExactReleaseMatch = relMatch
            )
        }.distinctBy { it.id }.sortedWith(
            compareByDescending<OpenSubtitleResult> { it.isExactHashMatch }
                .thenByDescending { it.isExactReleaseMatch }
                .thenByDescending { it.downloads }
        )
    }

    suspend fun searchByHash(
        hashHex: String,
        byteSize: Long,
        lang: String = "spa",
        expectedRelease: String? = null
    ): Result<List<OpenSubtitleResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://rest.opensubtitles.org/search/moviebytesize-$byteSize/moviehash-$hashHex/sublanguageid-$lang"
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OpenSubtitles HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                if (body.trim().startsWith("[")) parseResults(body, expectedRelease, forceHashExact = true)
                else emptyList()
            }
        }
    }

    suspend fun searchByQuery(
        query: String,
        lang: String = "spa",
        season: Int? = null,
        episode: Int? = null,
        expectedRelease: String? = null
    ): Result<List<OpenSubtitleResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = query
                .replace(Regex("·.*$"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
            val epPath = if (season != null && episode != null && season > 0 && episode > 0) {
                "/episode-$episode/season-$season"
            } else ""
            val url = "https://rest.opensubtitles.org/search$epPath/query-$encoded/sublanguageid-$lang"
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OpenSubtitles HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                if (body.trim().startsWith("[")) parseResults(body, expectedRelease, forceHashExact = false)
                else emptyList()
            }
        }
    }

    /**
     * Downloads a gzipped OpenSubtitles file and saves the decoded SRT/VTT text into cacheDir/subs/.
     */
    suspend fun downloadSubtitle(
        context: Context,
        sub: OpenSubtitleResult
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "subs").apply { mkdirs() }
            val ext = if (sub.format.equals("vtt", ignoreCase = true)) "vtt" else "srt"
            val outFile = File(dir, "os_${sub.id}.$ext")

            val req = Request.Builder()
                .url(sub.downloadUrl)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Descarga HTTP ${resp.code}")
                val bytes = resp.body?.bytes() ?: throw IllegalStateException("Subtítulo vacío")
                val isGzip = bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()
                val textBytes = if (isGzip) {
                    GZIPInputStream(bytes.inputStream()).use { it.readBytes() }
                } else bytes

                // Convert Latin-1/Windows-1252 subtitles to UTF-8 if invalid UTF-8 sequences appear
                val text = decodeSubtitleText(textBytes)
                outFile.writeText(text, Charsets.UTF_8)
                outFile
            }
        }
    }

    /**
     * Writes a shifted copy of an SRT file (positive = later, negative = earlier).
     */
    suspend fun writeShiftedSrt(
        context: Context,
        sourceFile: File,
        offsetMs: Long
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (offsetMs == 0L) return@runCatching sourceFile
            val content = sourceFile.readText(Charsets.UTF_8)
            val tsRegex = Regex("(\\d{2}):(\\d{2}):(\\d{2}),(\\d{3})\\s*-->\\s*(\\d{2}):(\\d{2}):(\\d{2}),(\\d{3})")
            val shifted = tsRegex.replace(content) { m ->
                val s = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4]) + offsetMs
                val e = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8]) + offsetMs
                "${fromMs(s.coerceAtLeast(0L))} --> ${fromMs(e.coerceAtLeast(0L))}"
            }
            val dir = File(context.cacheDir, "subs").apply { mkdirs() }
            val target = File(dir, "shifted_${sourceFile.name}")
            target.writeText(shifted, Charsets.UTF_8)
            target
        }
    }

    private fun toMs(h: String, m: String, s: String, ms: String): Long =
        h.toLong() * 3_600_000L + m.toLong() * 60_000L + s.toLong() * 1_000L + ms.toLong()

    private fun fromMs(total: Long): String {
        val h = total / 3_600_000L
        val m = (total % 3_600_000L) / 60_000L
        val s = (total % 60_000L) / 1_000L
        val ms = total % 1_000L
        return java.lang.String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", h, m, s, ms)
    }

    private fun decodeSubtitleText(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        val raw = if (utf8.contains('\uFFFD')) {
            String(bytes, charset("windows-1252"))
        } else utf8
        return raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n").trimStart()
    }
}
