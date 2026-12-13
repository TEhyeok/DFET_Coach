import Observation
import SwiftUI

enum AppTab: Hashable {
    case today, library, records, me
}

/// 탭 선택과 플레이어 열기를 한곳에서 다룬다. 알림·딥링크·버튼이 모두 여기로 들어온다.
@MainActor
@Observable
final class AppRouter {
    var selectedTab: AppTab = .today
    var player: PlayerRequest?
    /// 플레이어가 닫힐 때마다 1씩 오른다. 오늘·기록 화면이 보고 다시 불러온다.
    var playerClosed = 0
    var alarmSettingsOpen = false
    /// 알림 설정이 닫힐 때마다 1씩 오른다. 오늘 화면이 보고 다시 불러온다.
    var alarmSettingsClosed = 0

    func open(_ url: URL) {
        guard let link = DeepLink(url: url) else { return }
        switch link {
        case let .player(date, slot):
            selectedTab = .today
            alarmSettingsOpen = false
            player = PlayerRequest(date: date, target: .slot(slot), source: .notification)
        }
    }

    func startPlayer(date: String, slot: SnackSlot) {
        player = PlayerRequest(date: date, target: .slot(slot), source: .today)
    }

    func startPlayer(date: String, exerciseID: String) {
        player = PlayerRequest(date: date, target: .exercise(exerciseID), source: .library)
    }
}

/// 플레이어를 여는 요청. 알림·오늘은 '그날 그 시간대', 운동 목록은 '운동 하나'를 연다.
struct PlayerRequest: Identifiable, Hashable {
    enum Target: Hashable {
        case slot(SnackSlot)
        case exercise(String)
    }

    let date: String
    let target: Target
    let source: SnackLog.Source

    var id: String {
        switch target {
        case let .slot(slot): "\(date)_\(slot.rawValue)"
        case let .exercise(exerciseID): "\(date)_\(exerciseID)"
        }
    }
}
