import Foundation

/// 스낵 운동 편성. 형식은 `contracts/snack/program.schema.json`.
/// 그날 스낵 = days[(그날 − startDate 일수) mod days 개수]. Android `SnackProgram`과 같다.
struct SnackProgram: Decodable, Sendable, Equatable {
    let id: String
    let title: String
    let startDate: String
    let days: [[SnackSlot: String]]

    /// 그날이 편성의 몇 번째 날인지(0부터, 끝나면 처음부터 다시). 편성이 비었으면 nil.
    func dayIndex(dateKey: String) -> Int? {
        guard !days.isEmpty else { return nil }
        let n = days.count
        return ((DayKey.daysBetween(startDate, dateKey) % n) + n) % n
    }

    /// 편성 전체 주 수(112일이면 16).
    var weekCount: Int { (days.count + 6) / 7 }

    /// 그날이 편성의 몇 주차인지(1부터). 홈 큰 제목과 분석 '이번 학기'가 같이 쓴다. 편성이 비었으면 nil.
    func week(dateKey: String) -> Int? {
        dayIndex(dateKey: dateKey).map { $0 / 7 + 1 }
    }

    /// 그날 시간대별 스낵(동작 묶음) ID.
    func sessionIDs(dateKey: String) -> [SnackSlot: String] {
        dayIndex(dateKey: dateKey).map { days[$0] } ?? [:]
    }

    private struct File: Decodable {
        let program: SnackProgram
    }

    static func decode(_ data: Data) throws -> SnackProgram {
        try JSONDecoder().decode(File.self, from: data).program
    }

    /// 번들의 `contracts/snack/fixtures/program.json`.
    static let bundled: SnackProgram = {
        guard let url = Bundle.main.url(forResource: "program", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let program = try? decode(data) else {
            assertionFailure("program.json이 번들에 없거나 형식이 맞지 않아요")
            return SnackProgram(id: "empty", title: "", startDate: "2027-03-01", days: [])
        }
        return program
    }()
}

/// 편성 + 이용자 시각 → 그날의 시간대별 스낵.
enum SnackSchedule {
    static func plans(dateKey: String, program: SnackProgram, settings: AlarmSettings,
                      catalog: [Exercise], sessions: [SnackSession]) -> [SlotPlan] {
        let exercises = Dictionary(catalog.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let byID = Dictionary(sessions.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let ids = program.sessionIDs(dateKey: dateKey)
        return SnackSlot.allCases
            .filter { settings.slotsOn.contains($0) }
            .compactMap { slot in
                ids[slot].flatMap { byID[$0] }?.routine(exercises: exercises)
                    .map { SlotPlan(slot: slot, time: settings.time(slot), routine: $0) }
            }
            .sorted { $0.time < $1.time }
    }
}
