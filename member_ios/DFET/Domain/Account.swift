import Foundation

/// 로그인 수단. 저장 값은 Android·Firestore(`users/{uid}.provider`)와 같다.
enum SignInProvider: String, Sendable, CaseIterable {
    case google, apple, kakao, naver

    /// Firebase 로그인 기록의 providerID("google.com")에서 찾는다. 카카오·네이버는 PR 5에서 붙인다.
    init?(firebaseProviderID: String) {
        switch firebaseProviderID {
        case "google.com": self = .google
        case "apple.com": self = .apple
        default: return nil
        }
    }
}

/// 로그인한 사람. Firebase 사용자에서 필요한 값만 옮긴다.
struct AuthUser: Sendable, Equatable {
    let uid: String
    let email: String?
    let displayName: String?
    let provider: SignInProvider?
}

/// 로그인 방법별 요청. Apple은 버튼이 받아 온 토큰을 넘기고, Google은 로그인 서비스가 화면을 띄운다.
enum SignInRequest: Sendable {
    case google
    case apple(idToken: String, rawNonce: String, fullName: PersonNameComponents?)

    var provider: SignInProvider {
        switch self {
        case .google: .google
        case .apple: .apple
        }
    }
}

enum SignInError: Error, Equatable {
    /// 이용자가 창을 닫았다. 안내 없이 로그인 화면에 머문다.
    case cancelled
    /// 이 빌드에 그 로그인 설정이 없다(설정 파일·URL 스킴).
    case unavailable
    case missingToken
}

/// 로그인 창은 화면 위에 떠야 해서 메인 액터에서 다룬다.
@MainActor
protocol AuthService: AnyObject, Sendable {
    /// 앱을 열 때 남아 있는 로그인. 없으면 nil.
    var currentUser: AuthUser? { get }
    func signIn(_ request: SignInRequest) async throws -> AuthUser
    func signOut() throws
    /// 회원 탈퇴 전 확인. Apple 계정만 토큰 철회용 Apple 확인 창을 띄운다(Google은 아무것도 안 한다). 창을 닫으면 `SignInError.cancelled`.
    func reauthenticate() async throws
    /// 서버에서 로그인 계정과 남은 회원 문서를 지운다. Apple 로그인이면 Apple 토큰도 철회한다. `reauthenticate` 바로 뒤에 부른다.
    func deleteCurrentUser() async throws
}

/// 회원 문서 저장소. 앱에서는 Firestore, 미리보기·테스트에서는 메모리.
protocol ProfileStore: Sendable {
    /// `users/{uid}/snack/profile`. 아직 가입 정보를 안 냈으면 nil.
    func profile(uid: String) async throws -> MemberProfile?
    /// `users/{uid}`가 없으면 기존 앱과 같은 필드로 만들고, 있으면 `lastLoginAt`만 고친다.
    func recordSignIn(_ user: AuthUser) async throws
    func saveProfile(_ profile: MemberProfile, uid: String) async throws
    /// 내 정보에서 고친 가입 정보. 동의 시각(`agreedAt`)은 그대로 두고, 뺀 선택 정보는 필드를 지운다.
    func updateProfile(_ profile: MemberProfile, uid: String) async throws
    /// 회원 탈퇴: 스낵 기록·가입 정보·즐겨찾기를 지우고, `users/{uid}`의 이메일·이름·로그인 수단을 지운다.
    /// `users/{uid}` 문서 자체는 보안 규칙상 관리자만 지울 수 있어, 이어서 `AuthService.deleteCurrentUser`가 서버에서 지운다.
    func deleteMemberData(uid: String) async throws
}

/// 학생 / 교직원 / 기타.
enum Affiliation: String, Codable, Sendable, CaseIterable, Identifiable {
    case student, staff, other

    var id: String { rawValue }

    var label: String {
        switch self {
        case .student: "학생"
        case .staff: "교직원"
        case .other: "기타"
        }
    }
}

/// 동의한 문서 버전. `contracts/snack/fixtures/consent.json`의 버전과 같아야 한다(테스트가 확인한다).
enum ConsentVersion {
    static let terms = "draft-5"
    static let privacy = "draft-5"
    static let optionalInfo = "draft-2"
}

/// 웹에 공개한 개인정보 처리방침 전문. 내 정보 > 약관과 개인정보에서 연다. Android `PolicyLinks`와 같다.
enum PolicyLinks {
    static let privacyPolicy = URL(string: "https://special-trade-ee1.notion.site/D-FET-3-4382598f9d7881ef9995d831e04bc7e1")!
}

/// 가입 정보. Firestore `users/{uid}/snack/profile`, 형식은 `contracts/snack/profile.schema.json`.
struct MemberProfile: Sendable, Equatable {
    var name: String
    var birthYear: Int?
    var affiliation: Affiliation?
    var termsVersion: String = ConsentVersion.terms
    var privacyVersion: String = ConsentVersion.privacy
    /// 출생 연도·소속 수집·이용(선택)에 동의한 문서 버전. 동의하지 않았으면 nil이고, 출생 연도·소속도 없다.
    var optionalInfoVersion: String? = nil
    /// 가입할 때 운동 알림 받기를 골랐는지. 실제 알림 설정은 기기마다 따로 있다.
    var alarmOptIn: Bool

    /// 내 정보 카드의 한 줄: "학생 · 2004년생". 둘 다 안 골랐으면 nil.
    var summary: String? {
        let parts = [affiliation?.label, birthYear.map { "\($0)년생" }].compactMap { $0 }
        return parts.isEmpty ? nil : parts.joined(separator: " · ")
    }
}

/// 내 정보 > 정보 고치기. 이름, 출생 연도·소속 선택 동의와 값. Android `ProfileDraft`와 같다.
struct ProfileDraft: Equatable, Sendable {
    var name: String
    var agreedOptionalInfo: Bool
    var birthYear: Int?
    var affiliation: Affiliation?

    init(_ profile: MemberProfile) {
        name = profile.name
        agreedOptionalInfo = profile.optionalInfoVersion != nil
        birthYear = profile.birthYear
        affiliation = profile.affiliation
    }

    /// 저장할 가입 정보. 이름이 비었거나 너무 길면 nil.
    /// - 선택 동의를 끄면 출생 연도·소속과 동의 버전을 지운다(동의 철회).
    /// - 이미 동의했던 사람은 그때 버전을 그대로 두고, 새로 동의하면 지금 버전을 남긴다.
    /// - 이용약관·개인정보(필수) 버전과 가입 때 고른 알림 값은 바꾸지 않는다.
    func profile(from original: MemberProfile) -> MemberProfile? {
        guard let name = OnboardingRules.normalizedName(name) else { return nil }
        var profile = original
        profile.name = name
        if agreedOptionalInfo {
            profile.birthYear = birthYear
            profile.affiliation = affiliation
            profile.optionalInfoVersion = original.optionalInfoVersion ?? ConsentVersion.optionalInfo
        } else {
            profile.birthYear = nil
            profile.affiliation = nil
            profile.optionalInfoVersion = nil
        }
        return profile
    }
}

/// 기본 정보 입력 규칙. Android `OnboardingRules`와 같다.
enum OnboardingRules {
    static let nameMaxLength = 20
    static let oldestBirthYear = 1940
    /// 가장 늦은 출생 연도는 올해에서 이만큼 뺀 해.
    static let youngestAge = 14

    /// 앞뒤 공백을 뺀 이름. 비었거나 20자를 넘으면 nil.
    static func normalizedName(_ raw: String) -> String? {
        let name = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !name.isEmpty, name.count <= nameMaxLength else { return nil }
        return name
    }

    /// 고를 수 있는 출생 연도. 최근 연도부터.
    static func birthYears(currentYear: Int) -> [Int] {
        Array((oldestBirthYear...(currentYear - youngestAge)).reversed())
    }

    /// 로그인 이름을 이름 칸에 미리 넣는다. 너무 길면 넣지 않는다.
    static func suggestedName(_ displayName: String?) -> String {
        normalizedName(displayName ?? "") ?? ""
    }
}

/// 미리보기·테스트용 회원 문서 저장소.
actor InMemoryProfileStore: ProfileStore {
    private(set) var profiles: [String: MemberProfile]
    private(set) var signIns: [String] = []
    private(set) var deletedMembers: [String] = []
    private var failure: (any Error)?

    init(profiles: [String: MemberProfile] = [:]) { self.profiles = profiles }

    /// 다음 호출부터 이 오류를 던진다(nil이면 멈춘다).
    func failNext(_ error: (any Error)?) { failure = error }

    func profile(uid: String) async throws -> MemberProfile? {
        if let failure { throw failure }
        return profiles[uid]
    }

    func recordSignIn(_ user: AuthUser) async throws {
        if let failure { throw failure }
        signIns.append(user.uid)
    }

    func saveProfile(_ profile: MemberProfile, uid: String) async throws {
        if let failure { throw failure }
        profiles[uid] = profile
    }

    func updateProfile(_ profile: MemberProfile, uid: String) async throws {
        if let failure { throw failure }
        profiles[uid] = profile
    }

    func deleteMemberData(uid: String) async throws {
        if let failure { throw failure }
        profiles[uid] = nil
        deletedMembers.append(uid)
    }
}
