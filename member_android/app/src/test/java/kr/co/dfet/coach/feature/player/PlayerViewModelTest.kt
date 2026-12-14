package kr.co.dfet.coach.feature.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kr.co.dfet.coach.app.PlayerRequest
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.domain.Fixtures
import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** iOS `PlayerModelTests`와 같은 경우를 검사한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    private val date = "2027-03-18"
    private val clock = { Instant.ofEpochSecond(1_805_342_400) } // 2027-03-18 13:00 KST

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun repo(vararg done: SnackSlot) = PreviewSnackRepository(Fixtures.exercises, Fixtures.program, seedCompleted = done.toSet())

    private fun slot(s: SnackSlot, source: SnackLog.Source) = PlayerRequest(date, PlayerRequest.Target.Slot(s), source)

    @Test
    fun completeSlotSavesLogAndShowsSummary() = runTest {
        val repo = repo(SnackSlot.MORNING)
        val vm = PlayerViewModel(slot(SnackSlot.LUNCH, SnackLog.Source.NOTIFICATION), repo, clock)
        vm.load()
        assertEquals(PlayerPhase.READY, vm.state.value.phase)
        assertEquals("chair-squat", vm.state.value.exercise?.id)
        assertEquals("점심 스낵 운동 · 3분", vm.state.value.headerTitle)

        vm.complete()
        assertEquals(PlayerPhase.DONE, vm.state.value.phase)
        assertEquals(2, vm.state.value.completedToday)
        assertEquals(SnackSlot.AFTERNOON, vm.state.value.nextAlarm?.slot)

        vm.choose(Feeling.HARD)
        val lunch = repo.logs(date).first { it.slot == SnackSlot.LUNCH }
        assertTrue(lunch.completed)
        assertEquals(Feeling.HARD, lunch.feeling)
        assertEquals(SnackLog.Source.NOTIFICATION, lunch.source)

        vm.choose(Feeling.HARD) // 다시 누르면 지운다
        assertNull(repo.logs(date).first { it.slot == SnackSlot.LUNCH }.feeling)
    }

    @Test
    fun skipSavesIncompleteLog() = runTest {
        val repo = repo()
        val vm = PlayerViewModel(slot(SnackSlot.MORNING, SnackLog.Source.TODAY), repo, clock)
        vm.load()
        assertTrue(vm.skip())
        assertEquals(false, repo.logs(date).first { it.slot == SnackSlot.MORNING }.completed)
    }

    @Test
    fun libraryExerciseHasNoSlot() = runTest {
        val repo = repo()
        val vm = PlayerViewModel(
            PlayerRequest(date, PlayerRequest.Target.Exercise("wall-push-up"), SnackLog.Source.LIBRARY), repo, clock,
        )
        vm.load()
        assertEquals("운동 · 2분", vm.state.value.headerTitle)
        vm.complete()
        val logs = repo.logs(date)
        assertEquals(1, logs.size)
        assertNull(logs.first().slot)
        assertEquals(SnackLog.Source.LIBRARY, logs.first().source)
        assertNotNull(logs.first().documentId)

        // 느낌은 같은 기록을 고친다(새 기록을 쌓지 않는다).
        vm.choose(Feeling.EASY)
        val updated = repo.logs(date)
        assertEquals(1, updated.size)
        assertEquals(Feeling.EASY, updated.first().feeling)
        assertEquals(logs.first().documentId, updated.first().documentId)
    }

    @Test
    fun unknownExerciseIsNotFound() = runTest {
        val vm = PlayerViewModel(
            PlayerRequest(date, PlayerRequest.Target.Exercise("nope"), SnackLog.Source.LIBRARY), repo(), clock,
        )
        vm.load()
        assertEquals(PlayerPhase.NOT_FOUND, vm.state.value.phase)
    }
}
