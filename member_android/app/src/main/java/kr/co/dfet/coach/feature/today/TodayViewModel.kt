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
import kr.co.dfet.coach.domain.RecordsCalendar
import kr.co.dfet.coach.domain.SlotState
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackLog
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
    /** 위쪽 주간 달력이 옆으로 넘겨 보는 주들(월~일, 오래된 주부터 이번 주까지). 운동한 날은 표시한다. */
    val weeks: List<SnackStats.Week> = emptyList(),
    /** 기록이 시작된 날부터 오늘까지 운동한 날. 펼친 달력도 쓴다. */
    val doneDays: Set<String> = emptySet(),
    /** 기록 전체(펼친 달력의 달마다 운동한 횟수). */
    val logs: List<SnackLog> = emptyList(),
    /** 큰 제목 "6주차 화요일". */
    val programTitle: String? = null,
    /** 스낵 카드 넘기기에서 먼저 보여 줄 시간대: 지금 할 스낵(없으면 마지막 카드). */
    val focusedSlot: SnackSlot? = null,
    /** 다음 예정 스낵이 열리는 순간(그 시간대 알림 시각). 예정 카드는 그때까지 동작을 가리고, 홈은 그때 다시 읽는다. */
    val nextUnlock: Instant? = null,
    val loadError: String? = null,
) {
    val completedCount: Int get() = states.count { it.status == SlotStatus.DONE }

    /** 오늘 동작 카드를 연 시간대: 알림 시각 30분 안에 시작해 끝낸 스낵([SnackLog.opensCards], 이슈 #216). */
    val openedSlots: Set<SnackSlot> get() = logs.filter { it.date == dateKey && it.opensCards }.mapNotNull { it.slot }.toSet()

    /** 오늘 스낵 중 마친 몫(0~1). 주간 달력에서 오늘 둘레의 고리. */
    val todayProgress: Float get() = if (states.isEmpty()) 0f else completedCount.toFloat() / states.size

    /** 연속 기록: 완료 화면·운동 기록·분석과 같은 계산(주말은 건너뛰고 최근 4주까지). */
    val streak: Int
        get() = SnackStats.streak(dateKey, doneDays, DayKey.plusDays(dateKey, -(SnackStats.LOOKBACK_DAYS - 1L)))

    /** 펼친 달력이 거슬러 갈 수 있는 첫 달(기록이 시작된 달). */
    val firstMonth: String get() = RecordsCalendar.month(minOf(SnackInsights.HISTORY_START, dateKey))

    /** 펼친 달력의 칸(월요일부터). */
    fun monthCells(month: String): List<RecordsCalendar.Cell> = RecordsCalendar.cells(month, dateKey, doneDays)

    /** 그 달에 마친 스낵·운동 수. */
    fun monthCount(month: String): Int = RecordsCalendar.monthCount(logs, month)
}

/** 회원 #3 홈. iOS `TodayModel`과 같다. */
class TodayViewModel(
    private val repository: SnackRepository,
    private val alarmSettings: AlarmSettingsStore,
    private val program: SnackProgram,
    private val clock: () -> Instant,
) : ViewModel() {
    // 주간 달력의 주들은 처음부터 채워 둔다: 첫 화면부터 이번 주(맨 끝)에 서 있게.
    private val _state = MutableStateFlow(TodayUiState(weeks = SnackStats.weeks(DayKey.of(clock()), SnackInsights.HISTORY_START, emptySet())))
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
                    weeks = if (it.dateKey == key) it.weeks else SnackStats.weeks(key, SnackInsights.HISTORY_START, emptySet()),
                    programTitle = TodayPlanner.programTitle(key, program),
                )
            }
            runCatching {
                // coroutineScope: 하나가 실패해도 예외가 여기서 잡히고 앱 전체로 번지지 않는다.
                coroutineScope {
                    val plans = async { repository.plans(key) }
                    // 기록이 시작된 날부터 읽는다: 주간 달력을 앞 주로 넘기고 달력을 펼쳐도 운동한 날이 보이게.
                    val allLogs = async { repository.logs(minOf(SnackInsights.HISTORY_START, key), key) }
                    val logs = allLogs.await()
                    TodayPlanner.states(plans.await(), logs.filter { it.date == key }, now) to logs
                }
            }.onSuccess { (states, logs) ->
                val doneDays = SnackStats.doneDays(logs)
                _state.update {
                    it.copy(
                        states = states,
                        logs = logs,
                        doneDays = doneDays,
                        weeks = SnackStats.weeks(key, SnackInsights.HISTORY_START, doneDays),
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
