package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** iOS `SnackStatsTests`와 같은 경우를 검사한다. 2027-03-18은 목요일이다. */
class SnackStatsTest {
    private fun log(date: String, completed: Boolean = true) =
        SnackLog(date, SnackSlot.LUNCH, sessionId = "lower-body", completed = completed)

    @Test
    fun weekRunsMondayToSundayAndMarksDoneDaysAndToday() {
        val week = SnackStats.week("2027-03-18", setOf("2027-03-15", "2027-03-16", "2027-03-18"))
        assertEquals(listOf("월", "화", "수", "목", "금", "토", "일"), week.map { it.label })
        assertEquals("2027-03-15", week.first().key)
        assertEquals(listOf(true, true, false, true, false, false, false), week.map { it.done })
        assertEquals(3, week.indexOfFirst { it.isToday })
    }

    @Test
    fun stripWeeksRunFromTheFirstRecordWeekUpToTwelveWeeksBack() {
        // 기록이 시작된 주(2027-03-01이 든 주)부터 이번 주까지.
        val weeks = SnackStats.weeks("2027-03-18", "2027-03-03", setOf("2027-03-02", "2027-03-18"))
        assertEquals(listOf("2027-03-01", "2027-03-08", "2027-03-15"), weeks.map { it.monday })
        assertEquals(listOf(false, true, false, false, false, false, false), weeks.first().days.map { it.done })
        assertEquals(3, weeks.last().days.indexOfFirst { it.isToday })
        // 오래된 기록이 있어도 많아야 12주.
        val long = SnackStats.weeks("2027-03-18", "2026-12-01", emptySet())
        assertEquals(SnackStats.STRIP_WEEKS, long.size)
        assertEquals("2026-12-28", long.first().monday)
        assertEquals("2027-03-15", long.last().monday)
        // 기록 시작일이 오늘보다 뒤면 이번 주만.
        assertEquals(listOf("2027-03-15"), SnackStats.weeks("2027-03-18", "2027-04-01", emptySet()).map { it.monday })
    }

    @Test
    fun weekCountCountsCompletedLogsFromMonday() {
        val logs = listOf(log("2027-03-14"), log("2027-03-15"), log("2027-03-15"), log("2027-03-17", completed = false), log("2027-03-18"))
        assertEquals(3, SnackStats.weekCount("2027-03-18", logs))
        assertEquals(setOf("2027-03-14", "2027-03-15", "2027-03-18"), SnackStats.doneDays(logs))
    }

    @Test
    fun streakCountsBackFromTodayAndSkipsRestedWeekends() {
        val since = "2027-02-19"
        // 월~목 + 지난주 목·금(주말은 쉼) = 6일
        val done = setOf("2027-03-11", "2027-03-12", "2027-03-15", "2027-03-16", "2027-03-17", "2027-03-18")
        assertEquals(6, SnackStats.streak("2027-03-18", done, since))
        // 오늘 아직 안 했으면 어제부터 센다.
        assertEquals(5, SnackStats.streak("2027-03-18", done - "2027-03-18", since))
        // 평일 하루를 쉬면 끊긴다.
        assertEquals(2, SnackStats.streak("2027-03-18", done - "2027-03-16", since))
        // 주말에 한 날은 센다.
        assertEquals(7, SnackStats.streak("2027-03-18", done + "2027-03-14", since))
        // 불러온 범위보다 앞은 보지 않는다.
        assertEquals(4, SnackStats.streak("2027-03-18", done, "2027-03-15"))
        assertEquals(0, SnackStats.streak("2027-03-18", emptySet(), since))
    }
}
