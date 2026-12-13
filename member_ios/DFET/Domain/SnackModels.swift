import Foundation

/// 하루 세 번의 스낵 운동 시간대. 저장 값(rawValue)은 Android·Firestore와 같다.
enum SnackSlot: String, CaseIterable, Codable, Sendable, Identifiable {
    case morning
    case lunch
    case afternoon

    var id: String { rawValue }

    var label: String {
        switch self {
        case .morning: "아침"
        case .lunch: "점심"
        case .afternoon: "오후"
        }
    }
}

enum Difficulty: String, Codable, Sendable, CaseIterable {
    case easy
    case normal
    case hard

    var label: String {
        switch self {
        case .easy: "쉬움"
        case .normal: "보통"
        case .hard: "어려움"
        }
    }
}

/// 운동 하나. 영상은 아직 없어서 `videoURL`이 비어 있을 수 있다(자리 표시 화면을 보여 준다).
struct Exercise: Identifiable, Codable, Sendable, Hashable {
    let id: String
    let title: String
    let durationSeconds: Int
    let bodyPart: String
    let difficulty: Difficulty
    let equipment: String?
    let videoURL: URL?

    var durationMinutes: Int { max(1, Int((Double(durationSeconds) / 60).rounded())) }

    /// "3분 · 하체 · 보통 · 의자 필요"
    var summary: String {
        var parts = ["\(durationMinutes)분", bodyPart, difficulty.label]
        if let equipment { parts.append(equipment) }
        return parts.joined(separator: " · ")
    }
}

/// 하루 중 시각(시·분). 시간대별 알림 시각에 쓴다.
struct ClockTime: Codable, Sendable, Hashable, Comparable {
    let hour: Int
    let minute: Int

    var minutesOfDay: Int { hour * 60 + minute }

    /// "12:30"
    var text: String { String(format: "%02d:%02d", hour, minute) }

    static func < (lhs: ClockTime, rhs: ClockTime) -> Bool { lhs.minutesOfDay < rhs.minutesOfDay }
}

/// 오늘 한 시간대의 편성: 언제, 어떤 운동.
struct SlotPlan: Identifiable, Sendable, Hashable {
    let slot: SnackSlot
    let time: ClockTime
    let exercise: Exercise

    var id: SnackSlot { slot }
}

/// 날짜(yyyy-MM-dd)와 시간대 하나에 대한 실천 기록.
struct SnackLog: Codable, Sendable, Hashable {
    let date: String
    let slot: SnackSlot
    let exerciseID: String
    let completed: Bool
}
