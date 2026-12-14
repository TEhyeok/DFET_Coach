package kr.co.dfet.coach.domain

import java.time.YearMonth

/**
 * 회원 #7 기록 탭 계산: 달력 칸과 그날 기록 줄. 화면과 무관한 순수 계산이라 iOS `RecordsCalendar.swift`와 같은 규칙을 따른다.
 * 달은 "yyyy-MM", 날짜는 서울 기준 "yyyy-MM-dd" 키로 다룬다.
 */
object RecordsCalendar {
    /** 달력 한 칸. 첫 주 앞과 마지막 주 뒤의 빈칸은 [key]가 null. */
    data class Cell(
        val index: Int,
        val key: String?,
        val day: Int,
        val done: Boolean,
        val isToday: Boolean,
        val isFuture: Boolean,
    )

    /** 그날 기록 한 줄. */
    data class Entry(
        val id: String,
        val log: SnackLog,
        /** 스낵 이름이나 운동 이름. */
        val title: String,
        /** "아침 스낵 · 2분", "라이브러리 · 1분". 건너뛴 기록이면 " · 건너뜀"이 붙는다. */
        val detail: String,
        /** 사진을 보여 줄 운동(스낵이면 첫 동작). */
        val exerciseId: String?,
    ) {
        /** 다 한 기록만 느낌을 남긴다. 문서 ID가 없는 기록(옛 형식)은 고칠 수 없다. */
        val canSetFeeling: Boolean get() = log.completed && log.documentId != null
    }

    /** "2027-03-18" → "2027-03" */
    fun month(dateKey: String): String = dateKey.take(7)

    fun firstDay(month: String): String = "$month-01"

    fun lastDay(month: String): String = YearMonth.parse(month).atEndOfMonth().toString()

    fun plusMonths(month: String, months: Long): String = YearMonth.parse(month).plusMonths(months).toString()

    /** "2027년 3월" */
    fun title(month: String): String {
        val ym = YearMonth.parse(month)
        return "${ym.year}년 ${ym.monthValue}월"
    }

    /** "3월 18일 목요일" */
    fun dayTitle(key: String): String {
        val (_, monthNumber, day) = key.split("-").map { it.toInt() }
        return "${monthNumber}월 ${day}일 ${SnackStats.weekdayLabels[DayKey.isoWeekday(key) - 1]}요일"
    }

    /** 월요일부터 시작하는 달력 칸. 7칸씩 끊어 그리면 된다. */
    fun cells(month: String, todayKey: String, doneDays: Set<String>): List<Cell> {
        val first = firstDay(month)
        val leading = DayKey.isoWeekday(first) - 1
        val count = YearMonth.parse(month).lengthOfMonth()
        val cells = MutableList(leading) { blank(it) }
        for (day in 1..count) {
            val key = DayKey.plusDays(first, day - 1L)
            cells += Cell(cells.size, key, day, key in doneDays, key == todayKey, key > todayKey)
        }
        while (cells.size % 7 != 0) cells += blank(cells.size)
        return cells
    }

    /** 그 달에 마친 스낵·운동 수. */
    fun monthCount(logs: List<SnackLog>, month: String): Int = logs.count { it.completed && it.date.startsWith("$month-") }

    /** 달을 바꿨을 때 고를 날: 오늘이 든 달이면 오늘, 아니면 그 달에 마지막으로 운동한 날, 없으면 1일. */
    fun defaultDay(month: String, todayKey: String, doneDays: Set<String>): String {
        if (this.month(todayKey) == month) return todayKey
        return doneDays.filter { it.startsWith("$month-") && it <= todayKey }.maxOrNull() ?: firstDay(month)
    }

    /** 그날 기록 줄: 시간대 스낵(아침 → 점심 → 오후) 다음에 라이브러리에서 한 운동. */
    fun entries(logs: List<SnackLog>, catalog: List<Exercise>, sessions: List<SnackSession>): List<Entry> {
        val exercises = catalog.associateBy { it.id }
        // sortedBy는 안정 정렬이라 같은 순위(라이브러리 기록끼리)는 들어온 순서를 지킨다.
        return logs.withIndex().sortedBy { it.value.slot?.ordinal ?: SnackSlot.entries.size }.map { (index, log) ->
            val skipped = if (log.completed) "" else " · 건너뜀"
            val id = log.documentId ?: "${log.date}-$index"
            val slot = log.slot
            if (slot != null) {
                val session = sessions.firstOrNull { it.id == log.sessionId }
                val minutes = session?.routine(exercises)?.let { " · ${it.minutes}분" }.orEmpty()
                Entry(
                    id = id,
                    log = log,
                    title = session?.title ?: "${slot.label} 스낵",
                    detail = "${slot.label} 스낵$minutes$skipped",
                    exerciseId = session?.moves?.firstOrNull()?.exerciseId,
                )
            } else {
                val exercise = log.exerciseId?.let { exercises[it] }
                val minutes = exercise?.let { " · ${it.durationMinutes}분" }.orEmpty()
                Entry(id, log, exercise?.title ?: "운동", "라이브러리$minutes$skipped", log.exerciseId)
            }
        }
    }

    private fun blank(index: Int) = Cell(index, key = null, day = 0, done = false, isToday = false, isFuture = false)
}
