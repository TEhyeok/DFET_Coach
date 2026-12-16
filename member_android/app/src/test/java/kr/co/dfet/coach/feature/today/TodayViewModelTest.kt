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
    fun loadShowsTheWeekTitleAndFocus() = runTest {
        // 2027-03-18(목) 12:30 KST. 평일마다 아침 스낵을 한 기록이 있다.
        val noon = { Instant.ofEpochSecond(1_805_340_600) }
        val settings = InMemoryAlarmSettingsStore(AlarmSettings(enabled = true))
        val store = PreviewSnackRepository(
            Fixtures.exercises, Fixtures.sessions, Fixtures.program, settings,
            seedDays = { DayKey.isoWeekday(it) <= 5 },
        )
        val vm = TodayViewModel(store, settings, Fixtures.program, noon)
        assertFalse(vm.state.value.loaded)
        vm.load()
        val state = vm.state.value
        assertTrue(state.loaded)
        assertEquals("3주차 목요일", state.programTitle)
        assertEquals("2027-03-15", state.week.first().key)
        assertEquals(listOf(true, true, true, true, false, false, false), state.week.map { it.done })
        assertEquals(listOf(SlotStatus.DONE, SlotStatus.NOW, SlotStatus.UPCOMING), state.states.map { it.status })
        assertEquals(SnackSlot.LUNCH, state.focusedSlot)
        // 오후 스낵 카드는 16:00 알림 시각까지 잠겨 있고, 홈은 그때 다시 읽는다.
        assertEquals(DayKey.instant("2027-03-18", ClockTime(16, 0)), state.nextUnlock)
        assertEquals(1f / 3f, state.todayProgress, 0.001f)
    }
}
