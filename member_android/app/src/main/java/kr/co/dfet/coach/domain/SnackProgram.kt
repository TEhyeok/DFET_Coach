package kr.co.dfet.coach.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 스낵 운동 편성. 형식은 `contracts/snack/program.schema.json`.
 * 그날 운동 = days[(그날 − startDate 일수) mod days 개수]. iOS `SnackProgram`과 같다.
 */
@Serializable
data class SnackProgram(
    val id: String,
    val title: String,
    val startDate: String,
    val days: List<Map<SnackSlot, String>>,
) {
    /** 그날 시간대별 운동 ID. */
    fun exerciseIds(dateKey: String): Map<SnackSlot, String> {
        if (days.isEmpty()) return emptyMap()
        val index = Math.floorMod(DayKey.daysBetween(startDate, dateKey), days.size.toLong()).toInt()
        return days[index]
    }

    companion object {
        const val ASSET_NAME = "program.json"

        @Serializable
        private data class File(val program: SnackProgram)

        private val json = Json { ignoreUnknownKeys = true }

        fun decode(text: String): SnackProgram = json.decodeFromString<File>(text).program
    }
}

/** 편성 + 이용자 시각 → 그날의 시간대별 운동. */
object SnackSchedule {
    fun plans(dateKey: String, program: SnackProgram, settings: AlarmSettings, catalog: List<Exercise>): List<SlotPlan> {
        val byId = catalog.associateBy { it.id }
        val ids = program.exerciseIds(dateKey)
        return SnackSlot.entries
            .filter { it in settings.slotsOn }
            .mapNotNull { slot -> ids[slot]?.let(byId::get)?.let { SlotPlan(slot, settings.time(slot), it) } }
            .sortedBy { it.time }
    }
}
