package kr.co.dfet.coach.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kr.co.dfet.coach.feature.account.EmailVerificationUi
import kr.co.dfet.coach.feature.account.EmailVerificationViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.Instant

/** 이메일 인증(이슈 #225). iOS `EmailVerificationTests`와 같다. */
@OptIn(ExperimentalCoroutinesApi::class)
class EmailVerificationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun affiliationRuleMatchesTheServer() {
        val classify = { email: String -> EmailVerification.Affiliation.classify(email) }
        assertEquals(EmailVerification.Affiliation.STUDENT, classify("2312345@donga.ac.kr"))
        assertEquals(EmailVerification.Affiliation.STAFF, classify("hong.gildong@donga.ac.kr"))
        assertEquals(EmailVerification.Affiliation.STAFF, classify("2312345a@donga.ac.kr"))
        assertEquals(EmailVerification.Affiliation.GENERAL, classify("staff@mail.donga.ac.kr"))
        assertEquals(EmailVerification.Affiliation.GENERAL, classify("2312345@example.test"))
    }

    @Test
    fun statusText() {
        assertEquals("교직원 인증됨", EmailVerification("a@donga.ac.kr", EmailVerification.Affiliation.STAFF).status)
        assertEquals("학생 인증됨", EmailVerification("1@donga.ac.kr", EmailVerification.Affiliation.STUDENT).status)
        assertEquals("이메일 인증됨", EmailVerification("a@example.test", EmailVerification.Affiliation.GENERAL).status)
    }

    @Test
    fun emailAndCodeShapes() {
        assertEquals("hong@donga.ac.kr", EmailRules.normalized("  Hong@Donga.AC.kr "))
        listOf("", "no-at", "a@b", "a b@donga.ac.kr", "<a@donga.ac.kr>").forEach { assertNull(it, EmailRules.normalized(it)) }
        assertTrue(EmailRules.isCode("012345"))
        assertFalse(EmailRules.isCode("12345"))
        assertFalse(EmailRules.isCode("12345a"))
    }

    @Test
    fun serverMessageKeys() {
        assertEquals(EmailVerificationException.Reason.TOO_SOON, EmailVerificationException.fromMessageKey("emailCode.tooSoon")?.reason)
        val wrong = EmailVerificationException.fromMessageKey("emailCode.wrong", 2)
        assertEquals(EmailVerificationException.Reason.WRONG_CODE, wrong?.reason)
        assertEquals("인증번호가 맞지 않아요. 2번 더 넣을 수 있어요.", wrong?.text)
        assertNull(EmailVerificationException.fromMessageKey("internal"))
    }

    @Test
    fun verificationFromTheServerDocument() {
        val fields = mapOf("email" to "a@donga.ac.kr", "domain" to "donga.ac.kr", "affiliation" to "staff", "schemaVersion" to 1)
        assertEquals(EmailVerification("a@donga.ac.kr", EmailVerification.Affiliation.STAFF), EmailVerification.fromFields(fields))
        assertNull(EmailVerification.fromFields(mapOf("email" to "a@donga.ac.kr", "affiliation" to "boss")))
    }

    @Test
    fun sendThenConfirmVerifies() = runTest {
        val vm = EmailVerificationViewModel(PreviewEmailVerifier())
        assertFalse(vm.state.value.canSend)
        vm.setEmail(" 2312345@Donga.ac.kr")
        assertTrue(vm.state.value.canSend)
        vm.sendNow()
        assertEquals(EmailVerificationUi.Stage.CODE, vm.state.value.stage)
        assertEquals("2312345@donga.ac.kr", vm.state.value.sentTo)
        vm.setCode("12a34567")
        assertEquals("123456", vm.state.value.code)
        vm.confirmNow()
        assertEquals(EmailVerificationException(EmailVerificationException.Reason.WRONG_CODE).text, vm.state.value.message)
        assertNull(vm.state.value.verified)
        vm.setCode(PreviewEmailVerifier.CODE)
        vm.confirmNow()
        assertEquals(EmailVerification("2312345@donga.ac.kr", EmailVerification.Affiliation.STUDENT), vm.state.value.verified)
        assertTrue(vm.state.value.justVerified)
        assertEquals(EmailVerificationUi.Stage.EMAIL, vm.state.value.stage)
        assertNull(vm.state.value.message)
    }

    @Test
    fun serverErrorsShowTheirMessage() = runTest {
        val verifier = PreviewEmailVerifier()
        verifier.failNext = EmailVerificationException(EmailVerificationException.Reason.DAILY_LIMIT)
        val vm = EmailVerificationViewModel(verifier)
        vm.setEmail("a@donga.ac.kr")
        vm.sendNow()
        assertEquals(EmailVerificationUi.Stage.EMAIL, vm.state.value.stage)
        assertEquals(EmailVerificationException(EmailVerificationException.Reason.DAILY_LIMIT).text, vm.state.value.message)
    }

    @Test
    fun loadsTheEarlierVerification() = runTest {
        val earlier = EmailVerification("a@donga.ac.kr", EmailVerification.Affiliation.STAFF)
        val vm = EmailVerificationViewModel(PreviewEmailVerifier(earlier))
        vm.loadCurrent()
        assertEquals(earlier, vm.state.value.verified)
        assertFalse(vm.state.value.justVerified)
    }

    @Test
    fun onboardingEndsWithTheSkippableEmailStep() {
        val atConsent = OnboardingDraft.start("테스트 회원").copy(agreedTerms = true, agreedPrivacy = true).next().next().next()
        assertEquals(OnboardingDraft.Step.CONSENT, atConsent.step)
        assertFalse(atConsent.isLastStep)
        val atEmail = atConsent.next()
        assertEquals(OnboardingDraft.Step.EMAIL, atEmail.step)
        assertTrue(atEmail.isLastStep)
        assertTrue(atEmail.canContinue)
        assertEquals(5, atEmail.stepCount)
        assertNotNull(atEmail.profile)
        assertEquals(atEmail, atEmail.next())
    }
}

/** 사용 기록(이슈 #226). 공유 예시(contracts/snack/fixtures/activity.json)와 같은 모양인지 확인한다. iOS `ActivityLogTests`와 같다. */
class ActivityLogTest {
    private val written = mutableListOf<Map<String, Any>>()
    private var uid: String? = "member1"
    private var now: Instant = Instant.ofEpochSecond(1_803_430_000) // 2027-02-24 09:46 KST

    private fun log() = ActivityLog({ uid }, "2.1.0 (210)", { now }) { written += it }

    private fun toJson(fields: Map<String, Any>) = fields.mapValues { (_, v) ->
        when (v) {
            is Number -> JsonPrimitive(v)
            else -> JsonPrimitive(v.toString())
        }
    }

    @Test
    fun fieldsMatchTheSharedFixture() {
        val fixtures = Json.parseToJsonElement(File("../../contracts/snack/fixtures/activity.json").readText()).jsonArray
        val allowed = setOf("uid", "type", "day", "platform", "appVersion", "sessionId", "screen", "targetId", "seconds")
        val kinds = ActivityEvent.Kind.entries.map { it.key }.toSet()
        fixtures.forEach { element ->
            val fixture = element.jsonObject
            assertTrue(allowed.containsAll(fixture.keys))
            assertTrue(fixture["type"]!!.jsonPrimitive.content in kinds)
        }
        val fixture = fixtures.map { it.jsonObject }.first { it["type"]!!.jsonPrimitive.content == "snack_quit" }
        val event = ActivityEvent(ActivityEvent.Kind.SNACK_QUIT, targetId = "afternoon", seconds = 40)
        val fields = event.fields("member1", "2027-03-02", "2.1.0", fixture["sessionId"]!!.jsonPrimitive.content)
        assertEquals(fixture, kotlinx.serialization.json.JsonObject(toJson(fields)))
    }

    @Test
    fun sessionStartAndEndWithSeconds() {
        val log = log()
        log.enterForeground()
        val first = log.sessionId
        now = now.plusMillis(125_400)
        log.enterBackground()
        log.enterBackground()
        assertEquals(listOf("session_start", "session_end"), written.map { it["type"] })
        assertEquals(125L, written[1]["seconds"])
        assertEquals(first, written[1]["sessionId"])
        assertEquals("2027-02-24", written[0]["day"])
        assertEquals("android", written[0]["platform"])
        log.enterForeground()
        assertNotEquals(first, log.sessionId)
    }

    @Test
    fun nothingIsWrittenWhileSignedOutAndLoginFillsTheSessionStart() {
        uid = null
        val log = log()
        log.enterForeground()
        log.record(ActivityEvent(ActivityEvent.Kind.SCREEN_VIEW, screen = ActivityEvent.Screen.HOME))
        assertTrue(written.isEmpty())
        uid = "member1"
        log.signedIn()
        assertEquals(listOf("login", "session_start"), written.map { it["type"] })
        log.signedIn()
        assertEquals(3, written.size)
    }

    @Test
    fun secondsAndTargetAreClamped() {
        val fields = ActivityEvent(ActivityEvent.Kind.SESSION_END, targetId = "x".repeat(80), seconds = 999_999)
            .fields("u", "2027-03-02", "1", "s")
        assertEquals(ActivityEvent.MAX_SECONDS, fields["seconds"])
        assertEquals(64, (fields["targetId"] as String).length)
    }
}
