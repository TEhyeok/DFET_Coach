package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** iOS `DeepLinkTests.swift`와 같은 경우를 검사한다. */
class DeepLinkTest {
    @Test
    fun parsesPlayerLink() {
        assertEquals(
            DeepLink.Player("2027-03-18", SnackSlot.LUNCH),
            DeepLink.parse("dfet://player?date=2027-03-18&slot=lunch"),
        )
    }

    @Test
    fun roundTrip() {
        val link = DeepLink.Player("2027-03-18", SnackSlot.AFTERNOON)
        assertEquals(link, DeepLink.parse(link.toUri()))
    }

    @Test
    fun rejectsBadInput() {
        listOf(
            "https://player?date=2027-03-18&slot=lunch",
            "dfet://other?date=2027-03-18&slot=lunch",
            "dfet://player?date=2027-3-18&slot=lunch",
            "dfet://player?date=2027-03-18&slot=night",
            "dfet://player?slot=lunch",
            "not a uri",
            null,
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun dayKeyUsesSeoulTime() {
        // 2027-03-17 15:30 UTC = 2027-03-18 00:30 KST
        val at = Instant.ofEpochSecond(1_805_297_400)
        assertEquals("2027-03-18", DayKey.of(at))
        assertEquals(ClockTime(0, 30), DayKey.clock(at))
        assertEquals("3월 18일 목요일", DayKey.title(at))
    }
}
