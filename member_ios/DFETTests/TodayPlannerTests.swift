import XCTest
@testable import DFET

final class TodayPlannerTests: XCTestCase {
    private let e = ExerciseCatalog.bundled
    private var plans: [SlotPlan] {
        [
            SlotPlan(slot: .lunch, time: ClockTime(hour: 12, minute: 30), exercise: e[1]),
            SlotPlan(slot: .morning, time: ClockTime(hour: 9, minute: 0), exercise: e[0]),
            SlotPlan(slot: .afternoon, time: ClockTime(hour: 16, minute: 0), exercise: e[2]),
        ]
    }

    private func done(_ slot: SnackSlot) -> SnackLog {
        SnackLog(date: "2027-03-18", slot: slot, exerciseID: "x", completed: true)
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

    func testWhenLatestPassedSlotIsDoneNoSlotIsNow() {
        let states = TodayPlanner.states(plans: plans, logs: [done(.lunch)], now: ClockTime(hour: 13, minute: 0))
        XCTAssertEqual(states.map(\.status), [.missed, .done, .upcoming])
        XCTAssertEqual(TodayPlanner.hero(in: states)?.plan.slot, .afternoon)
    }

    func testIncompleteLogDoesNotCountAsDone() {
        let skipped = SnackLog(date: "2027-03-18", slot: .morning, exerciseID: "x", completed: false)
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
}
