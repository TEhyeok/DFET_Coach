package kr.co.dfet.coach.domain

/** 완료 화면의 이번 주·연속 일수. 화면과 무관한 순수 계산이라 iOS `SnackStats.swift`와 같은 규칙을 따른다. */
object SnackStats {
    /** 연속 일수를 셀 때 불러오는 기록 범위: 오늘을 포함한 최근 4주. */
    const val LOOKBACK_DAYS = 28

    val weekdayLabels = listOf("월", "화", "수", "목", "금", "토", "일")

    data class Day(val key: String, val label: String, val done: Boolean, val isToday: Boolean)

    /** 완료한 기록이 하나라도 있는 날(운동 목록에서 한 것도 센다). */
    fun doneDays(logs: List<SnackLog>): Set<String> = logs.filter { it.completed }.map { it.date }.toSet()

    /** 오늘이 든 주의 월요일. */
    fun weekStart(todayKey: String): String = DayKey.plusDays(todayKey, 1L - DayKey.isoWeekday(todayKey))

    /** 오늘이 든 주(월~일) 7칸. */
    fun week(todayKey: String, doneDays: Set<String>): List<Day> = week(weekStart(todayKey), todayKey, doneDays)

    /** [monday]부터 일요일까지 7칸. */
    fun week(monday: String, todayKey: String, doneDays: Set<String>): List<Day> =
        weekdayLabels.mapIndexed { index, label ->
            val key = DayKey.plusDays(monday, index.toLong())
            Day(key, label, key in doneDays, key == todayKey)
        }

    /** 홈 주간 달력의 한 주(월~일). */
    data class Week(val monday: String, val days: List<Day>)

    /** 홈 주간 달력은 이번 주부터 이만큼 앞의 주까지 옆으로 넘겨 본다. */
    const val STRIP_WEEKS = 12

    /**
     * 홈 주간 달력이 넘겨 보는 주들(오래된 주부터 이번 주까지). [firstKey](기록이 시작된 날)가 든 주보다 앞으로는
     * 가지 않고, 많아도 [STRIP_WEEKS]주다.
     */
    fun weeks(todayKey: String, firstKey: String, doneDays: Set<String>): List<Week> {
        val last = weekStart(todayKey)
        var monday = maxOf(weekStart(minOf(firstKey, todayKey)), DayKey.plusDays(last, -7L * (STRIP_WEEKS - 1)))
        val weeks = mutableListOf<Week>()
        while (monday <= last) {
            weeks += Week(monday, week(monday, todayKey, doneDays))
            monday = DayKey.plusDays(monday, 7L)
        }
        return weeks
    }

    /** 이번 주(월요일~오늘)에 마친 스낵·운동 수. */
    fun weekCount(todayKey: String, logs: List<SnackLog>): Int {
        val monday = weekStart(todayKey)
        return logs.count { it.completed && it.date >= monday && it.date <= todayKey }
    }

    /**
     * 연속 일수: 오늘부터 거꾸로, 운동한 날이 끊기지 않고 이어진 날 수.
     * - 오늘 아직 안 했으면 어제부터 센다(오늘은 아직 끝나지 않았다).
     * - 토·일에 쉰 날은 끊긴 것으로 보지 않고 건너뛴다(학교 일정). 주말에 한 날은 센다.
     * - [since]보다 앞선 날은 보지 않는다(불러온 기록 범위).
     */
    fun streak(todayKey: String, doneDays: Set<String>, since: String): Int {
        var count = 0
        var day = if (todayKey in doneDays) todayKey else DayKey.plusDays(todayKey, -1)
        while (day >= since) {
            if (day in doneDays) {
                count += 1
            } else if (DayKey.isoWeekday(day) <= 5) {
                break
            }
            day = DayKey.plusDays(day, -1)
        }
        return count
    }
}
