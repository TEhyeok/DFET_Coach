package kr.co.dfet.coach.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 회원 #8 운동 알림 설정. 처음에는 꺼져 있고(옵트인), 이용자가 켜야 알림이 온다.
 * 휴대폰마다 알림을 따로 예약하므로 기기에만 저장한다(가입 때 고른 값만 가입 정보 `alarmOptIn`에 남는다).
 * iOS `AlarmSettings`와 같다.
 */
@Serializable
data class AlarmSettings(
    val enabled: Boolean = false,
    val times: Map<SnackSlot, ClockTime> = DEFAULT_TIMES,
    val slotsOn: Set<SnackSlot> = SnackSlot.entries.toSet(),
    /** 1(월) ~ 7(일). 기본은 평일. */
    val weekdays: Set<Int> = setOf(1, 2, 3, 4, 5),
    /** '오늘은 쉬기'를 켠 날(서울 날짜 키). 그날 남은 알림만 보내지 않는다. */
    val restDate: String? = null,
) {
    fun time(slot: SnackSlot): ClockTime = times[slot] ?: DEFAULT_TIMES.getValue(slot)

    fun isResting(dateKey: String): Boolean = restDate == dateKey

    /** 내 정보 '운동 알림' 줄의 짧은 상태: 꺼져 있으면 '꺼짐', 켜져 있으면 켠 시간대('아침·점심·오후 켬'). iOS `summary`와 같다. */
    val summary: String
        get() {
            val on = SnackSlot.entries.filter { it in slotsOn }
            return if (!enabled || on.isEmpty()) "꺼짐" else on.joinToString("·") { it.label } + " 켬"
        }

    companion object {
        val DEFAULT_TIMES = mapOf(
            SnackSlot.MORNING to ClockTime(9, 0),
            SnackSlot.LUNCH to ClockTime(12, 30),
            SnackSlot.AFTERNOON to ClockTime(16, 0),
        )

        private val json = Json { ignoreUnknownKeys = true }

        fun encode(settings: AlarmSettings): String = json.encodeToString(serializer(), settings)

        fun decode(text: String?): AlarmSettings =
            text?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() } ?: AlarmSettings()
    }
}

/** 알림 설정을 기기에 저장한다. 앱에서는 SharedPreferences, 테스트에서는 메모리. */
interface AlarmSettingsStore {
    fun load(): AlarmSettings
    fun save(settings: AlarmSettings)
}

class InMemoryAlarmSettingsStore(private var value: AlarmSettings = AlarmSettings()) : AlarmSettingsStore {
    override fun load(): AlarmSettings = value
    override fun save(settings: AlarmSettings) {
        value = settings
    }
}
