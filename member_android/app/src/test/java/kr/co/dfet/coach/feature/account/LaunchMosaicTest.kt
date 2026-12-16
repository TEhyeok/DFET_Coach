package kr.co.dfet.coach.feature.account

import java.io.File
import kr.co.dfet.coach.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 로딩 화면 사진 타일. iOS `LaunchMosaicTests`와 같다. */
class LaunchMosaicTest {
    // 402×874dp(iPhone 17 Pro와 같은 크기): 칸 134dp, 7줄(맨 아랫줄은 화면 밖으로 조금 잘린다).
    private val mosaic = LaunchMosaic(402f, 874f)

    @Test
    fun tilesCoverTheScreenInThreeColumnsFromTheTop() {
        assertEquals(134f, mosaic.side, 0.001f)
        assertEquals(7, mosaic.rows)
        val tiles = mosaic.tiles(0f)
        assertEquals(21, tiles.size)
        val first = tiles.first()
        assertEquals(listOf(0f, 0f, 134f), listOf(first.left, first.top, first.side))
        assertEquals(402f, tiles.maxOf { it.left + it.side }, 0.001f)
        assertTrue(tiles.maxOf { it.top + it.side } >= 874f)
    }

    @Test
    fun nothingShowsBeforeTheStartAndEverythingIsFullAtTheEnd() {
        assertTrue(mosaic.tiles(LaunchMosaic.START).all { it.scale == 0f })
        assertTrue(mosaic.tiles(mosaic.finishTime).all { it.scale == 1f })
        assertTrue(mosaic.finishTime <= LaunchMosaic.SETTLE_SECONDS)
        assertTrue("로딩 화면 최소 시간 안에 다 찬다", mosaic.finishTime * 1000 <= LaunchMosaic.MINIMUM_MILLIS)
    }

    @Test
    fun tilesGrowFromTheBottomRowUp() {
        // 맨 아랫줄이 반쯤 찼을 때 맨 윗줄은 아직 하나도 안 나왔다.
        val tiles = mosaic.tiles(0.55f)
        val bottom = tiles.takeLast(3).map { it.scale }
        val top = tiles.take(3).map { it.scale }
        assertTrue("$bottom", bottom.all { it > 0f })
        assertTrue("$top", top.all { it == 0f })
    }

    @Test
    fun eachTileOnAPhoneIsADifferentBundledMovePhoto() {
        val ids = Fixtures.exercises.map { it.id }.toSet()
        assertEquals(LaunchMosaic.TILE_IDS.size, LaunchMosaic.TILE_IDS.toSet().size)
        assertEquals(21, mosaic.tiles(0f).map { it.photo }.toSet().size)
        LaunchMosaic.TILE_IDS.forEach { id ->
            assertTrue(id, id in ids)
            assertTrue(id, File("../../contracts/snack/splash/${LaunchMosaic.fileName(id)}").isFile)
        }
        assertTrue(File("../../contracts/snack/splash/${LaunchMosaic.LOGO_FILE}").isFile)
    }
}
