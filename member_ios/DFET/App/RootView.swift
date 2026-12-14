import SwiftUI

/// 로그인 상태에 따라 첫 화면을 고른다: 로그인 → 기본 정보 → 앱.
struct RootView: View {
    let services: AppServices
    @Environment(SessionModel.self) private var session

    var body: some View {
        switch session.state {
        case .loading:
            LaunchView()
        case .signedOut:
            LoginView(usesSystemAppleButton: services.mode == .live)
        case let .onboarding(user):
            OnboardingView(model: OnboardingModel(suggestedName: user.displayName))
                .id(user.uid)
        case .ready:
            MainTabs(services: services)
        case .offline:
            OfflineView()
        case .misconfigured:
            ConfigMissingView()
        }
    }
}

/// 로그인과 기본 정보를 마친 뒤의 네 탭.
struct MainTabs: View {
    let services: AppServices
    @Environment(AppRouter.self) private var router

    var body: some View {
        @Bindable var router = router
        TabView(selection: $router.selectedTab) {
            TodayView(model: TodayModel(repository: services.repository, alarmSettings: services.alarmSettings))
                .tabItem { Label("오늘", systemImage: "house") }
                .tag(AppTab.today)
            LibraryView(model: LibraryModel(repository: services.repository))
                .tabItem { Label("운동", systemImage: "play.circle") }
                .tag(AppTab.library)
            RecordsView()
                .tabItem { Label("기록", systemImage: "calendar") }
                .tag(AppTab.records)
            MeView()
                .tabItem { Label("내 정보", systemImage: "person") }
                .tag(AppTab.me)
        }
        .tint(DFColor.navy)
        // 로그인하거나 앱을 다시 열면 알림 예약을 오늘 기준으로 맞춘다.
        .task { await services.alarmSync.resync() }
        .fullScreenCover(item: $router.player, onDismiss: {
            router.playerClosed += 1
            // 운동을 마치거나 건너뛰면 그 시간대 알림을 지운다.
            Task { await services.alarmSync.resync() }
        }) { request in
            PlayerView(model: PlayerModel(request: request, repository: services.repository))
        }
        .sheet(isPresented: $router.alarmSettingsOpen, onDismiss: { router.alarmSettingsClosed += 1 }) {
            AlarmSettingsView(model: AlarmSettingsModel(store: services.alarmSettings, sync: services.alarmSync))
        }
    }
}

#Preview {
    let services = AppServices.preview
    let session = services.makeSession()
    return RootView(services: services)
        .environment(AppRouter())
        .environment(session)
        .task { await session.start() }
}
