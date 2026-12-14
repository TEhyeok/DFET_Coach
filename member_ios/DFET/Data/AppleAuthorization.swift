import AuthenticationServices
import UIKit

/// 버튼 없이 Apple 로그인 창을 띄운다(회원 탈퇴 전 다시 로그인). 로그인 화면은 시스템 Apple 버튼을 쓴다.
/// Apple 토큰 철회(`revokeToken`)에 쓰는 일회용 인증 코드도 함께 돌려준다.
@MainActor
final class AppleAuthorization: NSObject {
    struct Result: Sendable {
        let idToken: String
        let rawNonce: String
        let authorizationCode: String
    }

    private var continuation: CheckedContinuation<Result, any Error>?
    /// 창이 떠 있는 동안 붙잡아 둔다.
    private var controller: ASAuthorizationController?
    private var rawNonce = ""

    static func request() async throws -> Result {
        try await AppleAuthorization().run()
    }

    private func run() async throws -> Result {
        rawNonce = AppleNonce.random()
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = []
        request.nonce = AppleNonce.sha256(rawNonce)
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        self.controller = controller
        return try await withCheckedThrowingContinuation { continuation in
            self.continuation = continuation
            controller.performRequests()
        }
    }

    private func finish(_ result: Swift.Result<Result, any Error>) {
        continuation?.resume(with: result)
        continuation = nil
        controller = nil
    }
}

extension AppleAuthorization: @preconcurrency ASAuthorizationControllerDelegate {
    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
              let idToken = credential.identityToken.flatMap({ String(data: $0, encoding: .utf8) }),
              let code = credential.authorizationCode.flatMap({ String(data: $0, encoding: .utf8) }) else {
            finish(.failure(SignInError.missingToken))
            return
        }
        finish(.success(Result(idToken: idToken, rawNonce: rawNonce, authorizationCode: code)))
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: any Error) {
        let cancelled = (error as? ASAuthorizationError)?.code == .canceled
        finish(.failure(cancelled ? SignInError.cancelled : error))
    }
}

extension AppleAuthorization: @preconcurrency ASAuthorizationControllerPresentationContextProviding {
    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let scene = scenes.first { $0.activationState == .foregroundActive } ?? scenes.first
        return scene?.keyWindow ?? ASPresentationAnchor()
    }
}
