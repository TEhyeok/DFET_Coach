import Foundation
import Observation

/// 회원 #4 스낵 플레이어: 짧은 카운트다운 → 동작마다 타이머(끝나면 저절로 다음 동작) → 완료.
/// 마지막 구간이 끝나면(넘기기로 끝나도) 완료로 저장한다. 중간에 그만두면 기록을 남기지 않는다.
/// 느낌 고르기는 완료 화면에서 빼고 기록 화면(PR 6)으로 옮긴다.
@MainActor
@Observable
final class PlayerModel {
    enum Phase: Equatable {
        case loading
        case notFound
        case countdown
        case running
        case done
    }

    /// 완료 화면의 오늘·이번 주 요약.
    struct Summary: Equatable {
        /// 오늘 마친 시간대 스낵 수와 오늘 시간대 수.
        let doneSlots: Int
        let plannedSlots: Int
        /// 오늘 마친 기록 수(라이브러리에서 한 동작 포함).
        let todayCount: Int
        let streak: Int
        let weekCount: Int
        let week: [SnackStats.Day]
        /// 알림이 켜져 있고 오늘 알림이 남았으면 다음 시간대.
        let next: SlotPlan?
        let alarmsOn: Bool
    }

    /// 시작 전 카운트다운(2 → 1).
    static let countdownSeconds = 1.5
    /// 한 번에 더하는 시간의 상한. 앱이 멈췄다 돌아와도 타이머가 훌쩍 넘어가지 않는다.
    static let maxStep = 0.5

    private(set) var phase: Phase = .loading
    private(set) var routine: Routine?
    /// 시간대 스낵이면 그 시간대. 라이브러리에서 연 동작이면 nil.
    private(set) var slot: SnackSlot?
    private(set) var run = SnackRun(moveSeconds: [], restSeconds: 0)
    private(set) var countdownLeft = PlayerModel.countdownSeconds
    private(set) var isPaused = false
    private(set) var summary: Summary?
    private(set) var saveError: String?
    /// 시간대 스낵 기록이 동작 카드를 여는지(알림 시각 30분 안에 시작했는지, `CardUnlock`). 운동 목록에서 연 동작이면 nil.
    private(set) var opensCards: Bool?
    /// 이번 스낵으로 처음 연 동작 카드(이슈 #207). 제시간에 한 시간대 스낵을 저장한 뒤에만 채운다. 완료 화면이 뒤집는다.
    private(set) var newCards: [Exercise] = []
    /// 시간대 스낵이면 그 시간대 알림 시각.
    private var slotTime: ClockTime?
    /// 카운트다운을 끝내고 처음 시작한 때.
    private var startedAt: Date?
    private var entryID: String?
    private var saved = false
    private var finishing = false

    let request: PlayerRequest
    private let repository: any SnackRepository
    private let alarmSettings: any AlarmSettingsStore
    private let clock: @Sendable () -> Date
    /// 사용 기록(이슈 #226): 스낵 시작·완료·중단.
    private let onActivity: @MainActor (ActivityEvent) -> Void
    private var activityClosed = false

    init(request: PlayerRequest, repository: any SnackRepository, alarmSettings: any AlarmSettingsStore,
         clock: @escaping @Sendable () -> Date = { Date() },
         onActivity: @escaping @MainActor (ActivityEvent) -> Void = { _ in }) {
        self.request = request
        self.repository = repository
        self.alarmSettings = alarmSettings
        self.clock = clock
        self.onActivity = onActivity
    }

    /// 사용 기록의 대상: 시간대 스낵이면 시간대, 운동 하나면 운동 ID.
    var activityTarget: String {
        switch request.target {
        case let .slot(slot): slot.rawValue
        case let .exercise(id, _): id
        }
    }

    private var secondsSinceStart: Int? {
        startedAt.map { Int(clock().timeIntervalSince($0).rounded()) }
    }

    /// 플레이어가 닫힐 때. 시작한 뒤 끝내지 않고 닫았으면 중단으로 남긴다.
    func closed() {
        guard startedAt != nil, !activityClosed else { return }
        activityClosed = true
        onActivity(ActivityEvent(kind: .snackQuit, targetID: activityTarget, seconds: secondsSinceStart))
    }

    /// 타이머가 흘러야 하는지(카운트다운·진행 중이고 멈추지 않았을 때).
    var isTicking: Bool { (phase == .countdown || phase == .running) && !isPaused }

    /// "점심 스낵" 또는 "의자 스쿼트"
    var name: String {
        if let slot { return "\(slot.label) 스낵" }
        return routine?.title ?? "운동"
    }

    /// "점심 스낵 · 3분"
    var title: String {
        guard let routine else { return name }
        return "\(name) · \(routine.minutes)분"
    }

    /// 카운트다운 숫자(2 → 1).
    var countdownNumber: Int {
        max(1, Int((countdownLeft / (Self.countdownSeconds / 2)).rounded(.up)))
    }

    var moveCount: Int { routine?.moves.count ?? 0 }

    /// 지금 보여 줄 동작: 동작 중이면 그 동작, 쉬는 중이면 다음에 할 동작.
    var focusIndex: Int {
        switch run.position?.segment {
        case let .move(index, _): index
        case let .rest(next, _): next
        case nil: max(0, moveCount - 1)
        }
    }

    /// 지금 하는 세트(1부터). 쉬는 중이면 다음에 할 세트.
    var focusSet: Int {
        switch run.position?.segment {
        case let .move(_, set), let .rest(_, set): set
        case nil: focusMove?.sets ?? 1
        }
    }

    var isResting: Bool {
        if case .rest = run.position?.segment { return true }
        return false
    }

    /// 동작이나 쉬는 시간의 마지막 3초(3 → 2 → 1). 그 밖에는 0. 플레이어가 초마다 가볍게 톡 쳐서 다음을 알린다.
    var finalSeconds: Int {
        guard phase == .running, let position = run.position, position.secondsLeft <= 3 else { return 0 }
        return position.secondsLeft
    }

    var focusMove: Routine.Move? { move(at: focusIndex) }

    /// 지금 세트 다음에 할 것: 같은 동작의 다음 세트, 다음 동작, 또는 끝.
    enum UpNext: Equatable {
        case set(Routine.Move, number: Int)
        case move(Routine.Move)
        case finish
    }

    var upNext: UpNext {
        guard let current = focusMove else { return .finish }
        if focusSet < current.sets { return .set(current, number: focusSet + 1) }
        if let next = move(at: focusIndex + 1) { return .move(next) }
        return .finish
    }

    /// 신호음·음성 안내가 견주는 상태(`PlayerCues`). 바뀔 때마다 화면이 낼 소리를 정한다.
    var cueSnapshot: PlayerCues.Snapshot {
        let stage: PlayerCues.Stage = switch phase {
        case .countdown: .countdown
        case .running: .running
        case .done: .done
        case .loading, .notFound: .idle
        }
        return PlayerCues.Snapshot(stage: stage, position: phase == .running ? run.position : nil)
    }

    /// 지금 몇 번째 구간인지. 구간이 바뀔 때 진동을 준다.
    var segmentIndex: Int { run.segments.filter { $0.end <= run.elapsed }.count }

    /// 동작 안내 한 줄: 동작 설명을 진행에 맞춰 차례로 보여 준다. 쉬는 중에는 첫 줄(준비 자세).
    var tip: String? {
        guard let steps = focusMove?.exercise.steps, !steps.isEmpty else { return nil }
        guard !isResting, let position = run.position else { return steps[0] }
        let index = min(steps.count - 1, Int(position.progress * Double(steps.count)))
        return steps[index]
    }

    /// 남은 전체 시간 "2:04".
    var remainingText: String { Self.clockText(Int(run.remainingTotal.rounded(.up))) }

    /// 운동한 시간 "3:00".
    var activeText: String { Self.clockText(Int(run.activeSeconds.rounded())) }

    func load() async {
        do {
            switch request.target {
            case let .slot(slot):
                let plan = try await repository.plans(dateKey: request.date).first { $0.slot == slot }
                self.slot = plan?.slot
                slotTime = plan?.time
                routine = plan?.routine
            case let .exercise(id, level):
                routine = try await repository.exercises().first { $0.id == id }.map { Routine.single($0, level: level) }
            }
        } catch {
            routine = nil
        }
        guard let routine else {
            phase = .notFound
            return
        }
        run = SnackRun(routine: routine)
        countdownLeft = Self.countdownSeconds
        phase = .countdown
    }

    /// 실제로 흐른 시간만큼 앞으로. 화면이 0.1초마다 부른다.
    func tick(_ seconds: Double) async {
        guard isTicking else { return }
        var step = min(max(0, seconds), Self.maxStep)
        if phase == .countdown {
            let used = min(step, countdownLeft)
            countdownLeft -= used
            step -= used
            guard countdownLeft <= 0 else { return }
            phase = .running
            markStarted()
        }
        run.advance(by: step)
        if run.isFinished { await finish() }
    }

    /// 카운트다운의 '바로 시작'.
    func startNow() {
        guard phase == .countdown else { return }
        countdownLeft = 0
        phase = .running
        markStarted()
    }

    private func markStarted() {
        guard startedAt == nil else { return }
        startedAt = clock()
        onActivity(ActivityEvent(kind: .snackStart, targetID: activityTarget))
    }

    func togglePause() {
        if isPaused { resume() } else { pause() }
    }

    func pause() {
        guard phase == .countdown || phase == .running else { return }
        isPaused = true
    }

    func resume() {
        isPaused = false
    }

    /// '다음': 지금 구간(동작이나 쉬는 시간)을 끝내고 다음 구간으로. 마지막 동작이면 완료.
    func skip() async {
        guard phase == .running else { return }
        run.skip()
        if run.isFinished { await finish() }
    }

    /// 완료 화면의 '다시 저장'.
    func retrySave() async {
        await save()
        if saved { await loadSummary() }
    }

    private func move(at index: Int) -> Routine.Move? {
        guard let moves = routine?.moves, moves.indices.contains(index) else { return nil }
        return moves[index]
    }

    private func finish() async {
        guard phase == .running, !finishing else { return }
        finishing = true
        isPaused = false
        if !activityClosed {
            activityClosed = true
            onActivity(ActivityEvent(kind: .snackComplete, targetID: activityTarget, seconds: secondsSinceStart))
        }
        await save()
        await loadSummary()
        phase = .done
    }

    private func save() async {
        guard let routine, !saved else { return }
        let log: SnackLog
        var opening: [Exercise] = []
        if let slot {
            let onTime = await startedOnTime(slot)
            opensCards = onTime
            if onTime { opening = await cardsToOpen(in: routine) }
            log = SnackLog(date: request.date, slot: slot, sessionID: routine.id, completed: true, source: request.source,
                           onTime: onTime)
        } else {
            // 시간대 없는 기록(라이브러리)은 ID를 한 번 정해 두고, 다시 저장해도 같은 문서에 쓴다.
            if entryID == nil { entryID = SnackLog.newEntryID() }
            log = SnackLog(date: request.date, slot: nil, exerciseID: routine.id, completed: true,
                           source: request.source, entryID: entryID)
        }
        do {
            try await repository.save(log)
            saved = true
            saveError = nil
            newCards = opening
        } catch {
            saveError = "기록을 저장하지 못했어요. 인터넷 연결을 확인하고 다시 저장해 주세요."
        }
    }

    /// 이번 스낵으로 처음 여는 카드(`SnackInsights.newCards`). 저장하기 전에 읽은 기록과 비교하고, 기록을 못 읽으면 보여 주지 않는다.
    private func cardsToOpen(in routine: Routine) async -> [Exercise] {
        guard let logs = try? await repository.logs(from: SnackInsights.historyStart, to: request.date),
              let sessions = try? await repository.sessions() else { return [] }
        let moves = routine.moves.map(\.exercise)
        let ids = SnackInsights.newCards(moveIDs: moves.map(\.id), before: logs, sessions: sessions)
        return ids.compactMap { id in moves.first { $0.id == id } }
    }

    /// 알림 시각 30분 안에 시작했는지. 그날 이 시간대를 이미 제시간에 끝냈으면 늦게 다시 해도 연 카드를 닫지 않는다.
    private func startedOnTime(_ slot: SnackSlot) async -> Bool {
        if let slotTime, let startedAt,
           CardUnlock.isOnTime(dateKey: request.date, time: slotTime,
                               startDateKey: DayKey.string(from: startedAt), start: DayKey.clockTime(startedAt)) {
            return true
        }
        let today = (try? await repository.logs(dateKey: request.date)) ?? []
        return today.contains { $0.slot == slot && $0.opensCards }
    }

    private func loadSummary() async {
        let today = request.date
        let since = DayKey.plusDays(today, -(SnackStats.lookbackDays - 1))
        let settings = alarmSettings.load()
        guard let plans = try? await repository.plans(dateKey: today),
              let logs = try? await repository.logs(from: since, to: today) else { return }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = DayKey.timeZone
        let c = calendar.dateComponents([.hour, .minute], from: clock())
        let now = ClockTime(hour: c.hour ?? 0, minute: c.minute ?? 0)
        let todayLogs = logs.filter { $0.date == today }
        let states = TodayPlanner.states(plans: plans, logs: todayLogs, now: now)
        let days = SnackStats.doneDays(logs)
        // 알림 요일이 아니거나 쉬는 날이면 오늘 남은 알림이 없다(AlarmPlanner와 같은 조건).
        let alarmsToday = settings.enabled && settings.weekdays.contains(DayKey.isoWeekday(today)) && !settings.isResting(today)
        summary = Summary(
            doneSlots: states.filter { $0.status == .done }.count,
            plannedSlots: plans.count,
            todayCount: todayLogs.filter(\.completed).count,
            streak: SnackStats.streak(todayKey: today, doneDays: days, since: since),
            weekCount: SnackStats.weekCount(todayKey: today, logs: logs),
            week: SnackStats.week(todayKey: today, doneDays: days),
            next: alarmsToday ? TodayPlanner.nextAlarm(in: states, now: now) : nil,
            alarmsOn: settings.enabled
        )
    }

    /// 초 → "m:ss"
    static func clockText(_ seconds: Int) -> String {
        let s = max(0, seconds)
        return String(format: "%d:%02d", s / 60, s % 60)
    }
}
