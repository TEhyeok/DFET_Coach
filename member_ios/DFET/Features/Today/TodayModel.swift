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
    /// PR 3에서 알림 설정과 연결한다. 지금은 와이어프레임 기본 상태(켜짐)를 보여 준다.
    var alarmsOn = true

    private let repository: any SnackRepository
    private let clock: @Sendable () -> Date

    init(repository: any SnackRepository, clock: @escaping @Sendable () -> Date = { Date() }) {
        self.repository = repository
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
        dateTitle = Self.titleFormatter.string(from: date)
        do {
            async let plans = repository.todayPlans(dateKey: key)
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
