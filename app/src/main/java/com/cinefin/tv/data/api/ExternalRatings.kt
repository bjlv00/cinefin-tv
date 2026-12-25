package com.cinefin.tv.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object ExternalRatings {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // In-memory cache: key -> rating string (e.g. "7.6") or "" when unavailable
    private val cache = ConcurrentHashMap<String, String>()

    private val wikidataFaPattern = Pattern.compile("\"fa\"\\s*:\\s*\\{[^}]*\"value\"\\s*:\\s*\"(\\d+)\"")
    private val faRatAvgPattern = Pattern.compile("id=\"movie-rat-avg\"[^>]*content=\"([\\d.,]+)\"")
    private val faItemPropPattern = Pattern.compile("itemprop=\"ratingValue\"[^>]*content=\"([\\d.,]+)\"")
    private val ytIdFromUrlPattern = Pattern.compile(
        "(?:v=|youtu\\.be/|/embed/|/shorts/)([A-Za-z0-9_-]{11})"
    )
    private val ytVideoIdJsonPattern = Pattern.compile("\"videoId\":\"([A-Za-z0-9_-]{11})\"")

    private val trailerCache = ConcurrentHashMap<String, String>()

    fun extractYouTubeId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val m = ytIdFromUrlPattern.matcher(url)
        return if (m.find()) m.group(1) else null
    }

    suspend fun resolveTrailerVideoId(
        title: String,
        year: Int?,
        director: String?,
        remoteTrailerUrls: List<String>
    ): String? = withContext(Dispatchers.IO) {
        // 1. Prefer direct YouTube trailer URL from Jellyfin metadata
        for (raw in remoteTrailerUrls) {
            extractYouTubeId(raw)?.let { return@withContext it }
        }

        // 2. Fallback: search YouTube for "<title> <year> <director> trailer"
        val query = listOfNotNull(
            title.trim().takeIf { it.isNotBlank() },
            year?.toString(),
            director?.trim()?.takeIf { it.isNotBlank() },
            "trailer"
        ).joinToString(" ")

        val cacheKey = query.lowercase()
        trailerCache[cacheKey]?.let { return@withContext it.ifEmpty { null } }

        val found = runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.youtube.com/results?search_query=$encoded"
            val req = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
                .header("Accept-Language", "es-ES,es;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val html = resp.body?.string() ?: return@runCatching null
                val m = ytVideoIdJsonPattern.matcher(html)
                if (m.find()) m.group(1) else null
            }
        }.getOrNull()

        trailerCache[cacheKey] = found ?: ""
        found
    }

    suspend fun getFilmAffinityRating(
        imdbId: String?,
        directFaId: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val cleanFa = directFaId?.trim()?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() }
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt") }
        val cacheKey = cleanFa?.let { "fa:$it" } ?: cleanImdb?.let { "imdb:$it" } ?: return@withContext null

        cache[cacheKey]?.let { cached ->
            return@withContext cached.ifEmpty { null }
        }

        val resolvedFaId = cleanFa ?: cleanImdb?.let { lookupFaIdViaWikidata(it) }
        if (resolvedFaId.isNullOrBlank()) {
            cache[cacheKey] = ""
            return@withContext null
        }

        val rating = fetchRatingFromFilmAffinityPage(resolvedFaId)
        cache[cacheKey] = rating ?: ""
        rating
    }

    private fun lookupFaIdViaWikidata(imdbId: String): String? {
        return runCatching {
            val sparql = "SELECT ?fa WHERE { ?item wdt:P345 \"$imdbId\" . ?item wdt:P480 ?fa . } LIMIT 1"
            val url = "https://query.wikidata.org/sparql?query=${URLEncoder.encode(sparql, "UTF-8")}&format=json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CinefinTV/1.0 (Android TV)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string() ?: return@runCatching null
                val m = wikidataFaPattern.matcher(body)
                if (m.find()) m.group(1) else null
            }
        }.getOrNull()
    }

    private fun fetchRatingFromFilmAffinityPage(faId: String): String? {
        return runCatching {
            val url = "https://www.filmaffinity.com/es/film$faId.html"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                .header("Accept-Language", "es-ES,es;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val html = resp.body?.string() ?: return@runCatching null
                val m = faRatAvgPattern.matcher(html).takeIf { it.find() }
                    ?: faItemPropPattern.matcher(html).takeIf { it.find() }
                    ?: return@runCatching null
                val raw = m.group(1)?.replace(',', '.') ?: return@runCatching null
                val num = raw.toFloatOrNull() ?: return@runCatching null
                if (num > 0f) String.format("%.1f", num) else null
            }
        }.getOrNull()
    }
}
