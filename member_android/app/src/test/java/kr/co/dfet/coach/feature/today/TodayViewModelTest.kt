package kr.co.dfet.coach.feature.today

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kr.co.dfet.coach.domain.AlarmSettings
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.Fixtures
import kr.co.dfet.coach.domain.InMemoryAlarmSettingsStore
import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** iOS `TodayPlannerTests.testTodayModelLoadsTheWeekTitleAndFocus`와 같은 경우를 검사한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun loadShowsTheDayTitleAndFocus() = runTest {
        // 2027-03-18(목) 12:30 KST. 평일마다 아침 스낵을 한 기록이 있다.
        val noon = { Instant.ofEpochSecond(1_805_340_600) }
        val settings = InMemoryAlarmSettingsStore(AlarmSettings(enabled = true))
        val store = PreviewSnackRepository(
            Fixtures.exercises, Fixtures.sessions, Fixtures.program, settings,
            seedDays = { DayKey.isoWeekday(it) <= 5 },
        )
        val vm = TodayViewModel(store, settings, noon)
        assertFalse(vm.state.value.loaded)
        vm.load()
        val state = vm.state.value
        assertTrue(state.loaded)
        // 큰 제목은 오늘 날짜와 요일이다(편성 몇 주차는 보여 주지 않는다, 이슈 #221).
        assertEquals("3월 18일 목요일", state.dayTitle)
        // 주간 달력: 기록이 시작된 2026-12-01이 든 주보다 뒤인 12주 전부터 이번 주까지, 처음에는 이번 주.
        assertEquals(12, state.weeks.size)
        assertEquals("2026-12-28", state.weeks.first().monday)
        assertEquals("2027-03-15", state.weeks.last().days.first().key)
        assertEquals(listOf(true, true, true, true, false, false, false), state.weeks.last().days.map { it.done })
        // 펼친 달력: 3월 평일 14일에 아침 스낵, 연속 기록은 최근 4주의 평일 20일, 12월까지 거슬러 간다.
        assertEquals(14, state.monthCount("2027-03"))
        assertEquals(20, state.streak)
        assertEquals("2026-12", state.firstMonth)
        assertTrue(state.monthCells("2027-03").first { it.key == "2027-03-18" }.isToday)
        assertEquals(listOf(SlotStatus.DONE, SlotStatus.NOW, SlotStatus.UPCOMING), state.states.map { it.status })
        assertEquals(SnackSlot.LUNCH, state.focusedSlot)
        // 오후 스낵 카드는 16:00 알림 시각까지 잠겨 있고, 홈은 그때 다시 읽는다.
        assertEquals(DayKey.instant("2027-03-18", ClockTime(16, 0)), state.nextUnlock)
        assertEquals(1f / 3f, state.todayProgress, 0.001f)
    }

    @Test
    fun onlySnacksStartedOnTimeShowTheirCards() = runTest {
        // 2027-03-18(목) 13:00 KST. 아침 스낵은 알림 시각 30분이 지나 시작해 끝냈고, 점심은 제시간에 끝냈다(이슈 #216).
        val one = { Instant.ofEpochSecond(1_805_342_400) }
        val settings = InMemoryAlarmSettingsStore(AlarmSettings(enabled = true))
        val store = PreviewSnackRepository(Fixtures.exercises, Fixtures.sessions, Fixtures.program, settings, seedDays = { false })
        store.save(SnackLog("2027-03-18", SnackSlot.MORNING, sessionId = "w03-morning", completed = true, onTime = false))
        store.save(SnackLog("2027-03-18", SnackSlot.LUNCH, sessionId = "w03-lunch", completed = true, onTime = true))
        val vm = TodayViewModel(store, settings, one)
        vm.load()
        val state = vm.state.value
        assertEquals(listOf(SlotStatus.DONE, SlotStatus.DONE, SlotStatus.UPCOMING), state.states.map { it.status })
        assertEquals(setOf(SnackSlot.LUNCH), state.openedSlots)
    }
}
