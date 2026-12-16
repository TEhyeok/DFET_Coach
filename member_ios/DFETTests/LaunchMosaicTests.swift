import UIKit
import XCTest
@testable import DFET

/// 로딩 화면 사진 타일. Android `LaunchMosaicTest`와 같다.
final class LaunchMosaicTests: XCTestCase {
    // iPhone 17 Pro 크기: 칸 134pt, 7줄(맨 아랫줄은 화면 밖으로 조금 잘린다).
    private let mosaic = LaunchMosaic(width: 402, height: 874)

    func testTilesCoverTheScreenInThreeColumnsFromTheTop() {
        XCTAssertEqual(mosaic.side, 134, accuracy: 0.001)
        XCTAssertEqual(mosaic.rows, 7)
        let cells = mosaic.tiles(at: 0).map(\.cell)
        XCTAssertEqual(cells.count, 21)
        XCTAssertEqual(cells.first, CGRect(x: 0, y: 0, width: 134, height: 134))
        XCTAssertEqual(cells.map(\.maxX).max() ?? 0, 402, accuracy: 0.001)
        XCTAssertGreaterThanOrEqual(cells.map(\.maxY).max() ?? 0, 874)
    }

    func testNothingShowsBeforeTheStartAndEverythingIsFullAtTheEnd() {
        XCTAssertTrue(mosaic.tiles(at: LaunchMosaic.start).allSatisfy { $0.scale == 0 })
        XCTAssertTrue(mosaic.tiles(at: mosaic.finishTime).allSatisfy { $0.scale == 1 })
        XCTAssertLessThanOrEqual(mosaic.finishTime, LaunchMosaic.settleTime)
        XCTAssertLessThanOrEqual(mosaic.finishTime, 1.9, "로딩 화면 최소 시간 안에 다 찬다")
    }

    func testTilesGrowFromTheBottomRowUp() {
        // 맨 아랫줄이 반쯤 찼을 때 맨 윗줄은 아직 하나도 안 나왔다.
        let tiles = mosaic.tiles(at: 0.55)
        let bottom = tiles.suffix(3).map(\.scale)
        let top = tiles.prefix(3).map(\.scale)
        XCTAssertTrue(bottom.allSatisfy { $0 > 0 }, "\(bottom)")
        XCTAssertTrue(top.allSatisfy { $0 == 0 }, "\(top)")
    }

    func testEachLaunchShowsDifferentBundledSportsPhotos() {
        XCTAssertEqual(LaunchMosaic.photoIDs.count, 36)
        XCTAssertEqual(Set(LaunchMosaic.photoIDs).count, 36)
        for id in LaunchMosaic.photoIDs {
            XCTAssertNotNil(DFPhoto.image(LaunchMosaic.fileName(id)), id)
        }
        // 이번 실행의 차례: 36장에서 겹치지 않게 24장. 휴대폰 한 화면(21칸)에 같은 사진이 두 번 나오지 않는다.
        XCTAssertEqual(LaunchMosaic.tileIDs.count, LaunchMosaic.perLaunch)
        XCTAssertEqual(Set(LaunchMosaic.tileIDs).count, LaunchMosaic.perLaunch)
        XCTAssertTrue(Set(LaunchMosaic.tileIDs).isSubset(of: LaunchMosaic.photoIDs))
        XCTAssertEqual(Set(mosaic.tiles(at: 0).map(\.photo)).count, 21)
        XCTAssertNotNil(DFPhoto.image(LaunchMosaic.logoFileName))
    }
}
