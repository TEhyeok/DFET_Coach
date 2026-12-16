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
 * 시간대 스낵이 동작 카드를 여는 때: 그 시간대 알림 시각(회원이 고른 시각)부터 30분 안에 시작해 끝까지 하면 연다.
 * 알림을 눌러도, 앱에서 시작해도, 알림을 끈 회원도 같다. 늦게 하면 기록만 남는다(CHJ 2026-12-16 "정해진 시간에
 * 알람으로 들어와서 운동해야만 카드 해금 되는 구조로", 이슈 #216). iOS `CardUnlock`과 같다.
 */
object CardUnlock {
    const val WINDOW_MINUTES = 30

    /** 시간 창 끝(알림 시각 + 30분). 이 시각부터는 늦은 것이다. */
    fun deadline(time: ClockTime): ClockTime {
        val minutes = (time.minutesOfDay + WINDOW_MINUTES) % (24 * 60)
        return ClockTime(minutes / 60, minutes % 60)
    }

    /** [dateKey] 날 [time] 시간대 스낵을 [startDateKey] 날 [start]에 시작했을 때 제시간인지. */
    fun isOnTime(dateKey: String, time: ClockTime, startDateKey: String, start: ClockTime): Boolean {
        val late = start.minutesOfDay - time.minutesOfDay
        return dateKey == startDateKey && late >= 0 && late < WINDOW_MINUTES
    }

    /** 아직 카드를 열지 않은 홈 카드: "12:30~13:00에 시작해 끝까지 하면 동작 카드가 공개돼요." */
    fun hint(time: ClockTime): String = "${time.text}~${deadline(time).text}에 시작해 끝까지 하면 동작 카드가 공개돼요."

    /** 늦게 끝낸 시간대(홈 카드와 완료 화면). */
    val LATE_TEXT = "알림 시각 ${WINDOW_MINUTES}분 안에 시작하지 않아 기록만 남았어요."
}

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
        val week = program.week(dateKey) ?: return null
        return "${week}주차 ${SnackStats.weekdayLabels[DayKey.isoWeekday(dateKey) - 1]}요일"
    }
}
