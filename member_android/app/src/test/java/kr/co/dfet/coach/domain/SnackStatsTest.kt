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
