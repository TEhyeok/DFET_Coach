@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseCore
@preconcurrency import FirebaseFunctions
@preconcurrency import GoogleSignIn
import UIKit
import os

/// Firebase Auth 로그인. Google은 GoogleSignIn 창을 띄우고, Apple은 로그인 화면의 Apple 버튼이 받은 토큰을 쓴다.
/// 두 SDK 모두 완료 콜백을 메인 스레드에서 부르고, 콜백 밖으로는 문자열 같은 Sendable 값만 넘긴다.
@MainActor
final class FirebaseAuthService: AuthService {
    /// 탈퇴 전 Apple로 다시 로그인했을 때 받은 일회용 코드. 계정을 지우기 전에 Apple 토큰을 철회하는 데 쓴다.
    private var appleAuthorizationCode: String?

    var currentUser: AuthUser? {
        Auth.auth().currentUser.map { Self.authUser($0, provider: nil) }
    }

    func signIn(_ request: SignInRequest) async throws -> AuthUser {
        let credential: AuthCredential
        switch request {
        case .google:
            let tokens = try await googleTokens()
            credential = GoogleAuthProvider.credential(withIDToken: tokens.idToken, accessToken: tokens.accessToken)
        case let .apple(idToken, rawNonce, fullName):
            credential = OAuthProvider.appleCredential(withIDToken: idToken, rawNonce: rawNonce, fullName: fullName)
        }
        let provider = request.provider
        return try await withCheckedThrowingContinuation { continuation in
            Auth.auth().signIn(with: credential) { result, error in
                if let user = result?.user {
                    continuation.resume(returning: Self.authUser(user, provider: provider))
                } else {
                    continuation.resume(throwing: error ?? SignInError.missingToken)
                }
            }
        }
    }

    func signOut() throws {
        GIDSignIn.sharedInstance.signOut()
        try Auth.auth().signOut()
    }

    /// 계정을 지우려면 최근 로그인이 필요하다. 연결된 로그인 수단(Apple 먼저)으로 다시 로그인한다.
    func reauthenticate() async throws {
        guard let user = Auth.auth().currentUser else { throw SignInError.missingToken }
        let providers = Set(user.providerData.map(\.providerID))
        appleAuthorizationCode = nil
        let credential: AuthCredential
        if providers.contains("apple.com") {
            let apple = try await AppleAuthorization.request()
            credential = OAuthProvider.appleCredential(withIDToken: apple.idToken, rawNonce: apple.rawNonce, fullName: nil)
            appleAuthorizationCode = apple.authorizationCode
        } else if providers.contains("google.com") {
            let tokens = try await googleTokens()
            credential = GoogleAuthProvider.credential(withIDToken: tokens.idToken, accessToken: tokens.accessToken)
        } else {
            throw SignInError.unavailable
        }
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, any Error>) in
            user.reauthenticate(with: credential) { _, error in
                if let error { continuation.resume(throwing: error) } else { continuation.resume() }
            }
        }
    }

    /// Apple 로그인이면 토큰을 먼저 철회하고(앱스토어 요구), 기존 앱과 같은 서버 함수 `deleteOwnAccount`로 계정을 지운다.
    /// 서버가 `users/{uid}`와 그 아래 기록(기존 앱 기록 포함), 올린 파일, 로그인 계정까지 지운다.
    func deleteCurrentUser() async throws {
        guard Auth.auth().currentUser != nil else { return }
        if let code = appleAuthorizationCode {
            // 철회가 실패해도(예: Firebase 콘솔 Apple 설정에 키가 없을 때) 탈퇴는 멈추지 않는다.
            // 멈추면 앱이 지운 가입 정보만 사라지고 계정은 남는다.
            await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
                Auth.auth().revokeToken(withAuthorizationCode: code) { error in
                    if let error {
                        Self.logger.error("apple revoke failed: \(error.localizedDescription, privacy: .public)")
                    }
                    continuation.resume()
                }
            }
            appleAuthorizationCode = nil
        }
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, any Error>) in
            Functions.functions(region: Self.functionsRegion).httpsCallable("deleteOwnAccount").call { _, error in
                if let error { continuation.resume(throwing: error) } else { continuation.resume() }
            }
        }
        // 계정은 서버에서 이미 지워졌다. 이 기기에 남은 로그인만 정리하며, 정리 실패는 탈퇴 실패가 아니다.
        try? Auth.auth().signOut()
        GIDSignIn.sharedInstance.signOut()
    }

    /// `deleteOwnAccount`가 있는 리전(functions/index.js).
    private static let functionsRegion = "asia-northeast3"
    private static let logger = Logger(subsystem: "kr.co.dfet.coach", category: "auth")

    private func googleTokens() async throws -> (idToken: String, accessToken: String) {
        guard let clientID = FirebaseApp.app()?.options.clientID,
              GoogleURLScheme.isRegistered(clientID: clientID) else { throw SignInError.unavailable }
        guard let presenter = UIApplication.shared.dfTopViewController else { throw SignInError.missingToken }
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
        return try await withCheckedThrowingContinuation { continuation in
            GIDSignIn.sharedInstance.signIn(withPresenting: presenter) { result, error in
                if let error {
                    let cancelled = (error as? GIDSignInError)?.code == .canceled
                    continuation.resume(throwing: cancelled ? SignInError.cancelled : error)
                } else if let user = result?.user, let idToken = user.idToken?.tokenString {
                    continuation.resume(returning: (idToken, user.accessToken.tokenString))
                } else {
                    continuation.resume(throwing: SignInError.missingToken)
                }
            }
        }
    }

    private nonisolated static func authUser(_ user: User, provider: SignInProvider?) -> AuthUser {
        let linked = user.providerData.lazy.compactMap { SignInProvider(firebaseProviderID: $0.providerID) }.first
        return AuthUser(uid: user.uid, email: user.email, displayName: user.displayName, provider: provider ?? linked)
    }
}

private extension UIApplication {
    /// 지금 화면 맨 위의 뷰 컨트롤러. Google 로그인 창을 여기서 띄운다.
    var dfTopViewController: UIViewController? {
        let scenes = connectedScenes.compactMap { $0 as? UIWindowScene }
        let window = scenes.first { $0.activationState == .foregroundActive }?.keyWindow ?? scenes.first?.keyWindow
        var top = window?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}
