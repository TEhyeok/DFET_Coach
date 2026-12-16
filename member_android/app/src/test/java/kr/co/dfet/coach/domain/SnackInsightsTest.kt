package kr.co.dfet.coach.domain

import kr.co.dfet.coach.domain.SnackInsights.DayCount
import kr.co.dfet.coach.domain.SnackInsights.MoveRecord
import kr.co.dfet.coach.domain.SnackInsights.SlotRate
import org.junit.Assert.assertEquals
import org.junit.Test

/** iOS `SnackInsightsTests`와 같은 경우를 검사한다. 2027-03-18은 목요일이다. */
class SnackInsightsTest {
    private val catalog = listOf(
        Exercise("neck", "목 늘리기", 60, BodyPart.NECK_SHOULDER, Difficulty.EASY),
        Exercise("squat", "스쿼트", 120, BodyPart.LOWER_BODY, Difficulty.NORMAL),
        Exercise("stretch", "다리 늘리기", 60, BodyPart.LOWER_BODY, Difficulty.EASY),
        Exercise("breath", "호흡", 120, BodyPart.FULL_BODY, Difficulty.EASY),
    )

    // s-a: 목 30초, 스쿼트 40초, 목 30초(같은 동작 두 번), 동작 사이 15초 → 130초
    // s-b: 다리 늘리기 60초, 호흡 60초, 동작 사이 20초 → 140초
    private val sessions = listOf(
        SnackSession("s-a", "A", 15, listOf(SnackSession.Move("neck", 30), SnackSession.Move("squat", 40), SnackSession.Move("neck", 30))),
        SnackSession("s-b", "B", 20, listOf(SnackSession.Move("stretch", 60), SnackSession.Move("breath", 60))),
    )

    private fun snack(date: String, slot: SnackSlot, session: String, feeling: Feeling? = null, completed: Boolean = true) =
        SnackLog(date, slot, sessionId = session, completed = completed, feeling = feeling)

    private fun library(date: String, exercise: String, feeling: Feeling? = null) =
        SnackLog(date, null, exerciseId = exercise, completed = true, feeling = feeling, source = SnackLog.Source.LIBRARY, entryId = "$date-$exercise")

    // 받은 순서를 섞어 둔다: 날짜·시간대 순으로 다시 놓는지 본다.
    private val logs = listOf(
        library("2027-03-16", "neck", Feeling.HARD), // 같은 날 점심 스낵보다 뒤
        snack("2027-03-16", SnackSlot.LUNCH, "s-a", Feeling.EASY),
        snack("2027-03-04", SnackSlot.LUNCH, "s-b"),
        snack("2027-03-15", SnackSlot.MORNING, "s-a", Feeling.OKAY),
        snack("2027-03-04", SnackSlot.MORNING, "s-a", Feeling.EASY),
        snack("2027-03-15", SnackSlot.AFTERNOON, "s-b", Feeling.HARD),
        snack("2027-03-10", SnackSlot.MORNING, "s-a", completed = false), // 건너뜀: 세지 않는다
        library("2027-03-09", "squat", Feeling.HARD),
        library("2027-03-17", "gone"), // 목록에 없는 운동
    )

    @Test
    fun moveRecordsCountEachMoveOncePerLogInDateOrder() {
        val records = SnackInsights.moveRecords(logs, sessions)
        assertEquals(
            mapOf(
                "neck" to MoveRecord("2027-03-04", "2027-03-16", 4, listOf(Feeling.HARD, Feeling.EASY, Feeling.OKAY, Feeling.EASY)),
                "squat" to MoveRecord("2027-03-04", "2027-03-16", 4, listOf(Feeling.EASY, Feeling.OKAY, Feeling.HARD, Feeling.EASY)),
                "stretch" to MoveRecord("2027-03-04", "2027-03-15", 2, listOf(Feeling.HARD)),
                "breath" to MoveRecord("2027-03-04", "2027-03-15", 2, listOf(Feeling.HARD)),
                "gone" to MoveRecord("2027-03-17", "2027-03-17", 1, emptyList()),
            ),
            records,
        )
        // 모은 카드는 목록에 있는 운동만, 목록 순서대로.
        assertEquals(listOf("neck", "squat", "stretch", "breath"), SnackInsights.collected(records, catalog).map { it.id })
        assertEquals(
            mapOf(BodyPart.NECK_SHOULDER to 4, BodyPart.BACK to 0, BodyPart.LOWER_BODY to 6, BodyPart.UPPER_BODY to 0, BodyPart.FULL_BODY to 2),
            SnackInsights.bodyPartCounts(records, catalog),
        )
    }

    @Test
    fun recentFeelingsKeepTheNewestFive() {
        val feelings = listOf(Feeling.EASY, Feeling.OKAY, Feeling.HARD, Feeling.EASY, Feeling.OKAY, Feeling.HARD, Feeling.EASY)
        val week = feelings.mapIndexed { index, feeling -> library("2027-03-0${index + 1}", "neck", feeling) }
        assertEquals(
            MoveRecord("2027-03-01", "2027-03-07", 7, listOf(Feeling.EASY, Feeling.HARD, Feeling.OKAY, Feeling.EASY, Feeling.HARD)),
            SnackInsights.moveRecords(week, sessions)["neck"],
        )
    }

    @Test
    fun storageListsFollowTheLatestFeelingInCatalogOrder() {
        val records = SnackInsights.moveRecords(logs, sessions)
        // 가장 최근 느낌: 목은 '어려워요'(운동 목록), 스쿼트는 '쉬웠어요'(점심 스낵), 다리 늘리기·호흡은 '어려워요'(오후 스낵).
        assertEquals(listOf("neck", "stretch", "breath"), SnackInsights.hardMoves(records, catalog).map { it.id })
        // 운동 목록 기록만 있으면 다리 늘리기와 호흡은 아직 안 해 봐서 모은 동작(공개한 동작)에 없다.
        val early = SnackInsights.moveRecords(logs.filter { it.exerciseId != null }, sessions)
        assertEquals(listOf("neck", "squat"), SnackInsights.hardMoves(early, catalog).map { it.id })
        assertEquals(listOf("neck", "squat"), SnackInsights.collected(early, catalog).map { it.id })
    }

    @Test
    fun movedSecondsUseThePlayerLengthAndSkipUnknownOnes() {
        // 스낵 A 세 번(390) + 스낵 B 두 번(280) + 목 60 + 스쿼트 120 + 모르는 운동 0. 건너뛴 기록은 빼요.
        assertEquals(850, SnackInsights.totalMovedSeconds(logs, sessions, catalog))
        val missing = SnackLog("2027-03-18", SnackSlot.MORNING, sessionId = "missing", completed = true)
        assertEquals(0, SnackInsights.totalMovedSeconds(listOf(missing), sessions, catalog))
    }

    private val week = listOf(
        snack("2027-03-14", SnackSlot.MORNING, "s-a"), // 지난주 일요일
        snack("2027-03-15", SnackSlot.MORNING, "s-a"),
        snack("2027-03-15", SnackSlot.AFTERNOON, "s-b"),
        snack("2027-03-16", SnackSlot.LUNCH, "s-a"),
        snack("2027-03-17", SnackSlot.MORNING, "s-a", completed = false),
        library("2027-03-17", "neck"),
        snack("2027-03-18", SnackSlot.MORNING, "s-b"),
    )

    @Test
    fun weekSnackCountCountsWeekdaySnacksOnly() {
        assertEquals(4, SnackInsights.weekSnackCount("2027-03-18", week))
        // 토요일에 한 스낵은 목표(평일 15번)에 넣지 않는다.
        assertEquals(4, SnackInsights.weekSnackCount("2027-03-21", week + snack("2027-03-20", SnackSlot.MORNING, "s-a")))
        assertEquals(15, SnackInsights.WEEKLY_TARGET)
    }

    @Test
    fun dailySnackCountsRunOldestFirst() {
        assertEquals(
            listOf(
                DayCount("2027-03-12", 0), DayCount("2027-03-13", 0), DayCount("2027-03-14", 1), DayCount("2027-03-15", 2),
                DayCount("2027-03-16", 1), DayCount("2027-03-17", 0), DayCount("2027-03-18", 1),
            ),
            SnackInsights.dailySnackCounts("2027-03-18", 7, week),
        )
    }

    @Test
    fun slotRatesUseTheWeekdaysOfTheLastTwoWeeksBeforeToday() {
        val history = listOf(
            snack("2027-03-01", SnackSlot.MORNING, "s-a"), // 첫 기록: 기간(03-04~03-17) 밖
            snack("2027-03-04", SnackSlot.MORNING, "s-a"),
            snack("2027-03-05", SnackSlot.MORNING, "s-a"),
            snack("2027-03-05", SnackSlot.LUNCH, "s-b"),
            snack("2027-03-06", SnackSlot.MORNING, "s-a"), // 토요일: 빼요
            snack("2027-03-09", SnackSlot.MORNING, "s-a", completed = false),
            snack("2027-03-10", SnackSlot.AFTERNOON, "s-b"),
            snack("2027-03-16", SnackSlot.MORNING, "s-a"),
            snack("2027-03-17", SnackSlot.LUNCH, "s-b"),
            library("2027-03-17", "neck"),
            snack("2027-03-18", SnackSlot.MORNING, "s-a"), // 오늘: 빼요
        )
        assertEquals(
            mapOf(SnackSlot.MORNING to SlotRate(3, 10), SnackSlot.LUNCH to SlotRate(2, 10), SnackSlot.AFTERNOON to SlotRate(1, 10)),
            SnackInsights.slotRates("2027-03-18", history),
        )
        // 이번 주 화요일에 처음 쓴 사람: 화·수 이틀만 센다.
        val newcomer = listOf(
            snack("2027-03-16", SnackSlot.MORNING, "s-a"),
            snack("2027-03-17", SnackSlot.MORNING, "s-a"),
            snack("2027-03-17", SnackSlot.LUNCH, "s-b"),
        )
        assertEquals(
            mapOf(SnackSlot.MORNING to SlotRate(2, 2), SnackSlot.LUNCH to SlotRate(1, 2), SnackSlot.AFTERNOON to SlotRate(0, 2)),
            SnackInsights.slotRates("2027-03-18", newcomer),
        )
        // 오늘 처음 썼거나 기록이 없으면 셀 날이 없다.
        val none = SnackSlot.entries.associateWith { SlotRate(0, 0) }
        assertEquals(none, SnackInsights.slotRates("2027-03-18", listOf(snack("2027-03-18", SnackSlot.MORNING, "s-a"))))
        assertEquals(none, SnackInsights.slotRates("2027-03-18", emptyList()))
    }

    @Test
    fun averageMovedSecondsStartsAtTheFirstLog() {
        // 첫 기록 03-14부터 오늘까지 5일: 130 + 130 + 140 + 130 + 목 60 + 140 = 730초 → 하루 146초. 건너뛴 기록은 빼요.
        assertEquals(146, SnackInsights.averageMovedSeconds("2027-03-18", 14, week, sessions, catalog))
        // 최근 3일(03-16~03-18): 130 + 60 + 140 = 330초 → 110초.
        assertEquals(110, SnackInsights.averageMovedSeconds("2027-03-18", 3, week, sessions, catalog))
        // 14일(03-05~03-18) 밖의 03-04 기록은 빼고 14일로 나눈다: 580 / 14 = 41.4 → 41초.
        assertEquals(41, SnackInsights.averageMovedSeconds("2027-03-18", 14, logs, sessions, catalog))
        assertEquals(0, SnackInsights.averageMovedSeconds("2027-03-18", 14, emptyList(), sessions, catalog))
        // 오늘 처음 쓰고 건너뛰기만 했으면 0.
        val skipped = listOf(snack("2027-03-18", SnackSlot.MORNING, "s-a", completed = false))
        assertEquals(0, SnackInsights.averageMovedSeconds("2027-03-18", 14, skipped, sessions, catalog))
    }

    @Test
    fun newCardsAreTheSnackMovesNoCardOpeningLogHasYet() {
        val snackA = listOf("neck", "squat", "neck")
        val snackB = listOf("stretch", "breath")
        // 처음이면 스낵 동작 전부(같은 동작은 한 번, 스낵 순서대로).
        assertEquals(listOf("neck", "squat"), SnackInsights.newCards(snackA, emptyList(), sessions))
        // 전에 연 동작은 빼요. 운동 목록에서 한 동작도, 이 규칙 전 기록(onTime 없음)도 연 것으로 쳐요.
        assertEquals(listOf("neck"), SnackInsights.newCards(snackA, listOf(library("2027-03-09", "squat")), sessions))
        val morning = snack("2027-03-04", SnackSlot.MORNING, "s-a")
        assertEquals(listOf("stretch", "breath"), SnackInsights.newCards(snackB, listOf(morning), sessions))
        assertEquals(emptyList<String>(), SnackInsights.newCards(snackA, listOf(morning), sessions))
        // 건너뛴 기록과 늦게 한 시간대 스낵은 카드를 열지 않았으니 다시 새 카드예요.
        val skipped = snack("2027-03-10", SnackSlot.MORNING, "s-a", completed = false)
        val late = snack("2027-03-16", SnackSlot.LUNCH, "s-a").copy(onTime = false)
        assertEquals(listOf("neck", "squat"), SnackInsights.newCards(snackA, listOf(skipped, late), sessions))
        // 같은 날 같은 시간대를 제시간에 한 기록이 있으면(다시 하기) 새 카드가 없어요.
        val onTime = snack("2027-03-18", SnackSlot.MORNING, "s-a").copy(onTime = true)
        assertEquals(emptyList<String>(), SnackInsights.newCards(snackA, listOf(onTime), sessions))
    }

    @Test
    fun durationTextDropsSecondsPastAnHour() {
        assertEquals(
            listOf("0분", "45초", "1분", "2분 26초", "1시간", "2시간 14분", "2시간 14분"),
            listOf(0, 45, 60, 146, 3600, 8040, 8059).map(SnackInsights::durationText),
        )
    }

    @Test
    fun slotRatePercentRoundsHalfUp() {
        assertEquals(listOf(30, 67, 50, 13, 0), listOf(SlotRate(3, 10), SlotRate(2, 3), SlotRate(1, 2), SlotRate(1, 8), SlotRate(0, 0)).map { it.percent })
    }
}
