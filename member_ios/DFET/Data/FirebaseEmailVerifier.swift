@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseFirestore
@preconcurrency import FirebaseFunctions
import Foundation
import os

/// 이메일 인증(이슈 #225): 서버 함수 `sendEmailCode`·`confirmEmailCode`(asia-northeast3)와
/// 서울 DB `memberVerifications/{uid}`(본인 읽기만). Android `FirebaseEmailVerifier`와 같다.
struct FirebaseEmailVerifier: EmailVerifier {
    private static let region = "asia-northeast3"

    func sendCode(to email: String) async throws {
        _ = try await call("sendEmailCode", ["email": email])
    }

    func confirm(code: String) async throws -> EmailVerification {
        let result = try await call("confirmEmailCode", ["code": code])
        guard let email = result.email, let affiliation = result.affiliation.flatMap(EmailVerification.Affiliation.init(rawValue:))
        else { throw EmailVerificationError.network }
        return EmailVerification(email: email, affiliation: affiliation)
    }

    func current() async throws -> EmailVerification? {
        guard let uid = Auth.auth().currentUser?.uid else { return nil }
        let snapshot = try await MemberDatabase.firestore.document("memberVerifications/\(uid)").getDocument()
        return snapshot.data().flatMap(EmailVerification.init(fields:))
    }

    /// 응답에서 쓰는 값만 꺼내 넘긴다(콜백 밖으로는 Sendable 값만).
    private struct Reply: Sendable {
        let email: String?
        let affiliation: String?
    }

    private func call(_ name: String, _ data: [String: String]) async throws -> Reply {
        try await withCheckedThrowingContinuation { continuation in
            Functions.functions(region: Self.region).httpsCallable(name).call(data) { result, error in
                if let error {
                    continuation.resume(throwing: Self.mapped(error))
                } else {
                    let body = result?.data as? [String: Any]
                    continuation.resume(returning: Reply(email: body?["email"] as? String,
                                                         affiliation: body?["affiliation"] as? String))
                }
            }
        }
    }

    /// 서버 오류(HttpsError)의 메시지 키를 앱 오류로. 모르는 오류는 인터넷 연결 안내.
    private static func mapped(_ error: any Error) -> EmailVerificationError {
        let nsError = error as NSError
        guard nsError.domain == FunctionsErrorDomain else { return .network }
        let details = nsError.userInfo[FunctionsErrorDetailsKey] as? [String: Any]
        let violations = details?["violations"] as? [[String: Any]]
        let left = (violations?.first?["attemptsLeft"] as? NSNumber)?.intValue
        return EmailVerificationError(messageKey: nsError.localizedDescription, attemptsLeft: left) ?? .network
    }
}

/// 사용 기록을 서울 DB `activityEvents`에 덧붙인다. 서버 응답을 기다리지 않는다.
enum FirestoreActivityWriter {
    private static let logger = Logger(subsystem: "kr.co.dfet.coach", category: "activity")

    @MainActor
    static func write(_ fields: [String: Any]) {
        var data = fields
        data["at"] = FieldValue.serverTimestamp()
        _ = MemberDatabase.firestore.collection("activityEvents").addDocument(data: data) { error in
            if let error { logger.error("activity write failed: \(error.localizedDescription, privacy: .public)") }
        }
    }
}
