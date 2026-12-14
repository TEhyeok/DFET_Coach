package kr.co.dfet.coach.app.data

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** 릴리스 빌드에서만 다른 것. 디버그는 src/debug의 같은 이름 파일. */
object BuildVariant {
    /** 설정 파일이 없으면 미리보기 데이터로 대신하지 않고 설정 오류 화면을 보여 준다(ADR-019). */
    const val PREVIEW_WITHOUT_FIREBASE = false

    fun appCheckProviderFactory(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()
}
