import SwiftUI

struct RootView: View {
    let repository: any SnackRepository
    @Environment(AppRouter.self) private var router

    var body: some View {
        @Bindable var router = router
        TabView(selection: $router.selectedTab) {
            TodayView(model: TodayModel(repository: repository))
                .tabItem { Label("오늘", systemImage: "house") }
                .tag(AppTab.today)
            LibraryView(model: LibraryModel(repository: repository))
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
        .fullScreenCover(item: $router.player, onDismiss: { router.playerClosed += 1 }) { request in
            PlayerView(model: PlayerModel(request: request, repository: repository))
        }
    }
}

#Preview {
    RootView(repository: PreviewSnackRepository())
        .environment(AppRouter())
}
