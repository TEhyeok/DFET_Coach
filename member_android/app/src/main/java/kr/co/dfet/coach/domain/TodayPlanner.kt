package kr.co.dfet.coach.domain

/** 오늘 화면에서 한 시간대가 어떤 상태인지. */
enum class SlotStatus(val label: String) {
    DONE("완료"),
    NOW("지금"),
    UPCOMING("예정"),
    MISSED("지나감"),
}

data class SlotState(val plan: SlotPlan, val status: SlotStatus)

/** 홈 위 큰 인사말 두 줄. 둘째 줄의 [highlight]만 라임색이다. */
data class HomeGreeting(val title: String, val highlight: String, val rest: String)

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

    /** 홈 인사말: 지금 할 스낵 → 다음 스낵 → 오늘 다 함 → 오늘 스낵 없음. */
    fun greeting(states: List<SlotState>): HomeGreeting {
        val hero = hero(states)
        if (hero != null) {
            val plan = hero.plan
            val title = if (hero.status == SlotStatus.NOW) {
                "${plan.slot.label} 스낵 시간이에요"
            } else {
                "${plan.slot.label} 스낵은 ${plan.time.text}에 해요"
            }
            return HomeGreeting(title, "${plan.routine.minutes}분", "만 움직여요")
        }
        if (states.isEmpty()) return HomeGreeting("오늘 정해진 스낵이 없어요", "라이브러리", "에서 골라 봐요")
        val done = states.count { it.status == SlotStatus.DONE }
        return HomeGreeting("오늘 스낵을 마쳤어요", "${done}번", " 움직였어요")
    }

    /** 오늘의 스낵 카드 위 "오늘의 스낵 · 2/3": 오늘 시간대 중 몇 번째인지. */
    fun heroCaption(states: List<SlotState>): String? {
        val hero = hero(states) ?: return null
        return "오늘의 스낵 · ${states.indexOf(hero) + 1}/${states.size}"
    }
}
