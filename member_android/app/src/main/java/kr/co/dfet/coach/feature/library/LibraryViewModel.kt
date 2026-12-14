package kr.co.dfet.coach.feature.library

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
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.LibraryFilter
import kr.co.dfet.coach.domain.LibraryTab
import kr.co.dfet.coach.domain.SnackRepository
import java.time.Instant

data class LibraryUiState(
    val all: List<Exercise> = emptyList(),
    val favorites: Set<String> = emptySet(),
    /** 찾는 길(부위별·상황별·시간별). 바꾸면 고른 칩을 지운다. */
    val tab: LibraryTab = LibraryTab.BODY_PART,
    val filter: LibraryFilter = LibraryFilter(),
    val selected: Exercise? = null,
    val loadError: String? = null,
    /** 상세 화면의 하트를 저장하지 못했을 때. */
    val favoriteSaveFailed: Boolean = false,
) {
    val visible: List<Exercise> get() = filter.apply(all, favorites)
}

/** 회원 #5 라이브러리의 상태. iOS `LibraryModel`과 같다. */
class LibraryViewModel(
    private val repository: SnackRepository,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    val dateKey: String get() = DayKey.of(clock())

    /** 운동 목록과 즐겨찾기를 다시 읽는다(홈에서 하트를 바꿨을 수 있다). */
    fun load() {
        viewModelScope.launch {
            runCatching {
                coroutineScope {
                    val all = async { repository.exercises() }
                    val favorites = async { repository.favoriteIds() }
                    all.await() to favorites.await()
                }
            }.onSuccess { (all, favorites) ->
                _state.update { it.copy(all = all, favorites = favorites, loadError = null) }
            }.onFailure {
                _state.update { it.copy(loadError = "운동 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.") }
            }
        }
    }

    fun select(tab: LibraryTab) = _state.update {
        if (it.tab == tab) it else it.copy(tab = tab, filter = it.filter.withoutChips())
    }

    fun setFilter(filter: LibraryFilter) = _state.update { it.copy(filter = filter) }

    /** 홈 즐겨찾기의 '전체 보기'. */
    fun showFavoritesOnly() = _state.update { it.copy(filter = it.filter.copy(favoritesOnly = true), selected = null) }

    fun open(exercise: Exercise?) = _state.update { it.copy(selected = exercise, favoriteSaveFailed = false) }

    /** 상세 화면의 하트. 바로 바꾸고, 저장에 실패하면 되돌린다. */
    fun setFavorite(exercise: Exercise, on: Boolean) {
        val before = _state.value.favorites
        _state.update {
            it.copy(favorites = if (on) it.favorites + exercise.id else it.favorites - exercise.id, favoriteSaveFailed = false)
        }
        viewModelScope.launch {
            runCatching { repository.setFavorite(exercise.id, on) }.onFailure {
                _state.update { it.copy(favorites = before, favoriteSaveFailed = true) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { LibraryViewModel(container.snackRepository, container.clock) }
        }
    }
}
