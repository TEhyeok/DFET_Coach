import XCTest
@testable import DFET

/// 플레이어 소리·음성 안내(이슈 #236). Android `PlayerCuesTest`와 같은 경우를 검사한다.
final class PlayerCuesTests: XCTestCase {
    typealias Cue = PlayerCues.Cue
    typealias Snapshot = PlayerCues.Snapshot

    private func exercise(_ id: String, sides: Int? = nil) -> Exercise {
        Exercise(id: id, title: id, durationSeconds: 60, bodyPart: .neckShoulder, difficulty: .easy, equipment: nil, tags: [],
                 steps: [], caution: nil, videoURL: nil, thumbnailURL: nil, sides: sides)
    }

    /// 목(좌우 따로 40초) → 쉬기 10초 → 어깨(30초).
    private lazy var routine = Routine(id: "w01-morning", title: "몸 깨우기", restSeconds: 10, moves: [
        Routine.Move(exercise: exercise("neck", sides: 2), seconds: 40, level: 1),
        Routine.Move(exercise: exercise("roll"), seconds: 30, level: 1),
    ])

    private func running(_ segment: SnackRun.Segment, _ remaining: Double, _ length: Double) -> Snapshot {
        Snapshot(stage: .running, position: SnackRun.Position(segment: segment, remaining: remaining, length: length))
    }

    private func cue(_ old: Snapshot, _ new: Snapshot, routine: Routine? = nil, slot: SnackSlot? = .morning) -> Cue? {
        PlayerCues.cue(from: old, to: new, routine: routine ?? self.routine, slot: slot)
    }

    private let idle = Snapshot(stage: .idle)
    private let countdown = Snapshot(stage: .countdown)
    private let done = Snapshot(stage: .done)

    func testCountdownOpensTheSnackAndNamesTheFirstMove() {
        XCTAssertEqual(cue(idle, countdown), Cue(voice: ["common-snack-morning.mp3", "move-neck-name.mp3"]))
        // 운동 목록에서 연 동작은 "준비하세요."
        XCTAssertEqual(cue(idle, countdown, slot: nil), Cue(voice: ["common-ready.mp3", "move-neck-name.mp3"]))
    }

    func testMoveStartSaysStartAndTheKeyCue() {
        XCTAssertEqual(cue(countdown, running(.move(0), 40, 40)), Cue(beep: .start, voice: ["common-start.mp3", "move-neck-cue.mp3"]))
        XCTAssertEqual(cue(running(.rest(next: 1), 0.05, 10), running(.move(1), 29.95, 30)),
                       Cue(beep: .start, voice: ["common-start.mp3", "move-roll-cue.mp3"]))
    }

    func testOneSidedMoveSwitchesSidesAtHalf() {
        XCTAssertEqual(cue(running(.move(0), 20.05, 40), running(.move(0), 19.95, 40)),
                       Cue(beep: .side, voice: ["common-switch-side.mp3"], timed: true))
        // 한 번에 하는 동작은 반대쪽 안내가 없다.
        XCTAssertNil(cue(running(.move(1), 15.05, 30), running(.move(1), 14.95, 30)))
    }

    func testLastThreeSecondsTickAndSpeakOnce() {
        XCTAssertEqual(cue(running(.move(0), 3.05, 40), running(.move(0), 2.95, 40)),
                       Cue(beep: .tick, voice: ["common-last-3s.mp3"], timed: true))
        XCTAssertEqual(cue(running(.move(0), 2.05, 40), running(.move(0), 1.95, 40)), Cue(beep: .tick, voice: [], timed: true))
        // 쉬는 중 3초 전에는 "셋, 둘, 하나."
        XCTAssertEqual(cue(running(.rest(next: 1), 3.05, 10), running(.rest(next: 1), 2.95, 10)),
                       Cue(beep: .tick, voice: ["common-countdown.mp3"], timed: true))
        // 10초보다 짧은 동작 구간은 신호음만.
        let short = Routine(id: "r", title: "t", restSeconds: 0, moves: [Routine.Move(exercise: exercise("roll"), seconds: 8)])
        XCTAssertEqual(cue(running(.move(0), 3.05, 8), running(.move(0), 2.95, 8), routine: short),
                       Cue(beep: .tick, voice: [], timed: true))
        // 초가 바뀌지 않으면 아무것도 내지 않는다.
        XCTAssertNil(cue(running(.move(0), 2.9, 40), running(.move(0), 2.8, 40)))
    }

    func testRestNamesTheNextMoveOrTheNextSet() {
        XCTAssertEqual(cue(running(.move(0), 0.05, 40), running(.rest(next: 1), 9.95, 10)),
                       Cue(beep: .rest, voice: ["common-rest.mp3", "common-next-move.mp3", "move-roll-name.mp3"]))
        let sets = Routine(id: "r", title: "t", restSeconds: 15, moves: [Routine.Move(exercise: exercise("squat"), seconds: 30, sets: 2)])
        XCTAssertEqual(cue(running(.move(0), 0.05, 30), running(.rest(next: 0, set: 2), 14.95, 15), routine: sets),
                       Cue(beep: .rest, voice: ["common-rest.mp3", "common-next-set.mp3"]))
        // 둘째 세트는 핵심 한마디를 되풀이하지 않는다.
        XCTAssertEqual(cue(running(.rest(next: 0, set: 2), 0.05, 15), running(.move(0, set: 2), 29.95, 30), routine: sets),
                       Cue(beep: .start, voice: ["common-start.mp3"]))
    }

    func testWithoutRestTheNextMoveIsNamedAtItsStart() {
        let noRest = Routine(id: routine.id, title: routine.title, restSeconds: 0, moves: routine.moves)
        XCTAssertEqual(cue(running(.move(0), 0.05, 40), running(.move(1), 29.95, 30), routine: noRest),
                       Cue(beep: .start, voice: ["common-start.mp3", "move-roll-name.mp3", "move-roll-cue.mp3"]))
    }

    func testDoneSaysWellDone() {
        XCTAssertEqual(cue(running(.move(1), 0.05, 30), done), Cue(beep: .done, voice: ["common-done.mp3"]))
        XCTAssertNil(cue(done, done))
    }

    func testBeepFilesAreBundled() {
        for beep in PlayerCues.Beep.allCases {
            XCTAssertNotNil(Bundle.main.url(forResource: "beep-\(beep.rawValue)", withExtension: "wav"), beep.fileName)
        }
        let expected = PlayerCues.voiceFiles(catalog: ExerciseCatalog.bundled)
        XCTAssertEqual(Set(expected).count, 12 + ExerciseCatalog.bundled.count * 2)
    }

    func testSidesFlagMarksMovesDoneOneSideAtATime() {
        let sided = Set(ExerciseCatalog.bundled.filter { $0.sides == 2 }.compactMap(\.code))
        XCTAssertEqual(sided, ["M01", "M04", "M07", "S01", "S02", "S03", "S04", "S05", "S06", "S08", "S09", "S13", "S14", "S15",
                               "L05", "L07"])
    }

    func testSettingsSummary() {
        XCTAssertEqual(CueSettings.summary(sound: true, voice: true, vibration: true), "모두 켬")
        XCTAssertEqual(CueSettings.summary(sound: false, voice: false, vibration: false), "모두 끔")
        XCTAssertEqual(CueSettings.summary(sound: true, voice: false, vibration: true), "소리·진동")
    }

    func testEachBeepHasItsOwnVibration() {
        let haptics = PlayerCues.Beep.allCases.map(\.haptic)
        XCTAssertEqual(haptics, [.light, .firm, .double, .soft, .success])
    }
}
