package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 기록 탭 계산. iOS `RecordsCalendarTests`와 같은 예시를 쓴다. */
class RecordsCalendarTest {
    @Test
    fun monthsMoveAcrossYears() {
        assertEquals("2027-03", RecordsCalendar.month("2027-03-18"))
        assertEquals("2026-12", RecordsCalendar.plusMonths("2027-01", -1))
        assertEquals("2027-01", RecordsCalendar.plusMonths("2026-12", 1))
        assertEquals("2028-02-29", RecordsCalendar.lastDay("2028-02"))
        assertEquals("2027-02-28", RecordsCalendar.lastDay("2027-02"))
        assertEquals("2027년 3월", RecordsCalendar.title("2027-03"))
        assertEquals("3월 18일 목요일", RecordsCalendar.dayTitle("2027-03-18"))
    }

    /** 2027년 3월 1일은 월요일이라 앞 빈칸이 없고, 31일(수) 뒤로 4칸을 채운다. */
    @Test
    fun cellsStartOnMondayAndFillWholeWeeks() {
        val cells = RecordsCalendar.cells("2027-03", "2027-03-18", setOf("2027-03-17", "2027-03-18"))
        assertEquals(35, cells.size)
        assertEquals("2027-03-01", cells.first().key)
        assertEquals("2027-03-31", cells[30].key)
        assertNull(cells[31].key)
        assertEquals(listOf("2027-03-17", "2027-03-18"), cells.filter { it.done }.map { it.key })
        assertEquals(listOf("2027-03-18"), cells.filter { it.isToday }.map { it.key })
        assertEquals(13, cells.count { it.isFuture })

        // 2027년 4월 1일은 목요일: 앞에 빈칸 3개.
        val april = RecordsCalendar.cells("2027-04", "2027-03-18", emptySet())
        assertEquals(listOf(null, null, null), april.take(3).map { it.key })
        assertEquals("2027-04-01", april[3].key)
        assertEquals(0, april.size % 7)
    }

    @Test
    fun monthCountAndDefaultDay() {
        val logs = listOf(
            SnackLog("2027-02-26", SnackSlot.MORNING, sessionId = "w01-morning", completed = true),
            SnackLog("2027-03-02", SnackSlot.MORNING, sessionId = "w01-morning", completed = true),
            SnackLog("2027-03-02", SnackSlot.LUNCH, sessionId = "w01-lunch", completed = false),
        )
        assertEquals(1, RecordsCalendar.monthCount(logs, "2027-03"))
        assertEquals("2027-03-18", RecordsCalendar.defaultDay("2027-03", "2027-03-18", emptySet()))
        assertEquals("2027-02-26", RecordsCalendar.defaultDay("2027-02", "2027-03-18", setOf("2027-02-10", "2027-02-26")))
        assertEquals("2027-01-01", RecordsCalendar.defaultDay("2027-01", "2027-03-18", emptySet()))
    }

    @Test
    fun entriesListSlotsInOrderThenLibraryWithNamesAndMinutes() {
        val logs = listOf(
            SnackLog("2027-03-18", null, exerciseId = "squat", completed = true, source = SnackLog.Source.LIBRARY, entryId = "e1"),
            SnackLog("2027-03-18", SnackSlot.LUNCH, sessionId = "w03-lunch", completed = true, feeling = Feeling.OKAY),
            SnackLog("2027-03-18", SnackSlot.MORNING, sessionId = "w03-morning", completed = true),
            SnackLog("2027-03-18", null, exerciseId = "unknown-move", completed = false, source = SnackLog.Source.LIBRARY, entryId = "e2"),
        )
        val entries = RecordsCalendar.entries(logs, Fixtures.exercises, Fixtures.sessions)
        assertEquals(listOf("2027-03-18_morning", "2027-03-18_lunch", "e1", "e2"), entries.map { it.id })
        assertEquals("다리부터 몸통까지", entries[1].title)
        assertEquals("점심 스낵 · 4분", entries[1].detail)
        assertEquals("calf-raise", entries[1].exerciseId)
        assertEquals("맨몸 스쿼트", entries[2].title)
        assertEquals("라이브러리 · 1분", entries[2].detail)
        assertEquals("운동", entries[3].title)
        assertEquals("라이브러리 · 건너뜀", entries[3].detail)
        assertTrue(entries[0].canSetFeeling)
        assertFalse(entries[3].canSetFeeling)
    }
}
