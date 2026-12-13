package kr.co.dfet.coach.feature.library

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
import kr.co.dfet.coach.domain.LibraryFilter
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SnackRepository
import java.time.Instant

data class LibraryUiState(
    val all: List<Exercise> = emptyList(),
    val thisWeek: List<SlotPlan> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val filter: LibraryFilter = LibraryFilter(),
    val selected: Exercise? = null,
    val loadError: String? = null,
) {
    val visible: List<Exercise> get() = filter.apply(all, favorites)
}

class LibraryViewModel(
    private val repository: SnackRepository,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    val dateKey: String get() = DayKey.of(clock())

    init {
        viewModelScope.launch {
            runCatching {
                Triple(repository.exercises(), repository.todayPlans(dateKey), repository.favoriteIds())
            }.onSuccess { (all, plans, favs) ->
                _state.update { it.copy(all = all, thisWeek = plans, favorites = favs, loadError = null) }
            }.onFailure {
                _state.update { it.copy(loadError = "운동 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.") }
            }
        }
    }

    fun setFilter(filter: LibraryFilter) = _state.update { it.copy(filter = filter) }

    fun open(exercise: Exercise?) = _state.update { it.copy(selected = exercise) }

    fun toggleFavorite(exercise: Exercise) {
        val on = exercise.id !in _state.value.favorites
        _state.update { it.copy(favorites = if (on) it.favorites + exercise.id else it.favorites - exercise.id) }
        viewModelScope.launch {
            runCatching { repository.setFavorite(exercise.id, on) }.onFailure {
                _state.update { s -> s.copy(favorites = if (on) s.favorites - exercise.id else s.favorites + exercise.id) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { LibraryViewModel(container.snackRepository, container.clock) }
        }
    }
}
