package com.kvn92.arcds.core.system

import com.kvn92.arcds.data.model.AlphabetIndex
import com.kvn92.arcds.data.model.BuiltInLibraryFolderKind
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.GameCollection
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryFilterOption
import com.kvn92.arcds.data.model.LibrarySortOption
import com.kvn92.arcds.data.model.SearchResultItem
import com.kvn92.arcds.data.model.SmartCollectionType
import kotlin.random.Random

/**
 * Pure Kotlin sorting, filtering, smart collections, random picker, and ranked cross-library search
 * (zero Android imports for fast JVM unit tests).
 */
object LibraryQueryEngine {

    const val RECENT_FOLDER_MAX_GAMES = 15

    fun isCloudOnlyGame(game: GameItem): Boolean =
        game.romUri?.startsWith("romm://") == true ||
            game.storageSource == com.kvn92.arcds.data.model.GameStorageSource.CLOUD

    fun isLocalGame(game: GameItem): Boolean = !isCloudOnlyGame(game)

    fun isRemoteHttpUrl(url: String?): Boolean =
        url != null && (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))

    fun filterLocalLibrary(
        consoles: List<ConsoleInfo>,
        games: List<GameItem>,
        catalogConsolesById: Map<String, ConsoleInfo> = emptyMap(),
        includeAllCatalogConsoles: Boolean = false
    ): Pair<List<ConsoleInfo>, List<GameItem>> {
        val localGames = games.filter(::isLocalGame)
        val counts = localGames.groupingBy { it.consoleId }.eachCount()
        val seenIds = HashSet<String>()
        val localConsoles = buildList {
            consoles.forEach { console ->
                val count = counts[console.id] ?: 0
                if ((count > 0 || includeAllCatalogConsoles) && seenIds.add(console.id)) {
                    val safeLogo = console.logoUrl?.takeUnless {
                        console.id in catalogConsolesById && isRemoteHttpUrl(it)
                    }
                    add(console.copy(gameCount = count, logoUrl = safeLogo))
                }
            }
            counts.forEach { (consoleId, count) ->
                if (count > 0 && consoleId !in seenIds) {
                    catalogConsolesById[consoleId]?.let { spec ->
                        seenIds.add(consoleId)
                        add(spec.copy(gameCount = count))
                    }
                }
            }
            if (includeAllCatalogConsoles) {
                catalogConsolesById.forEach { (consoleId, spec) ->
                    if (seenIds.add(consoleId)) {
                        add(spec.copy(gameCount = counts[consoleId] ?: 0))
                    }
                }
            }
        }.sortedWith(
            compareBy<ConsoleInfo> { if (it.releaseYear > 0) it.releaseYear else Int.MAX_VALUE }
                .thenBy { it.name.lowercase() }
        )
        return localConsoles to localGames
    }

    fun applySortAndFilter(
        games: List<GameItem>,
        sort: LibrarySortOption,
        filter: LibraryFilterOption,
        raTrackedGameIds: Set<String> = emptySet(),
        masteredGameIds: Set<String> = emptySet(),
        verifiedGameIds: Set<String> = emptySet()
    ): List<GameItem> {
        val filtered = when (filter) {
            LibraryFilterOption.ALL -> games.filter { !it.isHidden }
            LibraryFilterOption.FAVORITES -> games.filter { !it.isHidden && it.isFavorite }
            LibraryFilterOption.PLAYING -> games.filter { !it.isHidden && it.playStatusEnum == GamePlayStatus.PLAYING }
            LibraryFilterOption.BACKLOG -> games.filter { !it.isHidden && it.playStatusEnum == GamePlayStatus.BACKLOG }
            LibraryFilterOption.BEATEN -> games.filter { !it.isHidden && it.playStatusEnum == GamePlayStatus.BEATEN }
            LibraryFilterOption.RA_SUPPORTED -> games.filter {
                !it.isHidden && (it.id in raTrackedGameIds || it.id in verifiedGameIds)
            }
            LibraryFilterOption.UNMASTERED -> games.filter {
                !it.isHidden &&
                    (it.id in raTrackedGameIds || it.id in verifiedGameIds) &&
                    it.id !in masteredGameIds
            }
            LibraryFilterOption.RA_VERIFIED -> games.filter { !it.isHidden && it.id in verifiedGameIds }
            LibraryFilterOption.LOCAL_ONLY -> games.filter { !it.isHidden && it.romUri?.startsWith("romm://") != true }
            LibraryFilterOption.CLOUD_ONLY -> games.filter { !it.isHidden && it.romUri?.startsWith("romm://") == true }
            LibraryFilterOption.NEVER_PLAYED -> games.filter { !it.isHidden && it.playTimeMinutes == 0 && it.lastPlayedEpochMs == null }
            LibraryFilterOption.HIDDEN -> games.filter { it.isHidden }
        }

        return when (sort) {
            LibrarySortOption.TITLE_ASC -> filtered.sortedWith(
                compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                    .thenBy { it.displayTitle.lowercase() }
            )
            LibrarySortOption.RECENTLY_PLAYED -> filtered.sortedWith(
                compareByDescending<GameItem> { it.lastPlayedEpochMs ?: -1L }
                    .thenBy { AlphabetIndex.sortTitleKey(it.displayTitle) }
            )
            LibrarySortOption.MOST_PLAYED -> filtered.sortedWith(
                compareByDescending<GameItem> { it.playTimeMinutes }
                    .thenBy { AlphabetIndex.sortTitleKey(it.displayTitle) }
            )
            LibrarySortOption.RELEASE_YEAR -> filtered.sortedWith(
                compareByDescending<GameItem> { it.releaseYear ?: -1 }
                    .thenBy { AlphabetIndex.sortTitleKey(it.displayTitle) }
            )
            LibrarySortOption.CONSOLE -> filtered.sortedWith(
                compareBy<GameItem> { it.consoleId.lowercase().removePrefix("romm_") }
                    .thenBy { AlphabetIndex.sortTitleKey(it.displayTitle) }
                    .thenBy { it.displayTitle.lowercase() }
            )
        }
    }

    fun resolveSmartCollection(
        type: SmartCollectionType,
        allGames: List<GameItem>
    ): List<GameItem> {
        val visible = allGames.filter { !it.isHidden }
        return when (type) {
            SmartCollectionType.ALL_GAMES -> visible
                .sortedWith(
                    compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                        .thenBy { it.displayTitle.lowercase() }
                )
            SmartCollectionType.ALL_FAVORITES -> visible
                .filter { it.isFavorite }
                .sortedWith(
                    compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                        .thenBy { it.displayTitle.lowercase() }
                )
            SmartCollectionType.PLAYING -> visible
                .filter { it.playStatusEnum == GamePlayStatus.PLAYING }
                .sortedWith(
                    compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                        .thenBy { it.displayTitle.lowercase() }
                )
            SmartCollectionType.BACKLOG -> visible
                .filter { it.playStatusEnum == GamePlayStatus.BACKLOG }
                .sortedWith(
                    compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                        .thenBy { it.displayTitle.lowercase() }
                )
            SmartCollectionType.BEATEN -> visible
                .filter { it.playStatusEnum == GamePlayStatus.BEATEN }
                .sortedWith(
                    compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                        .thenBy { it.displayTitle.lowercase() }
                )
            SmartCollectionType.RECENTLY_PLAYED -> visible
                .filter { it.lastPlayedEpochMs != null }
                .sortedByDescending { it.lastPlayedEpochMs ?: 0L }
                .take(RECENT_FOLDER_MAX_GAMES)
            SmartCollectionType.NEVER_PLAYED -> visible
                .filter { it.playTimeMinutes == 0 && it.lastPlayedEpochMs == null }
                .sortedWith(
                    compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                        .thenBy { it.displayTitle.lowercase() }
                )
        }
    }

    /**
     * Builds the unified Library landing grid in strict order:
     * All -> Recent -> Favourites -> Custom Collections -> Console Folders.
     * Built-in folders stay visible at 0 games when their toggle is enabled.
     */
    fun buildLibraryDeckItems(
        consoles: List<ConsoleInfo>,
        games: List<GameItem>,
        collections: List<GameCollection>,
        showAll: Boolean = true,
        showRecent: Boolean = true,
        showFavourites: Boolean = true
    ): List<LibraryDeckItem> = buildList {
        if (showAll) {
            add(
                LibraryDeckItem.BuiltInFolder(
                    kind = BuiltInLibraryFolderKind.ALL,
                    gameCount = resolveSmartCollection(SmartCollectionType.ALL_GAMES, games).size
                )
            )
        }
        if (showRecent) {
            add(
                LibraryDeckItem.BuiltInFolder(
                    kind = BuiltInLibraryFolderKind.RECENT,
                    gameCount = resolveSmartCollection(SmartCollectionType.RECENTLY_PLAYED, games).size
                )
            )
        }
        if (showFavourites) {
            add(
                LibraryDeckItem.BuiltInFolder(
                    kind = BuiltInLibraryFolderKind.FAVOURITES,
                    gameCount = resolveSmartCollection(SmartCollectionType.ALL_FAVORITES, games).size
                )
            )
        }
        val visibleGameIds = games.asSequence().filter { !it.isHidden }.map { it.id }.toSet()
        collections.forEach { collection ->
            val gameCount = collection.itemKeys.count { key ->
                key.startsWith("app:") || key.removePrefix("game:") in visibleGameIds
            }
            add(
                LibraryDeckItem.CustomCollectionFolder(
                    collection = collection,
                    gameCount = gameCount
                )
            )
        }
        consoles.forEach { console ->
            add(LibraryDeckItem.ConsoleDeck(console))
        }
    }

    /**
     * Picks a random visible, online game. Prefers locally downloaded ROMs over cloud ROMs
     * when at least one local ROM is available, and avoids repeating [excludeGameId] when possible.
     */
    fun pickRandomPlayableGame(
        games: List<GameItem>,
        excludeGameId: String? = null,
        random: Random = Random.Default
    ): GameItem? {
        val eligible = games.filter { !it.isHidden && !it.isStorageOffline }
        if (eligible.isEmpty()) return null
        val localOnly = eligible.filter { it.romUri?.startsWith("romm://") != true }
        val poolBase = if (localOnly.isNotEmpty()) localOnly else eligible
        val pool = if (excludeGameId != null && poolBase.size > 1) {
            poolBase.filter { it.id != excludeGameId }
        } else {
            poolBase
        }
        return pool[random.nextInt(pool.size)]
    }

    /**
     * Resolves the Continue Playing shelf (up to [maxItems] recently played non-hidden games,
     * keeping online games ahead of SD-offline titles).
     */
    fun resolveContinuePlaying(
        allGames: List<GameItem>,
        maxItems: Int = 4
    ): List<GameItem> {
        if (maxItems <= 0) return emptyList()
        return allGames
            .filter { !it.isHidden && (it.lastPlayedEpochMs ?: 0L) > 0L }
            .sortedWith(
                compareBy<GameItem> { it.isStorageOffline }
                    .thenByDescending { it.lastPlayedEpochMs ?: 0L }
                    .thenByDescending { it.playTimeMinutes }
                    .thenBy { AlphabetIndex.sortTitleKey(it.displayTitle) }
            )
            .take(maxItems)
    }

    data class PreparedConsoleSearchEntry(
        val nameLower: String,
        val shortNameLower: String,
        val sortTitleLower: String,
        val resultItem: SearchResultItem
    )

    data class PreparedGameSearchEntry(
        val isFavorite: Boolean,
        val sortTitleLower: String,
        val displayTitleLower: String,
        val titleLower: String,
        val consoleShortLower: String,
        val genreLower: String,
        val developerLower: String,
        val publisherLower: String,
        val resultItem: SearchResultItem
    )

    data class PreparedAppSearchEntry(
        val sortTitleLower: String,
        val labelLower: String,
        val packageLower: String,
        val resultItem: SearchResultItem
    )

    data class PreparedSearchIndex(
        val consoles: List<PreparedConsoleSearchEntry>,
        val games: List<PreparedGameSearchEntry>,
        val apps: List<PreparedAppSearchEntry>,
        val recentEmptyQueryResults: List<SearchResultItem>
    )

    fun prepareSearchIndex(
        consoles: List<ConsoleInfo>,
        games: List<GameItem>,
        apps: List<InstalledAppInfo>
    ): PreparedSearchIndex {
        val consoleNames = consoles.associate { it.id to it.shortName }
        val visibleGames = games.filter { !it.isHidden }

        val recentResults = visibleGames
            .sortedByDescending { it.lastPlayedEpochMs ?: 0L }
            .take(12)
            .map { game ->
                val isCloud = game.romUri?.startsWith("romm://") == true
                SearchResultItem(
                    id = "game:${game.id}",
                    title = game.displayTitle,
                    subtitle = consoleNames[game.consoleId] ?: game.consoleId.uppercase(),
                    badgeText = if (isCloud) "CLOUD" else "ROM",
                    consoleId = game.consoleId,
                    artUrl = game.boxArtUrl ?: game.heroArtUrl,
                    isGame = true,
                    isCloud = isCloud,
                    targetKey = "game:${game.id}"
                )
            }

        val preparedConsoles = consoles.map { console ->
            val nameLower = console.name.lowercase()
            PreparedConsoleSearchEntry(
                nameLower = nameLower,
                shortNameLower = console.shortName.lowercase(),
                sortTitleLower = nameLower,
                resultItem = SearchResultItem(
                    id = "console:${console.id}",
                    title = console.name,
                    subtitle = "${console.manufacturer} • ${console.gameCount} ROMs",
                    badgeText = console.shortName,
                    consoleId = console.id,
                    artUrl = console.photoUrl ?: console.logoUrl,
                    targetKey = "console:${console.id}"
                )
            )
        }

        val preparedGames = visibleGames.map { game ->
            val consoleShort = consoleNames[game.consoleId] ?: game.consoleId.uppercase()
            val isCloud = game.romUri?.startsWith("romm://") == true
            val displayLower = game.displayTitle.lowercase()
            PreparedGameSearchEntry(
                isFavorite = game.isFavorite,
                sortTitleLower = displayLower,
                displayTitleLower = displayLower,
                titleLower = game.title.lowercase(),
                consoleShortLower = consoleShort.lowercase(),
                genreLower = game.genre.orEmpty().lowercase(),
                developerLower = game.developer.orEmpty().lowercase(),
                publisherLower = game.publisher.orEmpty().lowercase(),
                resultItem = SearchResultItem(
                    id = "game:${game.id}",
                    title = game.displayTitle,
                    subtitle = "$consoleShort${if (isCloud) " • RomM Cloud" else ""}",
                    badgeText = if (isCloud) "CLOUD" else consoleShort,
                    consoleId = game.consoleId,
                    artUrl = game.boxArtUrl ?: game.heroArtUrl,
                    isGame = true,
                    isCloud = isCloud,
                    targetKey = "game:${game.id}"
                )
            )
        }

        val preparedApps = apps.map { app ->
            val labelLower = app.shortcut.label.lowercase()
            PreparedAppSearchEntry(
                sortTitleLower = labelLower,
                labelLower = labelLower,
                packageLower = app.shortcut.packageName.lowercase(),
                resultItem = SearchResultItem(
                    id = "app:${app.shortcut.packageName}",
                    title = app.shortcut.label,
                    subtitle = if (app.shortcut.isGame) "Android Game" else "Android App",
                    badgeText = if (app.shortcut.isGame) "GAME" else "APP",
                    isGame = app.shortcut.isGame,
                    targetKey = "app:${app.shortcut.packageName}"
                )
            )
        }

        return PreparedSearchIndex(
            consoles = preparedConsoles,
            games = preparedGames,
            apps = preparedApps,
            recentEmptyQueryResults = recentResults
        )
    }

    private data class ScoredSearchCandidate(
        val score: Int,
        val sortTitleLower: String,
        val item: SearchResultItem
    )

    fun searchPrepared(
        index: PreparedSearchIndex,
        query: String,
        maxResults: Int = 40
    ): List<SearchResultItem> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) {
            return index.recentEmptyQueryResults
        }

        val scored = ArrayList<ScoredSearchCandidate>(64)

        for (console in index.consoles) {
            val score = matchPreLoweredScore(clean, console.nameLower, console.shortNameLower)
            if (score > 0) {
                scored.add(ScoredSearchCandidate(score + 5, console.sortTitleLower, console.resultItem))
            }
        }

        for (game in index.games) {
            val score = matchPreLoweredScore(
                clean,
                game.displayTitleLower,
                game.titleLower,
                game.consoleShortLower,
                game.genreLower,
                game.developerLower,
                game.publisherLower
            )
            if (score > 0) {
                val boost = if (game.isFavorite) 4 else 0
                scored.add(ScoredSearchCandidate(score + boost, game.sortTitleLower, game.resultItem))
            }
        }

        for (app in index.apps) {
            val score = matchPreLoweredScore(clean, app.labelLower, app.packageLower)
            if (score > 0) {
                scored.add(ScoredSearchCandidate(score, app.sortTitleLower, app.resultItem))
            }
        }

        scored.sortWith(
            compareByDescending<ScoredSearchCandidate> { it.score }
                .thenBy { it.sortTitleLower }
        )
        val limit = minOf(maxResults.coerceAtLeast(0), scored.size)
        return buildList(limit) {
            for (i in 0 until limit) {
                add(scored[i].item)
            }
        }
    }

    fun searchAll(
        query: String,
        consoles: List<ConsoleInfo>,
        games: List<GameItem>,
        apps: List<InstalledAppInfo>,
        maxResults: Int = 40
    ): List<SearchResultItem> {
        val clean = query.trim().lowercase()
        val consoleNames = consoles.associate { it.id to it.shortName }

        if (clean.isEmpty()) {
            return games
                .filter { !it.isHidden }
                .sortedByDescending { it.lastPlayedEpochMs ?: 0L }
                .take(12)
                .map { game ->
                    val isCloud = game.romUri?.startsWith("romm://") == true
                    SearchResultItem(
                        id = "game:${game.id}",
                        title = game.displayTitle,
                        subtitle = consoleNames[game.consoleId] ?: game.consoleId.uppercase(),
                        badgeText = if (isCloud) "CLOUD" else "ROM",
                        consoleId = game.consoleId,
                        artUrl = game.boxArtUrl ?: game.heroArtUrl,
                        isGame = true,
                        isCloud = isCloud,
                        targetKey = "game:${game.id}"
                    )
                }
        }

        val scored = mutableListOf<Pair<Int, SearchResultItem>>()

        for (console in consoles) {
            val score = matchScore(clean, console.name, console.shortName)
            if (score > 0) {
                scored.add(
                    (score + 5) to SearchResultItem(
                        id = "console:${console.id}",
                        title = console.name,
                        subtitle = "${console.manufacturer} • ${console.gameCount} ROMs",
                        badgeText = console.shortName,
                        consoleId = console.id,
                        artUrl = console.photoUrl ?: console.logoUrl,
                        targetKey = "console:${console.id}"
                    )
                )
            }
        }

        for (game in games) {
            if (game.isHidden) continue
            val consoleShort = consoleNames[game.consoleId] ?: game.consoleId.uppercase()
            val score = matchScore(
                clean,
                game.displayTitle,
                game.title,
                consoleShort,
                game.genre.orEmpty(),
                game.developer.orEmpty(),
                game.publisher.orEmpty()
            )
            if (score > 0) {
                val isCloud = game.romUri?.startsWith("romm://") == true
                scored.add(
                    (score + if (game.isFavorite) 4 else 0) to SearchResultItem(
                        id = "game:${game.id}",
                        title = game.displayTitle,
                        subtitle = "$consoleShort${if (isCloud) " • RomM Cloud" else ""}",
                        badgeText = if (isCloud) "CLOUD" else consoleShort,
                        consoleId = game.consoleId,
                        artUrl = game.boxArtUrl ?: game.heroArtUrl,
                        isGame = true,
                        isCloud = isCloud,
                        targetKey = "game:${game.id}"
                    )
                )
            }
        }

        for (app in apps) {
            val score = matchScore(clean, app.shortcut.label, app.shortcut.packageName)
            if (score > 0) {
                scored.add(
                    score to SearchResultItem(
                        id = "app:${app.shortcut.packageName}",
                        title = app.shortcut.label,
                        subtitle = if (app.shortcut.isGame) "Android Game" else "Android App",
                        badgeText = if (app.shortcut.isGame) "GAME" else "APP",
                        isGame = app.shortcut.isGame,
                        targetKey = "app:${app.shortcut.packageName}"
                    )
                )
            }
        }

        return scored
            .sortedWith(compareByDescending<Pair<Int, SearchResultItem>> { it.first }.thenBy { it.second.title.lowercase() })
            .take(maxResults)
            .map { it.second }
    }

    private fun matchPreLoweredScore(query: String, vararg fieldsLower: String): Int {
        var best = 0
        for (idx in fieldsLower.indices) {
            val f = fieldsLower[idx]
            if (f.isEmpty()) continue
            val weightBonus = if (idx == 0) 2 else 0
            val s = when {
                f == query -> 100 + weightBonus
                f.startsWith(query) -> 80 + weightBonus
                f.contains(" $query") -> 65 + weightBonus
                f.contains(query) -> 50 + weightBonus
                else -> 0
            }
            if (s > best) best = s
        }
        return best
    }

    private fun matchScore(query: String, vararg fields: String): Int {
        var best = 0
        for ((idx, raw) in fields.withIndex()) {
            val f = raw.lowercase()
            val weightBonus = if (idx == 0) 2 else 0
            val s = when {
                f == query -> 100 + weightBonus
                f.startsWith(query) -> 80 + weightBonus
                f.contains(" $query") -> 65 + weightBonus
                f.contains(query) -> 50 + weightBonus
                else -> 0
            }
            if (s > best) best = s
        }
        return best
    }
}
