package com.kvn92.arcds.data.remote.impl

import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.arr
import com.kvn92.arcds.core.json.intVal
import com.kvn92.arcds.core.json.str
import com.kvn92.arcds.data.model.LaunchBoxCandidateGame
import com.kvn92.arcds.data.model.LaunchBoxImageEntry
import com.kvn92.arcds.data.model.LaunchBoxRegionPriority
import com.kvn92.arcds.data.model.LaunchBoxResolvedMedia
import com.kvn92.arcds.data.model.LaunchBoxScraperConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

data class LaunchBoxIndexSummary(
    val gamesIndexed: Int,
    val consolesIndexed: Int,
    val updatedEpochMs: Long,
    val schemaVersion: Int = 1
)

/**
 * Pure-JVM streaming LaunchBox GamesDB indexer and matcher.
 * Downloads `https://gamesdb.launchbox-app.com/Metadata.zip` (zero API key required),
 * SAX-parses `Metadata.xml` in bounded memory (filtering to active ArcDS console platforms),
 * and writes compact per-console JSONL shards under `indexDir/<consoleId>.jsonl` plus `manifest.json`.
 */
class LaunchBoxCatalogIndexer(
    private val indexDir: File,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    private val shardCache = LinkedHashMap<String, List<LaunchBoxCandidateGame>>(8, 0.75f, true)
    private val cacheLock = Any()

    fun hasShard(consoleId: String): Boolean = shardFile(consoleId).let { it.exists() && it.length() > 0L }

    fun isSchemaCurrent(): Boolean = (readManifest()?.schemaVersion ?: 0) >= INDEX_SCHEMA_VERSION

    fun shardFile(consoleId: String): File = File(indexDir, "${consoleId.trim().lowercase(Locale.ROOT)}.jsonl")

    fun manifestFile(): File = File(indexDir, "manifest.json")

    fun readManifest(): LaunchBoxIndexSummary? {
        val file = manifestFile()
        if (!file.exists()) return null
        return runCatching {
            @Suppress("UNCHECKED_CAST")
            val obj = SimpleJson.parse(file.readText(Charsets.UTF_8)) as? Map<String, Any?> ?: return null
            LaunchBoxIndexSummary(
                gamesIndexed = obj.intVal("gamesIndexed") ?: 0,
                consolesIndexed = obj.intVal("consolesIndexed") ?: 0,
                updatedEpochMs = (obj["updatedEpochMs"] as? Number)?.toLong() ?: 0L,
                schemaVersion = obj.intVal("schemaVersion") ?: 1
            )
        }.getOrNull()
    }

    suspend fun downloadAndIndex(
        targetConsoleIds: Set<String> = emptySet(),
        onProgress: (progressFraction: Float, statusMessage: String) -> Unit = { _, _ -> }
    ): Result<LaunchBoxIndexSummary> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(0.02f, "Connecting to LaunchBox GamesDB...")
            val request = Request.Builder()
                .url(METADATA_ZIP_URL)
                .header("User-Agent", "ArcDS/0.1 (Android Handheld Launcher)")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("LaunchBox metadata download failed: HTTP ${response.code}")
                }
                val body = response.body ?: error("LaunchBox metadata response body was empty")
                val totalBytes = body.contentLength().coerceAtLeast(1L)
                val tempZip = File.createTempFile("arcds_lb_", ".zip", indexDir.apply { mkdirs() })
                try {
                    body.byteStream().use { input ->
                        FileOutputStream(tempZip).use { output ->
                            val buf = ByteArray(32 * 1024)
                            var copied = 0L
                            var lastEmitMs = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                copied += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs > 180L) {
                                    lastEmitMs = now
                                    val frac = if (body.contentLength() > 0L) {
                                        (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) * 0.58f
                                    } else {
                                        0.25f
                                    }
                                    val mb = copied / (1024f * 1024f)
                                    onProgress(frac, String.format(Locale.US, "Downloading LaunchBox DB (%.1f MB)...", mb))
                                }
                            }
                        }
                    }
                    onProgress(0.62f, "Indexing LaunchBox catalog...")
                    val summary = FileInputStream(tempZip).use { fis ->
                        indexFromZipStream(
                            zipInputStream = ZipInputStream(fis),
                            targetConsoleIds = targetConsoleIds,
                            indexDir = indexDir
                        ) { _, msg -> onProgress(0.82f, msg) }
                    }
                    synchronized(cacheLock) { shardCache.clear() }
                    onProgress(1f, "Indexed ${summary.gamesIndexed} LaunchBox titles across ${summary.consolesIndexed} consoles.")
                    summary
                } finally {
                    runCatching { tempZip.delete() }
                }
            }
        }
    }

    fun matchGame(
        consoleId: String,
        gameTitle: String,
        romFileName: String? = null
    ): LaunchBoxCandidateGame? {
        val candidates = loadShard(consoleId)
        if (candidates.isEmpty()) return null
        val targetKeys = buildList {
            add(foldTitle(gameTitle))
            romFileName?.let { raw ->
                val stem = raw.substringBeforeLast('.')
                add(foldTitle(stem))
                add(foldTitle(stripTags(stem)))
            }
            add(foldTitle(stripTags(gameTitle)))
        }.filter { it.isNotBlank() }.distinct()
        if (targetKeys.isEmpty()) return null

        val targetNorms = targetKeys.map { it.lowercase(Locale.ROOT) }.toSet()
        // 1. Exact folded match against primary name
        candidates.firstOrNull { foldTitle(it.name) in targetNorms }?.let { return it }
        // 2. Exact folded match against alternate names
        candidates.firstOrNull { c ->
            c.alternateNames.any { alt -> foldTitle(alt) in targetNorms }
        }?.let { return it }
        // 3. Long-vowel / article-stripped fallback
        val looseTargets = targetNorms.map { stripLeadingArticle(it) }.toSet()
        candidates.firstOrNull { stripLeadingArticle(foldTitle(it.name)) in looseTargets }?.let { return it }
        return candidates.firstOrNull { c ->
            c.alternateNames.any { alt -> stripLeadingArticle(foldTitle(alt)) in looseTargets }
        }
    }

    fun findByDatabaseId(consoleId: String, databaseId: Int): LaunchBoxCandidateGame? =
        loadShard(consoleId).firstOrNull { it.databaseId == databaseId }

    fun searchCandidates(
        consoleId: String,
        query: String,
        limit: Int = 24
    ): List<LaunchBoxCandidateGame> {
        val shard = loadShard(consoleId)
        if (shard.isEmpty()) return emptyList()
        val foldedQuery = foldTitle(stripTags(query))
        if (foldedQuery.isBlank()) return shard.take(limit)
        val tokens = foldedQuery.split(' ').filter { it.isNotBlank() }
        return shard.mapNotNull { candidate ->
            val primary = foldTitle(candidate.name)
            val alts = candidate.alternateNames.map { foldTitle(it) }
            val score = when {
                primary == foldedQuery -> 100
                alts.any { it == foldedQuery } -> 95
                primary.startsWith(foldedQuery) -> 80
                primary.contains(foldedQuery) -> 65
                alts.any { it.contains(foldedQuery) } -> 55
                tokens.isNotEmpty() && tokens.all { t -> primary.contains(t) } -> 45
                tokens.isNotEmpty() && tokens.all { t -> alts.any { it.contains(t) } } -> 35
                else -> 0
            }
            if (score > 0) score to candidate else null
        }
            .sortedWith(compareByDescending<Pair<Int, LaunchBoxCandidateGame>> { it.first }.thenBy { it.second.name.lowercase(Locale.ROOT) })
            .take(limit)
            .map { it.second }
    }

    private fun loadShard(consoleId: String): List<LaunchBoxCandidateGame> {
        val key = consoleId.trim().lowercase(Locale.ROOT)
        synchronized(cacheLock) {
            shardCache[key]?.let { return it }
        }
        val file = shardFile(key)
        if (!file.exists()) return emptyList()
        val loaded = runCatching {
            BufferedReader(InputStreamReader(FileInputStream(file), Charsets.UTF_8)).useLines { seq ->
                seq.mapNotNull { line -> decodeCandidateJson(line) }.toList()
            }
        }.getOrDefault(emptyList())
        synchronized(cacheLock) {
            if (shardCache.size >= 8) {
                val eldest = shardCache.entries.firstOrNull()?.key
                if (eldest != null) shardCache.remove(eldest)
            }
            shardCache[key] = loaded
        }
        return loaded
    }

    companion object {
        const val METADATA_ZIP_URL = "https://gamesdb.launchbox-app.com/Metadata.zip"
        const val INDEX_SCHEMA_VERSION = 2

        /**
         * Complete mapping from all 55 ArcDS console IDs to canonical LaunchBox `<Platform>` names.
         */
        val CONSOLE_TO_LAUNCHBOX_PLATFORM: Map<String, String> = mapOf(
            "nes" to "Nintendo Entertainment System",
            "snes" to "Super Nintendo Entertainment System",
            "n64" to "Nintendo 64",
            "gc" to "Nintendo GameCube",
            "wii" to "Nintendo Wii",
            "wiiu" to "Nintendo Wii U",
            "switch" to "Nintendo Switch",
            "switch2" to "Nintendo Switch 2",
            "gb" to "Nintendo Game Boy",
            "gbc" to "Nintendo Game Boy Color",
            "gba" to "Nintendo Game Boy Advance",
            "nds" to "Nintendo DS",
            "3ds" to "Nintendo 3DS",
            "fds" to "Nintendo Famicom Disk System",
            "virtualboy" to "Nintendo Virtual Boy",
            "pokemini" to "Nintendo Pokemon Mini",
            "psx" to "Sony Playstation",
            "ps2" to "Sony Playstation 2",
            "ps3" to "Sony Playstation 3",
            "psp" to "Sony PSP",
            "psvita" to "Sony Playstation Vita",
            "sms" to "Sega Master System",
            "genesis" to "Sega Genesis",
            "saturn" to "Sega Saturn",
            "dreamcast" to "Sega Dreamcast",
            "gamegear" to "Sega Game Gear",
            "segacd" to "Sega CD",
            "sega32x" to "Sega 32X",
            "sg1000" to "Sega SG-1000",
            "arcade" to "Arcade",
            "pcengine" to "NEC TurboGrafx-16",
            "pcenginecd" to "NEC TurboGrafx-CD",
            "neogeo" to "SNK Neo Geo AES",
            "neogeocd" to "SNK Neo Geo CD",
            "ngp" to "SNK Neo Geo Pocket",
            "ngpc" to "SNK Neo Geo Pocket Color",
            "wonderswan" to "WonderSwan",
            "wonderswancolor" to "WonderSwan Color",
            "atari2600" to "Atari 2600",
            "atari5200" to "Atari 5200",
            "atari7800" to "Atari 7800",
            "atarilynx" to "Atari Lynx",
            "atarijaguar" to "Atari Jaguar",
            "colecovision" to "ColecoVision",
            "intellivision" to "Mattel Intellivision",
            "3do" to "3DO Interactive Multiplayer",
            "msx" to "Microsoft MSX",
            "c64" to "Commodore 64",
            "amiga" to "Commodore Amiga",
            "pico8" to "PICO-8",
            "dos" to "MS-DOS",
            "scummvm" to "ScummVM",
            "windows" to "Windows",
            "xbox" to "Microsoft Xbox",
            "xbox360" to "Microsoft Xbox 360"
        )

        private val PLATFORM_TO_CONSOLE_IDS: Map<String, List<String>> =
            CONSOLE_TO_LAUNCHBOX_PLATFORM.entries
                .groupBy({ it.value.lowercase(Locale.ROOT) }, { it.key })

        private val REGION_TAG_REGEX = Regex("\\([^)]*\\)|\\[[^]]*]")
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]+")
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        fun platformNameForConsole(consoleId: String): String? =
            CONSOLE_TO_LAUNCHBOX_PLATFORM[consoleId.trim().lowercase(Locale.ROOT)]

        fun stripTags(raw: String): String =
            raw.replace(REGION_TAG_REGEX, " ").replace(MULTI_SPACE_REGEX, " ").trim()

        fun foldTitle(raw: String): String {
            if (raw.isBlank()) return ""
            val nfd = Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            return nfd.lowercase(Locale.ROOT)
                .replace("&", " and ")
                .replace(Regex("['’`:._/\\-]+"), " ")
                .replace(NON_ALNUM_REGEX, " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }

        private fun stripLeadingArticle(folded: String): String = when {
            folded.startsWith("the ") -> folded.removePrefix("the ").trim()
            folded.startsWith("a ") -> folded.removePrefix("a ").trim()
            else -> folded
        }

        fun detectPreferredRegions(
            romNameHint: String?,
            priority: LaunchBoxRegionPriority
        ): List<String> {
            val base = priority.preferredOrder
            if (priority != LaunchBoxRegionPriority.ROM_TAG_THEN_NA || romNameHint.isNullOrBlank()) {
                return base
            }
            val lower = romNameHint.lowercase(Locale.ROOT)
            val romTag = when {
                "(usa" in lower || "(us)" in lower -> "North America"
                "(japan" in lower || "(jp)" in lower -> "Japan"
                "(europe" in lower || "(eu)" in lower || "(pal)" in lower -> "Europe"
                "(world" in lower -> "World"
                else -> null
            } ?: return base
            return buildList {
                add(romTag)
                base.forEach { if (it != romTag) add(it) }
            }
        }

        /**
         * Resolves best LaunchBox image URLs and text metadata honoring every toggle inside [config].
         */
        fun selectBestMediaForConfig(
            entry: LaunchBoxCandidateGame,
            romNameHint: String?,
            config: LaunchBoxScraperConfig
        ): LaunchBoxResolvedMedia {
            val preferredRegions = detectPreferredRegions(romNameHint, config.regionPriority)
            fun pick(types: List<String>): String? {
                if (types.isEmpty() || entry.images.isEmpty()) return null
                for (type in types) {
                    val matching = entry.images.filter { it.type.equals(type, ignoreCase = true) && it.fileName.isNotBlank() }
                    if (matching.isEmpty()) continue
                    for (region in preferredRegions) {
                        matching.firstOrNull {
                            it.region.equals(region, ignoreCase = true) ||
                                (it.region?.contains(region, ignoreCase = true) == true)
                        }?.let { return it.fullUrl }
                    }
                    // Fallback to region-less image or first available
                    matching.firstOrNull { it.region.isNullOrBlank() }?.let { return it.fullUrl }
                    return matching.first().fullUrl
                }
                return null
            }

            val frontTypes = buildList {
                if (config.boxFront) add("Box - Front")
                if (config.boxFront && config.boxReconstructedFallback) add("Box - Front - Reconstructed")
                if (config.boxFront && config.boxFanartFallback) add("Fanart - Box - Front")
            }
            val backTypes = buildList {
                if (config.boxBack) add("Box - Back")
                if (config.boxBack && config.boxReconstructedFallback) add("Box - Back - Reconstructed")
                if (config.boxBack && config.boxFanartFallback) add("Fanart - Box - Back")
            }
            val cartTypes = if (config.cartAndDisc) {
                listOf("Cart - 3D", "Disc", "Cart - Front", "Fanart - Disc", "Fanart - Cart - Front")
            } else emptyList()
            val bannerTypes = if (config.bannerAndFlyer) {
                listOf("Banner", "Steam Banner", "Advertisement Flyer - Front", "Arcade - Cabinet")
            } else emptyList()

            return LaunchBoxResolvedMedia(
                databaseId = entry.databaseId,
                boxFrontUrl = pick(frontTypes),
                boxBackUrl = pick(backTypes),
                boxSpineUrl = if (config.boxSpine) pick(listOf("Box - Spine")) else null,
                boxFullUrl = if (config.boxFullWrapAutoSlice) pick(listOf("Box - Full")) else null,
                box3dUrl = if (config.box3d) pick(listOf("Box - 3D")) else null,
                clearLogoUrl = if (config.clearLogoAndMarquee) pick(listOf("Clear Logo", "Arcade - Marquee")) else null,
                cartDiscUrl = pick(cartTypes),
                heroBackgroundUrl = if (config.fanartBackground) pick(listOf("Fanart - Background", "Arcade - Cabinet")) else null,
                screenshotUrl = if (config.gameplayScreenshot) pick(listOf("Screenshot - Gameplay", "Screenshot - Game Select")) else null,
                titleScreenUrl = if (config.titleScreenshot) pick(listOf("Screenshot - Game Title")) else null,
                bannerUrl = pick(bannerTypes),
                videoPreviewUrl = if (config.videoPreview) {
                    com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl(entry.videoUrl)
                } else {
                    null
                },
                synopsis = if (config.richTextMetadata) entry.overview?.takeIf { it.isNotBlank() } else null,
                releaseYear = if (config.richTextMetadata) entry.releaseYear else null,
                developer = if (config.richTextMetadata) entry.developer?.takeIf { it.isNotBlank() } else null,
                publisher = if (config.richTextMetadata) entry.publisher?.takeIf { it.isNotBlank() } else null,
                genre = if (config.richTextMetadata) entry.genres?.takeIf { it.isNotBlank() } else null,
                players = if (config.richTextMetadata) entry.maxPlayers?.takeIf { it.isNotBlank() } else null,
                rating = if (config.richTextMetadata) entry.rating else null
            )
        }

        /**
         * Pure-JVM streaming ZIP + SAX XML indexer so unit tests execute identically without Android stubs.
         * Expects `Metadata.xml` inside [zipInputStream].
         */
        fun indexFromZipStream(
            zipInputStream: ZipInputStream,
            targetConsoleIds: Set<String> = emptySet(),
            indexDir: File,
            onProgress: (gamesIndexed: Int, statusMessage: String) -> Unit = { _, _ -> }
        ): LaunchBoxIndexSummary {
            indexDir.mkdirs()
            while (true) {
                val entry = zipInputStream.nextEntry ?: break
                if (entry.name.equals("Metadata.xml", ignoreCase = true) ||
                    entry.name.endsWith("/Metadata.xml", ignoreCase = true)
                ) {
                    return indexFromMetadataXmlStream(
                        xmlInputStream = zipInputStream,
                        targetConsoleIds = targetConsoleIds,
                        indexDir = indexDir,
                        onProgress = onProgress
                    )
                }
            }
            return LaunchBoxIndexSummary(0, 0, System.currentTimeMillis())
        }

        fun indexFromMetadataXmlStream(
            xmlInputStream: InputStream,
            targetConsoleIds: Set<String> = emptySet(),
            indexDir: File,
            onProgress: (gamesIndexed: Int, statusMessage: String) -> Unit = { _, _ -> }
        ): LaunchBoxIndexSummary {
            indexDir.mkdirs()
            val normalizedTargets = targetConsoleIds.map { it.trim().lowercase(Locale.ROOT) }.toSet()
            val gamesById = LinkedHashMap<Int, MutableGameRecord>(8192)
            val consoleById = HashMap<Int, List<String>>(8192)

            val factory = SAXParserFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            }
            val parser = factory.newSAXParser()

            val handler = object : DefaultHandler() {
                private var inGame = false
                private var inAlt = false
                private var inImage = false
                private var inVideo = false
                private var currentTag = ""
                private val textBuf = StringBuilder(256)

                private var gId = 0
                private var gName = ""
                private var gPlatform = ""
                private var gOverview = ""
                private var gReleaseYear: Int? = null
                private var gDev = ""
                private var gPub = ""
                private var gGenres = ""
                private var gPlayers = ""
                private var gRating: Float? = null
                private var gVideoUrl = ""
                private var gThemeVideoUrl = ""

                private var aId = 0
                private var aName = ""

                private var iId = 0
                private var iFile = ""
                private var iType = ""
                private var iRegion = ""

                private var vId = 0
                private var vUrl = ""

                private var parsedGames = 0

                override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes?) {
                    textBuf.setLength(0)
                    currentTag = qName
                    when (qName) {
                        "Game" -> {
                            inGame = true
                            gId = 0; gName = ""; gPlatform = ""; gOverview = ""
                            gReleaseYear = null; gDev = ""; gPub = ""; gGenres = ""; gPlayers = ""; gRating = null
                            gVideoUrl = ""; gThemeVideoUrl = ""
                        }
                        "GameAlternateName" -> {
                            inAlt = true; aId = 0; aName = ""
                        }
                        "GameImage" -> {
                            inImage = true; iId = 0; iFile = ""; iType = ""; iRegion = ""
                        }
                        "GameVideo" -> {
                            inVideo = true; vId = 0; vUrl = ""
                        }
                    }
                }

                override fun characters(ch: CharArray, start: Int, length: Int) {
                    if (inGame || inAlt || inImage || inVideo) {
                        textBuf.append(ch, start, length)
                    }
                }

                override fun endElement(uri: String?, localName: String?, qName: String) {
                    val value = textBuf.toString().trim()
                    when {
                        inGame -> when {
                            qName == "DatabaseID" -> gId = value.toIntOrNull() ?: 0
                            qName == "Name" -> gName = value
                            qName == "Platform" -> gPlatform = value
                            qName == "Overview" -> gOverview = value
                            qName == "ReleaseYear" -> gReleaseYear = value.take(4).toIntOrNull()
                            qName == "ReleaseDate" -> if (gReleaseYear == null && value.length >= 4) {
                                gReleaseYear = value.take(4).toIntOrNull()
                            }
                            qName == "Developer" -> gDev = value
                            qName == "Publisher" -> gPub = value
                            qName == "Genres" -> gGenres = value.replace(";", " / ").trim()
                            qName == "MaxPlayers" -> gPlayers = value
                            qName == "CommunityRating" -> gRating = value.toFloatOrNull()?.let { (it / 5f).coerceIn(0f, 1f) }
                            qName.equals("VideoURL", ignoreCase = true) -> if (value.isNotBlank()) gVideoUrl = value
                            qName.equals("ThemeVideoURL", ignoreCase = true) -> if (value.isNotBlank()) gThemeVideoUrl = value
                            qName == "Game" -> {
                                inGame = false
                                val matchedConsoles = PLATFORM_TO_CONSOLE_IDS[gPlatform.lowercase(Locale.ROOT)]
                                    ?.filter { normalizedTargets.isEmpty() || it in normalizedTargets }
                                    .orEmpty()
                                if (gId > 0 && gName.isNotBlank() && matchedConsoles.isNotEmpty()) {
                                    val preferredVideo = com.kvn92.arcds.data.model.VideoPreviewUrlResolver
                                        .pickPreferredVideoUrl(
                                            candidates = listOf(gThemeVideoUrl, gVideoUrl),
                                            allowYouTube = true
                                        )
                                    gamesById[gId] = MutableGameRecord(
                                        databaseId = gId,
                                        name = gName,
                                        platform = gPlatform,
                                        overview = gOverview.takeIf { it.isNotBlank() }?.take(1200),
                                        releaseYear = gReleaseYear,
                                        developer = gDev.takeIf { it.isNotBlank() },
                                        publisher = gPub.takeIf { it.isNotBlank() },
                                        genres = gGenres.takeIf { it.isNotBlank() },
                                        maxPlayers = gPlayers.takeIf { it.isNotBlank() },
                                        rating = gRating,
                                        videoUrl = preferredVideo
                                    )
                                    consoleById[gId] = matchedConsoles
                                    parsedGames++
                                    if (parsedGames % 5000 == 0) {
                                        onProgress(parsedGames, "Parsed $parsedGames LaunchBox games...")
                                    }
                                }
                            }
                        }
                        inAlt -> when (qName) {
                            "DatabaseID" -> aId = value.toIntOrNull() ?: 0
                            "AlternateName" -> aName = value
                            "GameAlternateName" -> {
                                inAlt = false
                                if (aId > 0 && aName.isNotBlank()) {
                                    gamesById[aId]?.alternateNames?.add(aName)
                                }
                            }
                        }
                        inImage -> when (qName) {
                            "DatabaseID" -> iId = value.toIntOrNull() ?: 0
                            "FileName" -> iFile = value
                            "Type" -> iType = value
                            "Region" -> iRegion = value
                            "GameImage" -> {
                                inImage = false
                                if (iId > 0 && iFile.isNotBlank() && iType.isNotBlank() && iType in SUPPORTED_IMAGE_TYPES) {
                                    val rec = gamesById[iId]
                                    if (rec != null && rec.images.size < 40) {
                                        rec.images.add(LaunchBoxImageEntry(iFile, iType, iRegion.takeIf { it.isNotBlank() }))
                                    }
                                }
                            }
                        }
                        inVideo -> when {
                            qName == "DatabaseID" -> vId = value.toIntOrNull() ?: 0
                            qName.equals("VideoURL", ignoreCase = true) ||
                                qName.equals("FileName", ignoreCase = true) -> {
                                if (vUrl.isBlank() && value.isNotBlank()) vUrl = value
                            }
                            qName == "GameVideo" -> {
                                inVideo = false
                                if (vId > 0 && vUrl.isNotBlank()) {
                                    val normalized = com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl(vUrl)
                                    if (normalized != null) {
                                        gamesById[vId]?.let { rec ->
                                            rec.videoUrl = com.kvn92.arcds.data.model.VideoPreviewUrlResolver
                                                .pickPreferredVideoUrl(
                                                    candidates = listOf(rec.videoUrl, normalized),
                                                    allowYouTube = true
                                                )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    textBuf.setLength(0)
                    currentTag = ""
                }
            }

            parser.parse(xmlInputStream, handler)

            val groupedByConsole = LinkedHashMap<String, MutableList<MutableGameRecord>>()
            for ((id, record) in gamesById) {
                val consoles = consoleById[id].orEmpty()
                for (cid in consoles) {
                    groupedByConsole.getOrPut(cid) { mutableListOf() }.add(record)
                }
            }
            for ((cid, records) in groupedByConsole) {
                val target = File(indexDir, "$cid.jsonl")
                val tmp = File(indexDir, "$cid.jsonl.tmp")
                BufferedWriter(OutputStreamWriter(FileOutputStream(tmp), Charsets.UTF_8)).use { writer ->
                    for (r in records) {
                        writer.write(encodeCandidateJson(r))
                        writer.newLine()
                    }
                }
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            }

            val summary = LaunchBoxIndexSummary(
                gamesIndexed = gamesById.size,
                consolesIndexed = groupedByConsole.size,
                updatedEpochMs = System.currentTimeMillis(),
                schemaVersion = INDEX_SCHEMA_VERSION
            )
            File(indexDir, "manifest.json").writeText(
                "{\"gamesIndexed\":${summary.gamesIndexed},\"consolesIndexed\":${summary.consolesIndexed},\"updatedEpochMs\":${summary.updatedEpochMs},\"schemaVersion\":${summary.schemaVersion}}",
                Charsets.UTF_8
            )
            return summary
        }

        private val SUPPORTED_IMAGE_TYPES: Set<String> = setOf(
            "Box - Front",
            "Box - Front - Reconstructed",
            "Fanart - Box - Front",
            "Box - Back",
            "Box - Back - Reconstructed",
            "Fanart - Box - Back",
            "Box - Spine",
            "Box - Full",
            "Box - 3D",
            "Clear Logo",
            "Arcade - Marquee",
            "Cart - Front",
            "Cart - 3D",
            "Disc",
            "Fanart - Cart - Front",
            "Fanart - Disc",
            "Fanart - Background",
            "Screenshot - Gameplay",
            "Screenshot - Game Title",
            "Screenshot - Game Select",
            "Banner",
            "Steam Banner",
            "Advertisement Flyer - Front",
            "Arcade - Cabinet"
        )

        private class MutableGameRecord(
            val databaseId: Int,
            val name: String,
            val platform: String,
            val overview: String?,
            val releaseYear: Int?,
            val developer: String?,
            val publisher: String?,
            val genres: String?,
            val maxPlayers: String?,
            val rating: Float?,
            var videoUrl: String? = null,
            val alternateNames: MutableList<String> = mutableListOf(),
            val images: MutableList<LaunchBoxImageEntry> = mutableListOf()
        )

        private fun escapeJson(raw: String): String = buildString(raw.length + 8) {
            for (ch in raw) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 0x20) append(' ') else append(ch)
                }
            }
        }

        private fun encodeCandidateJson(r: MutableGameRecord): String = buildString {
            append("{\"id\":").append(r.databaseId)
            append(",\"n\":\"").append(escapeJson(r.name)).append('"')
            append(",\"p\":\"").append(escapeJson(r.platform)).append('"')
            if (!r.overview.isNullOrBlank()) append(",\"o\":\"").append(escapeJson(r.overview)).append('"')
            if (r.releaseYear != null) append(",\"y\":").append(r.releaseYear)
            if (!r.developer.isNullOrBlank()) append(",\"d\":\"").append(escapeJson(r.developer)).append('"')
            if (!r.publisher.isNullOrBlank()) append(",\"pb\":\"").append(escapeJson(r.publisher)).append('"')
            if (!r.genres.isNullOrBlank()) append(",\"g\":\"").append(escapeJson(r.genres)).append('"')
            if (!r.maxPlayers.isNullOrBlank()) append(",\"pl\":\"").append(escapeJson(r.maxPlayers)).append('"')
            if (r.rating != null) append(",\"rt\":").append(r.rating)
            if (!r.videoUrl.isNullOrBlank()) append(",\"v\":\"").append(escapeJson(r.videoUrl!!)).append('"')
            if (r.alternateNames.isNotEmpty()) {
                append(",\"a\":[")
                r.alternateNames.forEachIndexed { idx, alt ->
                    if (idx > 0) append(',')
                    append('"').append(escapeJson(alt)).append('"')
                }
                append(']')
            }
            if (r.images.isNotEmpty()) {
                append(",\"i\":[")
                r.images.forEachIndexed { idx, img ->
                    if (idx > 0) append(',')
                    append("{\"f\":\"").append(escapeJson(img.fileName))
                    append("\",\"t\":\"").append(escapeJson(img.type)).append('"')
                    if (!img.region.isNullOrBlank()) append(",\"r\":\"").append(escapeJson(img.region)).append('"')
                    append('}')
                }
                append(']')
            }
            append('}')
        }

        @Suppress("UNCHECKED_CAST")
        internal fun decodeCandidateJson(line: String): LaunchBoxCandidateGame? {
            if (line.isBlank()) return null
            return runCatching {
                val obj = SimpleJson.parse(line) as? Map<String, Any?> ?: return null
                val id = obj.intVal("id") ?: return null
                val name = obj.str("n") ?: return null
                val platform = obj.str("p").orEmpty()
                val alts = obj.arr("a").orEmpty().mapNotNull { it as? String }
                val images = obj.arr("i").orEmpty().mapNotNull { entry ->
                    val m = entry as? Map<String, Any?> ?: return@mapNotNull null
                    val f = m.str("f") ?: return@mapNotNull null
                    val t = m.str("t") ?: return@mapNotNull null
                    LaunchBoxImageEntry(fileName = f, type = t, region = m.str("r"))
                }
                LaunchBoxCandidateGame(
                    databaseId = id,
                    name = name,
                    platform = platform,
                    alternateNames = alts,
                    overview = obj.str("o"),
                    releaseYear = obj.intVal("y"),
                    developer = obj.str("d"),
                    publisher = obj.str("pb"),
                    genres = obj.str("g"),
                    maxPlayers = obj.str("pl"),
                    rating = (obj["rt"] as? Number)?.toFloat(),
                    videoUrl = obj.str("v"),
                    images = images
                )
            }.getOrNull()
        }
    }
}
