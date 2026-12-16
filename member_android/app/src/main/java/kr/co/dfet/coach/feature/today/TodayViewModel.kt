package kr.co.dfet.coach.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.co.dfet.coach.app.AppContainer
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.SlotState
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackProgram
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.domain.TodayPlanner
import java.time.Instant

data class TodayUiState(
    val dateKey: String = "",
    val now: ClockTime = ClockTime(0, 0),
    val states: List<SlotState> = emptyList(),
    /** 처음 한 번 다 불러왔는지. 그 전에는 '오늘 정해진 스낵이 없어요'를 띄우지 않는다. */
    val loaded: Boolean = false,
    /** 운동 알림을 켰는지. 꺼져 있으면 '알림 켜기' 줄을 보여 준다. */
    val alarmsOn: Boolean = false,
    /** 위쪽 주간 달력(월~일). 운동한 날은 표시한다. */
    val week: List<SnackStats.Day> = emptyList(),
    /** 큰 제목 "6주차 화요일". */
    val programTitle: String? = null,
    /** 스낵 카드 넘기기에서 먼저 보여 줄 시간대: 지금 할 스낵(없으면 마지막 카드). */
    val focusedSlot: SnackSlot? = null,
    /** 다음 예정 스낵이 열리는 순간(그 시간대 알림 시각). 예정 카드는 그때까지 동작을 가리고, 홈은 그때 다시 읽는다. */
    val nextUnlock: Instant? = null,
    val loadError: String? = null,
) {
    val completedCount: Int get() = states.count { it.status == SlotStatus.DONE }

    /** 오늘 스낵 중 마친 몫(0~1). 주간 달력에서 오늘 둘레의 고리. */
    val todayProgress: Float get() = if (states.isEmpty()) 0f else completedCount.toFloat() / states.size
}

/** 회원 #3 홈. iOS `TodayModel`과 같다. */
class TodayViewModel(
    private val repository: SnackRepository,
    private val alarmSettings: AlarmSettingsStore,
    private val program: SnackProgram,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            val at = clock()
            val now = DayKey.clock(at)
            val key = DayKey.of(at)
            val alarmsOn = alarmSettings.load().enabled
            _state.update {
                it.copy(
                    dateKey = key,
                    now = now,
                    alarmsOn = alarmsOn,
                    week = if (it.dateKey == key) it.week else SnackStats.week(key, emptySet()),
                    programTitle = TodayPlanner.programTitle(key, program),
                )
            }
            runCatching {
                // coroutineScope: 하나가 실패해도 예외가 여기서 잡히고 앱 전체로 번지지 않는다.
                coroutineScope {
                    val plans = async { repository.plans(key) }
                    val weekLogs = async { repository.logs(SnackStats.weekStart(key), key) }
                    val logs = weekLogs.await()
                    TodayPlanner.states(plans.await(), logs.filter { it.date == key }, now) to SnackStats.doneDays(logs)
                }
            }.onSuccess { (states, doneDays) ->
                _state.update {
                    it.copy(
                        states = states,
                        week = SnackStats.week(key, doneDays),
                        focusedSlot = TodayPlanner.focusSlot(states),
                        nextUnlock = TodayPlanner.nextAlarm(states, now)?.let { plan -> DayKey.instant(key, plan.time) },
                        loaded = true,
                        loadError = null,
                    )
                }
            }.onFailure {
                _state.update { it.copy(loadError = "오늘 운동을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.") }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TodayViewModel(container.snackRepository, container.alarmSettings, container.program, container.clock)
            }
        }
    }
}
