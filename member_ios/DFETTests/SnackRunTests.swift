import XCTest
@testable import DFET

/// Android `SnackRunTest.kt`와 같은 경우를 검사한다. 동작 40초 × 3, 쉬기 10초.
final class SnackRunTests: XCTestCase {
    private let start = SnackRun(moveSeconds: [40, 40, 40], restSeconds: 10)

    func testTimelineAlternatesMovesAndRests() {
        XCTAssertEqual(start.segments.map { $0.segment }, [.move(0), .rest(next: 1), .move(1), .rest(next: 2), .move(2)])
        XCTAssertEqual(start.segments.map { $0.end }, [40, 50, 90, 100, 140])
        XCTAssertEqual(start.total, 140)
        XCTAssertEqual(start.position, SnackRun.Position(segment: .move(0), remaining: 40, length: 40))
        XCTAssertEqual(start.position?.secondsLeft, 40)
    }

    func testMovesOnByItselfWhenASegmentEnds() {
        var run = start
        run.advance(by: 14.5)
        XCTAssertEqual(run.position?.secondsLeft, 26)
        run.advance(by: 25.5)
        XCTAssertEqual(run.position?.segment, .rest(next: 1))
        XCTAssertEqual(run.position?.secondsLeft, 10)
        XCTAssertEqual(run.moveProgress(0), 1)
        XCTAssertEqual(run.moveProgress(1), 0)
        run.advance(by: 10)
        XCTAssertEqual(run.position?.segment, .move(1))
    }

    func testSkipJumpsToTheNextSegmentWithoutCountingTheSkippedTime() {
        var run = start
        run.advance(by: 5)
        run.skip()
        XCTAssertEqual(run.position?.segment, .rest(next: 1))
        XCTAssertEqual(run.activeSeconds, 5)
        XCTAssertEqual(run.remainingTotal, 100)
    }

    func testFinishesAtTheEndAndStopsCounting() {
        var run = start
        run.advance(by: 200)
        XCTAssertTrue(run.isFinished)
        XCTAssertNil(run.position)
        XCTAssertEqual(run.activeSeconds, 140)

        var skipped = start
        for _ in 0..<5 { skipped.skip() }
        XCTAssertTrue(skipped.isFinished)
        let before = skipped
        skipped.skip()
        XCTAssertEqual(skipped, before)
    }

    func testSetsRepeatAMoveWithRestBetweenSets() {
        // 동작 0은 20초 × 2세트, 동작 1은 30초 × 1세트, 쉬기 10초. Android SnackRunTest와 같다.
        let run = SnackRun(moveSeconds: [20, 30], restSeconds: 10, sets: [2])
        XCTAssertEqual(run.segments.map { $0.segment },
                       [.move(0, set: 1), .rest(next: 0, set: 2), .move(0, set: 2), .rest(next: 1, set: 1), .move(1, set: 1)])
        XCTAssertEqual(run.segments.map { $0.end }, [20, 30, 50, 60, 90])
        XCTAssertEqual(run.sets(of: 0), 2)
        XCTAssertEqual(run.sets(of: 1), 1)
        // 진행 막대는 세트 시간만 센다: 1세트를 다 하고 쉬는 중이면 절반.
        var resting = run
        resting.advance(by: 25)
        XCTAssertEqual(resting.moveProgress(0), 0.5)
        var second = run
        second.advance(by: 40)
        XCTAssertEqual(second.moveProgress(0), 0.75)
        XCTAssertEqual(second.position?.segment, .move(0, set: 2))
    }

    func testNoRestMeansMovesFollowEachOther() {
        let run = SnackRun(moveSeconds: [30, 30], restSeconds: 0)
        XCTAssertEqual(run.segments.map { $0.segment }, [.move(0), .move(1)])
        XCTAssertEqual(run.segments.map { $0.end }, [30, 60])
        var half = run
        half.advance(by: 15)
        XCTAssertEqual(half.moveProgress(0), 0.5)
        var first = run
        first.advance(by: 30)
        XCTAssertFalse(first.isFinished)
    }
}

/// Android `SnackStatsTest.kt`와 같은 경우를 검사한다. 2027-03-18은 목요일이다.
final class SnackStatsTests: XCTestCase {
    private func log(_ date: String, completed: Bool = true) -> SnackLog {
        SnackLog(date: date, slot: .lunch, sessionID: "lower-body", completed: completed)
    }

    func testWeekRunsMondayToSundayAndMarksDoneDaysAndToday() {
        let week = SnackStats.week(todayKey: "2027-03-18", doneDays: ["2027-03-15", "2027-03-16", "2027-03-18"])
        XCTAssertEqual(week.map(\.label), ["월", "화", "수", "목", "금", "토", "일"])
        XCTAssertEqual(week.first?.key, "2027-03-15")
        XCTAssertEqual(week.map(\.done), [true, true, false, true, false, false, false])
        XCTAssertEqual(week.firstIndex { $0.isToday }, 3)
    }

    func testStripWeeksRunFromTheFirstRecordWeekUpToTwelveWeeksBack() {
        // 기록이 시작된 주(2027-03-01이 든 주)부터 이번 주까지.
        let weeks = SnackStats.weeks(todayKey: "2027-03-18", firstKey: "2027-03-03", doneDays: ["2027-03-02", "2027-03-18"])
        XCTAssertEqual(weeks.map(\.monday), ["2027-03-01", "2027-03-08", "2027-03-15"])
        XCTAssertEqual(weeks.first?.days.map(\.done), [false, true, false, false, false, false, false])
        XCTAssertEqual(weeks.last?.days.firstIndex { $0.isToday }, 3)
        // 오래된 기록이 있어도 많아야 12주.
        let long = SnackStats.weeks(todayKey: "2027-03-18", firstKey: "2026-12-01", doneDays: [])
        XCTAssertEqual(long.count, SnackStats.stripWeeks)
        XCTAssertEqual(long.first?.monday, "2026-12-28")
        XCTAssertEqual(long.last?.monday, "2027-03-15")
        // 기록 시작일이 오늘보다 뒤면 이번 주만.
        XCTAssertEqual(SnackStats.weeks(todayKey: "2027-03-18", firstKey: "2027-04-01", doneDays: []).map(\.monday), ["2027-03-15"])
    }

    func testWeekCountCountsCompletedLogsFromMonday() {
        let logs = [log("2027-03-14"), log("2027-03-15"), log("2027-03-15"), log("2027-03-17", completed: false), log("2027-03-18")]
        XCTAssertEqual(SnackStats.weekCount(todayKey: "2027-03-18", logs: logs), 3)
        XCTAssertEqual(SnackStats.doneDays(logs), ["2027-03-14", "2027-03-15", "2027-03-18"])
    }

    func testStreakCountsBackFromTodayAndSkipsRestedWeekends() {
        let since = "2027-02-19"
        // 월~목 + 지난주 목·금(주말은 쉼) = 6일
        let done: Set<String> = ["2027-03-11", "2027-03-12", "2027-03-15", "2027-03-16", "2027-03-17", "2027-03-18"]
        XCTAssertEqual(SnackStats.streak(todayKey: "2027-03-18", doneDays: done, since: since), 6)
        // 오늘 아직 안 했으면 어제부터 센다.
        XCTAssertEqual(SnackStats.streak(todayKey: "2027-03-18", doneDays: done.subtracting(["2027-03-18"]), since: since), 5)
        // 평일 하루를 쉬면 끊긴다.
        XCTAssertEqual(SnackStats.streak(todayKey: "2027-03-18", doneDays: done.subtracting(["2027-03-16"]), since: since), 2)
        // 주말에 한 날은 센다.
        XCTAssertEqual(SnackStats.streak(todayKey: "2027-03-18", doneDays: done.union(["2027-03-14"]), since: since), 7)
        // 불러온 범위보다 앞은 보지 않는다.
        XCTAssertEqual(SnackStats.streak(todayKey: "2027-03-18", doneDays: done, since: "2027-03-15"), 4)
        XCTAssertEqual(SnackStats.streak(todayKey: "2027-03-18", doneDays: [], since: since), 0)
    }
}
