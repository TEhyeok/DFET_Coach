import Foundation

/// 하루 세 번의 스낵 운동 시간대. 저장 값(rawValue)은 Android·Firestore와 같다.
enum SnackSlot: String, CaseIterable, Codable, CodingKeyRepresentable, Sendable, Identifiable {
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

enum BodyPart: String, Codable, Sendable, CaseIterable {
    case neckShoulder, back, lowerBody, upperBody, fullBody

    var label: String {
        switch self {
        case .neckShoulder: "목·어깨"
        case .back: "허리·몸통"
        case .lowerBody: "하체"
        case .upperBody: "상체"
        case .fullBody: "전신"
        }
    }
}

/// 학교에서 하기 좋은지 알려 주는 표시.
enum ExerciseTag: String, Codable, Sendable, CaseIterable {
    case atDesk, quiet, noEquipment

    var label: String {
        switch self {
        case .atDesk: "자리에서"
        case .quiet: "조용히"
        case .noEquipment: "준비물 없음"
        }
    }
}

/// 운동 하나. 형식은 `contracts/snack/exercise.schema.json`.
/// `videoURL`은 서버에 둔 영상이 생기면 채운다. 비어 있으면 앱에 넣은 영상(`DFVideo`), 그것도 없으면 사진을 보인다.
struct Exercise: Identifiable, Codable, Sendable, Hashable {
    let id: String
    let title: String
    let durationSeconds: Int
    let bodyPart: BodyPart
    let difficulty: Difficulty
    let equipment: String?
    let tags: [ExerciseTag]
    let steps: [String]
    let caution: String?
    let videoURL: URL?
    let thumbnailURL: URL?
    /// 프로그램 초안의 동작 번호(M01 등).
    var code: String? = nil
    /// 난이도 1·2·3단계에서 바꾸는 점(쉬운 것부터).
    var levels: [String]? = nil
    /// 운동 목록에서 이 동작 하나만 할 때 세트 수. 없으면 1세트. `durationSeconds`를 세트 수로 나눠 한 세트 시간으로 쓴다.
    var sets: Int? = nil
    /// 기본 영상(`videoURL`, `move-<id>.mp4`)이 보여 주는 단계. nil이면 모든 단계.
    var videoLevels: [Int]? = nil
    /// 2면 좌우를 따로 한다(한 세트 절반에서 "반대쪽으로 바꿔 주세요."). 없으면 한 번에.
    var sides: Int? = nil

    enum CodingKeys: String, CodingKey {
        case id, title, durationSeconds, bodyPart, difficulty, equipment, tags, steps, caution, code, levels, sets, videoLevels, sides
        case videoURL = "videoUrl"
        case thumbnailURL = "thumbnailUrl"
    }

    /// 그 단계(1~3)에서 바꾸는 점. 단계가 없거나 범위 밖이면 nil.
    func levelText(_ level: Int?) -> String? {
        guard let level, let levels, levels.indices.contains(level - 1) else { return nil }
        return levels[level - 1]
    }

    /// 기본 영상이 그 단계의 자세인지. 단계를 모르면(nil) 맞는다고 본다.
    func defaultVideoFits(level: Int?) -> Bool {
        guard let level, let videoLevels else { return true }
        return videoLevels.contains(level)
    }

    var durationMinutes: Int { max(1, Int((Double(durationSeconds) / 60).rounded())) }

    /// "3분 · 하체 · 보통 · 의자 필요"
    var summary: String {
        var parts = ["\(durationMinutes)분", bodyPart.label, difficulty.label]
        if let equipment { parts.append(equipment) }
        return parts.joined(separator: " · ")
    }
}

/// 운동을 마친 뒤 고르는 느낌. 안 골라도 된다.
enum Feeling: String, Codable, Sendable, CaseIterable {
    case easy, okay, hard

    var label: String {
        switch self {
        case .easy: "쉬웠어요"
        case .okay: "적당해요"
        case .hard: "어려워요"
        }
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

/// 스낵 한 번에 하는 동작 묶음. 형식은 `contracts/snack/session.schema.json`.
struct SnackSession: Decodable, Sendable, Hashable, Identifiable {
    struct Move: Decodable, Sendable, Hashable {
        let exerciseID: String
        let seconds: Int
        /// 이 스낵에서 하는 난이도 단계(1~3). 없으면 단계를 보여 주지 않는다.
        var level: Int? = nil
        /// 세트 수. 없으면 1. `seconds`는 한 세트 시간이고, 세트 사이에도 `restSeconds`만큼 쉰다.
        var sets: Int? = nil

        enum CodingKeys: String, CodingKey {
            case exerciseID = "exerciseId"
            case seconds, level, sets
        }
    }

    let id: String
    let title: String
    let restSeconds: Int
    let moves: [Move]

    /// 운동 정보를 붙인다. 목록에 없는 운동은 빼고, 남는 동작이 없으면 nil.
    func routine(exercises: [String: Exercise]) -> Routine? {
        let moves = moves.compactMap { move in
            exercises[move.exerciseID].map {
                Routine.Move(exercise: $0, seconds: move.seconds, level: move.level, sets: max(1, move.sets ?? 1))
            }
        }
        return moves.isEmpty ? nil : Routine(id: id, title: title, restSeconds: restSeconds, moves: moves)
    }
}

/// 실제로 할 동작 순서. 시간대 스낵이면 편성의 동작 묶음, 운동 목록에서 열면 운동 하나.
struct Routine: Sendable, Hashable {
    struct Move: Sendable, Hashable {
        let exercise: Exercise
        /// 한 세트 시간(초).
        let seconds: Int
        /// 난이도 단계(1~3). 운동 목록에서 연 운동 하나는 nil.
        var level: Int? = nil
        /// 세트 수(1 이상).
        var sets: Int = 1

        /// "2단계". 단계가 없으면 운동의 난이도("보통").
        var levelLabel: String { level.map { "\($0)단계" } ?? exercise.difficulty.label }

        /// 그 단계에서 바꾸는 점.
        var levelText: String? { exercise.levelText(level) }

        /// "25초 × 2세트"
        var prescription: String { "\(seconds)초 × \(sets)세트" }
    }

    let id: String
    let title: String
    let restSeconds: Int
    let moves: [Move]

    /// 세트 시간의 합 + 세트·동작 사이 쉬는 시간.
    var totalSeconds: Int {
        let sets = moves.reduce(0) { $0 + $1.sets }
        return moves.reduce(0) { $0 + $1.seconds * $1.sets } + restSeconds * max(0, sets - 1)
    }

    var minutes: Int { max(1, Int((Double(totalSeconds) / 60).rounded())) }

    /// "2분 30초": 반올림하지 않은 전체 시간(플레이어에 보이는 시간과 같다).
    var durationText: String {
        let m = totalSeconds / 60, s = totalSeconds % 60
        return s == 0 ? "\(m)분" : m == 0 ? "\(s)초" : "\(m)분 \(s)초"
    }

    /// 운동 목록에서 연 운동 하나를 여러 세트로 할 때 세트 사이 쉬는 시간(초).
    static let singleRestSeconds = 15

    /// 운동 목록에서 연 운동 하나: 그 운동의 시간을 세트 수로 나눠 하고, 세트 사이에 쉰다. `level`은 동작 상세에서 고른 단계.
    static func single(_ exercise: Exercise, level: Int? = nil) -> Routine {
        let sets = max(1, exercise.sets ?? 1)
        let seconds = Int((Double(exercise.durationSeconds) / Double(sets)).rounded())
        return Routine(id: exercise.id, title: exercise.title, restSeconds: sets > 1 ? singleRestSeconds : 0,
                       moves: [Move(exercise: exercise, seconds: seconds, level: level, sets: sets)])
    }
}

/// 오늘 한 시간대의 편성: 언제, 어떤 스낵.
struct SlotPlan: Identifiable, Sendable, Hashable {
    let slot: SnackSlot
    let time: ClockTime
    let routine: Routine

    var id: SnackSlot { slot }
}

/// 날짜(yyyy-MM-dd)와 시간대 하나에 대한 실천 기록. Firestore `users/{uid}/snackLogs/{date}_{slot}`.
/// 시간대 기록은 스낵(`sessionID`)을 남긴다. 운동 목록에서 따로 한 운동은 시간대가 없어 `slot`이 nil이고,
/// 운동(`exerciseID`)을 남기며 앱이 만든 `entryID`(UUID)로 저장한다.
struct SnackLog: Codable, Sendable, Hashable {
    enum Source: String, Codable, Sendable { case notification, today, library }

    let date: String
    let slot: SnackSlot?
    var sessionID: String? = nil
    var exerciseID: String? = nil
    let completed: Bool
    var feeling: Feeling? = nil
    var source: Source = .today
    /// 시간대 없는 기록의 문서 ID.
    var entryID: String? = nil
    /// 시간대 스낵을 그 시간대 알림 시각부터 30분 안에 시작해 끝냈는지(`CardUnlock`). 그날 한 번 제시간에 한 시간대는
    /// 다시 해도 true로 남는다. 운동 목록 기록과 이 규칙 전에 쌓인 기록은 nil.
    var onTime: Bool? = nil

    /// 이 기록이 동작 카드를 여는지: 마친 기록이고, 늦게 한 시간대 스낵(`onTime == false`)이 아니면 연다.
    var opensCards: Bool { completed && onTime != false }

    static func newEntryID() -> String { UUID().uuidString.lowercased() }
}
