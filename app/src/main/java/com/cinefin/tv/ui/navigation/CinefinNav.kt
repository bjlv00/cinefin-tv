package com.cinefin.tv.ui.navigation

import androidx.compose.runtime.mutableStateListOf

enum class TopTab {
    HOME,
    COLLECTIONS,
    CATALOG,
    EXPLORE,
    FAVORITES,
    SEARCH,
    HISTORY,
    ELEMENTUM,
    SETTINGS
}

enum class AudioMode {
    DEFAULT,
    SPANISH_AUDIO,
    WITH_SPANISH_SUBS
}

sealed interface AppDestination {
    data class Main(val tab: TopTab = TopTab.HOME) : AppDestination
    data class Detail(val itemId: String) : AppDestination
    data class CollectionDetail(val collectionId: String, val title: String) : AppDestination
    data class PersonDetail(val personId: String, val name: String) : AppDestination
    data object YearSummary : AppDestination
    data object SixDegrees : AppDestination
    data object CinemaAtlas : AppDestination
    data object CinephileDna : AppDestination
    data object FilmHistory : AppDestination
    data class Player(
        val itemId: String,
        val title: String,
        val subtitle: String? = null,
        val startPositionMs: Long = 0L,
        val seriesId: String? = null,
        val audioMode: AudioMode = AudioMode.DEFAULT,
        val mediaSourceId: String? = null
    ) : AppDestination
    data class ElementumPlayer(
        val title: String,
        val uri: String,
        val type: String,
        val tmdbId: Int,
        val season: Int? = null,
        val episode: Int? = null,
        val streamName: String? = null,
        val posterUrl: String? = null,
        val year: Int? = null,
        val rating: Float? = null
    ) : AppDestination
}

class CinefinNavigator(initial: AppDestination = AppDestination.Main(TopTab.HOME)) {
    val backStack = mutableStateListOf(initial)

    val current: AppDestination
        get() = backStack.last()

    fun navigate(destination: AppDestination) {
        if (backStack.lastOrNull() != destination) {
            backStack.add(destination)
        }
    }

    fun selectTab(tab: TopTab) {
        backStack.clear()
        backStack.add(AppDestination.Main(tab))
    }

    fun replaceTop(destination: AppDestination) {
        if (backStack.isNotEmpty()) {
            backStack[backStack.lastIndex] = destination
        } else {
            backStack.add(destination)
        }
    }

    fun pop(): Boolean {
        return if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            true
        } else {
            false
        }
    }
}
