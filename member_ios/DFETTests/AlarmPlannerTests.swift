import XCTest
@testable import DFET

/// Android `AlarmPlannerTest.kt`와 같은 경우를 검사한다.
final class SnackScheduleTests: XCTestCase {
    private let program = SnackProgram.bundled
    private let catalog = ExerciseCatalog.bundled
    private let sessions = SessionCatalog.bundled

    func testProgramRotatesFromStartDate() {
        XCTAssertEqual(program.sessionIDs(dateKey: "2027-03-01")[.morning], "w01-morning")
        // 2027-03-17(수) = 16일 뒤 = days[16] = 3주차 스낵. 화·목은 복습 날이라 2027-03-18(목)은 2주차 스낵
        XCTAssertEqual(program.sessionIDs(dateKey: "2027-03-17")[.lunch], "w03-lunch")
        XCTAssertEqual(program.sessionIDs(dateKey: "2027-03-18")[.lunch], "w02-lunch")
        // 시작일보다 앞선 날도 돈다: 2027-02-28 = −1일 = days[111] = 16주차
        XCTAssertEqual(program.sessionIDs(dateKey: "2027-02-28")[.afternoon], "w16-afternoon")
        XCTAssertEqual(program.days.count, 112)
    }

    func testPlansUseUserTimesAndOnlySlotsThatAreOn() {
        var settings = AlarmSettings()
        settings.times[.lunch] = ClockTime(hour: 13, minute: 10)
        settings.slotsOn = [.lunch, .afternoon]
        let plans = SnackSchedule.plans(dateKey: "2027-03-17", program: program, settings: settings,
                                        catalog: catalog, sessions: sessions)
        XCTAssertEqual(plans.map(\.slot), [.lunch, .afternoon])
        XCTAssertEqual(plans.first?.time, ClockTime(hour: 13, minute: 10))
        XCTAssertEqual(plans.last?.routine.id, "w03-afternoon")
    }

    func testSessionsResolveMovesAndDropUnknownExercises() throws {
        let plans = SnackSchedule.plans(dateKey: "2027-03-17", program: program, settings: AlarmSettings(),
                                        catalog: catalog, sessions: sessions)
        let lower = try XCTUnwrap(plans.first { $0.slot == .lunch }?.routine)
        XCTAssertEqual(lower.title, "다리부터 몸통까지")
        XCTAssertEqual(lower.moves.map(\.exercise.id), ["calf-raise", "side-leg-raise", "wall-push-up", "desk-plank"])
        // 근력 동작은 2세트: 20초 × 2세트 × 4동작 + 세트·동작 사이 쉬기 15초 × 7
        XCTAssertEqual(lower.moves.map(\.sets), [2, 2, 2, 2])
        XCTAssertEqual(lower.moves.first?.prescription, "20초 × 2세트")
        XCTAssertEqual(lower.totalSeconds, 265)
        XCTAssertEqual(lower.minutes, 4)
        // 3주차(적응)는 1단계: 단계 이름과 그 단계에서 바꾸는 점
        XCTAssertEqual(lower.moves.map(\.level), [1, 1, 1, 1])
        XCTAssertEqual(lower.moves.first?.levelLabel, "1단계")
        XCTAssertEqual(lower.moves.first?.levelText, "두 발로")

        let byID = Dictionary(uniqueKeysWithValues: catalog.map { ($0.id, $0) })
        let partial = SnackSession(id: "p", title: "일부", restSeconds: 10,
                                   moves: [.init(exerciseID: "nope", seconds: 30), .init(exerciseID: "calf-raise", seconds: 30)])
        XCTAssertEqual(partial.routine(exercises: byID)?.moves.map(\.exercise.id), ["calf-raise"])
        XCTAssertNil(SnackSession(id: "q", title: "없음", restSeconds: 10, moves: [.init(exerciseID: "nope", seconds: 30)])
            .routine(exercises: [:]))
        // 라이브러리에서 한 동작: 근력은 시간을 2세트로 나누고 사이에 15초, 나머지는 한 번에.
        XCTAssertEqual(Routine.single(try XCTUnwrap(byID["calf-raise"])).totalSeconds, 75) // 30 × 2 + 15
        let stretch = Routine.single(try XCTUnwrap(byID["neck-shoulder-stretch"]))
        XCTAssertEqual(stretch.moves.map(\.sets), [1])
        XCTAssertEqual(stretch.totalSeconds, 60)
    }

    func testEveryFixtureSessionAndProgramDayResolves() {
        let ids = Set(catalog.map(\.id))
        XCTAssertTrue(sessions.allSatisfy { $0.moves.allSatisfy { ids.contains($0.exerciseID) } })
        let sessionIDs = Set(sessions.map(\.id))
        XCTAssertTrue(program.days.allSatisfy { $0.values.allSatisfy { sessionIDs.contains($0) } })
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
    private let sessions = SessionCatalog.bundled
    private let on = AlarmSettings(enabled: true)
    private let thursdayNoon = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 0))

    private func upcoming(_ settings: AlarmSettings? = nil, logged: Set<SnackSlot> = [], days: Int = 7) -> [AlarmRequest] {
        let s = settings ?? on
        return AlarmPlanner.upcoming(settings: s, todayKey: "2027-03-18", now: thursdayNoon, loggedToday: logged,
                                     plansFor: { SnackSchedule.plans(dateKey: $0, program: self.program, settings: s,
                                                                     catalog: self.catalog, sessions: self.sessions) },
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

    func testAlarmTextHasOnlySnackNameAndTimeAndOpensPlayer() throws {
        let lunch = try XCTUnwrap(upcoming(days: 1).first)
        XCTAssertEqual(lunch.title, "점심 스낵 운동 시간이에요")
        XCTAssertEqual(lunch.body, "다리와 가슴 힘쓰기 4분. 30분 안에 시작하면 동작 카드가 열려요.")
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

        try await repo.save(SnackLog(date: "2027-03-18", slot: .lunch, sessionID: "w03-lunch", completed: true))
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

final class AlarmSettingsSummaryTests: XCTestCase {
    func testSummaryNamesTheSlotsThatAreOn() {
        XCTAssertEqual(AlarmSettings().summary, "꺼짐")
        XCTAssertEqual(AlarmSettings(enabled: true).summary, "아침·점심·오후 켬")
        XCTAssertEqual(AlarmSettings(enabled: true, slotsOn: [.afternoon, .morning]).summary, "아침·오후 켬")
        XCTAssertEqual(AlarmSettings(enabled: true, slotsOn: []).summary, "꺼짐")
        XCTAssertEqual(AlarmSettings(enabled: false, slotsOn: [.lunch]).summary, "꺼짐")
    }
}
