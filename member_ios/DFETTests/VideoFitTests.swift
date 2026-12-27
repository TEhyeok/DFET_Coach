import XCTest
@testable import DFET

/// 동작 영상이 휴대폰마다 다른 영상 자리에 맞는지. Android `VideoFitTest`와 같은 값을 쓴다.
final class VideoFitTests: XCTestCase {
    /// 플레이어의 영상 자리(폭, 높이) 어림값.
    private let areas: [(CGFloat, CGFloat)] = [
        // iPhone SE, 12·13 mini, 12~14·16e, 15·16, 17·16~18 Pro, 11·XR, Air, 15·16 Plus, 16~18 Pro Max
        (335, 330), (335, 315), (350, 368), (353, 364), (362, 383), (374, 419), (380, 415), (390, 444), (400, 465),
        // Galaxy S, A, S 플러스·울트라, A50대·FE, Pixel
        (320, 315), (320, 335), (344, 381), (372, 441), (372, 458),
        // 접는 휴대폰: Z 플립, 폴드 바깥, iPhone Duo 접은 화면, 폴드 펼친 화면, iPhone Duo 펼쳐서 세로·가로
        (320, 373), (283, 329), (426, 315), (579, 365), (629, 492), (456, 533),
    ]

    func testVideoFillsEveryPhoneWithTheWholeBodyInside() {
        for (width, height) in areas {
            let video = VideoFit.size(of: VideoFit.standard, in: CGSize(width: width, height: height))
            XCTAssertGreaterThanOrEqual(video.width, width - 0.01, "\(width)×\(height)")
            XCTAssertEqual(video.height, height, accuracy: 0.01, "\(width)×\(height)")
            XCTAssertLessThanOrEqual(video.height * 4 / 5, width + 0.01, "\(width)×\(height)")
        }
    }

    func testWholeBodyStaysInsideAnyShape() {
        for width in stride(from: CGFloat(200), through: 1000, by: 20) {
            for height in stride(from: CGFloat(100), through: 1000, by: 20) {
                let video = VideoFit.size(of: VideoFit.standard, in: CGSize(width: width, height: height))
                XCTAssertLessThanOrEqual(video.height, height + 0.01, "\(width)×\(height)")
                XCTAssertLessThanOrEqual(video.height * 4 / 5, width + 0.01, "\(width)×\(height)")
            }
        }
    }

    func testOlderVideoIsShownWhole() {
        let video = VideoFit.size(of: CGSize(width: 1280, height: 720), in: CGSize(width: 362, height: 383))
        XCTAssertEqual(video.width, 362, accuracy: 0.01)
        XCTAssertEqual(video.height, 203.6, accuracy: 0.1)
    }
}
