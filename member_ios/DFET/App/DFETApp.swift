@preconcurrency import GoogleSignIn
import SwiftUI

@main
struct DFETApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @Environment(\.scenePhase) private var scenePhase
    private let services: AppServices
    @State private var session: SessionModel

    init() {
        let services = AppServices.make()
        self.services = services
        _session = State(initialValue: services.makeSession())
    }

    var body: some Scene {
        WindowGroup {
            RootView(services: services)
                .environment(appDelegate.router)
                .environment(session)
                .task { await session.start() }
                .onOpenURL { url in
                    // Google 로그인 창이 돌아오는 주소면 GoogleSignIn이 받는다.
                    if services.mode == .live, GIDSignIn.sharedInstance.handle(url) { return }
                    appDelegate.router.open(url)
                }
        }
        .onChange(of: scenePhase) { _, phase in
            // 앱을 열 때마다 알림 예약을 오늘 기준으로 다시 맞춘다(예약은 14일치). 로그인 전에는 알림이 없다.
            if phase == .active, session.profile != nil { Task { await services.alarmSync.resync() } }
        }
    }
}
