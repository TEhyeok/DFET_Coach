import AuthenticationServices
import SwiftUI

/// 회원 #1 로그인. 홈과 같은 어두운 남색 바탕에 네 버튼을 같은 크기로 둔다. 카카오·네이버는 PR 5에서 연다.
struct LoginView: View {
    /// 실제 Firebase일 때만 시스템 Apple 버튼을 쓴다(미리보기는 가짜 로그인).
    let usesSystemAppleButton: Bool
    @Environment(SessionModel.self) private var session
    @State private var appleNonce = ""

    var body: some View {
        VStack(spacing: 0) {
            Spacer()
            VStack(spacing: 10) {
                DFLogo(size: 40)
                Text("정한 시간에 짧게, 스낵 운동").font(.system(size: 20, weight: .bold)).foregroundStyle(.white)
                Text("알림이 오면 자리에서 2~3분만 움직여요.").font(.system(size: 15)).foregroundStyle(DFColor.onNavyMuted)
            }
            Spacer()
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
            if let message = session.message {
                Text(message)
                    .font(.subheadline)
                    .foregroundStyle(Color(hex: 0xFFB4AB))
                    .multilineTextAlignment(.center)
                    .padding(.top, 12)
            }
            Text("처음 로그인하면 이름과 약관 동의를 받아요.")
                .font(.footnote)
                .foregroundStyle(DFColor.onNavyMuted)
                .padding(.top, 16)
        }
        .padding(DFSpace.l)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background {
            DFGradient.homeTop
                .overlay(alignment: .topLeading) { PictogramPattern().offset(x: -24, y: 40) }
                .clipped()
                .ignoresSafeArea()
        }
        .overlay {
            if session.isWorking { ProgressView().controlSize(.large).tint(.white) }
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

#Preview {
    LoginView(usesSystemAppleButton: false)
        .environment(SessionModel(auth: PreviewAuthService(), profiles: InMemoryProfileStore()))
}
