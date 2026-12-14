package kr.co.dfet.coach.app.data

import kr.co.dfet.coach.domain.AuthService
import kr.co.dfet.coach.domain.AuthUser
import kr.co.dfet.coach.domain.SignInException
import kr.co.dfet.coach.domain.SignInProvider
import kr.co.dfet.coach.domain.SignInRequest

/**
 * google-services.json 없이 화면을 볼 때 쓰는 가짜 로그인(디버그 빌드).
 * 어떤 버튼을 눌러도 같은 미리보기 회원으로 들어가고, 기기 밖으로 아무것도 보내지 않는다.
 */
class PreviewAuthService : AuthService {
    override var currentUser: AuthUser? = null
        private set

    override suspend fun signIn(request: SignInRequest): AuthUser = MEMBER.copy(provider = request.provider).also { currentUser = it }

    override suspend fun signOut() {
        currentUser = null
    }

    override suspend fun reauthenticate() {
        if (currentUser == null) throw SignInException(SignInException.Reason.MISSING_TOKEN)
    }

    override suspend fun deleteCurrentUser() {
        currentUser = null
    }

    companion object {
        val MEMBER = AuthUser("preview-member", "preview@example.test", "미리보기 회원", SignInProvider.GOOGLE)
    }
}
