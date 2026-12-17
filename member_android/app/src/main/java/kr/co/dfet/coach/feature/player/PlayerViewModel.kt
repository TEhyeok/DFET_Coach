package kr.co.dfet.coach.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.co.dfet.coach.app.AppContainer
import kr.co.dfet.coach.app.PlayerRequest
import kr.co.dfet.coach.domain.ActivityEvent
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.CardUnlock
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.PlayerCues
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.Routine
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.SnackRun
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.domain.TodayPlanner
import java.time.Instant
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class PlayerPhase { LOADING, NOT_FOUND, COUNTDOWN, RUNNING, DONE }

/** 지금 세트 다음에 할 것. iOS `PlayerModel.UpNext`와 같다. */
sealed interface UpNext {
    /** 같은 동작의 [number]번째 세트. */
    data class NextSet(val move: Routine.Move, val number: Int) : UpNext

    data class NextMove(val move: Routine.Move) : UpNext

    data object Finish : UpNext
}

/** 완료 화면의 오늘·이번 주 요약. */
data class DoneSummary(
    /** 오늘 마친 시간대 스낵 수와 오늘 시간대 수. */
    val doneSlots: Int,
    val plannedSlots: Int,
    /** 오늘 마친 기록 수(라이브러리에서 한 동작 포함). */
    val todayCount: Int,
    val streak: Int,
    val weekCount: Int,
    val week: List<SnackStats.Day>,
    /** 알림이 켜져 있고 오늘 알림이 남았으면 다음 시간대. */
    val next: SlotPlan?,
    val alarmsOn: Boolean,
)

data class PlayerUiState(
    val phase: PlayerPhase = PlayerPhase.LOADING,
    val routine: Routine? = null,
    /** 시간대 스낵이면 그 시간대. 라이브러리에서 연 동작이면 null. */
    val slot: SnackSlot? = null,
    val run: SnackRun = SnackRun(emptyList(), 0),
    val countdownLeft: Double = PlayerViewModel.COUNTDOWN_SECONDS,
    val isPaused: Boolean = false,
    val summary: DoneSummary? = null,
    val saveError: String? = null,
    /** 시간대 스낵 기록이 동작 카드를 여는지(알림 시각 30분 안에 시작했는지, [CardUnlock]). 운동 목록에서 연 동작이면 null. */
    val opensCards: Boolean? = null,
    /** 이번 스낵으로 처음 연 동작 카드(이슈 #207). 제시간에 한 시간대 스낵을 저장한 뒤에만 채운다. 완료 화면이 뒤집는다. */
    val newCards: List<Exercise> = emptyList(),
) {
    /** 타이머가 흘러야 하는지(카운트다운·진행 중이고 멈추지 않았을 때). */
    val isTicking: Boolean get() = (phase == PlayerPhase.COUNTDOWN || phase == PlayerPhase.RUNNING) && !isPaused

    /** "점심 스낵" 또는 "의자 스쿼트" */
    val name: String get() = slot?.let { "${it.label} 스낵" } ?: routine?.title ?: "운동"

    /** "점심 스낵 · 3분" */
    val title: String get() = routine?.let { "$name · ${it.minutes}분" } ?: name

    /** 카운트다운 숫자(2 → 1). */
    val countdownNumber: Int
        get() = maxOf(1, ceil(countdownLeft / (PlayerViewModel.COUNTDOWN_SECONDS / 2)).toInt())

    val moveCount: Int get() = routine?.moves?.size ?: 0

    /** 지금 보여 줄 동작: 동작 중이면 그 동작, 쉬는 중이면 다음에 할 동작. */
    val focusIndex: Int
        get() = when (val segment = run.position?.segment) {
            is SnackRun.Segment.Move -> segment.index
            is SnackRun.Segment.Rest -> segment.next
            null -> maxOf(0, moveCount - 1)
        }

    /** 지금 하는 세트(1부터). 쉬는 중이면 다음에 할 세트. */
    val focusSet: Int
        get() = when (val segment = run.position?.segment) {
            is SnackRun.Segment.Move -> segment.set
            is SnackRun.Segment.Rest -> segment.set
            null -> focusMove?.sets ?: 1
        }

    val isResting: Boolean get() = run.position?.segment is SnackRun.Segment.Rest

    val focusMove: Routine.Move? get() = routine?.moves?.getOrNull(focusIndex)

    /** 지금 세트 다음에 할 것: 같은 동작의 다음 세트, 다음 동작, 또는 끝. */
    val upNext: UpNext
        get() {
            val current = focusMove ?: return UpNext.Finish
            if (focusSet < current.sets) return UpNext.NextSet(current, focusSet + 1)
            return routine?.moves?.getOrNull(focusIndex + 1)?.let { UpNext.NextMove(it) } ?: UpNext.Finish
        }

    /** 신호음·음성 안내가 견주는 상태([PlayerCues]). 바뀔 때마다 화면이 낼 소리를 정한다. */
    val cueSnapshot: PlayerCues.Snapshot
        get() = PlayerCues.Snapshot(
            stage = when (phase) {
                PlayerPhase.COUNTDOWN -> PlayerCues.Stage.COUNTDOWN
                PlayerPhase.RUNNING -> PlayerCues.Stage.RUNNING
                PlayerPhase.DONE -> PlayerCues.Stage.DONE
                PlayerPhase.LOADING, PlayerPhase.NOT_FOUND -> PlayerCues.Stage.IDLE
            },
            position = if (phase == PlayerPhase.RUNNING) run.position else null,
        )

    /** 동작이나 쉬는 시간의 마지막 3초(3 → 2 → 1). 그 밖에는 0. 플레이어가 초마다 가볍게 톡 쳐서 다음을 알린다. */
    val finalSeconds: Int
        get() {
            val position = run.position
            if (phase != PlayerPhase.RUNNING || position == null || position.secondsLeft > 3) return 0
            return position.secondsLeft
        }

    /** 지금 몇 번째 구간인지. 구간이 바뀔 때 진동을 준다. */
    val segmentIndex: Int get() = run.segments.count { it.second <= run.elapsed }

    /** 동작 안내 한 줄: 동작 설명을 진행에 맞춰 차례로 보여 준다. 쉬는 중에는 첫 줄(준비 자세). */
    val tip: String?
        get() {
            val steps = focusMove?.exercise?.steps.orEmpty()
            if (steps.isEmpty()) return null
            val position = run.position
            if (isResting || position == null) return steps[0]
            return steps[minOf(steps.size - 1, (position.progress * steps.size).toInt())]
        }

    /** 남은 전체 시간 "2:04". */
    val remainingText: String get() = PlayerViewModel.clockText(ceil(run.remainingTotal).toInt())

    /** 운동한 시간 "3:00". */
    val activeText: String get() = PlayerViewModel.clockText(run.activeSeconds.roundToInt())
}

/**
 * 회원 #4 스낵 플레이어: 짧은 카운트다운 → 동작마다 타이머(끝나면 저절로 다음 동작) → 완료. iOS `PlayerModel`과 같다.
 * 마지막 구간이 끝나면(넘기기로 끝나도) 완료로 저장한다. 중간에 그만두면 기록을 남기지 않는다.
 * 느낌 고르기는 완료 화면에서 빼고 기록 화면(PR 6)으로 옮긴다.
 */
class PlayerViewModel(
    val request: PlayerRequest,
    private val repository: SnackRepository,
    private val alarmSettings: AlarmSettingsStore,
    private val clock: () -> Instant,
    /** 사용 기록(이슈 #226): 스낵 시작·완료·중단. */
    private val onActivity: (ActivityEvent) -> Unit = {},
) : ViewModel() {
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var entryId: String? = null
    /** 시간대 스낵이면 그 시간대 알림 시각. */
    private var slotTime: ClockTime? = null
    /** 카운트다운을 끝내고 처음 시작한 때. */
    private var startedAt: Instant? = null
    private var saved = false
    private var finishing = false
    private var activityClosed = false

    /** 사용 기록의 대상: 시간대 스낵이면 시간대, 운동 하나면 운동 ID. */
    val activityTarget: String
        get() = when (val target = request.target) {
            is PlayerRequest.Target.Slot -> target.slot.key
            is PlayerRequest.Target.Exercise -> target.exerciseId
        }

    private fun secondsSinceStart(): Long? = startedAt?.let { ActivityEvent.secondsBetween(it, clock()) }

    /** 플레이어를 닫을 때. 시작한 뒤 끝내지 않고 닫았으면 중단으로 남긴다. */
    fun closed() {
        if (startedAt == null || activityClosed) return
        activityClosed = true
        onActivity(ActivityEvent(ActivityEvent.Kind.SNACK_QUIT, targetId = activityTarget, seconds = secondsSinceStart()))
    }

    init {
        viewModelScope.launch { load() }
    }

    suspend fun load() {
        val loaded = runCatching {
            when (val target = request.target) {
                is PlayerRequest.Target.Slot -> {
                    val plan = repository.plans(request.date).firstOrNull { it.slot == target.slot }
                    slotTime = plan?.time
                    plan?.slot to plan?.routine
                }
                is PlayerRequest.Target.Exercise ->
                    null to repository.exercises().firstOrNull { it.id == target.exerciseId }?.let { Routine.single(it, target.level) }
            }
        }.getOrNull()
        val routine = loaded?.second
        if (routine == null) {
            _state.update { it.copy(phase = PlayerPhase.NOT_FOUND) }
            return
        }
        _state.update {
            it.copy(
                slot = loaded?.first,
                routine = routine,
                run = SnackRun(routine),
                countdownLeft = COUNTDOWN_SECONDS,
                phase = PlayerPhase.COUNTDOWN,
            )
        }
    }

    /** 실제로 흐른 시간만큼 앞으로. 화면이 0.1초마다 부른다. */
    fun tick(seconds: Double) {
        val s = _state.value
        if (!s.isTicking) return
        var step = seconds.coerceIn(0.0, MAX_STEP)
        var next = s
        if (s.phase == PlayerPhase.COUNTDOWN) {
            val used = minOf(step, s.countdownLeft)
            step -= used
            next = next.copy(countdownLeft = s.countdownLeft - used)
            if (next.countdownLeft > 0) {
                _state.value = next
                return
            }
            next = next.copy(phase = PlayerPhase.RUNNING)
            markStarted()
        }
        next = next.copy(run = next.run.advance(step))
        _state.value = next
        if (next.run.isFinished) finish()
    }

    /** 카운트다운의 '바로 시작'. */
    fun startNow() {
        if (_state.value.phase != PlayerPhase.COUNTDOWN) return
        markStarted()
        _state.update { it.copy(countdownLeft = 0.0, phase = PlayerPhase.RUNNING) }
    }

    private fun markStarted() {
        if (startedAt != null) return
        startedAt = clock()
        onActivity(ActivityEvent(ActivityEvent.Kind.SNACK_START, targetId = activityTarget))
    }

    fun togglePause() = if (_state.value.isPaused) resume() else pause()

    fun pause() = _state.update {
        if (it.phase == PlayerPhase.COUNTDOWN || it.phase == PlayerPhase.RUNNING) it.copy(isPaused = true) else it
    }

    fun resume() = _state.update { it.copy(isPaused = false) }

    /** '다음': 지금 구간(동작이나 쉬는 시간)을 끝내고 다음 구간으로. 마지막 동작이면 완료. */
    fun skip() {
        if (_state.value.phase != PlayerPhase.RUNNING) return
        _state.update { it.copy(run = it.run.skip()) }
        if (_state.value.run.isFinished) finish()
    }

    /** 완료 화면의 '다시 저장'. */
    fun retrySave() {
        viewModelScope.launch {
            save()
            if (saved) loadSummary()
        }
    }

    /** 저장과 요약은 화면이 아니라 이 상태의 범위에서 돌린다(그사이 화면이 멈추거나 바뀌어도 끊기지 않게). */
    private fun finish() {
        if (_state.value.phase != PlayerPhase.RUNNING || finishing) return
        finishing = true
        _state.update { it.copy(isPaused = false) }
        if (!activityClosed) {
            activityClosed = true
            onActivity(ActivityEvent(ActivityEvent.Kind.SNACK_COMPLETE, targetId = activityTarget, seconds = secondsSinceStart()))
        }
        viewModelScope.launch {
            save()
            loadSummary()
            _state.update { it.copy(phase = PlayerPhase.DONE) }
        }
    }

    private suspend fun save() {
        val s = _state.value
        val routine = s.routine ?: return
        if (saved) return
        var opening = emptyList<Exercise>()
        val log = if (s.slot != null) {
            val onTime = startedOnTime(s.slot)
            _state.update { it.copy(opensCards = onTime) }
            if (onTime) opening = cardsToOpen(routine)
            SnackLog(request.date, s.slot, sessionId = routine.id, completed = true, source = request.source, onTime = onTime)
        } else {
            // 시간대 없는 기록(라이브러리)은 ID를 한 번 정해 두고, 다시 저장해도 같은 문서에 쓴다.
            val id = entryId ?: SnackLog.newEntryId().also { entryId = it }
            SnackLog(request.date, null, exerciseId = routine.id, completed = true, source = request.source, entryId = id)
        }
        runCatching { repository.save(log) }
            .onSuccess {
                saved = true
                _state.update { it.copy(saveError = null, newCards = opening) }
            }
            .onFailure {
                _state.update { it.copy(saveError = "기록을 저장하지 못했어요. 인터넷 연결을 확인하고 다시 저장해 주세요.") }
            }
    }

    /** 이번 스낵으로 처음 여는 카드([SnackInsights.newCards]). 저장하기 전에 읽은 기록과 비교하고, 기록을 못 읽으면 보여 주지 않는다. */
    private suspend fun cardsToOpen(routine: Routine): List<Exercise> {
        val (logs, sessions) = runCatching {
            repository.logs(SnackInsights.HISTORY_START, request.date) to repository.sessions()
        }.getOrNull() ?: return emptyList()
        val moves = routine.moves.map { it.exercise }
        return SnackInsights.newCards(moves.map { it.id }, logs, sessions).mapNotNull { id -> moves.firstOrNull { it.id == id } }
    }

    /** 알림 시각 30분 안에 시작했는지. 그날 이 시간대를 이미 제시간에 끝냈으면 늦게 다시 해도 연 카드를 닫지 않는다. */
    private suspend fun startedOnTime(slot: SnackSlot): Boolean {
        val time = slotTime
        val started = startedAt
        if (time != null && started != null && CardUnlock.isOnTime(request.date, time, DayKey.of(started), DayKey.clock(started))) {
            return true
        }
        return runCatching { repository.logs(request.date) }.getOrDefault(emptyList()).any { it.slot == slot && it.opensCards }
    }

    private suspend fun loadSummary() {
        val today = request.date
        val since = DayKey.plusDays(today, -(SnackStats.LOOKBACK_DAYS - 1).toLong())
        val settings = alarmSettings.load()
        val (plans, logs) = runCatching { repository.plans(today) to repository.logs(since, today) }.getOrNull() ?: return
        val now = DayKey.clock(clock())
        val todayLogs = logs.filter { it.date == today }
        val states = TodayPlanner.states(plans, todayLogs, now)
        val days = SnackStats.doneDays(logs)
        // 알림 요일이 아니거나 쉬는 날이면 오늘 남은 알림이 없다(AlarmPlanner와 같은 조건).
        val alarmsToday = settings.enabled && DayKey.isoWeekday(today) in settings.weekdays && !settings.isResting(today)
        val summary = DoneSummary(
            doneSlots = states.count { it.status == SlotStatus.DONE },
            plannedSlots = plans.size,
            todayCount = todayLogs.count { it.completed },
            streak = SnackStats.streak(today, days, since),
            weekCount = SnackStats.weekCount(today, logs),
            week = SnackStats.week(today, days),
            next = if (alarmsToday) TodayPlanner.nextAlarm(states, now) else null,
            alarmsOn = settings.enabled,
        )
        _state.update { it.copy(summary = summary) }
    }

    companion object {
        /** 시작 전 카운트다운(2 → 1). */
        const val COUNTDOWN_SECONDS = 1.5

        /** 한 번에 더하는 시간의 상한. 앱이 멈췄다 돌아와도 타이머가 훌쩍 넘어가지 않는다. */
        const val MAX_STEP = 0.5

        /** 초 → "m:ss" */
        fun clockText(seconds: Int): String {
            val s = maxOf(0, seconds)
            return "%d:%02d".format(s / 60, s % 60)
        }

        fun factory(request: PlayerRequest, container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PlayerViewModel(request, container.snackRepository, container.alarmSettings, container.clock) { event ->
                    container.activity?.record(event)
                }
            }
        }
    }
}
