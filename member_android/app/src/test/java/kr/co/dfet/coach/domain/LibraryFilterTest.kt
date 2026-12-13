package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** iOS `LibraryAndPlayerTests.swift`의 목록·거르기 검사와 같다. */
class ExerciseCatalogTest {
    @Test
    fun fixtureDecodes() {
        val all = Fixtures.exercises
        assertEquals(6, all.size)
        assertEquals(6, all.map { it.id }.toSet().size)
        val squat = all.first { it.id == "chair-squat" }
        assertEquals(BodyPart.LOWER_BODY, squat.bodyPart)
        assertEquals("3분 · 하체 · 보통 · 의자 필요", squat.summary)
        assertNull(squat.videoUrl)
        assertFalse(all.any { it.steps.isEmpty() })
    }
}

class LibraryFilterTest {
    private val all = Fixtures.exercises
    private fun ids(filter: LibraryFilter, favorites: Set<String> = emptySet()) = filter.apply(all, favorites).map { it.id }

    @Test
    fun emptyFilterKeepsEverything() = assertEquals(all.size, ids(LibraryFilter()).size)

    @Test
    fun queryMatchesTitle() = assertEquals(listOf("chair-squat"), ids(LibraryFilter(query = " 스쿼트 ")))

    @Test
    fun bodyPart() =
        assertEquals(listOf("neck-shoulder-stretch", "shoulder-roll"), ids(LibraryFilter(bodyPart = BodyPart.NECK_SHOULDER)))

    @Test
    fun durationBuckets() {
        assertEquals(listOf("wall-push-up", "shoulder-roll"), ids(LibraryFilter(duration = DurationRange.UP_TO_2)))
        assertEquals(
            listOf("neck-shoulder-stretch", "chair-squat", "march-in-place", "seated-back-twist"),
            ids(LibraryFilter(duration = DurationRange.FROM_3_TO_4)),
        )
        assertEquals(emptyList<String>(), ids(LibraryFilter(duration = DurationRange.FROM_5)))
    }

    @Test
    fun tagAndDifficultyCombine() = assertEquals(
        listOf("neck-shoulder-stretch", "shoulder-roll", "seated-back-twist"),
        ids(LibraryFilter(difficulty = Difficulty.EASY, tag = ExerciseTag.AT_DESK)),
    )

    @Test
    fun favoritesOnly() =
        assertEquals(listOf("march-in-place"), ids(LibraryFilter(favoritesOnly = true), setOf("march-in-place")))
}
