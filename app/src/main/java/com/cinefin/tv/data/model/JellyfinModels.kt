package com.cinefin.tv.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PublicSystemInfo(
    @SerialName("ServerName") val serverName: String? = null,
    @SerialName("Version") val version: String? = null,
    @SerialName("Id") val id: String? = null,
    @SerialName("StartupWizardCompleted") val startupWizardCompleted: Boolean? = null
)

@Serializable
data class AuthenticationRequest(
    @SerialName("Username") val username: String,
    @SerialName("Pw") val password: String
)

@Serializable
data class QuickConnectAuthRequest(
    @SerialName("Secret") val secret: String
)

@Serializable
data class QuickConnectResult(
    @SerialName("Authenticated") val authenticated: Boolean = false,
    @SerialName("Secret") val secret: String = "",
    @SerialName("Code") val code: String = "",
    @SerialName("DeviceId") val deviceId: String? = null,
    @SerialName("DeviceName") val deviceName: String? = null,
    @SerialName("AppName") val appName: String? = null
)

@Serializable
data class AuthenticationResult(
    @SerialName("User") val user: UserDto,
    @SerialName("AccessToken") val accessToken: String,
    @SerialName("ServerId") val serverId: String? = null
)

@Serializable
data class UserDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("ServerId") val serverId: String? = null,
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null
)

@Serializable
data class ItemsResponse(
    @SerialName("Items") val items: List<BaseItemDto> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
    @SerialName("StartIndex") val startIndex: Int = 0
)

@Serializable
data class BaseItemDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("OriginalTitle") val originalTitle: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("Taglines") val taglines: List<String> = emptyList(),
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("EndDate") val endDate: String? = null,
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("CommunityRating") val communityRating: Float? = null,
    @SerialName("CriticRating") val criticRating: Float? = null,
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("ProductionLocations") val productionLocations: List<String> = emptyList(),
    @SerialName("Tags") val tags: List<String> = emptyList(),
    @SerialName("Studios") val studios: List<NameGuidPair> = emptyList(),
    @SerialName("People") val people: List<BaseItemPerson> = emptyList(),
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @SerialName("ParentBackdropItemId") val parentBackdropItemId: String? = null,
    @SerialName("ParentBackdropImageTags") val parentBackdropImageTags: List<String> = emptyList(),
    @SerialName("ParentLogoItemId") val parentLogoItemId: String? = null,
    @SerialName("ParentLogoImageTag") val parentLogoImageTag: String? = null,
    @SerialName("ParentThumbItemId") val parentThumbItemId: String? = null,
    @SerialName("ParentThumbImageTag") val parentThumbImageTag: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesPrimaryImageTag") val seriesPrimaryImageTag: String? = null,
    @SerialName("SeasonId") val seasonId: String? = null,
    @SerialName("SeasonName") val seasonName: String? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("RecursiveItemCount") val recursiveItemCount: Int? = null,
    @SerialName("UserData") val userData: UserItemDataDto? = null,
    @SerialName("MediaSources") val mediaSources: List<MediaSourceInfo> = emptyList(),
    @SerialName("MediaStreams") val mediaStreams: List<MediaStream> = emptyList(),
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
    @SerialName("RemoteTrailers") val remoteTrailers: List<MediaUrl> = emptyList(),
    @SerialName("Chapters") val chapters: List<ChapterInfo> = emptyList(),
    @SerialName("Trickplay") val trickplay: Map<String, Map<String, TrickplayInfo>> = emptyMap(),
    @SerialName("Container") val container: String? = null,
    @SerialName("IsFolder") val isFolder: Boolean? = null
) {
    val isMovie: Boolean get() = type.equals("Movie", ignoreCase = true)
    val isSeries: Boolean get() = type.equals("Series", ignoreCase = true)
    val isEpisode: Boolean get() = type.equals("Episode", ignoreCase = true)
    val isCollection: Boolean get() = type.equals("BoxSet", ignoreCase = true)
    val isPerson: Boolean get() = type.equals("Person", ignoreCase = true)

    val runtimeMinutes: Int?
        get() = runTimeTicks?.let { (it / 600_000_000L).toInt() }?.takeIf { it > 0 }

    val resumePositionMs: Long
        get() = (userData?.playbackPositionTicks ?: 0L) / 10_000L

    val playedPercentage: Float
        get() {
            userData?.playedPercentage?.let { return (it / 100.0).toFloat().coerceIn(0f, 1f) }
            val total = runTimeTicks ?: return 0f
            val pos = userData?.playbackPositionTicks ?: 0L
            return if (total > 0L && pos > 0L) (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
        }

    val isPlayed: Boolean get() = userData?.played == true
    val isFavorite: Boolean get() = userData?.isFavorite == true

    val directors: List<BaseItemPerson>
        get() = people.filter { it.type.equals("Director", ignoreCase = true) }

    val cast: List<BaseItemPerson>
        get() = people.filter { it.type.equals("Actor", ignoreCase = true) }

    val writers: List<BaseItemPerson>
        get() = people.filter { it.type.equals("Writer", ignoreCase = true) }

    val formattedRuntime: String?
        get() {
            val mins = runtimeMinutes ?: return null
            val h = mins / 60
            val m = mins % 60
            return if (h > 0) "${h}h ${m}m" else "$m min"
        }

    val formattedRemaining: String?
        get() {
            val totalMs = (runTimeTicks ?: 0L) / 10_000L
            val remMs = (totalMs - resumePositionMs).coerceAtLeast(0L)
            val remMins = (remMs / 60_000L).toInt()
            return if (remMins > 0) "$remMins min rest." else null
        }

    val displayTitle: String
        get() = if (isEpisode && !seriesName.isNullOrBlank()) {
            val epCode = buildString {
                if (parentIndexNumber != null) append("T$parentIndexNumber")
                if (indexNumber != null) append("·E$indexNumber")
            }
            if (epCode.isNotEmpty()) "$seriesName $epCode" else seriesName
        } else name

    val countryLabel: String?
        get() = productionLocations.firstOrNull()?.takeIf { it.isNotBlank() }?.let { formatCountryEs(it) }

    val normalizedCountries: List<String>
        get() = productionLocations.map { formatCountryEs(it) }.distinct()

    val hasPrimaryImage: Boolean get() = imageTags.containsKey("Primary")
    val hasThumbImage: Boolean get() = imageTags.containsKey("Thumb")
    val hasBackdrop: Boolean get() = backdropImageTags.isNotEmpty() || parentBackdropImageTags.isNotEmpty()
    val hasLogo: Boolean get() = imageTags.containsKey("Logo") || !parentLogoImageTag.isNullOrBlank()
}

@Serializable
data class UserItemDataDto(
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0L,
    @SerialName("PlayCount") val playCount: Int = 0,
    @SerialName("IsFavorite") val isFavorite: Boolean = false,
    @SerialName("Played") val played: Boolean = false,
    @SerialName("PlayedPercentage") val playedPercentage: Double? = null,
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null
)

@Serializable
data class BaseItemPerson(
    @SerialName("Name") val name: String = "",
    @SerialName("Id") val id: String = "",
    @SerialName("Role") val role: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null
)

@Serializable
data class NameGuidPair(
    @SerialName("Name") val name: String = "",
    @SerialName("Id") val id: String? = null
)

@Serializable
data class FiltersResponse(
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("Years") val years: List<Int> = emptyList(),
    @SerialName("Tags") val tags: List<String> = emptyList(),
    @SerialName("OfficialRatings") val officialRatings: List<String> = emptyList()
)

@Serializable
data class MediaUrl(
    @SerialName("Url") val url: String? = null,
    @SerialName("Name") val name: String? = null
)

@Serializable
data class ChapterInfo(
    @SerialName("StartPositionTicks") val startPositionTicks: Long = 0L,
    @SerialName("Name") val name: String? = null,
    @SerialName("ImageTag") val imageTag: String? = null
) {
    val startPositionMs: Long get() = startPositionTicks / 10_000L
}

@Serializable
data class MediaSegmentsResponse(
    @SerialName("Items") val items: List<MediaSegmentDto> = emptyList()
)

@Serializable
data class MediaSegmentDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Type") val type: String = "", // Intro, Outro, Commercial, Recap, Preview
    @SerialName("StartTicks") val startTicks: Long = 0L,
    @SerialName("EndTicks") val endTicks: Long = 0L
) {
    val startMs: Long get() = startTicks / 10_000L
    val endMs: Long get() = endTicks / 10_000L
}

@Serializable
data class RemoteSubtitleInfo(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("ThreeLetterISOLanguageName") val language: String? = null,
    @SerialName("Format") val format: String? = null,
    @SerialName("ProviderName") val providerName: String? = null,
    @SerialName("DownloadCount") val downloadCount: Int? = null,
    @SerialName("IsHashMatch") val isHashMatch: Boolean? = null
)

@Serializable
data class MediaSourceInfo(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("Size") val size: Long? = null,
    @SerialName("Bitrate") val bitrate: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("SupportsDirectPlay") val supportsDirectPlay: Boolean = true,
    @SerialName("SupportsDirectStream") val supportsDirectStream: Boolean = true,
    @SerialName("SupportsTranscoding") val supportsTranscoding: Boolean = true,
    @SerialName("TranscodingUrl") val transcodingUrl: String? = null,
    @SerialName("MediaStreams") val mediaStreams: List<MediaStream> = emptyList(),
    @SerialName("DefaultAudioStreamIndex") val defaultAudioStreamIndex: Int? = null,
    @SerialName("DefaultSubtitleStreamIndex") val defaultSubtitleStreamIndex: Int? = null
) {
    val videoStream: MediaStream?
        get() = mediaStreams.firstOrNull { it.type.equals("Video", ignoreCase = true) }

    val resolutionLabel: String
        get() {
            val w = videoStream?.width ?: 0
            val h = videoStream?.height ?: 0
            return when {
                w >= 3600 || h >= 2000 -> "4K"
                w >= 1800 || h >= 1000 -> "1080p"
                w >= 1200 || h >= 700 -> "720p"
                w >= 800 || h >= 480 -> "480p"
                h > 0 -> "${h}p"
                else -> container?.uppercase() ?: "Vídeo"
            }
        }

    val sizeLabel: String?
        get() {
            val bytes = size ?: return null
            if (bytes <= 0L) return null
            val gb = bytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) String.format("%.1f GB", gb)
            else String.format("%.0f MB", bytes / (1024.0 * 1024.0))
        }

    val summaryLabel: String
        get() {
            val audioLangs = mediaStreams
                .filter { it.type.equals("Audio", ignoreCase = true) }
                .mapNotNull { it.language?.uppercase() ?: it.displayLanguage?.take(3)?.uppercase() }
                .distinct()
                .take(3)
                .joinToString("/")
            return listOfNotNull(
                resolutionLabel,
                videoStream?.codec?.uppercase(),
                if (audioLangs.isNotBlank()) audioLangs else null,
                sizeLabel
            ).joinToString(" · ")
        }
}

@Serializable
data class MediaStream(
    @SerialName("Index") val index: Int = 0,
    @SerialName("Type") val type: String = "",
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Language") val language: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null,
    @SerialName("DisplayLanguage") val displayLanguage: String? = null,
    @SerialName("Title") val title: String? = null,
    @SerialName("IsDefault") val isDefault: Boolean = false,
    @SerialName("IsForced") val isForced: Boolean = false,
    @SerialName("IsExternal") val isExternal: Boolean = false,
    @SerialName("IsTextSubtitleStream") val isTextSubtitleStream: Boolean = false,
    @SerialName("DeliveryUrl") val deliveryUrl: String? = null,
    @SerialName("Channels") val channels: Int? = null,
    @SerialName("ChannelLayout") val channelLayout: String? = null,
    @SerialName("Width") val width: Int? = null,
    @SerialName("Height") val height: Int? = null,
    @SerialName("BitRate") val bitRate: Int? = null,
    @SerialName("VideoRange") val videoRange: String? = null,
    @SerialName("RealFrameRate") val realFrameRate: Float? = null,
    @SerialName("AverageFrameRate") val averageFrameRate: Float? = null
) {
    val label: String
        get() = displayTitle?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(
                displayLanguage ?: language?.uppercase(),
                title?.takeIf { it.isNotBlank() },
                codec?.uppercase(),
                if (isForced) "Forzado" else null
            ).joinToString(" · ").ifBlank { "Pista $index" }
}

@Serializable
data class TrickplayInfo(
    @SerialName("Width") val width: Int = 320,
    @SerialName("Height") val height: Int = 180,
    @SerialName("TileWidth") val tileWidth: Int = 10,
    @SerialName("TileHeight") val tileHeight: Int = 10,
    @SerialName("ThumbnailCount") val thumbnailCount: Int = 0,
    @SerialName("Interval") val interval: Long = 10000L,
    @SerialName("Bandwidth") val bandwidth: Long = 0L
)

@Serializable
data class PlaybackInfoRequest(
    @SerialName("UserId") val userId: String,
    @SerialName("MaxStreamingBitrate") val maxStreamingBitrate: Int,
    @SerialName("StartTimeTicks") val startTimeTicks: Long = 0L,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("EnableDirectPlay") val enableDirectPlay: Boolean = true,
    @SerialName("EnableDirectStream") val enableDirectStream: Boolean = true,
    @SerialName("EnableTranscoding") val enableTranscoding: Boolean = true,
    @SerialName("AllowVideoStreamCopy") val allowVideoStreamCopy: Boolean = true,
    @SerialName("AllowAudioStreamCopy") val allowAudioStreamCopy: Boolean = true,
    @SerialName("AutoOpenLiveStream") val autoOpenLiveStream: Boolean = false,
    @SerialName("DeviceProfile") val deviceProfile: DeviceProfile? = null
)

@Serializable
data class DeviceProfile(
    @SerialName("Name") val name: String = "Cinefin Android TV",
    @SerialName("MaxStreamingBitrate") val maxStreamingBitrate: Int = 120_000_000,
    @SerialName("DirectPlayProfiles") val directPlayProfiles: List<DirectPlayProfile> = emptyList(),
    @SerialName("TranscodingProfiles") val transcodingProfiles: List<TranscodingProfile> = emptyList(),
    @SerialName("SubtitleProfiles") val subtitleProfiles: List<SubtitleProfile> = emptyList()
)

@Serializable
data class DirectPlayProfile(
    @SerialName("Container") val container: String,
    @SerialName("Type") val type: String = "Video",
    @SerialName("VideoCodec") val videoCodec: String? = null,
    @SerialName("AudioCodec") val audioCodec: String? = null
)

@Serializable
data class TranscodingProfile(
    @SerialName("Container") val container: String,
    @SerialName("Type") val type: String = "Video",
    @SerialName("VideoCodec") val videoCodec: String,
    @SerialName("AudioCodec") val audioCodec: String,
    @SerialName("Protocol") val protocol: String = "hls",
    @SerialName("EstimateContentLength") val estimateContentLength: Boolean = false,
    @SerialName("EnableMpegtsM2TsMode") val enableMpegtsM2TsMode: Boolean = false,
    @SerialName("TranscodeSeekInfo") val transcodeSeekInfo: String = "Auto",
    @SerialName("CopyTimestamps") val copyTimestamps: Boolean = false,
    @SerialName("Context") val context: String = "Streaming",
    @SerialName("MaxAudioChannels") val maxAudioChannels: String = "6",
    @SerialName("MinSegments") val minSegments: Int = 1,
    @SerialName("SegmentLength") val segmentLength: Int = 6,
    @SerialName("BreakOnNonKeyFrames") val breakOnNonKeyFrames: Boolean = true
)

@Serializable
data class SubtitleProfile(
    @SerialName("Format") val format: String,
    @SerialName("Method") val method: String
)

@Serializable
data class PlaybackInfoResponse(
    @SerialName("MediaSources") val mediaSources: List<MediaSourceInfo> = emptyList(),
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("ErrorCode") val errorCode: String? = null
)

@Serializable
data class PlaybackStartInfo(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("PlayMethod") val playMethod: String = "DirectPlay",
    @SerialName("PositionTicks") val positionTicks: Long = 0L,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("CanSeek") val canSeek: Boolean = true,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null
)

@Serializable
data class PlaybackProgressInfo(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("PlayMethod") val playMethod: String = "DirectPlay",
    @SerialName("PositionTicks") val positionTicks: Long = 0L,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("CanSeek") val canSeek: Boolean = true,
    @SerialName("EventName") val eventName: String? = null,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null
)

@Serializable
data class PlaybackStopInfo(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("PositionTicks") val positionTicks: Long = 0L
)

fun formatCountryEs(raw: String): String {
    val trimmed = raw.trim()
    return when (trimmed.lowercase()) {
        "united states of america", "united states", "usa", "u.s.a.", "us" -> "EE. UU."
        "united kingdom", "great britain", "uk", "england", "scotland", "wales" -> "Reino Unido"
        "spain", "españa" -> "España"
        "france", "francia" -> "Francia"
        "italy", "italia" -> "Italia"
        "germany", "alemania" -> "Alemania"
        "west germany", "federal republic of germany" -> "RFA"
        "east germany" -> "RDA"
        "japan", "japón", "japon" -> "Japón"
        "south korea", "korea, republic of", "republic of korea", "korea" -> "Corea del Sur"
        "soviet union", "ussr" -> "URSS"
        "russia", "russian federation", "rusia" -> "Rusia"
        "sweden", "suecia" -> "Suecia"
        "denmark", "dinamarca" -> "Dinamarca"
        "norway", "noruega" -> "Noruega"
        "finland", "finlandia" -> "Finlandia"
        "belgium", "bélgica", "belgica" -> "Bélgica"
        "netherlands", "the netherlands", "holland", "países bajos" -> "Países Bajos"
        "switzerland", "suiza" -> "Suiza"
        "austria" -> "Austria"
        "poland", "polonia" -> "Polonia"
        "hungary", "hungría", "hungria" -> "Hungría"
        "czechoslovakia" -> "Checoslovaquia"
        "czech republic", "czechia" -> "Chequia"
        "romania", "rumania" -> "Rumanía"
        "greece", "grecia" -> "Grecia"
        "portugal" -> "Portugal"
        "ireland", "irlanda" -> "Irlanda"
        "iceland", "islandia" -> "Islandia"
        "yugoslavia" -> "Yugoslavia"
        "serbia" -> "Serbia"
        "croatia" -> "Croacia"
        "ukraine", "ucrania" -> "Ucrania"
        "turkey", "türkiye", "turquía" -> "Turquía"
        "iran", "iran, islamic republic of", "irán" -> "Irán"
        "israel" -> "Israel"
        "egypt", "egipto" -> "Egipto"
        "morocco", "marruecos" -> "Marruecos"
        "algeria", "argelia" -> "Argelia"
        "tunisia", "túnez" -> "Túnez"
        "lebanon", "líbano" -> "Líbano"
        "palestine", "state of palestine" -> "Palestina"
        "mexico", "méxico" -> "México"
        "argentina" -> "Argentina"
        "brazil", "brasil" -> "Brasil"
        "chile" -> "Chile"
        "colombia" -> "Colombia"
        "cuba" -> "Cuba"
        "peru", "perú" -> "Perú"
        "uruguay" -> "Uruguay"
        "venezuela" -> "Venezuela"
        "canada", "canadá" -> "Canadá"
        "australia" -> "Australia"
        "new zealand", "nueva zelanda" -> "Nueva Zelanda"
        "china" -> "China"
        "hong kong" -> "Hong Kong"
        "taiwan", "taiwán" -> "Taiwán"
        "india" -> "India"
        "thailand", "tailandia" -> "Tailandia"
        "vietnam" -> "Vietnam"
        "philippines", "filipinas" -> "Filipinas"
        "indonesia" -> "Indonesia"
        "south africa", "sudáfrica" -> "Sudáfrica"
        "georgia" -> "Georgia"
        "armenia" -> "Armenia"
        else -> trimmed
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

fun formatEndsAtTime(remainingMinutes: Int): String {
    val cal = java.util.Calendar.getInstance()
    cal.add(java.util.Calendar.MINUTE, remainingMinutes.coerceAtLeast(1))
    val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
    val m = cal.get(java.util.Calendar.MINUTE)
    return String.format("%02d:%02d", h, m)
}

fun defaultTvDeviceProfile(
    maxBitrate: Int = 120_000_000,
    audioChannels: String = "auto",
    audioPassthrough: Boolean = false
): DeviceProfile {
    val maxChannels = when (audioChannels) {
        "stereo" -> "2"
        "surround" -> "8"
        else -> "6"
    }
    val directAudioCodecs = if (audioPassthrough) {
        "aac,ac3,eac3,mp3,flac,opus,vorbis,dts,truehd,pcm_s16le,pcm_s24le"
    } else if (audioChannels == "stereo") {
        "aac,mp3,flac,opus,vorbis,pcm_s16le"
    } else {
        "aac,ac3,eac3,mp3,flac,opus,vorbis,pcm_s16le,pcm_s24le"
    }

    return DeviceProfile(
        name = "Cinefin Android TV",
        maxStreamingBitrate = maxBitrate,
        directPlayProfiles = listOf(
            DirectPlayProfile(
                container = "mkv,mp4,mov,webm,avi,m4v,ts,mpegts",
                type = "Video",
                videoCodec = "h264,hevc,vp9,vp8,av1,mpeg2video,mpeg4",
                audioCodec = directAudioCodecs
            )
        ),
        transcodingProfiles = listOf(
            TranscodingProfile(
                container = "ts",
                type = "Video",
                videoCodec = "h264",
                audioCodec = if (audioChannels == "stereo") "aac,mp3" else "aac,ac3,mp3",
                protocol = "hls",
                maxAudioChannels = maxChannels
            )
        ),
        subtitleProfiles = listOf(
            SubtitleProfile(format = "srt", method = "External"),
            SubtitleProfile(format = "vtt", method = "External"),
            SubtitleProfile(format = "ass", method = "External"),
            SubtitleProfile(format = "ssa", method = "External"),
            SubtitleProfile(format = "subrip", method = "Embed"),
            SubtitleProfile(format = "mov_text", method = "Embed"),
            SubtitleProfile(format = "webvtt", method = "Embed"),
            SubtitleProfile(format = "ass", method = "Embed"),
            SubtitleProfile(format = "ssa", method = "Embed"),
            SubtitleProfile(format = "pgssub", method = "Encode"),
            SubtitleProfile(format = "dvdsub", method = "Encode")
        )
    )
}
