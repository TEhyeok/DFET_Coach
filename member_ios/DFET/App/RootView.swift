import SwiftUI

/// 로그인 상태에 따라 첫 화면을 고른다: 로그인 → 기본 정보 → (동아대 메일 인증) → 앱.
/// 앱을 열면 로딩 화면을 `LaunchView.minimumDuration`만큼은 보여 주고 흐리게 넘긴다(로그인 화면으로는 바로 넘긴다).
struct RootView: View {
    let services: AppServices
    @Environment(SessionModel.self) private var session
    @State private var introDone = false

    var body: some View {
        let showsIntro = session.state == .loading || !introDone
        // 로그인 화면은 로딩 화면과 같은 무대(로고·사진 타일)에서 이어지므로 겹쳐 흐리지 않고 바로 바꾼다(겹치면 로고가 잠깐 흐려진다).
        let change: AnyTransition = session.state == .signedOut ? .identity : .opacity
        ZStack {
            if showsIntro {
                LaunchView()
                    .task {
                        try? await Task.sleep(for: LaunchView.minimumDuration)
                        introDone = true
                    }
                    .transition(change)
            } else {
                screen
                    .transition(change)
            }
        }
        .animation(.easeOut(duration: 0.35), value: showsIntro)
    }

    @ViewBuilder private var screen: some View {
        switch session.state {
        case .loading:
            LaunchView()
        case .signedOut:
            LoginView(usesSystemAppleButton: services.mode == .live)
        case let .onboarding(user):
            OnboardingView(model: OnboardingModel(suggestedName: user.displayName),
                           verification: EmailVerificationModel(verifier: services.emailVerifier),
                           requiresSchoolEmail: services.mode == .live)
                .id(user.uid)
        case let .ready(user, _):
            // 동아대 메일을 인증한 회원만 앱을 쓴다(2026-12-21). 미리보기 데이터 빌드는 막지 않는다.
            if services.mode == .live {
                SchoolAccessGate(verifier: services.emailVerifier) { MainTabs(services: services) }
                    .id(user.uid)
            } else {
                MainTabs(services: services)
            }
        case .offline:
            OfflineView()
        case .misconfigured:
            ConfigMissingView()
        }
    }
}

/// 로그인과 기본 정보를 마친 뒤의 세 탭(홈, 라이브러리, 분석). 탭 막대는 `DFTabBar`, 내 정보는 그 오른쪽 원형 버튼으로 여는 시트.
struct MainTabs: View {
    let services: AppServices
    @Environment(AppRouter.self) private var router

    var body: some View {
        @Bindable var router = router
        TabView(selection: $router.selectedTab) {
            TodayView(model: TodayModel(repository: services.repository, alarmSettings: services.alarmSettings),
                      records: { day in RecordsModel(repository: services.repository, day: day) })
                .tag(AppTab.today)
            LibraryView(model: LibraryModel(repository: services.repository),
                        records: { RecordsModel(repository: services.repository) })
                .tag(AppTab.library)
            AnalysisView(model: AnalysisModel(repository: services.repository))
                .tag(AppTab.analysis)
        }
        .tint(DFColor.ink)
        // 탭을 바꿀 때 가볍게 톡.
        .sensoryFeedback(.selection, trigger: router.selectedTab)
        // 밝은 화면으로 그렸다. 분석 탭(어두운 화면)에 있는 동안만 어두운 모양으로 둬 상태 표시줄 글자가 밝아진다.
        .preferredColorScheme(router.selectedTab == .analysis ? .dark : .light)
        // 로그인하거나 앱을 다시 열면 알림 예약을 오늘 기준으로 맞춘다.
        .task { await services.alarmSync.resync() }
        // 처음 들어온 회원에게 기능 안내를 한 번 보여 준다(이슈 #248). 홈 카드가 자리를 잡은 뒤에 띄운다.
        // 알림으로 스낵을 열며 들어왔으면 이번에는 띄우지 않는다.
        .task {
            try? await Task.sleep(for: .milliseconds(800))
            if router.player == nil { router.tutorial.startIfNeeded() }
        }
        .overlay {
            TutorialOverlay()
                .animation(.easeOut(duration: 0.25), value: router.tutorial.step)
        }
        // 사용 기록(이슈 #226): 본 탭과 내 정보.
        .onChange(of: router.selectedTab, initial: true) { _, tab in
            services.activity?.record(ActivityEvent(kind: .screenView, screen: ActivityEvent.Screen(tab)))
        }
        .onChange(of: router.meOpen) { _, open in
            if open { services.activity?.record(ActivityEvent(kind: .screenView, screen: .me)) }
        }
        .fullScreenCover(item: $router.player, onDismiss: {
            router.playerDidClose()
            // 스낵을 마치면 그 시간대 알림을 지운다.
            Task { await services.alarmSync.resync() }
        }) { request in
            PlayerView(model: PlayerModel(request: request, repository: services.repository,
                                          alarmSettings: services.alarmSettings,
                                          onActivity: { services.activity?.record($0) }))
        }
        .sheet(isPresented: $router.alarmSettingsOpen, onDismiss: { router.alarmSettingsClosed += 1 }) {
            AlarmSettingsView(model: AlarmSettingsModel(store: services.alarmSettings, sync: services.alarmSync))
        }
        .sheet(isPresented: $router.meOpen) {
            NavigationStack {
                MeView(alarmSettings: { AlarmSettingsModel(store: services.alarmSettings, sync: services.alarmSync) },
                       alarmStatus: { services.alarmSettings.load() },
                       emailVerification: { EmailVerificationModel(verifier: services.emailVerifier) })
            }
            .preferredColorScheme(.light)
        }
    }
}

#Preview {
    let services = AppServices.preview
    let session = services.makeSession()
    return RootView(services: services)
        .environment(AppRouter())
        .environment(session)
        .task { await session.start() }
}
