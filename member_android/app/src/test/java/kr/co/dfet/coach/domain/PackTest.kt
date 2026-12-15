package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 운동팩과 전체 동작 목록 머리글. iOS `PackTests`와 같은 경우를 검사한다. */
class PackTest {
    private val catalog = Fixtures.exercises

    private fun exercise(id: String, title: String, code: String? = null) =
        Exercise(id, title, 60, BodyPart.FULL_BODY, Difficulty.EASY, code = code)

    @Test
    fun everyBundledMoveIsInExactlyOnePackByItsCode() {
        assertTrue(catalog.all { ExercisePack.of(it) != null })
        assertEquals(catalog.size, ExercisePack.entries.sumOf { it.exercises(catalog).size })
        ExercisePack.entries.forEach { pack ->
            assertTrue(pack.title, pack.exercises(catalog).all { it.code!!.first() in pack.families })
        }
        // 동작 목록 순서(코드 순서) 그대로.
        assertEquals(listOf("M01", "M02", "M03", "M04", "M05", "M06", "M07", "M08"), ExercisePack.WAKE_UP.exercises(catalog).mapNotNull { it.code })
        assertEquals(listOf("U01", "U02", "U03", "C01", "C02", "C03"), ExercisePack.UPPER_CORE.exercises(catalog).mapNotNull { it.code })
        assertEquals(listOf("A01", "A02", "A03", "A04", "A05", "B01", "B02"), ExercisePack.WALK_BREATH.exercises(catalog).mapNotNull { it.code })
    }

    @Test
    fun movesWithoutAKnownCodeHaveNoPack() {
        assertNull(ExercisePack.of(exercise("a", "이름")))
        assertNull(ExercisePack.of(exercise("b", "이름", code = "X01")))
        assertEquals(ExercisePack.STRETCH, ExercisePack.of(exercise("c", "이름", code = "S07")))
    }

    @Test
    fun initialFoldsDoubleConsonantsAndPutsOtherScriptsUnderHash() {
        assertEquals("ㅁ", LibraryIndex.initial("목 옆 늘리기"))
        assertEquals("ㄱ", LibraryIndex.initial("까치발 들기"))
        assertEquals("ㄷ", LibraryIndex.initial("떼어 놓기"))
        assertEquals("ㅅ", LibraryIndex.initial("쌓기"))
        assertEquals("ㅎ", LibraryIndex.initial("힘 빼기"))
        assertEquals("#", LibraryIndex.initial("W 들기"))
        assertEquals("#", LibraryIndex.initial(""))
    }

    @Test
    fun sectionsAreInKoreanOrderWithOtherScriptsLast() {
        val moves = listOf(
            exercise("p", "팔 크게 돌리기"), exercise("w", "W 들기"), exercise("k", "까치발 들기"),
            exercise("g", "계단 오르기"), exercise("m", "목 옆 늘리기"), exercise("l", "길게 내쉬기"),
        )
        val sections = LibraryIndex.sections(moves)
        assertEquals(listOf("ㄱ", "ㅁ", "ㅍ", "#"), sections.map { it.initial })
        assertEquals(listOf("g", "l", "k"), sections[0].exercises.map { it.id })
        assertEquals(moves.size, sections.flatMap { it.exercises }.size)
    }

    @Test
    fun bundledListHasEveryMoveOnceUnderDistinctHeaders() {
        val sections = LibraryIndex.sections(catalog)
        assertEquals(catalog.map { it.id }.toSet(), sections.flatMap { it.exercises }.map { it.id }.toSet())
        assertEquals(sections.size, sections.map { it.initial }.toSet().size)
    }

    @Test
    fun searchingHidesPacksAndAnyFilterChangesTheListTitle() {
        assertFalse(LibraryFilter().isSearching)
        assertFalse(LibraryFilter().isActive)
        assertFalse(LibraryFilter(query = "  ").isSearching)
        assertTrue(LibraryFilter(query = "스쿼트").isSearching)
        assertTrue(LibraryFilter(favoritesOnly = true).isSearching)
        assertFalse(LibraryFilter(bodyPart = BodyPart.LOWER_BODY).isSearching)
        assertTrue(LibraryFilter(bodyPart = BodyPart.LOWER_BODY).isActive)
    }
}
