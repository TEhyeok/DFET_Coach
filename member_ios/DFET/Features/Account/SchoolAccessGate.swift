import SwiftUI

/// 동아대 메일(@dau.ac.kr)을 인증한 회원만 앱을 쓴다(소유자, 2026-12-21). 가입 정보까지 마친 뒤 인증이 없으면
/// 홈 대신 인증 화면을 보여 준다. 예전에 가입한 회원과 다른 메일로 인증한 회원도 여기서 막힌다.
/// 인증하지 못하는 사람도 로그아웃과 회원 탈퇴는 할 수 있다(App Store 5.1.1(v)). Android `SchoolAccessGate`와 같다.
struct SchoolAccessGate<Content: View>: View {
    let verifier: any EmailVerifier
    @ViewBuilder let content: () -> Content

    private enum Phase { case checking, needed, failed, granted }

    @Environment(SessionModel.self) private var session
    @State private var phase: Phase = .checking
    @State private var model: EmailVerificationModel?
    @State private var confirmDelete = false

    var body: some View {
        Group {
            switch phase {
            case .checking:
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(Color.white)
            case .granted:
                content()
            case .needed:
                if let model { verifyScreen(model) }
            case .failed:
                failedScreen
            }
        }
        .task { await check() }
    }

    private func check() async {
        phase = .checking
        do {
            let current = try await verifier.current()
            if current?.grantsAccess == true {
                phase = .granted
            } else {
                if model == nil { model = EmailVerificationModel(verifier: verifier) }
                phase = .needed
            }
        } catch {
            phase = .failed
        }
    }

    private func verifyScreen(_ model: EmailVerificationModel) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("동아대 메일로 인증해 주세요")
                    .font(.title2.bold())
                    .foregroundStyle(DFColor.text)
                Text(EmailVerificationCopy.detail)
                    .font(.subheadline)
                    .foregroundStyle(DFColor.textSecondary)
                EmailVerificationForm(model: model)
                VStack(spacing: 4) {
                    Button("로그아웃") { Task { await session.signOut() } }
                    Button("회원 탈퇴") { confirmDelete = true }
                }
                .font(.subheadline)
                .foregroundStyle(DFColor.textSecondary)
                .frame(maxWidth: .infinity, minHeight: 44)
                .padding(.top, 8)
                if let message = session.message {
                    Text(message).font(.subheadline).foregroundStyle(Color(hex: 0xB42318))
                }
            }
            .padding(DFSpace.l)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Color.white)
        .onChange(of: model.verified) { _, verified in
            if verified?.grantsAccess == true { phase = .granted }
        }
        .alert("정말 탈퇴할까요?", isPresented: $confirmDelete) {
            Button("취소", role: .cancel) {}
            Button("탈퇴하기", role: .destructive) { Task { _ = await session.deleteAccount() } }
        } message: {
            Text("운동 기록, 가입 정보, 즐겨찾기를 지우고 계정을 없애요. 되돌릴 수 없어요.")
        }
    }

    private var failedScreen: some View {
        VStack(spacing: 14) {
            Image(systemName: "wifi.exclamationmark").font(.system(size: 40)).foregroundStyle(DFColor.textSecondary)
            Text("인증 정보를 불러오지 못했어요").font(.title3.bold()).foregroundStyle(DFColor.text)
            Text("인터넷 연결을 확인하고 다시 해 주세요.").font(.subheadline).foregroundStyle(DFColor.textSecondary)
            Button("다시 시도") { Task { await check() } }
                .buttonStyle(PrimaryButtonStyle())
                .padding(.top, 8)
            Button("로그아웃") { Task { await session.signOut() } }
                .font(.subheadline)
                .foregroundStyle(DFColor.textSecondary)
        }
        .padding(DFSpace.l)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(DFColor.background)
    }
}
