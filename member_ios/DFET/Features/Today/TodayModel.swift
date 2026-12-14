import Foundation
import Observation

@MainActor
@Observable
final class TodayModel {
    private(set) var states: [SlotState] = []
    private(set) var dateKey: String = ""
    private(set) var dateTitle: String = ""
    private(set) var now = ClockTime(hour: 0, minute: 0)
    private(set) var loadError: String?
    /// 운동 알림을 켰는지. 꺼져 있으면 '알림 켜기' 줄을 보여 준다.
    private(set) var alarmsOn = false
    private(set) var favorites: [Exercise] = []
    /// 홈 즐겨찾기 줄 세우기(부위·상황·시간).
    var favoriteOrder: LibraryTab = .bodyPart

    private let repository: any SnackRepository
    private let alarmSettings: any AlarmSettingsStore
    private let clock: @Sendable () -> Date

    init(repository: any SnackRepository, alarmSettings: any AlarmSettingsStore,
         clock: @escaping @Sendable () -> Date = { Date() }) {
        self.repository = repository
        self.alarmSettings = alarmSettings
        self.clock = clock
    }

    var hero: SlotState? { TodayPlanner.hero(in: states) }
    var completedCount: Int { states.filter { $0.status == .done }.count }
    var sortedFavorites: [Exercise] { favoriteOrder.sorted(favorites) }

    var heroCaption: String? { TodayPlanner.heroCaption(states: states) }
    var greeting: HomeGreeting { TodayPlanner.greeting(states: states) }

    func load() async {
        let date = clock()
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = DayKey.timeZone
        let c = calendar.dateComponents([.hour, .minute], from: date)
        now = ClockTime(hour: c.hour ?? 0, minute: c.minute ?? 0)
        let key = DayKey.string(from: date)
        dateKey = key
        alarmsOn = alarmSettings.load().enabled
        dateTitle = Self.titleFormatter.string(from: date)
        do {
            async let plans = repository.plans(dateKey: key)
            async let logs = repository.logs(dateKey: key)
            async let exercises = repository.exercises()
            async let favoriteIDs = repository.favoriteIDs()
            states = TodayPlanner.states(plans: try await plans, logs: try await logs, now: now)
            let ids = try await favoriteIDs
            favorites = try await exercises.filter { ids.contains($0.id) }
            loadError = nil
        } catch {
            loadError = "오늘 운동을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }

    func isFavorite(_ exercise: Exercise) -> Bool {
        favorites.contains { $0.id == exercise.id }
    }

    /// 상세 화면의 하트. 저장에 실패하면 false.
    func setFavorite(_ exercise: Exercise, _ on: Bool) async -> Bool {
        do {
            try await repository.setFavorite(exercise.id, on)
        } catch {
            return false
        }
        favorites.removeAll { $0.id == exercise.id }
        if on { favorites.append(exercise) }
        return true
    }

    private static let titleFormatter: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "ko_KR")
        f.timeZone = DayKey.timeZone
        f.dateFormat = "M월 d일 EEEE"
        return f
    }()
}
