package com.cinefin.tv.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ElementumConfig(
    val baseUrl: String,
    val username: String = "",
    val password: String = ""
) {
    val normalizedBase: String
        get() {
            val trimmed = baseUrl.trim().trimEnd('/')
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
            else "http://$trimmed"
        }

    val isConfigured: Boolean get() = baseUrl.isNotBlank()
}

data class ElementumSystemInfo(
    val version: String,
    val authRequired: Boolean,
    val language: String,
    val kodiConnected: Boolean,
    val trackerName: String?,
    val trackerAuthorized: Boolean
)

data class ElementumMediaItem(
    val tmdbId: Int,
    val type: String, // "movie" | "show"
    val title: String,
    val year: Int?,
    val overview: String?,
    val rating: Float?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val watched: Boolean = false
)

data class ElementumMediaPage(
    val items: List<ElementumMediaItem>,
    val page: Int,
    val totalPages: Int,
    val totalResults: Int,
    val hasMore: Boolean
)

data class ElementumGenre(
    val id: Int,
    val name: String
)

data class ElementumPerson(
    val tmdbId: Int,
    val name: String,
    val role: String?,
    val profileUrl: String?
)

data class ElementumMediaDetail(
    val tagline: String?,
    val director: ElementumPerson?,
    val cast: List<ElementumPerson>
)

data class ElementumPersonCredits(
    val movies: List<ElementumMediaItem>,
    val shows: List<ElementumMediaItem>
)

data class ElementumEpisode(
    val season: Int,
    val episode: Int,
    val title: String,
    val overview: String?,
    val watched: Boolean = false
)

data class ElementumStream(
    val uri: String,
    val name: String,
    val provider: String?,
    val seeds: Int,
    val peers: Int,
    val sizeBytes: Long,
    val resolution: String?,
    val rip: String?,
    val codec: String?,
    val audio: String?,
    val language: String?
)

data class ElementumTorrent(
    val infoHash: String,
    val name: String,
    val status: String,
    val progress: Float, // 0..100
    val downloadRate: Long,
    val uploadRate: Long,
    val seeds: Int,
    val peers: Int,
    val sizeBytes: Long
)

data class ElementumFileChoice(
    val index: Int,
    val name: String,
    val sizeBytes: Long
)

data class ElementumPlaybackSession(
    val id: String,
    val state: String, // resolving | buffering | choosing_file | ready | error | stopped
    val bufferProgress: Float,
    val downloadRate: Long,
    val seeds: Int,
    val peers: Int,
    val streamUrl: String?,
    val resumeSeconds: Double,
    val error: String?,
    val files: List<ElementumFileChoice>
)

/**
 * Generic client for a user-supplied Elementum 0.1.120+ server (OpenAPI JSON API at /api).
 * No indexers, scrapers, or provider definitions are bundled or configured by Cinefin TV.
 */
object ElementumClient {

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS) // Stream searches can take up to provider timeout (~40s)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun Request.Builder.applyAuth(cfg: ElementumConfig): Request.Builder {
        if (cfg.username.isNotBlank() || cfg.password.isNotBlank()) {
            header("Authorization", Credentials.basic(cfg.username, cfg.password))
        }
        return this
    }

    private fun parseError(body: String, code: Int): String {
        return runCatching {
            val obj = JSONObject(body).optJSONObject("error")
            val msg = obj?.optString("message").orEmpty()
            val errCode = obj?.optString("code").orEmpty()
            when {
                msg.isNotBlank() -> msg
                errCode.isNotBlank() -> errCode
                else -> "HTTP $code"
            }
        }.getOrDefault("HTTP $code")
    }

    private suspend fun getJson(cfg: ElementumConfig, path: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${cfg.normalizedBase}/api$path"
                val req = Request.Builder().url(url).get().applyAuth(cfg).build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException(parseError(body, resp.code))
                    body
                }
            }
        }

    private suspend fun postJson(cfg: ElementumConfig, path: String, payload: JSONObject? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${cfg.normalizedBase}/api$path"
                val body = (payload?.toString() ?: "{}").toRequestBody(JSON_MEDIA)
                val req = Request.Builder().url(url).post(body).applyAuth(cfg).build()
                httpClient.newCall(req).execute().use { resp ->
                    val respBody = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException(parseError(respBody, resp.code))
                    respBody
                }
            }
        }

    private suspend fun deleteCall(cfg: ElementumConfig, path: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${cfg.normalizedBase}/api$path"
                val req = Request.Builder().url(url).delete().applyAuth(cfg).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 404) {
                        throw IllegalStateException(parseError(resp.body?.string().orEmpty(), resp.code))
                    }
                }
            }
        }

    suspend fun testConnection(cfg: ElementumConfig): Result<ElementumSystemInfo> =
        getJson(cfg, "/system/info").mapCatching { body ->
            val j = JSONObject(body)
            val tracker = j.optJSONObject("tracker")
            ElementumSystemInfo(
                version = j.optString("version", "?"),
                authRequired = j.optBoolean("auth_required", false),
                language = j.optString("language", "en"),
                kodiConnected = j.optBoolean("kodi_connected", false),
                trackerName = tracker?.optString("name")?.takeIf { it.isNotBlank() },
                trackerAuthorized = tracker?.optBoolean("authorized", false) ?: false
            )
        }

    private fun parseMediaItem(j: JSONObject, fallbackType: String): ElementumMediaItem? {
        val id = j.optInt("tmdb_id", j.optInt("id", 0))
        if (id <= 0) return null
        val type = j.optString("type", fallbackType).ifBlank { fallbackType }
        val title = j.optString("title", j.optString("name", "")).trim()
        if (title.isBlank()) return null

        val rawYear = j.optInt("year", 0)
        val releaseDate = j.optString("release_date", j.optString("first_air_date", ""))
        val year = when {
            rawYear > 1800 -> rawYear
            releaseDate.length >= 4 -> releaseDate.take(4).toIntOrNull()
            else -> null
        }

        val images = j.optJSONObject("images")
        val rawPoster = j.optString("poster", "").takeIf { it.startsWith("http") }
            ?: j.optString("poster_url", "").takeIf { it.startsWith("http") }
            ?: images?.optString("poster")?.takeIf { it.startsWith("http") }
            ?: j.optString("poster_path", "").takeIf { it.isNotBlank() }?.let {
                if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w342$it"
            }
        val poster = rawPoster?.replace(Regex("image\\.tmdb\\.org/t/p/(original|w[0-9]+)"), "image.tmdb.org/t/p/w342")

        val rawBackdrop = j.optString("backdrop", "").takeIf { it.startsWith("http") }
            ?: j.optString("backdrop_url", "").takeIf { it.startsWith("http") }
            ?: images?.optString("fanart")?.takeIf { it.startsWith("http") }
            ?: j.optString("backdrop_path", "").takeIf { it.isNotBlank() }?.let {
                if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w780$it"
            }
        val backdrop = rawBackdrop?.replace(Regex("image\\.tmdb\\.org/t/p/(original|w1280)"), "image.tmdb.org/t/p/w780")

        val vote = j.optDouble("rating", j.optDouble("vote_average", 0.0))
        val stateObj = j.optJSONObject("state")
        return ElementumMediaItem(
            tmdbId = id,
            type = if (type.contains("show", true) || type.contains("tv", true)) "show" else "movie",
            title = title,
            year = year,
            overview = j.optString("overview", "").takeIf { it.isNotBlank() },
            rating = vote.toFloat().takeIf { it > 0f },
            posterUrl = poster,
            backdropUrl = backdrop,
            watched = stateObj?.optBoolean("watched", false) ?: j.optBoolean("watched", false)
        )
    }

    private fun extractItemsArray(body: String): JSONArray {
        val trimmed = body.trim()
        return if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val obj = JSONObject(trimmed)
            obj.optJSONArray("items")
                ?: obj.optJSONArray("results")
                ?: obj.optJSONArray("streams")
                ?: JSONArray()
        }
    }

    suspend fun getGenres(
        cfg: ElementumConfig,
        media: String, // "movies" | "shows"
        lang: String = "es"
    ): Result<List<ElementumGenre>> =
        getJson(cfg, "/$media/genres?lang=$lang").mapCatching { body ->
            val trimmed = body.trim()
            val arr = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed).optJSONArray("genres") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val g = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = g.optInt("id", 0)
                val name = g.optString("name", "").trim()
                if (id <= 0 || name.isBlank()) null else ElementumGenre(id, name)
            }.distinctBy { it.id }
        }

    suspend fun getListPage(
        cfg: ElementumConfig,
        media: String, // "movies" | "shows"
        list: String,  // "popular" | "trending" | "top_rated" | "on_the_air" | "by_genre"
        lang: String = "es",
        page: Int = 1,
        limit: Int = 28,
        genre: Int? = null,
        year: Int? = null
    ): Result<ElementumMediaPage> {
        val fallbackType = if (media == "shows") "show" else "movie"
        val genreParam = if (genre != null && genre > 0) "&genre=$genre" else ""
        val yearParam = if (year != null && year in 1870..2100) "&year=$year" else ""
        return getJson(cfg, "/$media/lists/$list?page=$page&limit=$limit&lang=$lang$genreParam$yearParam").mapCatching { body ->
            val arr = extractItemsArray(body)
            val parsed = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { parseMediaItem(it, fallbackType) }
            }.distinctBy { "${it.type}-${it.tmdbId}" }
            val trimmed = body.trim()
            val obj = if (trimmed.startsWith("{")) runCatching { JSONObject(trimmed) }.getOrNull() else null
            val resPage = obj?.optInt("page", page)?.takeIf { it > 0 } ?: page
            val totalPages = obj?.optInt("total_pages", 0) ?: 0
            val totalResults = obj?.optInt("total_results", 0) ?: 0
            val hasMore = if (totalPages > 0) resPage < totalPages else parsed.isNotEmpty() && arr.length() >= (limit / 2)
            ElementumMediaPage(
                items = parsed,
                page = resPage,
                totalPages = totalPages,
                totalResults = totalResults,
                hasMore = hasMore
            )
        }
    }

    suspend fun getList(
        cfg: ElementumConfig,
        media: String, // "movies" | "shows"
        list: String,  // "popular" | "trending" | "top_rated" | "on_the_air"
        lang: String = "es",
        page: Int = 1
    ): Result<List<ElementumMediaItem>> = getListPage(cfg, media, list, lang, page).map { it.items }

    suspend fun searchPage(
        cfg: ElementumConfig,
        query: String,
        type: String, // "movie" | "show"
        lang: String = "es",
        page: Int = 1,
        limit: Int = 30
    ): Result<ElementumMediaPage> {
        val q = withContext(Dispatchers.IO) { URLEncoder.encode(query.trim(), "UTF-8") }
        return getJson(cfg, "/search?query=$q&type=$type&page=$page&limit=$limit&lang=$lang").mapCatching { body ->
            val arr = extractItemsArray(body)
            val parsed = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { parseMediaItem(it, type) }
            }.distinctBy { "${it.type}-${it.tmdbId}" }
            val trimmed = body.trim()
            val obj = if (trimmed.startsWith("{")) runCatching { JSONObject(trimmed) }.getOrNull() else null
            val resPage = obj?.optInt("page", page)?.takeIf { it > 0 } ?: page
            val totalPages = obj?.optInt("total_pages", 0) ?: 0
            val totalResults = obj?.optInt("total_results", 0) ?: 0
            val hasMore = if (totalPages > 0) resPage < totalPages else parsed.isNotEmpty() && arr.length() >= (limit / 2)
            ElementumMediaPage(
                items = parsed,
                page = resPage,
                totalPages = totalPages,
                totalResults = totalResults,
                hasMore = hasMore
            )
        }
    }

    suspend fun search(
        cfg: ElementumConfig,
        query: String,
        type: String, // "movie" | "show"
        lang: String = "es",
        page: Int = 1
    ): Result<List<ElementumMediaItem>> = searchPage(cfg, query, type, lang, page).map { it.items }

    suspend fun getMediaDetail(
        cfg: ElementumConfig,
        media: String, // "movies" | "shows"
        tmdbId: Int,
        lang: String = "es"
    ): Result<ElementumMediaDetail> =
        getJson(cfg, "/$media/$tmdbId?lang=$lang").mapCatching { body ->
            val j = JSONObject(body)
            val tagline = j.optString("tagline", "").takeIf { it.isNotBlank() }
            val crewArr = j.optJSONArray("crew") ?: JSONArray()
            var director: ElementumPerson? = null
            for (i in 0 until crewArr.length()) {
                val c = crewArr.optJSONObject(i) ?: continue
                val job = c.optString("job", "")
                if (job.equals("Director", ignoreCase = true) || (director == null && job.equals("Creator", ignoreCase = true))) {
                    val id = c.optInt("tmdb_id", 0)
                    val name = c.optString("name", "").trim()
                    if (id > 0 && name.isNotBlank()) {
                        director = ElementumPerson(
                            tmdbId = id,
                            name = name,
                            role = job.ifBlank { null },
                            profileUrl = c.optString("profile", "").takeIf { it.startsWith("http") }
                        )
                        if (job.equals("Director", ignoreCase = true)) break
                    }
                }
            }
            val castArr = j.optJSONArray("cast") ?: JSONArray()
            val cast = (0 until minOf(castArr.length(), 10)).mapNotNull { i ->
                val c = castArr.optJSONObject(i) ?: return@mapNotNull null
                val id = c.optInt("tmdb_id", 0)
                val name = c.optString("name", "").trim()
                if (id <= 0 || name.isBlank()) null
                else ElementumPerson(
                    tmdbId = id,
                    name = name,
                    role = c.optString("character", "").takeIf { it.isNotBlank() },
                    profileUrl = c.optString("profile", "").takeIf { it.startsWith("http") }
                )
            }
            ElementumMediaDetail(tagline = tagline, director = director, cast = cast)
        }

    suspend fun getPersonCredits(
        cfg: ElementumConfig,
        personTmdbId: Int,
        lang: String = "es"
    ): Result<ElementumPersonCredits> =
        getJson(cfg, "/people/$personTmdbId/credits?lang=$lang").mapCatching { body ->
            val j = JSONObject(body)
            val mArr = j.optJSONArray("movies") ?: JSONArray()
            val sArr = j.optJSONArray("shows") ?: JSONArray()
            val movies = (0 until mArr.length()).mapNotNull { i ->
                mArr.optJSONObject(i)?.let { parseMediaItem(it, "movie") }
            }.distinctBy { it.tmdbId }
            val shows = (0 until sArr.length()).mapNotNull { i ->
                sArr.optJSONObject(i)?.let { parseMediaItem(it, "show") }
            }.distinctBy { it.tmdbId }
            ElementumPersonCredits(movies = movies, shows = shows)
        }

    suspend fun getShowSeasons(cfg: ElementumConfig, tmdbId: Int, lang: String = "es"): Result<List<Int>> =
        getJson(cfg, "/shows/$tmdbId?lang=$lang").mapCatching { body ->
            val j = JSONObject(body)
            val arr = j.optJSONArray("seasons") ?: return@mapCatching listOf(1)
            val numbers = (0 until arr.length()).mapNotNull { i ->
                val s = arr.optJSONObject(i) ?: return@mapNotNull null
                val num = s.optInt("season_number", s.optInt("number", -1))
                num.takeIf { it > 0 }
            }.distinct().sorted()
            numbers.ifEmpty { listOf(1) }
        }

    suspend fun getSeasonEpisodes(
        cfg: ElementumConfig,
        tmdbId: Int,
        season: Int,
        lang: String = "es"
    ): Result<List<ElementumEpisode>> =
        getJson(cfg, "/shows/$tmdbId/seasons/$season?lang=$lang").mapCatching { body ->
            val arr = runCatching { JSONObject(body).optJSONArray("episodes") }.getOrNull() ?: extractItemsArray(body)
            (0 until arr.length()).mapNotNull { i ->
                val e = arr.optJSONObject(i) ?: return@mapNotNull null
                val epNum = e.optInt("episode_number", e.optInt("episode", e.optInt("number", -1)))
                if (epNum <= 0) return@mapNotNull null
                ElementumEpisode(
                    season = season,
                    episode = epNum,
                    title = e.optString("title", e.optString("name", "Ep. $epNum")),
                    overview = e.optString("overview", "").takeIf { it.isNotBlank() },
                    watched = e.optJSONObject("state")?.optBoolean("watched", false) ?: false
                )
            }.distinctBy { "${it.season}-${it.episode}" }
        }

    private fun parseStreams(body: String): List<ElementumStream> {
        val arr = extractItemsArray(body)
        return (0 until arr.length()).mapNotNull { i ->
            val j = arr.optJSONObject(i) ?: return@mapNotNull null
            val uri = j.optString("uri", "").trim()
            if (uri.isBlank()) return@mapNotNull null
            ElementumStream(
                uri = uri,
                name = j.optString("name", "Stream ${i + 1}"),
                provider = j.optString("provider", "").takeIf { it.isNotBlank() },
                seeds = j.optInt("seeds", 0),
                peers = j.optInt("peers", 0),
                sizeBytes = j.optLong("size_bytes", 0L),
                resolution = j.optString("resolution", "").takeIf { it.isNotBlank() },
                rip = j.optString("rip", "").takeIf { it.isNotBlank() },
                codec = j.optString("codec", "").takeIf { it.isNotBlank() },
                audio = j.optString("audio", "").takeIf { it.isNotBlank() },
                language = j.optString("language", "").takeIf { it.isNotBlank() }
            )
        }
    }

    suspend fun getMovieStreams(cfg: ElementumConfig, tmdbId: Int): Result<List<ElementumStream>> =
        getJson(cfg, "/movies/$tmdbId/streams").mapCatching(::parseStreams)

    suspend fun getEpisodeStreams(
        cfg: ElementumConfig,
        tmdbId: Int,
        season: Int,
        episode: Int
    ): Result<List<ElementumStream>> =
        getJson(cfg, "/shows/$tmdbId/seasons/$season/episodes/$episode/streams").mapCatching(::parseStreams)

    private fun parseSession(cfg: ElementumConfig, body: String): ElementumPlaybackSession {
        val j = JSONObject(body)
        val rawUrl = j.optString("stream_url", "").takeIf { it.isNotBlank() }
        val fullUrl = rawUrl?.let {
            if (it.startsWith("http://") || it.startsWith("https://")) it
            else "${cfg.normalizedBase}${if (it.startsWith("/")) it else "/$it"}"
        }
        val filesArr = j.optJSONArray("files") ?: JSONArray()
        val files = (0 until filesArr.length()).mapNotNull { i ->
            val f = filesArr.optJSONObject(i) ?: return@mapNotNull null
            ElementumFileChoice(
                index = f.optInt("index", i),
                name = f.optString("name", f.optString("path", "Archivo ${i + 1}")),
                sizeBytes = f.optLong("size_bytes", f.optLong("size", 0L))
            )
        }
        return ElementumPlaybackSession(
            id = j.optString("id", ""),
            state = j.optString("state", "resolving"),
            bufferProgress = j.optDouble("buffer_progress", 0.0).toFloat(),
            downloadRate = j.optLong("download_rate", 0L),
            seeds = j.optInt("seeds", 0),
            peers = j.optInt("peers", 0),
            streamUrl = fullUrl,
            resumeSeconds = j.optDouble("resume_s", 0.0),
            error = j.optString("error", "").takeIf { it.isNotBlank() },
            files = files
        )
    }

    suspend fun startPlayback(
        cfg: ElementumConfig,
        uri: String,
        type: String, // "movie" | "episode"
        tmdbId: Int?,
        season: Int? = null,
        episode: Int? = null,
        fileIndex: Int? = null
    ): Result<ElementumPlaybackSession> {
        val payload = JSONObject().apply {
            put("uri", uri)
            put("type", type)
            if (tmdbId != null && tmdbId > 0) put("tmdb_id", tmdbId)
            if (season != null && season > 0) put("season", season)
            if (episode != null && episode > 0) put("episode", episode)
            if (fileIndex != null && fileIndex >= 0) put("file_index", fileIndex)
        }
        return postJson(cfg, "/playback", payload).mapCatching { parseSession(cfg, it) }
    }

    suspend fun pollPlayback(cfg: ElementumConfig, sessionId: String): Result<ElementumPlaybackSession> =
        getJson(cfg, "/playback/$sessionId").mapCatching { parseSession(cfg, it) }

    suspend fun reportPlaybackProgress(
        cfg: ElementumConfig,
        sessionId: String,
        positionSeconds: Double,
        durationSeconds: Double,
        paused: Boolean
    ): Result<Unit> {
        val payload = JSONObject().apply {
            put("position_s", positionSeconds.coerceAtLeast(0.0))
            put("duration_s", durationSeconds.coerceAtLeast(0.0))
            put("paused", paused)
        }
        return postJson(cfg, "/playback/$sessionId/progress", payload).map { }
    }

    suspend fun stopPlayback(cfg: ElementumConfig, sessionId: String): Result<Unit> =
        deleteCall(cfg, "/playback/$sessionId")

    suspend fun getTorrents(cfg: ElementumConfig): Result<List<ElementumTorrent>> =
        getJson(cfg, "/torrents").mapCatching { body ->
            val arr = extractItemsArray(body)
            (0 until arr.length()).mapNotNull { i ->
                val j = arr.optJSONObject(i) ?: return@mapNotNull null
                val hash = j.optString("info_hash", j.optString("id", ""))
                if (hash.isBlank()) return@mapNotNull null
                val prog = j.optDouble("progress", 0.0)
                val normalizedProg = if (prog in 0.0..1.0 && prog > 0.0) (prog * 100.0).toFloat() else prog.toFloat()
                ElementumTorrent(
                    infoHash = hash,
                    name = j.optString("name", hash.take(12)),
                    status = j.optString("status", j.optString("state", "")),
                    progress = normalizedProg.coerceIn(0f, 100f),
                    downloadRate = j.optLong("download_rate", 0L),
                    uploadRate = j.optLong("upload_rate", 0L),
                    seeds = j.optInt("seeds", 0),
                    peers = j.optInt("peers", 0),
                    sizeBytes = j.optLong("size_bytes", j.optLong("size", 0L))
                )
            }
        }

    suspend fun pauseTorrent(cfg: ElementumConfig, infoHash: String): Result<Unit> =
        postJson(cfg, "/torrents/$infoHash/pause").map { }

    suspend fun resumeTorrent(cfg: ElementumConfig, infoHash: String): Result<Unit> =
        postJson(cfg, "/torrents/$infoHash/resume").map { }

    suspend fun deleteTorrent(cfg: ElementumConfig, infoHash: String, deleteFiles: Boolean = false): Result<Unit> =
        deleteCall(cfg, "/torrents/$infoHash?delete_files=$deleteFiles")
}
