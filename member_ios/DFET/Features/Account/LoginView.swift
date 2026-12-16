import AuthenticationServices
import SwiftUI

/// 회원 #1 로그인. 로딩 화면 무대(`LaunchStage`: 1번 로고와 스포츠 사진 타일)를 그대로 깔고,
/// 로고가 위쪽 빈 곳으로 올라가면서 아래에서 짙은 바탕 위에 글과 Google·Apple 로그인 버튼이 나타난다.
/// 두 버튼은 각 회사의 공식 버튼 모양을 따른다. 카카오·네이버는 CHJ가 일단 빼라고 해서(2026-12-16) 넣지 않았다.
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
                GoogleButton {
                    Task { await session.signIn(.google) }
                }
                appleButton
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

    /// Apple 시스템 버튼(흰색, "Apple로 계속하기"). 글자 크기와 로고 비율은 시스템이 버튼 높이에 맞춰 정한다.
    @ViewBuilder
    private var appleButton: some View {
        let button = SignInWithAppleButton(.continue) { request in
            appleNonce = AppleNonce.random()
            request.requestedScopes = [.fullName, .email]
            request.nonce = AppleNonce.sha256(appleNonce)
        } onCompletion: { result in
            handleApple(result)
        }
        .signInWithAppleButtonStyle(.white)
        .frame(height: loginButtonHeight)
        .clipShape(Capsule())
        if usesSystemAppleButton {
            button
        } else {
            // 미리보기: 실제와 같은 시스템 버튼을 보이고, 누르면 가짜 로그인으로 들어간다.
            Button {
                Task { await session.signIn(.apple(idToken: "preview", rawNonce: "preview", fullName: nil)) }
            } label: {
                button.allowsHitTesting(false)
            }
            .buttonStyle(.plain)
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

/// 로그인 버튼 높이. Apple 시스템 버튼은 글자를 높이의 43%로 그리고, Google 버튼은 기본 높이 40을 1.2배로 키웠다. Android와 같다.
private let loginButtonHeight: CGFloat = 48

/// Google 공식 로그인 버튼(밝은 테마, 알약 모양): 흰 바탕, 1pt #747775 안쪽 테두리, 표준 색 G 로고, #1F1F1F 글자.
/// 기본 크기(높이 40, 로고 20, 글자 14, 로고와 글자 사이 12)를 1.2배로 키웠다. G 로고(`GoogleG`)는 Google의
/// signin-assets.zip(브랜드 가이드라인 자료)에 든 그림을 그대로 쓴다. 문구는 가이드라인의 'Google 계정으로 계속'. Android `GoogleButton`과 같다.
private struct GoogleButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image("GoogleG")
                    .resizable()
                    .frame(width: 24, height: 24)
                Text("Google 계정으로 계속하기")
                    .font(.system(size: 17, weight: .medium))
                    .foregroundStyle(Color(hex: 0x1F1F1F))
            }
            .frame(maxWidth: .infinity, minHeight: loginButtonHeight)
            .background(.white, in: Capsule())
            .overlay(Capsule().strokeBorder(Color(hex: 0x747775), lineWidth: 1))
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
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
