package kr.co.dfet.coach.feature.analysis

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
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackProgram
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.SnackSession
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.SnackStats
import java.time.Instant

data class AnalysisUiState(
    val todayKey: String,
    /** 이번 학기 몇 주차(홈 큰 제목과 같다). 편성이 비었으면 null. */
    val semesterWeek: Int? = null,
    /** 편성 전체 주 수(16). */
    val semesterWeeks: Int = 0,
    val catalog: List<Exercise> = emptyList(),
    val sessions: List<SnackSession> = emptyList(),
    /** 기록 전체([SnackInsights.HISTORY_START]부터 오늘까지). */
    val logs: List<SnackLog> = emptyList(),
    val loadError: String? = null,
) {
    /** 지금까지 움직인 시간(초): 마친 스낵과 운동 목록 기록의 계획된 길이 합. */
    val movedSeconds: Int get() = SnackInsights.totalMovedSeconds(logs, sessions, catalog)

    /** 이번 주 월~금에 마친 시간대 스낵 수. 목표는 [SnackInsights.WEEKLY_TARGET]. */
    val weekSnacks: Int get() = SnackInsights.weekSnackCount(todayKey, logs)

    /** 모은 카드: 한 번이라도 마친 동작 수(스낵 안에서 한 동작도 센다). */
    val collectedCount: Int get() = SnackInsights.collected(SnackInsights.moveRecords(logs, sessions), catalog).size

    /** 오늘을 포함한 최근 14일, 날짜별 마친 시간대 스낵 수(오래된 날부터). */
    val recentDays: List<SnackInsights.DayCount> get() = SnackInsights.dailySnackCounts(todayKey, SnackInsights.CHART_DAYS, logs)

    /** 시간대별 완료율(어제까지 최근 14일의 평일). */
    val slotRates: Map<SnackSlot, SnackInsights.SlotRate> get() = SnackInsights.slotRates(todayKey, logs)

    /** 최근 14일 하루 평균 움직인 시간(초). */
    val averageSeconds: Int get() = SnackInsights.averageMovedSeconds(todayKey, SnackInsights.CHART_DAYS, logs, sessions, catalog)

    /** 연속 기록: 완료 화면·운동 기록과 같은 계산(주말은 건너뛰고 최근 4주까지). */
    val streak: Int
        get() = SnackStats.streak(todayKey, SnackStats.doneDays(logs), DayKey.plusDays(todayKey, -(SnackStats.LOOKBACK_DAYS - 1L)))

    /** 부위별 한 횟수(다섯 부위 모두, 0 포함). */
    val bodyParts: Map<BodyPart, Int> get() = SnackInsights.bodyPartCounts(SnackInsights.moveRecords(logs, sessions), catalog)

    /** 앉아 있는 시간을 끊은 횟수: 마친 기록 수(시간대 스낵과 운동 목록 모두). */
    val sittingBreaks: Int get() = logs.count { it.completed }
}

/**
 * 회원 분석 탭: 기록 전체에서 학기 진행, 움직인 시간, 이번 주 스낵(평일 목표 15)과 모은 카드,
 * 최근 14일, 시간대별 완료율, 하루 평균, 연속 기록, 부위 균형을 센다. iOS `AnalysisModel`과 같다.
 */
class AnalysisViewModel(
    private val repository: SnackRepository,
    private val program: SnackProgram,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(dated(AnalysisUiState(DayKey.of(clock()))))
    val state: StateFlow<AnalysisUiState> = _state.asStateFlow()

    /** 탭에 들어올 때·플레이어가 닫힐 때. */
    fun load() {
        val today = DayKey.of(clock())
        _state.update { dated(it.copy(todayKey = today)) }
        viewModelScope.launch {
            runCatching {
                val catalog = _state.value.catalog.ifEmpty { repository.exercises() }
                val sessions = _state.value.sessions.ifEmpty { repository.sessions() }
                Triple(catalog, sessions, repository.logs(SnackInsights.HISTORY_START, today))
            }.onSuccess { (catalog, sessions, logs) ->
                _state.update { it.copy(catalog = catalog, sessions = sessions, logs = logs, loadError = null) }
            }.onFailure {
                _state.update { it.copy(loadError = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 다시 시도해 주세요.") }
            }
        }
    }

    /** [state]의 오늘에 맞춘 학기 주차. */
    private fun dated(state: AnalysisUiState) =
        state.copy(semesterWeek = program.week(state.todayKey), semesterWeeks = program.weekCount)

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AnalysisViewModel(container.snackRepository, container.program, container.clock) }
        }
    }
}
