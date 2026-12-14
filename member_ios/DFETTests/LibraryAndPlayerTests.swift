import XCTest
@testable import DFET

final class ExerciseCatalogTests: XCTestCase {
    func testBundledFixtureDecodes() {
        let all = ExerciseCatalog.bundled
        XCTAssertEqual(all.count, 6)
        XCTAssertEqual(Set(all.map(\.id)).count, 6, "ids are unique")
        let squat = all.first { $0.id == "chair-squat" }
        XCTAssertEqual(squat?.bodyPart, .lowerBody)
        XCTAssertEqual(squat?.summary, "3분 · 하체 · 보통 · 의자 필요")
        XCTAssertNil(squat?.videoURL)
        XCTAssertFalse(all.contains { $0.steps.isEmpty })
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
        XCTAssertEqual(ids(LibraryFilter(query: " 스쿼트 ")), ["chair-squat"])
    }

    func testBodyPart() {
        XCTAssertEqual(ids(LibraryFilter(bodyPart: .neckShoulder)), ["neck-shoulder-stretch", "shoulder-roll"])
    }

    func testDurationBuckets() {
        XCTAssertEqual(ids(LibraryFilter(duration: .upTo2)), ["wall-push-up", "shoulder-roll"])
        XCTAssertEqual(ids(LibraryFilter(duration: .from3to4)),
                       ["neck-shoulder-stretch", "chair-squat", "march-in-place", "seated-back-twist"])
        XCTAssertEqual(ids(LibraryFilter(duration: .from5)), [])
    }

    func testTagAndDifficultyCombine() {
        XCTAssertEqual(ids(LibraryFilter(difficulty: .easy, tag: .atDesk)),
                       ["neck-shoulder-stretch", "shoulder-roll", "seated-back-twist"])
    }

    func testFavoritesOnly() {
        XCTAssertEqual(ids(LibraryFilter(favoritesOnly: true), favorites: ["march-in-place"]), ["march-in-place"])
    }
}

@MainActor
final class PlayerModelTests: XCTestCase {
    // 2027-03-18 13:00 KST
    private let clock: @Sendable () -> Date = { Date(timeIntervalSince1970: 1_805_342_400) }

    func testCompleteSlotSavesLogAndShowsSummary() async throws {
        let repo = PreviewSnackRepository(completedSlots: [.morning])
        let model = PlayerModel(request: PlayerRequest(date: "2027-03-18", target: .slot(.lunch), source: .notification),
                                repository: repo, clock: clock)
        await model.load()
        XCTAssertEqual(model.phase, .ready)
        XCTAssertEqual(model.exercise?.id, "chair-squat")
        XCTAssertEqual(model.headerTitle, "점심 스낵 운동 · 3분")

        await model.complete()
        XCTAssertEqual(model.phase, .done)
        XCTAssertEqual(model.completedToday, 2)
        XCTAssertEqual(model.nextAlarm?.slot, .afternoon)

        await model.choose(.hard)
        let lunch = try await repo.logs(dateKey: "2027-03-18").first { $0.slot == .lunch }
        XCTAssertEqual(lunch?.completed, true)
        XCTAssertEqual(lunch?.feeling, .hard)
        XCTAssertEqual(lunch?.source, .notification)

        await model.choose(.hard) // 다시 누르면 지운다
        let cleared = try await repo.logs(dateKey: "2027-03-18").first { $0.slot == .lunch }
        XCTAssertNil(cleared?.feeling)
    }

    func testSkipSavesIncompleteLog() async throws {
        let repo = PreviewSnackRepository(completedSlots: [])
        let model = PlayerModel(request: PlayerRequest(date: "2027-03-18", target: .slot(.morning), source: .today),
                                repository: repo, clock: clock)
        await model.load()
        let closed = await model.skip()
        XCTAssertTrue(closed)
        let morning = try await repo.logs(dateKey: "2027-03-18").first { $0.slot == .morning }
        XCTAssertEqual(morning?.completed, false)
    }

    func testLibraryExerciseHasNoSlot() async throws {
        let repo = PreviewSnackRepository(completedSlots: [])
        let model = PlayerModel(request: PlayerRequest(date: "2027-03-18", target: .exercise("wall-push-up"), source: .library),
                                repository: repo, clock: clock)
        await model.load()
        XCTAssertEqual(model.headerTitle, "운동 · 2분")
        await model.complete()
        let logs = try await repo.logs(dateKey: "2027-03-18")
        XCTAssertEqual(logs.count, 1)
        XCTAssertNil(logs.first?.slot)
        XCTAssertEqual(logs.first?.source, .library)
        XCTAssertNotNil(logs.first?.documentID)

        // 느낌은 같은 기록을 고친다(새 기록을 쌓지 않는다).
        await model.choose(.easy)
        let updated = try await repo.logs(dateKey: "2027-03-18")
        XCTAssertEqual(updated.count, 1)
        XCTAssertEqual(updated.first?.feeling, .easy)
        XCTAssertEqual(updated.first?.documentID, logs.first?.documentID)
    }

    func testUnknownExerciseIsNotFound() async {
        let model = PlayerModel(request: PlayerRequest(date: "2027-03-18", target: .exercise("nope"), source: .library),
                                repository: PreviewSnackRepository(), clock: clock)
        await model.load()
        XCTAssertEqual(model.phase, .notFound)
    }
}
