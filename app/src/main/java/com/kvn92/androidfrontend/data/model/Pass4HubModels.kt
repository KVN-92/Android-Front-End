package com.kvn92.androidfrontend.data.model

/**
 * Active pane focus for the Two-Pane Console Settings menu.
 */
enum class SettingsPaneFocus {
    RAIL,
    CONTENT
}

/**
 * Pure-Kotlin RetroAchievements Trophy Room helpers testable on the JVM.
 */
object TrophyRoomMatcher {

    fun normalizeTitle(raw: String): String =
        raw.lowercase()
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()

    private fun GameItem.hasArtwork(): Boolean =
        !boxArtUrl.isNullOrBlank() || !heroArtUrl.isNullOrBlank()

    fun matchLocalGames(
        recentGames: List<RecentRaGame>,
        localGames: List<GameItem>
    ): Map<String, GameItem> {
        if (recentGames.isEmpty() || localGames.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, GameItem>(recentGames.size)
        val byNormalizedTitle = localGames.groupBy { normalizeTitle(it.displayTitle) }
        val byOverrideId = localGames
            .mapNotNull { game ->
                val id = game.raGameIdOverride?.trim()?.takeIf { it.isNotEmpty() }
                if (id != null) id to game else null
            }
            .groupBy({ it.first }, { it.second })

        for (recent in recentGames) {
            val raId = recent.gameId.trim()
            if (raId.isEmpty()) continue

            // 1. Explicit RA Game ID override always wins.
            val overrideCandidates = byOverrideId[raId]
            if (!overrideCandidates.isNullOrEmpty()) {
                result[raId] = overrideCandidates.firstOrNull { it.hasArtwork() }
                    ?: overrideCandidates.first()
                continue
            }

            // 2. Exact normalized title match, preferring entries with cover/hero art.
            val targetNorm = normalizeTitle(recent.title)
            if (targetNorm.isEmpty()) continue

            val exactCandidates = byNormalizedTitle[targetNorm]
            if (!exactCandidates.isNullOrEmpty()) {
                result[raId] = exactCandidates.firstOrNull { it.hasArtwork() }
                    ?: exactCandidates.first()
                continue
            }

            // 3. Substring fallback for subtitle/edition mismatches (min 4 chars).
            if (targetNorm.length >= 4) {
                val substringCandidates = localGames.filter { game ->
                    val candidateNorm = normalizeTitle(game.displayTitle)
                    candidateNorm.length >= 4 &&
                        (candidateNorm.contains(targetNorm) || targetNorm.contains(candidateNorm))
                }
                if (substringCandidates.isNotEmpty()) {
                    result[raId] = substringCandidates.firstOrNull { it.hasArtwork() }
                        ?: substringCandidates.first()
                }
            }
        }
        return result
    }

    fun countMasteredGames(recentGames: List<RecentRaGame>): Int =
        recentGames.count { it.totalCount > 0 && it.unlockedCount >= it.totalCount }

    /**
     * Maps a RetroAchievements ConsoleName to the launcher's built-in console ID.
     * Specific names are checked before shorter overlapping substrings.
     */
    fun resolveConsoleIdForRaName(consoleName: String): String? {
        val norm = consoleName.trim().lowercase()
        if (norm.isEmpty()) return null
        return when {
            "playstation portable" in norm || norm == "psp" -> "psp"
            "playstation 2" in norm || norm == "ps2" -> "ps2"
            "playstation" in norm || norm == "psx" || norm == "ps1" -> "psx"
            "game boy advance" in norm || norm == "gba" -> "gba"
            "game boy color" in norm || norm == "gbc" -> "gbc"
            "game boy" in norm || norm == "gb" -> "gb"
            "nintendo 3ds" in norm || norm == "3ds" -> "3ds"
            "nintendo ds" in norm || norm == "nds" || norm == "ds" -> "nds"
            "nintendo 64" in norm || norm == "n64" -> "n64"
            "super nintendo" in norm || "snes" in norm || "super famicom" in norm -> "snes"
            "famicom disk" in norm || norm == "fds" -> "fds"
            "nintendo entertainment system" in norm || norm == "nes" || norm == "famicom" -> "nes"
            "gamecube" in norm || norm == "gc" -> "gc"
            "wii" in norm -> "wii"
            "virtual boy" in norm -> "virtualboy"
            "pokemon mini" in norm || "pokémon mini" in norm -> "pokemini"
            "sega cd" in norm || "mega cd" in norm -> "segacd"
            "32x" in norm -> "sega32x"
            "game gear" in norm -> "gamegear"
            "master system" in norm || norm == "sms" -> "sms"
            "sg-1000" in norm || norm == "sg1000" -> "sg1000"
            "genesis" in norm || "mega drive" in norm -> "genesis"
            "saturn" in norm -> "saturn"
            "dreamcast" in norm -> "dreamcast"
            "turbografx-cd" in norm || "pc engine cd" in norm -> "pcenginecd"
            "turbografx" in norm || "pc engine" in norm -> "pcengine"
            "neo geo pocket color" in norm || norm == "ngpc" -> "ngpc"
            "neo geo pocket" in norm || norm == "ngp" -> "ngp"
            "neo geo cd" in norm -> "neogeocd"
            "neo geo" in norm -> "neogeo"
            "wonderswan color" in norm -> "wonderswancolor"
            "wonderswan" in norm -> "wonderswan"
            "atari 2600" in norm -> "atari2600"
            "atari 5200" in norm -> "atari5200"
            "atari 7800" in norm -> "atari7800"
            "atari lynx" in norm || norm == "lynx" -> "atarilynx"
            "atari jaguar" in norm || norm == "jaguar" -> "atarijaguar"
            "colecovision" in norm -> "colecovision"
            "intellivision" in norm -> "intellivision"
            "3do" in norm -> "3do"
            "msx" in norm -> "msx"
            "commodore 64" in norm || norm == "c64" -> "c64"
            "amiga" in norm -> "amiga"
            "dos" in norm -> "dos"
            "arcade" in norm || "fba" in norm || "fbneo" in norm || "mame" in norm -> "arcade"
            else -> null
        }
    }
}
