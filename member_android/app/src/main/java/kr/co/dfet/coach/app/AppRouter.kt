package kr.co.dfet.coach.app

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kr.co.dfet.coach.domain.DeepLink
import kr.co.dfet.coach.domain.SnackSlot

enum class AppTab(val route: String, val label: String) {
    TODAY("today", "오늘"),
    LIBRARY("library", "운동"),
    RECORDS("records", "기록"),
    ME("me", "내 정보"),
}

data class PlayerRequest(val date: String, val slot: SnackSlot, val source: Source) {
    enum class Source { NOTIFICATION, TODAY, LIBRARY }
}

data class RouterState(val tab: AppTab = AppTab.TODAY, val player: PlayerRequest? = null)

/** 탭 선택과 플레이어 열기를 한곳에서 다룬다. 알림·딥링크·버튼이 모두 여기로 들어온다. iOS `AppRouter`와 같다. */
class AppRouter : ViewModel() {
    private val _state = MutableStateFlow(RouterState())
    val state: StateFlow<RouterState> = _state.asStateFlow()

    fun open(link: DeepLink) {
        when (link) {
            is DeepLink.Player -> _state.update {
                it.copy(tab = AppTab.TODAY, player = PlayerRequest(link.date, link.slot, PlayerRequest.Source.NOTIFICATION))
            }
        }
    }

    fun select(tab: AppTab) = _state.update { it.copy(tab = tab) }

    fun startPlayer(date: String, slot: SnackSlot) =
        _state.update { it.copy(player = PlayerRequest(date, slot, PlayerRequest.Source.TODAY)) }

    fun closePlayer() = _state.update { it.copy(player = null) }
}
