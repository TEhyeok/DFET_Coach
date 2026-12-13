import Foundation
import Observation

@MainActor
@Observable
final class LibraryModel {
    private(set) var all: [Exercise] = []
    private(set) var thisWeek: [SlotPlan] = []
    private(set) var favorites: Set<String> = []
    private(set) var loadError: String?
    var filter = LibraryFilter()

    private let repository: any SnackRepository
    private let clock: @Sendable () -> Date

    init(repository: any SnackRepository, clock: @escaping @Sendable () -> Date = { Date() }) {
        self.repository = repository
        self.clock = clock
    }

    var visible: [Exercise] { filter.apply(all, favorites: favorites) }
    var dateKey: String { DayKey.string(from: clock()) }

    func load() async {
        let key = dateKey
        do {
            async let exercises = repository.exercises()
            async let plans = repository.todayPlans(dateKey: key)
            async let favs = repository.favoriteIDs()
            all = try await exercises
            thisWeek = try await plans
            favorites = try await favs
            loadError = nil
        } catch {
            loadError = "운동 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }

    func toggleFavorite(_ exercise: Exercise) async {
        let on = !favorites.contains(exercise.id)
        if on { favorites.insert(exercise.id) } else { favorites.remove(exercise.id) }
        do {
            try await repository.setFavorite(exercise.id, on)
        } catch {
            if on { favorites.remove(exercise.id) } else { favorites.insert(exercise.id) }
        }
    }
}
