@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseCore
@preconcurrency import GoogleSignIn
import UIKit

/// Firebase Auth 로그인. Google은 GoogleSignIn 창을 띄우고, Apple은 로그인 화면의 Apple 버튼이 받은 토큰을 쓴다.
/// 두 SDK 모두 완료 콜백을 메인 스레드에서 부르고, 콜백 밖으로는 문자열 같은 Sendable 값만 넘긴다.
@MainActor
final class FirebaseAuthService: AuthService {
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
