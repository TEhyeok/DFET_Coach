package kr.co.dfet.coach.domain

/** 오늘 화면에서 한 시간대가 어떤 상태인지. */
enum class SlotStatus(val label: String) {
    DONE("완료"),
    NOW("지금"),
    UPCOMING("예정"),
    MISSED("지나감"),
}

data class SlotState(val plan: SlotPlan, val status: SlotStatus)

/**
 * 오늘 상태 계산. iOS `TodayPlanner.swift`와 같은 규칙을 따른다.
 *
 * - 완료 기록이 있으면 DONE. 운동 목록에서 따로 한 기록(시간대 없음)은 세지 않는다.
 * - 시각이 지난 시간대 중 가장 늦은 시간대가 미완료면 NOW. 그보다 앞선 미완료는 MISSED.
 * - 아직 시각이 안 된 시간대는 UPCOMING.
 * - 지금 할 운동(hero)은 NOW가 있으면 그것, 없으면 다음 UPCOMING.
 */
object TodayPlanner {
    fun states(plans: List<SlotPlan>, logs: List<SnackLog>, now: ClockTime): List<SlotState> {
        val sorted = plans.sortedBy { it.time }
        val doneSlots = logs.filter { it.completed }.mapNotNull { it.slot }.toSet()
        // 가장 최근에 시각이 지난 시간대. 그것을 이미 했으면 '지금' 할 것은 없다.
        val current = sorted.lastOrNull { it.time <= now }?.slot?.takeIf { it !in doneSlots }

        return sorted.map { plan ->
            val status = when {
                plan.slot in doneSlots -> SlotStatus.DONE
                plan.slot == current -> SlotStatus.NOW
                plan.time <= now -> SlotStatus.MISSED
                else -> SlotStatus.UPCOMING
            }
            SlotState(plan, status)
        }
    }

    fun hero(states: List<SlotState>): SlotState? =
        states.firstOrNull { it.status == SlotStatus.NOW } ?: states.firstOrNull { it.status == SlotStatus.UPCOMING }

    fun nextAlarm(states: List<SlotState>, now: ClockTime): SlotPlan? =
        states.map { it.plan }.firstOrNull { it.time > now }
}
