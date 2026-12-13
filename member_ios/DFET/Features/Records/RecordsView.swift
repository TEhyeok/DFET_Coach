import SwiftUI

struct RecordsView: View {
    var body: some View {
        NavigationStack {
            PlaceholderScreen(note: "회원 #7 기록은 PR 6에서 만들어요.")
                .navigationTitle("기록")
        }
    }
}
