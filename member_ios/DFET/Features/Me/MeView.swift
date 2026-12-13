import SwiftUI

/// 회원 #9 내 정보. 지금은 알림 설정으로 가는 줄만 있다. 나머지는 PR 6.
struct MeView: View {
    @Environment(AppRouter.self) private var router

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 16) {
                Button {
                    router.alarmSettingsOpen = true
                } label: {
                    HStack(spacing: 12) {
                        Image(systemName: "bell").foregroundStyle(DFColor.navy).accessibilityHidden(true)
                        Text("운동 알림").font(.body.weight(.semibold)).foregroundStyle(DFColor.text)
                        Spacer()
                        Image(systemName: "chevron.right").foregroundStyle(DFColor.textSecondary).accessibilityHidden(true)
                    }
                    .padding(.horizontal, 16)
                    .frame(minHeight: 56)
                    .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
                    .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.border))
                }
                Text("기본 정보, 검사 신청·결과는 다음 단계에서 만들어요.")
                    .font(.subheadline).foregroundStyle(DFColor.textSecondary)
                Spacer()
            }
            .padding(DFSpace.l)
            .background(DFColor.background)
            .navigationTitle("내 정보")
        }
    }
}
