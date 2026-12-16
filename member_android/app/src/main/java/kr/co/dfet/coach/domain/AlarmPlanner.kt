package kr.co.dfet.coach.domain

import java.time.Instant

/** 휴대폰에 예약할 알림 하나. [id]는 다시 예약할 때 같은 알림을 찾는 열쇠다. */
data class AlarmRequest(
    val id: String,
    val date: String,
    val slot: SnackSlot,
    val fireAt: Instant,
    val title: String,
    val body: String,
) {
    val link: String get() = DeepLink.Player(date, slot).toUri()
}

/**
 * 앞으로 며칠 동안 보낼 알림을 계산한다. iOS `AlarmPlanner`와 같은 규칙이다.
 *
 * - 알림이 꺼져 있으면 없다.
 * - 고른 요일만, 켠 시간대만(하루 최대 3번).
 * - 이미 지난 시각, '오늘은 쉬기'를 켠 날, 오늘 이미 기록(완료·건너뛰기)이 있는 시간대는 뺀다.
 * - 문구에는 스낵 이름과 시간만 넣는다(건강 정보 없음).
 */
object AlarmPlanner {
    const val ID_PREFIX = "snack-"
    const val DAYS_AHEAD = 14

    fun upcoming(
        settings: AlarmSettings,
        todayKey: String,
        now: Instant,
        loggedToday: Set<SnackSlot>,
        plansFor: (dateKey: String) -> List<SlotPlan>,
        days: Int = DAYS_AHEAD,
    ): List<AlarmRequest> {
        if (!settings.enabled) return emptyList()
        return (0 until days).flatMap { offset ->
            val date = DayKey.plusDays(todayKey, offset.toLong())
            if (DayKey.isoWeekday(date) !in settings.weekdays || settings.isResting(date)) return@flatMap emptyList()
            plansFor(date).mapNotNull { plan ->
                val at = DayKey.instant(date, plan.time)
                if (!at.isAfter(now) || (offset == 0 && plan.slot in loggedToday)) null else request(date, plan, at)
            }
        }
    }

    fun title(slot: SnackSlot, minutes: Int): String = when (slot) {
        SnackSlot.MORNING -> "아침 스낵 운동, ${minutes}분이면 돼요"
        SnackSlot.LUNCH -> "점심 스낵 운동 시간이에요"
        SnackSlot.AFTERNOON -> "오후에 잠깐 몸을 풀어 볼까요?"
    }

    private fun request(date: String, plan: SlotPlan, at: Instant) = AlarmRequest(
        id = "$ID_PREFIX$date-${plan.slot.key}",
        date = date,
        slot = plan.slot,
        fireAt = at,
        title = title(plan.slot, plan.routine.minutes),
        body = "${plan.routine.title} ${plan.routine.minutes}분. ${CardUnlock.WINDOW_MINUTES}분 안에 시작하면 동작 카드가 열려요.",
    )
}
