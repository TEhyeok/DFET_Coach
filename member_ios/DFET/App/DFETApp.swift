import SwiftUI

@main
struct DFETApp: App {
    @State private var router = AppRouter()

    var body: some Scene {
        WindowGroup {
            RootView(repository: PreviewSnackRepository())
                .environment(router)
                .onOpenURL { router.open($0) }
        }
    }
}
