import SwiftUI

/// 회원 #9 내 정보(홈 오른쪽 위 톱니바퀴). 가입 정보, 운동 알림, 로그아웃. 정보 고치기·검사 신청·결과는 PR 6.
struct MeView: View {
    @Environment(AppRouter.self) private var router
    @Environment(SessionModel.self) private var session
    @State private var confirmSignOut = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if let profile = session.profile {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(profile.name)
                            .font(.system(size: 22, weight: .black))
                            .foregroundStyle(.white)
                        if let summary = profile.summary {
                            Text(summary)
                                .font(.system(size: 14))
                                .foregroundStyle(DFColor.onNavyMuted)
                        }
                    }
                    .padding(20)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(DFGradient.heroCard, in: RoundedRectangle(cornerRadius: DFRadius.tile))
                }
                row(icon: "bell", title: "운동 알림") { router.alarmSettingsOpen = true }
                row(icon: "rectangle.portrait.and.arrow.right", title: "로그아웃") { confirmSignOut = true }
                Text("정보 고치기, 검사 신청·결과는 다음 단계에서 만들어요.")
                    .font(.system(size: 13))
                    .foregroundStyle(DFColor.mute)
                    .padding(.top, 4)
            }
            .padding(20)
        }
        .background(Color.white)
        .navigationTitle("내 정보")
        .navigationBarTitleDisplayMode(.inline)
        .hidesTabBar()
        .confirmationDialog("로그아웃할까요?", isPresented: $confirmSignOut, titleVisibility: .visible) {
            Button("로그아웃", role: .destructive) {
                let (router, session) = (router, session)
                Task {
                    await session.signOut()
                    // 다음에 로그인하는 사람은 홈에서 시작한다.
                    router.selectedTab = .today
                }
            }
        } message: {
            Text("이 휴대폰의 운동 알림도 꺼져요. 기록은 계정에 남아 있어요.")
        }
    }

    private func row(icon: String, title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(DFColor.ink)
                    .frame(width: 24)
                    .accessibilityHidden(true)
                Text(title).font(.system(size: 16, weight: .semibold)).foregroundStyle(DFColor.ink)
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(DFColor.tabInactive)
                    .accessibilityHidden(true)
            }
            .padding(.horizontal, 16)
            .frame(minHeight: 56)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
        }
        .buttonStyle(.plain)
    }
}
