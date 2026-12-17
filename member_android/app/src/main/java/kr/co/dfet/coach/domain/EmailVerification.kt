package kr.co.dfet.coach.domain

/**
 * 이메일 인증 결과(이슈 #225). 서울 DB `memberVerifications/{uid}`, 서버 함수만 쓴다.
 * 형식은 `contracts/snack/verification.schema.json`. iOS `EmailVerification`과 같다.
 */
data class EmailVerification(val email: String, val affiliation: Affiliation) {
    /** 소속 판정은 서버(`classifyEmail`)가 한다: 학번@donga.ac.kr은 학생, 그 밖의 donga.ac.kr은 교직원, 다른 메일은 일반. */
    enum class Affiliation(val key: String, val label: String) {
        STUDENT("student", "학생"),
        STAFF("staff", "교직원"),
        GENERAL("general", "일반");

        companion object {
            fun fromKey(key: String?): Affiliation? = entries.firstOrNull { it.key == key }

            /** 미리보기·테스트용. 서버 `classifyEmail`과 같은 규칙. */
            fun classify(email: String): Affiliation {
                val parts = email.split("@")
                if (parts.size != 2 || parts[1] != "donga.ac.kr") return GENERAL
                return if (parts[0].isNotEmpty() && parts[0].all { it in '0'..'9' }) STUDENT else STAFF
            }
        }
    }

    /** 내 정보 줄 오른쪽: "교직원 인증됨", "이메일 인증됨". */
    val status: String get() = if (affiliation == Affiliation.GENERAL) "이메일 인증됨" else "${affiliation.label} 인증됨"

    companion object {
        fun fromFields(fields: Map<String, Any?>?): EmailVerification? {
            val email = fields?.get("email") as? String ?: return null
            val affiliation = Affiliation.fromKey(fields["affiliation"] as? String) ?: return null
            return EmailVerification(email, affiliation)
        }
    }
}

class EmailVerificationException(val reason: Reason, val attemptsLeft: Int? = null) : Exception(reason.name) {
    enum class Reason { INVALID_EMAIL, TOO_SOON, DAILY_LIMIT, SEND_FAILED, MISSING, EXPIRED, TOO_MANY_ATTEMPTS, WRONG_CODE, NETWORK }

    val text: String
        get() = when (reason) {
            Reason.INVALID_EMAIL -> "이메일 주소를 다시 확인해 주세요."
            Reason.TOO_SOON -> "인증번호는 1분에 한 번 보낼 수 있어요. 잠시 뒤에 다시 해 주세요."
            Reason.DAILY_LIMIT -> "오늘은 인증번호를 더 보낼 수 없어요. 내일 다시 해 주세요."
            Reason.SEND_FAILED -> "메일을 보내지 못했어요. 주소를 확인하고 다시 해 주세요."
            Reason.MISSING -> "인증번호를 먼저 받아 주세요."
            Reason.EXPIRED -> "인증번호 시간이 지났어요. 다시 받아 주세요."
            Reason.TOO_MANY_ATTEMPTS -> "여러 번 틀렸어요. 인증번호를 다시 받아 주세요."
            Reason.NETWORK -> "인터넷 연결을 확인하고 다시 해 주세요."
            Reason.WRONG_CODE ->
                if (attemptsLeft != null) "인증번호가 맞지 않아요. ${attemptsLeft}번 더 넣을 수 있어요." else "인증번호가 맞지 않아요."
        }

    companion object {
        /** 서버 오류의 메시지 키(`emailCode.wrong` 등)에서. 모르는 키는 null. */
        fun fromMessageKey(key: String?, attemptsLeft: Int? = null): EmailVerificationException? {
            val reason = when (key) {
                "email.invalid" -> Reason.INVALID_EMAIL
                "emailCode.tooSoon" -> Reason.TOO_SOON
                "emailCode.dailyLimit" -> Reason.DAILY_LIMIT
                "emailCode.sendFailed" -> Reason.SEND_FAILED
                "emailCode.missing" -> Reason.MISSING
                "emailCode.expired" -> Reason.EXPIRED
                "emailCode.tooManyAttempts" -> Reason.TOO_MANY_ATTEMPTS
                "emailCode.wrong", "emailCode.invalid" -> Reason.WRONG_CODE
                else -> return null
            }
            return EmailVerificationException(reason, attemptsLeft)
        }
    }
}

/** 이메일 주소 모양과 인증번호 모양. 서버도 같은 규칙으로 다시 본다. */
object EmailRules {
    const val CODE_LENGTH = 6
    private val pattern = Regex("""^[a-z0-9._%+-]{1,64}@[a-z0-9-]+(\.[a-z0-9-]+)*\.[a-z]{2,}$""")

    /** 앞뒤 공백을 빼고 소문자로. 모양이 틀리면 null. */
    fun normalized(raw: String): String? {
        val email = raw.trim().lowercase()
        return email.takeIf { it.length <= 254 && pattern.matches(it) }
    }

    fun isCode(text: String): Boolean = text.length == CODE_LENGTH && text.all { it in '0'..'9' }
}

/** 인증번호 보내기·확인과 지금 인증 상태. 앱에서는 서버 함수, 미리보기·테스트에서는 메모리. 실패는 [EmailVerificationException]. */
interface EmailVerifier {
    suspend fun sendCode(email: String)
    suspend fun confirm(code: String): EmailVerification
    /** 로그인한 회원의 지금 인증. 아직 안 했으면 null. */
    suspend fun current(): EmailVerification?
}

/** 미리보기·테스트용. 번호는 언제나 [CODE]. */
class PreviewEmailVerifier(var verification: EmailVerification? = null) : EmailVerifier {
    private var pending: String? = null
    val sent = mutableListOf<String>()
    /** 다음 호출 한 번만 이 오류를 던진다. */
    var failNext: EmailVerificationException? = null

    override suspend fun sendCode(email: String) {
        failNext?.let { failNext = null; throw it }
        val normalized = EmailRules.normalized(email)
            ?: throw EmailVerificationException(EmailVerificationException.Reason.INVALID_EMAIL)
        pending = normalized
        sent += normalized
    }

    override suspend fun confirm(code: String): EmailVerification {
        failNext?.let { failNext = null; throw it }
        val email = pending ?: throw EmailVerificationException(EmailVerificationException.Reason.MISSING)
        if (code != CODE) throw EmailVerificationException(EmailVerificationException.Reason.WRONG_CODE)
        pending = null
        return EmailVerification(email, EmailVerification.Affiliation.classify(email)).also { verification = it }
    }

    override suspend fun current(): EmailVerification? = verification

    companion object {
        const val CODE = "000000"
    }
}
