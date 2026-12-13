package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** iOS `AlarmPlannerTests.swift`와 같은 경우를 검사한다. */
class SnackScheduleTest {
    private val program = Fixtures.program
    private val catalog = Fixtures.exercises

    @Test
    fun programRotatesFromStartDate() {
        assertEquals("shoulder-roll", program.exerciseIds("2027-03-01")[SnackSlot.MORNING])
        // 2027-03-18 = 17일 뒤 = days[3]
        assertEquals("chair-squat", program.exerciseIds("2027-03-18")[SnackSlot.LUNCH])
        // 시작일보다 앞선 날도 돈다: 2027-02-28 = −1일 = days[6]
        assertEquals("seated-back-twist", program.exerciseIds("2027-02-28")[SnackSlot.MORNING])
    }

    @Test
    fun plansUseUserTimesAndOnlySlotsThatAreOn() {
        val settings = AlarmSettings(
            times = AlarmSettings.DEFAULT_TIMES + (SnackSlot.LUNCH to ClockTime(13, 10)),
            slotsOn = setOf(SnackSlot.LUNCH, SnackSlot.AFTERNOON),
        )
        val plans = SnackSchedule.plans("2027-03-18", program, settings, catalog)
        assertEquals(listOf(SnackSlot.LUNCH, SnackSlot.AFTERNOON), plans.map { it.slot })
        assertEquals(ClockTime(13, 10), plans.first().time)
        assertEquals("march-in-place", plans.last().exercise.id)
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
    ) = AlarmPlanner.upcoming(settings, DayKey.of(now), now, logged, { SnackSchedule.plans(it, program, settings, catalog) }, days)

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
    fun alarmTextHasOnlyExerciseNameAndTimeAndOpensPlayer() {
        val lunch = upcoming(days = 1).first()
        assertEquals("점심 스낵 운동 시간이에요", lunch.title)
        assertEquals("의자 스쿼트 3분. 누르면 영상이 바로 열려요.", lunch.body)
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
        val repo = PreviewSnackRepository(Fixtures.exercises, Fixtures.program, store, seedCompleted = emptySet())
        var scheduled: List<AlarmRequest> = emptyList()
        val sync = AlarmSync(repo, store, { scheduled = it }, { thursdayNoon })

        sync.resync()
        assertEquals("snack-2027-03-18-lunch", scheduled.first().id)

        repo.save(SnackLog("2027-03-18", SnackSlot.LUNCH, "chair-squat", completed = true))
        sync.resync()
        assertEquals("snack-2027-03-18-afternoon", scheduled.first().id)

        store.save(store.load().copy(enabled = false))
        sync.resync()
        assertTrue(scheduled.isEmpty())
    }
}
