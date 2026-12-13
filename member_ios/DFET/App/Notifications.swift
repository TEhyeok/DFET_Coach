import SwiftUI
import UserNotifications

/// UNUserNotificationCenter로 스낵 알림을 예약한다. 알림 글자에는 운동 이름과 시간만 넣는다.
struct UserNotificationScheduler: AlarmScheduler {
    func replace(_ requests: [AlarmRequest]) async {
        let center = UNUserNotificationCenter.current()
        let pending = await center.pendingNotificationRequests()
        let old = pending.map(\.identifier).filter { $0.hasPrefix(AlarmPlanner.idPrefix) }
        center.removePendingNotificationRequests(withIdentifiers: old)
        for request in requests {
            let content = UNMutableNotificationContent()
            content.title = request.title
            content.body = request.body
            content.sound = .default
            content.userInfo = [NotificationLink.key: request.link.absoluteString]
            var components = DayKey.calendar.dateComponents([.year, .month, .day, .hour, .minute], from: request.fireAt)
            components.timeZone = DayKey.timeZone
            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
            try? await center.add(UNNotificationRequest(identifier: request.id, content: content, trigger: trigger))
        }
    }
}

enum NotificationLink {
    static let key = "link"
}

/// 알림 권한 상태. 휴대폰 설정에서 막혀 있으면 설정 화면에 안내를 띄운다.
enum NotificationPermission {
    static func isBlocked() async -> Bool {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus == .denied
    }

    /// 처음 켤 때 한 번 묻는다. 이미 정해졌으면 그 값을 돌려준다.
    static func request() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }
}

/// 알림을 누르면 `dfet://player?...`를 라우터로 넘겨 플레이어를 연다. 앱이 꺼져 있을 때도 같다.
@MainActor
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    let router = AppRouter()

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter,
                                            didReceive response: UNNotificationResponse,
                                            withCompletionHandler completionHandler: @escaping () -> Void) {
        let link = response.notification.request.content.userInfo[NotificationLink.key] as? String
        if let link, let url = URL(string: link) {
            Task { @MainActor in self.router.open(url) }
        }
        completionHandler()
    }

    /// 앱을 쓰는 중에도 알림을 배너로 보여 준다.
    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter,
                                            willPresent notification: UNNotification,
                                            withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound])
    }
}
