import Foundation
import Observation

/// 회원 분석 탭: 기록 전체에서 이번 주 스낵(평일 목표 15)과 모은 카드를 센다.
/// 학기 진행, 움직인 시간, 최근 14일, 시간대별 완료율, 부위 균형은 다음 단계에서 더한다. Android `AnalysisViewModel`과 같다.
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
    private let now: () -> Date

    init(repository: any SnackRepository, now: @escaping () -> Date = Date.init) {
        self.repository = repository
        self.now = now
        todayKey = DayKey.string(from: now())
    }

    /// 이번 주 월~금에 마친 시간대 스낵 수. 목표는 `SnackInsights.weeklyTarget`.
    var weekSnacks: Int { SnackInsights.weekSnackCount(todayKey: todayKey, logs: logs) }

    /// 모은 카드: 한 번이라도 마친 동작 수(스낵 안에서 한 동작도 센다).
    var collectedCount: Int {
        SnackInsights.collected(SnackInsights.moveRecords(logs: logs, sessions: sessions), in: catalog).count
    }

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
