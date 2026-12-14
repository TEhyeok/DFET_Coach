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

    func testGreetingFollowsTheHeroThenTheDayEnd() {
        let lunchNow = TodayPlanner.states(plans: plans, logs: [done(.morning)], now: ClockTime(hour: 12, minute: 30))
        XCTAssertEqual(TodayPlanner.greeting(states: lunchNow),
                       HomeGreeting(title: "점심 스낵 시간이에요", highlight: "1분", rest: "만 움직여요"))
        XCTAssertEqual(TodayPlanner.heroCaption(states: lunchNow), "오늘의 스낵 · 2/3")

        let early = TodayPlanner.states(plans: plans, logs: [], now: ClockTime(hour: 8, minute: 0))
        XCTAssertEqual(TodayPlanner.greeting(states: early).title, "아침 스낵은 09:00에 해요")

        let allDone = TodayPlanner.states(plans: plans, logs: SnackSlot.allCases.map(done), now: ClockTime(hour: 20, minute: 0))
        XCTAssertEqual(TodayPlanner.greeting(states: allDone),
                       HomeGreeting(title: "오늘 스낵을 마쳤어요", highlight: "3번", rest: " 움직였어요"))
        XCTAssertNil(TodayPlanner.heroCaption(states: allDone))

        XCTAssertEqual(TodayPlanner.greeting(states: []).title, "오늘 정해진 스낵이 없어요")
    }
}
