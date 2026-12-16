import XCTest
@testable import DFET

private typealias MoveRecord = SnackInsights.MoveRecord
private typealias DayCount = SnackInsights.DayCount
private typealias SlotRate = SnackInsights.SlotRate

private func exercise(_ id: String, _ title: String, _ seconds: Int, _ part: BodyPart, _ difficulty: Difficulty) -> Exercise {
    Exercise(id: id, title: title, durationSeconds: seconds, bodyPart: part, difficulty: difficulty,
             equipment: nil, tags: [], steps: [], caution: nil, videoURL: nil, thumbnailURL: nil)
}

private func snack(_ date: String, _ slot: SnackSlot, _ session: String, _ feeling: Feeling? = nil, completed: Bool = true) -> SnackLog {
    SnackLog(date: date, slot: slot, sessionID: session, completed: completed, feeling: feeling)
}

private func library(_ date: String, _ exerciseID: String, _ feeling: Feeling? = nil) -> SnackLog {
    SnackLog(date: date, slot: nil, exerciseID: exerciseID, completed: true, feeling: feeling, source: .library,
             entryID: "\(date)-\(exerciseID)")
}

/// Android `SnackInsightsTest.kt`와 같은 경우를 검사한다. 2027-03-18은 목요일이다.
final class SnackInsightsTests: XCTestCase {
    private let catalog = [
        exercise("neck", "목 늘리기", 60, .neckShoulder, .easy),
        exercise("squat", "스쿼트", 120, .lowerBody, .normal),
        exercise("stretch", "다리 늘리기", 60, .lowerBody, .easy),
        exercise("breath", "호흡", 120, .fullBody, .easy),
    ]

    // s-a: 목 30초, 스쿼트 40초, 목 30초(같은 동작 두 번), 동작 사이 15초 → 130초
    // s-b: 다리 늘리기 60초, 호흡 60초, 동작 사이 20초 → 140초
    private let sessions = [
        SnackSession(id: "s-a", title: "A", restSeconds: 15, moves: [
            SnackSession.Move(exerciseID: "neck", seconds: 30),
            SnackSession.Move(exerciseID: "squat", seconds: 40),
            SnackSession.Move(exerciseID: "neck", seconds: 30),
        ]),
        SnackSession(id: "s-b", title: "B", restSeconds: 20, moves: [
            SnackSession.Move(exerciseID: "stretch", seconds: 60),
            SnackSession.Move(exerciseID: "breath", seconds: 60),
        ]),
    ]

    // 받은 순서를 섞어 둔다: 날짜·시간대 순으로 다시 놓는지 본다.
    private let logs = [
        library("2027-03-16", "neck", .hard), // 같은 날 점심 스낵보다 뒤
        snack("2027-03-16", .lunch, "s-a", .easy),
        snack("2027-03-04", .lunch, "s-b"),
        snack("2027-03-15", .morning, "s-a", .okay),
        snack("2027-03-04", .morning, "s-a", .easy),
        snack("2027-03-15", .afternoon, "s-b", .hard),
        snack("2027-03-10", .morning, "s-a", completed: false), // 건너뜀: 세지 않는다
        library("2027-03-09", "squat", .hard),
        library("2027-03-17", "gone"), // 목록에 없는 운동
    ]

    func testMoveRecordsCountEachMoveOncePerLogInDateOrder() {
        let records = SnackInsights.moveRecords(logs: logs, sessions: sessions)
        XCTAssertEqual(records, [
            "neck": MoveRecord(firstDate: "2027-03-04", lastDate: "2027-03-16", count: 4, recentFeelings: [.hard, .easy, .okay, .easy]),
            "squat": MoveRecord(firstDate: "2027-03-04", lastDate: "2027-03-16", count: 4, recentFeelings: [.easy, .okay, .hard, .easy]),
            "stretch": MoveRecord(firstDate: "2027-03-04", lastDate: "2027-03-15", count: 2, recentFeelings: [.hard]),
            "breath": MoveRecord(firstDate: "2027-03-04", lastDate: "2027-03-15", count: 2, recentFeelings: [.hard]),
            "gone": MoveRecord(firstDate: "2027-03-17", lastDate: "2027-03-17", count: 1, recentFeelings: []),
        ])
        // 모은 카드는 목록에 있는 운동만, 목록 순서대로.
        XCTAssertEqual(SnackInsights.collected(records, in: catalog).map(\.id), ["neck", "squat", "stretch", "breath"])
        XCTAssertEqual(SnackInsights.bodyPartCounts(records, catalog: catalog),
                       [.neckShoulder: 4, .back: 0, .lowerBody: 6, .upperBody: 0, .fullBody: 2])
    }

    func testRecentFeelingsKeepTheNewestFive() {
        let feelings: [Feeling] = [.easy, .okay, .hard, .easy, .okay, .hard, .easy]
        let week = feelings.enumerated().map { index, feeling in library("2027-03-0\(index + 1)", "neck", feeling) }
        XCTAssertEqual(SnackInsights.moveRecords(logs: week, sessions: sessions)["neck"],
                       MoveRecord(firstDate: "2027-03-01", lastDate: "2027-03-07", count: 7, recentFeelings: [.easy, .hard, .okay, .easy, .hard]))
    }

    func testStorageListsFollowTheLatestFeelingInCatalogOrder() {
        let records = SnackInsights.moveRecords(logs: logs, sessions: sessions)
        // 가장 최근 느낌: 목은 '어려워요'(운동 목록), 스쿼트는 '쉬웠어요'(점심 스낵), 다리 늘리기·호흡은 '어려워요'(오후 스낵).
        XCTAssertEqual(SnackInsights.hardMoves(records, in: catalog).map(\.id), ["neck", "stretch", "breath"])
        // 운동 목록 기록만 있으면 다리 늘리기와 호흡은 아직 안 해 봐서 모은 동작(공개한 동작)에 없다.
        let early = SnackInsights.moveRecords(logs: logs.filter { $0.exerciseID != nil }, sessions: sessions)
        XCTAssertEqual(SnackInsights.hardMoves(early, in: catalog).map(\.id), ["neck", "squat"])
        XCTAssertEqual(SnackInsights.collected(early, in: catalog).map(\.id), ["neck", "squat"])
    }

    func testMovedSecondsUseThePlayerLengthAndSkipUnknownOnes() {
        // 스낵 A 세 번(390) + 스낵 B 두 번(280) + 목 60 + 스쿼트 120 + 모르는 운동 0. 건너뛴 기록은 빼요.
        XCTAssertEqual(SnackInsights.totalMovedSeconds(logs: logs, sessions: sessions, catalog: catalog), 850)
        let missing = SnackLog(date: "2027-03-18", slot: .morning, sessionID: "missing", completed: true)
        XCTAssertEqual(SnackInsights.totalMovedSeconds(logs: [missing], sessions: sessions, catalog: catalog), 0)
    }

    private let week = [
        snack("2027-03-14", .morning, "s-a"), // 지난주 일요일
        snack("2027-03-15", .morning, "s-a"),
        snack("2027-03-15", .afternoon, "s-b"),
        snack("2027-03-16", .lunch, "s-a"),
        snack("2027-03-17", .morning, "s-a", completed: false),
        library("2027-03-17", "neck"),
        snack("2027-03-18", .morning, "s-b"),
    ]

    func testWeekSnackCountCountsWeekdaySnacksOnly() {
        XCTAssertEqual(SnackInsights.weekSnackCount(todayKey: "2027-03-18", logs: week), 4)
        // 토요일에 한 스낵은 목표(평일 15번)에 넣지 않는다.
        XCTAssertEqual(SnackInsights.weekSnackCount(todayKey: "2027-03-21", logs: week + [snack("2027-03-20", .morning, "s-a")]), 4)
        XCTAssertEqual(SnackInsights.weeklyTarget, 15)
    }

    func testDailySnackCountsRunOldestFirst() {
        XCTAssertEqual(SnackInsights.dailySnackCounts(todayKey: "2027-03-18", days: 7, logs: week), [
            DayCount(date: "2027-03-12", count: 0), DayCount(date: "2027-03-13", count: 0), DayCount(date: "2027-03-14", count: 1),
            DayCount(date: "2027-03-15", count: 2), DayCount(date: "2027-03-16", count: 1), DayCount(date: "2027-03-17", count: 0),
            DayCount(date: "2027-03-18", count: 1),
        ])
    }

    func testSlotRatesUseTheWeekdaysOfTheLastTwoWeeksBeforeToday() {
        let history = [
            snack("2027-03-01", .morning, "s-a"), // 첫 기록: 기간(03-04~03-17) 밖
            snack("2027-03-04", .morning, "s-a"),
            snack("2027-03-05", .morning, "s-a"),
            snack("2027-03-05", .lunch, "s-b"),
            snack("2027-03-06", .morning, "s-a"), // 토요일: 빼요
            snack("2027-03-09", .morning, "s-a", completed: false),
            snack("2027-03-10", .afternoon, "s-b"),
            snack("2027-03-16", .morning, "s-a"),
            snack("2027-03-17", .lunch, "s-b"),
            library("2027-03-17", "neck"),
            snack("2027-03-18", .morning, "s-a"), // 오늘: 빼요
        ]
        XCTAssertEqual(SnackInsights.slotRates(todayKey: "2027-03-18", logs: history),
                       [.morning: SlotRate(done: 3, days: 10), .lunch: SlotRate(done: 2, days: 10), .afternoon: SlotRate(done: 1, days: 10)])
        // 이번 주 화요일에 처음 쓴 사람: 화·수 이틀만 센다.
        let newcomer = [
            snack("2027-03-16", .morning, "s-a"),
            snack("2027-03-17", .morning, "s-a"),
            snack("2027-03-17", .lunch, "s-b"),
        ]
        XCTAssertEqual(SnackInsights.slotRates(todayKey: "2027-03-18", logs: newcomer),
                       [.morning: SlotRate(done: 2, days: 2), .lunch: SlotRate(done: 1, days: 2), .afternoon: SlotRate(done: 0, days: 2)])
        // 오늘 처음 썼거나 기록이 없으면 셀 날이 없다.
        let none = Dictionary(uniqueKeysWithValues: SnackSlot.allCases.map { ($0, SlotRate(done: 0, days: 0)) })
        XCTAssertEqual(SnackInsights.slotRates(todayKey: "2027-03-18", logs: [snack("2027-03-18", .morning, "s-a")]), none)
        XCTAssertEqual(SnackInsights.slotRates(todayKey: "2027-03-18", logs: []), none)
    }

    func testAverageMovedSecondsStartsAtTheFirstLog() {
        // 첫 기록 03-14부터 오늘까지 5일: 130 + 130 + 140 + 130 + 목 60 + 140 = 730초 → 하루 146초. 건너뛴 기록은 빼요.
        XCTAssertEqual(SnackInsights.averageMovedSeconds(todayKey: "2027-03-18", days: 14, logs: week,
                                                         sessions: sessions, catalog: catalog), 146)
        // 최근 3일(03-16~03-18): 130 + 60 + 140 = 330초 → 110초.
        XCTAssertEqual(SnackInsights.averageMovedSeconds(todayKey: "2027-03-18", days: 3, logs: week,
                                                         sessions: sessions, catalog: catalog), 110)
        // 14일(03-05~03-18) 밖의 03-04 기록은 빼고 14일로 나눈다: 580 / 14 = 41.4 → 41초.
        XCTAssertEqual(SnackInsights.averageMovedSeconds(todayKey: "2027-03-18", days: 14, logs: logs,
                                                         sessions: sessions, catalog: catalog), 41)
        XCTAssertEqual(SnackInsights.averageMovedSeconds(todayKey: "2027-03-18", days: 14, logs: [],
                                                         sessions: sessions, catalog: catalog), 0)
        // 오늘 처음 쓰고 건너뛰기만 했으면 0.
        XCTAssertEqual(SnackInsights.averageMovedSeconds(todayKey: "2027-03-18", days: 14,
                                                         logs: [snack("2027-03-18", .morning, "s-a", completed: false)],
                                                         sessions: sessions, catalog: catalog), 0)
    }

    func testNewCardsAreTheSnackMovesNoCardOpeningLogHasYet() {
        let snackA = ["neck", "squat", "neck"]
        let snackB = ["stretch", "breath"]
        // 처음이면 스낵 동작 전부(같은 동작은 한 번, 스낵 순서대로).
        XCTAssertEqual(SnackInsights.newCards(moveIDs: snackA, before: [], sessions: sessions), ["neck", "squat"])
        // 전에 연 동작은 빼요. 운동 목록에서 한 동작도, 이 규칙 전 기록(onTime 없음)도 연 것으로 쳐요.
        XCTAssertEqual(SnackInsights.newCards(moveIDs: snackA, before: [library("2027-03-09", "squat")], sessions: sessions), ["neck"])
        let morning = snack("2027-03-04", .morning, "s-a")
        XCTAssertEqual(SnackInsights.newCards(moveIDs: snackB, before: [morning], sessions: sessions), ["stretch", "breath"])
        XCTAssertEqual(SnackInsights.newCards(moveIDs: snackA, before: [morning], sessions: sessions), [])
        // 건너뛴 기록과 늦게 한 시간대 스낵은 카드를 열지 않았으니 다시 새 카드예요.
        let skipped = snack("2027-03-10", .morning, "s-a", completed: false)
        var late = snack("2027-03-16", .lunch, "s-a")
        late.onTime = false
        XCTAssertEqual(SnackInsights.newCards(moveIDs: snackA, before: [skipped, late], sessions: sessions), ["neck", "squat"])
        // 같은 날 같은 시간대를 제시간에 한 기록이 있으면(다시 하기) 새 카드가 없어요.
        var onTime = snack("2027-03-18", .morning, "s-a")
        onTime.onTime = true
        XCTAssertEqual(SnackInsights.newCards(moveIDs: snackA, before: [onTime], sessions: sessions), [])
    }

    func testDurationTextDropsSecondsPastAnHour() {
        XCTAssertEqual([0, 45, 60, 146, 3600, 8040, 8059].map(SnackInsights.durationText(seconds:)),
                       ["0분", "45초", "1분", "2분 26초", "1시간", "2시간 14분", "2시간 14분"])
    }

    func testSlotRatePercentRoundsHalfUp() {
        let rates = [SlotRate(done: 3, days: 10), SlotRate(done: 2, days: 3), SlotRate(done: 1, days: 2),
                     SlotRate(done: 1, days: 8), SlotRate(done: 0, days: 0)]
        XCTAssertEqual(rates.map(\.percent), [30, 67, 50, 13, 0])
    }
}
