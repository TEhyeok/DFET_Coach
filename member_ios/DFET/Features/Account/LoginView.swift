import AuthenticationServices
import SwiftUI

/// 회원 #1 로그인. 로딩 화면 무대(`LaunchStage`: 1번 로고와 동작 사진 타일)를 그대로 깔고,
/// 로고가 위쪽 빈 곳으로 올라가면서 아래에서 짙은 바탕 위에 글과 네 버튼(같은 크기)이 나타난다. 카카오·네이버는 PR 5에서 연다.
struct LoginView: View {
    /// 실제 Firebase일 때만 시스템 Apple 버튼을 쓴다(미리보기는 가짜 로그인).
    let usesSystemAppleButton: Bool
    @Environment(SessionModel.self) private var session
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var appleNonce = ""
    @State private var shown = false

    var body: some View {
        VStack(spacing: 0) {
            // 로고가 놓일 빈 곳(상태 표시줄 아래부터 글·버튼 묶음 위까지).
            Color.clear
                .anchorPreference(key: OpenAreaKey.self, value: .bounds) { $0 }
            panel
                .padding([.horizontal, .bottom], DFSpace.l)
                .background(alignment: .top) {
                    // 글·버튼 뒤를 짙은 남색으로 깔아 사진 타일 위에서도 잘 보이게 한다(위 120pt는 점점 짙어진다).
                    VStack(spacing: 0) {
                        LinearGradient(colors: [DFColor.deep.opacity(0), DFColor.deep.opacity(0.94)],
                                       startPoint: .top, endPoint: .bottom)
                            .frame(height: 120)
                        DFColor.deep.opacity(0.94)
                    }
                    .padding(.top, -120)
                    .ignoresSafeArea(edges: .bottom)
                }
                .opacity(shown ? 1 : 0)
                .offset(y: shown || reduceMotion ? 0 : 24)
        }
        .backgroundPreferenceValue(OpenAreaKey.self) { open in
            GeometryReader { proxy in
                // 처음에는 로딩 화면처럼 가운데에 있다가, 글·버튼 묶음이 나타날 때 빈 곳의 가운데로 올라간다.
                LaunchStage(middle: shown ? open.map { proxy[$0].midY } : nil)
            }
            .ignoresSafeArea()
        }
        .preferredColorScheme(.dark)
        .overlay {
            if session.isWorking { ProgressView().controlSize(.large).tint(.white) }
        }
        .onAppear {
            // 로고가 올라가는 것과 같은 때(0.25초 뒤 0.6초 동안) 아래에서 올라오며 나타난다.
            withAnimation(.easeOut(duration: 0.6).delay(0.25)) { shown = true }
        }
    }

    private var panel: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                Text("정한 시간에 짧게, 스낵 운동").font(.system(size: 20, weight: .bold)).foregroundStyle(.white)
                Text("알림이 오면 자리에서 2~3분만 움직여요.").font(.system(size: 15)).foregroundStyle(DFColor.onNavyMuted)
            }
            VStack(spacing: 10) {
                LoginButton(title: "Google로 계속하기", foreground: DFColor.ink, background: .white) {
                    Task { await session.signIn(.google) }
                }
                appleButton
                LoginButton(title: "카카오로 계속하기", foreground: Color(hex: 0x191919), background: Color(hex: 0xFEE500),
                            note: "준비 중", action: nil)
                LoginButton(title: "네이버로 계속하기", foreground: .white, background: Color(hex: 0x03C75A),
                            note: "준비 중", action: nil)
            }
            .disabled(session.isWorking)
            .padding(.top, 36)
            if let message = session.message {
                Text(message)
                    .font(.subheadline)
                    .foregroundStyle(Color(hex: 0xFFB4AB))
                    .multilineTextAlignment(.center)
                    .padding(.top, 12)
            } else if let notice = session.notice {
                Text(notice)
                    .font(.subheadline)
                    .foregroundStyle(DFColor.onDark)
                    .multilineTextAlignment(.center)
                    .padding(.top, 12)
            }
            Text("처음 로그인하면 이름과 약관 동의를 받아요.")
                .font(.footnote)
                .foregroundStyle(DFColor.onNavyMuted)
                .padding(.top, 16)
        }
    }

    @ViewBuilder
    private var appleButton: some View {
        if usesSystemAppleButton {
            SignInWithAppleButton(.continue) { request in
                appleNonce = AppleNonce.random()
                request.requestedScopes = [.fullName, .email]
                request.nonce = AppleNonce.sha256(appleNonce)
            } onCompletion: { result in
                handleApple(result)
            }
            .signInWithAppleButtonStyle(.white)
            .frame(height: 52)
            .clipShape(RoundedRectangle(cornerRadius: DFRadius.button))
        } else {
            LoginButton(title: "Apple로 계속하기", foreground: .black, background: .white) {
                Task { await session.signIn(.apple(idToken: "preview", rawNonce: "preview", fullName: nil)) }
            }
        }
    }

    private func handleApple(_ result: Result<ASAuthorization, any Error>) {
        switch result {
        case let .success(authorization):
            guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
                  let token = credential.identityToken,
                  let idToken = String(data: token, encoding: .utf8) else {
                session.message = "Apple 로그인 정보를 받지 못했어요. 다시 해 주세요."
                return
            }
            let request = SignInRequest.apple(idToken: idToken, rawNonce: appleNonce, fullName: credential.fullName)
            Task { await session.signIn(request) }
        case let .failure(error):
            if (error as? ASAuthorizationError)?.code == .canceled { return }
            session.message = "Apple 로그인을 하지 못했어요. 다시 해 주세요."
        }
    }
}

/// 로그인 버튼 하나. `action`이 없으면 '준비 중'으로 흐리게 보인다.
private struct LoginButton: View {
    let title: String
    let foreground: Color
    let background: Color
    var note: String?
    let action: (() -> Void)?

    var body: some View {
        Button {
            action?()
        } label: {
            HStack(spacing: 6) {
                Text(title).font(.body.weight(.semibold))
                if let note { Text(note).font(.caption) }
            }
            .foregroundStyle(foreground)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(background, in: RoundedRectangle(cornerRadius: DFRadius.button))
        }
        .disabled(action == nil)
        .opacity(action == nil ? 0.5 : 1)
    }
}

/// 로그인 화면에서 로고가 놓일 빈 곳.
private struct OpenAreaKey: PreferenceKey {
    static var defaultValue: Anchor<CGRect>? { nil }

    static func reduce(value: inout Anchor<CGRect>?, nextValue: () -> Anchor<CGRect>?) {
        value = value ?? nextValue()
    }
}

#Preview {
    LoginView(usesSystemAppleButton: false)
        .environment(SessionModel(auth: PreviewAuthService(), profiles: InMemoryProfileStore()))
}
