package com.kvn92.arcds

import androidx.compose.ui.unit.dp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.core.input.InputSource
import com.kvn92.arcds.data.model.LaunchBoxRegionPriority
import com.kvn92.arcds.data.model.LaunchBoxScraperConfig
import com.kvn92.arcds.data.remote.impl.LaunchBoxCatalogIndexer
import com.kvn92.arcds.data.remote.impl.LaunchBoxFullWrapMath
import com.kvn92.arcds.data.remote.impl.mergeOnto
import com.kvn92.arcds.ui.components.ConsoleDetailsViewportBudget
import com.kvn92.arcds.ui.components.PhysicalBox3DMath
import com.kvn92.arcds.ui.components.SIDE_BLADE_CURVE_BOW_DP
import com.kvn92.arcds.ui.components.SIDE_BLADE_OPEN_WIDTH_FRACTION
import com.kvn92.arcds.ui.components.SideBladeCurveMath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class Alpha76FeaturesTest {

    @Test
    fun sideBladesUse34PercentWidthAnd30DpCurve() {
        assertEquals(0.34f, SIDE_BLADE_OPEN_WIDTH_FRACTION, 0.0001f)
        assertEquals(30.dp, SIDE_BLADE_CURVE_BOW_DP)
    }

    @Test
    fun leftBladeCurvesInwardWhileRightBladeStaysUnchanged() {
        val width = 450f
        val bow = 30f
        // Left blade bows inward toward x = width - bow (opposite outward curve)
        assertEquals(420f, SideBladeCurveMath.leftCurveMidpointX(width, bow), 0.001f)
        // Clamps oversized bow to 28% of blade width
        assertEquals(width * 0.72f, SideBladeCurveMath.leftCurveMidpointX(width, 300f), 0.001f)
        // Right blade stays anchored outward at x = 0f
        assertEquals(0f, SideBladeCurveMath.rightCurveMidpointX(width, bow), 0.001f)
    }

    @Test
    fun physicalBox3DProjectsSharedVerticesCullsBackfacesAndSnapsCardinalDetents() {
        val w = 200f
        val h = 280f
        val d = 42f
        val cam = 900f
        val cx = 250f
        val cy = 250f

        // Front-on: ONLY FRONT face is outward-facing
        val frontOnly = PhysicalBox3DMath.project(w, h, d, yawDeg = 0f, pitchDeg = 0f, cam, cx, cy)
        assertEquals(listOf(PhysicalBox3DMath.BoxFace.FRONT), frontOnly.map { it.face })

        // Back-on (180 deg yaw): ONLY BACK face is outward-facing
        val backOnly = PhysicalBox3DMath.project(w, h, d, yawDeg = 180f, pitchDeg = 0f, cam, cx, cy)
        assertEquals(listOf(PhysicalBox3DMath.BoxFace.BACK), backOnly.map { it.face })

        // Yawed +35 deg: reveals FRONT and LEFT_SPINE with 0.0px shared corner seam gap
        val yawed = PhysicalBox3DMath.project(w, h, d, yawDeg = 35f, pitchDeg = 0f, cam, cx, cy)
        val facesByType = yawed.associateBy { it.face }
        assertTrue(facesByType.containsKey(PhysicalBox3DMath.BoxFace.FRONT))
        assertTrue(facesByType.containsKey(PhysicalBox3DMath.BoxFace.LEFT_SPINE))
        assertFalse(facesByType.containsKey(PhysicalBox3DMath.BoxFace.BACK))
        val frontQuad = facesByType.getValue(PhysicalBox3DMath.BoxFace.FRONT).dst8
        val spineQuad = facesByType.getValue(PhysicalBox3DMath.BoxFace.LEFT_SPINE).dst8
        // FRONT v0 (top-left) == LEFT_SPINE v1 (top-right); FRONT v3 (bottom-left) == LEFT_SPINE v2 (bottom-right)
        assertEquals(frontQuad[0], spineQuad[2], 0.0f)
        assertEquals(frontQuad[1], spineQuad[3], 0.0f)
        assertEquals(frontQuad[6], spineQuad[4], 0.0f)
        assertEquals(frontQuad[7], spineQuad[5], 0.0f)

        // Analog Right-Stick spin integration
        val rotated = PhysicalBox3DMath.stepInspectionAngles(
            yawDeg = 0f,
            pitchDeg = 0f,
            stickX = 1f,
            stickY = -0.5f,
            dtSec = 0.04f
        )
        assertTrue("yaw should advance positively", rotated.yawDeg > 0f)
        assertTrue("pitch should tilt negatively on stick up", rotated.pitchDeg < 0f)
        assertNull(rotated.snappedDetentDeg)

        // Magnetic cardinal detent eases released angle within ±28° cleanly onto 180° Back Cover
        var yaw = 166f
        var pitch = 12f
        repeat(60) {
            val step = PhysicalBox3DMath.stepInspectionAngles(yaw, pitch, 0f, 0f, 0.03f)
            yaw = step.yawDeg
            pitch = step.pitchDeg
        }
        assertEquals(180f, kotlin.math.abs(yaw), 0.25f)
        assertEquals(0f, pitch, 0.25f)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun controllerInputRouterCapturesContinuousRightStickFor3dBoxAndSuppressesDiscreteScroll() = runTest {
        val router = ControllerInputRouter()
        val emitted = mutableListOf<ControllerCommand>()
        val collectJob = launch {
            router.events.collect { emitted += it.command }
        }

        router.captureRightStickFor3dBox = { true }
        router.updateRightStick(x = 0.72f, y = -0.35f, scope = this, source = InputSource.HARDWARE_AXIS)
        assertEquals(0.72f, router.rightStickVector.value.x, 0.001f)
        assertEquals(-0.35f, router.rightStickVector.value.y, 0.001f)
        assertTrue(router.rightStickVector.value.isActive)
        assertTrue("discrete RIGHT_STICK_* events must be suppressed while inspecting 3D box", emitted.isEmpty())

        router.cancelAxisRepeat()
        assertEquals(0f, router.rightStickVector.value.x, 0.0001f)
        assertEquals(0f, router.rightStickVector.value.y, 0.0001f)
        assertFalse(router.rightStickVector.value.isActive)
        collectJob.cancel()
    }

    @Test
    fun launchBoxStreamingZipIndexerRegionPriorityMediaTogglesAndWrapSlicerWork() {
        assertTrue(
            "All core consoles should be mapped in CONSOLE_TO_LAUNCHBOX_PLATFORM",
            LaunchBoxCatalogIndexer.CONSOLE_TO_LAUNCHBOX_PLATFORM.size >= 50
        )

        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <LaunchBox>
              <Game>
                <DatabaseID>101</DatabaseID>
                <Name>Chrono Trigger</Name>
                <Platform>Super Nintendo Entertainment System</Platform>
                <Overview>Time-traveling JRPG classic.</Overview>
                <ReleaseYear>1995</ReleaseYear>
                <Developer>Square</Developer>
                <Publisher>Square</Publisher>
                <Genres>Role-Playing</Genres>
                <MaxPlayers>1</MaxPlayers>
                <CommunityRating>4.8</CommunityRating>
              </Game>
              <GameAlternateName>
                <DatabaseID>101</DatabaseID>
                <AlternateName>CT SNES</AlternateName>
              </GameAlternateName>
              <GameImage>
                <DatabaseID>101</DatabaseID>
                <FileName>Games/SNES/BoxFront-JP.jpg</FileName>
                <Type>Box - Front</Type>
                <Region>Japan</Region>
              </GameImage>
              <GameImage>
                <DatabaseID>101</DatabaseID>
                <FileName>Games/SNES/BoxFront-NA.jpg</FileName>
                <Type>Box - Front</Type>
                <Region>North America</Region>
              </GameImage>
              <GameImage>
                <DatabaseID>101</DatabaseID>
                <FileName>Games/SNES/BoxBack-NA.jpg</FileName>
                <Type>Box - Back</Type>
                <Region>North America</Region>
              </GameImage>
              <GameImage>
                <DatabaseID>101</DatabaseID>
                <FileName>Games/SNES/BoxSpine-NA.jpg</FileName>
                <Type>Box - Spine</Type>
                <Region>North America</Region>
              </GameImage>
              <GameImage>
                <DatabaseID>101</DatabaseID>
                <FileName>Games/SNES/Box3D-NA.png</FileName>
                <Type>Box - 3D</Type>
                <Region>North America</Region>
              </GameImage>
              <GameImage>
                <DatabaseID>101</DatabaseID>
                <FileName>Games/SNES/Logo.png</FileName>
                <Type>Clear Logo</Type>
                <Region>North America</Region>
              </GameImage>
            </LaunchBox>
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("Metadata.xml"))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val tempDir = Files.createTempDirectory("lb_test_").toFile()
        try {
            val summary = LaunchBoxCatalogIndexer.indexFromZipStream(
                zipInputStream = ZipInputStream(ByteArrayInputStream(zipBytes)),
                targetConsoleIds = setOf("snes"),
                indexDir = tempDir
            )
            assertEquals(1, summary.gamesIndexed)
            assertEquals(1, summary.consolesIndexed)

            val indexer = LaunchBoxCatalogIndexer(indexDir = tempDir)
            val matched = indexer.matchGame("snes", "Chrono Trigger", "Chrono Trigger (USA).sfc")
            assertNotNull(matched)
            assertEquals(101, matched!!.databaseId)

            val naResolved = LaunchBoxCatalogIndexer.selectBestMediaForConfig(
                entry = matched,
                romNameHint = "Chrono Trigger (USA).sfc",
                config = LaunchBoxScraperConfig(regionPriority = LaunchBoxRegionPriority.NORTH_AMERICA)
            )
            assertTrue(naResolved.boxFrontUrl!!.endsWith("BoxFront-NA.jpg"))
            assertTrue(naResolved.boxBackUrl!!.endsWith("BoxBack-NA.jpg"))
            assertTrue(naResolved.boxSpineUrl!!.endsWith("BoxSpine-NA.jpg"))
            assertTrue(naResolved.box3dUrl!!.endsWith("Box3D-NA.png"))
            assertTrue(naResolved.clearLogoUrl!!.endsWith("Logo.png"))

            val jpNoBack = LaunchBoxCatalogIndexer.selectBestMediaForConfig(
                entry = matched,
                romNameHint = "Chrono Trigger (Japan).sfc",
                config = LaunchBoxScraperConfig(
                    regionPriority = LaunchBoxRegionPriority.JAPAN,
                    boxBack = false,
                    richTextMetadata = false
                )
            )
            assertTrue(jpNoBack.boxFrontUrl!!.endsWith("BoxFront-JP.jpg"))
            assertNull(jpNoBack.boxBackUrl)
            assertNull(jpNoBack.synopsis)
        } finally {
            tempDir.deleteRecursively()
        }

        val wrap = LaunchBoxFullWrapMath.computeWrapRegions(
            imageWidth = 2200,
            imageHeight = 1400,
            boxAspectRatio = 0.72f,
            depthToHeightRatio = 0.10f
        )
        assertNotNull(wrap)
        assertEquals(0, wrap!!.backRect.x)
        assertEquals(wrap.backRect.width, wrap.spineRect.x)
        assertEquals(wrap.spineRect.x + wrap.spineRect.width, wrap.frontRect.x)
        assertEquals(2200, wrap.frontRect.x + wrap.frontRect.width)
        assertNull(LaunchBoxFullWrapMath.computeWrapRegions(800, 1000, 0.72f, 0.10f))
    }

    @Test
    fun consoleDetailsViewportBudgetAlwaysFitsWithoutScrollOrCutoff() {
        val viewports = listOf(
            854f to 480f,
            600f to 480f,
            880f to 396f,
            680f to 510f,
            420f to 480f,
            420f to 320f
        )
        for ((w, h) in viewports) {
            for (isFull in listOf(false, true)) {
                val budget = ConsoleDetailsViewportBudget.solve(
                    availWidthDp = w,
                    availHeightDp = h,
                    isFullScreenShowcase = isFull,
                    hasStatsLine = isFull,
                    bestGamesCount = 4
                )
                assertTrue(
                    "totalUsedHeightDp (${budget.totalUsedHeightDp}) must be <= availHeightDp ($h) for ${w}x$h full=$isFull",
                    budget.totalUsedHeightDp <= h + 0.01f
                )
                assertEquals(w >= 560f, budget.bestGamesUseSingleRow)
                assertTrue(budget.bestGameCardHeightDp >= 26f)
                assertTrue(budget.logoSlotHeightDp >= 24f)
            }
        }
    }

    @Test
    fun launchBoxVideoPreviewConfigParsingIndexingAndMergeWork() {
        // 1. Config defaults, JSON round-trip, and legacy JSON backward compatibility
        val defaultCfg = LaunchBoxScraperConfig()
        assertTrue(defaultCfg.videoPreview)
        assertEquals(12, defaultCfg.enabledMediaCount)

        val disabledCfg = defaultCfg.copy(videoPreview = false)
        assertEquals(11, disabledCfg.enabledMediaCount)
        assertFalse(LaunchBoxScraperConfig.fromJson(disabledCfg.toJson()).videoPreview)

        val legacyJson = """{"providerOrder":"LAUNCHBOX_PRIMARY","boxFront":true}"""
        val parsedLegacy = LaunchBoxScraperConfig.fromJson(legacyJson)
        assertTrue(parsedLegacy.videoPreview)
        assertEquals(12, parsedLegacy.enabledMediaCount)

        // 2. LaunchBoxVideoUrlParser YouTube + direct stream normalization
        val ytWatch = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=12s"
        assertEquals("dQw4w9WgXcQ", com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.extractYouTubeVideoId(ytWatch))
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl(ytWatch))
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.youTubeThumbnailUrl("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl("https://youtube.com/embed/dQw4w9WgXcQ"))
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("https://cdn.example.com/snaps/mario.mp4?token=1", com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl("https://cdn.example.com/snaps/mario.mp4?token=1"))
        assertEquals("https://videos.launchbox-app.com/SNES/Chrono.mp4", com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl("SNES/Chrono.mp4"))
        assertNull(com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl("https://en.wikipedia.org/wiki/Chrono_Trigger"))

        // 3. SAX indexing of <VideoURL>, <ThemeVideoURL> fallback, JSONL round-trip, and schema v2 check
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <LaunchBox>
              <Game>
                <DatabaseID>201</DatabaseID>
                <Name>Super Metroid</Name>
                <Platform>Super Nintendo Entertainment System</Platform>
                <VideoURL>https://youtu.be/AbCdEfGhIjK</VideoURL>
              </Game>
              <Game>
                <DatabaseID>202</DatabaseID>
                <Name>EarthBound</Name>
                <Platform>Super Nintendo Entertainment System</Platform>
                <ThemeVideoURL>https://cdn.example.com/eb_theme.webm</ThemeVideoURL>
              </Game>
            </LaunchBox>
        """.trimIndent()
        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("Metadata.xml"))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val tempDir = Files.createTempDirectory("lb_video_test_").toFile()
        try {
            val summary = LaunchBoxCatalogIndexer.indexFromZipStream(
                zipInputStream = ZipInputStream(ByteArrayInputStream(zipBytes)),
                targetConsoleIds = setOf("snes"),
                indexDir = tempDir
            )
            assertEquals(LaunchBoxCatalogIndexer.INDEX_SCHEMA_VERSION, summary.schemaVersion)
            val indexer = LaunchBoxCatalogIndexer(indexDir = tempDir)
            assertTrue(indexer.isSchemaCurrent())

            val metroid = indexer.matchGame("snes", "Super Metroid")!!
            assertEquals("https://www.youtube.com/watch?v=AbCdEfGhIjK", metroid.videoUrl)
            val metroidMediaOn = LaunchBoxCatalogIndexer.selectBestMediaForConfig(metroid, null, defaultCfg)
            val metroidMediaOff = LaunchBoxCatalogIndexer.selectBestMediaForConfig(metroid, null, disabledCfg)
            assertEquals("https://www.youtube.com/watch?v=AbCdEfGhIjK", metroidMediaOn.videoPreviewUrl)
            assertNull(metroidMediaOff.videoPreviewUrl)

            val earthbound = indexer.matchGame("snes", "EarthBound")!!
            assertEquals("https://cdn.example.com/eb_theme.webm", earthbound.videoUrl)
        } finally {
            tempDir.deleteRecursively()
        }

        // 4. mergeOnto preserves videoUriOverride and respects forceRefresh for videoPreviewUrl
        val baseGame = com.kvn92.arcds.data.model.GameItem(
            id = "g1",
            consoleId = "snes",
            title = "Super Metroid",
            videoUriOverride = "file:///custom/clip.mp4",
            videoPreviewUrl = null
        )
        val result1 = com.kvn92.arcds.data.remote.impl.ExtendedArtworkResult(
            boxArtUrl = null,
            heroArtUrl = null,
            clearLogoUrl = null,
            screenshotUrl = null,
            videoPreviewUrl = "https://www.youtube.com/watch?v=AbCdEfGhIjK"
        )
        val merged1 = result1.mergeOnto(baseGame, forceRefresh = false)
        assertEquals("file:///custom/clip.mp4", merged1.videoUriOverride)
        assertEquals("https://www.youtube.com/watch?v=AbCdEfGhIjK", merged1.videoPreviewUrl)

        val result2 = result1.copy(videoPreviewUrl = "https://cdn.example.com/new.mp4")
        val keptExisting = result2.mergeOnto(merged1, forceRefresh = false)
        assertEquals("https://www.youtube.com/watch?v=AbCdEfGhIjK", keptExisting.videoPreviewUrl)
        val replaced = result2.mergeOnto(merged1, forceRefresh = true)
        assertEquals("https://cdn.example.com/new.mp4", replaced.videoPreviewUrl)
        assertEquals("file:///custom/clip.mp4", replaced.videoUriOverride)
    }
}
