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
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.HomeGreeting
import kr.co.dfet.coach.domain.LibraryTab
import kr.co.dfet.coach.domain.SlotState
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.TodayPlanner
import java.time.Instant

data class TodayUiState(
    val dateKey: String = "",
    val dateTitle: String = "",
    val now: ClockTime = ClockTime(0, 0),
    val states: List<SlotState> = emptyList(),
    /** 운동 알림을 켰는지. 꺼져 있으면 '알림 켜기' 줄을 보여 준다. */
    val alarmsOn: Boolean = false,
    val favorites: List<Exercise> = emptyList(),
    /** 홈 즐겨찾기 줄 세우기(부위·상황·시간). */
    val favoriteOrder: LibraryTab = LibraryTab.BODY_PART,
    /** 홈에서 연 동작 상세. */
    val selected: Exercise? = null,
    /** 상세 화면의 하트를 저장하지 못했을 때. */
    val favoriteSaveFailed: Boolean = false,
    val loadError: String? = null,
) {
    val hero: SlotState? get() = TodayPlanner.hero(states)
    val heroCaption: String? get() = TodayPlanner.heroCaption(states)
    val greeting: HomeGreeting get() = TodayPlanner.greeting(states)
    val sortedFavorites: List<Exercise> get() = favoriteOrder.sorted(favorites)
}

class TodayViewModel(
    private val repository: SnackRepository,
    private val alarmSettings: AlarmSettingsStore,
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
            _state.update { it.copy(dateKey = key, dateTitle = DayKey.title(at), now = now, alarmsOn = alarmsOn) }
            runCatching {
                // coroutineScope: 하나가 실패해도 예외가 여기서 잡히고 앱 전체로 번지지 않는다.
                coroutineScope {
                    val plans = async { repository.plans(key) }
                    val logs = async { repository.logs(key) }
                    val exercises = async { repository.exercises() }
                    val favoriteIds = async { repository.favoriteIds() }
                    val ids = favoriteIds.await()
                    TodayPlanner.states(plans.await(), logs.await(), now) to exercises.await().filter { it.id in ids }
                }
            }.onSuccess { (states, favorites) ->
                _state.update { it.copy(states = states, favorites = favorites, loadError = null) }
            }.onFailure {
                _state.update { it.copy(loadError = "오늘 운동을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.") }
            }
        }
    }

    fun setFavoriteOrder(order: LibraryTab) = _state.update { it.copy(favoriteOrder = order) }

    fun open(exercise: Exercise?) = _state.update { it.copy(selected = exercise, favoriteSaveFailed = false) }

    /** 상세 화면의 하트. 바로 바꾸고, 저장에 실패하면 되돌린다. */
    fun setFavorite(exercise: Exercise, on: Boolean) {
        val before = _state.value.favorites
        _state.update { s ->
            s.copy(
                favorites = s.favorites.filter { it.id != exercise.id } + listOfNotNull(exercise.takeIf { on }),
                favoriteSaveFailed = false,
            )
        }
        viewModelScope.launch {
            runCatching { repository.setFavorite(exercise.id, on) }.onFailure {
                _state.update { it.copy(favorites = before, favoriteSaveFailed = true) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { TodayViewModel(container.snackRepository, container.alarmSettings, container.clock) }
        }
    }
}
