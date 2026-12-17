package kr.co.dfet.coach.feature.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kr.co.dfet.coach.app.PlayerRequest
import kr.co.dfet.coach.domain.ActivityEvent
import kr.co.dfet.coach.domain.AlarmSettings
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.Fixtures
import kr.co.dfet.coach.domain.InMemoryAlarmSettingsStore
import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.Routine
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.SnackStats
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** iOS `PlayerModelTests`와 같은 경우를 검사한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    private val date = "2027-03-17"
    private val clock = { Instant.ofEpochSecond(1_805_256_000) } // 2027-03-17(수) 13:00 KST, 3주차 스낵을 하는 날
    private val alarms = InMemoryAlarmSettingsStore(AlarmSettings(enabled = true))

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun repo(vararg done: SnackSlot, settings: AlarmSettingsStore = alarms) =
        PreviewSnackRepository(Fixtures.exercises, Fixtures.sessions, Fixtures.program, settings, seedCompleted = done.toSet())

    private fun player(
        target: PlayerRequest.Target,
        repo: PreviewSnackRepository,
        source: SnackLog.Source = SnackLog.Source.TODAY,
        settings: AlarmSettingsStore = alarms,
    ) = PlayerViewModel(PlayerRequest(date, target, source), repo, settings, clock)

    private val PlayerViewModel.now: PlayerUiState get() = state.value

    /** 화면처럼 0.5초씩 시간을 흘린다. */
    private fun PlayerViewModel.advance(seconds: Double) =
        repeat((seconds / PlayerViewModel.MAX_STEP).toInt()) { tick(PlayerViewModel.MAX_STEP) }

    @Test
    fun slotSnackCountsDownMovesOnByItselfAndSavesWhenDone() = runTest {
        val repo = repo(SnackSlot.MORNING)
        val vm = player(PlayerRequest.Target.Slot(SnackSlot.LUNCH), repo, SnackLog.Source.NOTIFICATION)
        assertEquals(PlayerPhase.COUNTDOWN, vm.now.phase)
        assertEquals("점심 스낵 · 4분", vm.now.title)
        assertEquals(listOf("calf-raise", "wall-push-up", "seated-knee-raise", "side-leg-raise"), vm.now.routine?.moves?.map { it.exercise.id })
        assertEquals(2, vm.now.countdownNumber)
        vm.advance(1.0)
        assertEquals(1, vm.now.countdownNumber)
        vm.advance(0.5)
        assertEquals(PlayerPhase.RUNNING, vm.now.phase)
        assertEquals(0, vm.now.focusIndex)
        assertEquals(1, vm.now.focusSet)
        // 근력 동작은 20초 × 2세트, 세트 사이에도 15초 쉰다.
        assertEquals("20초 × 2세트", vm.now.focusMove?.prescription)
        assertEquals(20, vm.now.run.position?.secondsLeft)
        assertEquals(UpNext.NextSet(vm.now.focusMove!!, 2), vm.now.upNext)
        assertEquals("4:25", vm.now.remainingText)

        // 20초가 지나면 저절로 쉬는 시간: 같은 동작의 2세트를 미리 보여 준다.
        vm.advance(20.0)
        assertTrue(vm.now.isResting)
        assertEquals("calf-raise", vm.now.focusMove?.exercise?.id)
        assertEquals(2, vm.now.focusSet)
        assertEquals(vm.now.focusMove?.exercise?.steps?.first(), vm.now.tip)
        vm.advance(15.0)
        assertFalse(vm.now.isResting)
        assertEquals(0, vm.now.focusIndex)
        assertEquals(2, vm.now.focusSet)
        assertEquals("wall-push-up", (vm.now.upNext as UpNext.NextMove).move.exercise.id)

        // 2세트가 끝나면 쉬는 시간 뒤 다음 동작의 1세트.
        vm.advance(20.0)
        assertTrue(vm.now.isResting)
        assertEquals("wall-push-up", vm.now.focusMove?.exercise?.id)
        assertEquals(1, vm.now.focusSet)
        vm.advance(15.0)
        assertFalse(vm.now.isResting)
        assertEquals(1, vm.now.focusIndex)

        // 기록은 끝날 때 한 번만 남는다.
        assertNull(repo.logs(date).firstOrNull { it.slot == SnackSlot.LUNCH })
        vm.advance(195.0)
        assertEquals(PlayerPhase.DONE, vm.now.phase)
        val lunch = repo.logs(date).first { it.slot == SnackSlot.LUNCH }
        assertEquals("w03-lunch", lunch.sessionId)
        assertNull(lunch.exerciseId)
        assertTrue(lunch.completed)
        assertEquals(SnackLog.Source.NOTIFICATION, lunch.source)

        val summary = requireNotNull(vm.now.summary)
        assertEquals(2, summary.doneSlots)
        assertEquals(3, summary.plannedSlots)
        assertEquals(2, summary.todayCount)
        assertEquals(SnackSlot.AFTERNOON, summary.next?.slot)
        assertTrue(summary.alarmsOn)
        // 미리보기 저장소는 지난 날마다 아침을 채운다: 4주 내내 했고, 이번 주(월~수) 아침 3 + 오늘 점심 1.
        assertEquals(SnackStats.LOOKBACK_DAYS, summary.streak)
        assertEquals(4, summary.weekCount)
        assertEquals(listOf(true, true, true, false, false, false, false), summary.week.map { it.done })
        assertEquals("4:25", vm.now.activeText)
    }

    @Test
    fun tipFollowsTheMoveProgress() = runTest {
        val vm = player(PlayerRequest.Target.Slot(SnackSlot.LUNCH), repo())
        vm.startNow()
        val steps = vm.now.focusMove?.exercise?.steps.orEmpty()
        assertEquals(steps.first(), vm.now.tip)
        vm.advance(10.0) // 한 세트 20초 중 10초: 두 번째 줄
        assertEquals(steps[1], vm.now.tip)
    }

    @Test
    fun pauseHoldsTimeAndSkipMovesOnToTheEnd() = runTest {
        val repo = repo()
        val vm = player(PlayerRequest.Target.Slot(SnackSlot.MORNING), repo)
        vm.startNow()
        assertEquals(PlayerPhase.RUNNING, vm.now.phase)

        vm.togglePause()
        assertFalse(vm.now.isTicking)
        vm.tick(0.5)
        assertEquals(0.0, vm.now.run.elapsed, 0.0)
        vm.togglePause()
        vm.tick(0.5)
        assertEquals(0.5, vm.now.run.elapsed, 0.0)

        vm.skip() // 첫 동작 → 쉬는 시간
        assertTrue(vm.now.isResting)
        assertEquals(1, vm.now.focusIndex)
        // 남은 구간을 모두 넘겨도 끝까지 간 것이라 완료로 저장한다.
        repeat(6) { vm.skip() } // 동작 4개: 쉬기 3번과 동작 3개가 남았다
        assertEquals(PlayerPhase.DONE, vm.now.phase)
        val morning = repo.logs(date).first { it.slot == SnackSlot.MORNING }
        assertEquals("w03-morning", morning.sessionId)
        assertTrue(morning.completed)
    }

    @Test
    fun longGapCountsAsAtMostHalfASecond() = runTest {
        val vm = player(PlayerRequest.Target.Slot(SnackSlot.LUNCH), repo())
        vm.startNow()
        vm.tick(30.0)
        assertEquals(PlayerViewModel.MAX_STEP, vm.now.run.elapsed, 0.0)
    }

    @Test
    fun libraryExerciseRunsOnceWithoutSlot() = runTest {
        val repo = repo()
        val vm = player(PlayerRequest.Target.Exercise("wall-push-up"), repo, SnackLog.Source.LIBRARY)
        assertEquals("벽 짚고 팔굽혀펴기 · 1분", vm.now.title)
        assertEquals(1, vm.now.moveCount)
        // 근력 동작은 라이브러리에서도 2세트: 1분을 30초 × 2로 나누고 사이에 15초 쉰다.
        assertEquals("30초 × 2세트", vm.now.focusMove?.prescription)
        assertEquals(Routine.SINGLE_REST_SECONDS, vm.now.run.restSeconds)
        assertEquals(2, (vm.now.upNext as UpNext.NextSet).number)
        vm.startNow()
        repeat(3) { vm.skip() } // 1세트 → 쉬기 → 2세트 → 끝
        assertEquals(PlayerPhase.DONE, vm.now.phase)
        val logs = repo.logs(date)
        assertEquals(1, logs.size)
        assertNull(logs.first().slot)
        assertEquals("wall-push-up", logs.first().exerciseId)
        assertNull(logs.first().sessionId)
        assertEquals(SnackLog.Source.LIBRARY, logs.first().source)
        assertNotNull(logs.first().documentId)
        assertEquals(1, vm.now.summary?.todayCount)
    }

    @Test
    fun libraryExerciseRunsAtTheLevelChosenInTheDetail() = runTest {
        val vm = player(PlayerRequest.Target.Exercise("wall-push-up", level = 2), repo(), SnackLog.Source.LIBRARY)
        assertEquals(2, vm.now.focusMove?.level)
        assertEquals("2단계", vm.now.focusMove?.levelLabel)
        assertEquals("벽에서 멀리 서서", vm.now.focusMove?.levelText)
    }

    @Test
    fun alarmsOffAsksToTurnThemOn() = runTest {
        val off = InMemoryAlarmSettingsStore(AlarmSettings(enabled = false))
        val vm = player(PlayerRequest.Target.Slot(SnackSlot.LUNCH), repo(settings = off), settings = off)
        vm.startNow()
        repeat(15) { vm.skip() } // 동작 4개 × 2세트와 그 사이 쉬기 7번
        val summary = requireNotNull(vm.now.summary)
        assertFalse(summary.alarmsOn)
        assertNull(summary.next)
        assertEquals(1, summary.streak)
    }

    @Test
    fun unknownExerciseIsNotFound() = runTest {
        val vm = player(PlayerRequest.Target.Exercise("nope"), repo(), SnackLog.Source.LIBRARY)
        assertEquals(PlayerPhase.NOT_FOUND, vm.now.phase)
    }

    @Test
    fun clockText() {
        assertEquals("2:50", PlayerViewModel.clockText(170))
        assertEquals("0:09", PlayerViewModel.clockText(9))
        assertEquals("0:00", PlayerViewModel.clockText(-3))
    }

    /** 이슈 #216: 아침(알림 09:00) 스낵을 [start]에 시작해 끝까지 한다. */
    private fun finishMorningStartedAt(repo: PreviewSnackRepository, start: ClockTime): PlayerViewModel {
        val day = "2027-03-18"
        val request = PlayerRequest(day, PlayerRequest.Target.Slot(SnackSlot.MORNING), SnackLog.Source.TODAY)
        val vm = PlayerViewModel(request, repo, alarms, clock = { DayKey.instant(day, start) })
        vm.startNow()
        repeat(20) { if (vm.now.phase == PlayerPhase.RUNNING) vm.skip() }
        assertEquals(PlayerPhase.DONE, vm.now.phase)
        return vm
    }

    @Test
    fun snackStartedWithinThirtyMinutesOfTheAlarmOpensCards() = runTest {
        val repo = repo()
        val vm = finishMorningStartedAt(repo, ClockTime(9, 29))
        assertEquals(true, vm.now.opensCards)
        val morning = repo.logs("2027-03-18").first { it.slot == SnackSlot.MORNING }
        assertEquals(true, morning.onTime)
        assertTrue(morning.opensCards)
    }

    @Test
    fun lateSnackIsSavedButOpensNoCards() = runTest {
        val repo = repo()
        val vm = finishMorningStartedAt(repo, ClockTime(9, 30))
        assertEquals(false, vm.now.opensCards)
        val morning = repo.logs("2027-03-18").first { it.slot == SnackSlot.MORNING }
        assertTrue(morning.completed)
        assertEquals(false, morning.onTime)
        assertFalse(morning.opensCards)
    }

    @Test
    fun replayingLateKeepsCardsOpenedOnTimeThatDay() = runTest {
        val repo = repo()
        finishMorningStartedAt(repo, ClockTime(9, 10))
        val replay = finishMorningStartedAt(repo, ClockTime(11, 0))
        assertEquals(true, replay.now.opensCards)
        val logs = repo.logs("2027-03-18").filter { it.slot == SnackSlot.MORNING }
        assertEquals(1, logs.size)
        assertEquals(true, logs.single().onTime)
    }

    @Test
    fun countdownStartCountsAsTheStartTime() = runTest {
        val repo = repo()
        val day = "2027-03-18"
        val request = PlayerRequest(day, PlayerRequest.Target.Slot(SnackSlot.LUNCH), SnackLog.Source.NOTIFICATION)
        val vm = PlayerViewModel(request, repo, alarms, clock = { DayKey.instant(day, ClockTime(12, 45)) })
        vm.advance(2.0) // 카운트다운이 저절로 끝난다
        assertEquals(PlayerPhase.RUNNING, vm.now.phase)
        repeat(20) { if (vm.now.phase == PlayerPhase.RUNNING) vm.skip() }
        assertEquals(true, vm.now.opensCards)
        assertEquals(true, repo.logs(day).first { it.slot == SnackSlot.LUNCH }.onTime)
    }

    @Test
    fun alarmsOffUsesTheSameAlarmTimes() = runTest {
        val off = InMemoryAlarmSettingsStore(AlarmSettings(enabled = false))
        val day = "2027-03-18"
        val request = PlayerRequest(day, PlayerRequest.Target.Slot(SnackSlot.LUNCH), SnackLog.Source.TODAY)
        val vm = PlayerViewModel(request, repo(settings = off), off, clock = { DayKey.instant(day, ClockTime(12, 40)) })
        vm.startNow()
        repeat(20) { if (vm.now.phase == PlayerPhase.RUNNING) vm.skip() }
        assertEquals(true, vm.now.opensCards)
    }

    /** 이슈 #207: 오늘 아침 스낵 ID와 그 동작(스낵 순서, 같은 동작은 한 번). */
    private suspend fun morningMoves(repo: PreviewSnackRepository): Pair<String, List<String>> {
        val plan = repo.plans("2027-03-18").first { it.slot == SnackSlot.MORNING }
        return plan.routine.id to plan.routine.moves.map { it.exercise.id }.distinct()
    }

    @Test
    fun onTimeSnackFlipsOnlyMovesNotOpenedBefore() = runTest {
        val repo = repo()
        val (session, moves) = morningMoves(repo)
        // 운동 목록에서 한 동작은 열린 카드, 늦게 한 스낵의 동작은 아직 안 열린 카드다.
        repo.save(SnackLog("2027-03-17", null, exerciseId = moves[0], completed = true, source = SnackLog.Source.LIBRARY, entryId = "e1"))
        repo.save(SnackLog("2027-03-16", SnackSlot.MORNING, sessionId = session, completed = true, onTime = false))
        val vm = finishMorningStartedAt(repo, ClockTime(9, 5))
        assertEquals(moves.drop(1), vm.now.newCards.map { it.id })
    }

    @Test
    fun lateSnackFlipsNoCards() = runTest {
        val vm = finishMorningStartedAt(repo(), ClockTime(9, 30))
        assertEquals(emptyList<String>(), vm.now.newCards.map { it.id })
    }

    @Test
    fun replayFlipsNoCards() = runTest {
        val repo = repo()
        val (_, moves) = morningMoves(repo)
        assertEquals(moves, finishMorningStartedAt(repo, ClockTime(9, 10)).now.newCards.map { it.id })
        assertEquals(emptyList<String>(), finishMorningStartedAt(repo, ClockTime(9, 20)).now.newCards.map { it.id })
    }

    @Test
    fun libraryRunFlipsNoCards() = runTest {
        val vm = player(PlayerRequest.Target.Exercise("wall-push-up"), repo(), SnackLog.Source.LIBRARY)
        vm.startNow()
        repeat(3) { vm.skip() }
        assertEquals(PlayerPhase.DONE, vm.now.phase)
        assertEquals(emptyList<String>(), vm.now.newCards.map { it.id })
    }

    // 사용 기록(이슈 #226): 스낵 시작·완료·중단.
    private fun recordingPlayer(target: PlayerRequest.Target, events: MutableList<ActivityEvent>) =
        PlayerViewModel(PlayerRequest(date, target, SnackLog.Source.TODAY), repo(), alarms, clock) { events += it }

    @Test
    fun closingBeforeStartingRecordsNothing() = runTest {
        val events = mutableListOf<ActivityEvent>()
        val model = recordingPlayer(PlayerRequest.Target.Slot(SnackSlot.LUNCH), events)
        model.load()
        model.closed()
        assertTrue(events.isEmpty())
    }

    @Test
    fun quitAfterStartingRecordsStartAndQuit() = runTest {
        val events = mutableListOf<ActivityEvent>()
        val model = recordingPlayer(PlayerRequest.Target.Slot(SnackSlot.LUNCH), events)
        model.load()
        model.startNow()
        model.closed()
        model.closed()
        assertEquals(listOf(ActivityEvent.Kind.SNACK_START, ActivityEvent.Kind.SNACK_QUIT), events.map { it.kind })
        assertEquals(listOf("lunch", "lunch"), events.map { it.targetId })
        assertEquals(0L, events[1].seconds)
    }

    @Test
    fun finishingRecordsCompleteAndNoQuit() = runTest {
        val events = mutableListOf<ActivityEvent>()
        val model = recordingPlayer(PlayerRequest.Target.Exercise("calf-raise"), events)
        model.load()
        model.startNow()
        repeat(50) { if (model.now.phase == PlayerPhase.RUNNING) model.skip() }
        assertEquals(PlayerPhase.DONE, model.now.phase)
        model.closed()
        assertEquals(listOf(ActivityEvent.Kind.SNACK_START, ActivityEvent.Kind.SNACK_COMPLETE), events.map { it.kind })
        assertEquals("calf-raise", events.last().targetId)
    }
}
