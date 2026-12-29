package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.CollectionDao
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.CollectionItemEntity
import com.kvn92.androidfrontend.data.local.entity.toEntity
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.APP_DETAILS_DRAWER_ROW_COUNT
import com.kvn92.androidfrontend.data.model.ActionDrawerTab
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.AppCategoryOverride
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.AppQuickDrawerRow
import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.appDetailsDrawerRowCount
import com.kvn92.androidfrontend.data.model.buildAppQuickDrawerRows
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppsFilter(val label: String) {
    ALL("All"),
    GAMES("Games"),
    EMULATORS("Emulators"),
    STREAMING("Streaming"),
    MEDIA("Media"),
    UTILITIES("Utilities"),
    SOCIAL("Social"),
    PINNED("Pinned")
}

enum class AppsPaneFocus {
    RAIL,
    CONTENT
}

/**
 * Pure Kotlin helper for classifying and filtering installed apps across the curved left blade categories.
 */
object AppsCatalogHelper {
    private val EMULATOR_KEYWORDS = listOf(
        "retroarch", "dolphin", "ppsspp", "duckstation", "aethersx2", "nethersx2",
        "citra", "azahar", "lime3ds", "yuzu", "suyu", "sudachi", "eden", "ryujinx",
        "melonds", "drastic", "mupen", "m64plus", "flycast", "redream", "pcsx",
        "rpcs", "vita3k", "cemu", "xemu", "scummvm", "dosbox", "exagear", "winlator",
        "gamehub", "mobox", "mgba", "pizza.boy", "pizzaboy", "myboy", "myoldboy",
        "lemuroid", "daijisho", "es_de", "es-de", "pegasus", "beacon", "launchbox", "emulator"
    )

    private val STREAMING_KEYWORDS = listOf(
        // Game streaming
        "moonlight", "sunshine", "artemis", "apollo", "parsec", "chiaki", "pxplay",
        "psplay", "xbplay", "betterxcloud", "xcloud", "gamepass", "game pass", "geforcenow",
        "geforce now", "steamlink", "steam link", "remoteplay", "remote play",
        "xbox.smartglass", "rainway", "amdlink", "boosteroid", "shadow.tech", "luna",
        // Video / live streaming
        "netflix", "youtube", "revanced", "newpipe", "smarttube", "grayjay", "twitch",
        "disney", "hulu", "hbomax", "wbd.stream", "primevideo", "prime video", "amazon.avod",
        "crunchyroll", "funimation", "plex", "jellyfin", "emby", "stremio", "kodi",
        "peacock", "paramount", "appletv", "apple tv", "tubi", "pluto", "bilibili",
        "kick.com", "rumble", "vimeo"
    )

    private val SOCIAL_KEYWORDS = listOf(
        "discord", "telegram", "whatsapp", "signal", "messenger", "instagram", "reddit",
        "twitter", "x.android", "bluesky", "bsky", "mastodon", "threads", "snapchat",
        "tiktok", "facebook", "slack", "teams", "skype", "viber", "line.android", "wechat",
        "element", "matrix", "guilded", "revolt", "steam.community"
    )

    private val MEDIA_KEYWORDS = listOf(
        "spotify", "soundcloud", "tidal", "deezer", "pandora", "bandcamp", "apple.android.music",
        "musicolet", "poweramp", "foobar", "symfonium", "vlc", "mxtech", "mpv", "nova.video",
        "pocketcasts", "antennapod", "audible", "kindle", "mihon", "tachiyomi", "kotatsu",
        "komga", "moonreader", "gallery", "photos", "camera", "music", "podcast", "audio", "player"
    )

    private const val ANDROID_CATEGORY_GAME = 0
    private const val ANDROID_CATEGORY_AUDIO = 1
    private const val ANDROID_CATEGORY_VIDEO = 2
    private const val ANDROID_CATEGORY_IMAGE = 3
    private const val ANDROID_CATEGORY_SOCIAL = 4

    fun resolveCategory(
        app: InstalledAppInfo,
        emulatorPackages: Set<String>
    ): AppsFilter {
        when (app.shortcut.categoryOverride) {
            AppCategoryOverride.GAMES -> return AppsFilter.GAMES
            AppCategoryOverride.EMULATORS -> return AppsFilter.EMULATORS
            AppCategoryOverride.STREAMING -> return AppsFilter.STREAMING
            AppCategoryOverride.MEDIA -> return AppsFilter.MEDIA
            AppCategoryOverride.UTILITIES -> return AppsFilter.UTILITIES
            AppCategoryOverride.SOCIAL -> return AppsFilter.SOCIAL
            AppCategoryOverride.AUTO -> Unit
        }
        val pkg = app.shortcut.packageName.lowercase()
        val label = app.shortcut.label.lowercase()
        val normalizedEmu = if (emulatorPackages.all { it == it.lowercase() }) {
            emulatorPackages
        } else {
            emulatorPackages.mapTo(HashSet()) { it.lowercase() }
        }
        if (pkg in normalizedEmu || EMULATOR_KEYWORDS.any { pkg.contains(it) || label.contains(it) }) {
            return AppsFilter.EMULATORS
        }
        if (STREAMING_KEYWORDS.any { pkg.contains(it) || label.contains(it) }) {
            return AppsFilter.STREAMING
        }
        if (app.shortcut.isGame || app.androidCategory == ANDROID_CATEGORY_GAME) {
            return AppsFilter.GAMES
        }
        if (app.androidCategory == ANDROID_CATEGORY_SOCIAL ||
            SOCIAL_KEYWORDS.any { pkg.contains(it) || label.contains(it) }
        ) {
            return AppsFilter.SOCIAL
        }
        if (app.androidCategory == ANDROID_CATEGORY_AUDIO ||
            app.androidCategory == ANDROID_CATEGORY_VIDEO ||
            app.androidCategory == ANDROID_CATEGORY_IMAGE ||
            MEDIA_KEYWORDS.any { pkg.contains(it) || label.contains(it) }
        ) {
            return AppsFilter.MEDIA
        }
        return AppsFilter.UTILITIES
    }

    fun filterApps(
        apps: List<InstalledAppInfo>,
        filter: AppsFilter,
        emulatorPackages: Set<String>
    ): List<InstalledAppInfo> {
        val normalizedEmu = emulatorPackages.mapTo(HashSet()) { it.lowercase() }
        val filtered = when (filter) {
            AppsFilter.ALL -> apps
            AppsFilter.PINNED -> apps.filter { it.shortcut.isPinnedToHome }
            else -> apps.filter { resolveCategory(it, normalizedEmu) == filter }
        }
        return filtered.sortedWith(
            compareBy<InstalledAppInfo> { AlphabetIndex.sortTitleKey(it.shortcut.label) }
                .thenBy { it.shortcut.label.lowercase() }
        )
    }

    fun categoryCounts(
        apps: List<InstalledAppInfo>,
        emulatorPackages: Set<String>
    ): Map<AppsFilter, Int> {
        val normalizedEmu = emulatorPackages.mapTo(HashSet()) { it.lowercase() }
        val counts = LinkedHashMap<AppsFilter, Int>(AppsFilter.entries.size)
        AppsFilter.entries.forEach { counts[it] = 0 }
        counts[AppsFilter.ALL] = apps.size
        for (app in apps) {
            val cat = resolveCategory(app, normalizedEmu)
            counts[cat] = (counts[cat] ?: 0) + 1
            if (app.shortcut.isPinnedToHome) {
                counts[AppsFilter.PINNED] = (counts[AppsFilter.PINNED] ?: 0) + 1
            }
        }
        return counts
    }

    fun visibleCategories(counts: Map<AppsFilter, Int>): List<AppsFilter> =
        AppsFilter.entries.filter { filter ->
            filter == AppsFilter.ALL || filter == AppsFilter.PINNED || (counts[filter] ?: 0) > 0
        }
}

data class AppsUiState(
    val allApps: List<InstalledAppInfo> = emptyList(),
    val filteredApps: List<InstalledAppInfo> = emptyList(),
    val activeFilter: AppsFilter = AppsFilter.ALL,
    val paneFocus: AppsPaneFocus = AppsPaneFocus.CONTENT,
    val categoryCounts: Map<AppsFilter, Int> = emptyMap(),
    val visibleCategories: List<AppsFilter> = listOf(AppsFilter.ALL, AppsFilter.PINNED),
    val resolvedCategoriesByPackage: Map<String, AppsFilter> = emptyMap(),
    val focusedIndex: Int = 0,
    val columns: Int = AppsGridLayoutMath.COLUMNS,
    val layoutDensity: LayoutDensityPreset = LayoutDensityPreset.BALANCED,
    val defaultAppLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY,
    val hasSecondaryDisplay: Boolean = false,
    val hasDualScreen: Boolean = false,
    val isLoading: Boolean = true,
    val collections: List<GameCollection> = emptyList(),
    val actionMenuApp: InstalledAppInfo? = null,
    val actionDrawerTab: ActionDrawerTab = ActionDrawerTab.QUICK,
    val actionMenuFocusedIndex: Int = 0,
    val alphabetBar: AlphabetBarState = AlphabetBarState(),
    val isInlineSearchActive: Boolean = false,
    val inlineSearchQuery: String = ""
)

class AppsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    private val shortcutDao: ShortcutDao,
    private val collectionDao: CollectionDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val playSessionTracker: PlaySessionTracker,
    private val emulatorProfileDao: EmulatorProfileDao? = null
) : ViewModel(), HubInputHandler {

    private var emulatorPackages: Set<String> = EmulatorPresetCatalog.allPackageNames()
        .mapTo(HashSet()) { it.lowercase() }
    private val _uiState = MutableStateFlow(AppsUiState())
    val uiState: StateFlow<AppsUiState> = _uiState.asStateFlow()
    private var refreshJob: Job? = null

    init {
        coordinator.registerAppDrawerHandler(this)
        refreshInstalledApps()

        viewModelScope.launch {
            coordinator.appDrawerState.collect { drawer ->
                _uiState.update { current ->
                    val filtered = applyFilter(current.allApps, current.activeFilter, drawer.inlineSearchQuery)
                    val safeIdx = if (filtered.isNotEmpty()) current.focusedIndex.coerceIn(0, filtered.lastIndex) else 0
                    current.copy(
                        isInlineSearchActive = drawer.isInlineSearchActive,
                        inlineSearchQuery = drawer.inlineSearchQuery,
                        filteredApps = filtered,
                        focusedIndex = safeIdx,
                        alphabetBar = buildAlphabetBar(
                            apps = filtered,
                            focusedIndex = safeIdx,
                            isBarFocused = current.alphabetBar.isFocused && !drawer.isInlineSearchActive,
                            pulseToken = current.alphabetBar.jumpPulseToken
                        )
                    )
                }
            }
        }

        emulatorProfileDao?.let { dao ->
            viewModelScope.launch {
                dao.observeAll().collect { profiles ->
                    val merged = HashSet<String>()
                    EmulatorPresetCatalog.allPackageNames().forEach { merged.add(it.lowercase()) }
                    profiles.forEach { profile ->
                        if (profile.packageName.isNotBlank()) merged.add(profile.packageName.lowercase())
                    }
                    emulatorPackages = merged
                    _uiState.update { current ->
                        val counts = AppsCatalogHelper.categoryCounts(current.allApps, emulatorPackages)
                        val visible = AppsCatalogHelper.visibleCategories(counts)
                        val resolvedMap = current.allApps.associate {
                            it.shortcut.packageName to AppsCatalogHelper.resolveCategory(it, emulatorPackages)
                        }
                        val activeFilter = if (current.activeFilter in visible) current.activeFilter else AppsFilter.ALL
                        val filtered = applyFilter(current.allApps, activeFilter)
                        val safeIdx = if (filtered.isNotEmpty()) current.focusedIndex.coerceIn(0, filtered.lastIndex) else 0
                        current.copy(
                            activeFilter = activeFilter,
                            filteredApps = filtered,
                            categoryCounts = counts,
                            visibleCategories = visible,
                            resolvedCategoriesByPackage = resolvedMap,
                            focusedIndex = safeIdx,
                            alphabetBar = buildAlphabetBar(
                                apps = filtered,
                                focusedIndex = safeIdx,
                                isBarFocused = current.alphabetBar.isFocused && current.actionMenuApp == null,
                                pulseToken = current.alphabetBar.jumpPulseToken
                            )
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            preferencesDataSource.preferencesFlow.collect { prefs ->
                _uiState.update {
                    it.copy(
                        layoutDensity = prefs.layoutDensity,
                        defaultAppLaunchScreen = prefs.defaultAppLaunchScreen,
                        columns = AppsGridLayoutMath.COLUMNS
                    )
                }
            }
        }

        viewModelScope.launch {
            dualScreenEngine.state.collect { display ->
                _uiState.update {
                    it.copy(
                        hasSecondaryDisplay = display.hasSecondaryDisplay,
                        hasDualScreen = display.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE
                    )
                }
            }
        }

        viewModelScope.launch {
            coordinator.toggleAppsFilterRequests.collect {
                val next = if (_uiState.value.activeFilter == AppsFilter.ALL) {
                    AppsFilter.GAMES
                } else {
                    AppsFilter.ALL
                }
                selectFilter(next)
                coordinator.postMessage("Filter: ${next.label}")
            }
        }

        viewModelScope.launch {
            combine(
                collectionDao.observeCollections(),
                collectionDao.observeAllItems()
            ) { cols, items ->
                val grouped = items.groupBy { it.collectionId }
                cols.map { c ->
                    GameCollection(
                        id = c.id,
                        name = c.name,
                        isPinnedToHome = c.isPinnedToHome,
                        createdAtEpochMs = c.createdAtEpochMs,
                        itemKeys = grouped[c.id].orEmpty().map { it.itemKey }
                    )
                }
            }.collect { collections ->
                _uiState.update { it.copy(collections = collections) }
            }
        }

        viewModelScope.launch {
            coordinator.launchFocusedEvents.collect { preview ->
                val target = preview.launchTargetId ?: return@collect
                if (target.startsWith("app:")) {
                    val pkg = target.removePrefix("app:")
                    val app = _uiState.value.allApps.firstOrNull { it.shortcut.packageName == pkg }
                    if (app != null) launchApp(app)
                }
            }
        }

        viewModelScope.launch {
            coordinator.activateSearchResultEvents.collect { item ->
                if (!item.targetKey.startsWith("app:")) return@collect
                val pkg = item.targetKey.removePrefix("app:")
                val app = _uiState.value.allApps.firstOrNull { it.shortcut.packageName == pkg }
                if (app != null) {
                    launchApp(app)
                } else {
                    val defaultScreen = _uiState.value.defaultAppLaunchScreen
                    val targetDisplayId = dualScreenEngine.resolveAppLaunchDisplayId(defaultScreen)
                    val ok = systemBridge.launchApp(pkg, targetDisplayId = targetDisplayId)
                    if (ok && targetDisplayId != null && targetDisplayId == dualScreenEngine.state.value.secondaryDisplayId) {
                        dualScreenEngine.markExternalAppOnSecondaryDisplay(pkg)
                    }
                }
            }
        }
    }

    fun refreshInstalledApps() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val existingShortcuts = shortcutDao.observeAppShortcuts().first()
            val recentMap = existingShortcuts
                .filter { it.lastLaunchedEpochMs != null }
                .associate { it.packageName to (it.lastLaunchedEpochMs ?: 0L) }
            val pinned = existingShortcuts
                .filter { it.isPinnedToHome }
                .map { it.packageName }
                .toSet()
            val playTimeMap = existingShortcuts.associate { it.packageName to it.playTimeMinutes }
            val preferredScreenMap = existingShortcuts.associate { it.packageName to it.preferredLaunchScreen }
            val customCategoryMap = existingShortcuts.associate { it.packageName to it.customCategory }

            val apps = systemBridge.loadInstalledApps(
                recentLaunchMap = recentMap,
                pinnedPackages = pinned,
                playTimeMap = playTimeMap,
                preferredScreenMap = preferredScreenMap,
                customCategoryMap = customCategoryMap
            )
            _uiState.update { current ->
                val counts = AppsCatalogHelper.categoryCounts(apps, emulatorPackages)
                val visible = AppsCatalogHelper.visibleCategories(counts)
                val resolvedMap = apps.associate {
                    it.shortcut.packageName to AppsCatalogHelper.resolveCategory(it, emulatorPackages)
                }
                val activeFilter = if (current.activeFilter in visible) current.activeFilter else AppsFilter.ALL
                val filtered = applyFilter(apps, activeFilter)
                val safeIndex = if (filtered.isNotEmpty()) current.focusedIndex.coerceIn(0, filtered.size - 1) else 0
                val updatedMenuApp = current.actionMenuApp?.let { m ->
                    apps.firstOrNull { it.shortcut.packageName == m.shortcut.packageName }
                }
                current.copy(
                    allApps = apps,
                    activeFilter = activeFilter,
                    filteredApps = filtered,
                    categoryCounts = counts,
                    visibleCategories = visible,
                    resolvedCategoriesByPackage = resolvedMap,
                    focusedIndex = safeIndex,
                    isLoading = false,
                    actionMenuApp = updatedMenuApp,
                    alphabetBar = buildAlphabetBar(
                        apps = filtered,
                        focusedIndex = safeIndex,
                        isBarFocused = current.alphabetBar.isFocused && updatedMenuApp == null,
                        pulseToken = current.alphabetBar.jumpPulseToken
                    )
                )
            }
        }
    }

    fun selectFilter(filter: AppsFilter) {
        val nextPane = if (applyFilter(_uiState.value.allApps, filter).isEmpty()) {
            AppsPaneFocus.RAIL
        } else {
            _uiState.value.paneFocus
        }
        applySelectedFilter(filter, nextPane)
    }

    fun selectCategory(filter: AppsFilter, enterContent: Boolean) {
        val filtered = applyFilter(_uiState.value.allApps, filter)
        val nextPane = if (enterContent && filtered.isNotEmpty()) {
            AppsPaneFocus.CONTENT
        } else {
            AppsPaneFocus.RAIL
        }
        if (enterContent && filtered.isNotEmpty()) haptics.confirm() else haptics.tick()
        _uiState.update { current ->
            current.copy(
                activeFilter = filter,
                paneFocus = nextPane,
                filteredApps = filtered,
                focusedIndex = 0,
                alphabetBar = buildAlphabetBar(
                    apps = filtered,
                    focusedIndex = 0,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        publishCurrentFocus()
    }

    private fun applySelectedFilter(filter: AppsFilter, paneFocus: AppsPaneFocus) {
        _uiState.update { current ->
            val filtered = applyFilter(current.allApps, filter)
            current.copy(
                activeFilter = filter,
                paneFocus = if (filtered.isEmpty()) AppsPaneFocus.RAIL else paneFocus,
                filteredApps = filtered,
                focusedIndex = 0,
                alphabetBar = buildAlphabetBar(
                    apps = filtered,
                    focusedIndex = 0,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun openAppActionMenuAt(index: Int) {
        val state = _uiState.value
        val app = state.filteredApps.getOrNull(index) ?: return
        _uiState.update {
            it.copy(
                paneFocus = AppsPaneFocus.CONTENT,
                focusedIndex = index,
                actionMenuApp = app,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionMenuFocusedIndex = 0,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.panelSlide(opening = true)
    }

    fun openAppActionMenu(app: InstalledAppInfo) {
        _uiState.update {
            it.copy(
                actionMenuApp = app,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionMenuFocusedIndex = 0,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.panelSlide(opening = true)
    }

    fun dismissAppActionMenu() {
        _uiState.update {
            it.copy(
                actionMenuApp = null,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionMenuFocusedIndex = 0
            )
        }
        haptics.panelSlide(opening = false)
    }

    fun selectAppDrawerTab(tab: ActionDrawerTab) {
        if (_uiState.value.actionDrawerTab == tab) return
        _uiState.update { it.copy(actionDrawerTab = tab, actionMenuFocusedIndex = 0) }
        haptics.tick()
    }

    fun refreshFromMenu() {
        haptics.confirm()
        refreshInstalledApps()
        coordinator.postMessage("Refreshed installed apps.")
    }

    fun togglePinnedToHome(app: InstalledAppInfo) {
        val nextPinned = !app.shortcut.isPinnedToHome
        viewModelScope.launch {
            shortcutDao.upsertAppShortcut(app.shortcut.copy(isPinnedToHome = nextPinned).toEntity())
            shortcutDao.setPinnedToHome(app.shortcut.packageName, nextPinned)
            refreshInstalledApps()
            coordinator.postMessage(
                if (nextPinned) "Pinned ${app.shortcut.label}." else "Unpinned ${app.shortcut.label}."
            )
        }
    }

    fun setAppPreferredScreen(app: InstalledAppInfo, preferred: PreferredAppScreen) {
        val storedValue = if (preferred == PreferredAppScreen.DEFAULT) null else preferred.name
        viewModelScope.launch {
            shortcutDao.upsertAppShortcut(
                app.shortcut.copy(preferredLaunchScreen = storedValue).toEntity()
            )
            shortcutDao.setPreferredLaunchScreen(app.shortcut.packageName, storedValue)
            refreshInstalledApps()
            val label = when (preferred) {
                PreferredAppScreen.DEFAULT -> "Default (${_uiState.value.defaultAppLaunchScreen.label})"
                PreferredAppScreen.TOP_PRIMARY -> "Top Screen"
                PreferredAppScreen.BOTTOM_SECONDARY -> "Bottom Screen"
            }
            coordinator.postMessage("${app.shortcut.label}: always open on $label.")
        }
    }

    fun cycleAppPreferredScreen(app: InstalledAppInfo, forward: Boolean = true) {
        val entries = PreferredAppScreen.entries
        val cur = entries.indexOf(app.shortcut.preferredScreen).coerceAtLeast(0)
        val next = entries[(cur + if (forward) 1 else -1 + entries.size) % entries.size]
        setAppPreferredScreen(app, next)
    }

    fun setAppCustomCategory(app: InstalledAppInfo, category: AppCategoryOverride) {
        val storedValue = if (category == AppCategoryOverride.AUTO) null else category.name
        viewModelScope.launch {
            shortcutDao.upsertAppShortcut(
                app.shortcut.copy(customCategory = storedValue).toEntity()
            )
            shortcutDao.setCustomCategory(app.shortcut.packageName, storedValue)
            refreshInstalledApps()
            coordinator.postMessage("${app.shortcut.label}: Category set to ${category.label}.")
        }
    }

    fun cycleAppCustomCategory(app: InstalledAppInfo, forward: Boolean = true) {
        val entries = AppCategoryOverride.entries
        val cur = entries.indexOf(app.shortcut.categoryOverride).coerceAtLeast(0)
        val next = entries[(cur + if (forward) 1 else -1 + entries.size) % entries.size]
        setAppCustomCategory(app, next)
    }

    fun toggleAppInCollection(collectionId: String, packageName: String) {
        val col = _uiState.value.collections.firstOrNull { it.id == collectionId } ?: return
        val key = "app:$packageName"
        viewModelScope.launch {
            if (key in col.itemKeys) {
                collectionDao.deleteItem(collectionId, key)
            } else {
                collectionDao.upsertItem(CollectionItemEntity(collectionId, key, System.currentTimeMillis()))
            }
        }
    }

    fun selectAlphabetBucket(bucket: Char) {
        val state = _uiState.value
        val target = state.alphabetBar.firstIndexByBucket[bucket] ?: return
        val nextPulse = state.alphabetBar.jumpPulseToken + 1
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = buildAlphabetBar(
                    apps = current.filteredApps,
                    focusedIndex = target,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = nextPulse
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    override fun hasActiveLocalModal(): Boolean = _uiState.value.actionMenuApp != null

    override fun onHubActivated() {
        // Always open App Drawer on All Apps A-Z from top (Q3).
        val all = _uiState.value.allApps
        val filtered = applyFilter(all, AppsFilter.ALL, "")
        _uiState.update { current ->
            current.copy(
                activeFilter = AppsFilter.ALL,
                paneFocus = AppsPaneFocus.CONTENT,
                filteredApps = filtered,
                focusedIndex = 0,
                actionMenuApp = null,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionMenuFocusedIndex = 0,
                isInlineSearchActive = false,
                inlineSearchQuery = "",
                alphabetBar = buildAlphabetBar(
                    apps = filtered,
                    focusedIndex = 0,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (state.actionMenuApp != null) {
            dismissAppActionMenu()
            return true
        }
        if (state.alphabetBar.isFocused) {
            setAlphabetBarFocused(false)
            return true
        }
        if (state.paneFocus == AppsPaneFocus.CONTENT) {
            _uiState.update { it.copy(paneFocus = AppsPaneFocus.RAIL) }
            haptics.tick()
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val menuApp = state.actionMenuApp
        if (menuApp != null) {
            handleActionMenuCommand(command, state, menuApp)
            return
        }
        if (state.paneFocus == AppsPaneFocus.RAIL) {
            handleRailCommand(state, command)
            return
        }
        val count = state.filteredApps.size
        if (count == 0) {
            if (command == ControllerCommand.MOVE_LEFT) {
                _uiState.update { it.copy(paneFocus = AppsPaneFocus.RAIL) }
                haptics.tick()
            } else if (command != ControllerCommand.CONFIRM) {
                haptics.boundaryThud()
            }
            return
        }

        if (state.alphabetBar.isFocused) {
            when (command) {
                ControllerCommand.MOVE_UP -> stepAlphabetLetter(forward = false, pulseBubble = false)
                ControllerCommand.MOVE_DOWN -> stepAlphabetLetter(forward = true, pulseBubble = false)
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.CONFIRM -> {
                    setAlphabetBarFocused(false)
                    haptics.tick()
                }
                ControllerCommand.MOVE_RIGHT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val cols = state.columns.coerceAtLeast(1)
        val idx = state.focusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT -> {
                if (idx % cols == 0) {
                    _uiState.update { it.copy(paneFocus = AppsPaneFocus.RAIL) }
                    haptics.tick()
                } else {
                    moveTo(idx - 1, count)
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                val inRightmostSlot = (idx % cols == cols - 1) || (idx == count - 1)
                if (inRightmostSlot && state.alphabetBar.showLetters) {
                    setAlphabetBarFocused(true)
                    haptics.tick()
                } else {
                    moveTo(idx + 1, count)
                }
            }
            ControllerCommand.MOVE_UP -> moveTo(idx - cols, count)
            ControllerCommand.MOVE_DOWN -> moveTo(idx + cols, count)
            ControllerCommand.CONFIRM -> {
                val app = state.filteredApps.getOrNull(idx) ?: return
                haptics.confirm()
                launchApp(app)
            }
            else -> Unit
        }
    }

    private fun handleRailCommand(state: AppsUiState, command: ControllerCommand) {
        val categories = state.visibleCategories
        val curIdx = categories.indexOf(state.activeFilter).coerceAtLeast(0)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                if (curIdx <= 0) haptics.boundaryThud() else {
                    applySelectedFilter(categories[curIdx - 1], AppsPaneFocus.RAIL)
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (curIdx >= categories.lastIndex) haptics.boundaryThud() else {
                    applySelectedFilter(categories[curIdx + 1], AppsPaneFocus.RAIL)
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.CONFIRM -> {
                if (state.filteredApps.isNotEmpty()) {
                    _uiState.update { it.copy(paneFocus = AppsPaneFocus.CONTENT) }
                    haptics.confirm()
                    publishCurrentFocus()
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_LEFT -> haptics.boundaryThud()
            else -> Unit
        }
    }

    private fun handleActionMenuCommand(
        command: ControllerCommand,
        state: AppsUiState,
        app: InstalledAppInfo
    ) {
        val currentIndex = state.actionMenuFocusedIndex
        if (state.actionDrawerTab == ActionDrawerTab.QUICK) {
            val rows = buildAppQuickDrawerRows(
                collectionIds = state.collections.map { it.id },
                hasDualScreen = state.hasDualScreen
            )
            val maxIdx = (rows.size - 1).coerceAtLeast(0)
            val safeIdx = currentIndex.coerceIn(0, maxIdx)
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    val next = (safeIdx - 1).coerceAtLeast(0)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (safeIdx + 1).coerceAtMost(maxIdx)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.MOVE_LEFT -> {
                    when (rows.getOrNull(safeIdx)) {
                        AppQuickDrawerRow.AlwaysOpenOn -> {
                            haptics.tick()
                            cycleAppPreferredScreen(app, forward = false)
                        }
                        AppQuickDrawerRow.Category -> {
                            haptics.tick()
                            cycleAppCustomCategory(app, forward = false)
                        }
                        else -> haptics.boundaryThud()
                    }
                }
                ControllerCommand.MOVE_RIGHT -> {
                    when (rows.getOrNull(safeIdx)) {
                        AppQuickDrawerRow.AlwaysOpenOn -> {
                            haptics.tick()
                            cycleAppPreferredScreen(app, forward = true)
                        }
                        AppQuickDrawerRow.Category -> {
                            haptics.tick()
                            cycleAppCustomCategory(app, forward = true)
                        }
                        else -> haptics.boundaryThud()
                    }
                }
                ControllerCommand.CONFIRM -> {
                    when (val row = rows.getOrNull(safeIdx)) {
                        AppQuickDrawerRow.LaunchSingle -> {
                            haptics.confirm()
                            launchFromMenu(app)
                        }
                        AppQuickDrawerRow.LaunchTop -> {
                            haptics.confirm()
                            launchFromMenuOnScreen(app, AppLaunchScreen.TOP_PRIMARY)
                        }
                        AppQuickDrawerRow.LaunchBottom -> {
                            haptics.confirm()
                            launchFromMenuOnScreen(app, AppLaunchScreen.BOTTOM_SECONDARY)
                        }
                        AppQuickDrawerRow.AlwaysOpenOn -> {
                            haptics.tick()
                            cycleAppPreferredScreen(app, forward = true)
                        }
                        AppQuickDrawerRow.Category -> {
                            haptics.tick()
                            cycleAppCustomCategory(app, forward = true)
                        }
                        AppQuickDrawerRow.PinApp -> {
                            haptics.confirm()
                            togglePinnedToHome(app)
                        }
                        is AppQuickDrawerRow.Collection -> {
                            haptics.confirm()
                            toggleAppInCollection(row.collectionId, app.shortcut.packageName)
                        }
                        null -> Unit
                    }
                }
                else -> Unit
            }
        } else {
            val maxIdx = (appDetailsDrawerRowCount(state.hasDualScreen) - 1).coerceAtLeast(0)
            val safeIdx = currentIndex.coerceIn(0, maxIdx)
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    val next = (safeIdx - 1).coerceAtLeast(0)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (safeIdx + 1).coerceAtMost(maxIdx)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.CONFIRM -> {
                    if (state.hasDualScreen) {
                        when (safeIdx) {
                            0 -> {
                                haptics.confirm()
                                setAppPreferredScreen(app, PreferredAppScreen.DEFAULT)
                            }
                            1 -> refreshFromMenu()
                        }
                    } else {
                        refreshFromMenu()
                    }
                }
                else -> Unit
            }
        }
    }

    override fun onShortcutSlotAction(action: com.kvn92.androidfrontend.data.model.ShortcutSlotAction): Boolean {
        val state = _uiState.value
        val count = state.filteredApps.size
        return when (action) {
            com.kvn92.androidfrontend.data.model.ShortcutSlotAction.SMART_CONTEXT -> {
                val app = state.filteredApps.getOrNull(state.focusedIndex) ?: return false
                togglePinnedToHome(app)
                true
            }
            com.kvn92.androidfrontend.data.model.ShortcutSlotAction.BATCH_MULTI_SELECT,
            com.kvn92.androidfrontend.data.model.ShortcutSlotAction.JUMP_TOP_OR_BOTTOM -> {
                if (count == 0) return false
                val target = if (state.focusedIndex >= count - 1) 0 else count - 1
                jumpTo(target, count)
                true
            }
            else -> false
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (state.actionMenuApp != null) {
            when (command) {
                ControllerCommand.PREV_HUB -> selectAppDrawerTab(ActionDrawerTab.QUICK)
                ControllerCommand.NEXT_HUB -> selectAppDrawerTab(ActionDrawerTab.DETAILS)
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.PREV_HUB -> cycleFilter(forward = false)
            ControllerCommand.NEXT_HUB -> cycleFilter(forward = true)
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> {
                if (state.paneFocus == AppsPaneFocus.CONTENT) {
                    val app = state.filteredApps.getOrNull(state.focusedIndex) ?: return
                    openAppActionMenu(app)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.HOLD_ACTION_Y -> {
                if (state.paneFocus == AppsPaneFocus.CONTENT) {
                    val app = state.filteredApps.getOrNull(state.focusedIndex)
                    if (app != null) {
                        haptics.confirm()
                        togglePinnedToHome(app)
                    } else {
                        haptics.boundaryThud()
                    }
                } else {
                    haptics.boundaryThud()
                }
            }
            else -> Unit
        }
    }

    private fun cycleFilter(forward: Boolean) {
        val entries = _uiState.value.visibleCategories
        val cur = entries.indexOf(_uiState.value.activeFilter).coerceAtLeast(0)
        val next = entries[(cur + if (forward) 1 else -1 + entries.size) % entries.size]
        selectFilter(next)
        coordinator.postMessage(next.label)
    }

    private fun jumpTo(target: Int, count: Int) {
        if (count == 0 || target == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            val focusedTitle = current.filteredApps.getOrNull(target)?.shortcut?.label
            current.copy(
                focusedIndex = target,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = target,
                    totalCount = current.filteredApps.size,
                    isBarFocused = current.alphabetBar.isFocused
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun onAppTapped(index: Int) {
        val app = _uiState.value.filteredApps.getOrNull(index) ?: return
        _uiState.update { current ->
            current.copy(
                paneFocus = AppsPaneFocus.CONTENT,
                focusedIndex = index,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = app.shortcut.label,
                    focusedIndex = index,
                    totalCount = current.filteredApps.size,
                    isBarFocused = false
                )
            )
        }
        publishCurrentFocus()
        haptics.confirm()
        launchApp(app)
    }

    fun launchFromMenu(app: InstalledAppInfo) {
        dismissAppActionMenu()
        launchApp(app)
    }

    fun launchFromMenuOnScreen(app: InstalledAppInfo, screen: AppLaunchScreen) {
        dismissAppActionMenu()
        launchApp(app, explicitScreen = screen)
    }

    private fun launchApp(app: InstalledAppInfo, explicitScreen: AppLaunchScreen? = null) {
        val effectiveScreen = explicitScreen ?: app.shortcut.preferredScreen.resolveEffective(
            _uiState.value.defaultAppLaunchScreen
        )
        val targetDisplayId = dualScreenEngine.resolveAppLaunchDisplayId(effectiveScreen)
        val ok = systemBridge.launchApp(
            packageName = app.shortcut.packageName,
            activityName = app.shortcut.activityName,
            targetDisplayId = targetDisplayId
        )
        if (ok) {
            // Auto-close App Drawer on launch while respecting per-app screen preference (Q7).
            coordinator.closeAppDrawer(silent = true)
            val launchedOnSecondary = targetDisplayId != null &&
                targetDisplayId == dualScreenEngine.state.value.secondaryDisplayId
            if (launchedOnSecondary) {
                dualScreenEngine.markExternalAppOnSecondaryDisplay(app.shortcut.packageName)
            }
            if (explicitScreen != null && dualScreenEngine.state.value.hasSecondaryDisplay) {
                val where = if (effectiveScreen == AppLaunchScreen.BOTTOM_SECONDARY) "bottom screen" else "top screen"
                coordinator.postMessage("Opening ${app.shortcut.label} on $where.")
            }
            viewModelScope.launch {
                shortcutDao.upsertAppShortcut(
                    app.shortcut.copy(lastLaunchedEpochMs = System.currentTimeMillis()).toEntity()
                )
                playSessionTracker.onAppLaunched(
                    packageName = app.shortcut.packageName,
                    label = app.shortcut.label,
                    launchedOnBottomScreen = effectiveScreen == AppLaunchScreen.BOTTOM_SECONDARY
                )
            }
        } else {
            coordinator.postMessage("Could not launch ${app.shortcut.label}.")
        }
    }

    private fun moveTo(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            val focusedTitle = current.filteredApps.getOrNull(target)?.shortcut?.label
            current.copy(
                focusedIndex = target,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = target,
                    totalCount = current.filteredApps.size,
                    isBarFocused = current.alphabetBar.isFocused
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun setAlphabetBarFocused(focused: Boolean) {
        _uiState.update { current ->
            current.copy(
                alphabetBar = current.alphabetBar.copy(isFocused = focused && current.alphabetBar.showLetters)
            )
        }
    }

    private fun stepAlphabetLetter(forward: Boolean, pulseBubble: Boolean) {
        val state = _uiState.value
        val next = AlphabetIndex.nextAvailableBucketIndex(
            firstIndexByBucket = state.alphabetBar.firstIndexByBucket,
            currentBucket = state.alphabetBar.activeBucket,
            forward = forward
        )
        if (next == null) {
            haptics.boundaryThud()
            return
        }
        val nextPulse = if (pulseBubble) state.alphabetBar.jumpPulseToken + 1 else state.alphabetBar.jumpPulseToken
        _uiState.update { current ->
            val focusedTitle = current.filteredApps.getOrNull(next.second)?.shortcut?.label
            current.copy(
                focusedIndex = next.second,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = next.second,
                    totalCount = current.filteredApps.size,
                    isBarFocused = current.alphabetBar.isFocused,
                    jumpPulseToken = nextPulse
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun buildAlphabetBar(
        apps: List<InstalledAppInfo>,
        focusedIndex: Int,
        isBarFocused: Boolean,
        pulseToken: Int
    ): AlphabetBarState = AlphabetIndex.buildState(
        titles = apps.map { it.shortcut.label },
        focusedIndex = focusedIndex,
        itemsPerPage = AppsGridLayoutMath.ITEMS_PER_PAGE,
        isAlphabeticalSort = true,
        isBarFocused = isBarFocused,
        jumpPulseToken = pulseToken
    )

    private fun applyFilter(
        apps: List<InstalledAppInfo>,
        filter: AppsFilter,
        query: String = _uiState.value.inlineSearchQuery
    ): List<InstalledAppInfo> {
        val base = AppsCatalogHelper.filterApps(apps, filter, emulatorPackages)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return base
        return base.filter { app ->
            app.shortcut.label.contains(trimmed, ignoreCase = true) ||
                app.shortcut.packageName.contains(trimmed, ignoreCase = true)
        }
    }

    private fun publishCurrentFocus() {
        // Dedicated App Drawer preserves Screen 1's active hub focusedPreview cleanly.
    }

    companion object {
        const val ACTION_MENU_LAUNCH_TOP = 0
        const val ACTION_MENU_LAUNCH_BOTTOM = 1
        const val ACTION_MENU_CYCLE_PREFERRED = 2
        const val ACTION_MENU_TOGGLE_PIN = 3
        const val ACTION_MENU_LAST_INDEX = 3
    }
}
