package kr.co.dfet.coach.domain

/**
 * Firestore 문서와 앱 모델 사이의 값 변환. Firebase를 부르지 않아 테스트에서 공유 예시
 * (`contracts/snack/fixtures/profile.json`, `logs.json`)와 바로 비교한다. 서버 시각 필드는 저장소가 붙인다.
 * iOS `FirestoreFields.swift`와 같은 키·값을 만든다. 고르지 않은 값은 필드를 뺀다.
 */
object FirestoreFields {
    const val SCHEMA_VERSION = 1

    fun profile(profile: MemberProfile): Map<String, Any> = buildMap {
        put("schemaVersion", SCHEMA_VERSION)
        put("name", profile.name)
        profile.birthYear?.let { put("birthYear", it) }
        profile.affiliation?.let { put("affiliation", it.key) }
        put("termsVersion", profile.termsVersion)
        put("privacyVersion", profile.privacyVersion)
        profile.optionalInfoVersion?.let { put("optionalInfoVersion", it) }
        put("alarmOptIn", profile.alarmOptIn)
    }

    fun profileFrom(fields: Map<String, Any?>): MemberProfile? {
        val name = fields["name"] as? String ?: return null
        val terms = fields["termsVersion"] as? String ?: return null
        val privacy = fields["privacyVersion"] as? String ?: return null
        return MemberProfile(
            name = name,
            birthYear = (fields["birthYear"] as? Number)?.toInt(),
            affiliation = Affiliation.fromKey(fields["affiliation"] as? String),
            termsVersion = terms,
            privacyVersion = privacy,
            optionalInfoVersion = fields["optionalInfoVersion"] as? String,
            alarmOptIn = fields["alarmOptIn"] as? Boolean ?: false,
        )
    }

    fun log(log: SnackLog): Map<String, Any> = buildMap {
        put("schemaVersion", SCHEMA_VERSION)
        put("date", log.date)
        log.slot?.let { put("slot", it.key) }
        log.sessionId?.let { put("sessionId", it) }
        log.exerciseId?.let { put("exerciseId", it) }
        put("completed", log.completed)
        log.feeling?.let { put("feeling", it.key) }
        put("source", log.source.key)
        log.onTime?.let { put("onTime", it) }
    }

    /** [documentId]는 읽어 온 문서의 ID. 시간대 없는 기록은 이 값을 [SnackLog.entryId]로 남겨 느낌을 같은 문서에 고쳐 쓴다. */
    fun logFrom(fields: Map<String, Any?>, documentId: String? = null): SnackLog? {
        val date = fields["date"] as? String ?: return null
        val completed = fields["completed"] as? Boolean ?: return null
        val slot = SnackSlot.fromKey(fields["slot"] as? String)
        return SnackLog(
            date = date,
            slot = slot,
            sessionId = fields["sessionId"] as? String,
            exerciseId = fields["exerciseId"] as? String,
            completed = completed,
            feeling = Feeling.entries.firstOrNull { it.key == fields["feeling"] },
            source = SnackLog.Source.fromKey(fields["source"] as? String) ?: SnackLog.Source.TODAY,
            entryId = if (slot == null) documentId else null,
            onTime = fields["onTime"] as? Boolean,
        )
    }

    /**
     * 처음 로그인할 때 만드는 `users/{uid}`. 기존 Flutter 앱(UserProfile.toMap)과 같은 키에 `isAdmin`·`isTrainer`를 더한다:
     * 지금 create 규칙이 네 권한 필드를 바로 읽어서, 하나라도 없으면 평가 오류로 거부한다.
     */
    fun newUser(user: AuthUser, nowMillis: Long): Map<String, Any> = buildMap {
        user.provider?.let { put("provider", it.key) }
        user.email?.let { put("email", it) }
        user.displayName?.let { put("displayName", it) }
        put("createdAt", nowMillis)
        put("lastLoginAt", nowMillis)
        put("role", "user")
        put("isAdmin", false)
        put("isTrainer", false)
        put("isApproved", false)
        put("isPremium", false)
    }

    fun signIn(nowMillis: Long): Map<String, Any> = mapOf("lastLoginAt" to nowMillis)
}
