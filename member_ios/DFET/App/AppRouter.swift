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

    func open(_ url: URL) {
        guard let link = DeepLink(url: url) else { return }
        switch link {
        case let .player(date, slot):
            selectedTab = .today
            player = PlayerRequest(date: date, slot: slot, source: .notification)
        }
    }

    func startPlayer(date: String, slot: SnackSlot) {
        player = PlayerRequest(date: date, slot: slot, source: .today)
    }
}

struct PlayerRequest: Identifiable, Hashable {
    enum Source: String { case notification, today, library }
    let date: String
    let slot: SnackSlot
    let source: Source
    var id: String { "\(date)_\(slot.rawValue)" }
}
