import Foundation

/// 동작 상세에 보이는 값: 코드·팩 줄, 처방 한 줄, 처음 고를 단계, 내 기록판의 날짜 글. Android `MoveDetail`과 같다.
enum MoveDetail {
    /// "S07 · 스트레칭". 코드도 팩도 없으면 nil.
    static func packLine(_ exercise: Exercise) -> String? {
        let parts = [exercise.code, ExercisePack.of(exercise)?.title].compactMap { $0 }
        return parts.isEmpty ? nil : parts.joined(separator: " · ")
    }

    /// 처방 한 줄 "1분 · 목·어깨 · 쉬움 · 준비물 없음". 준비물도 '준비물 없음' 표시도 없으면 마지막 칸은 뺀다.
    static func prescription(_ exercise: Exercise) -> String {
        let gear = exercise.equipment ?? (exercise.tags.contains(.noEquipment) ? ExerciseTag.noEquipment.label : nil)
        return ["\(exercise.durationMinutes)분", exercise.bodyPart.label, exercise.difficulty.label, gear]
            .compactMap { $0 }
            .joined(separator: " · ")
    }

    /// 상황 표시 한 줄 "자리에서 · 조용히". '준비물 없음'은 처방 한 줄에 있어 뺀다. 표시가 없으면 nil.
    static func situation(_ exercise: Exercise) -> String? {
        let labels = exercise.tags.filter { $0 != .noEquipment }.map(\.label)
        return labels.isEmpty ? nil : labels.joined(separator: " · ")
    }

    /// 오늘 스낵(같은 주에는 날마다 같은 스낵)에서 동작마다 하는 단계. 여러 시간대에 있으면 먼저 오는 시간대의 단계.
    static func plannedLevels(_ plans: [SlotPlan]) -> [String: Int] {
        var levels: [String: Int] = [:]
        for move in plans.flatMap(\.routine.moves) {
            if levels[move.exercise.id] == nil, let level = move.level {
                levels[move.exercise.id] = level
            }
        }
        return levels
    }

    /// 상세를 열 때 고를 단계: 이번 주 스낵의 단계, 없으면 1단계. 단계 설명이 없는 동작은 nil.
    static func startLevel(_ exercise: Exercise, planned: Int?) -> Int? {
        let count = exercise.levels?.count ?? 0
        guard count > 0 else { return nil }
        return min(max(planned ?? 1, 1), count)
    }

    /// 처음 한 날 "12월 3일". 올해가 아니면 "2026년 12월 3일".
    static func dayText(_ date: String, today: String) -> String {
        let parts = date.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { return date }
        let monthDay = "\(parts[1])월 \(parts[2])일"
        return date.prefix(4) == today.prefix(4) ? monthDay : "\(parts[0])년 \(monthDay)"
    }

    /// 마지막 한 날 "오늘", "어제", "3일 전".
    static func agoText(_ date: String, today: String) -> String {
        let days = DayKey.daysBetween(date, today)
        if days <= 0 { return "오늘" }
        return days == 1 ? "어제" : "\(days)일 전"
    }
}
