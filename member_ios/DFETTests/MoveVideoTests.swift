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

    func testBundledVideosAreTheExpectedMoves() {
        let withVideo = Set(ExerciseCatalog.bundled.filter { DFVideo.url(for: $0) != nil }.map(\.id))
        XCTAssertEqual(withVideo, expected)
    }
}
