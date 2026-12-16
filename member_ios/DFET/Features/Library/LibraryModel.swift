import Foundation
import Observation

/// 보관함의 동작 목록. 안 한 동작은 공개하지 않으므로 '아직 안 해 본 동작' 목록은 두지 않는다.
enum StorageList: Hashable, CaseIterable {
    case favorites, hard

    var title: String {
        switch self {
        case .favorites: "즐겨찾기"
        case .hard: "어려웠던 동작"
        }
    }

    /// 보관함 카드의 한 줄 설명.
    var summary: String {
        switch self {
        case .favorites: "하트를 누른 동작"
        case .hard: "최근에 '어려워요'를 고른 동작"
        }
    }

    /// 목록이 비었을 때.
    var emptyText: String {
        switch self {
        case .favorites: "하트를 누른 동작이 없어요. 동작 상세에서 하트를 눌러 보세요."
        case .hard: "최근에 '어려워요'를 고른 동작이 없어요."
        }
    }
}

/// 회원 #5 라이브러리의 상태: 동작 목록·즐겨찾기(동작)와 기록 전체(보관함 개수와 목록). Android `LibraryViewModel`과 같다.
@MainActor
@Observable
final class LibraryModel {
    private(set) var all: [Exercise] = []
    private(set) var favorites: Set<String> = []
    private(set) var loadError: String?
    private(set) var sessions: [SnackSession] = []
    /// 기록 전체(`SnackInsights.historyStart`부터 오늘까지).
    private(set) var logs: [SnackLog] = []
    private(set) var logsError: String?
    /// 기록을 한 번이라도 다 읽었는지. 그 전에는 '아직 모은 동작이 없어요'를 띄우지 않는다.
    private(set) var historyLoaded = false
    /// 오늘 스낵에서 동작마다 하는 단계(동작 상세가 처음 고를 단계).
    private(set) var plannedLevels: [String: Int] = [:]
    /// 찾는 길(부위별·상황별·시간별). 바꾸면 고른 칩을 지운다.
    private(set) var tab: LibraryTab = .bodyPart
    var filter = LibraryFilter()

    private let repository: any SnackRepository
    private let clock: @Sendable () -> Date

    init(repository: any SnackRepository, clock: @escaping @Sendable () -> Date = { Date() }) {
        self.repository = repository
        self.clock = clock
    }

    /// 동작 목록·찾기·즐겨찾기에 보이는 동작(거른 결과). 모은 동작 안에서만 거른다.
    var visible: [Exercise] { filter.apply(collected, favorites: favorites) }
    var dateKey: String { DayKey.string(from: clock()) }

    /// 보관함 '운동 기록' 개수: 마친 기록(시간대 스낵과 운동 목록 기록).
    var doneCount: Int { logs.filter(\.completed).count }

    /// 보관함 '운동 기록' 카드의 이번 주 월~금(운동한 날 표시).
    var weekdays: [SnackStats.Day] {
        Array(SnackStats.week(todayKey: dateKey, doneDays: SnackStats.doneDays(logs)).prefix(5))
    }

    /// 모은 동작(동작 목록 순서): 카드를 연 기록에 든 동작(알림 시각 30분 안에 시작해 끝낸 스낵의 동작과 운동 목록에서 한 동작).
    /// 라이브러리는 이 동작만 공개하고, 안 한 동작은 운동팩의 뒷면 카드로만 남긴다(CHJ 2026-12-16, 이슈 #216).
    var collected: [Exercise] {
        SnackInsights.collected(logs: logs, sessions: sessions, in: all)
    }

    var collectedIDs: Set<String> { Set(collected.map(\.id)) }

    /// 모은 동작 목록(거른 결과)을 첫 글자 머리글로 묶은 것.
    var sections: [LibraryIndex.Section] { LibraryIndex.sections(visible) }

    /// 동작 상세의 내 기록(처음·마지막 한 날, 한 횟수, 최근 느낌). 안 해 본 동작이면 nil.
    func record(for exerciseID: String) -> SnackInsights.MoveRecord? {
        SnackInsights.moveRecords(logs: logs, sessions: sessions)[exerciseID]
    }

    /// 동작 상세가 처음 고를 단계: 이번 주 스낵의 단계, 없으면 1단계.
    func startLevel(for exercise: Exercise) -> Int? {
        MoveDetail.startLevel(exercise, planned: plannedLevels[exercise.id])
    }

    /// 보관함 목록(동작 목록 순서). 즐겨찾기도 모은 동작만.
    func exercises(in list: StorageList) -> [Exercise] {
        switch list {
        case .favorites: return collected.filter { favorites.contains($0.id) }
        case .hard: return SnackInsights.hardMoves(SnackInsights.moveRecords(logs: logs, sessions: sessions), in: collected)
        }
    }

    func select(_ tab: LibraryTab) {
        guard tab != self.tab else { return }
        self.tab = tab
        filter = filter.withoutChips
    }

    /// 동작 목록·즐겨찾기와 기록 전체를 다시 읽는다(다른 화면에서 하트나 느낌을 바꿨을 수 있다).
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
        plannedLevels = (try? await repository.plans(dateKey: dateKey)).map(MoveDetail.plannedLevels) ?? [:]
        do {
            async let sessionList = repository.sessions()
            async let history = repository.logs(from: SnackInsights.historyStart, to: dateKey)
            sessions = try await sessionList
            logs = try await history
            logsError = nil
            historyLoaded = true
        } catch {
            logsError = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 아래로 당겨 주세요."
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
