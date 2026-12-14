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
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.TodayPlanner
import java.time.Instant

enum class PlayerPhase { LOADING, READY, NOT_FOUND, DONE }

data class PlayerUiState(
    val phase: PlayerPhase = PlayerPhase.LOADING,
    val exercise: Exercise? = null,
    val slotPlan: SlotPlan? = null,
    val feeling: Feeling? = null,
    /** 완료 뒤: 오늘 몇 번째 운동인지, 다음 알림. */
    val completedToday: Int = 0,
    val nextAlarm: SlotPlan? = null,
    val saveError: String? = null,
    /** 운동 목록에서 연 운동의 기록 ID(완료할 때 정한다). */
    val entryId: String? = null,
) {
    /** "점심 스낵 운동 · 3분" 또는 "운동 · 3분" */
    val headerTitle: String
        get() {
            val exercise = exercise ?: return "운동"
            val prefix = slotPlan?.let { "${it.slot.label} 스낵 운동" } ?: "운동"
            return "$prefix · ${exercise.durationMinutes}분"
        }

    val doneTitle: String get() = slotPlan?.let { "${it.slot.label} 운동을 마쳤어요" } ?: "운동을 마쳤어요"
}

/** 회원 #4 운동 플레이어의 상태. 완료는 이용자가 직접 누른다(영상 끝까지 안 봐도 됨). iOS `PlayerModel`과 같다. */
class PlayerViewModel(
    val request: PlayerRequest,
    private val repository: SnackRepository,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    suspend fun load() {
        runCatching {
            when (val target = request.target) {
                is PlayerRequest.Target.Slot -> {
                    val plan = repository.plans(request.date).firstOrNull { it.slot == target.slot }
                    plan to plan?.exercise
                }
                is PlayerRequest.Target.Exercise ->
                    null to repository.exercises().firstOrNull { it.id == target.exerciseId }
            }
        }.onSuccess { (plan, exercise) ->
            _state.update {
                it.copy(slotPlan = plan, exercise = exercise, phase = if (exercise == null) PlayerPhase.NOT_FOUND else PlayerPhase.READY)
            }
        }.onFailure {
            _state.update { it.copy(phase = PlayerPhase.NOT_FOUND) }
        }
    }

    suspend fun complete() {
        val s = _state.value
        val exercise = s.exercise ?: return
        // 시간대 없는 기록(운동 목록)은 ID를 여기서 정해 두고, 느낌을 고르면 같은 ID로 덮어쓴다.
        val entryId = if (s.slotPlan == null) s.entryId ?: SnackLog.newEntryId() else null
        _state.update { it.copy(entryId = entryId) }
        val log = SnackLog(request.date, s.slotPlan?.slot, exercise.id, completed = true, source = request.source, entryId = entryId)
        if (save(log)) {
            loadDoneSummary()
            _state.update { it.copy(phase = PlayerPhase.DONE) }
        }
    }

    /** 완료 화면에서 느낌을 고르거나, 같은 것을 다시 눌러 지운다. 완료 때 저장한 기록을 덮어쓴다. */
    suspend fun choose(option: Feeling) {
        val s = _state.value
        val picked = if (s.feeling == option) null else option
        val exercise = s.exercise ?: return
        val log = SnackLog(
            request.date, s.slotPlan?.slot, exercise.id, completed = true, feeling = picked,
            source = request.source, entryId = s.entryId,
        )
        if (save(log)) _state.update { it.copy(feeling = picked) }
    }

    /** 건너뛰기: 시간대 운동이면 '완료 안 함' 기록을 남긴다. 성공하면 true. */
    suspend fun skip(): Boolean {
        val s = _state.value
        val exercise = s.exercise ?: return true
        val slot = s.slotPlan?.slot ?: return true
        return save(SnackLog(request.date, slot, exercise.id, completed = false, source = request.source))
    }

    private suspend fun save(log: SnackLog): Boolean = runCatching { repository.save(log) }
        .onSuccess { _state.update { it.copy(saveError = null) } }
        .onFailure { _state.update { it.copy(saveError = "기록을 저장하지 못했어요. 다시 눌러 주세요.") } }
        .isSuccess

    private suspend fun loadDoneSummary() {
        runCatching { repository.logs(request.date) to repository.plans(request.date) }
            .onSuccess { (logs, plans) ->
                val now = DayKey.clock(clock())
                val states = TodayPlanner.states(plans, logs, now)
                _state.update {
                    it.copy(completedToday = logs.count { log -> log.completed }, nextAlarm = TodayPlanner.nextAlarm(states, now))
                }
            }
    }

    companion object {
        fun factory(request: PlayerRequest, container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { PlayerViewModel(request, container.snackRepository, container.clock) }
        }
    }
}
