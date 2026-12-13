import Foundation

/// 데이터 출처를 감춘다. PR 1은 미리보기 데이터, PR 4에서 Firestore 구현을 붙인다.
protocol SnackRepository: Sendable {
    func todayPlans(date: Date) async throws -> [SlotPlan]
    func logs(date: Date) async throws -> [SnackLog]
    func exercises() async throws -> [Exercise]
}

/// 화면 확인용 가짜 데이터. 숫자와 이름은 와이어프레임의 자리 표시 값이다.
struct PreviewSnackRepository: SnackRepository {
    static let sampleExercises: [Exercise] = [
        Exercise(id: "neck-shoulder-stretch", title: "목·어깨 스트레칭", durationSeconds: 180,
                 bodyPart: "상체", difficulty: .easy, equipment: nil, videoURL: nil),
        Exercise(id: "chair-squat", title: "의자 스쿼트", durationSeconds: 180,
                 bodyPart: "하체", difficulty: .normal, equipment: "의자 필요", videoURL: nil),
        Exercise(id: "march-in-place", title: "제자리 걷기", durationSeconds: 240,
                 bodyPart: "전신", difficulty: .easy, equipment: nil, videoURL: nil),
    ]

    var completedSlots: Set<SnackSlot> = [.morning]

    func todayPlans(date: Date) async throws -> [SlotPlan] {
        let e = Self.sampleExercises
        return [
            SlotPlan(slot: .morning, time: ClockTime(hour: 9, minute: 0), exercise: e[0]),
            SlotPlan(slot: .lunch, time: ClockTime(hour: 12, minute: 30), exercise: e[1]),
            SlotPlan(slot: .afternoon, time: ClockTime(hour: 16, minute: 0), exercise: e[2]),
        ]
    }

    func logs(date: Date) async throws -> [SnackLog] {
        let day = DayKey.string(from: date)
        let plans = try await todayPlans(date: date)
        return plans.filter { completedSlots.contains($0.slot) }.map {
            SnackLog(date: day, slot: $0.slot, exerciseID: $0.exercise.id, completed: true)
        }
    }

    func exercises() async throws -> [Exercise] { Self.sampleExercises }
}

/// 날짜 키 "yyyy-MM-dd"(서울 시간). 기록 문서 ID와 딥링크에 쓴다.
enum DayKey {
    static let timeZone = TimeZone(identifier: "Asia/Seoul")!

    static func string(from date: Date) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year!, c.month!, c.day!)
    }

    static func isValid(_ text: String) -> Bool {
        text.range(of: #"^\d{4}-\d{2}-\d{2}$"#, options: .regularExpression) != nil
    }
}
