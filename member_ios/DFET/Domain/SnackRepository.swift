import Foundation

/// 데이터 출처를 감춘다. 지금은 미리보기 데이터, PR 4에서 Firestore 구현을 붙인다.
/// 날짜는 모두 서울 기준 "yyyy-MM-dd" 키로 주고받는다.
protocol SnackRepository: Sendable {
    func todayPlans(dateKey: String) async throws -> [SlotPlan]
    func logs(dateKey: String) async throws -> [SnackLog]
    func exercises() async throws -> [Exercise]
    /// 같은 날짜·시간대 기록은 덮어쓴다. 시간대가 없는 기록(운동 목록)은 쌓인다.
    func save(_ log: SnackLog) async throws
    func favoriteIDs() async throws -> Set<String>
    func setFavorite(_ exerciseID: String, _ isFavorite: Bool) async throws
}

/// 화면 확인용 메모리 저장소. 운동은 `contracts/snack/fixtures/exercises.json`을 번들에서 읽는다.
/// 앱을 끄면 기록이 사라진다.
actor PreviewSnackRepository: SnackRepository {
    private let catalog: [Exercise]
    private var logsByDate: [String: [SnackLog]] = [:]
    private var favorites: Set<String> = ["chair-squat"]
    private let seedCompleted: Set<SnackSlot>

    init(catalog: [Exercise] = ExerciseCatalog.bundled, completedSlots: Set<SnackSlot> = [.morning]) {
        self.catalog = catalog
        self.seedCompleted = completedSlots
    }

    func todayPlans(dateKey: String) async throws -> [SlotPlan] {
        Self.samplePlans(catalog)
    }

    func logs(dateKey: String) async throws -> [SnackLog] {
        if logsByDate[dateKey] == nil {
            logsByDate[dateKey] = Self.samplePlans(catalog).filter { seedCompleted.contains($0.slot) }.map {
                SnackLog(date: dateKey, slot: $0.slot, exerciseID: $0.exercise.id, completed: true)
            }
        }
        return logsByDate[dateKey] ?? []
    }

    func exercises() async throws -> [Exercise] { catalog }

    func save(_ log: SnackLog) async throws {
        var day = try await logs(dateKey: log.date)
        if let slot = log.slot, let index = day.firstIndex(where: { $0.slot == slot }) {
            day[index] = log
        } else {
            day.append(log)
        }
        logsByDate[log.date] = day
    }

    func favoriteIDs() async throws -> Set<String> { favorites }

    func setFavorite(_ exerciseID: String, _ isFavorite: Bool) async throws {
        if isFavorite { favorites.insert(exerciseID) } else { favorites.remove(exerciseID) }
    }

    /// 와이어프레임의 자리 표시 편성: 09:00 / 12:30 / 16:00.
    static func samplePlans(_ catalog: [Exercise]) -> [SlotPlan] {
        let byID = Dictionary(uniqueKeysWithValues: catalog.map { ($0.id, $0) })
        let picks: [(SnackSlot, ClockTime, String)] = [
            (.morning, ClockTime(hour: 9, minute: 0), "neck-shoulder-stretch"),
            (.lunch, ClockTime(hour: 12, minute: 30), "chair-squat"),
            (.afternoon, ClockTime(hour: 16, minute: 0), "march-in-place"),
        ]
        return picks.compactMap { slot, time, id in
            byID[id].map { SlotPlan(slot: slot, time: time, exercise: $0) }
        }
    }
}

/// 날짜 키 "yyyy-MM-dd"(서울 시간). 기록 문서 ID와 딥링크에 쓴다.
enum DayKey {
    static let timeZone = TimeZone(identifier: "Asia/Seoul")!

    static func string(from date: Date) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year!, c.month!, c.day!)
    }

    static func isValid(_ text: String) -> Bool {
        text.range(of: #"^\d{4}-\d{2}-\d{2}$"#, options: .regularExpression) != nil
    }
}
