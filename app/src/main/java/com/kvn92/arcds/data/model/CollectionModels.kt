package com.kvn92.arcds.data.model

/**
 * Pure Kotlin models for Pass 4A collections, multi-disc entries, library
 * sort/filter controls, Companion tabs, and cross-library search results.
 */
enum class SmartCollectionType(val id: String, val label: String) {
    ALL_GAMES("smart_all", "All"),
    ALL_FAVORITES("smart_favorites", "Favourites"),
    PLAYING("smart_playing", "Playing"),
    BACKLOG("smart_backlog", "Backlog"),
    BEATEN("smart_beaten", "Beaten"),
    RECENTLY_PLAYED("smart_recent", "Recent"),
    NEVER_PLAYED("smart_never_played", "Never Played")
}

data class GameCollection(
    val id: String,
    val name: String,
    val isPinnedToHome: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val itemKeys: List<String> = emptyList()
)

enum class BuiltInLibraryFolderKind(
    val smartType: SmartCollectionType,
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val paletteKey: String,
    val silhouette: ConsoleHardwareSilhouette
) {
    ALL(
        smartType = SmartCollectionType.ALL_GAMES,
        title = "All",
        subtitle = "Complete library",
        badgeText = "ALL",
        paletteKey = "folder_all",
        silhouette = ConsoleHardwareSilhouette.LIBRARY_VAULT
    ),
    RECENT(
        smartType = SmartCollectionType.RECENTLY_PLAYED,
        title = "Recent",
        subtitle = "Last 15 played",
        badgeText = "REC",
        paletteKey = "folder_recent",
        silhouette = ConsoleHardwareSilhouette.CHRONO_DIAL
    ),
    FAVOURITES(
        smartType = SmartCollectionType.ALL_FAVORITES,
        title = "Favourites",
        subtitle = "Starred games",
        badgeText = "FAV",
        paletteKey = "folder_favourites",
        silhouette = ConsoleHardwareSilhouette.FAVOURITE_CREST
    )
}

sealed interface LibraryDeckItem {
    val id: String
    val title: String
    val gameCount: Int

    data class BuiltInFolder(
        val kind: BuiltInLibraryFolderKind,
        override val gameCount: Int
    ) : LibraryDeckItem {
        override val id: String = "builtin:${kind.smartType.id}"
        override val title: String = kind.title
    }

    data class CustomCollectionFolder(
        val collection: GameCollection,
        override val gameCount: Int
    ) : LibraryDeckItem {
        override val id: String = "collection:${collection.id}"
        override val title: String = collection.name
    }

    data class ConsoleDeck(
        val console: ConsoleInfo
    ) : LibraryDeckItem {
        override val id: String = "console:${console.id}"
        override val title: String = console.name
        override val gameCount: Int = console.gameCount
    }
}

data class DiscEntry(
    val label: String,
    val uri: String,
    val discNumber: Int
)

enum class LibrarySortOption(val label: String) {
    TITLE_ASC("A–Z"),
    RECENTLY_PLAYED("Recent"),
    MOST_PLAYED("Most Played"),
    RELEASE_YEAR("Release Year"),
    CONSOLE("Console");

    companion object {
        fun optionsFor(isMultiConsoleFolder: Boolean): List<LibrarySortOption> =
            if (isMultiConsoleFolder) entries.toList() else entries.filter { it != CONSOLE }

        fun rommOptionsFor(isMultiConsoleFolder: Boolean): List<LibrarySortOption> =
            if (isMultiConsoleFolder) {
                listOf(TITLE_ASC, RELEASE_YEAR, CONSOLE)
            } else {
                listOf(TITLE_ASC, RELEASE_YEAR)
            }
    }
}

enum class LibraryFilterOption(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    PLAYING("Playing"),
    BACKLOG("Backlog"),
    BEATEN("Beaten"),
    RA_SUPPORTED("RA Supported"),
    UNMASTERED("Unmastered"),
    RA_VERIFIED("RA Verified"),
    LOCAL_ONLY("Local"),
    CLOUD_ONLY("Cloud"),
    NEVER_PLAYED("Unplayed"),
    HIDDEN("Hidden");

    companion object {
        val LOCAL_LIBRARY_OPTIONS: List<LibraryFilterOption> =
            entries.filter { it != LOCAL_ONLY && it != CLOUD_ONLY }
    }
}

enum class CompanionTab(val label: String) {
    INSPECTOR("Desk"),
    TROPHIES("Trophies"),
    GUIDES("Guide"),
    SEARCH("Search"),
    NOTES("Notes"),
    CONTROLS("Quick")
}

data class SearchResultItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val consoleId: String? = null,
    val artUrl: String? = null,
    val isGame: Boolean = false,
    val isCloud: Boolean = false,
    val targetKey: String
)
