package kr.co.dfet.coach.domain

/**
 * 운동 기록에서 모은 카드, 동작별 내 기록, 분석 숫자를 낸다. 화면과 무관한 순수 계산이라
 * iOS `SnackInsights.swift`와 같은 규칙을 따른다. 건너뛴 기록(`completed == false`)은 세지 않는다.
 */
object SnackInsights {
    /** 이번 주 스낵 목표: 평일마다 세 번. */
    const val WEEKLY_TARGET = 15

    /** 동작별 최근 느낌은 이만큼까지. */
    const val RECENT_FEELING_LIMIT = 5

    /** 시간대별 완료율을 보는 기간: 어제까지 최근 14일(평일 10일). */
    const val RATE_WINDOW_DAYS = 14

    /** 분석 '최근 14일' 그래프와 하루 평균을 보는 기간: 오늘을 포함한 최근 14일. */
    const val CHART_DAYS = 14

    /** 기록 전체(보관함·분석)를 읽기 시작하는 날. 회원 앱은 2026년 12월부터 기록을 쌓았다. */
    const val HISTORY_START = "2026-12-01"

    /** 동작 하나의 내 기록. [recentFeelings]는 새것부터 최대 [RECENT_FEELING_LIMIT]개이고, 스낵 기록의 느낌은 그 스낵 전체에 대한 느낌이다. */
    data class MoveRecord(val firstDate: String, val lastDate: String, val count: Int, val recentFeelings: List<Feeling>)

    /** 그날 마친 시간대 스낵 수. */
    data class DayCount(val date: String, val count: Int)

    /** 시간대 하나의 완료율: 기간 안 평일([days]) 중 그 시간대 스낵을 마친 날([done]). */
    data class SlotRate(val done: Int, val days: Int) {
        /** 반올림한 백분율. 셀 날이 없으면 0. */
        val percent: Int get() = if (days == 0) 0 else Math.round(done * 100.0 / days).toInt()
    }

    /** 마친 기록 하나에 든 동작: 운동 목록 기록은 그 운동, 시간대 스낵은 그 스낵의 동작(같은 동작은 한 번). */
    fun exerciseIds(log: SnackLog, sessions: Map<String, SnackSession>): List<String> {
        log.exerciseId?.let { return listOf(it) }
        val session = log.sessionId?.let { sessions[it] } ?: return emptyList()
        return session.moves.map { it.exerciseId }.distinct()
    }

    /** 오래된 것부터. 같은 날은 아침·점심·오후, 시간대 없는 운동 목록 기록은 그 뒤(같으면 받은 순서). */
    fun chronological(logs: List<SnackLog>): List<SnackLog> =
        logs.sortedWith(compareBy<SnackLog> { it.date }.thenBy { it.slot?.ordinal ?: SnackSlot.entries.size })

    /** 동작별 내 기록(키: 운동 ID). 한 번이라도 마친 동작만 들어 있다. */
    fun moveRecords(logs: List<SnackLog>, sessions: List<SnackSession>): Map<String, MoveRecord> {
        val byId = sessions.distinctBy { it.id }.associateBy { it.id }
        val records = mutableMapOf<String, MoveRecord>()
        for (log in chronological(logs.filter { it.completed })) {
            for (id in exerciseIds(log, byId)) {
                val old = records[id]
                val feelings = listOfNotNull(log.feeling) + (old?.recentFeelings ?: emptyList())
                records[id] = MoveRecord(
                    firstDate = old?.firstDate ?: log.date,
                    lastDate = log.date,
                    count = (old?.count ?: 0) + 1,
                    recentFeelings = feelings.take(RECENT_FEELING_LIMIT),
                )
            }
        }
        return records
    }

    /** 모은 카드: 목록 순서대로, 기록이 있는 운동. 목록에서 빠진 운동의 기록은 세지 않는다. */
    fun collected(records: Map<String, MoveRecord>, catalog: List<Exercise>): List<Exercise> =
        catalog.filter { it.id in records }

    /** 모은 카드: 카드를 연 기록([SnackLog.opensCards])에 든 운동, 목록 순서대로. 늦게 한 시간대 스낵은 기록만 남고 카드를 열지 않는다(이슈 #216). */
    fun collected(logs: List<SnackLog>, sessions: List<SnackSession>, catalog: List<Exercise>): List<Exercise> =
        collected(moveRecords(logs.filter { it.opensCards }, sessions), catalog)

    /**
     * 이번 스낵으로 처음 여는 카드(이슈 #207): 이 스낵 동작 가운데 카드를 연 기록([SnackLog.opensCards])에 없던 동작을
     * 스낵 순서대로 한 번씩. [before]는 이번 기록을 저장하기 전에 읽은 기록이라, 같은 날 같은 시간대를 다시 하면 새 카드가 없다.
     */
    fun newCards(moveIds: List<String>, before: List<SnackLog>, sessions: List<SnackSession>): List<String> {
        val opened = moveRecords(before.filter { it.opensCards }, sessions)
        return moveIds.distinct().filter { it !in opened }
    }

    /** 보관함 '어려웠던 동작': 가장 최근에 남긴 느낌이 '어려워요'인 동작(목록 순서). */
    fun hardMoves(records: Map<String, MoveRecord>, catalog: List<Exercise>): List<Exercise> =
        catalog.filter { records[it.id]?.recentFeelings?.firstOrNull() == Feeling.HARD }

    /**
     * 기록 하나의 움직인 시간(초): 시간대 스낵은 플레이어와 같은 길이(동작 초 + 동작 사이 쉬는 초),
     * 운동 목록 기록은 그 운동 길이. 실제 걸린 시간은 남기지 않아 계획된 길이다. 모르는 스낵·운동은 0.
     */
    fun movedSeconds(log: SnackLog, sessions: Map<String, SnackSession>, exercises: Map<String, Exercise>): Int {
        log.exerciseId?.let { return exercises[it]?.durationSeconds ?: 0 }
        return log.sessionId?.let { sessions[it] }?.routine(exercises)?.totalSeconds ?: 0
    }

    /** 마친 기록 전체의 움직인 시간(초). */
    fun totalMovedSeconds(logs: List<SnackLog>, sessions: List<SnackSession>, catalog: List<Exercise>): Int {
        val byId = sessions.distinctBy { it.id }.associateBy { it.id }
        val exercises = catalog.distinctBy { it.id }.associateBy { it.id }
        return logs.filter { it.completed }.sumOf { movedSeconds(it, byId, exercises) }
    }

    /**
     * 오늘을 포함한 최근 [days]일의 하루 평균 움직인 시간(초, 반올림). 첫 기록 날보다 앞선 날은 나누는 날에서 빼요
     * (막 시작한 사람의 평균이 낮게 나오지 않게). 주말도 하루로 센다. 기록이 없으면 0.
     */
    fun averageMovedSeconds(
        todayKey: String,
        days: Int,
        logs: List<SnackLog>,
        sessions: List<SnackSession>,
        catalog: List<Exercise>,
    ): Int {
        val first = logs.minOfOrNull { it.date }?.takeIf { it <= todayKey } ?: return 0
        val start = maxOf(first, DayKey.plusDays(todayKey, -(days - 1L)))
        val span = DayKey.daysBetween(start, todayKey) + 1
        val total = totalMovedSeconds(logs.filter { it.date >= start && it.date <= todayKey }, sessions, catalog)
        return Math.round(total.toDouble() / span).toInt()
    }

    /** 분석의 시간 글자: "2시간 14분", "6분 26초", "45초". 한 시간이 넘으면 초는 뺀다. 0은 "0분". */
    fun durationText(seconds: Int): String {
        val hours = seconds / 3600
        val minutes = seconds % 3600 / 60
        val rest = seconds % 60
        return when {
            hours > 0 -> if (minutes == 0) "${hours}시간" else "${hours}시간 ${minutes}분"
            minutes == 0 && rest > 0 -> "${rest}초"
            rest == 0 -> "${minutes}분"
            else -> "${minutes}분 ${rest}초"
        }
    }

    /** 이번 주 월~금에 마친 시간대 스낵 수. 운동 목록 기록과 주말은 빼요(목표 15 = 평일 3번). */
    fun weekSnackCount(todayKey: String, logs: List<SnackLog>): Int {
        val monday = SnackStats.weekStart(todayKey)
        val last = minOf(DayKey.plusDays(monday, 4), todayKey)
        return logs.count { it.completed && it.slot != null && it.date >= monday && it.date <= last }
    }

    /** 오늘까지 최근 [days]일, 날짜별 마친 시간대 스낵 수(오래된 날부터). */
    fun dailySnackCounts(todayKey: String, days: Int, logs: List<SnackLog>): List<DayCount> =
        (days - 1 downTo 0).map { back ->
            val date = DayKey.plusDays(todayKey, -back.toLong())
            DayCount(date, logs.count { it.completed && it.slot != null && it.date == date })
        }

    /**
     * 시간대별 완료율. 기간은 어제까지 최근 [RATE_WINDOW_DAYS]일의 평일이되, 첫 기록 날보다 앞은 빼요.
     * 오늘은 아직 끝나지 않아 넣지 않는다. 셀 날이 없으면 모두 0/0.
     */
    fun slotRates(todayKey: String, logs: List<SnackLog>): Map<SnackSlot, SlotRate> {
        val end = DayKey.plusDays(todayKey, -1)
        val weekdays = mutableSetOf<String>()
        logs.minOfOrNull { it.date }?.let { first ->
            var day = maxOf(first, DayKey.plusDays(todayKey, -RATE_WINDOW_DAYS.toLong()))
            while (day <= end) {
                if (DayKey.isoWeekday(day) <= 5) weekdays += day
                day = DayKey.plusDays(day, 1)
            }
        }
        return SnackSlot.entries.associateWith { slot ->
            val done = logs.filter { it.completed && it.slot == slot && it.date in weekdays }.map { it.date }.toSet()
            SlotRate(done.size, weekdays.size)
        }
    }

    /** 부위별 한 횟수: 동작별 한 횟수를 그 동작의 부위로 묶은 합. 다섯 부위가 모두 들어 있다(0 포함). */
    fun bodyPartCounts(records: Map<String, MoveRecord>, catalog: List<Exercise>): Map<BodyPart, Int> {
        val counts = BodyPart.entries.associateWith { 0 }.toMutableMap()
        for (exercise in catalog) {
            counts[exercise.bodyPart] = counts.getValue(exercise.bodyPart) + (records[exercise.id]?.count ?: 0)
        }
        return counts
    }
}
