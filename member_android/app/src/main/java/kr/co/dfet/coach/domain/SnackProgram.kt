package kr.co.dfet.coach.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 스낵 운동 편성. 형식은 `contracts/snack/program.schema.json`.
 * 그날 스낵 = days[(그날 − startDate 일수) mod days 개수]. iOS `SnackProgram`과 같다.
 */
@Serializable
data class SnackProgram(
    val id: String,
    val title: String,
    val startDate: String,
    val days: List<Map<SnackSlot, String>>,
) {
    /** 그날이 편성의 몇 번째 날인지(0부터, 끝나면 처음부터 다시). 편성이 비었으면 null. */
    fun dayIndex(dateKey: String): Int? {
        if (days.isEmpty()) return null
        return Math.floorMod(DayKey.daysBetween(startDate, dateKey), days.size.toLong()).toInt()
    }

    /** 편성 전체 주 수(112일이면 16). */
    val weekCount: Int get() = (days.size + 6) / 7

    /** 그날이 편성의 몇 주차인지(1부터). 홈 큰 제목과 분석 '이번 학기'가 같이 쓴다. 편성이 비었으면 null. */
    fun week(dateKey: String): Int? = dayIndex(dateKey)?.let { it / 7 + 1 }

    /** 그날 시간대별 스낵(동작 묶음) ID. */
    fun sessionIds(dateKey: String): Map<SnackSlot, String> = dayIndex(dateKey)?.let(days::get) ?: emptyMap()

    companion object {
        const val ASSET_NAME = "program.json"

        @Serializable
        private data class File(val program: SnackProgram)

        private val json = Json { ignoreUnknownKeys = true }

        fun decode(text: String): SnackProgram = json.decodeFromString<File>(text).program
    }
}

/** 편성 + 이용자 시각 → 그날의 시간대별 스낵. */
object SnackSchedule {
    fun plans(
        dateKey: String,
        program: SnackProgram,
        settings: AlarmSettings,
        catalog: List<Exercise>,
        sessions: List<SnackSession>,
    ): List<SlotPlan> {
        val exercises = catalog.distinctBy { it.id }.associateBy { it.id }
        val byId = sessions.distinctBy { it.id }.associateBy { it.id }
        val ids = program.sessionIds(dateKey)
        return SnackSlot.entries
            .filter { it in settings.slotsOn }
            .mapNotNull { slot ->
                ids[slot]?.let(byId::get)?.routine(exercises)?.let { SlotPlan(slot, settings.time(slot), it) }
            }
            .sortedBy { it.time }
    }
}
