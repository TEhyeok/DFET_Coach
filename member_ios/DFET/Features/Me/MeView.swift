import SwiftUI

/// 회원 #9 내 정보(탭 막대 오른쪽 원형 버튼으로 여는 시트). 가입 정보(남색 DF 심볼 무늬 카드), 정보 고치기, 운동 알림(켠 시간대),
/// 약관과 개인정보, 로그아웃, 회원 탈퇴.
/// 검사 신청·결과는 결과 형식이 정해지면 더한다.
struct MeView: View {
    /// 운동 알림을 열 때마다 새로 만든다(시트 위에 한 겹 더 띄운다).
    let alarmSettings: () -> AlarmSettingsModel
    /// 운동 알림 줄 오른쪽에 쓰는 지금 설정. 시트를 열 때와 알림 설정을 닫을 때 다시 읽는다.
    let alarmStatus: () -> AlarmSettings
    /// 이메일 인증(이슈 #225). 시트를 열 때 한 번 만들고 지금 인증을 읽는다.
    let emailVerification: () -> EmailVerificationModel
    @State private var verification: EmailVerificationModel?
    @Environment(AppRouter.self) private var router
    @Environment(SessionModel.self) private var session
    @State private var confirmSignOut = false
    @State private var confirmDelete = false
    @State private var alarmOpen = false
    @State private var alarmSummary = ""
    /// 마지막으로 본 가입 정보. 탈퇴·로그아웃 직후 시트가 닫히는 동안 카드와 "정보 고치기"가 먼저 사라져 화면이 튀지 않게 붙잡아 둔다.
    @State private var shownProfile: MemberProfile?

    /// 탈퇴 확인 문구. Apple 계정은 연결을 끊는 확인 창이 한 번 더 뜬다고 미리 알린다.
    private var deleteMessage: String {
        let base = "운동 기록, 가입 정보, 즐겨찾기를 지우고 계정을 없애요. 되돌릴 수 없어요."
        guard case let .ready(user, _) = session.state, user.provider == .apple else { return base }
        return base + " Apple 계정 연결을 끊으려고 Apple 확인 창이 한 번 떠요."
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if let profile = session.profile ?? shownProfile {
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
                    .frame(maxWidth: .infinity, minHeight: 104, alignment: .bottomLeading)
                    .background(CardBack(sparse: true))
                    .overlay(alignment: .topTrailing) {
                        DFLogo(height: 20).padding(16).accessibilityHidden(true)
                    }
                    .clipShape(RoundedRectangle(cornerRadius: DFRadius.tile))

                    NavigationLink {
                        ProfileEditView(model: ProfileEditModel(profile: profile))
                    } label: {
                        MeRow(icon: "person", title: "정보 고치기")
                    }
                    .buttonStyle(.plain)
                }
                if let verification {
                    NavigationLink {
                        EmailVerificationScreen(model: verification)
                    } label: {
                        MeRow(icon: "checkmark.seal", title: "이메일 인증", detail: verification.verified?.status ?? "하지 않음")
                    }
                    .buttonStyle(.plain)
                }
                Button { alarmOpen = true } label: { MeRow(icon: "bell", title: "운동 알림", detail: alarmSummary) }
                    .buttonStyle(.plain)
                Button { router.restartTutorial() } label: { MeRow(icon: "questionmark.circle", title: "사용법 다시 보기") }
                    .buttonStyle(.plain)
                NavigationLink {
                    ConsentDocumentsView()
                } label: {
                    MeRow(icon: "doc.text", title: "약관과 개인정보")
                }
                .buttonStyle(.plain)
                Button { confirmSignOut = true } label: { MeRow(icon: "rectangle.portrait.and.arrow.right", title: "로그아웃") }
                    .buttonStyle(.plain)
                if let message = session.message {
                    Text(message)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(Color(hex: 0xB42318))
                        .padding(.top, 4)
                }
                Button("회원 탈퇴") { confirmDelete = true }
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(DFColor.mute)
                    .frame(minHeight: 44)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 20)
                    .disabled(session.isWorking)
            }
            .padding(20)
        }
        .background(Color.white)
        .overlay {
            if session.isWorking {
                ProgressView().tint(DFColor.ink)
                    .padding(24)
                    .background(.regularMaterial, in: RoundedRectangle(cornerRadius: DFRadius.card))
            }
        }
        .navigationTitle("내 정보")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("닫기") { router.meOpen = false }
            }
        }
        .sheet(isPresented: $alarmOpen, onDismiss: {
            router.alarmSettingsClosed += 1
            alarmSummary = alarmStatus().summary
        }) {
            AlarmSettingsView(model: alarmSettings())
        }
        .onChange(of: session.profile, initial: true) { _, profile in
            if let profile { shownProfile = profile }
        }
        .onAppear {
            session.message = nil
            alarmSummary = alarmStatus().summary
        }
        .task {
            if verification == nil { verification = emailVerification() }
            await verification?.loadCurrent()
        }
        // 확인 창은 알림(alert)으로 띄운다. iOS 26의 confirmationDialog는 화면 위쪽 팝오버로 떠서 프로필 카드를 가리고 취소 버튼이 빠졌다.
        .alert("로그아웃할까요?", isPresented: $confirmSignOut) {
            Button("취소", role: .cancel) {}
            Button("로그아웃", role: .destructive) {
                let (router, session) = (router, session)
                Task {
                    await session.signOut()
                    // 다음에 로그인하는 사람은 홈에서 시작한다.
                    router.meOpen = false
                    router.selectedTab = .today
                }
            }
        } message: {
            Text("이 휴대폰의 운동 알림도 꺼져요. 기록은 계정에 남아 있어요.")
        }
        .alert("정말 탈퇴할까요?", isPresented: $confirmDelete) {
            Button("취소", role: .cancel) {}
            Button("탈퇴하기", role: .destructive) {
                let (router, session) = (router, session)
                Task {
                    if await session.deleteAccount() {
                        router.meOpen = false
                        router.selectedTab = .today
                    }
                }
            }
        } message: {
            Text(deleteMessage)
        }
    }
}

/// 내 정보의 한 줄(아이콘, 제목, 오른쪽에 짧은 상태와 화살표).
private struct MeRow: View {
    let icon: String
    let title: String
    var detail: String?

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(DFColor.ink)
                .frame(width: 24)
                .accessibilityHidden(true)
            Text(title).font(.system(size: 16, weight: .semibold)).foregroundStyle(DFColor.ink)
            Spacer()
            if let detail, !detail.isEmpty {
                Text(detail)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(DFColor.mute)
                    .lineLimit(1)
            }
            Image(systemName: "chevron.right")
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(DFColor.tabInactive)
                .accessibilityHidden(true)
        }
        .padding(.horizontal, 16)
        .frame(minHeight: 56)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .contentShape(Rectangle())
    }
}
