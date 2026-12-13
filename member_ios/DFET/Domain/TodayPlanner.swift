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

    static func nextAlarm(in states: [SlotState], now: ClockTime) -> SlotPlan? {
        states.map(\.plan).first { $0.time > now }
    }
}
