import SwiftUI

struct LibraryView: View {
    var body: some View {
        NavigationStack {
            PlaceholderScreen(note: "회원 #5 운동 목록·#6 상세는 PR 2에서 만들어요.")
                .navigationTitle("운동")
        }
    }
}
