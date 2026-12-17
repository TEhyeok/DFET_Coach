package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** iOS `LibraryAndPlayerTests.swift`의 목록·거르기 검사와 같다. */
class ExerciseCatalogTest {
    @Test
    fun fixtureDecodes() {
        val all = Fixtures.exercises
        assertEquals(44, all.size)
        assertEquals(44, all.map { it.id }.toSet().size)
        assertEquals(44, all.mapNotNull { it.code }.toSet().size)
        val squat = all.first { it.id == "chair-squat" }
        assertEquals("L01", squat.code)
        assertEquals(BodyPart.LOWER_BODY, squat.bodyPart)
        assertEquals("1분 · 하체 · 보통 · 의자 필요", squat.summary)
        assertNull(squat.videoUrl)
        assertFalse(all.any { it.steps.isEmpty() })
        assertTrue("단계는 셋", all.all { it.levels.size == 3 })
    }

    @Test
    fun levelTextFollowsTheLevelNumber() {
        val squat = Fixtures.exercises.first { it.id == "chair-squat" }
        assertEquals("팔짱 끼고 살짝 닿기", squat.levelText(1))
        assertEquals("닿기 직전에 멈췄다 일어나기", squat.levelText(3))
        assertNull(squat.levelText(4))
        assertNull(squat.levelText(null))
    }

    @Test
    fun everySessionMoveIsInTheCatalogAndEveryMoveIsUsed() {
        val ids = Fixtures.exercises.map { it.id }.toSet()
        val used = Fixtures.sessions.flatMap { it.moves }.map { it.exerciseId }.toSet()
        assertEquals(ids, used)
        assertTrue(Fixtures.sessions.flatMap { it.moves }.all { it.level in 1..3 })
    }
}

class LibraryFilterTest {
    private val all = Fixtures.exercises
    private fun ids(filter: LibraryFilter, favorites: Set<String> = emptySet()) = filter.apply(all, favorites).map { it.id }

    @Test
    fun emptyFilterKeepsEverything() = assertEquals(all.size, ids(LibraryFilter()).size)

    @Test
    fun queryMatchesTitle() = assertEquals(listOf("chair-squat", "squat"), ids(LibraryFilter(query = " 스쿼트 ")))

    @Test
    fun bodyPart() =
        assertEquals(
            listOf("neck-shoulder-stretch", "shoulder-roll", "arm-circle", "wall-angel", "neck-back-stretch", "cross-body-shoulder-stretch"),
            ids(LibraryFilter(bodyPart = BodyPart.NECK_SHOULDER)),
        )

    @Test
    fun durationBuckets() {
        assertEquals(37, ids(LibraryFilter(duration = DurationRange.UP_TO_1)).size)
        assertEquals(
            listOf("box-breathing", "long-exhale"),
            ids(LibraryFilter(duration = DurationRange.TWO)),
        )
        assertEquals(
            listOf("march-in-place", "fast-march", "stair-climb", "step-jack", "skater-step"),
            ids(LibraryFilter(duration = DurationRange.FROM_3)),
        )
    }

    @Test
    fun tagAndBodyPartCombine() = assertEquals(
        listOf("neck-shoulder-stretch", "shoulder-roll", "neck-back-stretch", "cross-body-shoulder-stretch"),
        ids(LibraryFilter(bodyPart = BodyPart.NECK_SHOULDER, tag = ExerciseTag.AT_DESK)),
    )

    @Test
    fun favoritesOnly() =
        assertEquals(listOf("march-in-place"), ids(LibraryFilter(favoritesOnly = true), setOf("march-in-place")))

    @Test
    fun switchingTabsClearsChipsButKeepsQueryAndFavorites() {
        val filter = LibraryFilter(query = "스쿼트", bodyPart = BodyPart.LOWER_BODY, tag = ExerciseTag.QUIET, favoritesOnly = true)
        assertEquals(LibraryFilter(query = "스쿼트", favoritesOnly = true), filter.withoutChips())
    }
}
