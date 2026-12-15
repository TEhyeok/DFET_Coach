package kr.co.dfet.coach.feature.records

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kr.co.dfet.coach.domain.AlarmSettings
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.domain.Fixtures
import kr.co.dfet.coach.domain.InMemoryAlarmSettingsStore
import kr.co.dfet.coach.domain.PreviewSnackRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** iOS `RecordsModelTests`와 같은 경우를 검사한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecordsViewModelTest {
    private val clock = { Instant.ofEpochSecond(1_805_338_800) } // 2027-03-18(목) 12:00 KST

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    /** 3월 1일(월)부터 오늘까지 평일 아침마다 한 것으로 채운다. 2월에는 기록이 없다. */
    private fun repository() = PreviewSnackRepository(
        Fixtures.exercises, Fixtures.sessions, Fixtures.program, InMemoryAlarmSettingsStore(AlarmSettings(enabled = true)),
        seedDays = { it >= "2027-03-01" && it <= "2027-03-18" && DayKey.isoWeekday(it) <= 5 },
    )

    @Test
    fun loadShowsThisWeekStreakAndTodaysEntries() = runTest {
        val vm = RecordsViewModel(repository(), clock)
        vm.load()
        val state = vm.state.value
        assertNull(state.loadError)
        assertEquals("2027-03", state.month)
        assertEquals(4, state.weekCount)
        assertEquals(listOf(true, true, true, true, false, false, false), state.week.map { it.done })
        // 3월 1일(월)부터 평일 14일. 주말은 건너뛰고, 2월 26일(금)에 끊긴다.
        assertEquals(14, state.streak)
        assertEquals(14, state.monthCount)
        assertEquals("2027-03-18", state.selectedKey)
        assertEquals(listOf("몸 깨우기"), state.entries.map { it.title })
        assertFalse(state.canShowNextMonth)
    }

    @Test
    fun futureDaysCannotBeSelectedAndMonthsMove() = runTest {
        val vm = RecordsViewModel(repository(), clock)
        vm.load()
        vm.select("2027-03-20")
        assertEquals("2027-03-18", vm.state.value.selectedKey)
        vm.select("2027-03-13")
        assertEquals(emptyList<Any>(), vm.state.value.entries)

        vm.showMonth(-1)
        assertEquals("2027-02", vm.state.value.month)
        // 그 달에 운동한 날이 없으면 1일.
        assertEquals("2027-02-01", vm.state.value.selectedKey)
        assertTrue(vm.state.value.canShowNextMonth)
        vm.showMonth(1)
        assertEquals("2027-03", vm.state.value.month)
        assertEquals("2027-03-18", vm.state.value.selectedKey)
        vm.showMonth(1)
        assertEquals("2027-03", vm.state.value.month)
    }

    @Test
    fun showOpensADayFromTheHomeWeekEvenInTheLastMonth() = runTest {
        // 2027-04-01(목) 12:00 KST: 이번 주 월요일은 3월 29일이다.
        val april = { Instant.ofEpochSecond(1_806_548_400) }
        val store = PreviewSnackRepository(
            Fixtures.exercises, Fixtures.sessions, Fixtures.program, InMemoryAlarmSettingsStore(AlarmSettings(enabled = true)),
            seedDays = { it >= "2027-03-29" && it <= "2027-04-01" },
        )
        val vm = RecordsViewModel(store, april)
        vm.load()
        assertEquals("2027-04", vm.state.value.month)
        vm.show("2027-03-29")
        assertEquals("2027-03", vm.state.value.month)
        assertEquals("2027-03-29", vm.state.value.selectedKey)
        assertEquals(1, vm.state.value.entries.size)
        // 앞으로 올 날은 열지 않는다.
        vm.show("2027-04-02")
        assertEquals("2027-03-29", vm.state.value.selectedKey)
        vm.show("2027-04-01")
        assertEquals("2027-04", vm.state.value.month)
        assertEquals("2027-04-01", vm.state.value.selectedKey)
    }

    @Test
    fun feelingIsSavedOnTheSameRecord() = runTest {
        val store = repository()
        val vm = RecordsViewModel(store, clock)
        vm.load()
        val entry = vm.state.value.entries.first()
        vm.setFeeling(entry, Feeling.HARD)
        assertEquals(Feeling.HARD, vm.state.value.entries.first().log.feeling)
        val saved = store.logs("2027-03-18")
        assertEquals(listOf(Feeling.HARD), saved.map { it.feeling })
        assertEquals(1, saved.size)
    }
}
