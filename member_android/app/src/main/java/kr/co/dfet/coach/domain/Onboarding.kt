package kr.co.dfet.coach.domain

/**
 * 회원 #2 기본 정보 입력 상태. 한 화면에 질문 하나씩 다섯 단계: 이름 → 출생 연도(선택) → 소속(선택) → 동의 → 이메일 인증(건너뛸 수 있음, 이슈 #225).
 * iOS `OnboardingModel`과 같은 규칙이다.
 */
data class OnboardingDraft(
    val step: Step = Step.NAME,
    val name: String = "",
    val birthYear: Int? = null,
    val affiliation: Affiliation? = null,
    val agreedTerms: Boolean = false,
    val agreedPrivacy: Boolean = false,
    /** 출생 연도·소속 수집·이용(선택). 동의하지 않으면 고른 값을 저장하지 않는다. */
    val agreedOptionalInfo: Boolean = false,
    /** 처음에는 꺼져 있다(옵트인). */
    val alarmOptIn: Boolean = false,
) {
    enum class Step { NAME, BIRTH_YEAR, AFFILIATION, CONSENT, EMAIL }

    val stepNumber: Int get() = step.ordinal + 1
    val stepCount: Int get() = Step.entries.size
    val isLastStep: Boolean get() = step == Step.EMAIL

    /** 이름과 필수 동의만 막는다. 출생 연도·소속은 비워 두고 넘어갈 수 있다. */
    val canContinue: Boolean
        get() = when (step) {
            Step.NAME -> OnboardingRules.normalizedName(name) != null
            Step.BIRTH_YEAR, Step.AFFILIATION, Step.EMAIL -> true
            Step.CONSENT -> agreedTerms && agreedPrivacy
        }

    val allAgreed: Boolean get() = agreedTerms && agreedPrivacy && agreedOptionalInfo && alarmOptIn

    /** '모두 동의'는 선택 항목(출생 연도·소속, 운동 알림)까지 함께 바꾼다. */
    fun withAllAgreed(on: Boolean): OnboardingDraft =
        copy(agreedTerms = on, agreedPrivacy = on, agreedOptionalInfo = on, alarmOptIn = on)

    fun next(): OnboardingDraft = if (canContinue && !isLastStep) copy(step = Step.entries[step.ordinal + 1]) else this

    fun back(): OnboardingDraft = if (step.ordinal > 0) copy(step = Step.entries[step.ordinal - 1]) else this

    /** 마지막 단계에서 낼 가입 정보. 이름이나 필수 동의가 빠졌으면 null. 출생 연도·소속은 선택 동의를 했을 때만 넣는다. */
    val profile: MemberProfile?
        get() {
            val name = OnboardingRules.normalizedName(name) ?: return null
            if (!agreedTerms || !agreedPrivacy) return null
            return MemberProfile(
                name,
                birthYear = if (agreedOptionalInfo) birthYear else null,
                affiliation = if (agreedOptionalInfo) affiliation else null,
                optionalInfoVersion = if (agreedOptionalInfo) ConsentVersion.OPTIONAL_INFO else null,
                alarmOptIn = alarmOptIn,
            )
        }

    companion object {
        fun start(displayName: String?) = OnboardingDraft(name = OnboardingRules.suggestedName(displayName))
    }
}
