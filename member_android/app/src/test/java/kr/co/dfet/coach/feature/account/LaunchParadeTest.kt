package kr.co.dfet.coach.feature.account

import java.io.File
import kr.co.dfet.coach.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 로딩 화면 동작 줄. iOS `LaunchParadeTests`와 같다. */
class LaunchParadeTest {
    // 한 바퀴 = 그림 폭 합 320 + 간격 22 × 8 = 496dp(화면 390dp보다 길다).
    private val parade = LaunchParade(listOf(40f, 50f, 30f) + List(5) { 40f })

    @Test
    fun firstFigureIsCenteredAndLimeAtTheSpotlightTime() {
        val first = parade.placements(390f, LaunchParade.SPOTLIGHT_TIME).first { it.index == 0 }
        assertEquals(195f, first.x + 20, 0.001f)
        assertEquals(1f, first.highlight, 0.001f)
        assertEquals(1f, first.alpha, 0.001f)
    }

    @Test
    fun theFigureOnItsLeftComesToTheCenterNext() {
        // 두 그림 가운데 사이(20 + 22 + 25 = 67dp)를 지나는 시간 뒤.
        val spots = parade.placements(390f, LaunchParade.SPOTLIGHT_TIME + 67 / LaunchParade.SPEED)
        val second = spots.first { it.index == 1 }
        assertEquals(195f, second.x + 25, 0.001f)
        assertEquals(1f, second.highlight, 0.001f)
        val first = spots.first { it.index == 0 }
        assertTrue("67dp 지나가면 라임이 거의 빠진다", first.highlight < 0.2f)
        assertTrue(first.alpha < 0.5f)
    }

    @Test
    fun oneLapLaterTheParadeLooksTheSame() {
        val now = parade.placements(390f, 0.3f)
        val lapLater = parade.placements(390f, 0.3f + 496 / LaunchParade.SPEED)
        assertEquals(now.map { it.index }, lapLater.map { it.index })
        now.zip(lapLater).forEach { (a, b) ->
            assertEquals(a.x, b.x, 0.001f)
            assertEquals(a.alpha, b.alpha, 0.001f)
        }
    }

    @Test
    fun figuresFadeOutAtTheScreenEdges() {
        parade.placements(390f, 1.2f).forEach { spot ->
            val center = spot.x + parade.widths[spot.index] / 2
            if (center < 0 || center > 390) assertTrue(spot.alpha < 0.3f)
        }
    }

    @Test
    fun everyFigureIsABundledMoveWithItsSilhouette() {
        val ids = Fixtures.exercises.map { it.id }.toSet()
        assertEquals(LaunchParade.FIGURE_IDS.size, LaunchParade.FIGURE_IDS.toSet().size)
        LaunchParade.FIGURE_IDS.forEach { id ->
            assertTrue(id, id in ids)
            assertTrue(id, File("../../contracts/snack/splash/${LaunchParade.fileName(id)}").isFile)
        }
        assertTrue(File("../../contracts/snack/splash/${LaunchParade.LOGO_FILE}").isFile)
    }
}
