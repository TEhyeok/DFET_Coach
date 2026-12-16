import Foundation

// Firestore 문서와 앱 모델 사이의 값 변환. Firebase를 부르지 않아 테스트에서 공유 예시
// (`contracts/snack/fixtures/profile.json`, `logs.json`)와 바로 비교한다. 서버 시각 필드는 저장소가 붙인다.
// Android `FirestoreFields.kt`와 같은 키·값을 만든다.

extension MemberProfile {
    static let schemaVersion = 1

    /// 고르지 않은 값은 필드를 뺀다.
    var fields: [String: Any] {
        var fields: [String: Any] = [
            "schemaVersion": Self.schemaVersion,
            "name": name,
            "termsVersion": termsVersion,
            "privacyVersion": privacyVersion,
            "alarmOptIn": alarmOptIn,
        ]
        if let birthYear { fields["birthYear"] = birthYear }
        if let affiliation { fields["affiliation"] = affiliation.rawValue }
        if let optionalInfoVersion { fields["optionalInfoVersion"] = optionalInfoVersion }
        return fields
    }

    init?(fields: [String: Any]) {
        guard let name = fields["name"] as? String,
              let termsVersion = fields["termsVersion"] as? String,
              let privacyVersion = fields["privacyVersion"] as? String else { return nil }
        self.init(
            name: name,
            birthYear: (fields["birthYear"] as? NSNumber)?.intValue,
            affiliation: (fields["affiliation"] as? String).flatMap(Affiliation.init(rawValue:)),
            termsVersion: termsVersion,
            privacyVersion: privacyVersion,
            optionalInfoVersion: fields["optionalInfoVersion"] as? String,
            alarmOptIn: fields["alarmOptIn"] as? Bool ?? false
        )
    }
}

extension SnackLog {
    static let schemaVersion = 1

    /// 시간대 기록은 `{date}_{slot}`이라 같은 날 같은 시간대를 덮어쓴다. 운동 목록 기록은 앱이 만든 `entryID`.
    var documentID: String? { slot.map { "\(date)_\($0.rawValue)" } ?? entryID }

    var fields: [String: Any] {
        var fields: [String: Any] = [
            "schemaVersion": Self.schemaVersion,
            "date": date,
            "completed": completed,
            "source": source.rawValue,
        ]
        if let slot { fields["slot"] = slot.rawValue }
        if let sessionID { fields["sessionId"] = sessionID }
        if let exerciseID { fields["exerciseId"] = exerciseID }
        if let feeling { fields["feeling"] = feeling.rawValue }
        if let onTime { fields["onTime"] = onTime }
        return fields
    }

    /// `documentID`는 읽어 온 문서의 ID. 시간대 없는 기록은 이 값을 `entryID`로 남겨 느낌을 같은 문서에 고쳐 쓴다.
    init?(fields: [String: Any], documentID: String? = nil) {
        guard let date = fields["date"] as? String,
              let completed = fields["completed"] as? Bool else { return nil }
        let slot = (fields["slot"] as? String).flatMap(SnackSlot.init(rawValue:))
        self.init(
            date: date,
            slot: slot,
            sessionID: fields["sessionId"] as? String,
            exerciseID: fields["exerciseId"] as? String,
            completed: completed,
            feeling: (fields["feeling"] as? String).flatMap(Feeling.init(rawValue:)),
            source: (fields["source"] as? String).flatMap(SnackLog.Source.init(rawValue:)) ?? .today,
            entryID: slot == nil ? documentID : nil,
            onTime: fields["onTime"] as? Bool
        )
    }
}

/// 처음 로그인할 때 만드는 `users/{uid}`. 기존 Flutter 앱(UserProfile.toMap)과 같은 키에 `isAdmin`·`isTrainer`를 더한다:
/// 지금 create 규칙이 네 권한 필드를 바로 읽어서, 하나라도 없으면 평가 오류로 거부한다.
enum LegacyUserDocument {
    static func newUser(_ user: AuthUser, nowMillis: Int64) -> [String: Any] {
        var fields: [String: Any] = [
            "createdAt": nowMillis,
            "lastLoginAt": nowMillis,
            "role": "user",
            "isAdmin": false,
            "isTrainer": false,
            "isApproved": false,
            "isPremium": false,
        ]
        if let provider = user.provider { fields["provider"] = provider.rawValue }
        if let email = user.email { fields["email"] = email }
        if let displayName = user.displayName { fields["displayName"] = displayName }
        return fields
    }

    static func signIn(nowMillis: Int64) -> [String: Any] { ["lastLoginAt": nowMillis] }

    static func millis(_ date: Date) -> Int64 { Int64((date.timeIntervalSince1970 * 1000).rounded()) }
}
