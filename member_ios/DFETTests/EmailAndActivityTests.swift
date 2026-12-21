import XCTest
@testable import DFET

/// 이메일 인증(이슈 #225). Android `EmailVerificationTest`와 같다.
@MainActor
final class EmailVerificationTests: XCTestCase {
    func testSchoolRuleMatchesTheServer() {
        XCTAssertEqual(EmailVerification.Affiliation.classify("2312345@dau.ac.kr"), .school)
        XCTAssertEqual(EmailVerification.Affiliation.classify("hong.gildong@dau.ac.kr"), .school)
        XCTAssertEqual(EmailVerification.Affiliation.classify("staff@mail.dau.ac.kr"), .general)
        XCTAssertEqual(EmailVerification.Affiliation.classify("staff@donga.ac.kr"), .general)
        XCTAssertEqual(EmailVerification.Affiliation.classify("2312345@example.test"), .general)
    }

    func testOnlySchoolVerificationsGrantAccess() {
        // 12-17 규칙으로 만든 예전 문서(student·staff)도 학교 메일 인증이다.
        for affiliation in [EmailVerification.Affiliation.school, .student, .staff] {
            let verification = EmailVerification(email: "a@dau.ac.kr", affiliation: affiliation)
            XCTAssertTrue(verification.grantsAccess)
            XCTAssertEqual(verification.status, "동아대 메일 인증됨")
        }
        let other = EmailVerification(email: "a@example.test", affiliation: .general)
        XCTAssertFalse(other.grantsAccess)
        XCTAssertEqual(other.status, "이메일 인증됨")
    }

    func testEmailAndCodeShapes() {
        XCTAssertEqual(EmailRules.normalized("  Hong@Dau.AC.kr "), "hong@dau.ac.kr")
        for bad in ["", "no-at", "a@b", "a b@dau.ac.kr", "<a@dau.ac.kr>"] {
            XCTAssertNil(EmailRules.normalized(bad), bad)
        }
        XCTAssertTrue(EmailRules.isCode("012345"))
        XCTAssertFalse(EmailRules.isCode("12345"))
        XCTAssertFalse(EmailRules.isCode("12345a"))
    }

    func testServerMessageKeys() {
        XCTAssertEqual(EmailVerificationError(messageKey: "emailCode.tooSoon"), .tooSoon)
        XCTAssertEqual(EmailVerificationError(messageKey: "emailCode.notSchool"), .notSchool)
        XCTAssertEqual(EmailVerificationError(messageKey: "emailCode.wrong", attemptsLeft: 3), .wrongCode(attemptsLeft: 3))
        XCTAssertEqual(EmailVerificationError(messageKey: "emailCode.expired"), .expired)
        XCTAssertNil(EmailVerificationError(messageKey: "internal"))
        XCTAssertEqual(EmailVerificationError.wrongCode(attemptsLeft: 2).message, "인증번호가 맞지 않아요. 2번 더 넣을 수 있어요.")
    }

    func testVerificationFieldsFromTheServerDocument() {
        let fields: [String: Any] = ["email": "a@dau.ac.kr", "domain": "dau.ac.kr", "affiliation": "staff", "schemaVersion": 1]
        XCTAssertEqual(EmailVerification(fields: fields), EmailVerification(email: "a@dau.ac.kr", affiliation: .staff))
        XCTAssertNil(EmailVerification(fields: ["email": "a@dau.ac.kr", "affiliation": "boss"]))
    }

    func testSendThenConfirmVerifies() async {
        let model = EmailVerificationModel(verifier: PreviewEmailVerifier())
        XCTAssertFalse(model.canSend)
        model.email = " 2312345@Dau.ac.kr"
        XCTAssertTrue(model.canSend)
        await model.send()
        XCTAssertEqual(model.stage, .code)
        XCTAssertEqual(model.sentTo, "2312345@dau.ac.kr")
        model.code = "12a34567"
        XCTAssertEqual(model.code, "123456", "숫자만 6자리까지")
        await model.confirm()
        XCTAssertEqual(model.message, EmailVerificationError.wrongCode(attemptsLeft: nil).message)
        XCTAssertNil(model.verified)
        model.code = PreviewEmailVerifier.code
        await model.confirm()
        XCTAssertEqual(model.verified, EmailVerification(email: "2312345@dau.ac.kr", affiliation: .school))
        XCTAssertTrue(model.justVerified)
        XCTAssertEqual(model.stage, .email)
        XCTAssertNil(model.message)
    }

    func testOtherDomainsAreRefusedBeforeSending() async {
        let verifier = PreviewEmailVerifier()
        let model = EmailVerificationModel(verifier: verifier)
        model.email = "someone@gmail.com"
        await model.send()
        XCTAssertEqual(model.stage, .email)
        XCTAssertEqual(model.message, EmailVerificationError.notSchool.message)
        let sent = await verifier.sent
        XCTAssertTrue(sent.isEmpty)
    }

    func testServerErrorsShowTheirMessage() async {
        let verifier = PreviewEmailVerifier()
        let model = EmailVerificationModel(verifier: verifier)
        model.email = "a@dau.ac.kr"
        await verifier.failNext(.dailyLimit)
        await model.send()
        XCTAssertEqual(model.stage, .email)
        XCTAssertEqual(model.message, EmailVerificationError.dailyLimit.message)
    }

    func testLoadsTheEarlierVerification() async {
        let earlier = EmailVerification(email: "a@dau.ac.kr", affiliation: .staff)
        let model = EmailVerificationModel(verifier: PreviewEmailVerifier(verification: earlier))
        await model.loadCurrent()
        XCTAssertEqual(model.verified, earlier)
        XCTAssertFalse(model.justVerified)
    }

    func testOnboardingEndsWithTheEmailStep() {
        let model = OnboardingModel(suggestedName: "테스트 회원", currentYear: 2027)
        model.agreedTerms = true
        model.agreedPrivacy = true
        model.next(); model.next(); model.next()
        XCTAssertEqual(model.step, .consent)
        XCTAssertFalse(model.isLastStep)
        model.next()
        XCTAssertEqual(model.step, .email)
        XCTAssertTrue(model.isLastStep)
        XCTAssertTrue(model.canContinue)
        XCTAssertEqual(model.stepCount, 5)
        XCTAssertNotNil(model.profile)
    }
}

/// 사용 기록(이슈 #226). 공유 예시(contracts/snack/fixtures/activity.json)와 같은 모양인지 확인한다. Android `ActivityLogTest`와 같다.
@MainActor
final class ActivityLogTests: XCTestCase {
    private var written: [[String: Any]] = []
    private var uid: String? = "member1"
    private var now = Date(timeIntervalSince1970: 1_803_430_000) // 2027-02-24 09:46 KST

    private func makeLog() -> ActivityLog {
        ActivityLog(currentUID: { [unowned self] in uid }, appVersion: "2.1.0 (5)",
                    now: { [unowned self] in now }, write: { [unowned self] in written.append($0) })
    }

    func testFieldsMatchTheSharedFixtureKeysAndValues() throws {
        let fixtures = try XCTUnwrap(AccountFixtures.json("activity") as? [[String: Any]])
        let allowed: Set<String> = ["uid", "type", "day", "platform", "appVersion", "sessionId", "screen", "targetId", "seconds"]
        let kinds = Set(ActivityEvent.Kind.allCases.map(\.rawValue))
        for fixture in fixtures {
            XCTAssertTrue(Set(fixture.keys).isSubset(of: allowed))
            XCTAssertTrue(kinds.contains(fixture["type"] as? String ?? ""))
        }
        let fixture = try XCTUnwrap(fixtures.first { $0["type"] as? String == "snack_complete" })
        let event = ActivityEvent(kind: .snackComplete, targetID: "M01", seconds: 180)
        var expected = fixture
        expected["platform"] = "ios"
        XCTAssertEqual(NSDictionary(dictionary: event.fields(uid: "member1", day: "2027-03-02", appVersion: "2.1.0",
                                                             sessionID: fixture["sessionId"] as! String)),
                       NSDictionary(dictionary: expected))
    }

    func testSessionStartAndEndWithSeconds() throws {
        let log = makeLog()
        log.enterForeground()
        let first = log.sessionID
        now += 125.4
        log.enterBackground()
        log.enterBackground() // 두 번 와도 한 번만
        XCTAssertEqual(written.map { $0["type"] as? String }, ["session_start", "session_end"])
        XCTAssertEqual(written[1]["seconds"] as? Int, 125)
        XCTAssertEqual(written[1]["sessionId"] as? String, first)
        XCTAssertEqual(written[0]["day"] as? String, "2027-02-24")
        log.enterForeground()
        XCTAssertNotEqual(log.sessionID, first)
    }

    func testNothingIsWrittenWhileSignedOutAndLoginFillsTheSessionStart() {
        uid = nil
        let log = makeLog()
        log.enterForeground()
        log.record(ActivityEvent(kind: .screenView, screen: .home))
        XCTAssertTrue(written.isEmpty)
        uid = "member1"
        log.signedIn()
        XCTAssertEqual(written.map { $0["type"] as? String }, ["login", "session_start"])
        log.signedIn()
        XCTAssertEqual(written.count, 3, "같은 사용 안에서 session_start는 한 번")
    }

    func testSecondsAndTargetAreClamped() {
        let fields = ActivityEvent(kind: .sessionEnd, targetID: String(repeating: "x", count: 80), seconds: 999_999)
            .fields(uid: "u", day: "2027-03-02", appVersion: "1", sessionID: "s")
        XCTAssertEqual(fields["seconds"] as? Int, ActivityEvent.maxSeconds)
        XCTAssertEqual((fields["targetId"] as? String)?.count, 64)
    }

    func testTabsMapToScreens() {
        XCTAssertEqual(ActivityEvent.Screen(.today), .home)
        XCTAssertEqual(ActivityEvent.Screen(.library), .library)
        XCTAssertEqual(ActivityEvent.Screen(.analysis), .analysis)
    }
}

/// 플레이어가 남기는 스낵 시작·완료·중단(이슈 #226).
@MainActor
final class PlayerActivityTests: XCTestCase {
    private let clock: @Sendable () -> Date = { Date(timeIntervalSince1970: 1_805_256_000) }
    private var events: [ActivityEvent] = []

    private func player(_ target: PlayerRequest.Target) -> PlayerModel {
        let alarms = InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))
        return PlayerModel(request: PlayerRequest(date: "2027-03-17", target: target, source: .today),
                           repository: PreviewSnackRepository(settings: alarms), alarmSettings: alarms,
                           clock: clock, onActivity: { [unowned self] in events.append($0) })
    }

    func testClosingBeforeStartingRecordsNothing() async {
        let model = player(.slot(.lunch))
        await model.load()
        model.closed()
        XCTAssertTrue(events.isEmpty)
    }

    func testQuitAfterStarting() async {
        let model = player(.slot(.lunch))
        await model.load()
        model.startNow()
        model.closed()
        model.closed()
        XCTAssertEqual(events.map(\.kind), [.snackStart, .snackQuit])
        XCTAssertEqual(events.map(\.targetID), ["lunch", "lunch"])
        XCTAssertEqual(events[1].seconds, 0)
    }

    func testFinishingRecordsCompleteAndNoQuit() async {
        let model = player(.exercise("calf-raise"))
        await model.load()
        model.startNow()
        for _ in 0..<50 where model.phase == .running { await model.skip() }
        XCTAssertEqual(model.phase, .done)
        model.closed()
        XCTAssertEqual(events.map(\.kind), [.snackStart, .snackComplete])
        XCTAssertEqual(events.last?.targetID, "calf-raise")
    }
}
