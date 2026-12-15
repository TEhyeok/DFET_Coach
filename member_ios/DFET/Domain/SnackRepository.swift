import Foundation

/// 데이터 출처를 감춘다. 앱은 Firestore(`Data/FirestoreStores.swift`), 미리보기·테스트는 아래 메모리 저장소.
/// 날짜는 모두 서울 기준 "yyyy-MM-dd" 키로 주고받는다.
protocol SnackRepository: Sendable {
    /// 그날의 시간대별 스낵(편성 + 이용자가 고른 시각). 켠 시간대만.
    func plans(dateKey: String) async throws -> [SlotPlan]
    func logs(dateKey: String) async throws -> [SnackLog]
    /// `from`부터 `to`까지(둘 다 포함) 날짜의 기록. 완료 화면의 이번 주·연속 일수에 쓴다.
    func logs(from: String, to: String) async throws -> [SnackLog]
    func exercises() async throws -> [Exercise]
    /// 스낵(동작 묶음) 목록. 운동 기록이 스낵 이름을, 보관함·분석이 스낵에 든 동작을 찾는다.
    func sessions() async throws -> [SnackSession]
    /// 같은 문서 ID(`documentID`)의 기록은 덮어쓰고, 나머지는 쌓인다.
    func save(_ log: SnackLog) async throws
    /// 기록의 느낌만 바꾼다(같은 문서, 다른 필드는 그대로). 문서 ID가 없는 기록은 건너뛴다.
    func setFeeling(_ feeling: Feeling, for log: SnackLog) async throws
    func favoriteIDs() async throws -> Set<String>
    func setFavorite(_ exerciseID: String, _ isFavorite: Bool) async throws
}

/// 화면 확인용 메모리 저장소. 운동·스낵·편성은 `contracts/snack/fixtures/`를 번들에서 읽는다.
/// 앱을 끄면 기록이 사라진다(알림 설정은 따로 기기에 남는다).
actor PreviewSnackRepository: SnackRepository {
    private let catalog: [Exercise]
    private let sessionCatalog: [SnackSession]
    private let program: SnackProgram
    private let settings: any AlarmSettingsStore
    private var logsByDate: [String: [SnackLog]] = [:]
    private var favorites: Set<String> = ["chair-squat", "wall-push-up"]
    private let seedCompleted: Set<SnackSlot>
    private let seedDays: @Sendable (String) -> Bool

    /// 처음 읽는 날마다 `completedSlots` 시간대를 완료한 것으로 채운다(지난 기록이 있는 화면을 보려고).
    /// `seedDays`가 false인 날(예: 앞으로 올 날)은 채우지 않는다.
    init(
        catalog: [Exercise] = ExerciseCatalog.bundled,
        sessions: [SnackSession] = SessionCatalog.bundled,
        program: SnackProgram = SnackProgram.bundled,
        settings: any AlarmSettingsStore = InMemoryAlarmSettingsStore(),
        completedSlots: Set<SnackSlot> = [.morning],
        seedDays: @escaping @Sendable (String) -> Bool = { _ in true }
    ) {
        self.catalog = catalog
        self.sessionCatalog = sessions
        self.program = program
        self.settings = settings
        self.seedCompleted = completedSlots
        self.seedDays = seedDays
    }

    func plans(dateKey: String) async throws -> [SlotPlan] {
        SnackSchedule.plans(dateKey: dateKey, program: program, settings: settings.load(), catalog: catalog, sessions: sessionCatalog)
    }

    func logs(dateKey: String) async throws -> [SnackLog] {
        if logsByDate[dateKey] == nil {
            let plans = seedDays(dateKey) ? try await plans(dateKey: dateKey) : []
            logsByDate[dateKey] = plans.filter { seedCompleted.contains($0.slot) }.map {
                SnackLog(date: dateKey, slot: $0.slot, sessionID: $0.routine.id, completed: true)
            }
        }
        return logsByDate[dateKey] ?? []
    }

    func logs(from: String, to: String) async throws -> [SnackLog] {
        var result: [SnackLog] = []
        var day = from
        while day <= to {
            result += try await logs(dateKey: day)
            day = DayKey.plusDays(day, 1)
        }
        return result
    }

    func exercises() async throws -> [Exercise] { catalog }

    func sessions() async throws -> [SnackSession] { sessionCatalog }

    func save(_ log: SnackLog) async throws {
        var day = try await logs(dateKey: log.date)
        if let id = log.documentID, let index = day.firstIndex(where: { $0.documentID == id }) {
            day[index] = log
        } else {
            day.append(log)
        }
        logsByDate[log.date] = day
    }

    func setFeeling(_ feeling: Feeling, for log: SnackLog) async throws {
        guard let id = log.documentID else { return }
        var day = try await logs(dateKey: log.date)
        guard let index = day.firstIndex(where: { $0.documentID == id }) else { return }
        day[index].feeling = feeling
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
