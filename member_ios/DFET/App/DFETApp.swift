import SwiftUI

@main
struct DFETApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @Environment(\.scenePhase) private var scenePhase
    private let services = AppServices()

    var body: some Scene {
        WindowGroup {
            RootView(services: services)
                .environment(appDelegate.router)
                .onOpenURL { appDelegate.router.open($0) }
        }
        .onChange(of: scenePhase) { _, phase in
            // 앱을 열 때마다 알림 예약을 오늘 기준으로 다시 맞춘다(예약은 14일치).
            if phase == .active { Task { await services.alarmSync.resync() } }
        }
    }
}

/// 의존성을 한곳에서 만든다. PR 4에서 Firestore 저장소로 바꾼다.
struct AppServices: Sendable {
    let alarmSettings: any AlarmSettingsStore
    let repository: any SnackRepository
    let alarmSync: AlarmSync

    init(alarmSettings: any AlarmSettingsStore = UserDefaultsAlarmSettingsStore(),
         scheduler: any AlarmScheduler = UserNotificationScheduler()) {
        self.alarmSettings = alarmSettings
        let repository = PreviewSnackRepository(settings: alarmSettings)
        self.repository = repository
        self.alarmSync = AlarmSync(repository: repository, settings: alarmSettings, scheduler: scheduler)
    }

    /// 미리보기용: 기기에 아무것도 남기지 않는다.
    static var preview: AppServices {
        AppServices(alarmSettings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true)), scheduler: NoAlarmScheduler())
    }
}

struct NoAlarmScheduler: AlarmScheduler {
    func replace(_ requests: [AlarmRequest]) async {}
}
