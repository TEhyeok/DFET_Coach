package kr.co.dfet.coach.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.co.dfet.coach.app.AppContainer
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SlotState
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.TodayPlanner
import java.time.Instant

data class TodayUiState(
    val dateKey: String = "",
    val dateTitle: String = "",
    val now: ClockTime = ClockTime(0, 0),
    val states: List<SlotState> = emptyList(),
    /** 운동 알림을 켰는지. 꺼져 있으면 시간대 목록 대신 '알림 켜기' 안내를 보여 준다. */
    val alarmsOn: Boolean = false,
    val loadError: String? = null,
) {
    val hero: SlotState? get() = TodayPlanner.hero(states)
    val nextAlarm: SlotPlan? get() = TodayPlanner.nextAlarm(states, now)
    val completedCount: Int get() = states.count { it.status == SlotStatus.DONE }
}

class TodayViewModel(
    private val repository: SnackRepository,
    private val alarmSettings: AlarmSettingsStore,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val at = clock()
            val now = DayKey.clock(at)
            val key = DayKey.of(at)
            val alarmsOn = alarmSettings.load().enabled
            _state.update { it.copy(dateKey = key, dateTitle = DayKey.title(at), now = now, alarmsOn = alarmsOn) }
            runCatching {
                val plans = async { repository.plans(key) }
                val logs = async { repository.logs(key) }
                TodayPlanner.states(plans.await(), logs.await(), now)
            }.onSuccess { states ->
                _state.update { it.copy(states = states, loadError = null) }
            }.onFailure {
                _state.update { it.copy(loadError = "오늘 운동을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.") }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { TodayViewModel(container.snackRepository, container.alarmSettings, container.clock) }
        }
    }
}
