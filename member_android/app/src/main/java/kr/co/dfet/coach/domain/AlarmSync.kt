package kr.co.dfet.coach.domain

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

/** 휴대폰 알림 예약. 앱에서는 AlarmManager, 테스트에서는 가짜. */
fun interface AlarmScheduler {
    /** 이 앱이 예약한 스낵 알림을 모두 지우고 [requests]로 바꾼다. */
    fun replace(requests: List<AlarmRequest>)
}

/**
 * 설정·편성·오늘 기록을 읽어 알림 예약을 새로 맞춘다. 앱을 열 때, 설정을 바꿀 때, 운동을 마칠 때, 휴대폰을 켤 때 부른다.
 * iOS `AlarmSync`와 같다.
 */
class AlarmSync(
    private val repository: SnackRepository,
    private val settings: AlarmSettingsStore,
    private val scheduler: AlarmScheduler,
    private val clock: () -> Instant,
) {
    private val mutex = Mutex()

    suspend fun resync() = mutex.withLock {
        val current = settings.load()
        if (!current.enabled) {
            scheduler.replace(emptyList())
            return@withLock
        }
        val now = clock()
        val today = DayKey.of(now)
        val logged = runCatching { repository.logs(today) }.getOrDefault(emptyList()).mapNotNull { it.slot }.toSet()
        val plans = (0 until AlarmPlanner.DAYS_AHEAD).associate { offset ->
            val date = DayKey.plusDays(today, offset.toLong())
            date to runCatching { repository.plans(date) }.getOrDefault(emptyList())
        }
        scheduler.replace(AlarmPlanner.upcoming(current, today, now, logged, { plans[it].orEmpty() }))
    }
}
