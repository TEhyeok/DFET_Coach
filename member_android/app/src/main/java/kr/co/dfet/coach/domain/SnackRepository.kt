package kr.co.dfet.coach.domain

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 데이터 출처를 감춘다. 앱은 Firestore(`app/data/FirestoreStores.kt`), 미리보기·테스트는 아래 메모리 저장소.
 * 날짜는 모두 서울 기준 "yyyy-MM-dd" 키로 주고받는다. iOS `SnackRepository`와 같은 모양이다.
 */
interface SnackRepository {
    /** 그날의 시간대별 운동(편성 + 이용자가 고른 시각). 켠 시간대만. */
    suspend fun plans(dateKey: String): List<SlotPlan>
    suspend fun logs(dateKey: String): List<SnackLog>
    suspend fun exercises(): List<Exercise>

    /** 같은 문서 ID([SnackLog.documentId])의 기록은 덮어쓰고, 나머지는 쌓인다. */
    suspend fun save(log: SnackLog)
    suspend fun favoriteIds(): Set<String>
    suspend fun setFavorite(exerciseId: String, isFavorite: Boolean)
}

/** 화면 확인용 메모리 저장소. 앱을 끄면 기록이 사라진다. */
class PreviewSnackRepository(
    private val catalog: List<Exercise>,
    private val program: SnackProgram,
    private val settings: AlarmSettingsStore = InMemoryAlarmSettingsStore(),
    private val seedCompleted: Set<SnackSlot> = setOf(SnackSlot.MORNING),
) : SnackRepository {
    private val mutex = Mutex()
    private val logsByDate = mutableMapOf<String, MutableList<SnackLog>>()
    private val favorites = mutableSetOf("chair-squat")

    override suspend fun plans(dateKey: String): List<SlotPlan> =
        SnackSchedule.plans(dateKey, program, settings.load(), catalog)

    override suspend fun logs(dateKey: String): List<SnackLog> = mutex.withLock { dayLocked(dateKey).toList() }

    override suspend fun exercises(): List<Exercise> = catalog

    override suspend fun save(log: SnackLog) {
        mutex.withLock {
            val day = dayLocked(log.date)
            val id = log.documentId
            val index = if (id != null) day.indexOfFirst { it.documentId == id } else -1
            if (index >= 0) day[index] = log else day.add(log)
        }
    }

    override suspend fun favoriteIds(): Set<String> = mutex.withLock { favorites.toSet() }

    override suspend fun setFavorite(exerciseId: String, isFavorite: Boolean) {
        mutex.withLock { if (isFavorite) favorites.add(exerciseId) else favorites.remove(exerciseId) }
    }

    private fun dayLocked(dateKey: String): MutableList<SnackLog> = logsByDate.getOrPut(dateKey) {
        SnackSchedule.plans(dateKey, program, settings.load(), catalog).filter { it.slot in seedCompleted }
            .map { SnackLog(dateKey, it.slot, it.exercise.id, completed = true) }
            .toMutableList()
    }
}
