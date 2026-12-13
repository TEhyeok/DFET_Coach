package kr.co.dfet.coach.app

import android.content.Context
import kr.co.dfet.coach.app.alarm.AndroidAlarmScheduler
import kr.co.dfet.coach.app.alarm.PrefsAlarmSettingsStore
import kr.co.dfet.coach.domain.AlarmScheduler
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.AlarmSync
import kr.co.dfet.coach.domain.ExerciseCatalog
import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.SnackProgram
import kr.co.dfet.coach.domain.SnackRepository
import java.time.Instant

/** 의존성을 한곳에서 만든다. PR 4에서 Firestore 저장소로 바꾼다. */
class AppContainer(
    val snackRepository: SnackRepository,
    val alarmSettings: AlarmSettingsStore,
    alarmScheduler: AlarmScheduler,
    val clock: () -> Instant = Instant::now,
) {
    val alarmSync = AlarmSync(snackRepository, alarmSettings, alarmScheduler, clock)

    companion object {
        @Volatile private var instance: AppContainer? = null

        /** 앱 전체에서 하나만 쓴다(화면이 바뀌어도 기록이 남도록). */
        fun get(context: Context): AppContainer = instance ?: synchronized(this) {
            instance ?: run {
                val app = context.applicationContext
                fun asset(name: String) = app.assets.open(name).bufferedReader().use { it.readText() }
                val settings = PrefsAlarmSettingsStore(app)
                val repository = PreviewSnackRepository(
                    catalog = ExerciseCatalog.decode(asset(ExerciseCatalog.ASSET_NAME)),
                    program = SnackProgram.decode(asset(SnackProgram.ASSET_NAME)),
                    settings = settings,
                )
                AppContainer(repository, settings, AndroidAlarmScheduler(app)).also { instance = it }
            }
        }
    }
}
