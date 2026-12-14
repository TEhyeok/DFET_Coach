package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun greetingFollowsTheHeroThenTheDayEnd() {
        val lunchNow = TodayPlanner.states(plans, listOf(done(SnackSlot.MORNING)), ClockTime(12, 30))
        assertEquals(HomeGreeting("점심 스낵 시간이에요", "3분", "만 움직여요"), TodayPlanner.greeting(lunchNow))
        assertEquals("오늘의 스낵 · 2/3", TodayPlanner.heroCaption(lunchNow))

        val early = TodayPlanner.states(plans, emptyList(), ClockTime(8, 0))
        assertEquals("아침 스낵은 09:00에 해요", TodayPlanner.greeting(early).title)

        val allDone = TodayPlanner.states(plans, SnackSlot.entries.map(::done), ClockTime(20, 0))
        assertEquals(HomeGreeting("오늘 스낵을 마쳤어요", "3번", " 움직였어요"), TodayPlanner.greeting(allDone))
        assertNull(TodayPlanner.heroCaption(allDone))

        assertEquals("오늘 정해진 스낵이 없어요", TodayPlanner.greeting(emptyList()).title)
    }
}
