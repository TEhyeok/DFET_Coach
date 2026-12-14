import Foundation

/// 데이터 출처를 감춘다. 앱은 Firestore(`Data/FirestoreStores.swift`), 미리보기·테스트는 아래 메모리 저장소.
/// 날짜는 모두 서울 기준 "yyyy-MM-dd" 키로 주고받는다.
protocol SnackRepository: Sendable {
    /// 그날의 시간대별 운동(편성 + 이용자가 고른 시각). 켠 시간대만.
    func plans(dateKey: String) async throws -> [SlotPlan]
    func logs(dateKey: String) async throws -> [SnackLog]
    func exercises() async throws -> [Exercise]
    /// 같은 문서 ID(`documentID`)의 기록은 덮어쓰고, 나머지는 쌓인다.
    func save(_ log: SnackLog) async throws
    func favoriteIDs() async throws -> Set<String>
    func setFavorite(_ exerciseID: String, _ isFavorite: Bool) async throws
}

/// 화면 확인용 메모리 저장소. 운동·편성은 `contracts/snack/fixtures/`를 번들에서 읽는다.
/// 앱을 끄면 기록이 사라진다(알림 설정은 따로 기기에 남는다).
actor PreviewSnackRepository: SnackRepository {
    private let catalog: [Exercise]
    private let program: SnackProgram
    private let settings: any AlarmSettingsStore
    private var logsByDate: [String: [SnackLog]] = [:]
    private var favorites: Set<String> = ["chair-squat"]
    private let seedCompleted: Set<SnackSlot>

    init(
        catalog: [Exercise] = ExerciseCatalog.bundled,
        program: SnackProgram = SnackProgram.bundled,
        settings: any AlarmSettingsStore = InMemoryAlarmSettingsStore(),
        completedSlots: Set<SnackSlot> = [.morning]
    ) {
        self.catalog = catalog
        self.program = program
        self.settings = settings
        self.seedCompleted = completedSlots
    }

    func plans(dateKey: String) async throws -> [SlotPlan] {
        SnackSchedule.plans(dateKey: dateKey, program: program, settings: settings.load(), catalog: catalog)
    }

    func logs(dateKey: String) async throws -> [SnackLog] {
        if logsByDate[dateKey] == nil {
            let plans = SnackSchedule.plans(dateKey: dateKey, program: program, settings: settings.load(), catalog: catalog)
            logsByDate[dateKey] = plans.filter { seedCompleted.contains($0.slot) }.map {
                SnackLog(date: dateKey, slot: $0.slot, exerciseID: $0.exercise.id, completed: true)
            }
        }
        return logsByDate[dateKey] ?? []
    }

    func exercises() async throws -> [Exercise] { catalog }

    func save(_ log: SnackLog) async throws {
        var day = try await logs(dateKey: log.date)
        if let id = log.documentID, let index = day.firstIndex(where: { $0.documentID == id }) {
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

    static var calendar: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = timeZone
        return c
    }

    /// 그날 그 시각(서울)의 순간. 시각을 안 주면 0시.
    static func date(_ key: String, at time: ClockTime = ClockTime(hour: 0, minute: 0)) -> Date {
        let parts = key.split(separator: "-").compactMap { Int($0) }
        let c = DateComponents(year: parts[0], month: parts[1], day: parts[2], hour: time.hour, minute: time.minute)
        return calendar.date(from: c)!
    }

    static func plusDays(_ key: String, _ days: Int) -> String {
        string(from: calendar.date(byAdding: .day, value: days, to: date(key))!)
    }

    /// 두 날짜 키 사이의 일수(to − from).
    static func daysBetween(_ from: String, _ to: String) -> Int {
        calendar.dateComponents([.day], from: date(from), to: date(to)).day!
    }

    /// 1(월) ~ 7(일).
    static func isoWeekday(_ key: String) -> Int {
        let weekday = calendar.component(.weekday, from: date(key)) // 1 = 일요일
        return (weekday + 5) % 7 + 1
    }

    static func clockTime(_ date: Date) -> ClockTime {
        let c = calendar.dateComponents([.hour, .minute], from: date)
        return ClockTime(hour: c.hour ?? 0, minute: c.minute ?? 0)
    }
}
