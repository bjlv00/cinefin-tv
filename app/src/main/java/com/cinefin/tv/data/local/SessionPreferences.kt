package com.cinefin.tv.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SavedProfile(
    val serverUrl: String,
    val accessToken: String,
    val userId: String,
    val username: String,
    val serverName: String
)

data class SessionState(
    val serverUrl: String = "",
    val accessToken: String = "",
    val userId: String = "",
    val username: String = "",
    val serverName: String = "",
    val deviceId: String = "",
    val savedProfiles: List<SavedProfile> = emptyList(),
    val watchlistIds: Set<String> = emptySet(),
    // Player & Streaming
    val preferDirectPlay: Boolean = true,
    val maxBitrateMbps: Int = 40,
    val useExternalVlc: Boolean = false,
    val skipBackSeconds: Int = 15,
    val skipForwardSeconds: Int = 30,
    val aspectMode: String = "fit", // fit, fill, zoom
    val hudTimeoutSeconds: Int = 5,
    val creditsCountdownSeconds: Int = 30,
    val defaultSearchSource: String = "jellyfin", // jellyfin | elementum
    // Audio
    val preferredAudioLang: String = "spa",
    val audioChannels: String = "auto", // auto, stereo, surround
    val audioPassthrough: Boolean = false,
    val audioNightMode: Boolean = false,
    // Subtitles
    val subtitleMode: String = "smart", // smart, always, forced, off
    val preferredSubtitleLang: String = "spa",
    val subtitleSizeSp: Float = 22f,
    val subtitleStyle: String = "shadow", // shadow, box, yellow
    val subtitlePosition: String = "low", // low, mid, high
    // UI & Screensaver
    val screensaverMinutes: Int = 5,
    val showRatingsOnCards: Boolean = true,
    val dynamicAccent: Boolean = false,
    val uiFontScale: Float = 1.0f,
    val autoRefreshRate: Boolean = false,
    val appLanguage: String = "es", // es, en
    // Optional standalone Elementum server (generic BYO-server integration, off by default)
    val elementumEnabled: Boolean = false,
    val elementumUrl: String = "",
    val elementumUsername: String = "",
    val elementumPassword: String = "",
    val elementumFavoritesJson: String = "[]",
    val elementumContinueJson: String = "[]"
) {
    val isAuthenticated: Boolean
        get() = serverUrl.isNotBlank() && accessToken.isNotBlank() && userId.isNotBlank()
}

data class ElementumContinueItem(
    val tmdbId: Int,
    val type: String, // "movie" | "show" | "episode"
    val title: String,
    val season: Int? = null,
    val episode: Int? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val posterUrl: String? = null,
    val year: Int? = null,
    val rating: Float? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

data class ElementumTrackPref(
    val audioLang: String? = null,
    val subLang: String? = null,
    val subDisabled: Boolean = false
)

data class JellyfinTrackPref(
    val audioLang: String? = null,
    val audioLabel: String? = null,
    val subLang: String? = null,
    val subLabel: String? = null,
    val subDisabled: Boolean = false
)

class SessionPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    val current: SessionState get() = _state.value

    private fun readProfiles(): List<SavedProfile> {
        val raw = prefs.getString(KEY_SAVED_PROFILES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val uid = obj.optString("userId")
                val token = obj.optString("accessToken")
                val url = obj.optString("serverUrl")
                if (uid.isBlank() || token.isBlank() || url.isBlank()) null
                else SavedProfile(
                    serverUrl = url,
                    accessToken = token,
                    userId = uid,
                    username = obj.optString("username"),
                    serverName = obj.optString("serverName")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeProfiles(profiles: List<SavedProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("serverUrl", p.serverUrl)
                    put("accessToken", p.accessToken)
                    put("userId", p.userId)
                    put("username", p.username)
                    put("serverName", p.serverName)
                }
            )
        }
        prefs.edit().putString(KEY_SAVED_PROFILES, arr.toString()).apply()
    }

    private fun readState(): SessionState {
        var devId = prefs.getString(KEY_DEVICE_ID, null)
        if (devId.isNullOrBlank()) {
            devId = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, devId).apply()
        }
        return SessionState(
            serverUrl = prefs.getString(KEY_SERVER_URL, "") ?: "",
            accessToken = prefs.getString(KEY_ACCESS_TOKEN, "") ?: "",
            userId = prefs.getString(KEY_USER_ID, "") ?: "",
            username = prefs.getString(KEY_USERNAME, "") ?: "",
            serverName = prefs.getString(KEY_SERVER_NAME, "") ?: "",
            deviceId = devId,
            savedProfiles = readProfiles(),
            watchlistIds = prefs.getStringSet(KEY_WATCHLIST_IDS, emptySet())?.toSet() ?: emptySet(),
            preferDirectPlay = prefs.getBoolean(KEY_PREFER_DIRECT_PLAY, true),
            maxBitrateMbps = prefs.getInt(KEY_MAX_BITRATE_MBPS, 40),
            useExternalVlc = prefs.getBoolean(KEY_USE_EXTERNAL_VLC, false),
            skipBackSeconds = prefs.getInt(KEY_SKIP_BACK_SEC, 15),
            skipForwardSeconds = prefs.getInt(KEY_SKIP_FWD_SEC, 30),
            aspectMode = prefs.getString(KEY_ASPECT_MODE, "fit") ?: "fit",
            hudTimeoutSeconds = prefs.getInt(KEY_HUD_TIMEOUT_SEC, 5),
            creditsCountdownSeconds = prefs.getInt(KEY_CREDITS_COUNTDOWN_SEC, 30),
            defaultSearchSource = prefs.getString(KEY_DEFAULT_SEARCH_SOURCE, "jellyfin") ?: "jellyfin",
            preferredAudioLang = prefs.getString(KEY_PREF_AUDIO_LANG, "spa") ?: "spa",
            audioChannels = prefs.getString(KEY_AUDIO_CHANNELS, "auto") ?: "auto",
            audioPassthrough = prefs.getBoolean(KEY_AUDIO_PASSTHROUGH, false),
            audioNightMode = prefs.getBoolean(KEY_AUDIO_NIGHT_MODE, false),
            subtitleMode = prefs.getString(KEY_SUB_MODE, "smart") ?: "smart",
            preferredSubtitleLang = prefs.getString(KEY_PREF_SUB_LANG, "spa") ?: "spa",
            subtitleSizeSp = prefs.getFloat(KEY_SUBTITLE_SIZE_SP, 22f),
            subtitleStyle = prefs.getString(KEY_SUB_STYLE, "shadow") ?: "shadow",
            subtitlePosition = prefs.getString(KEY_SUB_POSITION, "low") ?: "low",
            screensaverMinutes = prefs.getInt(KEY_SCREENSAVER_MINUTES, 5),
            showRatingsOnCards = prefs.getBoolean(KEY_SHOW_RATINGS_CARDS, true),
            dynamicAccent = prefs.getBoolean(KEY_DYNAMIC_ACCENT, false),
            uiFontScale = prefs.getFloat(KEY_UI_FONT_SCALE, 1.0f),
            autoRefreshRate = prefs.getBoolean(KEY_AUTO_REFRESH_RATE, false),
            appLanguage = prefs.getString(KEY_APP_LANGUAGE, "es") ?: "es",
            elementumEnabled = prefs.getBoolean(KEY_ELEMENTUM_ENABLED, false),
            elementumUrl = prefs.getString(KEY_ELEMENTUM_URL, "") ?: "",
            elementumUsername = prefs.getString(KEY_ELEMENTUM_USER, "") ?: "",
            elementumPassword = prefs.getString(KEY_ELEMENTUM_PASS, "") ?: "",
            elementumFavoritesJson = prefs.getString(KEY_ELEMENTUM_FAVORITES, "[]") ?: "[]",
            elementumContinueJson = prefs.getString(KEY_ELEMENTUM_CONTINUE, "[]") ?: "[]"
        )
    }

    fun saveSession(
        serverUrl: String,
        accessToken: String,
        userId: String,
        username: String,
        serverName: String
    ) {
        val profile = SavedProfile(serverUrl, accessToken, userId, username, serverName)
        val updated = (readProfiles().filterNot { it.userId == userId && it.serverUrl == serverUrl } + profile)
        writeProfiles(updated)
        prefs.edit()
            .putString(KEY_SERVER_URL, serverUrl)
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_USERNAME, username)
            .putString(KEY_SERVER_NAME, serverName)
            .apply()
        _state.value = readState()
    }

    fun switchProfile(profile: SavedProfile) {
        prefs.edit()
            .putString(KEY_SERVER_URL, profile.serverUrl)
            .putString(KEY_ACCESS_TOKEN, profile.accessToken)
            .putString(KEY_USER_ID, profile.userId)
            .putString(KEY_USERNAME, profile.username)
            .putString(KEY_SERVER_NAME, profile.serverName)
            .apply()
        _state.value = readState()
    }

    fun toggleWatchlist(itemId: String): Boolean {
        val currentSet = prefs.getStringSet(KEY_WATCHLIST_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val added = if (currentSet.contains(itemId)) {
            currentSet.remove(itemId)
            false
        } else {
            currentSet.add(itemId)
            true
        }
        prefs.edit().putStringSet(KEY_WATCHLIST_IDS, currentSet).apply()
        _state.value = readState()
        return added
    }

    fun saveLastServerUrl(serverUrl: String) {
        prefs.edit().putString(KEY_SERVER_URL, serverUrl).apply()
        _state.value = readState()
    }

    fun updatePlayerSettings(
        preferDirectPlay: Boolean = current.preferDirectPlay,
        maxBitrateMbps: Int = current.maxBitrateMbps,
        useExternalVlc: Boolean = current.useExternalVlc,
        skipBackSeconds: Int = current.skipBackSeconds,
        skipForwardSeconds: Int = current.skipForwardSeconds,
        aspectMode: String = current.aspectMode,
        hudTimeoutSeconds: Int = current.hudTimeoutSeconds,
        creditsCountdownSeconds: Int = current.creditsCountdownSeconds,
        defaultSearchSource: String = current.defaultSearchSource,
        preferredAudioLang: String = current.preferredAudioLang,
        audioChannels: String = current.audioChannels,
        audioPassthrough: Boolean = current.audioPassthrough,
        audioNightMode: Boolean = current.audioNightMode,
        subtitleMode: String = current.subtitleMode,
        preferredSubtitleLang: String = current.preferredSubtitleLang,
        subtitleSizeSp: Float = current.subtitleSizeSp,
        subtitleStyle: String = current.subtitleStyle,
        subtitlePosition: String = current.subtitlePosition,
        screensaverMinutes: Int = current.screensaverMinutes,
        showRatingsOnCards: Boolean = current.showRatingsOnCards,
        dynamicAccent: Boolean = current.dynamicAccent,
        uiFontScale: Float = current.uiFontScale,
        autoRefreshRate: Boolean = current.autoRefreshRate,
        appLanguage: String = current.appLanguage
    ) {
        prefs.edit()
            .putBoolean(KEY_PREFER_DIRECT_PLAY, preferDirectPlay)
            .putInt(KEY_MAX_BITRATE_MBPS, maxBitrateMbps)
            .putBoolean(KEY_USE_EXTERNAL_VLC, useExternalVlc)
            .putInt(KEY_SKIP_BACK_SEC, skipBackSeconds)
            .putInt(KEY_SKIP_FWD_SEC, skipForwardSeconds)
            .putString(KEY_ASPECT_MODE, aspectMode)
            .putInt(KEY_HUD_TIMEOUT_SEC, hudTimeoutSeconds)
            .putInt(KEY_CREDITS_COUNTDOWN_SEC, creditsCountdownSeconds)
            .putString(KEY_DEFAULT_SEARCH_SOURCE, defaultSearchSource)
            .putString(KEY_PREF_AUDIO_LANG, preferredAudioLang)
            .putString(KEY_AUDIO_CHANNELS, audioChannels)
            .putBoolean(KEY_AUDIO_PASSTHROUGH, audioPassthrough)
            .putBoolean(KEY_AUDIO_NIGHT_MODE, audioNightMode)
            .putString(KEY_SUB_MODE, subtitleMode)
            .putString(KEY_PREF_SUB_LANG, preferredSubtitleLang)
            .putFloat(KEY_SUBTITLE_SIZE_SP, subtitleSizeSp)
            .putString(KEY_SUB_STYLE, subtitleStyle)
            .putString(KEY_SUB_POSITION, subtitlePosition)
            .putInt(KEY_SCREENSAVER_MINUTES, screensaverMinutes)
            .putBoolean(KEY_SHOW_RATINGS_CARDS, showRatingsOnCards)
            .putBoolean(KEY_DYNAMIC_ACCENT, dynamicAccent)
            .putFloat(KEY_UI_FONT_SCALE, uiFontScale)
            .putBoolean(KEY_AUTO_REFRESH_RATE, autoRefreshRate)
            .putString(KEY_APP_LANGUAGE, appLanguage)
            .apply()
        _state.value = readState()
    }

    fun updateElementumSettings(
        enabled: Boolean = current.elementumEnabled,
        url: String = current.elementumUrl,
        username: String = current.elementumUsername,
        password: String = current.elementumPassword
    ) {
        prefs.edit()
            .putBoolean(KEY_ELEMENTUM_ENABLED, enabled)
            .putString(KEY_ELEMENTUM_URL, url.trim())
            .putString(KEY_ELEMENTUM_USER, username.trim())
            .putString(KEY_ELEMENTUM_PASS, password)
            .apply()
        _state.value = readState()
    }

    fun getElementumFavorites(): List<com.cinefin.tv.data.api.ElementumMediaItem> {
        val raw = prefs.getString(KEY_ELEMENTUM_FAVORITES, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optInt("tmdbId", 0)
                val title = o.optString("title", "")
                if (id <= 0 || title.isBlank()) null
                else com.cinefin.tv.data.api.ElementumMediaItem(
                    tmdbId = id,
                    type = o.optString("type", "movie"),
                    title = title,
                    year = o.optInt("year", 0).takeIf { it > 0 },
                    overview = o.optString("overview", "").takeIf { it.isNotBlank() },
                    rating = o.optDouble("rating", 0.0).toFloat().takeIf { it > 0f },
                    posterUrl = o.optString("posterUrl", "").takeIf { it.isNotBlank() },
                    backdropUrl = o.optString("backdropUrl", "").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun isElementumFavorite(type: String, tmdbId: Int): Boolean {
        return getElementumFavorites().any { it.type == type && it.tmdbId == tmdbId }
    }

    fun toggleElementumFavorite(item: com.cinefin.tv.data.api.ElementumMediaItem): Boolean {
        val list = getElementumFavorites().toMutableList()
        val existingIdx = list.indexOfFirst { it.type == item.type && it.tmdbId == item.tmdbId }
        val added = if (existingIdx >= 0) {
            list.removeAt(existingIdx)
            false
        } else {
            list.add(0, item)
            true
        }
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("tmdbId", m.tmdbId)
                    put("type", m.type)
                    put("title", m.title)
                    put("year", m.year ?: 0)
                    put("overview", m.overview ?: "")
                    put("rating", (m.rating ?: 0f).toDouble())
                    put("posterUrl", m.posterUrl ?: "")
                    put("backdropUrl", m.backdropUrl ?: "")
                }
            )
        }
        prefs.edit().putString(KEY_ELEMENTUM_FAVORITES, arr.toString()).apply()
        _state.value = readState()
        return added
    }

    // ---- Elementum Continue Watching / Resume ----
    fun getElementumContinue(): List<ElementumContinueItem> {
        val raw = prefs.getString(KEY_ELEMENTUM_CONTINUE, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optInt("tmdbId", 0)
                val title = o.optString("title", "")
                if (id <= 0 || title.isBlank()) null
                else ElementumContinueItem(
                    tmdbId = id,
                    type = o.optString("type", "movie"),
                    title = title,
                    season = o.optInt("season", 0).takeIf { it > 0 },
                    episode = o.optInt("episode", 0).takeIf { it > 0 },
                    positionMs = o.optLong("positionMs", 0L),
                    durationMs = o.optLong("durationMs", 0L),
                    posterUrl = o.optString("posterUrl", "").takeIf { it.isNotBlank() },
                    year = o.optInt("year", 0).takeIf { it > 0 },
                    rating = o.optDouble("rating", 0.0).toFloat().takeIf { it > 0f },
                    updatedAt = o.optLong("updatedAt", 0L)
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun getElementumResumePosition(type: String, tmdbId: Int, season: Int? = null, episode: Int? = null): Long {
        val match = getElementumContinue().firstOrNull {
            it.type == type && it.tmdbId == tmdbId && it.season == season && it.episode == episode
        } ?: return 0L
        if (match.durationMs > 0L && match.positionMs.toFloat() / match.durationMs.toFloat() > 0.94f) return 0L
        return if (match.positionMs >= 15_000L) match.positionMs else 0L
    }

    fun saveElementumProgress(item: ElementumContinueItem) {
        val list = getElementumContinue().toMutableList()
        list.removeAll { it.type == item.type && it.tmdbId == item.tmdbId && it.season == item.season && it.episode == item.episode }
        val completed = item.durationMs > 0L && item.positionMs.toFloat() / item.durationMs.toFloat() > 0.94f
        if (!completed && item.positionMs >= 10_000L) {
            list.add(0, item.copy(updatedAt = System.currentTimeMillis()))
        }
        val trimmed = list.take(24)
        val arr = JSONArray()
        trimmed.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("tmdbId", m.tmdbId)
                    put("type", m.type)
                    put("title", m.title)
                    put("season", m.season ?: 0)
                    put("episode", m.episode ?: 0)
                    put("positionMs", m.positionMs)
                    put("durationMs", m.durationMs)
                    put("posterUrl", m.posterUrl ?: "")
                    put("year", m.year ?: 0)
                    put("rating", (m.rating ?: 0f).toDouble())
                    put("updatedAt", m.updatedAt)
                }
            )
        }
        prefs.edit().putString(KEY_ELEMENTUM_CONTINUE, arr.toString()).apply()
        _state.value = readState()
    }

    fun removeElementumContinue(type: String, tmdbId: Int, season: Int? = null, episode: Int? = null) {
        val list = getElementumContinue().filterNot {
            it.type == type && it.tmdbId == tmdbId && it.season == season && it.episode == episode
        }
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("tmdbId", m.tmdbId)
                    put("type", m.type)
                    put("title", m.title)
                    put("season", m.season ?: 0)
                    put("episode", m.episode ?: 0)
                    put("positionMs", m.positionMs)
                    put("durationMs", m.durationMs)
                    put("posterUrl", m.posterUrl ?: "")
                    put("year", m.year ?: 0)
                    put("rating", (m.rating ?: 0f).toDouble())
                    put("updatedAt", m.updatedAt)
                }
            )
        }
        prefs.edit().putString(KEY_ELEMENTUM_CONTINUE, arr.toString()).apply()
        _state.value = readState()
    }

    // ---- Elementum Per-Series / Per-Title Track Preferences ----
    private fun trackPrefKey(type: String, tmdbId: Int): String =
        "${if (type == "episode") "show" else type}-$tmdbId"

    fun getElementumTrackPref(type: String, tmdbId: Int): ElementumTrackPref? {
        val raw = prefs.getString(KEY_ELEMENTUM_TRACK_PREFS, "{}") ?: "{}"
        return runCatching {
            val root = JSONObject(raw)
            val o = root.optJSONObject(trackPrefKey(type, tmdbId)) ?: return@runCatching null
            ElementumTrackPref(
                audioLang = o.optString("audioLang", "").takeIf { it.isNotBlank() },
                subLang = o.optString("subLang", "").takeIf { it.isNotBlank() },
                subDisabled = o.optBoolean("subDisabled", false)
            )
        }.getOrNull()
    }

    fun saveElementumTrackPref(
        type: String,
        tmdbId: Int,
        audioLang: String? = null,
        subLang: String? = null,
        subDisabled: Boolean? = null
    ) {
        val key = trackPrefKey(type, tmdbId)
        val raw = prefs.getString(KEY_ELEMENTUM_TRACK_PREFS, "{}") ?: "{}"
        val root = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val existing = root.optJSONObject(key) ?: JSONObject()
        if (audioLang != null) existing.put("audioLang", audioLang)
        if (subLang != null) existing.put("subLang", subLang)
        if (subDisabled != null) existing.put("subDisabled", subDisabled)
        root.put(key, existing)
        prefs.edit().putString(KEY_ELEMENTUM_TRACK_PREFS, root.toString()).apply()
    }

    // ---- Per-Title Subtitle Offset Memory ----
    private fun subOffsetKey(type: String, tmdbId: Int, season: Int?, episode: Int?): String =
        if (season != null && episode != null) "$type-$tmdbId-s${season}e${episode}" else "$type-$tmdbId"

    fun getElementumSubOffset(type: String, tmdbId: Int, season: Int?, episode: Int?): Long {
        val raw = prefs.getString(KEY_ELEMENTUM_SUB_OFFSETS, "{}") ?: "{}"
        return runCatching {
            JSONObject(raw).optLong(subOffsetKey(type, tmdbId, season, episode), 0L)
        }.getOrDefault(0L)
    }

    fun saveElementumSubOffset(type: String, tmdbId: Int, season: Int?, episode: Int?, offsetMs: Long) {
        val raw = prefs.getString(KEY_ELEMENTUM_SUB_OFFSETS, "{}") ?: "{}"
        val root = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val key = subOffsetKey(type, tmdbId, season, episode)
        if (offsetMs == 0L) root.remove(key) else root.put(key, offsetMs)
        prefs.edit().putString(KEY_ELEMENTUM_SUB_OFFSETS, root.toString()).apply()
    }

    // ---- Per-Item / Per-Series Jellyfin Track Memory (Resume exact audio/subtitles) ----
    fun getJellyfinTrackPref(itemId: String, seriesId: String? = null): JellyfinTrackPref? {
        val raw = prefs.getString(KEY_JELLYFIN_TRACK_PREFS, "{}") ?: "{}"
        return runCatching {
            val root = JSONObject(raw)
            val obj = root.optJSONObject(itemId)
                ?: seriesId?.let { root.optJSONObject("series-$it") }
                ?: return@runCatching null
            JellyfinTrackPref(
                audioLang = obj.optString("audioLang").takeIf { it.isNotBlank() },
                audioLabel = obj.optString("audioLabel").takeIf { it.isNotBlank() },
                subLang = obj.optString("subLang").takeIf { it.isNotBlank() },
                subLabel = obj.optString("subLabel").takeIf { it.isNotBlank() },
                subDisabled = obj.optBoolean("subDisabled", false)
            )
        }.getOrNull()
    }

    fun saveJellyfinTrackPref(
        itemId: String,
        seriesId: String? = null,
        audioLang: String? = null,
        audioLabel: String? = null,
        subLang: String? = null,
        subLabel: String? = null,
        subDisabled: Boolean? = null
    ) {
        val raw = prefs.getString(KEY_JELLYFIN_TRACK_PREFS, "{}") ?: "{}"
        val root = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        fun applyTo(key: String) {
            val obj = root.optJSONObject(key) ?: JSONObject()
            if (audioLang != null) obj.put("audioLang", audioLang)
            if (audioLabel != null) obj.put("audioLabel", audioLabel)
            if (subLang != null) obj.put("subLang", subLang)
            if (subLabel != null) obj.put("subLabel", subLabel)
            if (subDisabled != null) obj.put("subDisabled", subDisabled)
            root.put(key, obj)
        }
        applyTo(itemId)
        if (!seriesId.isNullOrBlank()) applyTo("series-$seriesId")
        prefs.edit().putString(KEY_JELLYFIN_TRACK_PREFS, root.toString()).apply()
    }

    fun clearSession(keepServerUrl: Boolean = true, removeFromSaved: Boolean = false) {
        val currentUser = current.userId
        val currentServer = current.serverUrl
        if (removeFromSaved && currentUser.isNotBlank()) {
            writeProfiles(readProfiles().filterNot { it.userId == currentUser && it.serverUrl == currentServer })
        }
        val editor = prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USERNAME)
            .remove(KEY_SERVER_NAME)
        if (!keepServerUrl) {
            editor.remove(KEY_SERVER_URL)
        }
        editor.apply()
        _state.value = readState()
    }

    companion object {
        private const val PREFS_NAME = "cinefin_session_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_SERVER_NAME = "server_name"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_SAVED_PROFILES = "saved_profiles"
        private const val KEY_WATCHLIST_IDS = "watchlist_ids"
        private const val KEY_PREFER_DIRECT_PLAY = "prefer_direct_play"
        private const val KEY_MAX_BITRATE_MBPS = "max_bitrate_mbps"
        private const val KEY_USE_EXTERNAL_VLC = "use_external_vlc"
        private const val KEY_SKIP_BACK_SEC = "skip_back_sec"
        private const val KEY_SKIP_FWD_SEC = "skip_fwd_sec"
        private const val KEY_ASPECT_MODE = "aspect_mode"
        private const val KEY_HUD_TIMEOUT_SEC = "hud_timeout_sec"
        private const val KEY_CREDITS_COUNTDOWN_SEC = "credits_countdown_sec"
        private const val KEY_DEFAULT_SEARCH_SOURCE = "default_search_source"
        private const val KEY_JELLYFIN_TRACK_PREFS = "jellyfin_track_prefs"
        private const val KEY_PREF_AUDIO_LANG = "pref_audio_lang"
        private const val KEY_AUDIO_CHANNELS = "audio_channels"
        private const val KEY_AUDIO_PASSTHROUGH = "audio_passthrough"
        private const val KEY_AUDIO_NIGHT_MODE = "audio_night_mode"
        private const val KEY_SUB_MODE = "sub_mode"
        private const val KEY_PREF_SUB_LANG = "pref_sub_lang"
        private const val KEY_SUBTITLE_SIZE_SP = "subtitle_size_sp"
        private const val KEY_SUB_STYLE = "sub_style"
        private const val KEY_SUB_POSITION = "sub_position"
        private const val KEY_SCREENSAVER_MINUTES = "screensaver_minutes"
        private const val KEY_SHOW_RATINGS_CARDS = "show_ratings_cards"
        private const val KEY_DYNAMIC_ACCENT = "dynamic_accent"
        private const val KEY_UI_FONT_SCALE = "ui_font_scale"
        private const val KEY_AUTO_REFRESH_RATE = "auto_refresh_rate"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_ELEMENTUM_ENABLED = "elementum_enabled"
        private const val KEY_ELEMENTUM_URL = "elementum_url"
        private const val KEY_ELEMENTUM_USER = "elementum_user"
        private const val KEY_ELEMENTUM_PASS = "elementum_pass"
        private const val KEY_ELEMENTUM_FAVORITES = "elementum_favorites"
        private const val KEY_ELEMENTUM_CONTINUE = "elementum_continue"
        private const val KEY_ELEMENTUM_TRACK_PREFS = "elementum_track_prefs"
        private const val KEY_ELEMENTUM_SUB_OFFSETS = "elementum_sub_offsets"
    }
}
