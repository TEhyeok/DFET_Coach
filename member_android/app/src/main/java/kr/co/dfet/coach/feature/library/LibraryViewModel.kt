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
import kr.co.dfet.coach.domain.ExercisePack
import kr.co.dfet.coach.domain.LibraryFilter
import kr.co.dfet.coach.domain.LibraryIndex
import kr.co.dfet.coach.domain.LibraryTab
import kr.co.dfet.coach.domain.MoveDetail
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.SnackSession
import kr.co.dfet.coach.domain.SnackStats
import java.time.Instant

/** 라이브러리 위쪽 큰 제목 탭. */
enum class LibrarySection(val title: String) {
    MOVES("동작"),
    STORAGE("보관함"),
}

/**
 * 보관함의 동작 목록. [summary]는 보관함 카드의 한 줄 설명, [emptyText]는 목록이 비었을 때.
 * 안 한 동작은 공개하지 않으므로 '아직 안 해 본 동작' 목록은 두지 않는다.
 */
enum class StorageList(val title: String, val summary: String, val emptyText: String) {
    FAVORITES("즐겨찾기", "하트를 누른 동작", "하트를 누른 동작이 없어요. 동작 상세에서 하트를 눌러 보세요."),
    HARD("어려웠던 동작", "최근에 '어려워요'를 고른 동작", "최근에 '어려워요'를 고른 동작이 없어요."),
}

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
    val section: LibrarySection = LibrarySection.MOVES,
    /** 열어 둔 보관함 목록. */
    val openList: StorageList? = null,
    /** 열어 둔 운동팩. */
    val openPack: ExercisePack? = null,
    val sessions: List<SnackSession> = emptyList(),
    /** 기록 전체([SnackInsights.HISTORY_START]부터 오늘까지). */
    val logs: List<SnackLog> = emptyList(),
    val logsError: String? = null,
    /** 기록을 한 번이라도 다 읽었는지. 그 전에는 '아직 모은 동작이 없어요'를 띄우지 않는다. */
    val historyLoaded: Boolean = false,
    /** 오늘 스낵에서 동작마다 하는 단계(동작 상세가 처음 고를 단계). */
    val plannedLevels: Map<String, Int> = emptyMap(),
) {
    /** 동작 목록·찾기·즐겨찾기에 보이는 동작(거른 결과). 모은 동작 안에서만 거른다. */
    val visible: List<Exercise> get() = filter.apply(collected, favorites)

    /** 보관함 '운동 기록' 개수: 마친 기록(시간대 스낵과 운동 목록 기록). */
    val doneCount: Int get() = logs.count { it.completed }

    /** 보관함 '운동 기록' 카드의 이번 주 월~금(운동한 날 표시). */
    fun weekdays(todayKey: String): List<SnackStats.Day> = SnackStats.week(todayKey, SnackStats.doneDays(logs)).take(5)

    /**
     * 모은 동작(동작 목록 순서): 카드를 연 기록에 든 동작(알림 시각 30분 안에 시작해 끝낸 스낵의 동작과 운동 목록에서 한 동작).
     * 라이브러리는 이 동작만 공개하고, 안 한 동작은 운동팩의 뒷면 카드로만 남긴다(CHJ 2026-12-16, 이슈 #216).
     */
    val collected: List<Exercise> get() = SnackInsights.collected(logs, sessions, all)

    val collectedIds: Set<String> get() = collected.map { it.id }.toSet()

    /** 모은 동작 목록(거른 결과)을 첫 글자 머리글로 묶은 것. */
    val sections: List<LibraryIndex.Section> get() = LibraryIndex.sections(visible)

    /** 동작 상세의 내 기록(처음·마지막 한 날, 한 횟수, 최근 느낌). 안 해 본 동작이면 null. */
    fun record(exerciseId: String): SnackInsights.MoveRecord? = SnackInsights.moveRecords(logs, sessions)[exerciseId]

    /** 동작 상세가 처음 고를 단계: 이번 주 스낵의 단계, 없으면 1단계. */
    fun startLevel(exercise: Exercise): Int? = MoveDetail.startLevel(exercise, plannedLevels[exercise.id])

    /** 보관함 목록(동작 목록 순서). 즐겨찾기도 모은 동작만. */
    fun exercises(list: StorageList): List<Exercise> = when (list) {
        StorageList.FAVORITES -> collected.filter { it.id in favorites }
        StorageList.HARD -> SnackInsights.hardMoves(SnackInsights.moveRecords(logs, sessions), collected)
    }
}

/** 회원 #5 라이브러리의 상태: 동작 목록·즐겨찾기(동작)와 기록 전체(보관함 개수와 목록). iOS `LibraryModel`과 같다. */
class LibraryViewModel(
    private val repository: SnackRepository,
    private val clock: () -> Instant,
) : ViewModel() {
    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    val dateKey: String get() = DayKey.of(clock())

    /** 운동 목록·즐겨찾기와 기록 전체를 다시 읽는다(다른 화면에서 하트나 느낌을 바꿨을 수 있다). */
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
        viewModelScope.launch {
            val planned = runCatching { MoveDetail.plannedLevels(repository.plans(dateKey)) }.getOrDefault(emptyMap())
            _state.update { it.copy(plannedLevels = planned) }
        }
        viewModelScope.launch {
            runCatching {
                coroutineScope {
                    val sessions = async { repository.sessions() }
                    val logs = async { repository.logs(SnackInsights.HISTORY_START, dateKey) }
                    sessions.await() to logs.await()
                }
            }.onSuccess { (sessions, logs) ->
                _state.update { it.copy(sessions = sessions, logs = logs, logsError = null, historyLoaded = true) }
            }.onFailure {
                _state.update { it.copy(logsError = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 다시 시도해 주세요.") }
            }
        }
    }

    fun selectSection(section: LibrarySection) = _state.update { it.copy(section = section) }

    fun openList(list: StorageList?) = _state.update { it.copy(openList = list) }

    fun openPack(pack: ExercisePack?) = _state.update { it.copy(openPack = pack) }

    fun select(tab: LibraryTab) = _state.update {
        if (it.tab == tab) it else it.copy(tab = tab, filter = it.filter.withoutChips())
    }

    fun setFilter(filter: LibraryFilter) = _state.update { it.copy(filter = filter) }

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
