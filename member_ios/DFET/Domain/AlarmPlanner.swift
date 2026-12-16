import Foundation

/// 휴대폰에 예약할 알림 하나. `id`는 다시 예약할 때 같은 알림을 찾는 열쇠다.
struct AlarmRequest: Sendable, Equatable {
    let id: String
    let date: String
    let slot: SnackSlot
    let fireAt: Date
    let title: String
    let body: String

    var link: URL { DeepLink.player(date: date, slot: slot).url }
}

/// 앞으로 며칠 동안 보낼 알림을 계산한다. Android `AlarmPlanner`와 같은 규칙이다.
///
/// - 알림이 꺼져 있으면 없다.
/// - 고른 요일만, 켠 시간대만(하루 최대 3번).
/// - 이미 지난 시각, '오늘은 쉬기'를 켠 날, 오늘 이미 기록(완료·건너뛰기)이 있는 시간대는 뺀다.
/// - 문구에는 스낵 이름과 시간만 넣는다(건강 정보 없음).
enum AlarmPlanner {
    static let idPrefix = "snack-"
    /// iOS는 앱 하나당 예약 알림이 64개까지라 14일 × 3 = 42개로 둔다.
    static let daysAhead = 14

    static func upcoming(
        settings: AlarmSettings,
        todayKey: String,
        now: Date,
        loggedToday: Set<SnackSlot>,
        plansFor: (String) -> [SlotPlan],
        days: Int = daysAhead
    ) -> [AlarmRequest] {
        guard settings.enabled else { return [] }
        return (0..<days).flatMap { offset -> [AlarmRequest] in
            let date = DayKey.plusDays(todayKey, offset)
            guard settings.weekdays.contains(DayKey.isoWeekday(date)), !settings.isResting(date) else { return [] }
            return plansFor(date).compactMap { plan in
                let at = DayKey.date(date, at: plan.time)
                if at <= now || (offset == 0 && loggedToday.contains(plan.slot)) { return nil }
                return request(date: date, plan: plan, at: at)
            }
        }
    }

    static func title(_ slot: SnackSlot, minutes: Int) -> String {
        switch slot {
        case .morning: "아침 스낵 운동, \(minutes)분이면 돼요"
        case .lunch: "점심 스낵 운동 시간이에요"
        case .afternoon: "오후에 잠깐 몸을 풀어 볼까요?"
        }
    }

    private static func request(date: String, plan: SlotPlan, at: Date) -> AlarmRequest {
        let minutes = plan.routine.minutes
        return AlarmRequest(
            id: "\(idPrefix)\(date)-\(plan.slot.rawValue)",
            date: date,
            slot: plan.slot,
            fireAt: at,
            title: title(plan.slot, minutes: minutes),
            body: "\(plan.routine.title) \(minutes)분. \(CardUnlock.windowMinutes)분 안에 시작하면 동작 카드가 열려요."
        )
    }
}

/// 휴대폰 알림 예약. 앱에서는 UNUserNotificationCenter, 테스트에서는 가짜.
protocol AlarmScheduler: Sendable {
    /// 이 앱이 예약한 스낵 알림을 모두 지우고 `requests`로 바꾼다.
    func replace(_ requests: [AlarmRequest]) async
}

/// 설정·편성·오늘 기록을 읽어 알림 예약을 새로 맞춘다. 앱을 열 때, 설정을 바꿀 때, 운동을 마칠 때 부른다.
actor AlarmSync {
    private let repository: any SnackRepository
    private let settings: any AlarmSettingsStore
    private let scheduler: any AlarmScheduler
    private let clock: @Sendable () -> Date

    init(repository: any SnackRepository, settings: any AlarmSettingsStore, scheduler: any AlarmScheduler,
         clock: @escaping @Sendable () -> Date = { Date() }) {
        self.repository = repository
        self.settings = settings
        self.scheduler = scheduler
        self.clock = clock
    }

    func resync() async {
        let current = settings.load()
        guard current.enabled else {
            await scheduler.replace([])
            return
        }
        let now = clock()
        let today = DayKey.string(from: now)
        let logged = Set(((try? await repository.logs(dateKey: today)) ?? []).compactMap(\.slot))
        var plans: [String: [SlotPlan]] = [:]
        for offset in 0..<AlarmPlanner.daysAhead {
            let date = DayKey.plusDays(today, offset)
            plans[date] = (try? await repository.plans(dateKey: date)) ?? []
        }
        let requests = AlarmPlanner.upcoming(settings: current, todayKey: today, now: now, loggedToday: logged,
                                             plansFor: { plans[$0] ?? [] })
        await scheduler.replace(requests)
    }
}
