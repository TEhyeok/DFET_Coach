import Foundation

/// 오늘 화면에서 한 시간대가 어떤 상태인지.
enum SlotStatus: Sendable, Equatable {
    case done
    case now
    case upcoming
    case missed

    var label: String {
        switch self {
        case .done: "완료"
        case .now: "지금"
        case .upcoming: "예정"
        case .missed: "지나감"
        }
    }
}

struct SlotState: Identifiable, Sendable, Equatable {
    let plan: SlotPlan
    let status: SlotStatus
    var id: SnackSlot { plan.slot }
}

/// 시간대 스낵이 동작 카드를 여는 때: 그 시간대 알림 시각(회원이 고른 시각)부터 30분 안에 시작해 끝까지 하면 연다.
/// 알림을 눌러도, 앱에서 시작해도, 알림을 끈 회원도 같다. 늦게 하면 기록만 남는다(CHJ 2026-12-16 "정해진 시간에
/// 알람으로 들어와서 운동해야만 카드 해금 되는 구조로", 이슈 #216). Android `CardUnlock`과 같다.
enum CardUnlock {
    static let windowMinutes = 30

    /// 시간 창 끝(알림 시각 + 30분). 이 시각부터는 늦은 것이다.
    static func deadline(_ time: ClockTime) -> ClockTime {
        let minutes = (time.minutesOfDay + windowMinutes) % (24 * 60)
        return ClockTime(hour: minutes / 60, minute: minutes % 60)
    }

    /// `dateKey` 날 `time` 시간대 스낵을 `startDateKey` 날 `start`에 시작했을 때 제시간인지.
    static func isOnTime(dateKey: String, time: ClockTime, startDateKey: String, start: ClockTime) -> Bool {
        let late = start.minutesOfDay - time.minutesOfDay
        return dateKey == startDateKey && late >= 0 && late < windowMinutes
    }

    /// 아직 카드를 열지 않은 홈 카드: "12:30~13:00에 시작해 끝까지 하면 동작 카드가 공개돼요."
    static func hint(_ time: ClockTime) -> String {
        "\(time.text)~\(deadline(time).text)에 시작해 끝까지 하면 동작 카드가 공개돼요."
    }

    /// 늦게 끝낸 시간대(홈 카드와 완료 화면).
    static let lateText = "알림 시각 \(windowMinutes)분 안에 시작하지 않아 기록만 남았어요."
}

/// 오늘 상태 계산. 화면·플랫폼과 무관한 순수 로직이라 Android `TodayPlanner.kt`와 같은 규칙을 따른다.
///
/// 규칙
/// - 완료 기록이 있으면 `done`. 운동 목록에서 따로 한 기록(시간대 없음)은 세지 않는다.
/// - 시각이 지난 시간대 중 가장 늦은 시간대가 미완료면 `now`. 그보다 앞선 미완료는 `missed`.
/// - 아직 시각이 안 된 시간대는 `upcoming`.
/// - 지금 할 운동(hero)은 `now`가 있으면 그것, 없으면 다음 `upcoming`.
enum TodayPlanner {
    static func states(plans: [SlotPlan], logs: [SnackLog], now: ClockTime) -> [SlotState] {
        let sorted = plans.sorted { $0.time < $1.time }
        let doneSlots = Set(logs.filter(\.completed).compactMap(\.slot))
        // 가장 최근에 시각이 지난 시간대. 그것을 이미 했으면 '지금' 할 것은 없다.
        let latestPassed = sorted.last { $0.time <= now }?.slot
        let current = latestPassed.flatMap { doneSlots.contains($0) ? nil : $0 }

        return sorted.map { plan in
            let status: SlotStatus
            if doneSlots.contains(plan.slot) {
                status = .done
            } else if plan.slot == current {
                status = .now
            } else if plan.time <= now {
                status = .missed
            } else {
                status = .upcoming
            }
            return SlotState(plan: plan, status: status)
        }
    }

    static func hero(in states: [SlotState]) -> SlotState? {
        states.first { $0.status == .now } ?? states.first { $0.status == .upcoming }
    }

    /// 오늘 남은 다음 알림: 시각이 안 됐고 아직 안 한 시간대. 미리 한 시간대는 `AlarmPlanner`가 알림을 빼므로 건너뛴다.
    static func nextAlarm(in states: [SlotState], now: ClockTime) -> SlotPlan? {
        states.first { $0.plan.time > now && $0.status != .done }?.plan
    }

    /// 홈 스낵 카드에서 처음 보여 줄 시간대: 지금 할 것 → 다음 것 → 마지막 카드.
    static func focusSlot(in states: [SlotState]) -> SnackSlot? {
        hero(in: states)?.plan.slot ?? states.last?.plan.slot
    }

    /// 홈 큰 제목 "6주차 화요일": 편성에서 몇 주차인지와 요일.
    static func programTitle(dateKey: String, program: SnackProgram) -> String? {
        guard let week = program.week(dateKey: dateKey) else { return nil }
        let weekday = SnackStats.weekdayLabels[DayKey.isoWeekday(dateKey) - 1]
        return "\(week)주차 \(weekday)요일"
    }
}
