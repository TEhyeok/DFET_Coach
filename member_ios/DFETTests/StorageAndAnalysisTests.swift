import XCTest
@testable import DFET

/// 라이브러리 보관함·운동팩과 분석 탭이 기록 전체에서 세는 값. Android `StorageAndAnalysisTest`와 같은 경우를 검사한다.
@MainActor
final class StorageAndAnalysisTests: XCTestCase {
    /// 2027-03-18(목) 12:00 서울.
    private let noon = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 0))

    /// 저절로 채우는 기록 없이, 이번 주 기록 넷만 둔다.
    /// 'w01-morning' 스낵은 어깨 돌리기·팔 돌리기·발목 돌리기·길게 내쉬기 네 동작이다.
    private func repository() async throws -> PreviewSnackRepository {
        let store = PreviewSnackRepository(settings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true)),
                                           seedDays: { _ in false })
        try await store.save(SnackLog(date: "2027-03-15", slot: .morning, sessionID: "w01-morning", completed: true, feeling: .easy))
        try await store.save(SnackLog(date: "2027-03-16", slot: .morning, sessionID: "w01-morning", completed: true, feeling: .hard))
        // 건너뛴 스낵은 세지 않는다.
        try await store.save(SnackLog(date: "2027-03-17", slot: .lunch, sessionID: "w01-lunch", completed: false))
        // 운동 목록 기록: 모은 카드와 운동 기록 수에는 들고, 이번 주 스낵에는 들지 않는다.
        try await store.save(SnackLog(date: "2027-03-17", slot: nil, exerciseID: "chair-squat", completed: true,
                                      feeling: .okay, source: .library, entryID: "entry-1"))
        return store
    }

    func testStorageCountsAndLists() async throws {
        let model = LibraryModel(repository: try await repository(), clock: { [noon] in noon })
        await model.load()
        XCTAssertNil(model.logsError)
        XCTAssertEqual(model.doneCount, 3)
        // 동작 목록 순서. 즐겨찾기는 미리보기 저장소의 기본 둘.
        XCTAssertEqual(model.exercises(in: .favorites).map(\.id), ["chair-squat", "wall-push-up"])
        // 마지막 느낌이 '어려워요'인 스낵의 네 동작. 의자 스쿼트는 '적당해요'.
        XCTAssertEqual(model.exercises(in: .hard).map(\.id), ["shoulder-roll", "arm-circle", "ankle-circle", "long-exhale"])
        XCTAssertEqual(model.exercises(in: .untried).count, model.all.count - 5)
        XCTAssertFalse(model.exercises(in: .untried).contains { $0.id == "chair-squat" })
    }

    func testPacksShowTheCollectedCardsInCatalogOrder() async throws {
        let model = LibraryModel(repository: try await repository(), clock: { [noon] in noon })
        await model.load()
        let collected = model.collectedIDs
        XCTAssertEqual(collected.count, 5)
        let perPack = ExercisePack.allCases.map { pack in
            pack.exercises(in: model.all).map(\.id).filter { collected.contains($0) }
        }
        // 몸 깨우기·스트레칭·하체 근력·상체·몸통 근력·걷기·호흡 순서.
        XCTAssertEqual(perPack, [["shoulder-roll", "arm-circle", "ankle-circle"], [], ["chair-squat"], [], ["long-exhale"]])
        // 전체 동작 목록은 머리글로 묶어도 빠지는 동작이 없다.
        XCTAssertEqual(model.sections.flatMap(\.exercises).count, model.all.count)
    }

    func testMoveDetailShowsMyRecordAndThisWeeksLevel() async throws {
        let model = LibraryModel(repository: try await repository(), clock: { [noon] in noon })
        await model.load()
        // 어깨 돌리기는 아침 스낵 두 번(15일 '쉬웠어요', 16일 '어려워요'). 느낌은 새것부터.
        XCTAssertEqual(model.record(for: "shoulder-roll"),
                       SnackInsights.MoveRecord(firstDate: "2027-03-15", lastDate: "2027-03-16", count: 2, recentFeelings: [.hard, .easy]))
        XCTAssertEqual(model.record(for: "chair-squat")?.count, 1)
        XCTAssertNil(model.record(for: "wall-push-up"))
        // 3주차 스낵은 모두 1단계이고, 벽 짚고 팔굽혀펴기는 점심 스낵에 있다. 의자에서 일어나 앉기는 이번 주 스낵에 없다.
        XCTAssertEqual(model.plannedLevels["wall-push-up"], 1)
        XCTAssertNil(model.plannedLevels["chair-squat"])
    }

    func testMoveDetailStartsAtThisWeeksLevel() async throws {
        // 2027-04-15(목) 7주차: 아침 스낵의 어깨 돌리기가 2단계.
        let april = DayKey.date("2027-04-15", at: ClockTime(hour: 12, minute: 0))
        let model = LibraryModel(repository: try await repository(), clock: { april })
        await model.load()
        let roll = try XCTUnwrap(model.all.first { $0.id == "shoulder-roll" })
        let squat = try XCTUnwrap(model.all.first { $0.id == "chair-squat" })
        XCTAssertEqual(model.startLevel(for: roll), 2)
        XCTAssertEqual(model.startLevel(for: squat), 1)
    }

    func testAnalysisCountsWeekSnacksAndCollectedCards() async throws {
        let model = AnalysisModel(repository: try await repository(), now: { [noon] in noon })
        await model.load()
        XCTAssertNil(model.loadError)
        XCTAssertEqual(model.weekSnacks, 2)
        XCTAssertEqual(model.collectedCount, 5)
        XCTAssertEqual(model.catalog.count, ExerciseCatalog.bundled.count)
    }
}
