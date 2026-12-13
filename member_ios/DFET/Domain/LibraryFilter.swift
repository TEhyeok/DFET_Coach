import Foundation

/// 운동 목록의 '시간' 거르기.
enum DurationRange: String, CaseIterable, Sendable {
    case upTo2, from3to4, from5

    var label: String {
        switch self {
        case .upTo2: "2분 이하"
        case .from3to4: "3~4분"
        case .from5: "5분 이상"
        }
    }

    func contains(minutes: Int) -> Bool {
        switch self {
        case .upTo2: minutes <= 2
        case .from3to4: (3...4).contains(minutes)
        case .from5: minutes >= 5
        }
    }
}

/// 운동 목록 거르기. Android `LibraryFilter.kt`와 같은 규칙이다. 조건은 모두 AND.
struct LibraryFilter: Equatable, Sendable {
    var query = ""
    var bodyPart: BodyPart?
    var duration: DurationRange?
    var difficulty: Difficulty?
    var tag: ExerciseTag?
    var favoritesOnly = false

    func apply(_ exercises: [Exercise], favorites: Set<String>) -> [Exercise] {
        let q = query.trimmingCharacters(in: .whitespaces)
        return exercises.filter { e in
            (q.isEmpty || e.title.localizedCaseInsensitiveContains(q))
                && (bodyPart == nil || e.bodyPart == bodyPart)
                && (duration?.contains(minutes: e.durationMinutes) ?? true)
                && (difficulty == nil || e.difficulty == difficulty)
                && (tag.map { e.tags.contains($0) } ?? true)
                && (!favoritesOnly || favorites.contains(e.id))
        }
    }
}
