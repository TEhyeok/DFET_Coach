package kr.co.dfet.coach.domain

import java.time.Instant

/** 데이터 출처를 감춘다. PR 1은 미리보기 데이터, PR 4에서 Firestore 구현을 붙인다. */
interface SnackRepository {
    suspend fun todayPlans(at: Instant): List<SlotPlan>
    suspend fun logs(at: Instant): List<SnackLog>
    suspend fun exercises(): List<Exercise>
}

/** 화면 확인용 가짜 데이터. 숫자와 이름은 와이어프레임의 자리 표시 값이다. */
class PreviewSnackRepository(
    private val completedSlots: Set<SnackSlot> = setOf(SnackSlot.MORNING),
) : SnackRepository {

    override suspend fun todayPlans(at: Instant): List<SlotPlan> = listOf(
        SlotPlan(SnackSlot.MORNING, ClockTime(9, 0), SAMPLE_EXERCISES[0]),
        SlotPlan(SnackSlot.LUNCH, ClockTime(12, 30), SAMPLE_EXERCISES[1]),
        SlotPlan(SnackSlot.AFTERNOON, ClockTime(16, 0), SAMPLE_EXERCISES[2]),
    )

    override suspend fun logs(at: Instant): List<SnackLog> {
        val day = DayKey.of(at)
        return todayPlans(at).filter { it.slot in completedSlots }
            .map { SnackLog(day, it.slot, it.exercise.id, completed = true) }
    }

    override suspend fun exercises(): List<Exercise> = SAMPLE_EXERCISES

    companion object {
        val SAMPLE_EXERCISES = listOf(
            Exercise("neck-shoulder-stretch", "목·어깨 스트레칭", 180, "상체", Difficulty.EASY),
            Exercise("chair-squat", "의자 스쿼트", 180, "하체", Difficulty.NORMAL, equipment = "의자 필요"),
            Exercise("march-in-place", "제자리 걷기", 240, "전신", Difficulty.EASY),
        )
    }
}
