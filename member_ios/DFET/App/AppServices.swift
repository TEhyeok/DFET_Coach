@preconcurrency import FirebaseAuth
import Foundation

/// 의존성을 한곳에서 만든다. Firebase 설정 파일이 있으면 Firestore, 없으면 디버그 빌드는 미리보기 데이터,
/// 릴리스 빌드는 설정 오류 화면이다(ADR-019: 설정 파일이 없을 때 실제 데이터인 척하지 않는다).
struct AppServices: Sendable {
    enum Mode: Sendable, Equatable {
        case live, preview, misconfigured
    }

    let mode: Mode
    let alarmSettings: any AlarmSettingsStore
    let repository: any SnackRepository
    let alarmSync: AlarmSync
    let auth: (any AuthService)?
    let profiles: any ProfileStore
    /// 이메일 인증(이슈 #225).
    let emailVerifier: any EmailVerifier
    /// 사용 기록(이슈 #226). 없으면 남기지 않는다(미리보기·테스트).
    let activity: ActivityLog?

    init(mode: Mode, alarmSettings: any AlarmSettingsStore, repository: any SnackRepository,
         scheduler: any AlarmScheduler, auth: (any AuthService)?, profiles: any ProfileStore,
         emailVerifier: any EmailVerifier = PreviewEmailVerifier(), activity: ActivityLog? = nil) {
        self.mode = mode
        self.alarmSettings = alarmSettings
        self.repository = repository
        self.alarmSync = AlarmSync(repository: repository, settings: alarmSettings, scheduler: scheduler)
        self.auth = auth
        self.profiles = profiles
        self.emailVerifier = emailVerifier
        self.activity = activity
    }

    @MainActor
    static func make() -> AppServices {
        let settings = UserDefaultsAlarmSettingsStore()
        let scheduler = UserNotificationScheduler()
        if FirebaseBootstrap.configureIfPossible() {
            let repository = FirestoreSnackRepository(settings: settings, currentUID: { Auth.auth().currentUser?.uid })
            return AppServices(mode: .live, alarmSettings: settings, repository: repository, scheduler: scheduler,
                               auth: FirebaseAuthService(), profiles: FirestoreProfileStore(),
                               emailVerifier: FirebaseEmailVerifier(),
                               activity: ActivityLog(currentUID: { Auth.auth().currentUser?.uid },
                                                     write: FirestoreActivityWriter.write))
        }
        #if DEBUG
        // 미리보기 기록: 기록이 시작된 날부터 오늘까지 평일 아침마다 한 것으로 채운다(운동 기록 달력에 앞으로 올 날이
        // 차지 않게, 그 앞의 날은 홈·분석이 읽지 않으니 완료 화면의 연속 일수도 같게).
        let today = DayKey.string(from: Date())
        let repository = PreviewSnackRepository(settings: settings, seedDays: {
            $0 >= SnackInsights.historyStart && $0 <= today && DayKey.isoWeekday($0) <= 5
        })
        return AppServices(mode: .preview, alarmSettings: settings, repository: repository,
                           scheduler: scheduler, auth: PreviewAuthService(), profiles: InMemoryProfileStore())
        #else
        return AppServices(mode: .misconfigured, alarmSettings: settings, repository: PreviewSnackRepository(settings: settings),
                           scheduler: NoAlarmScheduler(), auth: nil, profiles: InMemoryProfileStore())
        #endif
    }

    /// SwiftUI 미리보기용: 로그인과 가입 정보가 끝난 상태로 바로 앱 화면을 연다. 기기에 아무것도 남기지 않는다.
    @MainActor
    static var preview: AppServices {
        AppServices(mode: .preview,
                    alarmSettings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true)),
                    repository: PreviewSnackRepository(),
                    scheduler: NoAlarmScheduler(),
                    auth: PreviewAuthService(signedIn: true),
                    profiles: InMemoryProfileStore(profiles: [PreviewAuthService.member.uid: .preview]))
    }

    /// 로그아웃하면 이 기기의 알림 설정을 처음으로 되돌리고 예약을 지운다.
    /// 가입 때 알림 받기를 고르면 권한을 묻고 켠다(거절해도 켜 두고 설정 화면에서 안내한다. 알림 설정 화면과 같다).
    @MainActor
    func makeSession() -> SessionModel {
        let settings = alarmSettings
        let sync = alarmSync
        let activity = activity
        return SessionModel(
            auth: auth,
            profiles: profiles,
            onSignedIn: { activity?.signedIn() },
            onSignedOut: {
                settings.save(AlarmSettings())
                await sync.resync()
            },
            onAlarmOptIn: {
                _ = await NotificationPermission.request()
                var current = settings.load()
                current.enabled = true
                settings.save(current)
                await sync.resync()
            }
        )
    }
}

struct NoAlarmScheduler: AlarmScheduler {
    func replace(_ requests: [AlarmRequest]) async {}
}
