import Foundation
import Observation

/// 회원 #4 운동 플레이어의 상태. 완료는 이용자가 직접 누른다(영상 끝까지 안 봐도 됨).
@MainActor
@Observable
final class PlayerModel {
    enum Phase: Equatable {
        case loading
        case ready
        case notFound
        case done
    }

    private(set) var phase: Phase = .loading
    private(set) var exercise: Exercise?
    private(set) var slotPlan: SlotPlan?
    private(set) var feeling: Feeling?
    /// 완료 뒤: 오늘 몇 번째 운동인지, 다음 알림.
    private(set) var completedToday = 0
    private(set) var nextAlarm: SlotPlan?
    private(set) var saveError: String?
    /// 운동 목록에서 연 운동의 기록 ID(완료할 때 정한다).
    private(set) var entryID: String?

    let request: PlayerRequest
    private let repository: any SnackRepository
    private let clock: @Sendable () -> Date

    init(request: PlayerRequest, repository: any SnackRepository, clock: @escaping @Sendable () -> Date = { Date() }) {
        self.request = request
        self.repository = repository
        self.clock = clock
    }

    /// "점심 스낵 운동 · 3분" 또는 "운동 · 3분"
    var headerTitle: String {
        guard let exercise else { return "운동" }
        let prefix = slotPlan.map { "\($0.slot.label) 스낵 운동" } ?? "운동"
        return "\(prefix) · \(exercise.durationMinutes)분"
    }

    var doneTitle: String {
        slotPlan.map { "\($0.slot.label) 운동을 마쳤어요" } ?? "운동을 마쳤어요"
    }

    func load() async {
        let date = request.date
        do {
            switch request.target {
            case let .slot(slot):
                let plans = try await repository.plans(dateKey: date)
                slotPlan = plans.first { $0.slot == slot }
                exercise = slotPlan?.exercise
            case let .exercise(id):
                exercise = try await repository.exercises().first { $0.id == id }
            }
            phase = exercise == nil ? .notFound : .ready
        } catch {
            phase = .notFound
        }
    }

    func complete() async {
        guard let exercise else { return }
        // 시간대 없는 기록(운동 목록)은 ID를 여기서 정해 두고, 느낌을 고르면 같은 ID로 덮어쓴다.
        if slotPlan == nil, entryID == nil { entryID = SnackLog.newEntryID() }
        let log = SnackLog(date: request.date, slot: slotPlan?.slot, exerciseID: exercise.id,
                           completed: true, feeling: nil, source: request.source, entryID: entryID)
        if await save(log) {
            await loadDoneSummary()
            phase = .done
        }
    }

    /// 완료 화면에서 느낌을 고르거나, 같은 것을 다시 눌러 지운다. 완료 때 저장한 기록을 덮어쓴다.
    func choose(_ option: Feeling) async {
        let picked: Feeling? = feeling == option ? nil : option
        guard let exercise else { return }
        let log = SnackLog(date: request.date, slot: slotPlan?.slot, exerciseID: exercise.id,
                           completed: true, feeling: picked, source: request.source, entryID: entryID)
        if await save(log) { feeling = picked }
    }

    /// 건너뛰기: 시간대 운동이면 '완료 안 함' 기록을 남긴다. 성공하면 true.
    func skip() async -> Bool {
        guard let exercise, let slot = slotPlan?.slot else { return true }
        return await save(SnackLog(date: request.date, slot: slot, exerciseID: exercise.id,
                                   completed: false, source: request.source))
    }

    private func save(_ log: SnackLog) async -> Bool {
        do {
            try await repository.save(log)
            saveError = nil
            return true
        } catch {
            saveError = "기록을 저장하지 못했어요. 다시 눌러 주세요."
            return false
        }
    }

    private func loadDoneSummary() async {
        let date = request.date
        guard let logs = try? await repository.logs(dateKey: date),
              let plans = try? await repository.plans(dateKey: date) else { return }
        completedToday = logs.filter(\.completed).count
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = DayKey.timeZone
        let c = calendar.dateComponents([.hour, .minute], from: clock())
        let now = ClockTime(hour: c.hour ?? 0, minute: c.minute ?? 0)
        let states = TodayPlanner.states(plans: plans, logs: logs, now: now)
        nextAlarm = TodayPlanner.nextAlarm(in: states, now: now)
    }
}
