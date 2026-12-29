import SwiftUI
import XCTest
@testable import DFET

/// 운동 화면의 안내 글은 한 세트 안에서 차례로 바뀐다. 글 길이가 달라도 위 영상 칸의 크기가 그대로인지 본다.
@MainActor
final class StepTipTests: XCTestCase {
    /// 안내 글의 폭(iPhone SE, 17, 18 Pro Max): 화면 폭에서 양옆 여백 40, 간격 12 두 번, 타이머 118을 뺀 값.
    private let widths: [CGFloat] = [193, 220, 258]

    private func height(_ steps: [String], showing tip: String, width: CGFloat) -> CGFloat {
        UIHostingController(rootView: StepTip(steps: steps, tip: tip))
            .sizeThatFits(in: CGSize(width: width, height: 1000)).height
    }

    func testEveryStepOfAMoveTakesTheSameHeight() {
        for width in widths {
            for move in ExerciseCatalog.bundled {
                let heights = Set(move.steps.map { height(move.steps, showing: $0, width: width) })
                XCTAssertEqual(heights.count, 1, "\(move.title) \(width): \(heights)")
            }
        }
    }

    func testShortStepKeepsTheRoomOfTheLongestStep() {
        let steps = ["바로 서요.", "등을 평평하게 둔 채 엉덩이를 앞으로 밀며 천천히 일어나요."]
        let alone = steps.map { height([$0], showing: $0, width: widths[0]) }
        XCTAssertLessThan(alone[0], alone[1], "따로 놓으면 글 길이에 따라 높이가 다르다")
        XCTAssertEqual(height(steps, showing: steps[0], width: widths[0]), alone[1], accuracy: 0.5)
    }
}
