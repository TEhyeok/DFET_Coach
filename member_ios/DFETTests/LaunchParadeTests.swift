import UIKit
import XCTest
@testable import DFET

/// 로딩 화면 동작 줄. Android `LaunchParadeTest`와 같다.
final class LaunchParadeTests: XCTestCase {
    // 한 바퀴 = 그림 폭 합 320 + 간격 22 × 8 = 496pt(화면 390pt보다 길다).
    private let parade = LaunchParade(sizes: [CGSize(width: 40, height: 80), CGSize(width: 50, height: 70),
                                              CGSize(width: 30, height: 82)]
                                      + Array(repeating: CGSize(width: 40, height: 80), count: 5))

    func testFirstFigureIsCenteredAndLimeAtTheSpotlightTime() throws {
        let first = try XCTUnwrap(parade.placements(width: 390, time: LaunchParade.spotlightTime).first { $0.index == 0 })
        XCTAssertEqual(first.x + 20, 195, accuracy: 0.001)
        XCTAssertEqual(first.highlight, 1, accuracy: 0.001)
        XCTAssertEqual(first.opacity, 1, accuracy: 0.001)
    }

    func testTheFigureOnItsLeftComesToTheCenterNext() throws {
        // 두 그림 가운데 사이(20 + 22 + 25 = 67pt)를 지나는 시간 뒤.
        let later = LaunchParade.spotlightTime + 67 / Double(LaunchParade.speed)
        let spots = parade.placements(width: 390, time: later)
        let second = try XCTUnwrap(spots.first { $0.index == 1 })
        XCTAssertEqual(second.x + 25, 195, accuracy: 0.001)
        XCTAssertEqual(second.highlight, 1, accuracy: 0.001)
        let first = try XCTUnwrap(spots.first { $0.index == 0 })
        XCTAssertLessThan(first.highlight, 0.2, "67pt 지나가면 라임이 거의 빠진다")
        XCTAssertLessThan(first.opacity, 0.5)
    }

    func testOneLapLaterTheParadeLooksTheSame() {
        let now = parade.placements(width: 390, time: 0.3)
        let lapLater = parade.placements(width: 390, time: 0.3 + 496 / Double(LaunchParade.speed))
        XCTAssertEqual(now.map(\.index), lapLater.map(\.index))
        for (a, b) in zip(now, lapLater) {
            XCTAssertEqual(a.x, b.x, accuracy: 0.001)
            XCTAssertEqual(a.opacity, b.opacity, accuracy: 0.001)
        }
    }

    func testFiguresFadeOutAtTheScreenEdges() {
        for spot in parade.placements(width: 390, time: 1.2) {
            let center = spot.x + parade.sizes[spot.index].width / 2
            if center < 0 || center > 390 { XCTAssertLessThan(spot.opacity, 0.3) }
        }
    }

    func testEveryFigureIsABundledMoveWithItsSilhouette() {
        let ids = Set(ExerciseCatalog.bundled.map(\.id))
        XCTAssertEqual(Set(LaunchParade.figureIDs).count, LaunchParade.figureIDs.count)
        for id in LaunchParade.figureIDs {
            XCTAssertTrue(ids.contains(id), id)
            XCTAssertNotNil(DFPhoto.image(LaunchParade.fileName(id)), id)
        }
        XCTAssertNotNil(DFPhoto.image(LaunchParade.logoFileName))
    }
}
