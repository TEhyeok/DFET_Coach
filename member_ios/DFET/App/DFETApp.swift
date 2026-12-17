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
        .onChange(of: scenePhase, initial: true) { _, phase in
            // 앱을 열 때마다 알림 예약을 오늘 기준으로 다시 맞춘다(예약은 14일치). 로그인 전에는 알림이 없다.
            if phase == .active, session.profile != nil { Task { await services.alarmSync.resync() } }
            // 사용 기록(이슈 #226): 앞으로 가져온 때와 뒤로 보낸 때(쓴 시간). 로그인하지 않았으면 남기지 않는다.
            switch phase {
            case .active: services.activity?.enterForeground()
            case .background: services.activity?.enterBackground()
            default: break
            }
        }
    }
}
