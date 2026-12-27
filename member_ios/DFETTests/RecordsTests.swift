import XCTest
@testable import DFET

/// 기록 탭 계산. Android `RecordsCalendarTest`와 같은 예시를 쓴다.
final class RecordsCalendarTests: XCTestCase {
    func testMonthsMoveAcrossYears() {
        XCTAssertEqual(RecordsCalendar.month(of: "2027-03-18"), "2027-03")
        XCTAssertEqual(RecordsCalendar.plusMonths("2027-01", -1), "2026-12")
        XCTAssertEqual(RecordsCalendar.plusMonths("2026-12", 1), "2027-01")
        XCTAssertEqual(RecordsCalendar.lastDay("2028-02"), "2028-02-29")
        XCTAssertEqual(RecordsCalendar.lastDay("2027-02"), "2027-02-28")
        XCTAssertEqual(RecordsCalendar.title("2027-03"), "2027년 3월")
        XCTAssertEqual(RecordsCalendar.dayTitle("2027-03-18"), "3월 18일 목요일")
    }

    /// 2027년 3월 1일은 월요일이라 앞 빈칸이 없고, 31일(수) 뒤로 4칸을 채운다.
    func testCellsStartOnMondayAndFillWholeWeeks() {
        let cells = RecordsCalendar.cells(month: "2027-03", todayKey: "2027-03-18", doneDays: ["2027-03-17", "2027-03-18"])
        XCTAssertEqual(cells.count, 35)
        XCTAssertEqual(cells.first?.key, "2027-03-01")
        XCTAssertEqual(cells[30].key, "2027-03-31")
        XCTAssertNil(cells[31].key)
        XCTAssertEqual(cells.filter(\.done).map(\.key), ["2027-03-17", "2027-03-18"])
        XCTAssertEqual(cells.filter(\.isToday).map(\.key), ["2027-03-18"])
        XCTAssertEqual(cells.filter(\.isFuture).count, 13)

        // 2027년 4월 1일은 목요일: 앞에 빈칸 3개.
        let april = RecordsCalendar.cells(month: "2027-04", todayKey: "2027-03-18", doneDays: [])
        XCTAssertEqual(april.prefix(3).map(\.key), [nil, nil, nil])
        XCTAssertEqual(april[3].key, "2027-04-01")
        XCTAssertEqual(april.count % 7, 0)
    }

    func testMonthCountAndDefaultDay() {
        let logs = [
            SnackLog(date: "2027-02-26", slot: .morning, sessionID: "w01-morning", completed: true),
            SnackLog(date: "2027-03-02", slot: .morning, sessionID: "w01-morning", completed: true),
            SnackLog(date: "2027-03-02", slot: .lunch, sessionID: "w01-lunch", completed: false),
        ]
        XCTAssertEqual(RecordsCalendar.monthCount(logs, month: "2027-03"), 1)
        XCTAssertEqual(RecordsCalendar.defaultDay(month: "2027-03", todayKey: "2027-03-18", doneDays: []), "2027-03-18")
        XCTAssertEqual(RecordsCalendar.defaultDay(month: "2027-02", todayKey: "2027-03-18", doneDays: ["2027-02-10", "2027-02-26"]), "2027-02-26")
        XCTAssertEqual(RecordsCalendar.defaultDay(month: "2027-01", todayKey: "2027-03-18", doneDays: []), "2027-01-01")
    }

    func testEntriesListSlotsInOrderThenLibraryWithNamesAndMinutes() {
        let logs = [
            SnackLog(date: "2027-03-18", slot: nil, exerciseID: "squat", completed: true, source: .library, entryID: "e1"),
            SnackLog(date: "2027-03-18", slot: .lunch, sessionID: "w03-lunch", completed: true, feeling: .okay),
            SnackLog(date: "2027-03-18", slot: .morning, sessionID: "w03-morning", completed: true),
            SnackLog(date: "2027-03-18", slot: nil, exerciseID: "unknown-move", completed: false, source: .library, entryID: "e2"),
        ]
        let entries = RecordsCalendar.entries(logs, catalog: ExerciseCatalog.bundled, sessions: SessionCatalog.bundled)
        XCTAssertEqual(entries.map(\.id), ["2027-03-18_morning", "2027-03-18_lunch", "e1", "e2"])
        XCTAssertEqual(entries[1].title, "다리부터 몸통까지")
        XCTAssertEqual(entries[1].detail, "점심 스낵 · 4분")
        XCTAssertEqual(entries[1].exerciseID, "calf-raise")
        XCTAssertEqual(entries[2].title, "맨몸 스쿼트")
        XCTAssertEqual(entries[2].detail, "라이브러리 · 1분")
        XCTAssertEqual(entries[3].title, "운동")
        XCTAssertEqual(entries[3].detail, "라이브러리 · 건너뜀")
        XCTAssertTrue(entries[0].canSetFeeling)
        XCTAssertFalse(entries[3].canSetFeeling)
    }
}

@MainActor
final class RecordsModelTests: XCTestCase {
    /// 2027-03-18(목) 12:00 서울.
    private let noon = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 0))

    private func repository() -> PreviewSnackRepository {
        // 3월 1일(월)부터 오늘까지 평일 아침마다 한 것으로 채운다. 2월에는 기록이 없다.
        PreviewSnackRepository(settings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true)),
                               seedDays: { $0 >= "2027-03-01" && $0 <= "2027-03-18" && DayKey.isoWeekday($0) <= 5 })
    }

    func testLoadShowsThisWeekStreakAndTodaysEntries() async {
        let model = RecordsModel(repository: repository(), now: { [noon] in noon })
        await model.load()
        XCTAssertNil(model.loadError)
        XCTAssertEqual(model.month, "2027-03")
        XCTAssertEqual(model.weekCount, 4)
        XCTAssertEqual(model.week.map(\.done), [true, true, true, true, false, false, false])
        // 3월 1일(월)부터 평일 14일. 주말은 건너뛰고, 2월 26일(금)에 끊긴다.
        XCTAssertEqual(model.streak, 14)
        XCTAssertEqual(model.monthCount, 14)
        XCTAssertEqual(model.selectedKey, "2027-03-18")
        XCTAssertEqual(model.entries.map(\.title), ["서서 몸 깨우기"])
        XCTAssertFalse(model.canShowNextMonth)
    }

    func testFutureDaysCannotBeSelectedAndMonthsMove() async {
        let model = RecordsModel(repository: repository(), now: { [noon] in noon })
        await model.load()
        model.select("2027-03-20")
        XCTAssertEqual(model.selectedKey, "2027-03-18")
        model.select("2027-03-13")
        XCTAssertEqual(model.entries, [])

        await model.showMonth(-1)
        XCTAssertEqual(model.month, "2027-02")
        // 그 달에 운동한 날이 없으면 1일.
        XCTAssertEqual(model.selectedKey, "2027-02-01")
        XCTAssertTrue(model.canShowNextMonth)
        await model.showMonth(1)
        XCTAssertEqual(model.month, "2027-03")
        XCTAssertEqual(model.selectedKey, "2027-03-18")
        await model.showMonth(1)
        XCTAssertEqual(model.month, "2027-03")
    }

    func testOpensADayFromTheHomeWeekEvenInTheLastMonth() async {
        // 2027-04-01(목): 이번 주 월요일은 3월 29일이다.
        let april = DayKey.date("2027-04-01", at: ClockTime(hour: 12, minute: 0))
        let store = PreviewSnackRepository(settings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true)),
                                           seedDays: { $0 >= "2027-03-29" && $0 <= "2027-04-01" })
        let model = RecordsModel(repository: store, now: { april }, day: "2027-03-29")
        await model.load()
        XCTAssertEqual(model.month, "2027-03")
        XCTAssertEqual(model.selectedKey, "2027-03-29")
        XCTAssertEqual(model.entries.count, 1)
        // 날을 주지 않으면 오늘, 앞으로 올 날을 주면 오늘을 연다.
        let plain = RecordsModel(repository: store, now: { april })
        XCTAssertEqual(plain.month, "2027-04")
        XCTAssertEqual(plain.selectedKey, "2027-04-01")
        let future = RecordsModel(repository: store, now: { april }, day: "2027-04-02")
        XCTAssertEqual(future.month, "2027-04")
        XCTAssertEqual(future.selectedKey, "2027-04-01")
    }

    func testFeelingIsSavedOnTheSameRecord() async throws {
        let store = repository()
        let model = RecordsModel(repository: store, now: { [noon] in noon })
        await model.load()
        let entry = try XCTUnwrap(model.entries.first)
        await model.setFeeling(entry, .hard)
        XCTAssertEqual(model.entries.first?.log.feeling, .hard)
        let saved = try await store.logs(dateKey: "2027-03-18")
        XCTAssertEqual(saved.map(\.feeling), [.hard])
        XCTAssertEqual(saved.count, 1)
    }
}
