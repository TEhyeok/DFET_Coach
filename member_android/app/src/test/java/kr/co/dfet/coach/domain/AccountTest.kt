package kr.co.dfet.coach.domain

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 테스트용 로그인. 결과를 미리 정해 두고 몇 번 불렸는지 센다. */
private class FakeAuthService(override var currentUser: AuthUser? = null) : AuthService {
    var next: Result<AuthUser> = Result.success(AccountFixtures.member)
    var signOuts = 0

    /** 다시 로그인(탈퇴 전)의 결과. null이면 성공. */
    var reauthError: Exception? = null
    var deleteError: Exception? = null
    var reauths = 0
    var deletes = 0

    override suspend fun signIn(request: SignInRequest): AuthUser = next.getOrThrow().also { currentUser = it }

    override suspend fun signOut() {
        signOuts += 1
        currentUser = null
    }

    override suspend fun reauthenticate() {
        reauths += 1
        reauthError?.let { throw it }
    }

    override suspend fun deleteCurrentUser() {
        deleteError?.let { throw it }
        deletes += 1
        currentUser = null
    }
}

private object AccountFixtures {
    val member = AuthUser("member1", "member1@example.test", "테스트 회원", SignInProvider.GOOGLE)
    val profile = MemberProfile(
        "테스트 회원", 2004, Affiliation.STUDENT, optionalInfoVersion = ConsentVersion.OPTIONAL_INFO, alarmOptIn = true,
    )

    /** `contracts/snack/fixtures/<name>.json`. 단위 테스트는 app/ 폴더에서 돈다. */
    fun json(name: String): JsonElement = Json.parseToJsonElement(File("../../contracts/snack/fixtures/$name.json").readText())
}

private class OfflineException : Exception("offline")

class SessionControllerTest {
    @Test
    fun withoutFirebaseConfigTheSessionIsMisconfigured() = runTest {
        val session = SessionController(null, InMemoryProfileStore())
        session.start()
        assertEquals(SessionState.Misconfigured, session.ui.value.state)
    }

    @Test
    fun startRoutesBySavedSignInAndProfile() = runTest {
        val signedOut = SessionController(FakeAuthService(), InMemoryProfileStore())
        signedOut.start()
        assertEquals(SessionState.SignedOut, signedOut.ui.value.state)

        val member = AccountFixtures.member
        val noProfile = SessionController(FakeAuthService(member), InMemoryProfileStore())
        noProfile.start()
        assertEquals(SessionState.Onboarding(member), noProfile.ui.value.state)

        val ready = SessionController(FakeAuthService(member), InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile)))
        ready.start()
        assertEquals(SessionState.Ready(member, AccountFixtures.profile), ready.ui.value.state)
    }

    @Test
    fun signInRecordsTheUserThenOnboardingSavesProfileAndTurnsOnAlarms() = runTest {
        val store = InMemoryProfileStore()
        var optIns = 0
        val session = SessionController(FakeAuthService(), store, onAlarmOptIn = { optIns += 1 })
        session.start()
        session.signIn(SignInRequest.GOOGLE)
        assertEquals(SessionState.Onboarding(AccountFixtures.member), session.ui.value.state)
        assertEquals(listOf("member1"), store.signIns)

        assertTrue(session.completeOnboarding(AccountFixtures.profile))
        assertEquals(SessionState.Ready(AccountFixtures.member, AccountFixtures.profile), session.ui.value.state)
        assertEquals(1, optIns)
        assertEquals(AccountFixtures.profile, store.profiles["member1"])
    }

    @Test
    fun onboardingWithoutAlarmsDoesNotAskForThem() = runTest {
        var optIns = 0
        val session = SessionController(FakeAuthService(AccountFixtures.member), InMemoryProfileStore(), onAlarmOptIn = { optIns += 1 })
        session.start()
        session.completeOnboarding(AccountFixtures.profile.copy(alarmOptIn = false))
        assertEquals(0, optIns)
    }

    @Test
    fun cancelledSignInStaysQuiet() = runTest {
        val auth = FakeAuthService().apply { next = Result.failure(SignInException(SignInException.Reason.CANCELLED)) }
        val session = SessionController(auth, InMemoryProfileStore())
        session.start()
        session.signIn(SignInRequest.GOOGLE)
        assertEquals(SessionState.SignedOut, session.ui.value.state)
        assertNull(session.ui.value.message)
        assertFalse(session.ui.value.working)
    }

    @Test
    fun failedUserRecordSignsOutAndExplains() = runTest {
        val store = InMemoryProfileStore().apply { failure = OfflineException() }
        val auth = FakeAuthService()
        val session = SessionController(auth, store)
        session.start()
        session.signIn(SignInRequest.APPLE)
        assertEquals(SessionState.SignedOut, session.ui.value.state)
        assertEquals(1, auth.signOuts)
        assertNotNull(session.ui.value.message)
    }

    @Test
    fun offlineProfileReadCanBeRetried() = runTest {
        val member = AccountFixtures.member
        val store = InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile)).apply { failure = OfflineException() }
        val session = SessionController(FakeAuthService(member), store)
        session.start()
        assertEquals(SessionState.Offline(member), session.ui.value.state)

        store.failure = null
        session.retry()
        assertEquals(SessionState.Ready(member, AccountFixtures.profile), session.ui.value.state)
    }

    @Test
    fun failedProfileSaveKeepsOnboarding() = runTest {
        val store = InMemoryProfileStore()
        val session = SessionController(FakeAuthService(AccountFixtures.member), store)
        session.start()
        store.failure = OfflineException()
        assertFalse(session.completeOnboarding(AccountFixtures.profile))
        assertEquals(SessionState.Onboarding(AccountFixtures.member), session.ui.value.state)
        assertNotNull(session.ui.value.message)
    }

    @Test
    fun signOutClearsTheDevice() = runTest {
        val member = AccountFixtures.member
        val auth = FakeAuthService(member)
        var cleared = 0
        val session = SessionController(auth, InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile)), onSignedOut = { cleared += 1 })
        session.start()
        session.signOut()
        assertEquals(SessionState.SignedOut, session.ui.value.state)
        assertEquals(1, auth.signOuts)
        assertEquals(1, cleared)
    }

    @Test
    fun profileEditSavesAndShowsTheNewProfile() = runTest {
        val member = AccountFixtures.member
        val store = InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile))
        val session = SessionController(FakeAuthService(member), store)
        session.start()
        val edited = AccountFixtures.profile.copy(name = "새 이름")
        assertTrue(session.updateProfile(edited))
        assertEquals(SessionState.Ready(member, edited), session.ui.value.state)
        assertEquals(edited, store.profiles[member.uid])
    }

    @Test
    fun failedProfileEditKeepsTheOldProfileAndExplains() = runTest {
        val member = AccountFixtures.member
        val store = InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile))
        val session = SessionController(FakeAuthService(member), store)
        session.start()
        store.failure = OfflineException()
        assertFalse(session.updateProfile(AccountFixtures.profile.copy(name = "새 이름")))
        assertEquals(AccountFixtures.profile, session.ui.value.profile)
        assertNotNull(session.ui.value.message)
        assertFalse(session.ui.value.working)
    }

    @Test
    fun deleteAccountReauthenticatesDeletesDataThenTheAccount() = runTest {
        val member = AccountFixtures.member
        val auth = FakeAuthService(member)
        val store = InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile))
        var cleared = 0
        val session = SessionController(auth, store, onSignedOut = { cleared += 1 })
        session.start()
        assertTrue(session.deleteAccount())
        assertEquals(1, auth.reauths)
        assertEquals(1, auth.deletes)
        assertEquals(listOf(member.uid), store.deletedMembers)
        assertNull(store.profiles[member.uid])
        assertEquals(SessionState.SignedOut, session.ui.value.state)
        assertEquals(1, cleared)
        assertNotNull(session.ui.value.notice)
        assertNull(session.ui.value.message)
        assertFalse(session.ui.value.working)
    }

    @Test
    fun closingTheReauthenticationKeepsEverything() = runTest {
        val member = AccountFixtures.member
        val auth = FakeAuthService(member).apply { reauthError = SignInException(SignInException.Reason.CANCELLED) }
        val store = InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile))
        val session = SessionController(auth, store)
        session.start()
        assertFalse(session.deleteAccount())
        assertNull(session.ui.value.message)
        assertEquals(0, auth.deletes)
        assertEquals(emptyList<String>(), store.deletedMembers)
        assertEquals(SessionState.Ready(member, AccountFixtures.profile), session.ui.value.state)
        assertFalse(session.ui.value.working)
    }

    @Test
    fun failedAccountDeletionStaysSignedInAndExplains() = runTest {
        val member = AccountFixtures.member
        val auth = FakeAuthService(member).apply { deleteError = OfflineException() }
        val session = SessionController(auth, InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile)))
        session.start()
        assertFalse(session.deleteAccount())
        assertNotNull(session.ui.value.message)
        assertEquals(SessionState.Ready(member, AccountFixtures.profile), session.ui.value.state)
        assertFalse(session.ui.value.working)
    }

    @Test
    fun signInAgainClearsTheDeletionNotice() = runTest {
        val member = AccountFixtures.member
        val session = SessionController(FakeAuthService(member), InMemoryProfileStore(mapOf(member.uid to AccountFixtures.profile)))
        session.start()
        session.deleteAccount()
        assertNotNull(session.ui.value.notice)
        session.signIn(SignInRequest.GOOGLE)
        assertNull(session.ui.value.notice)
    }
}

class OnboardingDraftTest {
    @Test
    fun nameIsRequiredTrimmedAndAtMostTwentyCharacters() {
        var draft = OnboardingDraft.start(null)
        assertFalse(draft.canContinue)
        draft = draft.copy(name = "   ")
        assertFalse(draft.canContinue)
        draft = draft.copy(name = "가".repeat(21))
        assertFalse(draft.canContinue)
        assertEquals(OnboardingDraft.Step.NAME, draft.next().step)
        draft = draft.copy(name = "  테스트 회원 ")
        assertTrue(draft.canContinue)
        assertEquals(OnboardingDraft.Step.BIRTH_YEAR, draft.next().step)
    }

    @Test
    fun birthYearAndAffiliationCanBeSkipped() {
        val atAffiliation = OnboardingDraft.start("테스트 회원").next().next()
        assertEquals(OnboardingDraft.Step.AFFILIATION, atAffiliation.step)
        assertTrue(atAffiliation.canContinue)
        assertEquals(OnboardingDraft.Step.CONSENT, atAffiliation.next().step)
        assertEquals(OnboardingDraft.Step.BIRTH_YEAR, atAffiliation.back().step)
    }

    @Test
    fun bothRequiredConsentsAreNeededAndAlarmsStayOffByDefault() {
        var draft = OnboardingDraft.start("테스트 회원").next().next().next()
        assertFalse(draft.canContinue)
        assertNull(draft.profile)
        draft = draft.copy(agreedTerms = true)
        assertFalse(draft.canContinue)
        draft = draft.copy(agreedPrivacy = true)
        assertTrue(draft.canContinue)
        assertEquals(MemberProfile("테스트 회원", alarmOptIn = false), draft.profile)
    }

    @Test
    fun agreeAllIncludesTheOptionalItems() {
        val all = OnboardingDraft.start("테스트 회원").withAllAgreed(true)
        assertTrue(all.allAgreed)
        assertEquals(true, all.profile?.alarmOptIn)
        assertEquals(ConsentVersion.OPTIONAL_INFO, all.profile?.optionalInfoVersion)
        val none = all.withAllAgreed(false)
        assertFalse(none.agreedTerms || none.agreedPrivacy || none.agreedOptionalInfo || none.alarmOptIn)
    }

    @Test
    fun birthYearAndAffiliationAreSavedOnlyWithTheOptionalConsent() {
        val draft = OnboardingDraft.start("테스트 회원")
            .copy(birthYear = 2004, affiliation = Affiliation.STUDENT, agreedTerms = true, agreedPrivacy = true)
        assertEquals(MemberProfile("테스트 회원", alarmOptIn = false), draft.profile)
        assertEquals(
            MemberProfile("테스트 회원", 2004, Affiliation.STUDENT, optionalInfoVersion = ConsentVersion.OPTIONAL_INFO, alarmOptIn = false),
            draft.copy(agreedOptionalInfo = true).profile,
        )
    }

    @Test
    fun birthYearsAndSuggestedName() {
        val years = OnboardingRules.birthYears(2027)
        assertEquals(2013, years.first())
        assertEquals(1940, years.last())
        assertEquals("테스트 회원", OnboardingDraft.start(" 테스트 회원 ").name)
        assertEquals("", OnboardingDraft.start("가".repeat(30)).name)
    }

    @Test
    fun profileDraftKeepsRequiredConsentsAndHandlesTheOptionalOne() {
        val original = AccountFixtures.profile
        var draft = ProfileDraft(original)
        assertEquals(original, draft.profile(original))

        draft = draft.copy(name = "  새 이름 ")
        assertEquals("새 이름", draft.profile(original)?.name)
        assertNull(draft.copy(name = " ").profile(original))

        // 선택 동의를 끄면 출생 연도·소속과 동의 버전을 지운다(동의 철회). 필수 버전·알림 값은 그대로.
        val withdrawn = draft.copy(agreedOptionalInfo = false).profile(original)
        assertEquals(
            MemberProfile("새 이름", termsVersion = original.termsVersion, privacyVersion = original.privacyVersion, alarmOptIn = original.alarmOptIn),
            withdrawn,
        )

        // 동의하지 않았던 사람이 새로 동의하면 지금 버전을 남긴다.
        val plain = MemberProfile("테스트 회원", alarmOptIn = false)
        val later = ProfileDraft(plain)
        assertFalse(later.agreedOptionalInfo)
        assertEquals(
            MemberProfile("테스트 회원", 2005, Affiliation.STAFF, optionalInfoVersion = ConsentVersion.OPTIONAL_INFO, alarmOptIn = false),
            later.copy(agreedOptionalInfo = true, birthYear = 2005, affiliation = Affiliation.STAFF).profile(plain),
        )

        // 이미 동의한 사람은 그때 버전을 그대로 둔다.
        val old = original.copy(optionalInfoVersion = "draft-1")
        assertEquals("draft-1", ProfileDraft(old).profile(old)?.optionalInfoVersion)
    }

    @Test
    fun profileSummaryShowsOnlyChosenFields() {
        assertEquals("학생 · 2004년생", MemberProfile("테스트 회원", 2004, Affiliation.STUDENT, alarmOptIn = true).summary)
        assertEquals("2004년생", MemberProfile("테스트 회원", birthYear = 2004, alarmOptIn = false).summary)
        assertEquals(null, MemberProfile("테스트 회원", alarmOptIn = false).summary)
    }
}

/** 두 앱이 같은 Firestore 문서를 만드는지 공유 예시(contracts/snack/fixtures)로 확인한다. */
class FirestoreFieldsTest {
    private fun toJson(value: Any?): JsonElement = when (value) {
        null -> JsonNull
        is String -> JsonPrimitive(value)
        is Number -> JsonPrimitive(value)
        is Boolean -> JsonPrimitive(value)
        is Map<*, *> -> JsonObject(value.entries.associate { (k, v) -> k as String to toJson(v) })
        else -> error("unexpected value $value")
    }

    @Test
    fun profileFieldsMatchTheSharedFixture() {
        val fixture = AccountFixtures.json("profile").jsonObject
        val profile = AccountFixtures.profile
        assertEquals(fixture, toJson(FirestoreFields.profile(profile)))
        val read = fixture.mapValues { (_, v) -> v.jsonPrimitive.let { it.booleanOrNull ?: it.intOrNull ?: it.content } }
        assertEquals(profile, FirestoreFields.profileFrom(read))
    }

    @Test
    fun profileLeavesOutUnchosenFields() {
        val fields = FirestoreFields.profile(MemberProfile("테스트 회원", alarmOptIn = false))
        assertFalse("birthYear" in fields)
        assertFalse("affiliation" in fields)
        assertFalse("optionalInfoVersion" in fields)
    }

    @Test
    fun logFieldsAndIdsMatchTheSharedFixture() {
        val entries = AccountFixtures.json("logs") as JsonArray
        val logs = listOf(
            SnackLog("2027-03-18", SnackSlot.LUNCH, sessionId = "lower-body", completed = true, feeling = Feeling.OKAY,
                source = SnackLog.Source.NOTIFICATION, onTime = true),
            SnackLog("2027-03-18", null, exerciseId = "neck-shoulder-stretch", completed = false, source = SnackLog.Source.LIBRARY,
                entryId = "4b0f6d2e-8c1a-4f3e-9a57-1d2c3b4a5e6f"),
        )
        assertEquals(logs.size, entries.size)
        entries.zip(logs).forEach { (entry, log) ->
            val data = entry.jsonObject.getValue("data").jsonObject
            assertEquals(entry.jsonObject.getValue("id").jsonPrimitive.content, log.documentId)
            assertEquals(data, toJson(FirestoreFields.log(log)))
            val read = data.mapValues { (_, v) -> v.jsonPrimitive.let { it.booleanOrNull ?: it.intOrNull ?: it.content } }
            // 문서 ID는 필드에 없다: 읽은 기록의 entryId는 비어 있다.
            assertEquals(log, FirestoreFields.logFrom(read)?.copy(entryId = log.entryId))
        }
    }

    @Test
    fun readLibraryLogKeepsItsDocumentIdSoTheFeelingCanBeUpdated() {
        val entries = AccountFixtures.json("logs") as JsonArray
        entries.forEach { entry ->
            val id = entry.jsonObject.getValue("id").jsonPrimitive.content
            val data = entry.jsonObject.getValue("data").jsonObject
            val read = data.mapValues { (_, v) -> v.jsonPrimitive.let { it.booleanOrNull ?: it.intOrNull ?: it.content } }
            assertEquals(id, FirestoreFields.logFrom(read, id)?.documentId)
        }
    }

    @Test
    fun newUserDocumentPassesTheCurrentCreateRule() {
        val fields = FirestoreFields.newUser(AccountFixtures.member, 1_805_340_600_000)
        assertEquals("user", fields["role"])
        listOf("isAdmin", "isTrainer", "isApproved", "isPremium").forEach { assertEquals(it, false, fields[it]) }
        assertEquals("google", fields["provider"])
        assertEquals(1_805_340_600_000, fields["createdAt"])
        assertEquals(1_805_340_600_000, fields["lastLoginAt"])
        assertEquals(setOf("lastLoginAt"), FirestoreFields.signIn(1).keys)
    }

    @Test
    fun providersFromFirebaseIds() {
        assertEquals(SignInProvider.GOOGLE, SignInProvider.fromFirebaseProviderId("google.com"))
        assertEquals(SignInProvider.APPLE, SignInProvider.fromFirebaseProviderId("apple.com"))
        assertNull(SignInProvider.fromFirebaseProviderId("password"))
    }
}
