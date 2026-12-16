import Foundation
import Observation

@MainActor
@Observable
final class TodayModel {
    private(set) var states: [SlotState] = []
    private(set) var dateKey: String = ""
    private(set) var now = ClockTime(hour: 0, minute: 0)
    private(set) var loadError: String?
    /// 처음 한 번 다 불러왔는지. 그 전에는 '오늘 정해진 스낵이 없어요'를 띄우지 않는다.
    private(set) var loaded = false
    /// 운동 알림을 켰는지. 꺼져 있으면 '알림 켜기' 줄을 보여 준다.
    private(set) var alarmsOn = false
    /// 위쪽 주간 달력이 옆으로 넘겨 보는 주들(월~일, 오래된 주부터 이번 주까지). 운동한 날은 표시한다.
    private(set) var weeks: [SnackStats.Week] = []
    /// 기록이 시작된 날부터 오늘까지 운동한 날. 펼친 달력도 쓴다.
    private(set) var doneDays: Set<String> = []
    /// 기록 전체(펼친 달력의 달마다 운동한 횟수).
    private var logs: [SnackLog] = []
    /// 큰 제목 "6주차 화요일".
    private(set) var programTitle: String?
    /// 스낵 카드 넘기기에서 먼저 보여 줄 시간대: 지금 할 스낵(없으면 마지막 카드).
    private(set) var focusedSlot: SnackSlot?
    /// 다음 예정 스낵이 열리는 순간(그 시간대 알림 시각). 예정 카드는 그때까지 동작을 가리고, 홈은 그때 다시 읽는다.
    private(set) var nextUnlock: Date?

    private let repository: any SnackRepository
    private let alarmSettings: any AlarmSettingsStore
    private let program: SnackProgram
    private let clock: @Sendable () -> Date

    init(repository: any SnackRepository, alarmSettings: any AlarmSettingsStore,
         program: SnackProgram = .bundled, clock: @escaping @Sendable () -> Date = { Date() }) {
        self.repository = repository
        self.alarmSettings = alarmSettings
        self.program = program
        self.clock = clock
    }

    var completedCount: Int { states.filter { $0.status == .done }.count }

    /// 오늘 동작 카드를 연 시간대: 알림 시각 30분 안에 시작해 끝낸 스낵(`SnackLog.opensCards`, 이슈 #216).
    var openedSlots: Set<SnackSlot> { Set(logs.filter { $0.date == dateKey && $0.opensCards }.compactMap(\.slot)) }

    /// 연속 기록: 완료 화면·운동 기록·분석과 같은 계산(주말은 건너뛰고 최근 4주까지).
    var streak: Int {
        SnackStats.streak(todayKey: dateKey, doneDays: doneDays,
                          since: DayKey.plusDays(dateKey, -(SnackStats.lookbackDays - 1)))
    }

    /// 펼친 달력이 거슬러 갈 수 있는 첫 달(기록이 시작된 달).
    var firstMonth: String { RecordsCalendar.month(of: min(SnackInsights.historyStart, dateKey)) }

    /// 펼친 달력의 칸(월요일부터).
    func monthCells(_ month: String) -> [RecordsCalendar.Cell] {
        RecordsCalendar.cells(month: month, todayKey: dateKey, doneDays: doneDays)
    }

    /// 그 달에 마친 스낵·운동 수.
    func monthCount(_ month: String) -> Int { RecordsCalendar.monthCount(logs, month: month) }
    /// 오늘 스낵 중 마친 몫(0~1). 주간 달력에서 오늘 둘레의 고리.
    var todayProgress: Double { states.isEmpty ? 0 : Double(completedCount) / Double(states.count) }

    func load() async {
        let date = clock()
        now = DayKey.clockTime(date)
        let key = DayKey.string(from: date)
        if key != dateKey { weeks = SnackStats.weeks(todayKey: key, firstKey: SnackInsights.historyStart, doneDays: []) }
        dateKey = key
        alarmsOn = alarmSettings.load().enabled
        programTitle = TodayPlanner.programTitle(dateKey: key, program: program)
        do {
            async let plans = repository.plans(dateKey: key)
            // 기록이 시작된 날부터 읽는다: 주간 달력을 앞 주로 넘기고 달력을 펼쳐도 운동한 날이 보이게.
            async let allLogs = repository.logs(from: min(SnackInsights.historyStart, key), to: key)
            let logs = try await allLogs
            states = TodayPlanner.states(plans: try await plans, logs: logs.filter { $0.date == key }, now: now)
            self.logs = logs
            doneDays = SnackStats.doneDays(logs)
            weeks = SnackStats.weeks(todayKey: key, firstKey: SnackInsights.historyStart, doneDays: doneDays)
            focusedSlot = TodayPlanner.focusSlot(in: states)
            nextUnlock = TodayPlanner.nextAlarm(in: states, now: now).map { DayKey.date(key, at: $0.time) }
            loadError = nil
            loaded = true
        } catch {
            loadError = "오늘 운동을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }
}
