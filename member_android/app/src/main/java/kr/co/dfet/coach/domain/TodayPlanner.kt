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

    /** 오늘 남은 다음 알림: 시각이 안 됐고 아직 안 한 시간대. 미리 한 시간대는 [AlarmPlanner]가 알림을 빼므로 건너뛴다. */
    fun nextAlarm(states: List<SlotState>, now: ClockTime): SlotPlan? =
        states.firstOrNull { it.plan.time > now && it.status != SlotStatus.DONE }?.plan

    /** 홈 스낵 카드에서 처음 보여 줄 시간대: 지금 할 것 → 다음 것 → 마지막 카드. */
    fun focusSlot(states: List<SlotState>): SnackSlot? = hero(states)?.plan?.slot ?: states.lastOrNull()?.plan?.slot

    /** 홈 큰 제목 "6주차 화요일": 편성에서 몇 주차인지와 요일. */
    fun programTitle(dateKey: String, program: SnackProgram): String? {
        val index = program.dayIndex(dateKey) ?: return null
        return "${index / 7 + 1}주차 ${SnackStats.weekdayLabels[DayKey.isoWeekday(dateKey) - 1]}요일"
    }

    /** 홈 스낵 카드의 한 줄 안내(시작 버튼 위). */
    fun cardLine(state: SlotState): String = when (state.status) {
        SlotStatus.DONE -> "오늘 이 스낵은 했어요."
        SlotStatus.NOW -> "지금 할 시간이에요."
        SlotStatus.UPCOMING -> "${state.plan.time.text}에 할 스낵이에요."
        SlotStatus.MISSED -> "시간이 지났지만 지금 해도 돼요."
    }
}
