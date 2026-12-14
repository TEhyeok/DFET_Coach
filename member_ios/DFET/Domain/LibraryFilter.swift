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

/// 운동 목록의 찾는 길: 부위별, 상황별, 시간별. 한 번에 하나만 고른다.
enum LibraryTab: String, CaseIterable, Sendable {
    case bodyPart, situation, duration

    var label: String {
        switch self {
        case .bodyPart: "부위별"
        case .situation: "상황별"
        case .duration: "시간별"
        }
    }

    /// 홈 즐겨찾기의 짧은 이름.
    var shortLabel: String {
        switch self {
        case .bodyPart: "부위"
        case .situation: "상황"
        case .duration: "시간"
        }
    }

    /// 홈 즐겨찾기를 이 기준으로 줄 세운다. 같으면 이름순.
    func sorted(_ exercises: [Exercise]) -> [Exercise] {
        func key(_ e: Exercise) -> Int {
            switch self {
            case .bodyPart: BodyPart.allCases.firstIndex(of: e.bodyPart) ?? 0
            case .situation: e.tags.compactMap { ExerciseTag.allCases.firstIndex(of: $0) }.min() ?? ExerciseTag.allCases.count
            case .duration: e.durationSeconds
            }
        }
        return exercises.sorted { (key($0), $0.title) < (key($1), $1.title) }
    }
}

/// 운동 목록 거르기. Android `LibraryFilter.kt`와 같은 규칙이다. 조건은 모두 AND.
struct LibraryFilter: Equatable, Sendable {
    var query = ""
    var bodyPart: BodyPart?
    var duration: DurationRange?
    var tag: ExerciseTag?
    var favoritesOnly = false

    func apply(_ exercises: [Exercise], favorites: Set<String>) -> [Exercise] {
        let q = query.trimmingCharacters(in: .whitespaces)
        return exercises.filter { e in
            (q.isEmpty || e.title.localizedCaseInsensitiveContains(q))
                && (bodyPart == nil || e.bodyPart == bodyPart)
                && (duration?.contains(minutes: e.durationMinutes) ?? true)
                && (tag.map { e.tags.contains($0) } ?? true)
                && (!favoritesOnly || favorites.contains(e.id))
        }
    }

    /// 찾는 길(탭)을 바꿀 때: 고른 칩만 지우고 검색어와 즐겨찾기는 둔다.
    var withoutChips: LibraryFilter { LibraryFilter(query: query, favoritesOnly: favoritesOnly) }
}
