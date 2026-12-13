package kr.co.dfet.coach.domain

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 데이터 출처를 감춘다. 지금은 미리보기 데이터, PR 4에서 Firestore 구현을 붙인다.
 * 날짜는 모두 서울 기준 "yyyy-MM-dd" 키로 주고받는다. iOS `SnackRepository`와 같은 모양이다.
 */
interface SnackRepository {
    suspend fun todayPlans(dateKey: String): List<SlotPlan>
    suspend fun logs(dateKey: String): List<SnackLog>
    suspend fun exercises(): List<Exercise>

    /** 같은 날짜·시간대 기록은 덮어쓴다. 시간대가 없는 기록(운동 목록)은 쌓인다. */
    suspend fun save(log: SnackLog)
    suspend fun favoriteIds(): Set<String>
    suspend fun setFavorite(exerciseId: String, isFavorite: Boolean)
}

/** 화면 확인용 메모리 저장소. 앱을 끄면 기록이 사라진다. */
class PreviewSnackRepository(
    private val catalog: List<Exercise>,
    private val seedCompleted: Set<SnackSlot> = setOf(SnackSlot.MORNING),
) : SnackRepository {
    private val mutex = Mutex()
    private val logsByDate = mutableMapOf<String, MutableList<SnackLog>>()
    private val favorites = mutableSetOf("chair-squat")

    override suspend fun todayPlans(dateKey: String): List<SlotPlan> = samplePlans(catalog)

    override suspend fun logs(dateKey: String): List<SnackLog> = mutex.withLock { dayLocked(dateKey).toList() }

    override suspend fun exercises(): List<Exercise> = catalog

    override suspend fun save(log: SnackLog) {
        mutex.withLock {
            val day = dayLocked(log.date)
            val index = if (log.slot != null) day.indexOfFirst { it.slot == log.slot } else -1
            if (index >= 0) day[index] = log else day.add(log)
        }
    }

    override suspend fun favoriteIds(): Set<String> = mutex.withLock { favorites.toSet() }

    override suspend fun setFavorite(exerciseId: String, isFavorite: Boolean) {
        mutex.withLock { if (isFavorite) favorites.add(exerciseId) else favorites.remove(exerciseId) }
    }

    private fun dayLocked(dateKey: String): MutableList<SnackLog> = logsByDate.getOrPut(dateKey) {
        samplePlans(catalog).filter { it.slot in seedCompleted }
            .map { SnackLog(dateKey, it.slot, it.exercise.id, completed = true) }
            .toMutableList()
    }

    companion object {
        /** 와이어프레임의 자리 표시 편성: 09:00 / 12:30 / 16:00. */
        fun samplePlans(catalog: List<Exercise>): List<SlotPlan> {
            val byId = catalog.associateBy { it.id }
            return listOf(
                Triple(SnackSlot.MORNING, ClockTime(9, 0), "neck-shoulder-stretch"),
                Triple(SnackSlot.LUNCH, ClockTime(12, 30), "chair-squat"),
                Triple(SnackSlot.AFTERNOON, ClockTime(16, 0), "march-in-place"),
            ).mapNotNull { (slot, time, id) -> byId[id]?.let { SlotPlan(slot, time, it) } }
        }
    }
}
