package kr.co.dfet.coach.app.data

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/** 디버그 빌드에서만 다른 것. 릴리스는 src/release의 같은 이름 파일. */
object BuildVariant {
    /** google-services.json이 없으면 미리보기 모드(가짜 로그인·메모리 기록)로 연다. */
    const val PREVIEW_WITHOUT_FIREBASE = true

    /** App Check 디버그 토큰. Logcat에 찍힌 토큰을 Firebase 콘솔에 등록한다(강제 전에는 없어도 된다, DF-386). */
    fun appCheckProviderFactory(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
}
