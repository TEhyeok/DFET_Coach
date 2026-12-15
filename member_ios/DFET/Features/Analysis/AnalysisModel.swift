import Foundation
import Observation

/// 회원 분석 탭: 기록 전체에서 학기 진행, 움직인 시간, 이번 주 스낵(평일 목표 15)과 모은 카드,
/// 최근 14일, 시간대별 완료율, 하루 평균, 연속 기록, 부위 균형을 센다. Android `AnalysisViewModel`과 같다.
@MainActor
@Observable
final class AnalysisModel {
    private(set) var todayKey: String
    private(set) var catalog: [Exercise] = []
    private(set) var sessions: [SnackSession] = []
    /// 기록 전체(`SnackInsights.historyStart`부터 오늘까지).
    private(set) var logs: [SnackLog] = []
    private(set) var loadError: String?

    private let repository: any SnackRepository
    private let program: SnackProgram
    private let now: () -> Date

    init(repository: any SnackRepository, program: SnackProgram = .bundled, now: @escaping () -> Date = Date.init) {
        self.repository = repository
        self.program = program
        self.now = now
        todayKey = DayKey.string(from: now())
    }

    /// 이번 학기 몇 주차(홈 큰 제목과 같다). 편성이 비었으면 nil.
    var semesterWeek: Int? { program.week(dateKey: todayKey) }

    /// 편성 전체 주 수(16).
    var semesterWeeks: Int { program.weekCount }

    /// 지금까지 움직인 시간(초): 마친 스낵과 운동 목록 기록의 계획된 길이 합.
    var movedSeconds: Int { SnackInsights.totalMovedSeconds(logs: logs, sessions: sessions, catalog: catalog) }

    /// 이번 주 월~금에 마친 시간대 스낵 수. 목표는 `SnackInsights.weeklyTarget`.
    var weekSnacks: Int { SnackInsights.weekSnackCount(todayKey: todayKey, logs: logs) }

    /// 모은 카드: 한 번이라도 마친 동작 수(스낵 안에서 한 동작도 센다).
    var collectedCount: Int {
        SnackInsights.collected(SnackInsights.moveRecords(logs: logs, sessions: sessions), in: catalog).count
    }

    /// 오늘을 포함한 최근 14일, 날짜별 마친 시간대 스낵 수(오래된 날부터).
    var recentDays: [SnackInsights.DayCount] {
        SnackInsights.dailySnackCounts(todayKey: todayKey, days: SnackInsights.chartDays, logs: logs)
    }

    /// 시간대별 완료율(어제까지 최근 14일의 평일).
    var slotRates: [SnackSlot: SnackInsights.SlotRate] { SnackInsights.slotRates(todayKey: todayKey, logs: logs) }

    /// 최근 14일 하루 평균 움직인 시간(초).
    var averageSeconds: Int {
        SnackInsights.averageMovedSeconds(todayKey: todayKey, days: SnackInsights.chartDays, logs: logs,
                                          sessions: sessions, catalog: catalog)
    }

    /// 연속 기록: 완료 화면·운동 기록과 같은 계산(주말은 건너뛰고 최근 4주까지).
    var streak: Int {
        SnackStats.streak(todayKey: todayKey, doneDays: SnackStats.doneDays(logs),
                          since: DayKey.plusDays(todayKey, -(SnackStats.lookbackDays - 1)))
    }

    /// 부위별 한 횟수(다섯 부위 모두, 0 포함).
    var bodyParts: [BodyPart: Int] {
        SnackInsights.bodyPartCounts(SnackInsights.moveRecords(logs: logs, sessions: sessions), catalog: catalog)
    }

    /// 앉아 있는 시간을 끊은 횟수: 마친 기록 수(시간대 스낵과 운동 목록 모두).
    var sittingBreaks: Int { logs.filter(\.completed).count }

    /// 탭에 들어올 때·플레이어가 닫힐 때.
    func load() async {
        todayKey = DayKey.string(from: now())
        do {
            if catalog.isEmpty { catalog = try await repository.exercises() }
            if sessions.isEmpty { sessions = try await repository.sessions() }
            logs = try await repository.logs(from: SnackInsights.historyStart, to: todayKey)
            loadError = nil
        } catch {
            loadError = "기록을 불러오지 못했어요. 인터넷 연결을 확인하고 아래로 당겨 주세요."
        }
    }
}
