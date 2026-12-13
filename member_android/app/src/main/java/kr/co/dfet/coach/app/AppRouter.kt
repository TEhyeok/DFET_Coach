package kr.co.dfet.coach.app

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kr.co.dfet.coach.domain.DeepLink
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot

enum class AppTab(val route: String, val label: String) {
    TODAY("today", "오늘"),
    LIBRARY("library", "운동"),
    RECORDS("records", "기록"),
    ME("me", "내 정보"),
}

/** 플레이어를 여는 요청. 알림·오늘은 '그날 그 시간대', 운동 목록은 '운동 하나'를 연다. */
data class PlayerRequest(val date: String, val target: Target, val source: SnackLog.Source) {
    sealed interface Target {
        data class Slot(val slot: SnackSlot) : Target
        data class Exercise(val exerciseId: String) : Target
    }
}

/**
 * [playerClosed]·[alarmSettingsClosed]는 그 화면이 닫힐 때마다 1씩 오른다. 오늘 화면이 보고 다시 불러온다.
 */
data class RouterState(
    val tab: AppTab = AppTab.TODAY,
    val player: PlayerRequest? = null,
    val playerClosed: Int = 0,
    val alarmSettingsOpen: Boolean = false,
    val alarmSettingsClosed: Int = 0,
)

/** 탭 선택과 플레이어 열기를 한곳에서 다룬다. 알림·딥링크·버튼이 모두 여기로 들어온다. iOS `AppRouter`와 같다. */
class AppRouter : ViewModel() {
    private val _state = MutableStateFlow(RouterState())
    val state: StateFlow<RouterState> = _state.asStateFlow()

    fun open(link: DeepLink) {
        when (link) {
            is DeepLink.Player -> _state.update {
                it.copy(
                    tab = AppTab.TODAY,
                    alarmSettingsOpen = false,
                    player = PlayerRequest(link.date, PlayerRequest.Target.Slot(link.slot), SnackLog.Source.NOTIFICATION),
                )
            }
        }
    }

    fun select(tab: AppTab) = _state.update { it.copy(tab = tab) }

    fun startPlayer(date: String, slot: SnackSlot) =
        _state.update { it.copy(player = PlayerRequest(date, PlayerRequest.Target.Slot(slot), SnackLog.Source.TODAY)) }

    fun startPlayer(date: String, exerciseId: String) = _state.update {
        it.copy(player = PlayerRequest(date, PlayerRequest.Target.Exercise(exerciseId), SnackLog.Source.LIBRARY))
    }

    fun closePlayer(goTo: AppTab? = null) = _state.update {
        it.copy(player = null, playerClosed = it.playerClosed + 1, tab = goTo ?: it.tab)
    }

    fun openAlarmSettings() = _state.update { it.copy(alarmSettingsOpen = true) }

    fun closeAlarmSettings() = _state.update {
        it.copy(alarmSettingsOpen = false, alarmSettingsClosed = it.alarmSettingsClosed + 1)
    }
}
