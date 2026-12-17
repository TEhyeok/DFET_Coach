package kr.co.dfet.coach.app

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kr.co.dfet.coach.domain.DeepLink
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.InMemoryTutorialStore
import kr.co.dfet.coach.domain.TutorialStep
import kr.co.dfet.coach.domain.TutorialStore

/** 아래 탭 3개. 내 정보는 탭 막대 오른쪽 원형 버튼으로 연다. 운동 기록은 라이브러리 보관함과 홈 주간 달력에서 들어간다. */
enum class AppTab(val route: String, val label: String) {
    TODAY("today", "홈"),
    LIBRARY("library", "라이브러리"),
    ANALYSIS("analysis", "분석"),
}

/** 플레이어를 여는 요청. 알림·오늘은 '그날 그 시간대', 운동 목록은 '운동 하나'를 연다. */
data class PlayerRequest(val date: String, val target: Target, val source: SnackLog.Source) {
    sealed interface Target {
        data class Slot(val slot: SnackSlot) : Target
        /** 동작 하나와 고른 단계(없으면 단계 없이). */
        data class Exercise(val exerciseId: String, val level: Int? = null) : Target
    }
}

/**
 * [playerClosed]·[alarmSettingsClosed]는 그 화면이 닫힐 때마다 1씩 오른다. 탭 화면이 보고 다시 불러온다.
 * [meOpen]은 탭 막대 오른쪽 원형 버튼으로 연 내 정보, [recordsDay]는 열어 둔 운동 기록이 처음 고른 날
 * (홈 주간 달력에서 누른 날, 보관함에서 열면 오늘). [tutorial]은 보이고 있는 기능 안내 단계(이슈 #248).
 */
data class RouterState(
    val tab: AppTab = AppTab.TODAY,
    val player: PlayerRequest? = null,
    val playerClosed: Int = 0,
    val alarmSettingsOpen: Boolean = false,
    val alarmSettingsClosed: Int = 0,
    val meOpen: Boolean = false,
    val recordsDay: String? = null,
    val tutorial: TutorialStep? = null,
)

/** 탭 선택과 플레이어 열기를 한곳에서 다룬다. 알림·딥링크·버튼이 모두 여기로 들어온다. iOS `AppRouter`와 같다. */
class AppRouter : ViewModel() {
    private val _state = MutableStateFlow(RouterState())
    val state: StateFlow<RouterState> = _state.asStateFlow()

    fun open(link: DeepLink) {
        when (link) {
            // 알림으로 여는 스낵은 열어 둔 화면(알림 설정, 내 정보, 운동 기록)을 닫고 홈 위에 띄운다.
            is DeepLink.Player -> _state.update {
                it.copy(
                    tab = AppTab.TODAY,
                    alarmSettingsOpen = false,
                    meOpen = false,
                    recordsDay = null,
                    player = PlayerRequest(link.date, PlayerRequest.Target.Slot(link.slot), SnackLog.Source.NOTIFICATION),
                )
            }
        }
    }

    fun select(tab: AppTab) = _state.update { it.copy(tab = tab) }

    fun startPlayer(date: String, slot: SnackSlot) =
        _state.update { it.copy(player = PlayerRequest(date, PlayerRequest.Target.Slot(slot), SnackLog.Source.TODAY)) }

    /** 운동 목록(동작 상세)에서 동작 하나를 연다. [level]은 상세에서 고른 단계. */
    fun startPlayer(date: String, exerciseId: String, level: Int? = null) = _state.update {
        it.copy(player = PlayerRequest(date, PlayerRequest.Target.Exercise(exerciseId, level), SnackLog.Source.LIBRARY))
    }

    /** 플레이어를 닫는다. 완료 화면의 '알림 받기'면 이어서 알림 설정을 연다. */
    fun closePlayer(openAlarmSettings: Boolean = false) = _state.update {
        it.copy(
            player = null,
            playerClosed = it.playerClosed + 1,
            alarmSettingsOpen = it.alarmSettingsOpen || openAlarmSettings,
        )
    }

    /** 완료 화면의 '홈으로': 플레이어를 닫고 홈 탭으로 간다(라이브러리에서 연 운동이어도). 동작 상세·보관함 목록은 화면 쪽에서 닫는다. */
    fun goHome() = _state.update { it.copy(player = null, playerClosed = it.playerClosed + 1, tab = AppTab.TODAY, recordsDay = null) }

    fun openMe() = _state.update { it.copy(meOpen = true) }

    fun closeMe() = _state.update { it.copy(meOpen = false) }

    /** 운동 기록을 연다: 홈 주간 달력은 누른 날, 보관함은 오늘. */
    fun openRecords(day: String) = _state.update { it.copy(recordsDay = day) }

    fun closeRecords() = _state.update { it.copy(recordsDay = null) }

    /** 기능 안내를 본 적 있는지 적는 곳. 앱은 시작할 때 SharedPreferences로 바꾼다. */
    var tutorialStore: TutorialStore = InMemoryTutorialStore()

    /** 처음 들어왔을 때만 안내를 시작한다. 알림으로 스낵을 열며 들어왔으면 이번에는 띄우지 않는다. */
    fun startTutorialIfNeeded() = _state.update {
        if (tutorialStore.done || it.tutorial != null || it.player != null) it else it.copy(tutorial = TutorialStep.SNACK)
    }

    /** 안내에서 비춘 곳을 눌렀다: 탭 단계는 그 탭으로 옮기고 다음 단계로. 스낵 시작·내 정보는 열지 않는다. */
    fun tutorialTapped() {
        val step = _state.value.tutorial ?: return
        val next = step.next
        if (next == null) tutorialStore.markDone()
        _state.update {
            it.copy(
                tutorial = next,
                tab = when (step) {
                    TutorialStep.LIBRARY -> AppTab.LIBRARY
                    TutorialStep.ANALYSIS -> AppTab.ANALYSIS
                    TutorialStep.ME -> AppTab.TODAY
                    else -> it.tab
                },
            )
        }
    }

    /** 안내를 건너뛴다. 홈으로 돌아가고 다시 뜨지 않는다. */
    fun skipTutorial() {
        tutorialStore.markDone()
        _state.update { it.copy(tutorial = null, tab = AppTab.TODAY) }
    }

    /** 내 정보의 '사용법 다시 보기': 내 정보를 닫고 홈에서 처음부터. */
    fun restartTutorial() = _state.update { it.copy(meOpen = false, tab = AppTab.TODAY, tutorial = TutorialStep.SNACK) }

    fun openAlarmSettings() = _state.update { it.copy(alarmSettingsOpen = true) }

    fun closeAlarmSettings() = _state.update {
        it.copy(alarmSettingsOpen = false, alarmSettingsClosed = it.alarmSettingsClosed + 1)
    }
}
