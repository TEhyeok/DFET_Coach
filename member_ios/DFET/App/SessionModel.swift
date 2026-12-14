import Foundation
import Observation

/// 로그인 → 기본 정보 → 앱 순서를 정한다. Android `SessionController`와 같다.
@MainActor
@Observable
final class SessionModel {
    enum State: Equatable {
        case loading
        case signedOut
        /// 로그인했지만 가입 정보(이름·동의)를 아직 안 냈다.
        case onboarding(AuthUser)
        case ready(AuthUser, MemberProfile)
        /// 가입 정보를 읽지 못했다(인터넷 연결). 다시 시도를 보여 준다.
        case offline(AuthUser)
        /// 릴리스 빌드인데 Firebase 설정 파일이 없다.
        case misconfigured
    }

    private(set) var state: State = .loading
    private(set) var isWorking = false
    /// 로그인 화면·기본 정보 화면 아래에 보여 줄 안내.
    var message: String?

    private let auth: (any AuthService)?
    private let profiles: any ProfileStore
    private let onSignedOut: @MainActor () async -> Void
    private let onAlarmOptIn: @MainActor () async -> Void

    /// `auth`가 nil이면 설정 오류 상태가 된다.
    init(auth: (any AuthService)?, profiles: any ProfileStore,
         onSignedOut: @escaping @MainActor () async -> Void = {},
         onAlarmOptIn: @escaping @MainActor () async -> Void = {}) {
        self.auth = auth
        self.profiles = profiles
        self.onSignedOut = onSignedOut
        self.onAlarmOptIn = onAlarmOptIn
    }

    var profile: MemberProfile? {
        if case let .ready(_, profile) = state { return profile }
        return nil
    }

    /// 앱을 열 때 한 번. 남아 있는 로그인이 있으면 가입 정보를 읽는다.
    func start() async {
        guard state == .loading else { return }
        guard let auth else {
            state = .misconfigured
            return
        }
        guard let user = auth.currentUser else {
            state = .signedOut
            return
        }
        await load(user)
    }

    func signIn(_ request: SignInRequest) async {
        guard let auth, !isWorking else { return }
        isWorking = true
        message = nil
        defer { isWorking = false }
        do {
            let user = try await auth.signIn(request)
            try await profiles.recordSignIn(user)
            await load(user)
        } catch SignInError.cancelled {
            return
        } catch SignInError.unavailable {
            message = "이 빌드에는 \(request.provider == .google ? "Google" : "Apple") 로그인 설정이 없어요."
        } catch {
            // 회원 문서를 못 만들었으면 반쯤 로그인된 상태를 남기지 않는다.
            try? auth.signOut()
            message = "로그인하지 못했어요. 인터넷 연결을 확인하고 다시 해 주세요."
        }
    }

    /// 기본 정보를 저장하고 앱으로 들어간다. 저장하지 못하면 false.
    func completeOnboarding(_ profile: MemberProfile) async -> Bool {
        guard case let .onboarding(user) = state, !isWorking else { return false }
        isWorking = true
        message = nil
        defer { isWorking = false }
        do {
            try await profiles.saveProfile(profile, uid: user.uid)
        } catch {
            message = "저장하지 못했어요. 인터넷 연결을 확인하고 다시 해 주세요."
            return false
        }
        if profile.alarmOptIn { await onAlarmOptIn() }
        state = .ready(user, profile)
        return true
    }

    func retry() async {
        guard case let .offline(user) = state else { return }
        state = .loading
        await load(user)
    }

    /// 로그아웃하면 이 기기의 알림 예약과 알림 설정도 지운다.
    func signOut() async {
        try? auth?.signOut()
        await onSignedOut()
        message = nil
        state = .signedOut
    }

    private func load(_ user: AuthUser) async {
        do {
            if let profile = try await profiles.profile(uid: user.uid) {
                state = .ready(user, profile)
            } else {
                state = .onboarding(user)
            }
        } catch {
            state = .offline(user)
        }
    }
}
