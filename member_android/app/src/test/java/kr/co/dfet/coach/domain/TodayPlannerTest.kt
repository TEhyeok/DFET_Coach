package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** iOS `TodayPlannerTests.swift`와 같은 경우를 검사한다. */
class TodayPlannerTest {
    private val e = Fixtures.exercises
    private val plans = listOf(
        SlotPlan(SnackSlot.LUNCH, ClockTime(12, 30), e[1]),
        SlotPlan(SnackSlot.MORNING, ClockTime(9, 0), e[0]),
        SlotPlan(SnackSlot.AFTERNOON, ClockTime(16, 0), e[2]),
    )

    private fun done(slot: SnackSlot) = SnackLog("2027-03-18", slot, "x", completed = true)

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
    fun whenLatestPassedSlotIsDoneNoSlotIsNow() {
        val states = TodayPlanner.states(plans, listOf(done(SnackSlot.LUNCH)), ClockTime(13, 0))
        assertEquals(listOf(SlotStatus.MISSED, SlotStatus.DONE, SlotStatus.UPCOMING), states.map { it.status })
        assertEquals(SnackSlot.AFTERNOON, TodayPlanner.hero(states)?.plan?.slot)
    }

    @Test
    fun incompleteLogDoesNotCountAsDone() {
        val skipped = SnackLog("2027-03-18", SnackSlot.MORNING, "x", completed = false)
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
        val library = SnackLog("2027-03-18", null, "wall-push-up", completed = true, source = SnackLog.Source.LIBRARY)
        val states = TodayPlanner.states(plans, listOf(library), ClockTime(10, 0))
        assertEquals(SlotStatus.NOW, states.first().status)
    }
}
