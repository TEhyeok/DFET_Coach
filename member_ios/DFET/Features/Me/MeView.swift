import SwiftUI

/// 회원 #9 내 정보. 가입 정보, 운동 알림, 로그아웃. 정보 고치기·검사 신청·결과는 PR 6.
struct MeView: View {
    @Environment(AppRouter.self) private var router
    @Environment(SessionModel.self) private var session
    @State private var confirmSignOut = false

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 16) {
                if let profile = session.profile {
                    DFCard {
                        Text(profile.name).font(.title3.bold()).foregroundStyle(DFColor.text)
                        if let summary = profile.summary {
                            Text(summary).font(.subheadline).foregroundStyle(DFColor.textSecondary).padding(.top, 4)
                        }
                    }
                }
                row(icon: "bell", title: "운동 알림") { router.alarmSettingsOpen = true }
                row(icon: "rectangle.portrait.and.arrow.right", title: "로그아웃") { confirmSignOut = true }
                Text("정보 고치기, 검사 신청·결과는 다음 단계에서 만들어요.")
                    .font(.subheadline).foregroundStyle(DFColor.textSecondary)
                Spacer()
            }
            .padding(DFSpace.l)
            .background(DFColor.background)
            .navigationTitle("내 정보")
            .confirmationDialog("로그아웃할까요?", isPresented: $confirmSignOut, titleVisibility: .visible) {
                Button("로그아웃", role: .destructive) {
                    let (router, session) = (router, session)
                    Task {
                        await session.signOut()
                        // 다음에 로그인하는 사람은 오늘 탭에서 시작한다.
                        router.selectedTab = .today
                    }
                }
            } message: {
                Text("이 휴대폰의 운동 알림도 꺼져요. 기록은 계정에 남아 있어요.")
            }
        }
    }

    private func row(icon: String, title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon).foregroundStyle(DFColor.navy).accessibilityHidden(true)
                Text(title).font(.body.weight(.semibold)).foregroundStyle(DFColor.text)
                Spacer()
                Image(systemName: "chevron.right").foregroundStyle(DFColor.textSecondary).accessibilityHidden(true)
            }
            .padding(.horizontal, 16)
            .frame(minHeight: 56)
            .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
            .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.border))
        }
    }
}
