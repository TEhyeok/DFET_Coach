package kr.co.dfet.coach.domain

/** 하루 세 번의 스낵 운동 시간대. [key]는 iOS·Firestore와 같은 저장 값이다. */
enum class SnackSlot(val key: String, val label: String) {
    MORNING("morning", "아침"),
    LUNCH("lunch", "점심"),
    AFTERNOON("afternoon", "오후");

    companion object {
        fun fromKey(key: String?): SnackSlot? = entries.firstOrNull { it.key == key }
    }
}

enum class Difficulty(val key: String, val label: String) {
    EASY("easy", "쉬움"),
    NORMAL("normal", "보통"),
    HARD("hard", "어려움"),
}

/** 운동 하나. 영상은 아직 없어서 [videoUrl]이 비어 있을 수 있다(자리 표시 화면을 보여 준다). */
data class Exercise(
    val id: String,
    val title: String,
    val durationSeconds: Int,
    val bodyPart: String,
    val difficulty: Difficulty,
    val equipment: String? = null,
    val videoUrl: String? = null,
) {
    val durationMinutes: Int get() = maxOf(1, Math.round(durationSeconds / 60.0).toInt())

    /** "3분 · 하체 · 보통 · 의자 필요" */
    val summary: String
        get() = listOfNotNull("${durationMinutes}분", bodyPart, difficulty.label, equipment).joinToString(" · ")
}

/** 하루 중 시각(시·분). */
data class ClockTime(val hour: Int, val minute: Int) : Comparable<ClockTime> {
    val minutesOfDay: Int get() = hour * 60 + minute

    /** "12:30" */
    val text: String get() = "%02d:%02d".format(hour, minute)

    override fun compareTo(other: ClockTime): Int = minutesOfDay.compareTo(other.minutesOfDay)
}

/** 오늘 한 시간대의 편성: 언제, 어떤 운동. */
data class SlotPlan(val slot: SnackSlot, val time: ClockTime, val exercise: Exercise)

/** 날짜(yyyy-MM-dd)와 시간대 하나에 대한 실천 기록. */
data class SnackLog(val date: String, val slot: SnackSlot, val exerciseId: String, val completed: Boolean)
