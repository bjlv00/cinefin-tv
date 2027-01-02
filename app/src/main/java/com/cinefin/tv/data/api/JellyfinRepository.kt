package com.cinefin.tv.data.api

import com.cinefin.tv.data.local.SessionPreferences
import com.cinefin.tv.data.local.SessionState
import com.cinefin.tv.data.model.AuthenticationRequest
import com.cinefin.tv.data.model.AuthenticationResult
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.model.BaseItemPerson
import com.cinefin.tv.data.model.UserItemDataDto
import com.cinefin.tv.data.model.FiltersResponse
import com.cinefin.tv.data.model.MediaSegmentDto
import com.cinefin.tv.data.model.MediaSourceInfo
import com.cinefin.tv.data.model.MediaStream
import com.cinefin.tv.data.model.PlaybackInfoRequest
import com.cinefin.tv.data.model.PlaybackInfoResponse
import com.cinefin.tv.data.model.PlaybackProgressInfo
import com.cinefin.tv.data.model.PlaybackStartInfo
import com.cinefin.tv.data.model.PlaybackStopInfo
import com.cinefin.tv.data.model.PublicSystemInfo
import com.cinefin.tv.data.model.QuickConnectAuthRequest
import com.cinefin.tv.data.model.QuickConnectResult
import com.cinefin.tv.data.model.RemoteSubtitleInfo
import com.cinefin.tv.data.model.defaultTvDeviceProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@Serializable
data class HomeFeedData(
    val heroItems: List<BaseItemDto>,
    val resumeItems: List<BaseItemDto>,
    val nextUpItems: List<BaseItemDto>,
    val featuredCollections: List<BaseItemDto>,
    val collectionRows: List<Pair<BaseItemDto, List<BaseItemDto>>>,
    val latestMovies: List<BaseItemDto>,
    val latestSeries: List<BaseItemDto>,
    val libraries: List<BaseItemDto>,
    val anniversaryItems: List<BaseItemDto> = emptyList(),
    val seasonalTitle: String? = null,
    val seasonalItems: List<BaseItemDto> = emptyList(),
    val awardsTitle: String? = null,
    val awardsEyebrow: String? = null,
    val awardsItems: List<BaseItemDto> = emptyList(),
    val festivalTitle: String? = null,
    val festivalSubtitle: String? = null,
    val festivalItems: List<BaseItemDto> = emptyList(),
    val hiddenGems: List<BaseItemDto> = emptyList(),
    val watchlistItems: List<BaseItemDto> = emptyList(),
    val recommendedItems: List<BaseItemDto> = emptyList()
)

data class YearSummaryData(
    val year: Int,
    val totalMovies: Int,
    val totalEpisodes: Int,
    val totalHours: Int,
    val averageRating: Float?,
    val distinctCountries: Int,
    val topDirectors: List<Triple<String, String, Int>>, // id, name, count
    val topDecades: List<Pair<String, Int>>,
    val topGenres: List<Pair<String, Int>>
)

data class SearchResults(
    val movies: List<BaseItemDto> = emptyList(),
    val series: List<BaseItemDto> = emptyList(),
    val collections: List<BaseItemDto> = emptyList(),
    val people: List<BaseItemDto> = emptyList()
)

data class PlaybackPlan(
    val streamUrl: String,
    val isHls: Boolean,
    val playMethod: String,
    val mediaSource: MediaSourceInfo,
    val playSessionId: String?,
    val audioStreams: List<MediaStream>,
    val subtitleStreams: List<MediaStream>,
    val selectedAudioIndex: Int?,
    val selectedSubtitleIndex: Int?,
    val externalSubtitles: List<ExternalSubtitleTrack>
)

data class ExternalSubtitleTrack(
    val streamIndex: Int,
    val label: String,
    val language: String?,
    val url: String,
    val mimeType: String
)

@kotlinx.serialization.Serializable
private data class InsightsIndexRecord(
    val version: Int = 1,
    val key: String = "",
    val lastSyncAt: Long = 0L,
    val lastFullSyncAt: Long = 0L,
    val peopleMissing: Boolean = false,
    val items: List<BaseItemDto> = emptyList()
)

class JellyfinRepository(
    val prefs: SessionPreferences,
    private val cacheDir: File? = null
) {

    private fun homeCacheFile(): File? {
        val dir = cacheDir ?: return null
        val uid = session.userId.ifBlank { return null }
        val safeUid = uid.filter { it.isLetterOrDigit() }.take(16)
        return File(dir, "home_feed_cache_$safeUid.json")
    }

    fun loadCachedHomeFeed(): HomeFeedData? = runCatching {
        val file = homeCacheFile() ?: return@runCatching null
        if (!file.exists()) return@runCatching null
        json.decodeFromString<HomeFeedData>(file.readText())
    }.getOrNull()

    private fun saveHomeFeedCache(feed: HomeFeedData) {
        runCatching {
            val file = homeCacheFile() ?: return
            file.writeText(json.encodeToString(feed))
        }
    }

    val sessionFlow: StateFlow<SessionState> = prefs.state
    val session: SessionState get() = prefs.current

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val current = prefs.current
            val authHeader = buildString {
                append("MediaBrowser Client=\"Cinefin TV\", ")
                append("Device=\"Android TV\", ")
                append("DeviceId=\"${current.deviceId}\", ")
                append("Version=\"1.0.0\"")
                if (current.accessToken.isNotBlank()) {
                    append(", Token=\"${current.accessToken}\"")
                }
            }
            val request = chain.request().newBuilder()
                .header("Authorization", authHeader)
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .build()

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: JellyfinApi? = null

    @Volatile
    private var lastFestivalIndex: Int = -1

    private fun apiFor(rawUrl: String = prefs.current.serverUrl): JellyfinApi {
        val normalized = normalizeServerUrl(rawUrl)
        if (normalized.isBlank()) throw IllegalStateException("URL de servidor no configurada")
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalized) return existing
        val retrofit = Retrofit.Builder()
            .baseUrl("$normalized/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        val created = retrofit.create(JellyfinApi::class.java)
        cachedBaseUrl = normalized
        cachedApi = created
        return created
    }

    fun normalizeServerUrl(raw: String): String {
        var url = raw.trim().trimEnd('/')
        if (url.isBlank()) return ""
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            url = "http://$url"
        }
        return url
    }

    // ---- Auth & Server ----

    suspend fun testServer(rawUrl: String): Result<PublicSystemInfo> = runCatching {
        val normalized = normalizeServerUrl(rawUrl)
        val info = apiFor(normalized).getPublicSystemInfo()
        prefs.saveLastServerUrl(normalized)
        info
    }

    suspend fun isQuickConnectEnabled(rawUrl: String): Boolean {
        return runCatching { apiFor(normalizeServerUrl(rawUrl)).isQuickConnectEnabled() }.getOrDefault(false)
    }

    suspend fun initiateQuickConnect(rawUrl: String): Result<QuickConnectResult> = runCatching {
        apiFor(normalizeServerUrl(rawUrl)).initiateQuickConnect()
    }

    suspend fun checkQuickConnect(rawUrl: String, secret: String): Result<QuickConnectResult> = runCatching {
        apiFor(normalizeServerUrl(rawUrl)).checkQuickConnect(secret)
    }

    suspend fun completeQuickConnectLogin(rawUrl: String, secret: String, serverName: String): Result<AuthenticationResult> = runCatching {
        val normalized = normalizeServerUrl(rawUrl)
        val result = apiFor(normalized).authenticateWithQuickConnect(QuickConnectAuthRequest(secret))
        prefs.saveSession(
            serverUrl = normalized,
            accessToken = result.accessToken,
            userId = result.user.id,
            username = result.user.name,
            serverName = serverName
        )
        result
    }

    suspend fun login(rawUrl: String, username: String, password: String): Result<AuthenticationResult> = runCatching {
        val normalized = normalizeServerUrl(rawUrl)
        val api = apiFor(normalized)
        val serverName = runCatching { api.getPublicSystemInfo().serverName }.getOrNull() ?: "Jellyfin"
        val auth = api.authenticateByName(AuthenticationRequest(username = username.trim(), password = password))
        prefs.saveSession(
            serverUrl = normalized,
            accessToken = auth.accessToken,
            userId = auth.user.id,
            username = auth.user.name,
            serverName = serverName
        )
        auth
    }

    fun logout(keepServerUrl: Boolean = true, removeFromSaved: Boolean = false) {
        prefs.clearSession(keepServerUrl = keepServerUrl, removeFromSaved = removeFromSaved)
    }

    fun switchProfile(profile: com.cinefin.tv.data.local.SavedProfile) {
        cachedApi = null
        cachedBaseUrl = null
        prefs.switchProfile(profile)
    }

    // ---- Image URLs ----

    fun primaryImageUrl(item: BaseItemDto, maxWidth: Int = 400): String? {
        val tag = item.imageTags["Primary"] ?: return null
        return imageUrl(item.id, "Primary", tag, maxWidth)
    }

    fun seriesPrimaryImageUrl(item: BaseItemDto, maxWidth: Int = 400): String? {
        val sid = item.seriesId
        val stag = item.seriesPrimaryImageTag
        if (sid != null && stag != null) return imageUrl(sid, "Primary", stag, maxWidth)
        return primaryImageUrl(item, maxWidth)
    }

    fun backdropImageUrl(item: BaseItemDto, maxWidth: Int = 1600): String? {
        val ownTag = item.backdropImageTags.firstOrNull()
        if (ownTag != null) return imageUrl(item.id, "Backdrop", ownTag, maxWidth)
        val parentId = item.parentBackdropItemId
        val parentTag = item.parentBackdropImageTags.firstOrNull()
        if (parentId != null && parentTag != null) return imageUrl(parentId, "Backdrop", parentTag, maxWidth)
        val thumbTag = item.imageTags["Thumb"]
        if (thumbTag != null) return imageUrl(item.id, "Thumb", thumbTag, maxWidth)
        return primaryImageUrl(item, maxWidth)
    }

    fun thumbOrBackdropUrl(item: BaseItemDto, maxWidth: Int = 720): String? {
        item.imageTags["Thumb"]?.let { return imageUrl(item.id, "Thumb", it, maxWidth) }
        val pThumbId = item.parentThumbItemId
        val pThumbTag = item.parentThumbImageTag
        if (pThumbId != null && pThumbTag != null) return imageUrl(pThumbId, "Thumb", pThumbTag, maxWidth)
        item.backdropImageTags.firstOrNull()?.let { return imageUrl(item.id, "Backdrop", it, maxWidth) }
        val pBackId = item.parentBackdropItemId
        val pBackTag = item.parentBackdropImageTags.firstOrNull()
        if (pBackId != null && pBackTag != null) return imageUrl(pBackId, "Backdrop", pBackTag, maxWidth)
        return primaryImageUrl(item, maxWidth)
    }

    fun logoImageUrl(item: BaseItemDto, maxWidth: Int = 600): String? {
        item.imageTags["Logo"]?.let { return imageUrl(item.id, "Logo", it, maxWidth) }
        val pId = item.parentLogoItemId
        val pTag = item.parentLogoImageTag
        if (pId != null && pTag != null) return imageUrl(pId, "Logo", pTag, maxWidth)
        return null
    }

    fun personImageUrl(personId: String, tag: String?, maxWidth: Int = 300): String? {
        if (tag.isNullOrBlank()) return null
        return imageUrl(personId, "Primary", tag, maxWidth)
    }

    private fun imageUrl(itemId: String, type: String, tag: String, maxWidth: Int): String? {
        val base = prefs.current.serverUrl.trimEnd('/')
        if (base.isBlank()) return null
        return "$base/Items/$itemId/Images/$type?tag=$tag&maxWidth=$maxWidth&quality=88"
    }

    // ---- Content Queries ----

    suspend fun getLibraries(): Result<List<BaseItemDto>> = runCatching {
        apiFor().getUserViews(session.userId).items
            .filter { it.collectionType?.lowercase() !in setOf("playlists", "livetv") }
    }

    suspend fun getHomeFeed(): Result<HomeFeedData> = runCatching {
        val api = apiFor()
        val uid = session.userId
        coroutineScope {
            val librariesDef = async {
                runCatching {
                    api.getUserViews(uid).items.filter {
                        it.collectionType?.lowercase() !in setOf("playlists", "livetv")
                    }
                }.getOrDefault(emptyList())
            }
            val resumeDef = async {
                runCatching { api.getResumeItems(uid, limit = 16).items }.getOrDefault(emptyList())
            }
            val nextUpDef = async {
                runCatching { api.getNextUp(uid, limit = 12).items }.getOrDefault(emptyList())
            }
            val latestMoviesDef = async {
                runCatching {
                    api.getItems(
                        userId = uid,
                        includeItemTypes = "Movie",
                        recursive = true,
                        sortBy = "DateCreated,SortName",
                        sortOrder = "Descending",
                        limit = 40
                    ).items
                }.getOrDefault(emptyList())
            }
            val latestSeriesDef = async {
                runCatching {
                    api.getLatestItems(uid, includeItemTypes = "Series", limit = 16)
                }.getOrDefault(emptyList())
            }
            val collectionsDef = async {
                runCatching {
                    api.getItems(
                        userId = uid,
                        includeItemTypes = "BoxSet",
                        sortBy = "Random",
                        limit = 24
                    ).items
                }.getOrDefault(emptyList())
            }

            val poolDef = async {
                runCatching {
                    api.getItems(
                        userId = uid,
                        includeItemTypes = "Movie",
                        recursive = true,
                        sortBy = "Random",
                        limit = 380
                    ).items
                }.getOrDefault(emptyList())
            }
            val playedMoviesDef = async {
                runCatching {
                    api.getItems(
                        userId = uid,
                        includeItemTypes = "Movie",
                        recursive = true,
                        filters = "IsPlayed",
                        sortBy = "DatePlayed",
                        sortOrder = "Descending",
                        limit = 80
                    ).items
                }.getOrDefault(emptyList())
            }

            val collections = collectionsDef.await()
            val latestMovies = latestMoviesDef.await()
            val latestSeries = latestSeriesDef.await()
            val resume = resumeDef.await()
            val nextUp = nextUpDef.await()
            val libraries = librariesDef.await()
            val playedMovies = playedMoviesDef.await()
            val discoveryPool = (poolDef.await() + latestMovies).distinctBy { it.id }

            // Efemérides: "Tal día como hoy se estrenó..." (same month-day from PremiereDate)
            val today = java.util.Calendar.getInstance()
            val todayMonth = today.get(java.util.Calendar.MONTH) + 1
            val todayDay = today.get(java.util.Calendar.DAY_OF_MONTH)
            val mmdd = String.format("-%02d-%02d", todayMonth, todayDay)
            val anniversaryItems = discoveryPool
                .filter { it.premiereDate?.contains(mmdd) == true }
                .sortedByDescending { it.communityRating ?: 0f }
                .take(14)

            // Seasonal automatic rows (Navidad in December, Halloween in October)
            var seasonalTitle: String? = null
            var seasonalItems: List<BaseItemDto> = emptyList()
            when (todayMonth) {
                12 -> {
                    val xmasKeywords = listOf("navidad", "christmas", "xmas", "noel", "nochebuena", "santa", "plácido", "belén", "villancico", "invierno", "scrooge")
                    seasonalItems = discoveryPool.filter { dto ->
                        val text = "${dto.name} ${dto.originalTitle.orEmpty()} ${dto.overview.orEmpty()}".lowercase()
                        xmasKeywords.any { text.contains(it) }
                    }.sortedByDescending { it.communityRating ?: 0f }.take(16)
                    if (seasonalItems.isNotEmpty()) seasonalTitle = "Especial Navidad"
                }
                10 -> {
                    seasonalItems = discoveryPool.filter { dto ->
                        dto.genres.any { it.equals("Horror", true) || it.equals("Terror", true) } ||
                            dto.name.lowercase().contains("halloween")
                    }.sortedByDescending { it.communityRating ?: 0f }.take(16)
                    if (seasonalItems.isNotEmpty()) seasonalTitle = "Noche de Halloween"
                }
            }

            // Premios del año en curso cuando toquen (Goya, Oscar, Cannes, Venecia/San Sebastián)
            val currentYear = today.get(java.util.Calendar.YEAR)
            val recentAwardPool = discoveryPool.filter { (it.productionYear ?: 0) >= currentYear - 1 }
            var awardsTitle: String? = null
            var awardsEyebrow: String? = null
            var awardsItems: List<BaseItemDto> = emptyList()
            when (todayMonth) {
                1 -> {
                    awardsTitle = "Premios Goya $currentYear"
                    awardsEyebrow = "TEMPORADA DE PREMIOS"
                    awardsItems = (recentAwardPool.filter { dto ->
                        dto.normalizedCountries.any { it.equals("España", true) } ||
                            dto.overview.orEmpty().lowercase().contains("goya")
                    }.ifEmpty { discoveryPool.filter { it.overview.orEmpty().lowercase().contains("goya") } })
                        .sortedByDescending { it.communityRating ?: 0f }.take(16)
                }
                2 -> {
                    awardsTitle = "Goya y Oscar $currentYear"
                    awardsEyebrow = "TEMPORADA DE PREMIOS"
                    awardsItems = recentAwardPool
                        .filter { (it.communityRating ?: 0f) >= 6.5f }
                        .sortedByDescending { it.communityRating ?: 0f }.take(16)
                }
                3 -> {
                    awardsTitle = "Camino a los Oscar $currentYear"
                    awardsEyebrow = "TEMPORADA DE PREMIOS"
                    awardsItems = recentAwardPool
                        .sortedByDescending { (it.criticRating ?: 0f) + ((it.communityRating ?: 0f) * 10f) }
                        .take(16)
                }
                5 -> {
                    awardsTitle = "Cannes $currentYear · Selección"
                    awardsEyebrow = "TEMPORADA DE PREMIOS"
                    awardsItems = discoveryPool.filter { dto ->
                        val t = "${dto.name} ${dto.overview.orEmpty()}".lowercase()
                        t.contains("cannes") || t.contains("palma de oro") || t.contains("palme d'or")
                    }.sortedByDescending { it.communityRating ?: 0f }.take(16)
                }
                9 -> {
                    awardsTitle = "Venecia y San Sebastián $currentYear"
                    awardsEyebrow = "TEMPORADA DE PREMIOS"
                    awardsItems = discoveryPool.filter { dto ->
                        val t = "${dto.name} ${dto.overview.orEmpty()}".lowercase()
                        t.contains("venecia") || t.contains("venice") || t.contains("san sebastián") ||
                            t.contains("donostia") || t.contains("león de oro") || t.contains("concha de oro")
                    }.sortedByDescending { it.communityRating ?: 0f }.take(16)
                }
            }

            // Fila siempre presente con un festival distinto cada vez que se recarga Inicio
            data class FestivalSpec(
                val title: String,
                val subtitle: String,
                val keywords: List<String>,
                val countries: Set<String>,
                val genres: Set<String> = emptySet()
            )
            val festivals = listOf(
                FestivalSpec(
                    "Festival de Cannes",
                    "PALMA DE ORO · CINE DE AUTOR",
                    listOf("cannes", "palma de oro", "palme d'or"),
                    setOf("Francia", "Italia", "Bélgica", "Japón", "Irán", "Corea del Sur")
                ),
                FestivalSpec(
                    "Mostra de Venecia",
                    "LEÓN DE ORO · CLÁSICOS Y AUTORES",
                    listOf("venecia", "venice", "mostra", "león de oro", "golden lion"),
                    setOf("Italia", "Francia", "Reino Unido", "EE. UU.")
                ),
                FestivalSpec(
                    "Berlinale",
                    "OSO DE ORO · CINE DEL MUNDO",
                    listOf("berlín", "berlinale", "oso de oro", "golden bear"),
                    setOf("Alemania", "RFA", "RDA", "Austria", "Suiza", "Polonia", "Irán")
                ),
                FestivalSpec(
                    "Festival de San Sebastián",
                    "CONCHA DE ORO · DONOSTIA",
                    listOf("san sebastián", "donostia", "concha de oro", "zabaltegi"),
                    setOf("España", "Argentina", "México", "Chile", "Francia")
                ),
                FestivalSpec(
                    "Festival de Locarno",
                    "LEOPARDO DE ORO · CINE LIBRE",
                    listOf("locarno", "leopardo de oro"),
                    setOf("Suiza", "Japón", "Portugal", "Francia", "Alemania")
                ),
                FestivalSpec(
                    "Karlovy Vary",
                    "EUROPA CENTRAL Y DEL ESTE",
                    listOf("karlovy", "praga"),
                    setOf("URSS", "Rusia", "Polonia", "Checoslovaquia", "Chequia", "Hungría", "Rumanía", "Yugoslavia")
                ),
                FestivalSpec(
                    "Festival de Busan",
                    "LO MEJOR DEL CINE ASIÁTICO",
                    listOf("busan", "pusan"),
                    setOf("Corea del Sur", "Japón", "Hong Kong", "Taiwán", "China")
                ),
                FestivalSpec(
                    "Festival de Sundance",
                    "CINE INDEPENDIENTE",
                    listOf("sundance", "independent"),
                    setOf("EE. UU.", "Canadá"),
                    setOf("Drama", "Comedy", "Comedia")
                ),
                FestivalSpec(
                    "Festival de Sitges",
                    "FANTÁSTICO, TERROR Y CIENCIA FICCIÓN",
                    listOf("sitges"),
                    emptySet(),
                    setOf("Horror", "Terror", "Science Fiction", "Ciencia ficción", "Fantasy", "Fantasía", "Thriller")
                )
            )
            val candidateIndices = festivals.indices.filter { it != lastFestivalIndex }
            val chosenIdx = candidateIndices.random()
            lastFestivalIndex = chosenIdx
            val chosenFestival = festivals[chosenIdx]

            val festByKeyword = discoveryPool.filter { dto ->
                val text = "${dto.name} ${dto.originalTitle.orEmpty()} ${dto.overview.orEmpty()} ${dto.tags.joinToString(" ")}".lowercase()
                chosenFestival.keywords.any { text.contains(it) }
            }
            val festByStyle = discoveryPool.filter { dto ->
                val countryOk = chosenFestival.countries.isEmpty() || dto.normalizedCountries.any { it in chosenFestival.countries }
                val genreOk = chosenFestival.genres.isEmpty() || dto.genres.any { g ->
                    chosenFestival.genres.any { g.equals(it, ignoreCase = true) }
                }
                countryOk && genreOk && (dto.communityRating ?: 0f) >= 6.8f
            }.sortedByDescending { it.communityRating ?: 0f }

            val festivalItems = (festByKeyword + festByStyle)
                .distinctBy { it.id }
                .take(16)

            // Joyas por descubrir: unwatched movies with IMDb >= 7.7
            val hiddenGems = discoveryPool
                .filter { !it.isPlayed && (it.communityRating ?: 0f) >= 7.7f }
                .sortedByDescending { it.communityRating ?: 0f }
                .take(16)

            // Watchlist ("Ver más tarde")
            val wlIds = prefs.current.watchlistIds
            val watchlistItems = if (wlIds.isNotEmpty()) {
                wlIds.take(24).map { id ->
                    async { runCatching { api.getItemDetail(uid, id) }.getOrNull() }
                }.mapNotNull { it.await() }
            } else emptyList()

            // Pick 3 featured collections to preview inline as editorial Filmin cycles
            val previewCollections = collections
                .filter { it.hasPrimaryImage || it.hasBackdrop }
                .ifEmpty { collections }
                .take(3)

            val collectionRows = previewCollections.map { col ->
                async {
                    val items = runCatching {
                        api.getItems(
                            userId = uid,
                            parentId = col.id,
                            recursive = false,
                            sortBy = "ProductionYear,SortName",
                            sortOrder = "Descending",
                            limit = 16
                        ).items
                    }.getOrDefault(emptyList())
                    col to items
                }
            }.map { it.await() }.filter { it.second.isNotEmpty() }

            // Hero recommendations: daily rotating selection seeded by YYYYMMDD keeping high-IMDb quality criteria
            val daySeed = today.get(java.util.Calendar.YEAR) * 10000 + todayMonth * 100 + todayDay
            val recentCurated = latestMovies
                .distinctBy { it.id }
                .filter { it.hasBackdrop && (it.communityRating ?: 0f) >= 6.8f }
                .sortedByDescending { it.communityRating ?: 0f }
                .take(20)
            val acclaimedPool = discoveryPool
                .filter { it.hasBackdrop && (it.communityRating ?: 0f) >= 7.5f }
                .sortedByDescending { it.communityRating ?: 0f }
                .take(30)
            val heroCandidates = (recentCurated + acclaimedPool)
                .distinctBy { it.id }
                .ifEmpty { latestMovies.filter { it.hasBackdrop } }
                .ifEmpty { latestMovies }
            val heroPool = heroCandidates
                .shuffled(kotlin.random.Random(daySeed))
                .take(6)

            // Personalized daily picks based on actual watch history (genres, decades, directors)
            val recommendedItems = if (playedMovies.size >= 2) {
                val gW = mutableMapOf<String, Int>()
                val dW = mutableMapOf<Int, Int>()
                val dirW = mutableMapOf<String, Int>()
                playedMovies.forEach { pm ->
                    pm.genres.forEach { g -> gW[g] = (gW[g] ?: 0) + 1 }
                    pm.productionYear?.let { y -> val dec = (y / 10) * 10; dW[dec] = (dW[dec] ?: 0) + 1 }
                    pm.people.filter { it.type.equals("Director", true) }.forEach { p ->
                        dirW[p.id] = (dirW[p.id] ?: 0) + 2
                    }
                }
                val rnd = kotlin.random.Random(daySeed)
                discoveryPool.filter { !it.isPlayed }.map { m ->
                    var sc = 0.0
                    m.genres.forEach { g -> sc += (gW[g] ?: 0) * 1.4 }
                    m.productionYear?.let { y -> sc += (dW[(y / 10) * 10] ?: 0) * 0.9 }
                    m.people.filter { it.type.equals("Director", true) }.forEach { p ->
                        sc += (dirW[p.id] ?: 0) * 3.0
                    }
                    sc += (m.communityRating ?: 0f) * 0.45
                    sc += rnd.nextDouble() * 3.0
                    m to sc
                }.sortedByDescending { it.second }.take(16).map { it.first }
            } else emptyList()

            HomeFeedData(
                heroItems = heroPool,
                resumeItems = resume,
                nextUpItems = nextUp,
                featuredCollections = collections,
                collectionRows = collectionRows,
                latestMovies = latestMovies.take(20),
                latestSeries = latestSeries,
                libraries = libraries,
                anniversaryItems = anniversaryItems,
                seasonalTitle = seasonalTitle,
                seasonalItems = seasonalItems,
                awardsTitle = awardsTitle,
                awardsEyebrow = awardsEyebrow,
                awardsItems = awardsItems,
                festivalTitle = chosenFestival.title,
                festivalSubtitle = chosenFestival.subtitle,
                festivalItems = festivalItems,
                hiddenGems = hiddenGems,
                watchlistItems = watchlistItems,
                recommendedItems = recommendedItems
            ).also { saveHomeFeedCache(it) }
        }
    }

    suspend fun getAllCollections(
        sortBy: String = "SortName",
        sortOrder: String = "Ascending",
        limit: Int = 200
    ): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "BoxSet",
            recursive = true,
            sortBy = sortBy,
            sortOrder = sortOrder,
            limit = limit
        ).items
    }

    suspend fun getCollectionItems(
        collectionId: String,
        sortBy: String = "ProductionYear,SortName",
        sortOrder: String = "Ascending"
    ): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            parentId = collectionId,
            recursive = false,
            sortBy = sortBy,
            sortOrder = sortOrder,
            limit = 250
        ).items
    }

    suspend fun getLibraryItems(
        parentId: String? = null,
        includeItemTypes: String? = null,
        sortBy: String = "DateCreated,SortName",
        sortOrder: String = "Descending",
        genres: String? = null,
        years: String? = null,
        personIds: String? = null,
        isFavorite: Boolean? = null,
        startIndex: Int = 0,
        limit: Int = 60
    ): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            parentId = parentId,
            includeItemTypes = includeItemTypes,
            recursive = true,
            sortBy = sortBy,
            sortOrder = sortOrder,
            startIndex = startIndex,
            limit = limit,
            genres = genres,
            years = years,
            personIds = personIds,
            isFavorite = isFavorite
        ).items
    }

    suspend fun getLibraryFilters(
        parentId: String? = null,
        includeItemTypes: String? = null
    ): Result<FiltersResponse> = runCatching {
        val api = apiFor()
        val uid = session.userId
        val fromFilters = runCatching {
            api.getFilters(userId = uid, parentId = parentId, includeItemTypes = includeItemTypes)
        }.getOrNull()

        if (fromFilters != null && fromFilters.genres.isNotEmpty()) {
            return@runCatching fromFilters
        }

        val fallbackGenres = runCatching {
            api.getGenres(
                userId = uid,
                parentId = parentId,
                includeItemTypes = includeItemTypes
            ).items.map { it.name }.filter { it.isNotBlank() }.distinct()
        }.getOrDefault(emptyList())

        (fromFilters ?: FiltersResponse()).copy(genres = fallbackGenres)
    }

    suspend fun getDirectors(searchTerm: String? = null, limit: Int = 40): Result<List<BaseItemDto>> = runCatching {
        apiFor().getPersons(
            userId = session.userId,
            searchTerm = searchTerm?.takeIf { it.isNotBlank() },
            personTypes = "Director",
            limit = limit
        ).items
    }

    suspend fun getItemDetail(itemId: String): Result<BaseItemDto> = runCatching {
        apiFor().getItemDetail(session.userId, itemId)
    }

    suspend fun getPersonDetail(personId: String): Result<BaseItemDto> = runCatching {
        apiFor().getItemDetail(
            userId = session.userId,
            itemId = personId,
            fields = "Overview,PremiereDate,EndDate,ProductionLocations,PrimaryImageTag"
        )
    }

    suspend fun getRelatedDirectors(
        personId: String,
        directedItems: List<BaseItemDto>,
        limit: Int = 10
    ): List<Triple<String, String, Pair<String?, String>>> = runCatching {
        if (directedItems.isEmpty()) return@runCatching emptyList()
        val topGenres = directedItems.flatMap { it.genres }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(2).map { it.key }
        val topCountries = directedItems.flatMap { it.normalizedCountries }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(2).map { it.key }.toSet()
        val genreParam = topGenres.joinToString("|").takeIf { it.isNotBlank() }
        val candidates = apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "Movie",
            recursive = true,
            genres = genreParam,
            sortBy = "CommunityRating,SortName",
            sortOrder = "Descending",
            limit = 100
        ).items
        data class DirScore(val id: String, val name: String, var imgTag: String?, var score: Int, val reasons: MutableSet<String>)
        val scores = LinkedHashMap<String, DirScore>()
        val targetYears = directedItems.mapNotNull { it.productionYear }.takeIf { it.isNotEmpty() }
        val avgYear = targetYears?.average()
        for (m in candidates) {
            val sharedCountry = m.normalizedCountries.any { it in topCountries }
            val sharedGenre = m.genres.firstOrNull { it in topGenres }
            val sameEra = avgYear != null && m.productionYear != null && kotlin.math.abs(m.productionYear - avgYear) <= 18
            for (d in m.directors) {
                if (d.id.isBlank() || d.id == personId) continue
                val entry = scores.getOrPut(d.id) { DirScore(d.id, d.name, d.primaryImageTag, 0, LinkedHashSet()) }
                if (entry.imgTag.isNullOrBlank() && !d.primaryImageTag.isNullOrBlank()) entry.imgTag = d.primaryImageTag
                entry.score += 1 + (if (sharedCountry) 3 else 0) + (if (sameEra) 1 else 0)
                if (sharedCountry) m.normalizedCountries.firstOrNull { it in topCountries }?.let { entry.reasons.add(it) }
                if (sharedGenre != null && entry.reasons.size < 2) entry.reasons.add(sharedGenre)
            }
        }
        scores.values
            .sortedByDescending { it.score }
            .take(limit)
            .map { Triple(it.id, it.name, it.imgTag to it.reasons.take(2).joinToString(" · ")) }
    }.getOrDefault(emptyList())

    // ---- SyncPlay (Ver en grupo) ----
    suspend fun listSyncPlayGroups(): List<Pair<String, String>> = runCatching {
        val arr = apiFor().listSyncPlayGroups()
        arr.mapNotNull { el ->
            val obj = el as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            val id = obj["GroupId"]?.toString()?.trim('"') ?: return@mapNotNull null
            val name = obj["GroupName"]?.toString()?.trim('"') ?: id
            id to name
        }
    }.getOrDefault(emptyList())

    suspend fun createSyncPlayGroup(name: String): Result<Unit> = runCatching {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("GroupName", kotlinx.serialization.json.JsonPrimitive(name.ifBlank { "Cinefin" }))
        }
        apiFor().createSyncPlayGroup(body)
        Unit
    }

    suspend fun joinSyncPlayGroup(groupId: String): Result<Unit> = runCatching {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("GroupId", kotlinx.serialization.json.JsonPrimitive(groupId))
        }
        apiFor().joinSyncPlayGroup(body)
        Unit
    }

    suspend fun leaveSyncPlayGroup(): Result<Unit> = runCatching {
        apiFor().leaveSyncPlayGroup()
        Unit
    }

    suspend fun syncPlayPause() { runCatching { apiFor().syncPlayPause() } }
    suspend fun syncPlayUnpause() { runCatching { apiFor().syncPlayUnpause() } }
    suspend fun syncPlaySeek(positionTicks: Long) {
        runCatching {
            val body = kotlinx.serialization.json.buildJsonObject {
                put("PositionTicks", kotlinx.serialization.json.JsonPrimitive(positionTicks.coerceAtLeast(0L)))
            }
            apiFor().syncPlaySeek(body)
        }
    }

    suspend fun getCollectionsForItem(itemId: String): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "BoxSet",
            recursive = true,
            listItemIds = itemId,
            sortBy = "SortName",
            sortOrder = "Ascending",
            limit = 40
        ).items
    }

    suspend fun getScreensaverItems(limit: Int = 35): Result<List<BaseItemDto>> = runCatching {
        val candidates = apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "Movie",
            recursive = true,
            sortBy = "Random",
            limit = limit
        ).items
        candidates.filter { it.hasBackdrop }.ifEmpty { candidates }
    }

    suspend fun getWatchHistory(limit: Int = 120): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "Movie,Episode",
            recursive = true,
            filters = "IsPlayed",
            sortBy = "DatePlayed",
            sortOrder = "Descending",
            limit = limit
        ).items
    }

    suspend fun getFavorites(limit: Int = 200): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "Movie,Series",
            recursive = true,
            filters = "IsFavorite",
            sortBy = "DateCreated,SortName",
            sortOrder = "Descending",
            limit = limit
        ).items
    }

    private val insightsMutex = kotlinx.coroutines.sync.Mutex()
    private val insightsSyncMutex = kotlinx.coroutines.sync.Mutex()
    @Volatile private var insightsCacheKey: String = ""
    @Volatile private var insightsCacheItems: List<BaseItemDto>? = null
    @Volatile var insightsPeopleMissing: Boolean = false
        private set
    @Volatile var insightsLastSyncAt: Long = 0L
        private set
    @Volatile private var insightsLastFullSyncAt: Long = 0L

    private fun insightsCacheFile(): File? {
        val dir = cacheDir ?: return null
        val uid = session.userId.ifBlank { return null }
        val srvHash = session.serverUrl.hashCode().toUInt().toString(16)
        val safeUid = uid.filter { it.isLetterOrDigit() }.take(16)
        return File(dir, "cinefin_insights_v1_${srvHash}_$safeUid.json")
    }

    private fun compactInsightsItem(m: BaseItemDto): BaseItemDto = BaseItemDto(
        id = m.id,
        name = m.name,
        type = "Movie",
        productionYear = m.productionYear,
        premiereDate = m.premiereDate,
        communityRating = m.communityRating,
        runTimeTicks = m.runTimeTicks,
        genres = m.genres.take(6),
        productionLocations = m.productionLocations.take(6),
        imageTags = m.imageTags["Primary"]?.let { mapOf("Primary" to it) } ?: emptyMap(),
        userData = UserItemDataDto(played = m.isPlayed),
        people = m.people.take(14).filter { it.id.isNotBlank() && it.name.isNotBlank() }.map { p ->
            BaseItemPerson(name = p.name, id = p.id, type = p.type, primaryImageTag = p.primaryImageTag)
        }
    )

    private fun readInsightsDisk(expectedKey: String): InsightsIndexRecord? = runCatching {
        val file = insightsCacheFile() ?: return@runCatching null
        if (!file.exists()) return@runCatching null
        val rec = json.decodeFromString<InsightsIndexRecord>(file.readText())
        if (rec.version == 1 && rec.key == expectedKey && rec.items.isNotEmpty()) rec else null
    }.getOrNull()

    private fun writeInsightsDisk(rec: InsightsIndexRecord) {
        runCatching {
            val file = insightsCacheFile() ?: return
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(rec))
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) tmp.copyTo(file, overwrite = true).also { tmp.delete() }
        }
    }

    fun clearInsightsCache(wipeDisk: Boolean = true) {
        if (wipeDisk) runCatching { insightsCacheFile()?.delete() }
        insightsCacheKey = ""
        insightsCacheItems = null
        insightsPeopleMissing = false
        insightsLastSyncAt = 0L
        insightsLastFullSyncAt = 0L
    }

    private suspend fun fetchInsightsFullInternal(
        maxTotal: Int = 2500,
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): Pair<List<BaseItemDto>, Boolean> {
        val api = apiFor()
        val all = ArrayList<BaseItemDto>()
        var pageSize = 150
        var startIndex = 0
        var totalCount: Int? = null
        var useLiteFields = false
        var peopleMissing = false

        suspend fun fetchPage(start: Int, lim: Int, lite: Boolean) = api.getItems(
            userId = session.userId,
            includeItemTypes = "Movie",
            recursive = true,
            sortBy = "ProductionYear,SortName",
            sortOrder = "Ascending",
            startIndex = start,
            limit = lim,
            fields = if (lite) JellyfinApi.INSIGHTS_FIELDS_LITE else JellyfinApi.INSIGHTS_FIELDS,
            enableUserData = true,
            enableImageTypes = "Primary"
        )

        while (startIndex < maxTotal) {
            val res = try {
                fetchPage(startIndex, pageSize, useLiteFields)
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (pageSize > 50) {
                    pageSize = 50
                    try {
                        fetchPage(startIndex, pageSize, useLiteFields)
                    } catch (e2: Throwable) {
                        if (e2 is kotlinx.coroutines.CancellationException) throw e2
                        if (!useLiteFields) {
                            useLiteFields = true
                            peopleMissing = true
                            fetchPage(startIndex, pageSize, true)
                        } else throw e2
                    }
                } else if (!useLiteFields) {
                    useLiteFields = true
                    peopleMissing = true
                    fetchPage(startIndex, pageSize, true)
                } else throw e
            }
            if (res.totalRecordCount > 0) totalCount = res.totalRecordCount
            if (res.items.isEmpty()) break
            res.items.forEach { all.add(compactInsightsItem(it)) }
            startIndex += res.items.size
            onProgress?.invoke(all.size, (totalCount ?: all.size).coerceAtMost(maxTotal))
            if (totalCount != null && startIndex >= totalCount) break
        }
        return all.distinctBy { it.id } to peopleMissing
    }

    suspend fun getLibraryMoviesForInsights(
        maxTotal: Int = 2500,
        forceFull: Boolean = false,
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): Result<List<BaseItemDto>> = runCatching {
        val key = "${session.serverUrl}|${session.userId}"
        if (!forceFull) {
            val quick = insightsCacheItems
            if (quick != null && insightsCacheKey == key) {
                onProgress?.invoke(quick.size, quick.size)
                return@runCatching quick
            }
        }
        insightsMutex.lock()
        try {
            if (!forceFull) {
                val cached = insightsCacheItems
                if (cached != null && insightsCacheKey == key) {
                    onProgress?.invoke(cached.size, cached.size)
                    return@runCatching cached
                }
                val disk = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { readInsightsDisk(key) }
                if (disk != null) {
                    insightsCacheKey = key
                    insightsCacheItems = disk.items
                    insightsPeopleMissing = disk.peopleMissing
                    insightsLastSyncAt = disk.lastSyncAt
                    insightsLastFullSyncAt = disk.lastFullSyncAt
                    onProgress?.invoke(disk.items.size, disk.items.size)
                    return@runCatching disk.items
                }
            }
            val (items, peopleMissing) = fetchInsightsFullInternal(maxTotal, onProgress)
            val now = System.currentTimeMillis()
            insightsPeopleMissing = peopleMissing
            insightsCacheKey = key
            insightsCacheItems = items
            insightsLastSyncAt = now
            insightsLastFullSyncAt = now
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                writeInsightsDisk(InsightsIndexRecord(1, key, now, now, peopleMissing, items))
            }
            items
        } finally {
            insightsMutex.unlock()
        }
    }

    /**
     * Reconciles new movies (by DateCreated), deleted movies, and Played flags in the background.
     * Returns updated movie list if anything changed, or null if up-to-date / skipped / offline.
     */
    suspend fun syncInsightsDeltaIfStale(forceDelta: Boolean = false): List<BaseItemDto>? {
        val key = "${session.serverUrl}|${session.userId}"
        val existing = insightsCacheItems ?: return null
        if (insightsCacheKey != key) return null
        val now = System.currentTimeMillis()
        val deltaCooldownMs = 10L * 60L * 1000L
        val fullRefreshMs = 14L * 24L * 60L * 60L * 1000L
        val staleDelta = forceDelta || (now - insightsLastSyncAt > deltaCooldownMs)
        val staleFull = now - insightsLastFullSyncAt > fullRefreshMs
        val retryPeople = insightsPeopleMissing && (now - insightsLastSyncAt > 24L * 60L * 60L * 1000L)
        if (!staleDelta && !staleFull && !retryPeople) return null
        if (!insightsSyncMutex.tryLock()) return null
        return try {
            if (staleFull || retryPeople) {
                val (items, peopleMissing) = fetchInsightsFullInternal()
                val ts = System.currentTimeMillis()
                insightsCacheItems = items
                insightsPeopleMissing = peopleMissing
                insightsLastSyncAt = ts
                insightsLastFullSyncAt = ts
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    writeInsightsDisk(InsightsIndexRecord(1, key, ts, ts, peopleMissing, items))
                }
                return items
            }

            val api = apiFor()
            val map = LinkedHashMap<String, BaseItemDto>(existing.size + 32)
            existing.forEach { map[it.id] = it }
            val knownBefore = HashSet(map.keys)
            val fields = if (insightsPeopleMissing) JellyfinApi.INSIGHTS_FIELDS_LITE else JellyfinApi.INSIGHTS_FIELDS
            var changed = false

            // 1) New movies sorted by DateCreated desc (stop as soon as a page has no unseen items)
            var start = 0
            while (start < 500) {
                val res = runCatching {
                    api.getItems(
                        userId = session.userId,
                        includeItemTypes = "Movie",
                        recursive = true,
                        sortBy = "DateCreated,SortName",
                        sortOrder = "Descending",
                        startIndex = start,
                        limit = 100,
                        fields = fields,
                        enableUserData = true,
                        enableImageTypes = "Primary"
                    )
                }.getOrNull() ?: break
                if (res.items.isEmpty()) break
                var unseen = 0
                res.items.forEach { it ->
                    if (it.id !in knownBefore) {
                        map[it.id] = compactInsightsItem(it)
                        unseen++
                        changed = true
                    }
                }
                if (unseen == 0) break
                start += res.items.size
                if (res.totalRecordCount > 0 && start >= res.totalRecordCount) break
            }

            // 2) Lightweight reconciliation of deletions & Played state across the entire movie library
            val liveIds = HashSet<String>()
            val playedIds = HashSet<String>()
            var reconOk = true
            var rStart = 0
            while (rStart < 5000) {
                val res = runCatching {
                    api.getItems(
                        userId = session.userId,
                        includeItemTypes = "Movie",
                        recursive = true,
                        startIndex = rStart,
                        limit = 500,
                        fields = "PrimaryImageAspectRatio",
                        enableImages = false,
                        enableUserData = true
                    )
                }.getOrNull()
                if (res == null) { reconOk = false; break }
                if (res.items.isEmpty()) break
                res.items.forEach {
                    liveIds.add(it.id)
                    if (it.isPlayed) playedIds.add(it.id)
                }
                rStart += res.items.size
                if (res.totalRecordCount > 0 && rStart >= res.totalRecordCount) break
            }

            if (reconOk && liveIds.isNotEmpty()) {
                val deleted = map.keys.filter { it !in liveIds }
                if (deleted.isNotEmpty()) {
                    deleted.forEach { map.remove(it) }
                    changed = true
                }
                map.entries.toList().forEach { (id, dto) ->
                    val shouldPlayed = id in playedIds
                    if (dto.isPlayed != shouldPlayed) {
                        map[id] = dto.copy(userData = (dto.userData ?: UserItemDataDto()).copy(played = shouldPlayed))
                        changed = true
                    }
                }
                val missing = liveIds.filter { !map.containsKey(it) }.take(250)
                missing.chunked(50).forEach { chunk ->
                    val res = runCatching {
                        api.getItems(
                            userId = session.userId,
                            includeItemTypes = "Movie",
                            recursive = true,
                            ids = chunk.joinToString(","),
                            fields = fields,
                            enableUserData = true,
                            enableImageTypes = "Primary"
                        )
                    }.getOrNull() ?: return@forEach
                    res.items.forEach { map[it.id] = compactInsightsItem(it); changed = true }
                }
            }

            val ts = System.currentTimeMillis()
            val updated = map.values.sortedWith(compareBy({ it.productionYear ?: 0 }, { it.name.lowercase() }))
            insightsCacheItems = updated
            insightsLastSyncAt = ts
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                writeInsightsDisk(InsightsIndexRecord(1, key, ts, insightsLastFullSyncAt, insightsPeopleMissing, updated))
            }
            if (changed) updated else null
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        } finally {
            insightsSyncMutex.unlock()
        }
    }

    suspend fun getRandomMoviePool(
        onlyUnwatched: Boolean = true,
        decadeRange: IntRange? = null,
        genre: String? = null,
        limit: Int = 350
    ): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "Movie",
            recursive = true,
            sortBy = "Random",
            filters = if (onlyUnwatched) "IsUnplayed" else null,
            years = decadeRange?.joinToString(","),
            genres = genre,
            limit = limit
        ).items
    }

    suspend fun getYearSummary(): Result<YearSummaryData> = runCatching {
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val allPlayed = apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "Movie,Episode",
            recursive = true,
            filters = "IsPlayed",
            sortBy = "DatePlayed",
            sortOrder = "Descending",
            limit = 500
        ).items

        val yearPrefix = "$currentYear-"
        val thisYearItems = allPlayed.filter { it.userData?.lastPlayedDate?.startsWith(yearPrefix) == true }
            .ifEmpty { allPlayed }

        val movies = thisYearItems.filter { it.isMovie }
        val episodes = thisYearItems.filter { it.isEpisode }
        val totalMinutes = thisYearItems.sumOf { (it.runtimeMinutes ?: 0).toLong() }
        val rated = movies.mapNotNull { it.communityRating }.filter { it > 0f }
        val avgRating = if (rated.isNotEmpty()) rated.average().toFloat() else null
        val countries = movies.flatMap { it.normalizedCountries }.toSet().size

        val directorCounts = mutableMapOf<String, Pair<String, Int>>()
        movies.forEach { m ->
            m.directors.forEach { d ->
                if (d.id.isNotBlank() && d.name.isNotBlank()) {
                    val prev = directorCounts[d.id]
                    directorCounts[d.id] = d.name to ((prev?.second ?: 0) + 1)
                }
            }
        }
        val topDirectors = directorCounts.entries
            .sortedByDescending { it.value.second }
            .take(6)
            .map { Triple(it.key, it.value.first, it.value.second) }

        val decadeCounts = movies.mapNotNull { m ->
            m.productionYear?.let { "${(it / 10) * 10}s" }
        }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        val genreCounts = movies.flatMap { it.genres }
            .groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        YearSummaryData(
            year = currentYear,
            totalMovies = movies.size,
            totalEpisodes = episodes.size,
            totalHours = (totalMinutes / 60L).toInt(),
            averageRating = avgRating,
            distinctCountries = countries,
            topDirectors = topDirectors,
            topDecades = decadeCounts,
            topGenres = genreCounts
        )
    }

    suspend fun getSimilarItems(itemId: String): Result<List<BaseItemDto>> = runCatching {
        apiFor().getSimilarItems(itemId, session.userId, limit = 16).items
    }

    suspend fun getSeasons(seriesId: String): Result<List<BaseItemDto>> = runCatching {
        apiFor().getSeasons(seriesId, session.userId).items
    }

    suspend fun getEpisodes(seriesId: String, seasonId: String? = null): Result<List<BaseItemDto>> = runCatching {
        apiFor().getEpisodes(seriesId, session.userId, seasonId).items
    }

    suspend fun getItemsByPerson(personId: String, limit: Int = 200): Result<List<BaseItemDto>> = runCatching {
        apiFor().getItems(
            userId = session.userId,
            includeItemTypes = "Movie,Series",
            personIds = personId,
            sortBy = "ProductionYear,SortName",
            sortOrder = "Descending",
            limit = limit
        ).items
    }

    private fun normalizeSearchText(raw: String): String {
        val decomposed = java.text.Normalizer.normalize(raw.lowercase().trim(), java.text.Normalizer.Form.NFD)
        return Regex("\\p{Mn}+").replace(decomposed, "")
    }

    suspend fun searchAll(query: String): Result<SearchResults> = runCatching {
        val term = query.trim()
        if (term.length < 2) return@runCatching SearchResults()
        val api = apiFor()
        val uid = session.userId
        val normTerm = normalizeSearchText(term)
        coroutineScope {
            val moviesDef = async {
                runCatching {
                    api.getItems(
                        userId = uid,
                        includeItemTypes = "Movie",
                        searchTerm = term,
                        sortBy = "CommunityRating,SortName",
                        sortOrder = "Descending",
                        limit = 60
                    ).items
                }.getOrDefault(emptyList())
            }
            val seriesDef = async {
                runCatching {
                    api.getItems(
                        userId = uid,
                        includeItemTypes = "Series",
                        searchTerm = term,
                        sortBy = "SortName",
                        sortOrder = "Ascending",
                        limit = 30
                    ).items
                }.getOrDefault(emptyList())
            }
            val collectionsDef = async {
                runCatching {
                    api.getItems(
                        userId = uid,
                        includeItemTypes = "BoxSet",
                        searchTerm = term,
                        sortBy = "SortName",
                        sortOrder = "Ascending",
                        limit = 24
                    ).items
                }.getOrDefault(emptyList())
            }
            val peopleDef = async {
                runCatching {
                    api.getPersons(
                        userId = uid,
                        searchTerm = term,
                        limit = 30
                    ).items
                }.getOrDefault(emptyList())
            }

            val people = peopleDef.await()
            val matchedPeople = people.filter { normalizeSearchText(it.name).contains(normTerm) }
                .ifEmpty { people }
                .take(6)

            // Fetch full filmographies for matched people so searching a director (e.g. "Buñuel") returns all their titles
            val personItems = if (matchedPeople.isNotEmpty()) {
                matchedPeople.map { person ->
                    async {
                        runCatching {
                            api.getItems(
                                userId = uid,
                                includeItemTypes = "Movie,Series",
                                personIds = person.id,
                                sortBy = "ProductionYear,SortName",
                                sortOrder = "Descending",
                                limit = 200
                            ).items
                        }.getOrDefault(emptyList())
                    }
                }.flatMap { it.await() }
            } else emptyList()

            val personMovies = personItems.filter { it.isMovie }
            val personSeries = personItems.filter { it.isSeries }

            val mergedMovies = (moviesDef.await() + personMovies)
                .distinctBy { it.id }
                .sortedWith(
                    compareByDescending<BaseItemDto> { normalizeSearchText(it.name).contains(normTerm) }
                        .thenByDescending { it.productionYear ?: 0 }
                        .thenByDescending { it.communityRating ?: 0f }
                )
            val mergedSeries = (seriesDef.await() + personSeries)
                .distinctBy { it.id }

            SearchResults(
                movies = mergedMovies,
                series = mergedSeries,
                collections = collectionsDef.await(),
                people = people
            )
        }
    }

    suspend fun toggleFavorite(itemId: String, currentlyFavorite: Boolean): Result<Boolean> = runCatching {
        val api = apiFor()
        val data = if (currentlyFavorite) {
            api.unmarkFavorite(session.userId, itemId)
        } else {
            api.markFavorite(session.userId, itemId)
        }
        data.isFavorite
    }

    suspend fun togglePlayed(itemId: String, currentlyPlayed: Boolean): Result<Boolean> = runCatching {
        val api = apiFor()
        val data = if (currentlyPlayed) {
            api.unmarkPlayed(session.userId, itemId)
        } else {
            api.markPlayed(session.userId, itemId)
        }
        data.played
    }

    suspend fun removeFromResume(itemId: String): Result<Unit> = runCatching {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("PlaybackPositionTicks", kotlinx.serialization.json.JsonPrimitive(0L))
        }
        apiFor().updateUserItemData(session.userId, itemId, body)
        Unit
    }

    // ---- Playback ----

    suspend fun buildPlaybackPlan(
        itemId: String,
        startPositionTicks: Long = 0L,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        forceTranscode: Boolean = false,
        preferredMediaSourceId: String? = null
    ): Result<PlaybackPlan> = runCatching {
        val current = session
        val maxBitrate = current.maxBitrateMbps.coerceIn(4, 120) * 1_000_000
        val useDirectPlay = current.preferDirectPlay && !forceTranscode

        val response: PlaybackInfoResponse = apiFor().getPlaybackInfo(
            itemId = itemId,
            userId = current.userId,
            request = PlaybackInfoRequest(
                userId = current.userId,
                maxStreamingBitrate = maxBitrate,
                startTimeTicks = startPositionTicks,
                audioStreamIndex = audioStreamIndex,
                subtitleStreamIndex = subtitleStreamIndex,
                mediaSourceId = preferredMediaSourceId,
                enableDirectPlay = useDirectPlay,
                enableDirectStream = useDirectPlay,
                enableTranscoding = true,
                allowVideoStreamCopy = !forceTranscode,
                allowAudioStreamCopy = !forceTranscode,
                deviceProfile = defaultTvDeviceProfile(
                    maxBitrate = maxBitrate,
                    audioChannels = current.audioChannels,
                    audioPassthrough = current.audioPassthrough
                )
            )
        )

        val source = (preferredMediaSourceId?.let { id ->
            response.mediaSources.firstOrNull { it.id == id }
        } ?: response.mediaSources.firstOrNull())
            ?: throw IllegalStateException("No se encontró ninguna fuente de vídeo para este título")

        val base = current.serverUrl.trimEnd('/')
        val tokenEncoded = URLEncoder.encode(current.accessToken, "UTF-8")
        val audioStreams = source.mediaStreams.filter { it.type.equals("Audio", ignoreCase = true) }
        val subtitleStreams = source.mediaStreams.filter { it.type.equals("Subtitle", ignoreCase = true) }

        val resolvedAudio = audioStreamIndex
            ?: source.defaultAudioStreamIndex
            ?: audioStreams.firstOrNull { it.isDefault }?.index
            ?: audioStreams.firstOrNull()?.index

        val resolvedSub = subtitleStreamIndex ?: source.defaultSubtitleStreamIndex

        val shouldTranscode = forceTranscode ||
            (!useDirectPlay) ||
            (!source.supportsDirectPlay && !source.supportsDirectStream) ||
            (!source.transcodingUrl.isNullOrBlank() && !source.supportsDirectPlay)

        val streamUrl: String
        val isHls: Boolean
        val playMethod: String

        if (shouldTranscode && !source.transcodingUrl.isNullOrBlank()) {
            val tUrl = source.transcodingUrl
            streamUrl = if (tUrl.startsWith("http")) tUrl else "$base$tUrl"
            isHls = streamUrl.contains(".m3u8", ignoreCase = true)
            playMethod = "Transcode"
        } else {
            val mediaSourceIdParam = URLEncoder.encode(source.id, "UTF-8")
            streamUrl = "$base/Videos/$itemId/stream?static=true&MediaSourceId=$mediaSourceIdParam&api_key=$tokenEncoded"
            isHls = false
            playMethod = "DirectPlay"
        }

        val isDirectPlay = playMethod == "DirectPlay"
        val externalSubs = subtitleStreams.mapNotNull { stream ->
            val delivery = stream.deliveryUrl
            // In DirectPlay, ExoPlayer reads embedded subtitle tracks directly from the stream.
            // Requesting extracted embedded tracks from Jellyfin forces ffmpeg to scan the whole
            // file on Google Drive before playback starts.
            val shouldAttach = stream.isExternal ||
                (!isDirectPlay && stream.isTextSubtitleStream && !delivery.isNullOrBlank())
            if (shouldAttach) {
                val url = when {
                    !delivery.isNullOrBlank() && delivery.startsWith("http") -> delivery
                    !delivery.isNullOrBlank() -> "$base$delivery"
                    else -> {
                        val fmt = when (stream.codec?.lowercase()) {
                            "subrip", "srt" -> "srt"
                            "ass", "ssa" -> "ass"
                            "webvtt", "vtt" -> "vtt"
                            else -> "srt"
                        }
                        "$base/Videos/$itemId/${source.id}/Subtitles/${stream.index}/0/Stream.$fmt?api_key=$tokenEncoded"
                    }
                }
                val mime = when {
                    url.contains(".vtt", ignoreCase = true) -> "text/vtt"
                    url.contains(".ass", ignoreCase = true) || url.contains(".ssa", ignoreCase = true) -> "text/x-ssa"
                    else -> "application/x-subrip"
                }
                ExternalSubtitleTrack(
                    streamIndex = stream.index,
                    label = stream.label,
                    language = stream.language,
                    url = url,
                    mimeType = mime
                )
            } else null
        }

        PlaybackPlan(
            streamUrl = streamUrl,
            isHls = isHls,
            playMethod = playMethod,
            mediaSource = source,
            playSessionId = response.playSessionId,
            audioStreams = audioStreams,
            subtitleStreams = subtitleStreams,
            selectedAudioIndex = resolvedAudio,
            selectedSubtitleIndex = resolvedSub,
            externalSubtitles = externalSubs
        )
    }

    suspend fun getMediaSegments(itemId: String): List<MediaSegmentDto> =
        runCatching { apiFor().getMediaSegments(itemId).items }.getOrDefault(emptyList())

    suspend fun searchRemoteSubtitles(itemId: String, language: String = "spa"): Result<List<RemoteSubtitleInfo>> =
        runCatching { apiFor().searchRemoteSubtitles(itemId, language) }

    suspend fun getSpecialFeatures(itemId: String): Result<List<BaseItemDto>> =
        runCatching { apiFor().getSpecialFeatures(session.userId, itemId) }

    fun trickplayTileUrl(itemId: String, width: Int, index: Int, mediaSourceId: String? = null): String {
        val base = normalizeServerUrl(session.serverUrl)
        val tok = java.net.URLEncoder.encode(session.accessToken, "UTF-8")
        val ms = mediaSourceId?.takeIf { it.isNotBlank() }?.let {
            "&MediaSourceId=${java.net.URLEncoder.encode(it, "UTF-8")}"
        } ?: ""
        return "$base/Videos/$itemId/Trickplay/$width/$index.jpg?api_key=$tok$ms"
    }

    suspend fun downloadRemoteSubtitle(itemId: String, subtitleId: String): Result<Unit> = runCatching {
        val resp = apiFor().downloadRemoteSubtitle(itemId, subtitleId)
        if (!resp.isSuccessful) throw IllegalStateException("No se pudo descargar (HTTP ${resp.code()})")
    }

    suspend fun getLibraryTmdbIds(): Set<String> = runCatching {
        val api = apiFor()
        val uid = session.userId
        val out = HashSet<String>()
        val movies = runCatching {
            api.getItems(
                userId = uid,
                includeItemTypes = "Movie",
                recursive = true,
                fields = "ProviderIds",
                limit = 5000
            )
        }.getOrNull()?.items.orEmpty()
        movies.forEach { m ->
            val tmdb = m.providerIds?.get("Tmdb")?.trim()
            if (!tmdb.isNullOrBlank()) out.add("movie-$tmdb")
        }
        val shows = runCatching {
            api.getItems(
                userId = uid,
                includeItemTypes = "Series",
                recursive = true,
                fields = "ProviderIds",
                limit = 2000
            )
        }.getOrNull()?.items.orEmpty()
        shows.forEach { s ->
            val tmdb = s.providerIds?.get("Tmdb")?.trim()
            if (!tmdb.isNullOrBlank()) out.add("show-$tmdb")
        }
        out
    }.getOrDefault(emptySet())

    suspend fun getNextEpisode(seriesId: String, currentEpisodeId: String): BaseItemDto? = runCatching {
        val all = apiFor().getEpisodes(seriesId, session.userId)
        val idx = all.items.indexOfFirst { it.id == currentEpisodeId }
        if (idx >= 0 && idx + 1 < all.items.size) all.items[idx + 1] else null
    }.getOrNull()

    suspend fun reportPlaybackStart(plan: PlaybackPlan, itemId: String, positionTicks: Long) {
        runCatching {
            apiFor().reportPlaybackStart(
                PlaybackStartInfo(
                    itemId = itemId,
                    mediaSourceId = plan.mediaSource.id,
                    playSessionId = plan.playSessionId,
                    playMethod = plan.playMethod,
                    positionTicks = positionTicks,
                    audioStreamIndex = plan.selectedAudioIndex,
                    subtitleStreamIndex = plan.selectedSubtitleIndex
                )
            )
        }
    }

    suspend fun reportPlaybackProgress(
        plan: PlaybackPlan,
        itemId: String,
        positionTicks: Long,
        isPaused: Boolean,
        eventName: String? = "timeupdate"
    ) {
        runCatching {
            apiFor().reportPlaybackProgress(
                PlaybackProgressInfo(
                    itemId = itemId,
                    mediaSourceId = plan.mediaSource.id,
                    playSessionId = plan.playSessionId,
                    playMethod = plan.playMethod,
                    positionTicks = positionTicks,
                    isPaused = isPaused,
                    eventName = eventName,
                    audioStreamIndex = plan.selectedAudioIndex,
                    subtitleStreamIndex = plan.selectedSubtitleIndex
                )
            )
        }
    }

    suspend fun reportPlaybackStopped(plan: PlaybackPlan, itemId: String, positionTicks: Long) {
        runCatching {
            apiFor().reportPlaybackStopped(
                PlaybackStopInfo(
                    itemId = itemId,
                    mediaSourceId = plan.mediaSource.id,
                    playSessionId = plan.playSessionId,
                    positionTicks = positionTicks
                )
            )
        }
    }
}
