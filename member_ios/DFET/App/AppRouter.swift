import Observation
import SwiftUI

/// 아래 탭 3개. 내 정보는 탭 막대 오른쪽 원형 버튼으로 연다(시트). 운동 기록은 라이브러리 보관함과 홈 주간 달력에서 들어간다.
enum AppTab: Hashable {
    case today, library, analysis
}

/// 탭 선택과 플레이어 열기를 한곳에서 다룬다. 알림·딥링크·버튼이 모두 여기로 들어온다.
@MainActor
@Observable
final class AppRouter {
    var selectedTab: AppTab = .today
    var player: PlayerRequest?
    /// 플레이어가 닫힐 때마다 1씩 오른다. 홈·라이브러리·분석·운동 기록 화면이 보고 다시 불러온다.
    var playerClosed = 0
    var alarmSettingsOpen = false
    /// 알림 설정이 닫힐 때마다 1씩 오른다. 오늘 화면이 보고 다시 불러온다.
    var alarmSettingsClosed = 0
    /// 완료 화면의 '알림 받기': 플레이어가 다 닫힌 뒤 알림 설정을 연다.
    var alarmSettingsAfterPlayer = false
    /// 내 정보 시트.
    var meOpen = false
    /// 처음 들어온 회원 기능 안내(이슈 #248).
    let tutorial: Tutorial
    /// 완료 화면의 '홈으로'를 누를 때마다 1씩 오른다. 홈·라이브러리가 보고 들어가 있던 화면(운동 기록, 동작 상세)을 닫는다.
    private(set) var homeRequests = 0

    init(tutorial: Tutorial = Tutorial()) {
        self.tutorial = tutorial
    }

    func open(_ url: URL) {
        guard let link = DeepLink(url: url) else { return }
        switch link {
        case let .player(date, slot):
            selectedTab = .today
            alarmSettingsOpen = false
            meOpen = false
            player = PlayerRequest(date: date, target: .slot(slot), source: .notification)
        }
    }

    func startPlayer(date: String, slot: SnackSlot) {
        player = PlayerRequest(date: date, target: .slot(slot), source: .today)
    }

    /// 운동 목록(동작 상세)에서 동작 하나를 연다. `level`은 상세에서 고른 단계.
    func startPlayer(date: String, exerciseID: String, level: Int? = nil) {
        player = PlayerRequest(date: date, target: .exercise(exerciseID, level: level), source: .library)
    }

    /// 완료 화면의 '홈으로': 라이브러리에서 연 운동이어도 홈 첫 화면으로 간다.
    func goHome() {
        selectedTab = .today
        homeRequests += 1
    }

    /// 안내에서 비춘 곳을 눌렀다: 탭 단계는 그 탭으로 옮기고 다음 단계로. 스낵 시작·내 정보 시트는 열지 않는다.
    func tutorialTapped() {
        switch tutorial.step {
        case .library: selectedTab = .library
        case .analysis: selectedTab = .analysis
        case .me: selectedTab = .today
        case .snack, .collection, nil: break
        }
        tutorial.advance()
    }

    /// 안내를 건너뛴다. 홈으로 돌아간다.
    func skipTutorial() {
        selectedTab = .today
        tutorial.finish()
    }

    /// 내 정보의 '사용법 다시 보기': 시트를 닫고 홈에서 처음부터.
    func restartTutorial() {
        meOpen = false
        selectedTab = .today
        tutorial.restart()
    }

    /// 플레이어가 닫힌 뒤(`fullScreenCover`의 onDismiss).
    func playerDidClose() {
        playerClosed += 1
        if alarmSettingsAfterPlayer {
            alarmSettingsAfterPlayer = false
            alarmSettingsOpen = true
        }
    }
}

/// 플레이어를 여는 요청. 알림·오늘은 '그날 그 시간대', 운동 목록은 '운동 하나'를 연다.
struct PlayerRequest: Identifiable, Hashable {
    enum Target: Hashable {
        case slot(SnackSlot)
        /// 동작 하나와 고른 단계(없으면 단계 없이).
        case exercise(String, level: Int? = nil)
    }

    let date: String
    let target: Target
    let source: SnackLog.Source

    var id: String {
        switch target {
        case let .slot(slot): "\(date)_\(slot.rawValue)"
        case let .exercise(exerciseID, _): "\(date)_\(exerciseID)"
        }
    }
}
