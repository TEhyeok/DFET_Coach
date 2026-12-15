package kr.co.dfet.coach.domain

/** 동작 상세에 보이는 값: 코드·팩 줄, 처방 한 줄, 처음 고를 단계, 내 기록판의 날짜 글. iOS `MoveDetail`과 같다. */
object MoveDetail {
    /** "S07 · 스트레칭". 코드도 팩도 없으면 null. */
    fun packLine(exercise: Exercise): String? =
        listOfNotNull(exercise.code, ExercisePack.of(exercise)?.title).takeIf { it.isNotEmpty() }?.joinToString(" · ")

    /** 처방 한 줄 "1분 · 목·어깨 · 쉬움 · 준비물 없음". 준비물도 '준비물 없음' 표시도 없으면 마지막 칸은 뺀다. */
    fun prescription(exercise: Exercise): String {
        val gear = exercise.equipment ?: ExerciseTag.NO_EQUIPMENT.label.takeIf { ExerciseTag.NO_EQUIPMENT in exercise.tags }
        return listOfNotNull("${exercise.durationMinutes}분", exercise.bodyPart.label, exercise.difficulty.label, gear)
            .joinToString(" · ")
    }

    /** 상황 표시 한 줄 "자리에서 · 조용히". '준비물 없음'은 처방 한 줄에 있어 뺀다. 표시가 없으면 null. */
    fun situation(exercise: Exercise): String? =
        exercise.tags.filter { it != ExerciseTag.NO_EQUIPMENT }.map { it.label }.takeIf { it.isNotEmpty() }?.joinToString(" · ")

    /** 오늘 스낵(같은 주에는 날마다 같은 스낵)에서 동작마다 하는 단계. 여러 시간대에 있으면 먼저 오는 시간대의 단계. */
    fun plannedLevels(plans: List<SlotPlan>): Map<String, Int> {
        val levels = mutableMapOf<String, Int>()
        for (move in plans.flatMap { it.routine.moves }) {
            val level = move.level ?: continue
            if (move.exercise.id !in levels) levels[move.exercise.id] = level
        }
        return levels
    }

    /** 상세를 열 때 고를 단계: 이번 주 스낵의 단계, 없으면 1단계. 단계 설명이 없는 동작은 null. */
    fun startLevel(exercise: Exercise, planned: Int?): Int? =
        if (exercise.levels.isEmpty()) null else (planned ?: 1).coerceIn(1, exercise.levels.size)

    /** 처음 한 날 "12월 3일". 올해가 아니면 "2026년 12월 3일". */
    fun dayText(date: String, today: String): String {
        val parts = date.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size != 3) return date
        val monthDay = "${parts[1]}월 ${parts[2]}일"
        return if (date.take(4) == today.take(4)) monthDay else "${parts[0]}년 $monthDay"
    }

    /** 마지막 한 날 "오늘", "어제", "3일 전". */
    fun agoText(date: String, today: String): String {
        val days = DayKey.daysBetween(date, today)
        return when {
            days <= 0 -> "오늘"
            days == 1L -> "어제"
            else -> "${days}일 전"
        }
    }
}
