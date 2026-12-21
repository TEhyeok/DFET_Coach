import Foundation
import Observation

/// 이메일 인증(이슈 #225): 주소 넣기 → 6자리 번호 받기 → 번호 넣기. 가입 마지막 단계와 내 정보에서 같이 쓴다.
/// Android `EmailVerificationViewModel`과 같다.
@MainActor
@Observable
final class EmailVerificationModel {
    enum Stage: Equatable {
        case email, code
    }

    var email = ""
    var code = "" {
        didSet {
            let digits = String(code.filter(\.isNumber).prefix(EmailRules.codeLength))
            if digits != code { code = digits }
        }
    }
    private(set) var stage: Stage = .email
    private(set) var isWorking = false
    /// 실패 안내.
    private(set) var message: String?
    /// 번호를 보낸 주소.
    private(set) var sentTo: String?
    /// 인증을 마쳤거나 전에 해 둔 결과.
    private(set) var verified: EmailVerification?
    /// 이번 화면에서 새로 인증했는지(가입 단계의 버튼 글자).
    private(set) var justVerified = false

    private let verifier: any EmailVerifier

    init(verifier: any EmailVerifier) {
        self.verifier = verifier
    }

    var canSend: Bool { EmailRules.normalized(email) != nil && !isWorking }
    var canConfirm: Bool { EmailRules.isCode(code) && !isWorking }

    /// 전에 해 둔 인증을 읽는다(내 정보). 못 읽으면 그대로 둔다.
    func loadCurrent() async {
        if let current = try? await verifier.current() { verified = current }
    }

    func send() async {
        guard let normalized = EmailRules.normalized(email) else {
            message = EmailVerificationError.invalidEmail.message
            return
        }
        guard EmailVerification.Affiliation.classify(normalized).isSchool else {
            message = EmailVerificationError.notSchool.message
            return
        }
        guard !isWorking else { return }
        isWorking = true
        message = nil
        defer { isWorking = false }
        do {
            try await verifier.sendCode(to: normalized)
            sentTo = normalized
            code = ""
            stage = .code
        } catch {
            message = Self.message(for: error)
        }
    }

    func confirm() async {
        guard canConfirm else { return }
        isWorking = true
        message = nil
        defer { isWorking = false }
        do {
            verified = try await verifier.confirm(code: code)
            justVerified = true
            stage = .email
            email = ""
            code = ""
            sentTo = nil
        } catch {
            message = Self.message(for: error)
        }
    }

    /// 번호 화면의 '주소 바꾸기'.
    func changeEmail() {
        stage = .email
        code = ""
        message = nil
    }

    private static func message(for error: any Error) -> String {
        (error as? EmailVerificationError ?? .network).message
    }
}
