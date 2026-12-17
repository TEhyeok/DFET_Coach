package kr.co.dfet.coach.app

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kr.co.dfet.coach.app.alarm.AndroidAlarmScheduler
import kr.co.dfet.coach.app.alarm.PrefsAlarmSettingsStore
import kr.co.dfet.coach.app.data.BuildVariant
import kr.co.dfet.coach.app.data.FirebaseAuthService
import kr.co.dfet.coach.app.data.FirebaseEmailVerifier
import kr.co.dfet.coach.app.data.FirestoreActivityWriter
import kr.co.dfet.coach.app.data.FirebaseSetup
import kr.co.dfet.coach.app.data.FirestoreProfileStore
import kr.co.dfet.coach.app.data.FirestoreSnackRepository
import kr.co.dfet.coach.app.data.PreviewAuthService
import kr.co.dfet.coach.domain.ActivityLog
import kr.co.dfet.coach.domain.AlarmScheduler
import kr.co.dfet.coach.domain.AlarmSettings
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.AlarmSync
import kr.co.dfet.coach.domain.AuthService
import kr.co.dfet.coach.domain.ConsentCatalog
import kr.co.dfet.coach.domain.ConsentDocument
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.EmailVerifier
import kr.co.dfet.coach.domain.ExerciseCatalog
import kr.co.dfet.coach.domain.InMemoryProfileStore
import kr.co.dfet.coach.domain.PreviewEmailVerifier
import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.ProfileStore
import kr.co.dfet.coach.domain.SessionCatalog
import kr.co.dfet.coach.domain.SessionController
import kr.co.dfet.coach.domain.SnackProgram
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackRepository
import java.time.Instant

/**
 * 의존성을 한곳에서 만든다. Firebase 설정(google-services.json)이 있으면 Firestore, 없으면 디버그 빌드는 미리보기 데이터,
 * 릴리스 빌드는 설정 오류 화면이다(ADR-019: 설정 파일이 없을 때 실제 데이터인 척하지 않는다). iOS `AppServices`와 같다.
 */
class AppContainer(
    val mode: Mode,
    val snackRepository: SnackRepository,
    val alarmSettings: AlarmSettingsStore,
    alarmScheduler: AlarmScheduler,
    auth: AuthService?,
    profiles: ProfileStore,
    /** 가입 화면에서 펼쳐 보는 동의 문서(assets의 초안). */
    val consentDocuments: Map<ConsentDocument.Kind, ConsentDocument>,
    val clock: () -> Instant = Instant::now,
    /** 이메일 인증(이슈 #225). */
    val emailVerifier: EmailVerifier = PreviewEmailVerifier(),
    /** 사용 기록(이슈 #226). 없으면 남기지 않는다(미리보기). */
    val activity: ActivityLog? = null,
) {
    enum class Mode { LIVE, PREVIEW, MISCONFIGURED }

    val alarmSync = AlarmSync(snackRepository, alarmSettings, alarmScheduler, clock)

    /** 로그인·저장처럼 화면이 바뀌어도 끊기면 안 되는 일. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * 로그아웃하면 이 기기의 알림 설정을 처음으로 되돌리고 예약을 지운다.
     * 가입 때 알림 받기를 고르면 켠다(권한은 기본 정보 화면이 먼저 묻는다. 거절해도 켜 두고 설정 화면에서 안내한다).
     */
    val session = SessionController(
        auth = auth,
        profiles = profiles,
        onSignedIn = { activity?.signedIn() },
        onSignedOut = {
            alarmSettings.save(AlarmSettings())
            alarmSync.resync()
        },
        onAlarmOptIn = {
            alarmSettings.save(alarmSettings.load().copy(enabled = true))
            alarmSync.resync()
        },
    )

    companion object {
        @Volatile private var instance: AppContainer? = null

        /** 앱 전체에서 하나만 쓴다(화면이 바뀌어도 로그인·기록이 남도록). */
        fun get(context: Context): AppContainer = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        /** "2.1.0 (210)" */
        private fun appVersion(app: Context): String = runCatching {
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})".take(32)
        }.getOrDefault("0")

        private fun create(app: Context): AppContainer {
            fun asset(name: String) = app.assets.open(name).bufferedReader().use { it.readText() }
            val catalog = ExerciseCatalog.decode(asset(ExerciseCatalog.ASSET_NAME))
            val sessions = SessionCatalog.decode(asset(SessionCatalog.ASSET_NAME))
            val program = SnackProgram.decode(asset(SnackProgram.ASSET_NAME))
            val consent = ConsentCatalog.decode(asset(ConsentCatalog.ASSET_NAME))
            val settings = PrefsAlarmSettingsStore(app)
            val scheduler = AndroidAlarmScheduler(app)
            // 미리보기는 기록이 시작된 날부터 지난 평일마다 아침 스낵을 한 것으로 채운다(기록 탭 달력이 비지 않게).
            // 앞으로 올 날과, 홈·분석이 읽지 않는 그 앞의 날은 비운다(완료 화면의 연속 일수도 같게).
            val preview = PreviewSnackRepository(
                catalog, sessions, program, settings,
                seedDays = {
                    it >= SnackInsights.HISTORY_START && it <= DayKey.of(Instant.now()) && DayKey.isoWeekday(it) <= 5
                },
            )
            return when {
                FirebaseSetup.configureIfPossible(app) -> AppContainer(
                    Mode.LIVE,
                    FirestoreSnackRepository(catalog, sessions, program, settings) { FirebaseAuth.getInstance().currentUser?.uid },
                    settings, scheduler, FirebaseAuthService(app, CurrentActivity::get), FirestoreProfileStore(), consent,
                    emailVerifier = FirebaseEmailVerifier(),
                    activity = ActivityLog(
                        currentUid = { FirebaseAuth.getInstance().currentUser?.uid },
                        appVersion = appVersion(app),
                        write = FirestoreActivityWriter::write,
                    ),
                )
                BuildVariant.PREVIEW_WITHOUT_FIREBASE ->
                    AppContainer(Mode.PREVIEW, preview, settings, scheduler, PreviewAuthService(), InMemoryProfileStore(), consent)
                else -> AppContainer(Mode.MISCONFIGURED, preview, settings, scheduler, null, InMemoryProfileStore(), consent)
            }
        }
    }
}

/** 기능 안내(이슈 #248)를 본 적 있는지 SharedPreferences에 둔다. 로그아웃해도 지우지 않는다(같은 기기). */
class PrefsTutorialStore(context: Context) : kr.co.dfet.coach.domain.TutorialStore {
    private val prefs = context.applicationContext.getSharedPreferences("dfet_tutorial", Context.MODE_PRIVATE)
    override val done: Boolean get() = prefs.getBoolean(KEY, false)
    override fun markDone() = prefs.edit().putBoolean(KEY, true).apply()

    private companion object {
        const val KEY = "v1_done"
    }
}
