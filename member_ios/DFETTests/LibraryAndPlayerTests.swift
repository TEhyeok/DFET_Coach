import UIKit
import XCTest
@testable import DFET

final class ExerciseCatalogTests: XCTestCase {
    func testBundledFixtureDecodes() {
        let all = ExerciseCatalog.bundled
        XCTAssertEqual(all.count, 44)
        XCTAssertEqual(Set(all.map(\.id)).count, 44, "ids are unique")
        XCTAssertEqual(Set(all.compactMap(\.code)).count, 44, "codes are unique")
        let squat = all.first { $0.id == "chair-squat" }
        XCTAssertEqual(squat?.code, "L01")
        XCTAssertEqual(squat?.bodyPart, .lowerBody)
        XCTAssertEqual(squat?.summary, "1분 · 하체 · 보통 · 의자 필요")
        XCTAssertNil(squat?.videoURL)
        XCTAssertFalse(all.contains { $0.steps.isEmpty })
        XCTAssertTrue(all.allSatisfy { $0.levels?.count == 3 }, "단계는 셋")
    }

    func testLevelTextFollowsTheLevelNumber() throws {
        let squat = try XCTUnwrap(ExerciseCatalog.bundled.first { $0.id == "chair-squat" })
        XCTAssertEqual(squat.levelText(1), "팔짱 끼고 살짝 닿기")
        XCTAssertEqual(squat.levelText(3), "닿기 직전에 멈췄다 일어나기")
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
        XCTAssertEqual(ids(LibraryFilter(query: " 스쿼트 ")), ["chair-squat", "squat"])
    }

    func testBodyPart() {
        XCTAssertEqual(ids(LibraryFilter(bodyPart: .neckShoulder)),
                       ["neck-shoulder-stretch", "shoulder-roll", "arm-circle", "wall-angel", "neck-back-stretch",
                        "cross-body-shoulder-stretch"])
    }

    func testDurationBuckets() {
        XCTAssertEqual(ids(LibraryFilter(duration: .upTo1)).count, 37)
        XCTAssertEqual(ids(LibraryFilter(duration: .two)), ["box-breathing", "long-exhale"])
        XCTAssertEqual(ids(LibraryFilter(duration: .from3)),
                       ["march-in-place", "fast-march", "stair-climb", "step-jack", "skater-step"])
    }

    func testTagAndBodyPartCombine() {
        XCTAssertEqual(ids(LibraryFilter(bodyPart: .neckShoulder, tag: .atDesk)),
                       ["neck-shoulder-stretch", "shoulder-roll", "neck-back-stretch", "cross-body-shoulder-stretch"])
    }

    func testFavoritesOnly() {
        XCTAssertEqual(ids(LibraryFilter(favoritesOnly: true), favorites: ["march-in-place"]), ["march-in-place"])
    }

    func testSwitchingTabsClearsChipsButKeepsQueryAndFavorites() {
        let filter = LibraryFilter(query: "스쿼트", bodyPart: .lowerBody, tag: .quiet, favoritesOnly: true)
        XCTAssertEqual(filter.withoutChips, LibraryFilter(query: "스쿼트", favoritesOnly: true))
    }

    @MainActor
    func testLibraryModelTabSwitchClearsChips() async throws {
        // 목록은 해 본 동작만 보여 주므로 맨몸 스쿼트와 의자 스쿼트를 한 번씩 한 기록을 둔다.
        let repository = PreviewSnackRepository(seedDays: { _ in false })
        for (index, id) in ["squat", "chair-squat"].enumerated() {
            try await repository.save(SnackLog(date: DayKey.string(from: Date()), slot: nil, exerciseID: id, completed: true,
                                               source: .library, entryID: "entry-\(index)"))
        }
        let model = LibraryModel(repository: repository)
        await model.load()
        model.filter.bodyPart = .lowerBody
        model.filter.query = "스쿼트"
        XCTAssertEqual(model.visible.map(\.id), ["chair-squat", "squat"])
        model.select(.situation)
        XCTAssertNil(model.filter.bodyPart)
        XCTAssertEqual(model.filter.query, "스쿼트")
    }
}

/// Android `PlayerViewModelTest.kt`와 같은 경우를 검사한다.
@MainActor
final class PlayerModelTests: XCTestCase {
    // 2027-03-17(수) 13:00 KST, 3주차 스낵을 하는 날
    private let clock: @Sendable () -> Date = { Date(timeIntervalSince1970: 1_805_256_000) }
    private let alarms = InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))

    private func player(_ target: PlayerRequest.Target, repo: PreviewSnackRepository,
                        source: SnackLog.Source = .today, alarms: (any AlarmSettingsStore)? = nil) -> PlayerModel {
        PlayerModel(request: PlayerRequest(date: "2027-03-17", target: target, source: source),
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
        XCTAssertEqual(model.title, "점심 스낵 · 4분")
        XCTAssertEqual(model.routine?.moves.map(\.exercise.id), ["calf-raise", "wall-push-up", "seated-knee-raise", "side-leg-raise"])
        XCTAssertEqual(model.countdownNumber, 2)
        await advance(model, 1)
        XCTAssertEqual(model.countdownNumber, 1)
        await advance(model, 0.5)
        XCTAssertEqual(model.phase, .running)
        XCTAssertEqual(model.focusIndex, 0)
        XCTAssertEqual(model.focusSet, 1)
        // 근력 동작은 20초 × 2세트, 세트 사이에도 15초 쉰다.
        let first = try XCTUnwrap(model.focusMove)
        XCTAssertEqual(first.prescription, "20초 × 2세트")
        XCTAssertEqual(model.run.position?.secondsLeft, 20)
        XCTAssertEqual(model.upNext, .set(first, number: 2))
        XCTAssertEqual(model.remainingText, "4:25")

        // 20초가 지나면 저절로 쉬는 시간: 같은 동작의 2세트를 미리 보여 준다.
        await advance(model, 20)
        XCTAssertTrue(model.isResting)
        XCTAssertEqual(model.focusMove?.exercise.id, "calf-raise")
        XCTAssertEqual(model.focusSet, 2)
        XCTAssertEqual(model.tip, model.focusMove?.exercise.steps.first)
        await advance(model, 15)
        XCTAssertFalse(model.isResting)
        XCTAssertEqual(model.focusIndex, 0)
        XCTAssertEqual(model.focusSet, 2)
        guard case let .move(next) = model.upNext else { return XCTFail("다음 동작이어야 해요") }
        XCTAssertEqual(next.exercise.id, "wall-push-up")

        // 2세트가 끝나면 쉬는 시간 뒤 다음 동작의 1세트.
        await advance(model, 20)
        XCTAssertTrue(model.isResting)
        XCTAssertEqual(model.focusMove?.exercise.id, "wall-push-up")
        XCTAssertEqual(model.focusSet, 1)
        await advance(model, 15)
        XCTAssertFalse(model.isResting)
        XCTAssertEqual(model.focusIndex, 1)

        // 기록은 끝날 때 한 번만 남는다.
        var lunch = try await repo.logs(dateKey: "2027-03-17").first { $0.slot == .lunch }
        XCTAssertNil(lunch)
        await advance(model, 195)
        XCTAssertEqual(model.phase, .done)
        lunch = try await repo.logs(dateKey: "2027-03-17").first { $0.slot == .lunch }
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
        // 미리보기 저장소는 지난 날마다 아침을 채운다: 4주 내내 했고, 이번 주(월~수) 아침 3 + 오늘 점심 1.
        XCTAssertEqual(summary.streak, SnackStats.lookbackDays)
        XCTAssertEqual(summary.weekCount, 4)
        XCTAssertEqual(summary.week.map(\.done), [true, true, true, false, false, false, false])
        XCTAssertEqual(model.activeText, "4:25")
    }

    func testTipFollowsTheMoveProgress() async {
        let model = player(.slot(.lunch), repo: PreviewSnackRepository(settings: alarms, completedSlots: []))
        await model.load()
        model.startNow()
        let steps = model.focusMove?.exercise.steps ?? []
        XCTAssertEqual(model.tip, steps.first)
        await advance(model, 10) // 한 세트 20초 중 10초: 두 번째 줄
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
        let morning = try await repo.logs(dateKey: "2027-03-17").first { $0.slot == .morning }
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
        XCTAssertEqual(model.title, "벽 짚고 팔굽혀펴기 · 1분")
        XCTAssertEqual(model.moveCount, 1)
        // 근력 동작은 라이브러리에서도 2세트: 1분을 30초 × 2로 나누고 사이에 15초 쉰다.
        let move = try XCTUnwrap(model.focusMove)
        XCTAssertEqual(move.prescription, "30초 × 2세트")
        XCTAssertEqual(model.run.restSeconds, Routine.singleRestSeconds)
        XCTAssertEqual(model.upNext, .set(move, number: 2))
        model.startNow()
        for _ in 0..<3 { await model.skip() } // 1세트 → 쉬기 → 2세트 → 끝
        XCTAssertEqual(model.phase, .done)
        let logs = try await repo.logs(dateKey: "2027-03-17")
        XCTAssertEqual(logs.count, 1)
        XCTAssertNil(logs.first?.slot)
        XCTAssertEqual(logs.first?.exerciseID, "wall-push-up")
        XCTAssertNil(logs.first?.sessionID)
        XCTAssertEqual(logs.first?.source, .library)
        XCTAssertNotNil(logs.first?.documentID)
        XCTAssertEqual(model.summary?.todayCount, 1)
    }

    func testLibraryExerciseRunsAtTheLevelChosenInTheDetail() async {
        let model = player(.exercise("wall-push-up", level: 2), repo: PreviewSnackRepository(settings: alarms, completedSlots: []),
                           source: .library)
        await model.load()
        XCTAssertEqual(model.focusMove?.level, 2)
        XCTAssertEqual(model.focusMove?.levelLabel, "2단계")
        XCTAssertEqual(model.focusMove?.levelText, "벽에서 멀리 서서")
    }

    func testAlarmsOffAsksToTurnThemOn() async throws {
        let off = InMemoryAlarmSettingsStore(AlarmSettings(enabled: false))
        let model = player(.slot(.lunch), repo: PreviewSnackRepository(settings: off, completedSlots: []), alarms: off)
        await model.load()
        model.startNow()
        for _ in 0..<15 { await model.skip() } // 동작 4개 × 2세트와 그 사이 쉬기 7번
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

    /// 이슈 #216: 아침(알림 09:00) 스낵을 `start`에 시작해 끝까지 한다.
    private func finishMorning(startedAt start: ClockTime, repo: PreviewSnackRepository) async -> PlayerModel {
        let started = DayKey.date("2027-03-18", at: start)
        let model = PlayerModel(request: PlayerRequest(date: "2027-03-18", target: .slot(.morning), source: .today),
                                repository: repo, alarmSettings: alarms, clock: { started })
        await model.load()
        model.startNow()
        for _ in 0..<20 where model.phase == .running { await model.skip() }
        XCTAssertEqual(model.phase, .done)
        return model
    }

    func testSnackStartedWithinThirtyMinutesOfTheAlarmOpensCards() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        let model = await finishMorning(startedAt: ClockTime(hour: 9, minute: 29), repo: repo)
        XCTAssertEqual(model.opensCards, true)
        let logs = try await repo.logs(dateKey: "2027-03-18")
        let morning = try XCTUnwrap(logs.first { $0.slot == .morning })
        XCTAssertEqual(morning.onTime, true)
        XCTAssertTrue(morning.opensCards)
    }

    func testLateSnackIsSavedButOpensNoCards() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        let model = await finishMorning(startedAt: ClockTime(hour: 9, minute: 30), repo: repo)
        XCTAssertEqual(model.opensCards, false)
        let logs = try await repo.logs(dateKey: "2027-03-18")
        let morning = try XCTUnwrap(logs.first { $0.slot == .morning })
        XCTAssertTrue(morning.completed)
        XCTAssertEqual(morning.onTime, false)
        XCTAssertFalse(morning.opensCards)
    }

    func testReplayingLateKeepsCardsOpenedOnTimeThatDay() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        _ = await finishMorning(startedAt: ClockTime(hour: 9, minute: 10), repo: repo)
        let replay = await finishMorning(startedAt: ClockTime(hour: 11, minute: 0), repo: repo)
        XCTAssertEqual(replay.opensCards, true)
        let mornings = try await repo.logs(dateKey: "2027-03-18").filter { $0.slot == .morning }
        XCTAssertEqual(mornings.count, 1)
        XCTAssertEqual(mornings.first?.onTime, true)
    }

    func testCountdownStartCountsAsTheStartTime() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        let started = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 45))
        let model = PlayerModel(request: PlayerRequest(date: "2027-03-18", target: .slot(.lunch), source: .notification),
                                repository: repo, alarmSettings: alarms, clock: { started })
        await model.load()
        await advance(model, 2) // 카운트다운이 저절로 끝난다
        XCTAssertEqual(model.phase, .running)
        for _ in 0..<20 where model.phase == .running { await model.skip() }
        XCTAssertEqual(model.opensCards, true)
        let logs = try await repo.logs(dateKey: "2027-03-18")
        XCTAssertEqual(logs.first { $0.slot == .lunch }?.onTime, true)
    }

    func testAlarmsOffUsesTheSameAlarmTimes() async {
        let off = InMemoryAlarmSettingsStore(AlarmSettings(enabled: false))
        let started = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 40))
        let model = PlayerModel(request: PlayerRequest(date: "2027-03-18", target: .slot(.lunch), source: .today),
                                repository: PreviewSnackRepository(settings: off, completedSlots: []), alarmSettings: off,
                                clock: { started })
        await model.load()
        model.startNow()
        for _ in 0..<20 where model.phase == .running { await model.skip() }
        XCTAssertEqual(model.opensCards, true)
    }

    // 이슈 #207: 완료 화면의 새 카드는 이번 스낵으로 처음 연 동작만.

    /// 오늘 아침 스낵 ID와 그 동작(스낵 순서, 같은 동작은 한 번).
    private func morningMoves(_ repo: PreviewSnackRepository) async throws -> (session: String, moves: [String]) {
        let plans = try await repo.plans(dateKey: "2027-03-18")
        let plan = try XCTUnwrap(plans.first { $0.slot == .morning })
        var seen = Set<String>()
        return (plan.routine.id, plan.routine.moves.map(\.exercise.id).filter { seen.insert($0).inserted })
    }

    func testOnTimeSnackFlipsOnlyMovesNotOpenedBefore() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        let morning = try await morningMoves(repo)
        // 운동 목록에서 한 동작은 열린 카드, 늦게 한 스낵의 동작은 아직 안 열린 카드다.
        try await repo.save(SnackLog(date: "2027-03-17", slot: nil, exerciseID: morning.moves[0], completed: true,
                                     source: .library, entryID: "e1"))
        try await repo.save(SnackLog(date: "2027-03-16", slot: .morning, sessionID: morning.session, completed: true, onTime: false))
        let model = await finishMorning(startedAt: ClockTime(hour: 9, minute: 5), repo: repo)
        XCTAssertEqual(model.newCards.map(\.id), Array(morning.moves.dropFirst()))
    }

    func testLateSnackFlipsNoCards() async {
        let model = await finishMorning(startedAt: ClockTime(hour: 9, minute: 30),
                                        repo: PreviewSnackRepository(settings: alarms, completedSlots: []))
        XCTAssertEqual(model.newCards.map(\.id), [])
    }

    func testReplayFlipsNoCards() async throws {
        let repo = PreviewSnackRepository(settings: alarms, completedSlots: [])
        let morning = try await morningMoves(repo)
        let first = await finishMorning(startedAt: ClockTime(hour: 9, minute: 10), repo: repo)
        XCTAssertEqual(first.newCards.map(\.id), morning.moves)
        let replay = await finishMorning(startedAt: ClockTime(hour: 9, minute: 20), repo: repo)
        XCTAssertEqual(replay.newCards.map(\.id), [])
    }

    func testLibraryRunFlipsNoCards() async {
        let model = player(.exercise("wall-push-up"), repo: PreviewSnackRepository(settings: alarms, completedSlots: []),
                           source: .library)
        await model.load()
        model.startNow()
        for _ in 0..<3 { await model.skip() } // 1세트 → 쉬기 → 2세트 → 끝
        XCTAssertEqual(model.phase, .done)
        XCTAssertEqual(model.newCards.map(\.id), [])
    }
}
