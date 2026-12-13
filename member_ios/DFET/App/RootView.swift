import SwiftUI

struct RootView: View {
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
    RootView(services: .preview)
        .environment(AppRouter())
}
