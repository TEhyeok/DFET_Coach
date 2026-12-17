import XCTest
@testable import DFET

/// 라이브러리 보관함·운동팩과 분석 탭이 기록 전체에서 세는 값. Android `StorageAndAnalysisTest`와 같은 경우를 검사한다.
@MainActor
final class StorageAndAnalysisTests: XCTestCase {
    /// 2027-03-18(목) 12:00 서울.
    private let noon = DayKey.date("2027-03-18", at: ClockTime(hour: 12, minute: 0))

    /// 저절로 채우는 기록 없이, 이번 주 기록 넷만 둔다.
    /// 'w01-morning' 스낵은 어깨 돌리기·팔 돌리기·발목 돌리기·기지개 켜기 네 동작이다.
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
        // 운동 기록 카드의 이번 주 월~금: 월·화 스낵, 수요일은 운동 목록 기록(건너뛴 점심은 빼도 남는다), 목요일이 오늘.
        XCTAssertEqual(model.weekdays.map(\.label), ["월", "화", "수", "목", "금"])
        XCTAssertEqual(model.weekdays.map(\.done), [true, true, true, false, false])
        XCTAssertEqual(model.weekdays.filter(\.isToday).map(\.key), ["2027-03-18"])
        // 동작 목록 순서. 미리보기 저장소의 기본 즐겨찾기 둘 가운데 안 해 본 벽 짚고 팔굽혀펴기는 공개하지 않는다.
        XCTAssertEqual(model.exercises(in: .favorites).map(\.id), ["chair-squat"])
        // 마지막 느낌이 '어려워요'인 스낵의 네 동작. 의자 스쿼트는 '적당해요'.
        XCTAssertEqual(model.exercises(in: .hard).map(\.id), ["shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach"])
    }

    func testListAndSearchShowOnlyTheMovesDoneSoFar() async throws {
        let model = LibraryModel(repository: try await repository(), clock: { [noon] in noon })
        XCTAssertFalse(model.historyLoaded)
        await model.load()
        XCTAssertTrue(model.historyLoaded)
        // 목록 순서(몸 깨우기 동작, 기지개 켜기, 의자에서 일어나 앉기). 건너뛴 점심 스낵의 동작은 없다.
        XCTAssertEqual(model.visible.map(\.id), ["shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach", "chair-squat"])
        XCTAssertEqual(model.sections.flatMap(\.exercises).count, 5)
        // 안 해 본 동작은 이름으로 찾아도, 즐겨찾기여도 나오지 않는다.
        model.filter.query = "스쿼트"
        XCTAssertEqual(model.visible.map(\.id), [])
        model.filter = LibraryFilter(favoritesOnly: true)
        XCTAssertEqual(model.visible.map(\.id), ["chair-squat"])
    }

    func testPacksShowTheCollectedCardsInCatalogOrder() async throws {
        let model = LibraryModel(repository: try await repository(), clock: { [noon] in noon })
        await model.load()
        let collected = model.collectedIDs
        XCTAssertEqual(collected.count, 5)
        let perPack = ExercisePack.allCases.map { pack in
            pack.exercises(in: model.all).map(\.id).filter { collected.contains($0) }
        }
        // 몸 깨우기·스트레칭·하체 근력·상체·몸통 근력·걷기 순서.
        XCTAssertEqual(perPack, [["shoulder-roll", "arm-circle", "ankle-circle"], ["overhead-reach"], ["chair-squat"], [], []])
    }

    func testMoveDetailShowsMyRecordAndTodaysLevel() async throws {
        let model = LibraryModel(repository: try await repository(), clock: { [noon] in noon })
        await model.load()
        // 어깨 돌리기는 아침 스낵 두 번(15일 '쉬웠어요', 16일 '어려워요'). 느낌은 새것부터.
        XCTAssertEqual(model.record(for: "shoulder-roll"),
                       SnackInsights.MoveRecord(firstDate: "2027-03-15", lastDate: "2027-03-16", count: 2, recentFeelings: [.hard, .easy]))
        XCTAssertEqual(model.record(for: "chair-squat")?.count, 1)
        XCTAssertNil(model.record(for: "wall-push-up"))
        // 오늘(3주차 목요일)은 복습 날이라 2주차 스낵을 한다. 모두 1단계이고, 벽 짚고 팔굽혀펴기와 의자에서 일어나 앉기는
        // 점심 스낵에 있다. 어깨 돌리기는 3주차 아침 스낵에만 있어 오늘 단계가 없다.
        XCTAssertEqual(model.plannedLevels["wall-push-up"], 1)
        XCTAssertEqual(model.plannedLevels["chair-squat"], 1)
        XCTAssertNil(model.plannedLevels["shoulder-roll"])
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

    func testAnalysisShowsTimeRatesAndBodyBalance() async throws {
        let model = AnalysisModel(repository: try await repository(), now: { [noon] in noon })
        await model.load()
        // 아침 스낵 두 번(2분 40초씩) + 의자에서 일어나 앉기 1분 = 6분 20초. 첫 기록 15일부터 나흘 평균 1분 35초.
        XCTAssertEqual(model.movedSeconds, 380)
        XCTAssertEqual(model.averageSeconds, 95)
        // 최근 14일(3월 5일~18일): 15·16일에 아침 스낵 하나씩. 건너뛴 점심과 운동 목록 기록은 그래프에 없다.
        XCTAssertEqual(model.recentDays.first?.date, "2027-03-05")
        XCTAssertEqual(model.recentDays.map(\.count), [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 0, 0])
        // 어제까지 평일 사흘(15~17일) 중 아침 이틀.
        XCTAssertEqual(model.slotRates[.morning], SnackInsights.SlotRate(done: 2, days: 3))
        XCTAssertEqual(model.slotRates[.lunch], SnackInsights.SlotRate(done: 0, days: 3))
        // 오늘은 아직이라 어제부터: 17·16·15일, 주말은 건너뛰고 12일(금)에서 끊긴다.
        XCTAssertEqual(model.streak, 3)
        // 어깨 돌리기·팔 돌리기 두 번씩(목·어깨 4), 발목 돌리기 두 번과 의자 한 번(하체 3), 기지개 켜기 두 번(전신 2).
        XCTAssertEqual(model.bodyParts, [.neckShoulder: 4, .back: 0, .lowerBody: 3, .upperBody: 0, .fullBody: 2])
        XCTAssertEqual(model.sittingBreaks, 3)
    }

    func testLateSnackCountsAsARecordButOpensNoCards() async throws {
        // 16일 오후 스낵(w01-afternoon 네 동작)을 알림 시각 30분이 지나 시작해 끝냈다(이슈 #216).
        let store = try await repository()
        try await store.save(SnackLog(date: "2027-03-16", slot: .afternoon, sessionID: "w01-afternoon", completed: true,
                                      feeling: .hard, onTime: false))
        let model = LibraryModel(repository: store, clock: { [noon] in noon })
        await model.load()
        // 기록(마친 수, 동작 기록)에는 든다.
        XCTAssertEqual(model.doneCount, 4)
        XCTAssertEqual(model.record(for: "wrist-stretch")?.count, 1)
        // 카드는 열지 않는다: 동작 목록, 모은 카드, 어려웠던 동작에 없다.
        XCTAssertEqual(model.visible.map(\.id), ["shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach", "chair-squat"])
        XCTAssertFalse(model.collectedIDs.contains("wrist-stretch"))
        XCTAssertEqual(model.exercises(in: .hard).map(\.id), ["shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach"])
        let analysis = AnalysisModel(repository: store, now: { [noon] in noon })
        await analysis.load()
        XCTAssertEqual(analysis.weekSnacks, 3)
        XCTAssertEqual(analysis.collectedCount, 5)
    }
}
