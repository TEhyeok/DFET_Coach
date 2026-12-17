import Foundation
import Observation

/// 회원 #2 기본 정보. 한 화면에 질문 하나씩 다섯 단계: 이름 → 출생 연도(선택) → 소속(선택) → 동의 → 이메일 인증(건너뛸 수 있음, 이슈 #225).
/// Android `OnboardingDraft`와 같다.
@MainActor
@Observable
final class OnboardingModel {
    enum Step: Int, CaseIterable {
        case name, birthYear, affiliation, consent, email
    }

    private(set) var step: Step = .name
    var name: String
    var birthYear: Int?
    var affiliation: Affiliation?
    var agreedTerms = false
    var agreedPrivacy = false
    /// 출생 연도·소속 수집·이용(선택). 동의하지 않으면 고른 값을 저장하지 않는다.
    var agreedOptionalInfo = false
    /// 처음에는 꺼져 있다(옵트인).
    var alarmOptIn = false
    let birthYears: [Int]

    init(suggestedName: String?, currentYear: Int = DayKey.calendar.component(.year, from: Date())) {
        name = OnboardingRules.suggestedName(suggestedName)
        birthYears = OnboardingRules.birthYears(currentYear: currentYear)
    }

    var stepNumber: Int { step.rawValue + 1 }
    var stepCount: Int { Step.allCases.count }
    var isLastStep: Bool { step == .email }

    /// 이름과 필수 동의만 막는다. 출생 연도·소속은 비워 두고 넘어갈 수 있다.
    var canContinue: Bool {
        switch step {
        case .name: OnboardingRules.normalizedName(name) != nil
        case .birthYear, .affiliation, .email: true
        case .consent: agreedTerms && agreedPrivacy
        }
    }

    var allAgreed: Bool { agreedTerms && agreedPrivacy && agreedOptionalInfo && alarmOptIn }

    /// '모두 동의'는 선택 항목(출생 연도·소속, 운동 알림)까지 함께 바꾼다.
    func setAllAgreed(_ on: Bool) {
        agreedTerms = on
        agreedPrivacy = on
        agreedOptionalInfo = on
        alarmOptIn = on
    }

    func next() {
        guard canContinue, let next = Step(rawValue: step.rawValue + 1) else { return }
        step = next
    }

    func back() {
        guard let previous = Step(rawValue: step.rawValue - 1) else { return }
        step = previous
    }

    /// 마지막 단계(이메일 인증, 건너뛰어도 된다)에서 낼 가입 정보. 이름이나 필수 동의가 빠졌으면 nil.
    /// 출생 연도·소속은 선택 동의를 했을 때만 넣는다.
    var profile: MemberProfile? {
        guard let name = OnboardingRules.normalizedName(name), agreedTerms, agreedPrivacy else { return nil }
        return MemberProfile(
            name: name,
            birthYear: agreedOptionalInfo ? birthYear : nil,
            affiliation: agreedOptionalInfo ? affiliation : nil,
            optionalInfoVersion: agreedOptionalInfo ? ConsentVersion.optionalInfo : nil,
            alarmOptIn: alarmOptIn
        )
    }
}
