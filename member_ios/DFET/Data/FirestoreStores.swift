@preconcurrency import FirebaseFirestore
import Foundation
import os

/// 새 앱 회원 데이터가 있는 Firestore 데이터베이스: 서울(asia-northeast3)의 이름 있는 DB `seoul`.
/// 기존 앱의 `(default)`(미국 nam5)는 지우지 않고 그대로 둔다(CHJ 2026-12-16). `firebase.json`, 서버 `deleteOwnAccount`,
/// Android `MemberDatabase`도 같은 이름을 쓴다(`functions/test/unit/member-database.test.js`가 확인한다).
enum MemberDatabase {
    static let id = "seoul"
    static var firestore: Firestore { Firestore.firestore(database: id) }
}

/// 회원 문서 저장소(Firestore). 경로·필드는 `contracts/snack/`, 규칙 테스트는 `functions/test/rules/snack_member.rules.test.js`.
struct FirestoreProfileStore: ProfileStore {
    private var db: Firestore { MemberDatabase.firestore }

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

    /// 가입 때 남긴 동의 시각(`agreedAt`)은 그대로 둔다. 뺀 선택 정보(출생 연도·소속·선택 동의 버전)는 필드를 지운다.
    func updateProfile(_ profile: MemberProfile, uid: String) async throws {
        var fields = profile.fields
        for key in ["birthYear", "affiliation", "optionalInfoVersion"] where fields[key] == nil {
            fields[key] = FieldValue.delete()
        }
        fields["updatedAt"] = FieldValue.serverTimestamp()
        try await db.document("users/\(uid)/snack/profile").setData(fields, merge: true)
    }

    /// 기록은 많을 수 있어 400개씩 나눠 지운다(한 번에 묶어 쓸 수 있는 문서는 500개까지).
    /// `users/{uid}`는 규칙상 본인이 지울 수 없어서, 고칠 수 있는 이메일·이름·사진·로그인 수단 필드만 지운다.
    func deleteMemberData(uid: String) async throws {
        let user = db.document("users/\(uid)")
        let logs = try await user.collection("snackLogs").getDocuments(source: .server).documents
        for start in stride(from: 0, to: logs.count, by: 400) {
            let batch = db.batch()
            logs[start..<min(start + 400, logs.count)].forEach { batch.deleteDocument($0.reference) }
            try await batch.commit()
        }
        let batch = db.batch()
        batch.deleteDocument(user.collection("snack").document("profile"))
        batch.deleteDocument(user.collection("snack").document("favorites"))
        batch.updateData(["email": FieldValue.delete(), "displayName": FieldValue.delete(),
                          "photoURL": FieldValue.delete(), "provider": FieldValue.delete()], forDocument: user)
        try await batch.commit()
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
    let sessionCatalog: [SnackSession]
    let program: SnackProgram
    let settings: any AlarmSettingsStore
    let currentUID: @Sendable () -> String?

    init(catalog: [Exercise] = ExerciseCatalog.bundled, sessions: [SnackSession] = SessionCatalog.bundled,
         program: SnackProgram = SnackProgram.bundled,
         settings: any AlarmSettingsStore, currentUID: @escaping @Sendable () -> String?) {
        self.catalog = catalog
        self.sessionCatalog = sessions
        self.program = program
        self.settings = settings
        self.currentUID = currentUID
    }

    func plans(dateKey: String) async throws -> [SlotPlan] {
        SnackSchedule.plans(dateKey: dateKey, program: program, settings: settings.load(), catalog: catalog, sessions: sessionCatalog)
    }

    func logs(dateKey: String) async throws -> [SnackLog] {
        let snapshot = try await userDocument().collection("snackLogs")
            .whereField("date", isEqualTo: dateKey)
            .getDocuments()
        return snapshot.documents.compactMap { SnackLog(fields: $0.data(), documentID: $0.documentID) }
    }

    func logs(from: String, to: String) async throws -> [SnackLog] {
        let snapshot = try await userDocument().collection("snackLogs")
            .whereField("date", isGreaterThanOrEqualTo: from)
            .whereField("date", isLessThanOrEqualTo: to)
            .getDocuments()
        return snapshot.documents.compactMap { SnackLog(fields: $0.data(), documentID: $0.documentID) }
    }

    func exercises() async throws -> [Exercise] { catalog }

    func sessions() async throws -> [SnackSession] { sessionCatalog }

    func save(_ log: SnackLog) async throws {
        var fields = log.fields
        fields["savedAt"] = FieldValue.serverTimestamp()
        let logs = try userDocument().collection("snackLogs")
        let ref = log.documentID.map { logs.document($0) } ?? logs.document()
        ref.setData(fields) { error in
            if let error { Self.logger.error("snack log write failed: \(error.localizedDescription, privacy: .public)") }
        }
    }

    /// `feeling` 필드만 고친다(`savedAt` 등 나머지는 그대로).
    func setFeeling(_ feeling: Feeling, for log: SnackLog) async throws {
        guard let id = log.documentID else { return }
        try userDocument().collection("snackLogs").document(id).updateData(["feeling": feeling.rawValue]) { error in
            if let error { Self.logger.error("feeling write failed: \(error.localizedDescription, privacy: .public)") }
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
        return MemberDatabase.firestore.collection("users").document(uid)
    }
}
