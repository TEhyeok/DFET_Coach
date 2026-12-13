package kr.co.dfet.coach.app

import android.content.Context
import kr.co.dfet.coach.domain.ExerciseCatalog
import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.SnackRepository
import java.time.Instant

/** 의존성을 한곳에서 만든다. PR 4에서 Firestore 저장소로 바꾼다. */
class AppContainer(
    val snackRepository: SnackRepository,
    val clock: () -> Instant = Instant::now,
) {
    companion object {
        @Volatile private var instance: AppContainer? = null

        /** 앱 전체에서 하나만 쓴다(화면이 바뀌어도 기록이 남도록). */
        fun get(context: Context): AppContainer = instance ?: synchronized(this) {
            instance ?: run {
                val text = context.applicationContext.assets.open(ExerciseCatalog.ASSET_NAME)
                    .bufferedReader().use { it.readText() }
                AppContainer(PreviewSnackRepository(ExerciseCatalog.decode(text))).also { instance = it }
            }
        }
    }
}
