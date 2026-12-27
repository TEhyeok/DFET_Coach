import XCTest
@testable import DFET

/// 동작 영상 이름 규칙과 앱에 넣은 영상(이슈 #218). Android `MoveVideoTest`와 같다.
final class MoveVideoTests: XCTestCase {
    /// 앱에 넣은 영상이 있는 동작. `contracts/snack/videos/`와 README 표가 같아야 한다.
    private let expected: Set<String> = ["neck-shoulder-stretch", "shoulder-roll", "ankle-circle", "seated-knee-raise", "chair-squat"]

    func testFileNameFollowsTheExerciseID() {
        XCTAssertEqual(DFVideo.move("chair-squat"), "move-chair-squat.mp4")
    }

    func testServerVideoComesFirstThenTheBundledFile() throws {
        let id = try XCTUnwrap(expected.sorted().first)
        let move = try XCTUnwrap(ExerciseCatalog.bundled.first { $0.id == id })
        XCTAssertEqual(DFVideo.url(for: move)?.lastPathComponent, DFVideo.move(id))
        let server = try XCTUnwrap(URL(string: "https://example.com/\(id).mp4"))
        let remote = Exercise(id: id, title: move.title, durationSeconds: move.durationSeconds, bodyPart: move.bodyPart,
                              difficulty: move.difficulty, equipment: nil, tags: [], steps: [], caution: nil,
                              videoURL: server, thumbnailURL: nil)
        XCTAssertEqual(DFVideo.url(for: remote), server)
    }

    func testLevelVideoComesFirstAndTheDefaultOnlyForItsLevels() throws {
        // 목 옆 늘리기 기본 영상은 1단계 자세(고개만). 2단계(손으로 당기기)는 단계 영상이 없으면 사진.
        let neck = try XCTUnwrap(ExerciseCatalog.bundled.first { $0.id == "neck-shoulder-stretch" })
        XCTAssertEqual(neck.videoLevels, [1])
        XCTAssertEqual(DFVideo.url(for: neck, level: 1)?.lastPathComponent, "move-neck-shoulder-stretch.mp4")
        XCTAssertNil(DFVideo.url(for: neck, level: 2))
        XCTAssertEqual(DFVideo.url(for: neck)?.lastPathComponent, "move-neck-shoulder-stretch.mp4")
        XCTAssertEqual(DFVideo.move(neck.id, level: 2), "move-neck-shoulder-stretch-l2.mp4")
        // videoLevels가 없는 동작은 기본 영상이 모든 단계에 맞는다.
        let shoulder = try XCTUnwrap(ExerciseCatalog.bundled.first { $0.id == "shoulder-roll" })
        XCTAssertNil(shoulder.videoLevels)
        XCTAssertEqual(DFVideo.url(for: shoulder, level: 3)?.lastPathComponent, "move-shoulder-roll.mp4")
    }

    func testBundledVideosAreTheExpectedMoves() {
        let withVideo = Set(ExerciseCatalog.bundled.filter { DFVideo.url(for: $0) != nil }.map(\.id))
        XCTAssertEqual(withVideo, expected)
    }
}
