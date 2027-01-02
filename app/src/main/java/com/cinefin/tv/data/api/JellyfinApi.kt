package com.cinefin.tv.data.api

import com.cinefin.tv.data.model.AuthenticationRequest
import com.cinefin.tv.data.model.AuthenticationResult
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.model.FiltersResponse
import com.cinefin.tv.data.model.ItemsResponse
import com.cinefin.tv.data.model.MediaSegmentsResponse
import com.cinefin.tv.data.model.PlaybackInfoRequest
import com.cinefin.tv.data.model.PlaybackInfoResponse
import com.cinefin.tv.data.model.PlaybackProgressInfo
import com.cinefin.tv.data.model.PlaybackStartInfo
import com.cinefin.tv.data.model.PlaybackStopInfo
import com.cinefin.tv.data.model.PublicSystemInfo
import com.cinefin.tv.data.model.QuickConnectAuthRequest
import com.cinefin.tv.data.model.QuickConnectResult
import com.cinefin.tv.data.model.RemoteSubtitleInfo
import com.cinefin.tv.data.model.UserItemDataDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface JellyfinApi {

    @GET("System/Info/Public")
    suspend fun getPublicSystemInfo(): PublicSystemInfo

    @POST("Users/AuthenticateByName")
    suspend fun authenticateByName(
        @Body request: AuthenticationRequest
    ): AuthenticationResult

    @GET("QuickConnect/Enabled")
    suspend fun isQuickConnectEnabled(): Boolean

    @POST("QuickConnect/Initiate")
    suspend fun initiateQuickConnect(): QuickConnectResult

    @GET("QuickConnect/Connect")
    suspend fun checkQuickConnect(
        @Query("secret") secret: String
    ): QuickConnectResult

    @POST("Users/AuthenticateWithQuickConnect")
    suspend fun authenticateWithQuickConnect(
        @Body request: QuickConnectAuthRequest
    ): AuthenticationResult

    @GET("Users/{userId}/Views")
    suspend fun getUserViews(
        @Path("userId") userId: String
    ): ItemsResponse

    @GET("Users/{userId}/Items/Resume")
    suspend fun getResumeItems(
        @Path("userId") userId: String,
        @Query("Limit") limit: Int = 20,
        @Query("Recursive") recursive: Boolean = true,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
        @Query("MediaTypes") mediaTypes: String = "Video",
        @Query("EnableImageTypes") enableImageTypes: String = "Primary,Backdrop,Thumb"
    ): ItemsResponse

    @GET("Users/{userId}/Items/Latest")
    suspend fun getLatestItems(
        @Path("userId") userId: String,
        @Query("ParentId") parentId: String? = null,
        @Query("IncludeItemTypes") includeItemTypes: String? = null,
        @Query("Limit") limit: Int = 20,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
        @Query("EnableImageTypes") enableImageTypes: String = "Primary,Backdrop,Thumb"
    ): List<BaseItemDto>

    @GET("Users/{userId}/Items")
    suspend fun getItems(
        @Path("userId") userId: String,
        @Query("ParentId") parentId: String? = null,
        @Query("IncludeItemTypes") includeItemTypes: String? = null,
        @Query("Recursive") recursive: Boolean = true,
        @Query("SortBy") sortBy: String? = null,
        @Query("SortOrder") sortOrder: String? = null,
        @Query("StartIndex") startIndex: Int = 0,
        @Query("Limit") limit: Int = 40,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
        @Query("Genres") genres: String? = null,
        @Query("Years") years: String? = null,
        @Query("PersonIds") personIds: String? = null,
        @Query("Tags") tags: String? = null,
        @Query("SearchTerm") searchTerm: String? = null,
        @Query("IsFavorite") isFavorite: Boolean? = null,
        @Query("Filters") filters: String? = null,
        @Query("ListItemIds") listItemIds: String? = null,
        @Query("Ids") ids: String? = null,
        @Query("EnableImages") enableImages: Boolean? = null,
        @Query("EnableUserData") enableUserData: Boolean? = null,
        @Query("EnableImageTypes") enableImageTypes: String = "Primary,Backdrop,Thumb,Logo"
    ): ItemsResponse

    @GET("Users/{userId}/Items/{itemId}")
    suspend fun getItemDetail(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
        @Query("Fields") fields: String = DETAIL_FIELDS
    ): BaseItemDto

    @GET("Items/{itemId}/Similar")
    suspend fun getSimilarItems(
        @Path("itemId") itemId: String,
        @Query("UserId") userId: String,
        @Query("Limit") limit: Int = 18,
        @Query("Fields") fields: String = DEFAULT_FIELDS
    ): ItemsResponse

    @GET("Users/{userId}/Items/{itemId}/SpecialFeatures")
    suspend fun getSpecialFeatures(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
        @Query("Fields") fields: String = DEFAULT_FIELDS
    ): List<BaseItemDto>

    @GET("Shows/{seriesId}/Seasons")
    suspend fun getSeasons(
        @Path("seriesId") seriesId: String,
        @Query("UserId") userId: String,
        @Query("Fields") fields: String = "Overview,PrimaryImageTag,ChildCount"
    ): ItemsResponse

    @GET("Shows/{seriesId}/Episodes")
    suspend fun getEpisodes(
        @Path("seriesId") seriesId: String,
        @Query("UserId") userId: String,
        @Query("SeasonId") seasonId: String? = null,
        @Query("Fields") fields: String = EPISODE_LIST_FIELDS
    ): ItemsResponse

    @GET("Shows/NextUp")
    suspend fun getNextUp(
        @Query("UserId") userId: String,
        @Query("Limit") limit: Int = 16,
        @Query("Fields") fields: String = DEFAULT_FIELDS
    ): ItemsResponse

    @GET("Persons")
    suspend fun getPersons(
        @Query("UserId") userId: String,
        @Query("SearchTerm") searchTerm: String? = null,
        @Query("PersonTypes") personTypes: String? = null,
        @Query("Limit") limit: Int = 40,
        @Query("Fields") fields: String = "PrimaryImageTag"
    ): ItemsResponse

    @GET("Items/Filters")
    suspend fun getFilters(
        @Query("UserId") userId: String,
        @Query("ParentId") parentId: String? = null,
        @Query("IncludeItemTypes") includeItemTypes: String? = null
    ): FiltersResponse

    @GET("Genres")
    suspend fun getGenres(
        @Query("UserId") userId: String,
        @Query("ParentId") parentId: String? = null,
        @Query("Recursive") recursive: Boolean = true,
        @Query("IncludeItemTypes") includeItemTypes: String? = null,
        @Query("SortBy") sortBy: String = "SortName",
        @Query("SortOrder") sortOrder: String = "Ascending"
    ): ItemsResponse

    @POST("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun markFavorite(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String
    ): UserItemDataDto

    @DELETE("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun unmarkFavorite(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String
    ): UserItemDataDto

    @POST("Users/{userId}/PlayedItems/{itemId}")
    suspend fun markPlayed(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String
    ): UserItemDataDto

    @DELETE("Users/{userId}/PlayedItems/{itemId}")
    suspend fun unmarkPlayed(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String
    ): UserItemDataDto

    @POST("Users/{userId}/Items/{itemId}/UserData")
    suspend fun updateUserItemData(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
        @Body data: kotlinx.serialization.json.JsonObject
    ): Response<Unit>

    // Jellyfin SyncPlay (Ver en grupo)
    @GET("SyncPlay/List")
    suspend fun listSyncPlayGroups(): kotlinx.serialization.json.JsonArray

    @POST("SyncPlay/New")
    suspend fun createSyncPlayGroup(@Body body: kotlinx.serialization.json.JsonObject): Response<Unit>

    @POST("SyncPlay/Join")
    suspend fun joinSyncPlayGroup(@Body body: kotlinx.serialization.json.JsonObject): Response<Unit>

    @POST("SyncPlay/Leave")
    suspend fun leaveSyncPlayGroup(): Response<Unit>

    @POST("SyncPlay/Pause")
    suspend fun syncPlayPause(): Response<Unit>

    @POST("SyncPlay/Unpause")
    suspend fun syncPlayUnpause(): Response<Unit>

    @POST("SyncPlay/Seek")
    suspend fun syncPlaySeek(@Body body: kotlinx.serialization.json.JsonObject): Response<Unit>

    @POST("Items/{itemId}/PlaybackInfo")
    suspend fun getPlaybackInfo(
        @Path("itemId") itemId: String,
        @Query("UserId") userId: String,
        @Body request: PlaybackInfoRequest
    ): PlaybackInfoResponse

    @GET("MediaSegments/{itemId}")
    suspend fun getMediaSegments(
        @Path("itemId") itemId: String
    ): MediaSegmentsResponse

    @GET("Items/{itemId}/RemoteSearch/Subtitles/{language}")
    suspend fun searchRemoteSubtitles(
        @Path("itemId") itemId: String,
        @Path("language") language: String = "spa"
    ): List<RemoteSubtitleInfo>

    @POST("Items/{itemId}/RemoteSearch/Subtitles/{subtitleId}")
    suspend fun downloadRemoteSubtitle(
        @Path("itemId") itemId: String,
        @Path("subtitleId") subtitleId: String
    ): Response<Unit>

    @POST("Sessions/Playing")
    suspend fun reportPlaybackStart(
        @Body info: PlaybackStartInfo
    ): Response<Unit>

    @POST("Sessions/Playing/Progress")
    suspend fun reportPlaybackProgress(
        @Body info: PlaybackProgressInfo
    ): Response<Unit>

    @POST("Sessions/Playing/Stopped")
    suspend fun reportPlaybackStopped(
        @Body info: PlaybackStopInfo
    ): Response<Unit>

    companion object {
        const val DEFAULT_FIELDS =
            "Overview,Genres,ProductionLocations,CommunityRating,CriticRating,OfficialRating,DateCreated,PremiereDate,PrimaryImageAspectRatio,People,OriginalTitle,MediaSources"
        const val INSIGHTS_FIELDS =
            "Genres,ProductionLocations,CommunityRating,PremiereDate,PrimaryImageAspectRatio,People,DateCreated"
        const val INSIGHTS_FIELDS_LITE =
            "Genres,ProductionLocations,CommunityRating,PremiereDate,PrimaryImageAspectRatio,DateCreated"
        const val EPISODE_LIST_FIELDS =
            "Overview,PrimaryImageTag,RunTimeTicks,DateCreated,PremiereDate"
        const val DETAIL_FIELDS =
            "Overview,Genres,ProductionLocations,CommunityRating,CriticRating,OfficialRating,DateCreated,PremiereDate,People,OriginalTitle,Taglines,Studios,Tags,MediaSources,MediaStreams,RecursiveItemCount,ChildCount,ProviderIds,RemoteTrailers,Chapters,Trickplay"
    }
}
