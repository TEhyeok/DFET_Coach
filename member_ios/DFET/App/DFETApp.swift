import SwiftUI

@main
struct DFETApp: App {
    @State private var router = AppRouter()
    /// PR 4에서 Firestore 저장소로 바꾼다.
    private let repository = PreviewSnackRepository()

    var body: some Scene {
        WindowGroup {
            RootView(repository: repository)
                .environment(router)
                .onOpenURL { router.open($0) }
        }
    }
}
