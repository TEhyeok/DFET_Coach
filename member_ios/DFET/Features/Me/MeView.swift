import SwiftUI

struct MeView: View {
    var body: some View {
        NavigationStack {
            PlaceholderScreen(note: "회원 #9 내 정보와 #8 알림 설정은 PR 3·6에서 만들어요.")
                .navigationTitle("내 정보")
        }
    }
}
