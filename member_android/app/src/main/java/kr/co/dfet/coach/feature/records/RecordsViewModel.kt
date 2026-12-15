package kr.co.dfet.coach.feature.records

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
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.domain.RecordsCalendar
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.SnackSession
import kr.co.dfet.coach.domain.SnackStats
import java.time.Instant

data class RecordsUiState(
    val todayKey: String,
    /** 달력에 보이는 달 "yyyy-MM". */
    val month: String,
    val selectedKey: String,
    val monthLogs: List<SnackLog> = emptyList(),
    /** 오늘을 포함한 최근 4주. 이번 주 칸·횟수와 연속 일수에 쓴다. */
    val recentLogs: List<SnackLog> = emptyList(),
    val catalog: List<Exercise> = emptyList(),
    val sessions: List<SnackSession> = emptyList(),
    val loadError: String? = null,
    val feelingError: String? = null,
) {
    val cells: List<RecordsCalendar.Cell> get() = RecordsCalendar.cells(month, todayKey, SnackStats.doneDays(monthLogs))
    val monthTitle: String get() = RecordsCalendar.title(month)
    val monthCount: Int get() = RecordsCalendar.monthCount(monthLogs, month)

    /** 앞으로 올 달은 열지 않는다. */
    val canShowNextMonth: Boolean get() = month < RecordsCalendar.month(todayKey)
    val week: List<SnackStats.Day> get() = SnackStats.week(todayKey, SnackStats.doneDays(recentLogs))
    val weekCount: Int get() = SnackStats.weekCount(todayKey, recentLogs)
    val streak: Int
        get() = SnackStats.streak(todayKey, SnackStats.doneDays(recentLogs), DayKey.plusDays(todayKey, -(SnackStats.LOOKBACK_DAYS - 1L)))
    val selectedTitle: String get() = RecordsCalendar.dayTitle(selectedKey)
    val entries: List<RecordsCalendar.Entry>
        get() = RecordsCalendar.entries(monthLogs.filter { it.date == selectedKey }, catalog, sessions)

    companion object {
        fun today(todayKey: String) = RecordsUiState(todayKey, RecordsCalendar.month(todayKey), todayKey)
    }
}

/** 회원 #7 기록: 이번 주(최근 4주 기록으로 연속 일수), 달력(고른 달의 기록), 고른 날의 기록과 느낌. iOS `RecordsModel`과 같다. */
class RecordsViewModel(
    private val repository: SnackRepository,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(RecordsUiState.today(DayKey.of(clock())))
    val state: StateFlow<RecordsUiState> = _state.asStateFlow()

    /** 탭에 들어올 때·플레이어가 닫힐 때. 날짜가 바뀌었으면 오늘로 옮긴다. */
    fun load() {
        val today = DayKey.of(clock())
        if (today != _state.value.todayKey) _state.value = RecordsUiState.today(today)
        val month = _state.value.month
        viewModelScope.launch {
            runCatching {
                val catalog = _state.value.catalog.ifEmpty { repository.exercises() }
                val sessions = _state.value.sessions.ifEmpty { repository.sessions() }
                val recent = repository.logs(DayKey.plusDays(today, -(SnackStats.LOOKBACK_DAYS - 1L)), today)
                val monthLogs = repository.logs(RecordsCalendar.firstDay(month), RecordsCalendar.lastDay(month))
                Loaded(catalog, sessions, recent, monthLogs)
            }.onSuccess { loaded ->
                _state.update {
                    // 읽는 사이에 달을 바꿨으면 그 달의 기록은 그쪽에서 읽는다.
                    val monthLogs = if (it.month == month) loaded.monthLogs else it.monthLogs
                    it.copy(catalog = loaded.catalog, sessions = loaded.sessions, recentLogs = loaded.recent, monthLogs = monthLogs, loadError = null)
                }
            }.onFailure {
                _state.update { it.copy(loadError = LOAD_ERROR) }
            }
        }
    }

    /** 이전(-1)·다음(+1) 달. 그 달을 읽은 뒤 오늘이나 마지막으로 운동한 날을 고른다. */
    fun showMonth(delta: Long) {
        val current = _state.value
        val next = RecordsCalendar.plusMonths(current.month, delta)
        if (delta > 0 && next > RecordsCalendar.month(current.todayKey)) return
        _state.update {
            it.copy(month = next, monthLogs = emptyList(), selectedKey = RecordsCalendar.defaultDay(next, it.todayKey, emptySet()))
        }
        viewModelScope.launch {
            runCatching { repository.logs(RecordsCalendar.firstDay(next), RecordsCalendar.lastDay(next)) }
                .onSuccess { logs ->
                    _state.update {
                        if (it.month != next) return@update it
                        it.copy(
                            monthLogs = logs,
                            selectedKey = RecordsCalendar.defaultDay(next, it.todayKey, SnackStats.doneDays(logs)),
                            loadError = null,
                        )
                    }
                }
                .onFailure { _state.update { it.copy(loadError = LOAD_ERROR) } }
        }
    }

    /** 홈 주간 달력에서 누른 날을 연다. 다른 달이면 그 달을 읽고 고른다. 앞으로 올 날은 열지 않는다. */
    fun show(key: String) {
        val current = _state.value
        if (key > current.todayKey) return
        val target = RecordsCalendar.month(key)
        if (target == current.month) {
            _state.update { it.copy(selectedKey = key) }
            return
        }
        _state.update { it.copy(month = target, monthLogs = emptyList(), selectedKey = key) }
        viewModelScope.launch {
            runCatching { repository.logs(RecordsCalendar.firstDay(target), RecordsCalendar.lastDay(target)) }
                .onSuccess { logs ->
                    _state.update { if (it.month != target) it else it.copy(monthLogs = logs, loadError = null) }
                }
                .onFailure { _state.update { it.copy(loadError = LOAD_ERROR) } }
        }
    }

    /** 앞으로 올 날은 고르지 않는다. */
    fun select(key: String) = _state.update { if (key > it.todayKey) it else it.copy(selectedKey = key) }

    /** 느낌을 바로 바꿔 보여 주고 저장한다. 저장하지 못하면 되돌린다. */
    fun setFeeling(entry: RecordsCalendar.Entry, feeling: Feeling) {
        if (!entry.canSetFeeling || entry.log.feeling == feeling) return
        val previous = entry.log
        val updated = previous.copy(feeling = feeling)
        replace(updated)
        viewModelScope.launch {
            runCatching { repository.setFeeling(feeling, updated) }
                .onSuccess { _state.update { it.copy(feelingError = null) } }
                .onFailure {
                    replace(previous)
                    _state.update { it.copy(feelingError = "느낌을 저장하지 못했어요. 다시 골라 주세요.") }
                }
        }
    }

    private fun replace(log: SnackLog) {
        val id = log.documentId ?: return
        _state.update { state ->
            state.copy(
                monthLogs = state.monthLogs.map { if (it.documentId == id) log else it },
                recentLogs = state.recentLogs.map { if (it.documentId == id) log else it },
            )
        }
    }

    private data class Loaded(
        val catalog: List<Exercise>,
        val sessions: List<SnackSession>,
        val recent: List<SnackLog>,
        val monthLogs: List<SnackLog>,
    )

    companion object {
        private const val LOAD_ERROR = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 다시 시도해 주세요."

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { RecordsViewModel(container.snackRepository, container.clock) }
        }
    }
}
