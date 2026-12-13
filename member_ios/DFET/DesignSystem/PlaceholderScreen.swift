import SwiftUI

/// 아직 만들지 않은 탭의 빈 화면.
struct PlaceholderScreen: View {
    let note: String

    var body: some View {
        Text(note)
            .font(.subheadline)
            .foregroundStyle(DFColor.textSecondary)
            .multilineTextAlignment(.center)
            .padding(DFSpace.l)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(DFColor.background)
    }
}
