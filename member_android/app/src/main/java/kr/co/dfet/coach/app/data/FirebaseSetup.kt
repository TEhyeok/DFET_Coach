package kr.co.dfet.coach.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck

/**
 * Firebase를 켠다(ADR-019). google-services.json은 커밋하지 않는다: 주인이 app/에 두면 google-services 플러그인이
 * 설정 값을 만들고, 앱이 시작할 때 Firebase가 켜진다. 값은 읽지도 출력하지도 않는다.
 */
object FirebaseSetup {
    /** 설정이 있으면 App Check를 붙이고 true. 없으면 false(디버그는 미리보기, 릴리스는 설정 오류 화면). */
    fun configureIfPossible(context: Context): Boolean {
        val app = FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(context) ?: return false
        FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(BuildVariant.appCheckProviderFactory())
        return true
    }
}
