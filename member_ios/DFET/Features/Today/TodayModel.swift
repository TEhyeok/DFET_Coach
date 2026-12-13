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
    /// 운동 알림을 켰는지. 꺼져 있으면 시간대 목록 대신 '알림 켜기' 안내를 보여 준다.
    private(set) var alarmsOn = false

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
    var nextAlarm: SlotPlan? { TodayPlanner.nextAlarm(in: states, now: now) }
    var completedCount: Int { states.filter { $0.status == .done }.count }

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
            states = TodayPlanner.states(plans: try await plans, logs: try await logs, now: now)
            loadError = nil
        } catch {
            loadError = "오늘 운동을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }

    private static let titleFormatter: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "ko_KR")
        f.timeZone = DayKey.timeZone
        f.dateFormat = "M월 d일 EEEE"
        return f
    }()
}
