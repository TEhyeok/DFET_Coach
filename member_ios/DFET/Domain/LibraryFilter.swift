import Foundation

/// 운동 목록의 '시간' 거르기.
enum DurationRange: String, CaseIterable, Sendable {
    case upTo1, two, from3

    var label: String {
        switch self {
        case .upTo1: "1분"
        case .two: "2분"
        case .from3: "3분 이상"
        }
    }

    func contains(minutes: Int) -> Bool {
        switch self {
        case .upTo1: minutes <= 1
        case .two: minutes == 2
        case .from3: minutes >= 3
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

    /// 검색어를 넣었거나 즐겨찾기만 볼 때. 이때는 운동팩을 숨기고 목록만 보여 준다.
    var isSearching: Bool { !query.trimmingCharacters(in: .whitespaces).isEmpty || favoritesOnly }

    /// 무엇이든 거르고 있을 때(목록 제목이 '모은 동작'이 아니라 '찾은 동작').
    var isActive: Bool { isSearching || bodyPart != nil || duration != nil || tag != nil }
}

/// 전체 동작 목록의 첫 글자 머리글(ㄱ~ㅎ). Android `LibraryIndex`와 같다.
enum LibraryIndex {
    struct Section: Equatable, Sendable {
        let initial: String
        let exercises: [Exercise]
    }

    /// 첫 소리 19개를 머리글 14개로: 된소리는 예사소리에 묶는다(ㄲ → ㄱ).
    private static let initials = ["ㄱ", "ㄱ", "ㄴ", "ㄷ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅂ", "ㅅ", "ㅅ", "ㅇ", "ㅈ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ"]
    /// 한글로 시작하지 않는 이름의 머리글. 목록 맨 끝에 둔다.
    static let other = "#"

    static func initial(of title: String) -> String {
        guard let first = title.unicodeScalars.first, (0xAC00...0xD7A3).contains(first.value) else { return other }
        return initials[Int(first.value - 0xAC00) / 588]
    }

    /// 이름 가나다순으로 늘어놓고 머리글마다 묶는다. 한글이 아닌 이름은 맨 끝 '#'.
    static func sections(_ exercises: [Exercise]) -> [Section] {
        let sorted = exercises.sorted { a, b in
            let (ka, kb) = (initial(of: a.title) == other, initial(of: b.title) == other)
            return ka != kb ? !ka : a.title < b.title
        }
        var sections: [Section] = []
        for exercise in sorted {
            let key = initial(of: exercise.title)
            if let last = sections.last, last.initial == key {
                sections[sections.count - 1] = Section(initial: key, exercises: last.exercises + [exercise])
            } else {
                sections.append(Section(initial: key, exercises: [exercise]))
            }
        }
        return sections
    }
}
