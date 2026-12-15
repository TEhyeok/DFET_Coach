import XCTest
@testable import DFET

private func exercise(_ id: String, _ title: String, code: String? = nil) -> Exercise {
    Exercise(id: id, title: title, durationSeconds: 60, bodyPart: .fullBody, difficulty: .easy,
             equipment: nil, tags: [], steps: [], caution: nil, videoURL: nil, thumbnailURL: nil, code: code)
}

/// 운동팩과 전체 동작 목록 머리글. Android `PackTest`와 같은 경우를 검사한다.
final class PackTests: XCTestCase {
    private let catalog = ExerciseCatalog.bundled

    func testEveryBundledMoveIsInExactlyOnePackByItsCode() {
        XCTAssertTrue(catalog.allSatisfy { ExercisePack.of($0) != nil })
        XCTAssertEqual(ExercisePack.allCases.map { $0.exercises(in: catalog).count }.reduce(0, +), catalog.count)
        for pack in ExercisePack.allCases {
            XCTAssertTrue(pack.exercises(in: catalog).allSatisfy { pack.families.contains($0.code!.first!) }, pack.title)
        }
        // 동작 목록 순서(코드 순서) 그대로.
        XCTAssertEqual(ExercisePack.wakeUp.exercises(in: catalog).compactMap(\.code),
                       ["M01", "M02", "M03", "M04", "M05", "M06", "M07", "M08"])
        XCTAssertEqual(ExercisePack.upperCore.exercises(in: catalog).compactMap(\.code), ["U01", "U02", "U03", "C01", "C02", "C03"])
        XCTAssertEqual(ExercisePack.walkBreath.exercises(in: catalog).compactMap(\.code),
                       ["A01", "A02", "A03", "A04", "A05", "B01", "B02"])
    }

    func testMovesWithoutAKnownCodeHaveNoPack() {
        XCTAssertNil(ExercisePack.of(exercise("a", "이름", code: nil)))
        XCTAssertNil(ExercisePack.of(exercise("b", "이름", code: "X01")))
        XCTAssertEqual(ExercisePack.of(exercise("c", "이름", code: "S07")), .stretch)
    }

    func testInitialFoldsDoubleConsonantsAndPutsOtherScriptsUnderHash() {
        XCTAssertEqual(LibraryIndex.initial(of: "목 옆 늘리기"), "ㅁ")
        XCTAssertEqual(LibraryIndex.initial(of: "까치발 들기"), "ㄱ")
        XCTAssertEqual(LibraryIndex.initial(of: "떼어 놓기"), "ㄷ")
        XCTAssertEqual(LibraryIndex.initial(of: "쌓기"), "ㅅ")
        XCTAssertEqual(LibraryIndex.initial(of: "힘 빼기"), "ㅎ")
        XCTAssertEqual(LibraryIndex.initial(of: "W 들기"), "#")
        XCTAssertEqual(LibraryIndex.initial(of: ""), "#")
    }

    func testSectionsAreInKoreanOrderWithOtherScriptsLast() {
        let moves = [exercise("p", "팔 크게 돌리기"), exercise("w", "W 들기"), exercise("k", "까치발 들기"),
                     exercise("g", "계단 오르기"), exercise("m", "목 옆 늘리기"), exercise("l", "길게 내쉬기")]
        let sections = LibraryIndex.sections(moves)
        XCTAssertEqual(sections.map(\.initial), ["ㄱ", "ㅁ", "ㅍ", "#"])
        XCTAssertEqual(sections[0].exercises.map(\.id), ["g", "l", "k"])
        XCTAssertEqual(sections.flatMap(\.exercises).count, moves.count)
    }

    func testBundledListHasEveryMoveOnceUnderDistinctHeaders() {
        let sections = LibraryIndex.sections(catalog)
        XCTAssertEqual(Set(sections.flatMap(\.exercises).map(\.id)), Set(catalog.map(\.id)))
        XCTAssertEqual(Set(sections.map(\.initial)).count, sections.count)
    }

    func testSearchingHidesPacksAndAnyFilterChangesTheListTitle() {
        XCTAssertFalse(LibraryFilter().isSearching)
        XCTAssertFalse(LibraryFilter().isActive)
        XCTAssertFalse(LibraryFilter(query: "  ").isSearching)
        XCTAssertTrue(LibraryFilter(query: "스쿼트").isSearching)
        XCTAssertTrue(LibraryFilter(favoritesOnly: true).isSearching)
        XCTAssertFalse(LibraryFilter(bodyPart: .lowerBody).isSearching)
        XCTAssertTrue(LibraryFilter(bodyPart: .lowerBody).isActive)
    }
}
