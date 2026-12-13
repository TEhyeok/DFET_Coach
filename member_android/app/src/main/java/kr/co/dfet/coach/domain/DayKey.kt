package kr.co.dfet.coach.domain

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 날짜 키 "yyyy-MM-dd"(서울 시간). 기록 문서 ID와 딥링크에 쓴다. */
object DayKey {
    val zone: ZoneId = ZoneId.of("Asia/Seoul")
    private val keyFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val titleFormat = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
    private val pattern = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun of(instant: Instant): String = instant.atZone(zone).format(keyFormat)

    fun title(instant: Instant): String = instant.atZone(zone).format(titleFormat)

    fun clock(instant: Instant): ClockTime {
        val t: ZonedDateTime = instant.atZone(zone)
        return ClockTime(t.hour, t.minute)
    }

    fun isValid(text: String): Boolean = pattern.matches(text)
}
