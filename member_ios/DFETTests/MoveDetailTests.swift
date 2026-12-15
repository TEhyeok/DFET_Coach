import XCTest
@testable import DFET

/// 동작 상세의 코드·팩 줄, 처방 한 줄, 처음 고를 단계, 내 기록판 날짜 글. Android `MoveDetailTest`와 같은 경우를 검사한다.
final class MoveDetailTests: XCTestCase {
    private let catalog = ExerciseCatalog.bundled
    private let plain = Exercise(id: "plain", title: "이름", durationSeconds: 90, bodyPart: .back, difficulty: .easy,
                                 equipment: nil, tags: [], steps: [], caution: nil, videoURL: nil, thumbnailURL: nil)

    private func move(_ id: String) throws -> Exercise {
        try XCTUnwrap(catalog.first { $0.id == id })
    }

    func testPackLineAndPrescription() throws {
        XCTAssertEqual(MoveDetail.packLine(try move("shoulder-roll")), "M02 · 몸 깨우기")
        XCTAssertEqual(MoveDetail.prescription(try move("shoulder-roll")), "1분 · 목·어깨 · 쉬움 · 준비물 없음")
        XCTAssertEqual(MoveDetail.packLine(try move("chair-squat")), "L01 · 하체 근력")
        XCTAssertEqual(MoveDetail.prescription(try move("chair-squat")), "2분 · 하체 · 보통 · 의자 필요")
        // 코드도 준비물 표시도 없으면 그 칸을 뺀다.
        XCTAssertNil(MoveDetail.packLine(plain))
        XCTAssertEqual(MoveDetail.prescription(plain), "2분 · 허리·몸통 · 쉬움")
        // 상황 표시는 '준비물 없음'을 뺀 나머지.
        XCTAssertEqual(MoveDetail.situation(try move("shoulder-roll")), "자리에서 · 조용히")
        XCTAssertEqual(MoveDetail.situation(try move("chair-squat")), "조용히")
        XCTAssertNil(MoveDetail.situation(plain))
    }

    func testPlannedLevelTakesTheEarlierSlotAndStartLevelFallsBackToOne() throws {
        let roll = try move("shoulder-roll"), squat = try move("chair-squat")
        let morning = SlotPlan(slot: .morning, time: ClockTime(hour: 9, minute: 0),
                               routine: Routine(id: "a", title: "아침", restSeconds: 10,
                                                moves: [Routine.Move(exercise: roll, seconds: 30, level: 3)]))
        let lunch = SlotPlan(slot: .lunch, time: ClockTime(hour: 12, minute: 30),
                             routine: Routine(id: "b", title: "점심", restSeconds: 10,
                                              moves: [Routine.Move(exercise: roll, seconds: 30, level: 2),
                                                      Routine.Move(exercise: squat, seconds: 40)]))
        let levels = MoveDetail.plannedLevels([morning, lunch])
        // 단계가 없는 동작은 빠진다.
        XCTAssertEqual(levels, ["shoulder-roll": 3])
        XCTAssertEqual(MoveDetail.startLevel(roll, planned: levels[roll.id]), 3)
        XCTAssertEqual(MoveDetail.startLevel(squat, planned: levels[squat.id]), 1)
        XCTAssertEqual(MoveDetail.startLevel(squat, planned: 7), 3)
        XCTAssertNil(MoveDetail.startLevel(plain, planned: 2))
    }

    func testRecordDayTexts() {
        XCTAssertEqual(MoveDetail.dayText("2027-03-05", today: "2027-03-18"), "3월 5일")
        XCTAssertEqual(MoveDetail.dayText("2026-12-03", today: "2027-03-18"), "2026년 12월 3일")
        XCTAssertEqual(MoveDetail.agoText("2027-03-18", today: "2027-03-18"), "오늘")
        XCTAssertEqual(MoveDetail.agoText("2027-03-17", today: "2027-03-18"), "어제")
        XCTAssertEqual(MoveDetail.agoText("2027-02-26", today: "2027-03-18"), "20일 전")
    }
}
