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

    func testAnalysisCountsWeekSnacksAndCollectedCards() async throws {
        let model = AnalysisModel(repository: try await repository(), now: { [noon] in noon })
        await model.load()
        XCTAssertNil(model.loadError)
        XCTAssertEqual(model.weekSnacks, 2)
        XCTAssertEqual(model.collectedCount, 5)
        XCTAssertEqual(model.catalog.count, ExerciseCatalog.bundled.count)
    }
}
