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
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.SnackSession
import java.time.Instant

data class AnalysisUiState(
    val todayKey: String,
    val catalog: List<Exercise> = emptyList(),
    val sessions: List<SnackSession> = emptyList(),
    /** 기록 전체([SnackInsights.HISTORY_START]부터 오늘까지). */
    val logs: List<SnackLog> = emptyList(),
    val loadError: String? = null,
) {
    /** 이번 주 월~금에 마친 시간대 스낵 수. 목표는 [SnackInsights.WEEKLY_TARGET]. */
    val weekSnacks: Int get() = SnackInsights.weekSnackCount(todayKey, logs)

    /** 모은 카드: 한 번이라도 마친 동작 수(스낵 안에서 한 동작도 센다). */
    val collectedCount: Int get() = SnackInsights.collected(SnackInsights.moveRecords(logs, sessions), catalog).size
}

/**
 * 회원 분석 탭: 기록 전체에서 이번 주 스낵(평일 목표 15)과 모은 카드를 센다. iOS `AnalysisModel`과 같다.
 * 학기 진행, 움직인 시간, 최근 14일, 시간대별 완료율, 부위 균형은 다음 단계에서 더한다.
 */
class AnalysisViewModel(
    private val repository: SnackRepository,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(AnalysisUiState(DayKey.of(clock())))
    val state: StateFlow<AnalysisUiState> = _state.asStateFlow()

    /** 탭에 들어올 때·플레이어가 닫힐 때. */
    fun load() {
        val today = DayKey.of(clock())
        _state.update { it.copy(todayKey = today) }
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

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AnalysisViewModel(container.snackRepository, container.clock) }
        }
    }
}
