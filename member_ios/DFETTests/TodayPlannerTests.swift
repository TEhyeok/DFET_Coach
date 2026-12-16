import XCTest
@testable import DFET

final class TodayPlannerTests: XCTestCase {
    private let e = ExerciseCatalog.bundled
    private var plans: [SlotPlan] {
        [
            SlotPlan(slot: .lunch, time: ClockTime(hour: 12, minute: 30), routine: .single(e[1])),
            SlotPlan(slot: .morning, time: ClockTime(hour: 9, minute: 0), routine: .single(e[0])),
            SlotPlan(slot: .afternoon, time: ClockTime(hour: 16, minute: 0), routine: .single(e[2])),
        ]
    }

    private func done(_ slot: SnackSlot) -> SnackLog {
        SnackLog(date: "2027-03-18", slot: slot, sessionID: "x", completed: true)
    }

    func testBeforeFirstSlotEverythingIsUpcomingAndHeroIsFirst() {
        let states = TodayPlanner.states(plans: plans, logs: [], now: ClockTime(hour: 8, minute: 0))
        XCTAssertEqual(states.map(\.plan.slot), [.morning, .lunch, .afternoon])
        XCTAssertEqual(states.map(\.status), [.upcoming, .upcoming, .upcoming])
        XCTAssertEqual(TodayPlanner.hero(in: states)?.plan.slot, .morning)
    }

    func testLatestPassedUndoneSlotIsNowAndEarlierUndoneIsMissed() {
        let states = TodayPlanner.states(plans: plans, logs: [], now: ClockTime(hour: 13, minute: 0))
        XCTAssertEqual(states.map(\.status), [.missed, .now, .upcoming])
        XCTAssertEqual(TodayPlanner.hero(in: states)?.plan.slot, .lunch)
    }

    func testWireframeCaseMorningDoneLunchNow() {
        let states = TodayPlanner.states(plans: plans, logs: [done(.morning)], now: ClockTime(hour: 12, minute: 30))
        XCTAssertEqual(states.map(\.status), [.done, .now, .upcoming])
        XCTAssertEqual(TodayPlanner.nextAlarm(in: states, now: ClockTime(hour: 12, minute: 30))?.slot, .afternoon)
    }

    func testNextAlarmSkipsASlotAlreadyDoneEarly() {
        let now = ClockTime(hour: 0, minute: 30)
        let states = TodayPlanner.states(plans: plans, logs: [done(.morning), done(.lunch)], now: now)
        XCTAssertEqual(TodayPlanner.nextAlarm(in: states, now: now)?.slot, .afternoon)
    }

    func testWhenLatestPassedSlotIsDoneNoSlotIsNow() {
        let states = TodayPlanner.states(plans: plans, logs: [done(.lunch)], now: ClockTime(hour: 13, minute: 0))
        XCTAssertEqual(states.map(\.status), [.missed, .done, .upcoming])
        XCTAssertEqual(TodayPlanner.hero(in: states)?.plan.slot, .afternoon)
    }

    func testIncompleteLogDoesNotCountAsDone() {
        let skipped = SnackLog(date: "2027-03-18", slot: .morning, sessionID: "x", completed: false)
        let states = TodayPlanner.states(plans: plans, logs: [skipped], now: ClockTime(hour: 10, minute: 0))
        XCTAssertEqual(states.first?.status, .now)
    }

    func testLibraryLogWithoutSlotDoesNotCompleteASlot() {
        let extra = SnackLog(date: "2027-03-18", slot: nil, exerciseID: "x", completed: true, source: .library)
        let states = TodayPlanner.states(plans: plans, logs: [extra], now: ClockTime(hour: 10, minute: 0))
        XCTAssertEqual(states.map(\.status), [.now, .upcoming, .upcoming])
    }

    func testAllDoneHasNoHero() {
        let logs = SnackSlot.allCases.map(done)
        let states = TodayPlanner.states(plans: plans, logs: logs, now: ClockTime(hour: 20, minute: 0))
        XCTAssertNil(TodayPlanner.hero(in: states))
    }

    func testFocusIsTheHeroElseTheLastCard() {
        let lunchNow = TodayPlanner.states(plans: plans, logs: [done(.morning)], now: ClockTime(hour: 12, minute: 30))
        XCTAssertEqual(TodayPlanner.focusSlot(in: lunchNow), .lunch)
        let early = TodayPlanner.states(plans: plans, logs: [], now: ClockTime(hour: 8, minute: 0))
        XCTAssertEqual(TodayPlanner.focusSlot(in: early), .morning)
        let allDone = TodayPlanner.states(plans: plans, logs: SnackSlot.allCases.map(done), now: ClockTime(hour: 20, minute: 0))
        XCTAssertEqual(TodayPlanner.focusSlot(in: allDone), .afternoon)
        XCTAssertNil(TodayPlanner.focusSlot(in: []))
    }

    func testProgramTitleCountsWeeksFromTheStartAndWraps() {
        let program = SnackProgram(id: "p", title: "", startDate: "2027-03-01", days: Array(repeating: [:], count: 112))
        XCTAssertEqual(TodayPlanner.programTitle(dateKey: "2027-03-01", program: program), "1주차 월요일")
        XCTAssertEqual(TodayPlanner.programTitle(dateKey: "2027-03-18", program: program), "3주차 목요일")
        XCTAssertEqual(TodayPlanner.programTitle(dateKey: "2027-06-20", program: program), "16주차 일요일")
        // 16주가 끝나면 1주차부터 다시. 시작 전 날짜도 같은 규칙으로 돈다.
        XCTAssertEqual(TodayPlanner.programTitle(dateKey: "2027-06-21", program: program), "1주차 월요일")
        XCTAssertEqual(TodayPlanner.programTitle(dateKey: "2026-12-15", program: program), "6주차 화요일")
        // 주차는 홈 큰 제목과 같은 계산이다(16주 편성).
        XCTAssertEqual(program.week(dateKey: "2027-06-20"), 16)
        XCTAssertEqual(program.week(dateKey: "2026-12-15"), 6)
        let empty = SnackProgram(id: "e", title: "", startDate: "2027-03-01", days: [])
        XCTAssertNil(TodayPlanner.programTitle(dateKey: "2027-03-01", program: empty))
        XCTAssertNil(empty.week(dateKey: "2027-03-01"))
    }

    func testDurationTextIsExact() {
        let move = Routine.Move(exercise: e[0], seconds: 30)
        // 동작 4개 × 30초 + 쉬는 시간 3번 × 10초 = 150초.
        XCTAssertEqual(Routine(id: "r", title: "t", restSeconds: 10, moves: Array(repeating: move, count: 4)).durationText, "2분 30초")
        XCTAssertEqual(Routine(id: "r", title: "t", restSeconds: 0, moves: [Routine.Move(exercise: e[0], seconds: 120)]).durationText, "2분")
        XCTAssertEqual(Routine(id: "r", title: "t", restSeconds: 0, moves: [Routine.Move(exercise: e[0], seconds: 45)]).durationText, "45초")
    }

    @MainActor
    func testTodayModelLoadsTheWeekTitleAndFocus() async {
        // 2027-03-18(목) 12:30. 평일마다 아침 스낵을 한 기록이 있다.
        let noon = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 30))
        let settings = InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))
        let store = PreviewSnackRepository(settings: settings, seedDays: { DayKey.isoWeekday($0) <= 5 })
        let model = TodayModel(repository: store, alarmSettings: settings, clock: { noon })
        XCTAssertFalse(model.loaded)
        await model.load()
        XCTAssertTrue(model.loaded)
        XCTAssertEqual(model.programTitle, "3주차 목요일")
        // 주간 달력: 기록이 시작된 2026-12-01이 든 주보다 뒤인 12주 전부터 이번 주까지.
        XCTAssertEqual(model.weeks.count, 12)
        XCTAssertEqual(model.weeks.first?.monday, "2026-12-28")
        XCTAssertEqual(model.weeks.last?.days.first?.key, "2027-03-15")
        XCTAssertEqual(model.weeks.last?.days.map(\.done), [true, true, true, true, false, false, false])
        // 펼친 달력: 3월 평일 14일에 아침 스낵, 연속 기록은 최근 4주의 평일 20일, 12월까지 거슬러 간다.
        XCTAssertEqual(model.monthCount("2027-03"), 14)
        XCTAssertEqual(model.streak, 20)
        XCTAssertEqual(model.firstMonth, "2026-12")
        XCTAssertEqual(model.monthCells("2027-03").first { $0.key == "2027-03-18" }?.isToday, true)
        XCTAssertEqual(model.states.map(\.status), [.done, .now, .upcoming])
        XCTAssertEqual(model.focusedSlot, .lunch)
        // 오후 스낵 카드는 16:00 알림 시각까지 잠겨 있고, 홈은 그때 다시 읽는다.
        XCTAssertEqual(model.nextUnlock, DayKey.date("2027-03-18", at: ClockTime(hour: 16, minute: 0)))
        XCTAssertEqual(model.todayProgress, 1.0 / 3.0, accuracy: 0.001)
    }
}
