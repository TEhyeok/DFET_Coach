package kr.co.dfet.coach.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 첫 화면을 정하는 로그인 상태. */
sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState

    /** 로그인했지만 가입 정보(이름·동의)를 아직 안 냈다. */
    data class Onboarding(val user: AuthUser) : SessionState
    data class Ready(val user: AuthUser, val profile: MemberProfile) : SessionState

    /** 가입 정보를 읽지 못했다(인터넷 연결). 다시 시도를 보여 준다. */
    data class Offline(val user: AuthUser) : SessionState

    /** 릴리스 빌드인데 Firebase 설정 파일이 없다. */
    data object Misconfigured : SessionState
}

/** [message]는 로그인·기본 정보 화면 아래에 보여 줄 안내. */
data class SessionUi(
    val state: SessionState = SessionState.Loading,
    val working: Boolean = false,
    val message: String? = null,
) {
    val profile: MemberProfile? get() = (state as? SessionState.Ready)?.profile
}

/**
 * 로그인 → 기본 정보 → 앱 순서를 정한다. iOS `SessionModel`과 같다.
 * 앱 전체에서 하나(AppContainer)를 쓰고, 화면은 메인 스레드에서 부른다.
 * [auth]가 null이면 설정 오류 상태가 된다.
 */
class SessionController(
    private val auth: AuthService?,
    private val profiles: ProfileStore,
    private val onSignedOut: suspend () -> Unit = {},
    private val onAlarmOptIn: suspend () -> Unit = {},
) {
    private val _ui = MutableStateFlow(SessionUi())
    val ui: StateFlow<SessionUi> = _ui.asStateFlow()

    private val state: SessionState get() = _ui.value.state

    /** 앱을 열 때 한 번. 남아 있는 로그인이 있으면 가입 정보를 읽는다. */
    suspend fun start() {
        if (state != SessionState.Loading) return
        val auth = auth ?: return set(SessionState.Misconfigured)
        val user = auth.currentUser ?: return set(SessionState.SignedOut)
        load(user)
    }

    suspend fun signIn(request: SignInRequest) {
        val auth = auth ?: return
        if (_ui.value.working) return
        _ui.update { it.copy(working = true, message = null) }
        try {
            val user = auth.signIn(request)
            profiles.recordSignIn(user)
            load(user)
        } catch (e: SignInException) {
            when (e.reason) {
                SignInException.Reason.CANCELLED -> Unit
                SignInException.Reason.UNAVAILABLE -> showMessage("이 빌드에는 ${request.label} 로그인 설정이 없어요.")
                SignInException.Reason.MISSING_TOKEN -> failSignIn(auth)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            failSignIn(auth)
        } finally {
            _ui.update { it.copy(working = false) }
        }
    }

    /** 기본 정보를 저장하고 앱으로 들어간다. 저장하지 못하면 false. */
    suspend fun completeOnboarding(profile: MemberProfile): Boolean {
        val user = (state as? SessionState.Onboarding)?.user ?: return false
        if (_ui.value.working) return false
        _ui.update { it.copy(working = true, message = null) }
        try {
            profiles.saveProfile(profile, user.uid)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _ui.update { it.copy(working = false, message = "저장하지 못했어요. 인터넷 연결을 확인하고 다시 해 주세요.") }
            return false
        }
        if (profile.alarmOptIn) onAlarmOptIn()
        _ui.update { it.copy(state = SessionState.Ready(user, profile), working = false) }
        return true
    }

    suspend fun retry() {
        val user = (state as? SessionState.Offline)?.user ?: return
        set(SessionState.Loading)
        load(user)
    }

    /** 로그아웃하면 이 기기의 알림 예약과 알림 설정도 지운다. */
    suspend fun signOut() {
        runCatching { auth?.signOut() }
        onSignedOut()
        _ui.update { SessionUi(state = SessionState.SignedOut) }
    }

    private suspend fun load(user: AuthUser) {
        val next = try {
            profiles.profile(user.uid)?.let { SessionState.Ready(user, it) } ?: SessionState.Onboarding(user)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            SessionState.Offline(user)
        }
        set(next)
    }

    /** 회원 문서를 못 만들었으면 반쯤 로그인된 상태를 남기지 않는다. */
    private suspend fun failSignIn(auth: AuthService) {
        runCatching { auth.signOut() }
        showMessage("로그인하지 못했어요. 인터넷 연결을 확인하고 다시 해 주세요.")
    }

    private fun showMessage(text: String) = _ui.update { it.copy(message = text) }

    private fun set(state: SessionState) = _ui.update { it.copy(state = state) }

    private val SignInRequest.label: String
        get() = when (this) {
            SignInRequest.GOOGLE -> "Google"
            SignInRequest.APPLE -> "Apple"
        }
}
