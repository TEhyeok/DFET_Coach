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
        guard let index = program.dayIndex(dateKey: dateKey) else { return nil }
        let weekday = SnackStats.weekdayLabels[DayKey.isoWeekday(dateKey) - 1]
        return "\(index / 7 + 1)주차 \(weekday)요일"
    }

    /// 홈 스낵 카드의 한 줄 안내(시작 버튼 위).
    static func cardLine(_ state: SlotState) -> String {
        switch state.status {
        case .done: "오늘 이 스낵은 했어요."
        case .now: "지금 할 시간이에요."
        case .upcoming: "\(state.plan.time.text)에 할 스낵이에요."
        case .missed: "시간이 지났지만 지금 해도 돼요."
        }
    }
}
