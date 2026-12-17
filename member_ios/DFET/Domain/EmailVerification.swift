import Foundation

/// 이메일 인증 결과(이슈 #225). 서울 DB `memberVerifications/{uid}`, 서버 함수만 쓴다.
/// 형식은 `contracts/snack/verification.schema.json`. Android `EmailVerification`과 같다.
struct EmailVerification: Equatable, Sendable {
    /// 소속 판정은 서버(`classifyEmail`)가 한다: 학번@donga.ac.kr은 학생, 그 밖의 donga.ac.kr은 교직원, 다른 메일은 일반.
    enum Affiliation: String, Sendable {
        case student, staff, general

        var label: String {
            switch self {
            case .student: "학생"
            case .staff: "교직원"
            case .general: "일반"
            }
        }

        /// 미리보기·테스트용. 서버 `classifyEmail`과 같은 규칙.
        static func classify(_ email: String) -> Affiliation {
            let parts = email.split(separator: "@", omittingEmptySubsequences: false)
            guard parts.count == 2, parts[1] == "donga.ac.kr" else { return .general }
            return !parts[0].isEmpty && parts[0].allSatisfy(\.isASCIIDigit) ? .student : .staff
        }
    }

    let email: String
    let affiliation: Affiliation

    /// 내 정보 줄 오른쪽: "교직원 인증됨", "이메일 인증됨".
    var status: String {
        affiliation == .general ? "이메일 인증됨" : "\(affiliation.label) 인증됨"
    }

    init(email: String, affiliation: Affiliation) {
        self.email = email
        self.affiliation = affiliation
    }

    init?(fields: [String: Any]) {
        guard let email = fields["email"] as? String,
              let affiliation = (fields["affiliation"] as? String).flatMap(Affiliation.init(rawValue:)) else { return nil }
        self.init(email: email, affiliation: affiliation)
    }
}

enum EmailVerificationError: Error, Equatable {
    case invalidEmail, tooSoon, dailyLimit, sendFailed, missing, expired, tooManyAttempts, network
    /// 틀린 번호. 남은 횟수를 알면 함께.
    case wrongCode(attemptsLeft: Int?)

    /// 서버 오류의 메시지 키(`emailCode.wrong` 등)에서. 모르는 키는 nil.
    init?(messageKey: String, attemptsLeft: Int? = nil) {
        switch messageKey {
        case "email.invalid": self = .invalidEmail
        case "emailCode.tooSoon": self = .tooSoon
        case "emailCode.dailyLimit": self = .dailyLimit
        case "emailCode.sendFailed": self = .sendFailed
        case "emailCode.missing": self = .missing
        case "emailCode.expired": self = .expired
        case "emailCode.tooManyAttempts": self = .tooManyAttempts
        case "emailCode.wrong", "emailCode.invalid": self = .wrongCode(attemptsLeft: attemptsLeft)
        default: return nil
        }
    }

    var message: String {
        switch self {
        case .invalidEmail: "이메일 주소를 다시 확인해 주세요."
        case .tooSoon: "인증번호는 1분에 한 번 보낼 수 있어요. 잠시 뒤에 다시 해 주세요."
        case .dailyLimit: "오늘은 인증번호를 더 보낼 수 없어요. 내일 다시 해 주세요."
        case .sendFailed: "메일을 보내지 못했어요. 주소를 확인하고 다시 해 주세요."
        case .missing: "인증번호를 먼저 받아 주세요."
        case .expired: "인증번호 시간이 지났어요. 다시 받아 주세요."
        case .tooManyAttempts: "여러 번 틀렸어요. 인증번호를 다시 받아 주세요."
        case .network: "인터넷 연결을 확인하고 다시 해 주세요."
        case let .wrongCode(left):
            if let left { "인증번호가 맞지 않아요. \(left)번 더 넣을 수 있어요." } else { "인증번호가 맞지 않아요." }
        }
    }
}

/// 이메일 주소 모양과 인증번호 모양. 서버도 같은 규칙으로 다시 본다.
enum EmailRules {
    static let codeLength = 6

    /// 앞뒤 공백을 빼고 소문자로. 모양이 틀리면 nil.
    static func normalized(_ raw: String) -> String? {
        let email = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard email.count <= 254,
              email.range(of: #"^[a-z0-9._%+-]{1,64}@[a-z0-9-]+(\.[a-z0-9-]+)*\.[a-z]{2,}$"#,
                          options: .regularExpression) != nil else { return nil }
        return email
    }

    static func isCode(_ text: String) -> Bool {
        text.count == codeLength && text.allSatisfy(\.isASCIIDigit)
    }
}

private extension Character {
    var isASCIIDigit: Bool { isASCII && isNumber }
}

/// 인증번호 보내기·확인과 지금 인증 상태. 앱에서는 서버 함수, 미리보기·테스트에서는 메모리.
protocol EmailVerifier: Sendable {
    func sendCode(to email: String) async throws
    func confirm(code: String) async throws -> EmailVerification
    /// 로그인한 회원의 지금 인증. 아직 안 했으면 nil.
    func current() async throws -> EmailVerification?
}

/// 미리보기·테스트용. 번호는 언제나 "000000".
actor PreviewEmailVerifier: EmailVerifier {
    static let code = "000000"
    private var pending: String?
    private(set) var verification: EmailVerification?
    private(set) var sent: [String] = []
    private var failure: EmailVerificationError?

    init(verification: EmailVerification? = nil) { self.verification = verification }

    func failNext(_ error: EmailVerificationError?) { failure = error }

    func sendCode(to email: String) async throws {
        if let failure { self.failure = nil; throw failure }
        guard let email = EmailRules.normalized(email) else { throw EmailVerificationError.invalidEmail }
        pending = email
        sent.append(email)
    }

    func confirm(code: String) async throws -> EmailVerification {
        if let failure { self.failure = nil; throw failure }
        guard let pending else { throw EmailVerificationError.missing }
        guard code == Self.code else { throw EmailVerificationError.wrongCode(attemptsLeft: nil) }
        let result = EmailVerification(email: pending, affiliation: .classify(pending))
        verification = result
        self.pending = nil
        return result
    }

    func current() async throws -> EmailVerification? { verification }
}
