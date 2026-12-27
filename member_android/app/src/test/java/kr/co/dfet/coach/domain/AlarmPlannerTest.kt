package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** iOS `AlarmPlannerTests.swift`와 같은 경우를 검사한다. */
class SnackScheduleTest {
    private val program = Fixtures.program
    private val catalog = Fixtures.exercises
    private val sessions = Fixtures.sessions

    @Test
    fun programRotatesFromStartDate() {
        assertEquals("w01-morning", program.sessionIds("2027-03-01")[SnackSlot.MORNING])
        // 2027-03-17(수) = 16일 뒤 = days[16] = 3주차 스낵. 화·목은 복습 날이라 2027-03-18(목)은 2주차 스낵
        assertEquals("w03-lunch", program.sessionIds("2027-03-17")[SnackSlot.LUNCH])
        assertEquals("w02-lunch", program.sessionIds("2027-03-18")[SnackSlot.LUNCH])
        // 시작일보다 앞선 날도 돈다: 2027-02-28 = −1일 = days[111] = 16주차
        assertEquals("w16-afternoon", program.sessionIds("2027-02-28")[SnackSlot.AFTERNOON])
        assertEquals(112, program.days.size)
    }

    @Test
    fun plansUseUserTimesAndOnlySlotsThatAreOn() {
        val settings = AlarmSettings(
            times = AlarmSettings.DEFAULT_TIMES + (SnackSlot.LUNCH to ClockTime(13, 10)),
            slotsOn = setOf(SnackSlot.LUNCH, SnackSlot.AFTERNOON),
        )
        val plans = SnackSchedule.plans("2027-03-17", program, settings, catalog, sessions)
        assertEquals(listOf(SnackSlot.LUNCH, SnackSlot.AFTERNOON), plans.map { it.slot })
        assertEquals(ClockTime(13, 10), plans.first().time)
        assertEquals("w03-afternoon", plans.last().routine.id)
    }

    @Test
    fun sessionsResolveMovesAndDropUnknownExercises() {
        val lower = SnackSchedule.plans("2027-03-17", program, AlarmSettings(), catalog, sessions)
            .first { it.slot == SnackSlot.LUNCH }.routine
        assertEquals("다리부터 몸통까지", lower.title)
        assertEquals(listOf("calf-raise", "side-leg-raise", "wall-push-up", "desk-plank"), lower.moves.map { it.exercise.id })
        // 근력 동작은 2세트: 20초 × 2세트 × 4동작 + 세트·동작 사이 쉬기 15초 × 7
        assertEquals(listOf(2, 2, 2, 2), lower.moves.map { it.sets })
        assertEquals("20초 × 2세트", lower.moves.first().prescription)
        assertEquals(265, lower.totalSeconds)
        assertEquals(4, lower.minutes)
        // 3주차(적응)는 1단계: 단계 이름과 그 단계에서 바꾸는 점
        assertEquals(listOf(1, 1, 1, 1), lower.moves.map { it.level })
        assertEquals("1단계", lower.moves.first().levelLabel)
        assertEquals("두 발로", lower.moves.first().levelText)

        val partial = SnackSession("p", "일부", 10, listOf(SnackSession.Move("nope", 30), SnackSession.Move("calf-raise", 30)))
        assertEquals(listOf("calf-raise"), partial.routine(catalog.associateBy { it.id })?.moves?.map { it.exercise.id })
        assertEquals(null, SnackSession("q", "없음", 10, listOf(SnackSession.Move("nope", 30))).routine(emptyMap()))
        // 라이브러리에서 한 동작: 근력은 시간을 2세트로 나누고 사이에 15초, 나머지는 한 번에.
        assertEquals(75, Routine.single(catalog.first { it.id == "calf-raise" }).totalSeconds) // 30 × 2 + 15
        val stretch = Routine.single(catalog.first { it.id == "neck-shoulder-stretch" })
        assertEquals(listOf(1), stretch.moves.map { it.sets })
        assertEquals(60, stretch.totalSeconds)
    }

    @Test
    fun everyFixtureSessionAndProgramDayResolves() {
        val ids = catalog.map { it.id }.toSet()
        assertTrue(sessions.all { s -> s.moves.all { it.exerciseId in ids } })
        val sessionIds = sessions.map { it.id }.toSet()
        assertTrue(program.days.all { day -> day.values.all { it in sessionIds } })
    }

    @Test
    fun settingsRoundTripAndBadTextFallsBackToDefault() {
        val settings = AlarmSettings(enabled = true, weekdays = setOf(1, 3), restDate = "2027-03-18")
        assertEquals(settings, AlarmSettings.decode(AlarmSettings.encode(settings)))
        assertEquals(AlarmSettings(), AlarmSettings.decode("not json"))
        assertEquals(false, AlarmSettings().enabled)
    }
}

class AlarmPlannerTest {
    private val program = Fixtures.program
    private val catalog = Fixtures.exercises
    private val on = AlarmSettings(enabled = true)
    private val thursdayNoon: Instant = DayKey.instant("2027-03-18", ClockTime(12, 0))

    private fun upcoming(
        settings: AlarmSettings = on,
        now: Instant = thursdayNoon,
        logged: Set<SnackSlot> = emptySet(),
        days: Int = 7,
    ) = AlarmPlanner.upcoming(
        settings, DayKey.of(now), now, logged, { SnackSchedule.plans(it, program, settings, catalog, Fixtures.sessions) }, days,
    )

    @Test
    fun offMeansNoAlarms() = assertTrue(upcoming(settings = AlarmSettings()).isEmpty())

    @Test
    fun skipsPastTimesAndWeekends() {
        val alarms = upcoming()
        // 목: 점심·오후, 금: 3개, 토·일 없음, 월~수: 3개씩 = 2 + 3 + 9
        assertEquals(14, alarms.size)
        assertEquals("snack-2027-03-18-lunch", alarms.first().id)
        assertTrue(alarms.none { DayKey.isoWeekday(it.date) >= 6 })
        assertTrue(alarms.groupBy { it.date }.values.all { it.size <= 3 })
    }

    @Test
    fun loggedSlotTodayIsNotAlarmedAgain() {
        val alarms = upcoming(logged = setOf(SnackSlot.LUNCH), days = 1)
        assertEquals(listOf(SnackSlot.AFTERNOON), alarms.map { it.slot })
    }

    @Test
    fun restTodayOnlySkipsToday() {
        val alarms = upcoming(settings = on.copy(restDate = "2027-03-18"), days = 2)
        assertEquals(listOf("2027-03-19"), alarms.map { it.date }.distinct())
    }

    @Test
    fun alarmTextHasOnlySnackNameAndTimeAndOpensPlayer() {
        val lunch = upcoming(days = 1).first()
        assertEquals("점심 스낵 운동 시간이에요", lunch.title)
        assertEquals("다리와 가슴 힘쓰기 4분. 30분 안에 시작하면 동작 카드가 열려요.", lunch.body)
        assertEquals("dfet://player?date=2027-03-18&slot=lunch", lunch.link)
        assertEquals(DayKey.instant("2027-03-18", ClockTime(12, 30)), lunch.fireAt)
        assertEquals("2027-03-18T03:30:00Z", lunch.fireAt.toString())
    }
}

class AlarmSyncTest {
    private val thursdayNoon: Instant = DayKey.instant("2027-03-18", ClockTime(12, 0))

    @Test
    fun resyncDropsTodaysLoggedSlotAndClearsWhenOff() = kotlinx.coroutines.test.runTest {
        val store = InMemoryAlarmSettingsStore(AlarmSettings(enabled = true))
        val repo = PreviewSnackRepository(Fixtures.exercises, Fixtures.sessions, Fixtures.program, store, seedCompleted = emptySet())
        var scheduled: List<AlarmRequest> = emptyList()
        val sync = AlarmSync(repo, store, { scheduled = it }, { thursdayNoon })

        sync.resync()
        assertEquals("snack-2027-03-18-lunch", scheduled.first().id)

        repo.save(SnackLog("2027-03-18", SnackSlot.LUNCH, sessionId = "w03-lunch", completed = true))
        sync.resync()
        assertEquals("snack-2027-03-18-afternoon", scheduled.first().id)

        store.save(store.load().copy(enabled = false))
        sync.resync()
        assertTrue(scheduled.isEmpty())
    }
}

class AlarmSettingsSummaryTest {
    @Test
    fun summaryNamesTheSlotsThatAreOn() {
        assertEquals("꺼짐", AlarmSettings().summary)
        assertEquals("아침·점심·오후 켬", AlarmSettings(enabled = true).summary)
        assertEquals("아침·오후 켬", AlarmSettings(enabled = true, slotsOn = setOf(SnackSlot.AFTERNOON, SnackSlot.MORNING)).summary)
        assertEquals("꺼짐", AlarmSettings(enabled = true, slotsOn = emptySet()).summary)
        assertEquals("꺼짐", AlarmSettings(enabled = false, slotsOn = setOf(SnackSlot.LUNCH)).summary)
    }
}
