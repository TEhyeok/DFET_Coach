import Foundation

/// 스낵 운동 편성. 형식은 `contracts/snack/program.schema.json`.
/// 그날 운동 = days[(그날 − startDate 일수) mod days 개수]. Android `SnackProgram`과 같다.
struct SnackProgram: Decodable, Sendable, Equatable {
    let id: String
    let title: String
    let startDate: String
    let days: [[SnackSlot: String]]

    /// 그날 시간대별 운동 ID.
    func exerciseIDs(dateKey: String) -> [SnackSlot: String] {
        guard !days.isEmpty else { return [:] }
        let n = days.count
        let index = ((DayKey.daysBetween(startDate, dateKey) % n) + n) % n
        return days[index]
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

/// 편성 + 이용자 시각 → 그날의 시간대별 운동.
enum SnackSchedule {
    static func plans(dateKey: String, program: SnackProgram, settings: AlarmSettings, catalog: [Exercise]) -> [SlotPlan] {
        let byID = Dictionary(uniqueKeysWithValues: catalog.map { ($0.id, $0) })
        let ids = program.exerciseIDs(dateKey: dateKey)
        return SnackSlot.allCases
            .filter { settings.slotsOn.contains($0) }
            .compactMap { slot in
                ids[slot].flatMap { byID[$0] }.map { SlotPlan(slot: slot, time: settings.time(slot), exercise: $0) }
            }
            .sorted { $0.time < $1.time }
    }
}
