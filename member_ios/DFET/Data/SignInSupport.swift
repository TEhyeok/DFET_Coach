import CryptoKit
import Foundation

/// Apple 로그인 nonce. 요청에는 SHA-256 값을, Firebase에는 원래 값을 보낸다(재전송 공격 방지).
enum AppleNonce {
    private static let charset = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-._")

    /// 시스템 난수(SystemRandomNumberGenerator)는 암호학적으로 안전하다.
    static func random(length: Int = 32) -> String {
        var generator = SystemRandomNumberGenerator()
        return String((0..<length).map { _ in charset.randomElement(using: &generator)! })
    }

    static func sha256(_ input: String) -> String {
        SHA256.hash(data: Data(input.utf8)).map { String(format: "%02x", $0) }.joined()
    }
}

/// Google 로그인은 되돌아올 URL 스킴(REVERSED_CLIENT_ID)이 Info.plist에 있어야 한다. 없으면 GoogleSignIn이
/// 예외로 앱을 멈추므로, 부르기 전에 확인한다. 스킴은 빌드 스크립트가 설정 파일에서 넣는다(project.yml).
enum GoogleURLScheme {
    /// "123-abc.apps.googleusercontent.com" → "com.googleusercontent.apps.123-abc"
    static func reversed(clientID: String) -> String {
        clientID.split(separator: ".").reversed().joined(separator: ".")
    }

    static func isRegistered(clientID: String, info: [String: Any]? = Bundle.main.infoDictionary) -> Bool {
        let types = info?["CFBundleURLTypes"] as? [[String: Any]] ?? []
        let schemes = types.flatMap { $0["CFBundleURLSchemes"] as? [String] ?? [] }
        return schemes.contains(reversed(clientID: clientID))
    }
}
