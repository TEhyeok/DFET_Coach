package kr.co.dfet.coach.domain

/** 로그인 수단. [key]는 iOS·Firestore(`users/{uid}.provider`)와 같은 저장 값이다. */
enum class SignInProvider(val key: String) {
    GOOGLE("google"),
    APPLE("apple"),
    KAKAO("kakao"),
    NAVER("naver");

    companion object {
        /** Firebase 로그인 기록의 providerId("google.com")에서 찾는다. 카카오·네이버는 PR 5에서 붙인다. */
        fun fromFirebaseProviderId(id: String): SignInProvider? = when (id) {
            "google.com" -> GOOGLE
            "apple.com" -> APPLE
            else -> null
        }
    }
}

/** 로그인한 사람. Firebase 사용자에서 필요한 값만 옮긴다. */
data class AuthUser(val uid: String, val email: String?, val displayName: String?, val provider: SignInProvider?)

/** 로그인 방법. Android에서는 두 방법 모두 로그인 서비스가 화면을 띄운다(Apple은 웹 로그인). */
enum class SignInRequest(val provider: SignInProvider) {
    GOOGLE(SignInProvider.GOOGLE),
    APPLE(SignInProvider.APPLE),
}

/** 로그인 실패 종류. [CANCELLED]는 이용자가 창을 닫은 것이라 안내하지 않는다. */
class SignInException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { CANCELLED, UNAVAILABLE, MISSING_TOKEN }
}

/** 로그인 서비스. 앱에서는 Firebase, 미리보기·테스트에서는 가짜. */
interface AuthService {
    /** 앱을 열 때 남아 있는 로그인. 없으면 null. */
    val currentUser: AuthUser?
    suspend fun signIn(request: SignInRequest): AuthUser
    suspend fun signOut()

    /** 회원 탈퇴 전 확인. Apple 계정만 토큰 철회용 Apple 확인 창을 띄운다(Google은 아무것도 안 한다). 창을 닫으면 [SignInException.Reason.CANCELLED]. */
    suspend fun reauthenticate()

    /** 서버에서 로그인 계정과 남은 회원 문서를 지운다. Apple 로그인이면 Apple 토큰도 철회한다. [reauthenticate] 바로 뒤에 부른다. */
    suspend fun deleteCurrentUser()
}

/** 회원 문서 저장소. 앱에서는 Firestore, 미리보기·테스트에서는 메모리. */
interface ProfileStore {
    /** `users/{uid}/snack/profile`. 아직 가입 정보를 안 냈으면 null. */
    suspend fun profile(uid: String): MemberProfile?

    /** `users/{uid}`가 없으면 기존 앱과 같은 필드로 만들고, 있으면 `lastLoginAt`만 고친다. */
    suspend fun recordSignIn(user: AuthUser)
    suspend fun saveProfile(profile: MemberProfile, uid: String)

    /** 내 정보에서 고친 가입 정보. 동의 시각(`agreedAt`)은 그대로 두고, 뺀 선택 정보는 필드를 지운다. */
    suspend fun updateProfile(profile: MemberProfile, uid: String)

    /**
     * 회원 탈퇴: 스낵 기록·가입 정보·즐겨찾기를 지우고, `users/{uid}`의 이메일·이름·로그인 수단을 지운다.
     * `users/{uid}` 문서 자체는 보안 규칙상 관리자만 지울 수 있어, 이어서 [AuthService.deleteCurrentUser]가 서버에서 지운다.
     */
    suspend fun deleteMemberData(uid: String)
}

/** 학생 / 교직원 / 기타. */
enum class Affiliation(val key: String, val label: String) {
    STUDENT("student", "학생"),
    STAFF("staff", "교직원"),
    OTHER("other", "기타");

    companion object {
        fun fromKey(key: String?): Affiliation? = entries.firstOrNull { it.key == key }
    }
}

/** 동의한 문서 버전. `contracts/snack/fixtures/consent.json`의 버전과 같아야 한다(테스트가 확인한다). */
object ConsentVersion {
    const val TERMS = "draft-5"
    const val PRIVACY = "draft-5"
    const val OPTIONAL_INFO = "draft-2"
}

/** 웹에 공개한 개인정보 처리방침 전문. 내 정보 > 약관과 개인정보에서 연다. iOS `PolicyLinks`와 같다. */
object PolicyLinks {
    const val PRIVACY_POLICY = "https://special-trade-ee1.notion.site/D-FET-3-4382598f9d7881ef9995d831e04bc7e1"
}

/** 가입 정보. Firestore `users/{uid}/snack/profile`, 형식은 `contracts/snack/profile.schema.json`. */
data class MemberProfile(
    val name: String,
    val birthYear: Int? = null,
    val affiliation: Affiliation? = null,
    val termsVersion: String = ConsentVersion.TERMS,
    val privacyVersion: String = ConsentVersion.PRIVACY,
    /** 출생 연도·소속 수집·이용(선택)에 동의한 문서 버전. 동의하지 않았으면 null이고, 출생 연도·소속도 없다. */
    val optionalInfoVersion: String? = null,
    /** 가입할 때 운동 알림 받기를 골랐는지. 실제 알림 설정은 기기마다 따로 있다. */
    val alarmOptIn: Boolean,
) {
    /** 내 정보 카드의 한 줄: "학생 · 2004년생". 둘 다 안 골랐으면 null. iOS `MemberProfile.summary`와 같다. */
    val summary: String?
        get() = listOfNotNull(affiliation?.label, birthYear?.let { "${it}년생" })
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" · ")
}

/** 내 정보 > 정보 고치기. 이름, 출생 연도·소속 선택 동의와 값. iOS `ProfileDraft`와 같다. */
data class ProfileDraft(
    val name: String,
    val agreedOptionalInfo: Boolean,
    val birthYear: Int?,
    val affiliation: Affiliation?,
) {
    constructor(profile: MemberProfile) : this(
        name = profile.name,
        agreedOptionalInfo = profile.optionalInfoVersion != null,
        birthYear = profile.birthYear,
        affiliation = profile.affiliation,
    )

    /**
     * 저장할 가입 정보. 이름이 비었거나 너무 길면 null.
     * - 선택 동의를 끄면 출생 연도·소속과 동의 버전을 지운다(동의 철회).
     * - 이미 동의했던 사람은 그때 버전을 그대로 두고, 새로 동의하면 지금 버전을 남긴다.
     * - 이용약관·개인정보(필수) 버전과 가입 때 고른 알림 값은 바꾸지 않는다.
     */
    fun profile(original: MemberProfile): MemberProfile? {
        val name = OnboardingRules.normalizedName(name) ?: return null
        return if (agreedOptionalInfo) {
            original.copy(
                name = name,
                birthYear = birthYear,
                affiliation = affiliation,
                optionalInfoVersion = original.optionalInfoVersion ?: ConsentVersion.OPTIONAL_INFO,
            )
        } else {
            original.copy(name = name, birthYear = null, affiliation = null, optionalInfoVersion = null)
        }
    }
}

/** 기본 정보 입력 규칙. iOS `OnboardingRules`와 같다. */
object OnboardingRules {
    const val NAME_MAX_LENGTH = 20
    const val OLDEST_BIRTH_YEAR = 1940

    /** 가장 늦은 출생 연도는 올해에서 이만큼 뺀 해. */
    const val YOUNGEST_AGE = 14

    /** 앞뒤 공백을 뺀 이름. 비었거나 20자를 넘으면 null. */
    fun normalizedName(raw: String): String? {
        val name = raw.trim()
        return if (name.isEmpty() || name.codePointCount(0, name.length) > NAME_MAX_LENGTH) null else name
    }

    /** 고를 수 있는 출생 연도. 최근 연도부터. */
    fun birthYears(currentYear: Int): List<Int> = ((currentYear - YOUNGEST_AGE) downTo OLDEST_BIRTH_YEAR).toList()

    /** 로그인 이름을 이름 칸에 미리 넣는다. 너무 길면 넣지 않는다. */
    fun suggestedName(displayName: String?): String = normalizedName(displayName.orEmpty()).orEmpty()
}

/** 미리보기·테스트용 회원 문서 저장소. */
class InMemoryProfileStore(initial: Map<String, MemberProfile> = emptyMap()) : ProfileStore {
    val profiles = initial.toMutableMap()
    val signIns = mutableListOf<String>()
    val deletedMembers = mutableListOf<String>()

    /** 다음 호출부터 이 오류를 던진다(null이면 멈춘다). */
    var failure: Exception? = null

    override suspend fun profile(uid: String): MemberProfile? {
        failure?.let { throw it }
        return profiles[uid]
    }

    override suspend fun recordSignIn(user: AuthUser) {
        failure?.let { throw it }
        signIns += user.uid
    }

    override suspend fun saveProfile(profile: MemberProfile, uid: String) {
        failure?.let { throw it }
        profiles[uid] = profile
    }

    override suspend fun updateProfile(profile: MemberProfile, uid: String) {
        failure?.let { throw it }
        profiles[uid] = profile
    }

    override suspend fun deleteMemberData(uid: String) {
        failure?.let { throw it }
        profiles.remove(uid)
        deletedMembers += uid
    }
}
