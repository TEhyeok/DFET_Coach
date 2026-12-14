import UIKit
import XCTest
@testable import DFET

final class ExerciseCatalogTests: XCTestCase {
    func testBundledFixtureDecodes() {
        let all = ExerciseCatalog.bundled
        XCTAssertEqual(all.count, 34)
        XCTAssertEqual(Set(all.map(\.id)).count, 34, "ids are unique")
        XCTAssertEqual(Set(all.compactMap(\.code)).count, 34, "codes are unique")
        let squat = all.first { $0.id == "chair-squat" }
        XCTAssertEqual(squat?.code, "L01")
        XCTAssertEqual(squat?.bodyPart, .lowerBody)
        XCTAssertEqual(squat?.summary, "2분 · 하체 · 보통 · 의자 필요")
        XCTAssertNil(squat?.videoURL)
        XCTAssertFalse(all.contains { $0.steps.isEmpty })
        XCTAssertTrue(all.allSatisfy { $0.levels?.count == 3 }, "단계는 셋")
    }

    func testLevelTextFollowsTheLevelNumber() throws {
        let squat = try XCTUnwrap(ExerciseCatalog.bundled.first { $0.id == "chair-squat" })
        XCTAssertEqual(squat.levelText(1), "손으로 짚고")
        XCTAssertEqual(squat.levelText(3), "3초 동안 천천히 앉기")
        XCTAssertNil(squat.levelText(4))
        XCTAssertNil(squat.levelText(nil))
    }

    func testEverySessionMoveIsInTheCatalogAndEveryMoveIsUsed() {
        let ids = Set(ExerciseCatalog.bundled.map(\.id))
        let moves = SessionCatalog.bundled.flatMap(\.moves)
        XCTAssertEqual(Set(moves.map(\.exerciseID)), ids)
        XCTAssertTrue(moves.allSatisfy { (1...3).contains($0.level ?? 0) })
    }

    func testEveryBundledExerciseHasAPhoto() {
        for exercise in ExerciseCatalog.bundled {
            XCTAssertNotNil(DFPhoto.image(DFPhoto.move(exercise.id)), exercise.id)
        }
        XCTAssertNil(DFPhoto.image(DFPhoto.move("new-move")), "사진이 없는 운동은 남색 자리 표시")
    }

    func testHomePhotoFollowsTimeOfDay() {
        XCTAssertEqual(DFPhoto.home(at: ClockTime(hour: 6, minute: 0)), "hero-home-morning.jpg")
        XCTAssertEqual(DFPhoto.home(at: ClockTime(hour: 10, minute: 59)), "hero-home-morning.jpg")
        XCTAssertEqual(DFPhoto.home(at: ClockTime(hour: 11, minute: 0)), "hero-home-lunch.jpg")
        XCTAssertEqual(DFPhoto.home(at: ClockTime(hour: 14, minute: 59)), "hero-home-lunch.jpg")
        XCTAssertEqual(DFPhoto.home(at: ClockTime(hour: 15, minute: 0)), "hero-home-afternoon.jpg")
    }
}

final class LibraryFilterTests: XCTestCase {
    private let all = ExerciseCatalog.bundled
    private func ids(_ filter: LibraryFilter, favorites: Set<String> = []) -> [String] {
        filter.apply(all, favorites: favorites).map(\.id)
    }

    func testEmptyFilterKeepsEverything() {
        XCTAssertEqual(ids(LibraryFilter()).count, all.count)
    }

    func testQueryMatchesTitle() {
        XCTAssertEqual(ids(LibraryFilter(query: " 스쿼트 ")), ["squat"])
    }

    func testBodyPart() {
        XCTAssertEqual(ids(LibraryFilter(bodyPart: .neckShoulder)),
                       ["neck-shoulder-stretch", "shoulder-roll", "arm-circle", "wall-angel"])
    }

    func testDurationBuckets() {
        XCTAssertEqual(ids(LibraryFilter(duration: .upTo1)).count, 21)
        XCTAssertEqual(ids(LibraryFilter(duration: .two)),
                       ["chair-squat", "squat", "reverse-lunge", "side-leg-raise", "wall-push-up", "desk-push-up",
                        "box-breathing", "long-exhale"])
        XCTAssertEqual(ids(LibraryFilter(duration: .from3)),
                       ["march-in-place", "fast-march", "stair-climb", "step-jack", "skater-step"])
    }

    func testTagAndBodyPartCombine() {
        XCTAssertEqual(ids(LibraryFilter(bodyPart: .neckShoulder, tag: .atDesk)),
                       ["neck-shoulder-stretch", "shoulder-roll"])
    }

    func testFavoritesOnly() {
        XCTAssertEqual(ids(LibraryFilter(favoritesOnly: true), favorites: ["march-in-place"]), ["march-in-place"])
    }

    func testSwitchingTabsClearsChipsButKeepsQueryAndFavorites() {
        let filter = LibraryFilter(query: "스쿼트", bodyPart: .lowerBody, tag: .quiet, favoritesOnly: true)
        XCTAssertEqual(filter.withoutChips, LibraryFilter(query: "스쿼트", favoritesOnly: true))
    }

    func testFavoritesSortByTab() {
        let picked = all.filter { ["march-in-place", "calf-raise", "neck-shoulder-stretch"].contains($0.id) }
        XCTAssertEqual(LibraryTab.bodyPart.sorted(picked).map(\.id), ["neck-shoulder-stretch", "calf-raise", "march-in-place"])
        // 시간: 1분 둘은 이름순(목 옆 늘리기, 발뒤꿈치 들기) → 3분(제자리 걷기)
        XCTAssertEqual(LibraryTab.duration.sorted(picked).map(\.id), ["neck-shoulder-stretch", "calf-raise", "march-in-place"])
        // 상황: 자리에서(목 옆 늘리기) → 조용히는 이름순(발뒤꿈치 들기, 제자리 걷기)
        XCTAssertEqual(LibraryTab.situation.sorted(picked).map(\.id), ["neck-shoulder-stretch", "calf-raise", "march-in-place"])
    }

    @MainActor
    func testLibraryModelTabSwitchClearsChips() async {
        let model = LibraryModel(repository: PreviewSnackRepository())
        await model.load()
        model.filter.bodyPart = .lowerBody
        model.filter.query = "스쿼트"
        XCTAssertEqual(model.visible.map(\.id), ["squat"])
        model.select(.situation)
        XCTAssertNil(model.filter.bodyPart)
        XCTAssertEqual(model.filter.query, "스쿼트")
    }
}

/// Android `PlayerViewModelTest.kt`와 같은 경우를 검사한다.
@MainActor
final class PlayerModelTests: XCTestCase {
    // 2027-03-18(목) 13:00 KST
    private let clock: @Sendable () -> Date = { Date(timeIntervalSince1970: 1_805_342_400) }
    private let alarms = InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))

    private func player(_ target: PlayerRequest.Target, repo: PreviewSnackRepository,
                        source: SnackLog.Source = .today, alarms: (any AlarmSettingsStore)? = nil) -> PlayerModel {
        PlayerModel(request: PlayerRequest(date: "2027-03-18", target: target, source: source),
                    repository: repo, alarmSettings: alarms ?? self.alarms, clock: clock)
    }

    /// 화면처럼 0.5초씩 시간을 흘린다.
    private func advance(_ model: PlayerModel, _ seconds: Double) async {
        for _ in 0..<Int(seconds / PlayerModel.maxStep) { await model.tick(PlayerModel.maxStep) }
    }

    func testSlotSnackCountsDownMovesOnByItselfAndSavesWhenDone() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [.morning])
        let model = player(.slot(.lunch), repo: repo, source: .notification)
        await model.load()
        XCTAssertEqual(model.phase, .countdown)
        XCTAssertEqual(model.title, "점심 스낵 · 3분")
        XCTAssertEqual(model.routine?.moves.map(\.exercise.id), ["calf-raise", "wall-push-up", "seated-knee-raise", "side-leg-raise"])
        XCTAssertEqual(model.countdownNumber, 2)
        await advance(model, 1)
        XCTAssertEqual(model.countdownNumber, 1)
        await advance(model, 0.5)
        XCTAssertEqual(model.phase, .running)
        XCTAssertEqual(model.focusIndex, 0)
        XCTAssertEqual(model.run.position?.secondsLeft, 40)
        XCTAssertEqual(model.nextMove?.exercise.id, "wall-push-up")
        XCTAssertEqual(model.remainingText, "3:25")

        // 40초가 지나면 저절로 쉬는 시간: 다음 동작을 미리 보여 준다.
        await advance(model, 40)
        XCTAssertTrue(model.isResting)
        XCTAssertEqual(model.focusMove?.exercise.id, "wall-push-up")
        XCTAssertEqual(model.tip, model.focusMove?.exercise.steps.first)
        await advance(model, 15)
        XCTAssertFalse(model.isResting)
        XCTAssertEqual(model.focusIndex, 1)

        // 기록은 끝날 때 한 번만 남는다.
        var lunch = try await repo.logs(dateKey: "2027-03-18").first { $0.slot == .lunch }
        XCTAssertNil(lunch)
        await advance(model, 150)
        XCTAssertEqual(model.phase, .done)
        lunch = try await repo.logs(dateKey: "2027-03-18").first { $0.slot == .lunch }
        XCTAssertEqual(lunch?.sessionID, "w03-lunch")
        XCTAssertNil(lunch?.exerciseID)
        XCTAssertEqual(lunch?.completed, true)
        XCTAssertEqual(lunch?.source, .notification)

        let summary = try XCTUnwrap(model.summary)
        XCTAssertEqual(summary.doneSlots, 2)
        XCTAssertEqual(summary.plannedSlots, 3)
        XCTAssertEqual(summary.todayCount, 2)
        XCTAssertEqual(summary.next?.slot, .afternoon)
        XCTAssertTrue(summary.alarmsOn)
        // 미리보기 저장소는 지난 날마다 아침을 채운다: 4주 내내 했고, 이번 주(월~목) 아침 4 + 오늘 점심 1.
        XCTAssertEqual(summary.streak, SnackStats.lookbackDays)
        XCTAssertEqual(summary.weekCount, 5)
        XCTAssertEqual(summary.week.map(\.done), [true, true, true, true, false, false, false])
        XCTAssertEqual(model.activeText, "3:25")
    }

    func testTipFollowsTheMoveProgress() async {
        let model = player(.slot(.lunch), repo: PreviewSnackRepository(settings: alarms, completedSlots: []))
        await model.load()
        model.startNow()
        let steps = model.focusMove?.exercise.steps ?? []
        XCTAssertEqual(model.tip, steps.first)
        await advance(model, 20) // 40초 중 20초: 두 번째 줄
        XCTAssertEqual(model.tip, steps[1])
    }

    func testPauseHoldsTimeAndSkipMovesOnToTheEnd() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        let model = player(.slot(.morning), repo: repo)
        await model.load()
        model.startNow()
        XCTAssertEqual(model.phase, .running)

        model.togglePause()
        XCTAssertFalse(model.isTicking)
        await model.tick(0.5)
        XCTAssertEqual(model.run.elapsed, 0)
        model.togglePause()
        await model.tick(0.5)
        XCTAssertEqual(model.run.elapsed, 0.5)

        await model.skip() // 첫 동작 → 쉬는 시간
        XCTAssertTrue(model.isResting)
        XCTAssertEqual(model.focusIndex, 1)
        // 남은 구간을 모두 넘겨도 끝까지 간 것이라 완료로 저장한다.
        for _ in 0..<6 { await model.skip() } // 동작 4개: 쉬기 3번과 동작 3개가 남았다
        XCTAssertEqual(model.phase, .done)
        let morning = try await repo.logs(dateKey: "2027-03-18").first { $0.slot == .morning }
        XCTAssertEqual(morning?.sessionID, "w03-morning")
        XCTAssertEqual(morning?.completed, true)
    }

    func testLongGapCountsAsAtMostHalfASecond() async {
        let model = player(.slot(.lunch), repo: PreviewSnackRepository(settings: alarms, completedSlots: []))
        await model.load()
        model.startNow()
        await model.tick(30)
        XCTAssertEqual(model.run.elapsed, PlayerModel.maxStep)
    }

    func testLibraryExerciseRunsOnceWithoutSlot() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        let model = player(.exercise("wall-push-up"), repo: repo, source: .library)
        await model.load()
        XCTAssertEqual(model.title, "벽 짚고 팔굽혀펴기 · 2분")
        XCTAssertEqual(model.moveCount, 1)
        XCTAssertNil(model.nextMove)
        model.startNow()
        await model.skip()
        XCTAssertEqual(model.phase, .done)
        let logs = try await repo.logs(dateKey: "2027-03-18")
        XCTAssertEqual(logs.count, 1)
        XCTAssertNil(logs.first?.slot)
        XCTAssertEqual(logs.first?.exerciseID, "wall-push-up")
        XCTAssertNil(logs.first?.sessionID)
        XCTAssertEqual(logs.first?.source, .library)
        XCTAssertNotNil(logs.first?.documentID)
        XCTAssertEqual(model.summary?.todayCount, 1)
    }

    func testAlarmsOffAsksToTurnThemOn() async throws {
        let off = InMemoryAlarmSettingsStore(AlarmSettings(enabled: false))
        let model = player(.slot(.lunch), repo: PreviewSnackRepository(settings: off, completedSlots: []), alarms: off)
        await model.load()
        model.startNow()
        for _ in 0..<7 { await model.skip() }
        let summary = try XCTUnwrap(model.summary)
        XCTAssertFalse(summary.alarmsOn)
        XCTAssertNil(summary.next)
        XCTAssertEqual(summary.streak, 1)
    }

    func testUnknownExerciseIsNotFound() async {
        let model = player(.exercise("nope"), repo: PreviewSnackRepository())
        await model.load()
        XCTAssertEqual(model.phase, .notFound)
    }

    func testClockText() {
        XCTAssertEqual(PlayerModel.clockText(170), "2:50")
        XCTAssertEqual(PlayerModel.clockText(9), "0:09")
        XCTAssertEqual(PlayerModel.clockText(-3), "0:00")
    }
}
