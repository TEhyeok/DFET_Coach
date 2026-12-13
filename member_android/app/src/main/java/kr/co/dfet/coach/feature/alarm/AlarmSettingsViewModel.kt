package kr.co.dfet.coach.feature.alarm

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
import kr.co.dfet.coach.domain.AlarmSettings
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.AlarmSync
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.SnackSlot
import java.time.Instant

data class AlarmSettingsUiState(
    val settings: AlarmSettings = AlarmSettings(),
    val todayKey: String = "",
    /** 휴대폰 설정에서 이 앱 알림이 막혀 있는지. */
    val osBlocked: Boolean = false,
) {
    val restToday: Boolean get() = settings.isResting(todayKey)
}

/** 회원 #8 운동 알림 설정. 바꿀 때마다 저장하고 알림 예약을 다시 맞춘다. iOS `AlarmSettingsModel`과 같다. */
class AlarmSettingsViewModel(
    private val store: AlarmSettingsStore,
    private val sync: AlarmSync,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(AlarmSettingsUiState(store.load(), DayKey.of(clock())))
    val state: StateFlow<AlarmSettingsUiState> = _state.asStateFlow()

    fun setOsBlocked(blocked: Boolean) = _state.update { it.copy(osBlocked = blocked) }

    fun setEnabled(on: Boolean) = change { it.copy(enabled = on) }

    fun setSlotOn(slot: SnackSlot, on: Boolean) = change { it.copy(slotsOn = if (on) it.slotsOn + slot else it.slotsOn - slot) }

    fun setTime(slot: SnackSlot, time: ClockTime) = change { it.copy(times = it.times + (slot to time)) }

    fun toggleWeekday(day: Int) =
        change { it.copy(weekdays = if (day in it.weekdays) it.weekdays - day else it.weekdays + day) }

    fun setRestToday(on: Boolean) {
        val today = DayKey.of(clock())
        _state.update { it.copy(todayKey = today) }
        change { it.copy(restDate = if (on) today else null) }
    }

    private fun change(transform: (AlarmSettings) -> AlarmSettings) {
        val next = transform(_state.value.settings)
        _state.update { it.copy(settings = next) }
        store.save(next)
        viewModelScope.launch { sync.resync() }
    }

    companion object {
        /** 요일 버튼: 1(월) ~ 7(일). */
        val WEEKDAYS = listOf(1 to "월", 2 to "화", 3 to "수", 4 to "목", 5 to "금", 6 to "토", 7 to "일")

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AlarmSettingsViewModel(container.alarmSettings, container.alarmSync, container.clock) }
        }
    }
}
