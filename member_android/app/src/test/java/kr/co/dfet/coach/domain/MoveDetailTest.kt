package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 동작 상세의 코드·팩 줄, 처방 한 줄, 처음 고를 단계, 내 기록판 날짜 글. iOS `MoveDetailTests`와 같은 경우를 검사한다. */
class MoveDetailTest {
    private val catalog = Fixtures.exercises
    private val plain = Exercise("plain", "이름", 90, BodyPart.BACK, Difficulty.EASY)

    private fun move(id: String) = catalog.first { it.id == id }

    @Test
    fun packLineAndPrescription() {
        assertEquals("M02 · 몸 깨우기", MoveDetail.packLine(move("shoulder-roll")))
        assertEquals("1분 · 목·어깨 · 쉬움 · 준비물 없음", MoveDetail.prescription(move("shoulder-roll")))
        assertEquals("L01 · 하체 근력", MoveDetail.packLine(move("chair-squat")))
        assertEquals("2분 · 하체 · 보통 · 의자 필요", MoveDetail.prescription(move("chair-squat")))
        // 코드도 준비물 표시도 없으면 그 칸을 뺀다.
        assertNull(MoveDetail.packLine(plain))
        assertEquals("2분 · 허리·몸통 · 쉬움", MoveDetail.prescription(plain))
        // 상황 표시는 '준비물 없음'을 뺀 나머지.
        assertEquals("자리에서 · 조용히", MoveDetail.situation(move("shoulder-roll")))
        assertEquals("조용히", MoveDetail.situation(move("chair-squat")))
        assertNull(MoveDetail.situation(plain))
    }

    @Test
    fun plannedLevelTakesTheEarlierSlotAndStartLevelFallsBackToOne() {
        val roll = move("shoulder-roll")
        val squat = move("chair-squat")
        val morning = SlotPlan(SnackSlot.MORNING, ClockTime(9, 0), Routine("a", "아침", 10, listOf(Routine.Move(roll, 30, 3))))
        val lunch = SlotPlan(
            SnackSlot.LUNCH,
            ClockTime(12, 30),
            Routine("b", "점심", 10, listOf(Routine.Move(roll, 30, 2), Routine.Move(squat, 40))),
        )
        val levels = MoveDetail.plannedLevels(listOf(morning, lunch))
        // 단계가 없는 동작은 빠진다.
        assertEquals(mapOf("shoulder-roll" to 3), levels)
        assertEquals(3, MoveDetail.startLevel(roll, levels[roll.id]))
        assertEquals(1, MoveDetail.startLevel(squat, levels[squat.id]))
        assertEquals(3, MoveDetail.startLevel(squat, 7))
        assertNull(MoveDetail.startLevel(plain, 2))
    }

    @Test
    fun recordDayTexts() {
        assertEquals("3월 5일", MoveDetail.dayText("2027-03-05", "2027-03-18"))
        assertEquals("2026년 12월 3일", MoveDetail.dayText("2026-12-03", "2027-03-18"))
        assertEquals("오늘", MoveDetail.agoText("2027-03-18", "2027-03-18"))
        assertEquals("어제", MoveDetail.agoText("2027-03-17", "2027-03-18"))
        assertEquals("20일 전", MoveDetail.agoText("2027-02-26", "2027-03-18"))
    }
}
