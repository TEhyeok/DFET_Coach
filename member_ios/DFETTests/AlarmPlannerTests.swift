import XCTest
@testable import DFET

/// Android `AlarmPlannerTest.kt`와 같은 경우를 검사한다.
final class SnackScheduleTests: XCTestCase {
    private let program = SnackProgram.bundled
    private let catalog = ExerciseCatalog.bundled

    func testProgramRotatesFromStartDate() {
        XCTAssertEqual(program.exerciseIDs(dateKey: "2027-03-01")[.morning], "shoulder-roll")
        // 2027-03-18 = 17일 뒤 = days[3]
        XCTAssertEqual(program.exerciseIDs(dateKey: "2027-03-18")[.lunch], "chair-squat")
        // 시작일보다 앞선 날도 돈다: 2027-02-28 = −1일 = days[6]
        XCTAssertEqual(program.exerciseIDs(dateKey: "2027-02-28")[.morning], "seated-back-twist")
    }

    func testPlansUseUserTimesAndOnlySlotsThatAreOn() {
        var settings = AlarmSettings()
        settings.times[.lunch] = ClockTime(hour: 13, minute: 10)
        settings.slotsOn = [.lunch, .afternoon]
        let plans = SnackSchedule.plans(dateKey: "2027-03-18", program: program, settings: settings, catalog: catalog)
        XCTAssertEqual(plans.map(\.slot), [.lunch, .afternoon])
        XCTAssertEqual(plans.first?.time, ClockTime(hour: 13, minute: 10))
        XCTAssertEqual(plans.last?.exercise.id, "march-in-place")
    }

    func testSettingsRoundTripAndDefaultIsOff() throws {
        var settings = AlarmSettings(enabled: true)
        settings.weekdays = [1, 3]
        settings.restDate = "2027-03-18"
        let data = try JSONEncoder().encode(settings)
        XCTAssertEqual(try JSONDecoder().decode(AlarmSettings.self, from: data), settings)
        XCTAssertFalse(AlarmSettings().enabled)
    }

    func testDayKeyHelpers() {
        XCTAssertEqual(DayKey.plusDays("2027-02-28", 1), "2027-03-01")
        XCTAssertEqual(DayKey.daysBetween("2027-03-01", "2027-03-18"), 17)
        XCTAssertEqual(DayKey.isoWeekday("2027-03-18"), 4) // 목
        XCTAssertEqual(DayKey.isoWeekday("2027-03-21"), 7) // 일
    }
}

final class AlarmPlannerTests: XCTestCase {
    private let program = SnackProgram.bundled
    private let catalog = ExerciseCatalog.bundled
    private let on = AlarmSettings(enabled: true)
    private let thursdayNoon = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 0))

    private func upcoming(_ settings: AlarmSettings? = nil, logged: Set<SnackSlot> = [], days: Int = 7) -> [AlarmRequest] {
        let s = settings ?? on
        return AlarmPlanner.upcoming(settings: s, todayKey: "2027-03-18", now: thursdayNoon, loggedToday: logged,
                                     plansFor: { SnackSchedule.plans(dateKey: $0, program: self.program, settings: s, catalog: self.catalog) },
                                     days: days)
    }

    func testOffMeansNoAlarms() {
        XCTAssertTrue(upcoming(AlarmSettings()).isEmpty)
    }

    func testSkipsPastTimesAndWeekends() {
        let alarms = upcoming()
        // 목: 점심·오후, 금: 3개, 토·일 없음, 월~수: 3개씩 = 2 + 3 + 9
        XCTAssertEqual(alarms.count, 14)
        XCTAssertEqual(alarms.first?.id, "snack-2027-03-18-lunch")
        XCTAssertFalse(alarms.contains { DayKey.isoWeekday($0.date) >= 6 })
        XCTAssertTrue(Dictionary(grouping: alarms, by: \.date).values.allSatisfy { $0.count <= 3 })
    }

    func testLoggedSlotTodayIsNotAlarmedAgain() {
        XCTAssertEqual(upcoming(logged: [.lunch], days: 1).map(\.slot), [.afternoon])
    }

    func testRestTodayOnlySkipsToday() {
        var settings = on
        settings.restDate = "2027-03-18"
        XCTAssertEqual(Set(upcoming(settings, days: 2).map(\.date)), ["2027-03-19"])
    }

    func testAlarmTextHasOnlyExerciseNameAndTimeAndOpensPlayer() throws {
        let lunch = try XCTUnwrap(upcoming(days: 1).first)
        XCTAssertEqual(lunch.title, "점심 스낵 운동 시간이에요")
        XCTAssertEqual(lunch.body, "의자 스쿼트 3분. 누르면 영상이 바로 열려요.")
        XCTAssertEqual(lunch.link.absoluteString, "dfet://player?date=2027-03-18&slot=lunch")
        XCTAssertEqual(lunch.fireAt, Date(timeIntervalSince1970: 1_805_340_600)) // 2027-03-18 12:30 KST
    }
}

private actor RecordingScheduler: AlarmScheduler {
    private(set) var scheduled: [AlarmRequest] = []
    func replace(_ requests: [AlarmRequest]) async { scheduled = requests }
}

final class AlarmSyncTests: XCTestCase {
    func testResyncDropsTodaysLoggedSlotAndClearsWhenOff() async throws {
        let store = InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))
        let repo = PreviewSnackRepository(settings: store, completedSlots: [])
        let scheduler = RecordingScheduler()
        let sync = AlarmSync(repository: repo, settings: store, scheduler: scheduler,
                             clock: { DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 0)) })

        await sync.resync()
        var first = await scheduler.scheduled.first?.id
        XCTAssertEqual(first, "snack-2027-03-18-lunch")

        try await repo.save(SnackLog(date: "2027-03-18", slot: .lunch, exerciseID: "chair-squat", completed: true))
        await sync.resync()
        first = await scheduler.scheduled.first?.id
        XCTAssertEqual(first, "snack-2027-03-18-afternoon")

        var off = store.load()
        off.enabled = false
        store.save(off)
        await sync.resync()
        let isEmpty = await scheduler.scheduled.isEmpty
        XCTAssertTrue(isEmpty)
    }
}
