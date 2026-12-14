@preconcurrency import FirebaseFirestore
import Foundation
import os

/// 회원 문서 저장소(Firestore). 경로·필드는 `contracts/snack/`, 규칙 테스트는 `functions/test/rules/snack_member.rules.test.js`.
struct FirestoreProfileStore: ProfileStore {
    private var db: Firestore { Firestore.firestore() }

    func profile(uid: String) async throws -> MemberProfile? {
        let snapshot = try await db.document("users/\(uid)/snack/profile").getDocument()
        return snapshot.data().flatMap(MemberProfile.init(fields:))
    }

    func recordSignIn(_ user: AuthUser) async throws {
        let ref = db.document("users/\(user.uid)")
        let now = LegacyUserDocument.millis(Date())
        // 서버에서 읽는다: 캐시만 보고 '없음'으로 판단해 새로 만들지 않도록.
        let snapshot = try await ref.getDocument(source: .server)
        if snapshot.exists {
            try await ref.updateData(LegacyUserDocument.signIn(nowMillis: now))
        } else {
            try await ref.setData(LegacyUserDocument.newUser(user, nowMillis: now))
        }
    }

    func saveProfile(_ profile: MemberProfile, uid: String) async throws {
        var fields = profile.fields
        fields["agreedAt"] = FieldValue.serverTimestamp()
        try await db.document("users/\(uid)/snack/profile").setData(fields)
    }
}

enum SnackDataError: Error {
    case signedOut
}

/// 로그인한 회원의 기록·즐겨찾기(Firestore `users/{uid}/snackLogs`, `users/{uid}/snack/favorites`).
/// 운동·스낵·편성은 아직 번들 데이터다(관리자 웹에서 올리는 건 PR 7).
/// 쓰기는 서버 응답을 기다리지 않는다: Firestore가 기기에 먼저 남기고 연결되면 올리므로, 인터넷이 없어도 화면이 멈추지 않는다.
struct FirestoreSnackRepository: SnackRepository {
    private static let logger = Logger(subsystem: "kr.co.dfet.coach", category: "snack-data")

    let catalog: [Exercise]
    let sessions: [SnackSession]
    let program: SnackProgram
    let settings: any AlarmSettingsStore
    let currentUID: @Sendable () -> String?

    init(catalog: [Exercise] = ExerciseCatalog.bundled, sessions: [SnackSession] = SessionCatalog.bundled,
         program: SnackProgram = SnackProgram.bundled,
         settings: any AlarmSettingsStore, currentUID: @escaping @Sendable () -> String?) {
        self.catalog = catalog
        self.sessions = sessions
        self.program = program
        self.settings = settings
        self.currentUID = currentUID
    }

    func plans(dateKey: String) async throws -> [SlotPlan] {
        SnackSchedule.plans(dateKey: dateKey, program: program, settings: settings.load(), catalog: catalog, sessions: sessions)
    }

    func logs(dateKey: String) async throws -> [SnackLog] {
        let snapshot = try await userDocument().collection("snackLogs")
            .whereField("date", isEqualTo: dateKey)
            .getDocuments()
        return snapshot.documents.compactMap { SnackLog(fields: $0.data()) }
    }

    func logs(from: String, to: String) async throws -> [SnackLog] {
        let snapshot = try await userDocument().collection("snackLogs")
            .whereField("date", isGreaterThanOrEqualTo: from)
            .whereField("date", isLessThanOrEqualTo: to)
            .getDocuments()
        return snapshot.documents.compactMap { SnackLog(fields: $0.data()) }
    }

    func exercises() async throws -> [Exercise] { catalog }

    func save(_ log: SnackLog) async throws {
        var fields = log.fields
        fields["savedAt"] = FieldValue.serverTimestamp()
        let logs = try userDocument().collection("snackLogs")
        let ref = log.documentID.map { logs.document($0) } ?? logs.document()
        ref.setData(fields) { error in
            if let error { Self.logger.error("snack log write failed: \(error.localizedDescription, privacy: .public)") }
        }
    }

    func favoriteIDs() async throws -> Set<String> {
        let snapshot = try await userDocument().collection("snack").document("favorites").getDocument()
        return Set(snapshot.data()?["exerciseIds"] as? [String] ?? [])
    }

    func setFavorite(_ exerciseID: String, _ isFavorite: Bool) async throws {
        let change = isFavorite ? FieldValue.arrayUnion([exerciseID]) : FieldValue.arrayRemove([exerciseID])
        let fields: [String: Any] = ["exerciseIds": change, "updatedAt": FieldValue.serverTimestamp()]
        try userDocument().collection("snack").document("favorites").setData(fields, merge: true) { error in
            if let error { Self.logger.error("favorite write failed: \(error.localizedDescription, privacy: .public)") }
        }
    }

    private func userDocument() throws -> DocumentReference {
        guard let uid = currentUID() else { throw SnackDataError.signedOut }
        return Firestore.firestore().collection("users").document(uid)
    }
}
