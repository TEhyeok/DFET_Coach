package kr.co.dfet.coach.app.data

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthCredential
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import kr.co.dfet.coach.domain.AuthService
import kr.co.dfet.coach.domain.AuthUser
import kr.co.dfet.coach.domain.SignInException
import kr.co.dfet.coach.domain.SignInProvider
import kr.co.dfet.coach.domain.SignInRequest

/**
 * Firebase Auth 로그인. Google은 Credential Manager 창, Apple은 Firebase 웹 로그인(OAuthProvider)을 띄운다.
 * 창은 [activity]가 돌려주는 지금 화면 위에 뜬다.
 */
class FirebaseAuthService(
    private val context: Context,
    private val activity: () -> Activity?,
) : AuthService {
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()

    /** 탈퇴 전 Apple로 다시 로그인했을 때 받은 토큰. 계정을 지우기 전에 Apple 토큰을 철회하는 데 쓴다. */
    private var appleAccessToken: String? = null

    override val currentUser: AuthUser? get() = auth.currentUser?.toAuthUser(null)

    override suspend fun signIn(request: SignInRequest): AuthUser {
        val host = activity() ?: throw SignInException(SignInException.Reason.UNAVAILABLE)
        val result = when (request) {
            SignInRequest.GOOGLE -> {
                val credential = GoogleAuthProvider.getCredential(googleIdToken(host), null)
                auth.signInWithCredential(credential).await()
            }
            SignInRequest.APPLE -> appleSignIn(host)
        }
        val user = result.user ?: throw SignInException(SignInException.Reason.MISSING_TOKEN)
        return user.toAuthUser(request.provider)
    }

    override suspend fun signOut() {
        auth.signOut()
        clearGoogleCredential()
    }

    /** 계정을 지우려면 최근 로그인이 필요하다. 연결된 로그인 수단(Apple 먼저)으로 다시 로그인한다. */
    override suspend fun reauthenticate() {
        val user = auth.currentUser ?: throw SignInException(SignInException.Reason.MISSING_TOKEN)
        val host = activity() ?: throw SignInException(SignInException.Reason.UNAVAILABLE)
        val providers = user.providerData.map { it.providerId }.toSet()
        appleAccessToken = null
        when {
            "apple.com" in providers -> {
                val result = withAppleCancel { user.startActivityForReauthenticateWithProvider(host, appleProvider()).await() }
                appleAccessToken = (result.credential as? OAuthCredential)?.accessToken
            }
            "google.com" in providers -> user.reauthenticate(GoogleAuthProvider.getCredential(googleIdToken(host), null)).await()
            else -> throw SignInException(SignInException.Reason.UNAVAILABLE)
        }
    }

    /**
     * Apple 로그인이면 토큰을 먼저 철회하고(앱스토어 요구), 기존 앱과 같은 서버 함수 `deleteOwnAccount`로 계정을 지운다.
     * 서버가 `users/{uid}`와 그 아래 기록(기존 앱 기록 포함), 올린 파일, 로그인 계정까지 지운다.
     */
    override suspend fun deleteCurrentUser() {
        if (auth.currentUser == null) return
        // 철회가 실패해도(예: Firebase 콘솔 Apple 설정에 키가 없을 때) 탈퇴는 멈추지 않는다.
        // 멈추면 앱이 지운 가입 정보만 사라지고 계정은 남는다.
        appleAccessToken?.let { token ->
            runCatching { auth.revokeAccessToken(token).await() }
                .onFailure { Log.w("DfetAuth", "apple revoke failed", it) }
        }
        appleAccessToken = null
        FirebaseFunctions.getInstance(FUNCTIONS_REGION).getHttpsCallable("deleteOwnAccount").call().await()
        // 계정은 서버에서 이미 지워졌다. 이 기기에 남은 로그인만 정리한다.
        auth.signOut()
        clearGoogleCredential()
    }

    /** 다음 로그인 때 Google 계정을 다시 고르게 한다. 실패해도 로그아웃은 끝난 것이다. */
    private suspend fun clearGoogleCredential() {
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
            .onFailure { Log.w(TAG, "clearCredentialState failed", it) }
    }

    /** google-services 플러그인이 google-services.json에서 만드는 웹 클라이언트 ID. 없으면 이 빌드에 Google 설정이 없다. */
    @SuppressLint("DiscouragedApi")
    private suspend fun googleIdToken(host: Activity): String {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) throw SignInException(SignInException.Reason.UNAVAILABLE)
        val option = GetSignInWithGoogleOption.Builder(context.getString(resId)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            CredentialManager.create(host).getCredential(host, request).credential
        } catch (e: GetCredentialCancellationException) {
            throw SignInException(SignInException.Reason.CANCELLED, e)
        }
        if (credential !is CustomCredential) throw SignInException(SignInException.Reason.MISSING_TOKEN)
        // 버튼형 로그인은 라이브러리 버전에 따라 type 문자열이 달라서, type 대신 내용을 읽어 본다.
        return try {
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        } catch (e: GoogleIdTokenParsingException) {
            throw SignInException(SignInException.Reason.MISSING_TOKEN, e)
        }
    }

    /** Apple은 Android 앱이 없어 웹 로그인을 쓴다. Firebase 콘솔의 Apple 제공업체(서비스 ID)가 필요하다. */
    private suspend fun appleSignIn(host: Activity): AuthResult = withAppleCancel {
        (auth.pendingAuthResult ?: auth.startActivityForSignInWithProvider(host, appleProvider())).await()
    }

    private fun appleProvider(): OAuthProvider = OAuthProvider.newBuilder("apple.com").setScopes(listOf("email", "name")).build()

    /** 웹 로그인 창을 닫으면 [SignInException.Reason.CANCELLED]. */
    private suspend fun <T> withAppleCancel(block: suspend () -> T): T = try {
        block()
    } catch (e: FirebaseAuthException) {
        if (e.errorCode == "ERROR_WEB_CONTEXT_CANCELED") throw SignInException(SignInException.Reason.CANCELLED, e)
        throw e
    }

    private fun FirebaseUser.toAuthUser(provider: SignInProvider?) = AuthUser(
        uid = uid,
        email = email,
        displayName = displayName,
        provider = provider ?: providerData.firstNotNullOfOrNull { SignInProvider.fromFirebaseProviderId(it.providerId) },
    )

    private companion object {
        const val TAG = "DfetAuth"

        /** `deleteOwnAccount`가 있는 리전(functions/index.js). */
        const val FUNCTIONS_REGION = "asia-northeast3"
    }
}
