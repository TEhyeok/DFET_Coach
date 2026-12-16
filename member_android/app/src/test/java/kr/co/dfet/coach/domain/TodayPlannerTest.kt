package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** iOS `TodayPlannerTests.swift`와 같은 경우를 검사한다. */
class TodayPlannerTest {
    private val e = Fixtures.exercises
    private val plans = listOf(
        SlotPlan(SnackSlot.LUNCH, ClockTime(12, 30), Routine.single(e[1])),
        SlotPlan(SnackSlot.MORNING, ClockTime(9, 0), Routine.single(e[0])),
        SlotPlan(SnackSlot.AFTERNOON, ClockTime(16, 0), Routine.single(e[2])),
    )

    private fun done(slot: SnackSlot) = SnackLog("2027-03-18", slot, sessionId = "x", completed = true)

    @Test
    fun beforeFirstSlotEverythingIsUpcomingAndHeroIsFirst() {
        val states = TodayPlanner.states(plans, emptyList(), ClockTime(8, 0))
        assertEquals(listOf(SnackSlot.MORNING, SnackSlot.LUNCH, SnackSlot.AFTERNOON), states.map { it.plan.slot })
        assertEquals(List(3) { SlotStatus.UPCOMING }, states.map { it.status })
        assertEquals(SnackSlot.MORNING, TodayPlanner.hero(states)?.plan?.slot)
    }

    @Test
    fun latestPassedUndoneSlotIsNowAndEarlierUndoneIsMissed() {
        val states = TodayPlanner.states(plans, emptyList(), ClockTime(13, 0))
        assertEquals(listOf(SlotStatus.MISSED, SlotStatus.NOW, SlotStatus.UPCOMING), states.map { it.status })
        assertEquals(SnackSlot.LUNCH, TodayPlanner.hero(states)?.plan?.slot)
    }

    @Test
    fun wireframeCaseMorningDoneLunchNow() {
        val now = ClockTime(12, 30)
        val states = TodayPlanner.states(plans, listOf(done(SnackSlot.MORNING)), now)
        assertEquals(listOf(SlotStatus.DONE, SlotStatus.NOW, SlotStatus.UPCOMING), states.map { it.status })
        assertEquals(SnackSlot.AFTERNOON, TodayPlanner.nextAlarm(states, now)?.slot)
    }

    @Test
    fun nextAlarmSkipsASlotAlreadyDoneEarly() {
        val now = ClockTime(0, 30)
        val states = TodayPlanner.states(plans, listOf(done(SnackSlot.MORNING), done(SnackSlot.LUNCH)), now)
        assertEquals(SnackSlot.AFTERNOON, TodayPlanner.nextAlarm(states, now)?.slot)
    }

    @Test
    fun whenLatestPassedSlotIsDoneNoSlotIsNow() {
        val states = TodayPlanner.states(plans, listOf(done(SnackSlot.LUNCH)), ClockTime(13, 0))
        assertEquals(listOf(SlotStatus.MISSED, SlotStatus.DONE, SlotStatus.UPCOMING), states.map { it.status })
        assertEquals(SnackSlot.AFTERNOON, TodayPlanner.hero(states)?.plan?.slot)
    }

    @Test
    fun incompleteLogDoesNotCountAsDone() {
        val skipped = SnackLog("2027-03-18", SnackSlot.MORNING, sessionId = "x", completed = false)
        val states = TodayPlanner.states(plans, listOf(skipped), ClockTime(10, 0))
        assertEquals(SlotStatus.NOW, states.first().status)
    }

    @Test
    fun allDoneHasNoHero() {
        val states = TodayPlanner.states(plans, SnackSlot.entries.map(::done), ClockTime(20, 0))
        assertNull(TodayPlanner.hero(states))
    }

    @Test
    fun libraryLogWithoutSlotDoesNotCountForToday() {
        val library = SnackLog("2027-03-18", null, exerciseId = "wall-push-up", completed = true, source = SnackLog.Source.LIBRARY)
        val states = TodayPlanner.states(plans, listOf(library), ClockTime(10, 0))
        assertEquals(SlotStatus.NOW, states.first().status)
    }

    @Test
    fun focusIsTheHeroElseTheLastCard() {
        val lunchNow = TodayPlanner.states(plans, listOf(done(SnackSlot.MORNING)), ClockTime(12, 30))
        assertEquals(SnackSlot.LUNCH, TodayPlanner.focusSlot(lunchNow))
        val early = TodayPlanner.states(plans, emptyList(), ClockTime(8, 0))
        assertEquals(SnackSlot.MORNING, TodayPlanner.focusSlot(early))
        val allDone = TodayPlanner.states(plans, SnackSlot.entries.map(::done), ClockTime(20, 0))
        assertEquals(SnackSlot.AFTERNOON, TodayPlanner.focusSlot(allDone))
        assertNull(TodayPlanner.focusSlot(emptyList()))
    }

    @Test
    fun programTitleCountsWeeksFromTheStartAndWraps() {
        val program = SnackProgram("p", "", "2027-03-01", List(112) { emptyMap() })
        assertEquals("1주차 월요일", TodayPlanner.programTitle("2027-03-01", program))
        assertEquals("3주차 목요일", TodayPlanner.programTitle("2027-03-18", program))
        assertEquals("16주차 일요일", TodayPlanner.programTitle("2027-06-20", program))
        // 16주가 끝나면 1주차부터 다시. 시작 전 날짜도 같은 규칙으로 돈다.
        assertEquals("1주차 월요일", TodayPlanner.programTitle("2027-06-21", program))
        assertEquals("6주차 화요일", TodayPlanner.programTitle("2026-12-15", program))
        // 주차는 홈 큰 제목과 같은 계산이다(16주 편성).
        assertEquals(16, program.week("2027-06-20"))
        assertEquals(6, program.week("2026-12-15"))
        val empty = SnackProgram("e", "", "2027-03-01", emptyList())
        assertNull(TodayPlanner.programTitle("2027-03-01", empty))
        assertNull(empty.week("2027-03-01"))
    }

    @Test
    fun durationTextIsExact() {
        val move = Routine.Move(e[0], 30)
        // 동작 4개 × 30초 + 쉬는 시간 3번 × 10초 = 150초.
        assertEquals("2분 30초", Routine("r", "t", 10, List(4) { move }).durationText)
        assertEquals("2분", Routine("r", "t", 0, listOf(Routine.Move(e[0], 120))).durationText)
        assertEquals("45초", Routine("r", "t", 0, listOf(Routine.Move(e[0], 45))).durationText)
    }

    @Test
    fun cardsOpenOnlyWhenStartedWithinThirtyMinutesOfTheAlarm() {
        val lunch = ClockTime(12, 30)
        assertTrue(CardUnlock.isOnTime("2027-03-18", lunch, "2027-03-18", ClockTime(12, 30)))
        assertTrue(CardUnlock.isOnTime("2027-03-18", lunch, "2027-03-18", ClockTime(12, 59)))
        assertFalse(CardUnlock.isOnTime("2027-03-18", lunch, "2027-03-18", ClockTime(13, 0)))
        // 알림 시각 전(홈 카드가 잠겨 있어 보통은 못 연다)과 다음 날도 제시간이 아니다.
        assertFalse(CardUnlock.isOnTime("2027-03-18", lunch, "2027-03-18", ClockTime(12, 29)))
        assertFalse(CardUnlock.isOnTime("2027-03-18", lunch, "2027-03-19", ClockTime(12, 40)))
        assertEquals(ClockTime(13, 0), CardUnlock.deadline(lunch))
        assertEquals(ClockTime(0, 10), CardUnlock.deadline(ClockTime(23, 40)))
        assertEquals("12:30~13:00에 시작해 끝까지 하면 동작 카드가 공개돼요.", CardUnlock.hint(lunch))
        assertEquals("알림 시각 30분 안에 시작하지 않아 기록만 남았어요.", CardUnlock.LATE_TEXT)
    }

    @Test
    fun onlyFinishedLogsThatWereNotLateOpenCards() {
        // 이 규칙 전에 쌓인 기록(onTime 없음)은 연 것으로 본다.
        assertTrue(done(SnackSlot.LUNCH).opensCards)
        assertTrue(done(SnackSlot.LUNCH).copy(onTime = true).opensCards)
        assertFalse(done(SnackSlot.LUNCH).copy(onTime = false).opensCards)
        assertFalse(done(SnackSlot.LUNCH).copy(completed = false, onTime = true).opensCards)
        val library = SnackLog("2027-03-18", null, exerciseId = "wall-push-up", completed = true, source = SnackLog.Source.LIBRARY)
        assertTrue(library.opensCards)
    }
}
