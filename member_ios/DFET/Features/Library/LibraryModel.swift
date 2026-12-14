import Foundation
import Observation

@MainActor
@Observable
final class LibraryModel {
    private(set) var all: [Exercise] = []
    private(set) var favorites: Set<String> = []
    private(set) var loadError: String?
    /// 찾는 길(부위별·상황별·시간별). 바꾸면 고른 칩을 지운다.
    private(set) var tab: LibraryTab = .bodyPart
    var filter = LibraryFilter()

    private let repository: any SnackRepository
    private let clock: @Sendable () -> Date

    init(repository: any SnackRepository, clock: @escaping @Sendable () -> Date = { Date() }) {
        self.repository = repository
        self.clock = clock
    }

    var visible: [Exercise] { filter.apply(all, favorites: favorites) }
    var dateKey: String { DayKey.string(from: clock()) }

    func select(_ tab: LibraryTab) {
        guard tab != self.tab else { return }
        self.tab = tab
        filter = filter.withoutChips
    }

    func load() async {
        do {
            async let exercises = repository.exercises()
            async let favs = repository.favoriteIDs()
            all = try await exercises
            favorites = try await favs
            loadError = nil
        } catch {
            loadError = "운동 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }

    /// 상세 화면의 하트. 바로 바꾸고, 저장에 실패하면 되돌린 뒤 false.
    func setFavorite(_ exercise: Exercise, _ on: Bool) async -> Bool {
        let before = favorites
        if on { favorites.insert(exercise.id) } else { favorites.remove(exercise.id) }
        do {
            try await repository.setFavorite(exercise.id, on)
            return true
        } catch {
            favorites = before
            return false
        }
    }
}
