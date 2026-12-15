import Foundation
import Observation

/// 회원 #7 기록: 이번 주(최근 4주 기록으로 연속 일수), 달력(고른 달의 기록), 고른 날의 기록과 느낌.
/// Android `RecordsViewModel`과 같다.
@MainActor
@Observable
final class RecordsModel {
    private(set) var todayKey: String
    /// 달력에 보이는 달 "yyyy-MM".
    private(set) var month: String
    private(set) var selectedKey: String
    private(set) var monthLogs: [SnackLog] = []
    /// 오늘을 포함한 최근 4주. 이번 주 칸·횟수와 연속 일수에 쓴다.
    private(set) var recentLogs: [SnackLog] = []
    private(set) var catalog: [Exercise] = []
    private(set) var sessions: [SnackSession] = []
    private(set) var loadError: String?
    private(set) var feelingError: String?

    private let repository: any SnackRepository
    private let now: () -> Date

    init(repository: any SnackRepository, now: @escaping () -> Date = Date.init) {
        self.repository = repository
        self.now = now
        let today = DayKey.string(from: now())
        todayKey = today
        month = RecordsCalendar.month(of: today)
        selectedKey = today
    }

    var cells: [RecordsCalendar.Cell] {
        RecordsCalendar.cells(month: month, todayKey: todayKey, doneDays: SnackStats.doneDays(monthLogs))
    }

    var monthTitle: String { RecordsCalendar.title(month) }
    var monthCount: Int { RecordsCalendar.monthCount(monthLogs, month: month) }
    /// 앞으로 올 달은 열지 않는다.
    var canShowNextMonth: Bool { month < RecordsCalendar.month(of: todayKey) }

    var week: [SnackStats.Day] { SnackStats.week(todayKey: todayKey, doneDays: SnackStats.doneDays(recentLogs)) }
    var weekCount: Int { SnackStats.weekCount(todayKey: todayKey, logs: recentLogs) }
    var streak: Int {
        SnackStats.streak(todayKey: todayKey, doneDays: SnackStats.doneDays(recentLogs),
                          since: DayKey.plusDays(todayKey, -(SnackStats.lookbackDays - 1)))
    }

    var selectedTitle: String { RecordsCalendar.dayTitle(selectedKey) }
    var entries: [RecordsCalendar.Entry] {
        RecordsCalendar.entries(monthLogs.filter { $0.date == selectedKey }, catalog: catalog, sessions: sessions)
    }

    /// 탭에 들어올 때·플레이어가 닫힐 때. 날짜가 바뀌었으면 오늘로 옮긴다.
    func load() async {
        let today = DayKey.string(from: now())
        if today != todayKey {
            todayKey = today
            month = RecordsCalendar.month(of: today)
            selectedKey = today
        }
        do {
            if catalog.isEmpty { catalog = try await repository.exercises() }
            if sessions.isEmpty { sessions = try await repository.sessions() }
            recentLogs = try await repository.logs(from: DayKey.plusDays(todayKey, -(SnackStats.lookbackDays - 1)), to: todayKey)
            let shown = month
            let logs = try await repository.logs(from: RecordsCalendar.firstDay(shown), to: RecordsCalendar.lastDay(shown))
            // 읽는 사이 다른 달로 옮겼으면(홈에서 지난달 날짜를 누름) 그 달 기록을 덮지 않는다.
            if month == shown { monthLogs = logs }
            loadError = nil
        } catch {
            loadError = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 아래로 당겨 주세요."
        }
    }

    /// 이전(-1)·다음(+1) 달. 그 달을 읽은 뒤 오늘이나 마지막으로 운동한 날을 고른다.
    func showMonth(_ delta: Int) async {
        let next = RecordsCalendar.plusMonths(month, delta)
        guard delta < 0 || next <= RecordsCalendar.month(of: todayKey) else { return }
        month = next
        monthLogs = []
        selectedKey = RecordsCalendar.defaultDay(month: next, todayKey: todayKey, doneDays: [])
        do {
            monthLogs = try await repository.logs(from: RecordsCalendar.firstDay(next), to: RecordsCalendar.lastDay(next))
            loadError = nil
        } catch {
            loadError = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 아래로 당겨 주세요."
        }
        guard month == next else { return }
        selectedKey = RecordsCalendar.defaultDay(month: next, todayKey: todayKey, doneDays: SnackStats.doneDays(monthLogs))
    }

    /// 홈 주간 달력에서 누른 날을 연다. 다른 달이면 그 달을 읽고 고른다. 앞으로 올 날은 열지 않는다.
    func show(_ key: String) async {
        guard key <= todayKey else { return }
        let target = RecordsCalendar.month(of: key)
        if target != month {
            month = target
            monthLogs = []
            do {
                let logs = try await repository.logs(from: RecordsCalendar.firstDay(target), to: RecordsCalendar.lastDay(target))
                guard month == target else { return }
                monthLogs = logs
                loadError = nil
            } catch {
                loadError = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 아래로 당겨 주세요."
            }
        }
        selectedKey = key
    }

    /// 앞으로 올 날은 고르지 않는다.
    func select(_ key: String) {
        guard key <= todayKey else { return }
        selectedKey = key
    }

    /// 느낌을 바로 바꿔 보여 주고 저장한다. 저장하지 못하면 되돌린다.
    func setFeeling(_ entry: RecordsCalendar.Entry, _ feeling: Feeling) async {
        guard entry.canSetFeeling, entry.log.feeling != feeling else { return }
        let previous = entry.log
        var updated = previous
        updated.feeling = feeling
        replace(updated)
        do {
            try await repository.setFeeling(feeling, for: updated)
            feelingError = nil
        } catch {
            replace(previous)
            feelingError = "느낌을 저장하지 못했어요. 다시 골라 주세요."
        }
    }

    private func replace(_ log: SnackLog) {
        guard let id = log.documentID else { return }
        monthLogs = monthLogs.map { $0.documentID == id ? log : $0 }
        recentLogs = recentLogs.map { $0.documentID == id ? log : $0 }
    }
}
