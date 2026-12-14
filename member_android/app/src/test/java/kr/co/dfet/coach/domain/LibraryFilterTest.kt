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
        assertEquals(7, all.size)
        assertEquals(7, all.map { it.id }.toSet().size)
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
        assertEquals(listOf("wall-push-up", "shoulder-roll", "calf-raise"), ids(LibraryFilter(duration = DurationRange.UP_TO_2)))
        assertEquals(
            listOf("neck-shoulder-stretch", "chair-squat", "march-in-place", "seated-back-twist"),
            ids(LibraryFilter(duration = DurationRange.FROM_3_TO_4)),
        )
        assertEquals(emptyList<String>(), ids(LibraryFilter(duration = DurationRange.FROM_5)))
    }

    @Test
    fun tagAndBodyPartCombine() = assertEquals(
        listOf("neck-shoulder-stretch", "shoulder-roll"),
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

    @Test
    fun favoritesSortByTab() {
        val picked = all.filter { it.id in setOf("march-in-place", "calf-raise", "neck-shoulder-stretch") }
        assertEquals(listOf("neck-shoulder-stretch", "calf-raise", "march-in-place"), LibraryTab.BODY_PART.sorted(picked).map { it.id })
        assertEquals(listOf("calf-raise", "neck-shoulder-stretch", "march-in-place"), LibraryTab.DURATION.sorted(picked).map { it.id })
        // 상황: 자리에서(목·어깨 스트레칭) → 조용히(까치발 들기) → 준비물 없음(제자리 걷기)
        assertEquals(listOf("neck-shoulder-stretch", "calf-raise", "march-in-place"), LibraryTab.SITUATION.sorted(picked).map { it.id })
    }
}
