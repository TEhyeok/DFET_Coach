import XCTest
@testable import DFET

/// 테스트용 로그인. 결과를 미리 정해 두고 몇 번 불렸는지 센다.
@MainActor
final class FakeAuthService: AuthService {
    var currentUser: AuthUser?
    var nextResult: Result<AuthUser, any Error> = .success(AccountFixtures.member)
    /// 다시 로그인(탈퇴 전)의 결과. nil이면 성공.
    var reauthError: (any Error)?
    var deleteError: (any Error)?
    private(set) var signOutCount = 0
    private(set) var reauthCount = 0
    private(set) var deleteCount = 0

    init(currentUser: AuthUser? = nil) { self.currentUser = currentUser }

    func reauthenticate() async throws {
        reauthCount += 1
        if let reauthError { throw reauthError }
    }

    func deleteCurrentUser() async throws {
        if let deleteError { throw deleteError }
        deleteCount += 1
        currentUser = nil
    }

    func signIn(_ request: SignInRequest) async throws -> AuthUser {
        let user = try nextResult.get()
        currentUser = user
        return user
    }

    func signOut() throws {
        signOutCount += 1
        currentUser = nil
    }
}

enum AccountFixtures {
    static let member = AuthUser(uid: "member1", email: "member1@example.test", displayName: "테스트 회원", provider: .google)
    static let profile = MemberProfile(name: "테스트 회원", birthYear: 2004, affiliation: .student,
                                       optionalInfoVersion: ConsentVersion.optionalInfo, alarmOptIn: true)

    /// `contracts/snack/fixtures/<name>.json` (테스트 번들 리소스).
    static func json(_ name: String) throws -> Any {
        let url = try XCTUnwrap(Bundle(for: SessionModelTests.self).url(forResource: name, withExtension: "json"))
        return try JSONSerialization.jsonObject(with: Data(contentsOf: url))
    }
}

struct OfflineError: Error {}

/// 훅이 몇 번 불렸는지 센다(메인 액터에서만 바뀐다).
@MainActor
final class CallCounter {
    var count = 0
}

private actor SchedulerSpy: AlarmScheduler {
    private(set) var batches: [[AlarmRequest]] = []
    func replace(_ requests: [AlarmRequest]) async { batches.append(requests) }
}

@MainActor
final class SessionModelTests: XCTestCase {
    func testWithoutFirebaseConfigTheSessionIsMisconfigured() async {
        let session = SessionModel(auth: nil, profiles: InMemoryProfileStore())
        await session.start()
        XCTAssertEqual(session.state, .misconfigured)
    }

    func testStartRoutesBySavedSignInAndProfile() async {
        let signedOut = SessionModel(auth: FakeAuthService(), profiles: InMemoryProfileStore())
        await signedOut.start()
        XCTAssertEqual(signedOut.state, .signedOut)

        let member = AccountFixtures.member
        let noProfile = SessionModel(auth: FakeAuthService(currentUser: member), profiles: InMemoryProfileStore())
        await noProfile.start()
        XCTAssertEqual(noProfile.state, .onboarding(member))

        let store = InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile])
        let ready = SessionModel(auth: FakeAuthService(currentUser: member), profiles: store)
        await ready.start()
        XCTAssertEqual(ready.state, .ready(member, AccountFixtures.profile))
    }

    func testSignInRecordsTheUserThenOnboardingSavesProfileAndTurnsOnAlarms() async {
        let store = InMemoryProfileStore()
        let optIns = CallCounter()
        let session = SessionModel(auth: FakeAuthService(), profiles: store, onAlarmOptIn: { optIns.count += 1 })
        await session.start()
        await session.signIn(.google)
        XCTAssertEqual(session.state, .onboarding(AccountFixtures.member))
        let signIns = await store.signIns
        XCTAssertEqual(signIns, ["member1"])

        let saved = await session.completeOnboarding(AccountFixtures.profile)
        XCTAssertTrue(saved)
        XCTAssertEqual(session.state, .ready(AccountFixtures.member, AccountFixtures.profile))
        XCTAssertEqual(optIns.count, 1)
        let stored = await store.profiles["member1"]
        XCTAssertEqual(stored, AccountFixtures.profile)
    }

    func testOnboardingWithoutAlarmsDoesNotAskForThem() async {
        let optIns = CallCounter()
        let session = SessionModel(auth: FakeAuthService(currentUser: AccountFixtures.member),
                                   profiles: InMemoryProfileStore(), onAlarmOptIn: { optIns.count += 1 })
        await session.start()
        var profile = AccountFixtures.profile
        profile.alarmOptIn = false
        _ = await session.completeOnboarding(profile)
        XCTAssertEqual(optIns.count, 0)
    }

    func testCancelledSignInStaysQuiet() async {
        let auth = FakeAuthService()
        auth.nextResult = .failure(SignInError.cancelled)
        let session = SessionModel(auth: auth, profiles: InMemoryProfileStore())
        await session.start()
        await session.signIn(.google)
        XCTAssertEqual(session.state, .signedOut)
        XCTAssertNil(session.message)
    }

    func testFailedUserRecordSignsOutAndExplains() async {
        let store = InMemoryProfileStore()
        await store.failNext(OfflineError())
        let auth = FakeAuthService()
        let session = SessionModel(auth: auth, profiles: store)
        await session.start()
        await session.signIn(.google)
        XCTAssertEqual(session.state, .signedOut)
        XCTAssertEqual(auth.signOutCount, 1)
        XCTAssertNotNil(session.message)
    }

    func testOfflineProfileReadCanBeRetried() async {
        let member = AccountFixtures.member
        let store = InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile])
        await store.failNext(OfflineError())
        let session = SessionModel(auth: FakeAuthService(currentUser: member), profiles: store)
        await session.start()
        XCTAssertEqual(session.state, .offline(member))

        await store.failNext(nil)
        await session.retry()
        XCTAssertEqual(session.state, .ready(member, AccountFixtures.profile))
    }

    func testFailedProfileSaveKeepsOnboarding() async {
        let store = InMemoryProfileStore()
        let session = SessionModel(auth: FakeAuthService(currentUser: AccountFixtures.member), profiles: store)
        await session.start()
        await store.failNext(OfflineError())
        let saved = await session.completeOnboarding(AccountFixtures.profile)
        XCTAssertFalse(saved)
        XCTAssertEqual(session.state, .onboarding(AccountFixtures.member))
        XCTAssertNotNil(session.message)
    }

    func testSignOutClearsTheDevice() async {
        let member = AccountFixtures.member
        let auth = FakeAuthService(currentUser: member)
        let cleared = CallCounter()
        let session = SessionModel(auth: auth, profiles: InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile]),
                                   onSignedOut: { cleared.count += 1 })
        await session.start()
        await session.signOut()
        XCTAssertEqual(session.state, .signedOut)
        XCTAssertEqual(auth.signOutCount, 1)
        XCTAssertEqual(cleared.count, 1)
    }

    func testProfileEditSavesAndShowsTheNewProfile() async {
        let member = AccountFixtures.member
        let store = InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile])
        let session = SessionModel(auth: FakeAuthService(currentUser: member), profiles: store)
        await session.start()
        var edited = AccountFixtures.profile
        edited.name = "새 이름"
        let saved = await session.updateProfile(edited)
        XCTAssertTrue(saved)
        XCTAssertEqual(session.state, .ready(member, edited))
        let stored = await store.profiles[member.uid]
        XCTAssertEqual(stored, edited)
    }

    func testFailedProfileEditKeepsTheOldProfileAndExplains() async {
        let member = AccountFixtures.member
        let store = InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile])
        let session = SessionModel(auth: FakeAuthService(currentUser: member), profiles: store)
        await session.start()
        await store.failNext(OfflineError())
        var edited = AccountFixtures.profile
        edited.name = "새 이름"
        let saved = await session.updateProfile(edited)
        XCTAssertFalse(saved)
        XCTAssertEqual(session.profile, AccountFixtures.profile)
        XCTAssertNotNil(session.message)
    }

    func testDeleteAccountReauthenticatesDeletesDataThenTheAccount() async {
        let member = AccountFixtures.member
        let auth = FakeAuthService(currentUser: member)
        let store = InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile])
        let cleared = CallCounter()
        let session = SessionModel(auth: auth, profiles: store, onSignedOut: { cleared.count += 1 })
        await session.start()
        let deleted = await session.deleteAccount()
        XCTAssertTrue(deleted)
        XCTAssertEqual(auth.reauthCount, 1)
        XCTAssertEqual(auth.deleteCount, 1)
        let deletedMembers = await store.deletedMembers
        XCTAssertEqual(deletedMembers, [member.uid])
        let stored = await store.profiles[member.uid]
        XCTAssertNil(stored)
        XCTAssertEqual(session.state, .signedOut)
        XCTAssertEqual(cleared.count, 1)
        XCTAssertNotNil(session.notice)
        XCTAssertNil(session.message)
    }

    func testClosingTheReauthenticationKeepsEverything() async {
        let member = AccountFixtures.member
        let auth = FakeAuthService(currentUser: member)
        auth.reauthError = SignInError.cancelled
        let store = InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile])
        let session = SessionModel(auth: auth, profiles: store)
        await session.start()
        let deleted = await session.deleteAccount()
        XCTAssertFalse(deleted)
        XCTAssertNil(session.message)
        XCTAssertEqual(auth.deleteCount, 0)
        let deletedMembers = await store.deletedMembers
        XCTAssertEqual(deletedMembers, [])
        XCTAssertEqual(session.state, .ready(member, AccountFixtures.profile))
    }

    func testFailedAccountDeletionStaysSignedInAndExplains() async {
        let member = AccountFixtures.member
        let auth = FakeAuthService(currentUser: member)
        auth.deleteError = OfflineError()
        let session = SessionModel(auth: auth, profiles: InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile]))
        await session.start()
        let deleted = await session.deleteAccount()
        XCTAssertFalse(deleted)
        XCTAssertNotNil(session.message)
        XCTAssertEqual(session.state, .ready(member, AccountFixtures.profile))
    }

    /// 로그아웃 훅: 알림 설정을 처음으로 되돌리고 예약을 비운다.
    func testAppServicesSignOutResetsAlarms() async {
        let settings = InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))
        let scheduler = SchedulerSpy()
        let member = AccountFixtures.member
        let services = AppServices(mode: .preview, alarmSettings: settings, repository: PreviewSnackRepository(settings: settings),
                                   scheduler: scheduler, auth: FakeAuthService(currentUser: member),
                                   profiles: InMemoryProfileStore(profiles: [member.uid: AccountFixtures.profile]))
        let session = services.makeSession()
        await session.start()
        await session.signOut()
        XCTAssertEqual(settings.load(), AlarmSettings())
        let batches = await scheduler.batches
        XCTAssertEqual(batches.last?.count, 0)
    }
}

@MainActor
final class OnboardingModelTests: XCTestCase {
    func testNameIsRequiredTrimmedAndAtMostTwentyCharacters() {
        let model = OnboardingModel(suggestedName: nil, currentYear: 2027)
        XCTAssertFalse(model.canContinue)
        model.name = "   "
        XCTAssertFalse(model.canContinue)
        model.name = String(repeating: "가", count: 21)
        XCTAssertFalse(model.canContinue)
        model.name = "  테스트 회원 "
        XCTAssertTrue(model.canContinue)
        model.next()
        XCTAssertEqual(model.step, .birthYear)
    }

    func testBirthYearAndAffiliationCanBeSkipped() {
        let model = OnboardingModel(suggestedName: "테스트 회원", currentYear: 2027)
        model.next()
        XCTAssertTrue(model.canContinue)
        model.next()
        XCTAssertEqual(model.step, .affiliation)
        XCTAssertTrue(model.canContinue)
        model.next()
        XCTAssertEqual(model.step, .consent)
        model.back()
        XCTAssertEqual(model.step, .affiliation)
    }

    func testBothRequiredConsentsAreNeededAndAlarmsStayOffByDefault() {
        let model = OnboardingModel(suggestedName: "테스트 회원", currentYear: 2027)
        model.next(); model.next(); model.next()
        XCTAssertFalse(model.canContinue)
        XCTAssertNil(model.profile)
        model.agreedTerms = true
        XCTAssertFalse(model.canContinue)
        model.agreedPrivacy = true
        XCTAssertTrue(model.canContinue)
        XCTAssertEqual(model.profile, MemberProfile(name: "테스트 회원", birthYear: nil, affiliation: nil, alarmOptIn: false))
    }

    func testAgreeAllIncludesTheOptionalItems() {
        let model = OnboardingModel(suggestedName: "테스트 회원", currentYear: 2027)
        model.setAllAgreed(true)
        XCTAssertTrue(model.allAgreed)
        XCTAssertEqual(model.profile?.alarmOptIn, true)
        XCTAssertEqual(model.profile?.optionalInfoVersion, ConsentVersion.optionalInfo)
        model.setAllAgreed(false)
        XCTAssertFalse(model.agreedTerms || model.agreedPrivacy || model.agreedOptionalInfo || model.alarmOptIn)
    }

    func testBirthYearAndAffiliationAreSavedOnlyWithTheOptionalConsent() {
        let model = OnboardingModel(suggestedName: "테스트 회원", currentYear: 2027)
        model.birthYear = 2004
        model.affiliation = .student
        model.agreedTerms = true
        model.agreedPrivacy = true
        XCTAssertEqual(model.profile, MemberProfile(name: "테스트 회원", alarmOptIn: false))
        model.agreedOptionalInfo = true
        XCTAssertEqual(model.profile, MemberProfile(name: "테스트 회원", birthYear: 2004, affiliation: .student,
                                                    optionalInfoVersion: ConsentVersion.optionalInfo, alarmOptIn: false))
    }

    func testBirthYearsAndSuggestedName() {
        let years = OnboardingRules.birthYears(currentYear: 2027)
        XCTAssertEqual(years.first, 2013)
        XCTAssertEqual(years.last, 1940)
        XCTAssertEqual(OnboardingModel(suggestedName: " 테스트 회원 ").name, "테스트 회원")
        XCTAssertEqual(OnboardingModel(suggestedName: String(repeating: "가", count: 30)).name, "")
    }

    func testProfileDraftKeepsRequiredConsentsAndHandlesTheOptionalOne() {
        let original = AccountFixtures.profile
        var draft = ProfileDraft(original)
        XCTAssertEqual(draft.profile(from: original), original)

        draft.name = "  새 이름 "
        XCTAssertEqual(draft.profile(from: original)?.name, "새 이름")
        draft.name = " "
        XCTAssertNil(draft.profile(from: original))
        draft.name = "새 이름"

        // 선택 동의를 끄면 출생 연도·소속과 동의 버전을 지운다(동의 철회). 필수 버전·알림 값은 그대로.
        draft.agreedOptionalInfo = false
        let withdrawn = draft.profile(from: original)
        XCTAssertEqual(withdrawn, MemberProfile(name: "새 이름", termsVersion: original.termsVersion,
                                                privacyVersion: original.privacyVersion, alarmOptIn: original.alarmOptIn))

        // 동의하지 않았던 사람이 새로 동의하면 지금 버전을 남긴다.
        let plain = MemberProfile(name: "테스트 회원", alarmOptIn: false)
        var later = ProfileDraft(plain)
        XCTAssertFalse(later.agreedOptionalInfo)
        later.agreedOptionalInfo = true
        later.birthYear = 2005
        later.affiliation = .staff
        XCTAssertEqual(later.profile(from: plain), MemberProfile(name: "테스트 회원", birthYear: 2005, affiliation: .staff,
                                                               optionalInfoVersion: ConsentVersion.optionalInfo, alarmOptIn: false))

        // 이미 동의한 사람은 그때 버전을 그대로 둔다.
        var old = original
        old.optionalInfoVersion = "draft-1"
        XCTAssertEqual(ProfileDraft(old).profile(from: old)?.optionalInfoVersion, "draft-1")
    }

    func testProfileEditOnlySavesRealChanges() {
        let model = ProfileEditModel(profile: AccountFixtures.profile, currentYear: 2027)
        XCTAssertNil(model.changedProfile)
        XCTAssertFalse(model.isWithdrawingOptionalInfo)
        model.draft.agreedOptionalInfo = false
        XCTAssertTrue(model.isWithdrawingOptionalInfo)
        XCTAssertNotNil(model.changedProfile)
        model.draft.agreedOptionalInfo = true
        model.draft.name = String(repeating: "가", count: 21)
        XCTAssertFalse(model.nameIsValid)
        XCTAssertNil(model.changedProfile)
    }

    func testProfileSummaryShowsOnlyChosenFields() {
        XCTAssertEqual(MemberProfile(name: "테스트 회원", birthYear: 2004, affiliation: .student, alarmOptIn: true).summary, "학생 · 2004년생")
        XCTAssertEqual(MemberProfile(name: "테스트 회원", birthYear: 2004, alarmOptIn: false).summary, "2004년생")
        XCTAssertNil(MemberProfile(name: "테스트 회원", alarmOptIn: false).summary)
    }
}

/// 두 앱이 같은 Firestore 문서를 만드는지 공유 예시(contracts/snack/fixtures)로 확인한다.
final class FirestoreFieldsTests: XCTestCase {
    func testProfileFieldsMatchTheSharedFixture() throws {
        let fixture = try XCTUnwrap(AccountFixtures.json("profile") as? [String: Any])
        let profile = AccountFixtures.profile
        XCTAssertEqual(NSDictionary(dictionary: profile.fields), NSDictionary(dictionary: fixture))
        XCTAssertEqual(MemberProfile(fields: fixture), profile)
    }

    func testProfileLeavesOutUnchosenFields() {
        let fields = MemberProfile(name: "테스트 회원", birthYear: nil, affiliation: nil, alarmOptIn: false).fields
        XCTAssertNil(fields["birthYear"])
        XCTAssertNil(fields["affiliation"])
        XCTAssertNil(fields["optionalInfoVersion"])
    }

    func testLogFieldsAndIdsMatchTheSharedFixture() throws {
        let entries = try XCTUnwrap(AccountFixtures.json("logs") as? [[String: Any]])
        let logs = [
            SnackLog(date: "2027-03-18", slot: .lunch, sessionID: "lower-body", completed: true,
                     feeling: .okay, source: .notification, onTime: true),
            SnackLog(date: "2027-03-18", slot: nil, exerciseID: "neck-shoulder-stretch", completed: false,
                     source: .library, entryID: "4b0f6d2e-8c1a-4f3e-9a57-1d2c3b4a5e6f"),
        ]
        XCTAssertEqual(entries.count, logs.count)
        for (entry, log) in zip(entries, logs) {
            let data = try XCTUnwrap(entry["data"] as? [String: Any])
            XCTAssertEqual(log.documentID, entry["id"] as? String)
            XCTAssertEqual(NSDictionary(dictionary: log.fields), NSDictionary(dictionary: data))
            // 문서 ID는 필드에 없다: 읽은 기록의 entryID는 비어 있다.
            var read = try XCTUnwrap(SnackLog(fields: data))
            read.entryID = log.entryID
            XCTAssertEqual(read, log)
        }
    }

    func testReadLibraryLogKeepsItsDocumentIDSoTheFeelingCanBeUpdated() throws {
        let entries = try XCTUnwrap(AccountFixtures.json("logs") as? [[String: Any]])
        for entry in entries {
            let id = try XCTUnwrap(entry["id"] as? String)
            let data = try XCTUnwrap(entry["data"] as? [String: Any])
            let read = try XCTUnwrap(SnackLog(fields: data, documentID: id))
            XCTAssertEqual(read.documentID, id)
        }
    }

    func testNewUserDocumentPassesTheCurrentCreateRule() {
        let fields = LegacyUserDocument.newUser(AccountFixtures.member, nowMillis: 1_805_340_600_000)
        XCTAssertEqual(fields["role"] as? String, "user")
        for key in ["isAdmin", "isTrainer", "isApproved", "isPremium"] {
            XCTAssertEqual(fields[key] as? Bool, false, key)
        }
        XCTAssertEqual(fields["provider"] as? String, "google")
        XCTAssertEqual(fields["createdAt"] as? Int64, 1_805_340_600_000)
        XCTAssertEqual(fields["lastLoginAt"] as? Int64, 1_805_340_600_000)
        XCTAssertEqual(Set(LegacyUserDocument.signIn(nowMillis: 1).keys), ["lastLoginAt"])
    }
}

final class SignInSupportTests: XCTestCase {
    func testAppleNonceHashAndLength() {
        XCTAssertEqual(AppleNonce.sha256("abc"), "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        XCTAssertEqual(AppleNonce.random().count, 32)
        XCTAssertNotEqual(AppleNonce.random(), AppleNonce.random())
    }

    func testGoogleSchemeIsTheReversedClientID() {
        let clientID = "123-abc.apps.googleusercontent.com"
        XCTAssertEqual(GoogleURLScheme.reversed(clientID: clientID), "com.googleusercontent.apps.123-abc")
        let info: [String: Any] = ["CFBundleURLTypes": [["CFBundleURLSchemes": ["dfet"]],
                                                         ["CFBundleURLSchemes": ["com.googleusercontent.apps.123-abc"]]]]
        XCTAssertTrue(GoogleURLScheme.isRegistered(clientID: clientID, info: info))
        XCTAssertFalse(GoogleURLScheme.isRegistered(clientID: clientID, info: ["CFBundleURLTypes": [["CFBundleURLSchemes": ["dfet"]]]]))
    }

    func testProvidersFromFirebaseIDs() {
        XCTAssertEqual(SignInProvider(firebaseProviderID: "google.com"), .google)
        XCTAssertEqual(SignInProvider(firebaseProviderID: "apple.com"), .apple)
        XCTAssertNil(SignInProvider(firebaseProviderID: "password"))
    }
}

/// 가입 화면에서 펼쳐 보는 동의 문서(`contracts/snack/fixtures/consent.json`, 앱 번들). Android `ConsentCatalogTest`와 같다.
final class ConsentCatalogTests: XCTestCase {
    func testEveryConsentRowHasADocument() {
        let documents = ConsentCatalog.bundled
        XCTAssertEqual(Set(documents.keys), [.terms, .privacy, .optionalInfo, .alarm])
        for document in documents.values {
            XCTAssertFalse(document.title.isEmpty)
            XCTAssertFalse(document.sections.isEmpty)
            XCTAssertTrue(document.sections.allSatisfy { !$0.body.isEmpty }, document.title)
            XCTAssertEqual(Set(document.sections.map(\.heading)).count, document.sections.count, "\(document.title): 제목이 겹쳐요")
        }
    }

    func testSavedConsentVersionsMatchTheDocumentsShown() {
        XCTAssertEqual(ConsentCatalog.bundled[.terms]?.version, ConsentVersion.terms)
        XCTAssertEqual(ConsentCatalog.bundled[.privacy]?.version, ConsentVersion.privacy)
        XCTAssertEqual(ConsentCatalog.bundled[.optionalInfo]?.version, ConsentVersion.optionalInfo)
    }

    /// 개인정보 포털 동의서 예시처럼 안내 문장과 법정 고지 네 가지를 둔다(필수·선택 모두).
    func testPrivacyDocumentsHaveTheFourRequiredNotices() throws {
        for kind in [ConsentDocument.Kind.privacy, .optionalInfo] {
            let document = try XCTUnwrap(ConsentCatalog.bundled[kind])
            XCTAssertNotNil(document.intro, document.title)
            let headings = document.sections.map(\.heading)
            for notice in ["수집·이용 목적", "수집 항목", "보유 및 이용 기간", "동의를 거부할 권리"] {
                XCTAssertTrue(headings.contains(notice), "\(document.title): \(notice)")
            }
        }
    }
}
