package kr.co.dfet.coach.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.co.dfet.coach.domain.ActivityEvent
import kr.co.dfet.coach.domain.AuthUser
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.SessionState
import kr.co.dfet.coach.domain.SessionUi
import kr.co.dfet.coach.feature.account.ConfigMissingScreen
import kr.co.dfet.coach.feature.account.EmailVerificationViewModel
import kr.co.dfet.coach.feature.account.LaunchMosaic
import kr.co.dfet.coach.feature.account.LaunchScreen
import kr.co.dfet.coach.feature.account.LoginScreen
import kr.co.dfet.coach.feature.account.OfflineScreen
import kr.co.dfet.coach.feature.account.OnboardingScreen
import kr.co.dfet.coach.feature.account.OnboardingViewModel
import kr.co.dfet.coach.feature.account.SchoolAccessGate
import kr.co.dfet.coach.feature.alarm.AlarmSettingsScreen
import kr.co.dfet.coach.feature.alarm.AlarmSettingsViewModel
import kr.co.dfet.coach.feature.analysis.AnalysisScreen
import kr.co.dfet.coach.feature.analysis.AnalysisViewModel
import kr.co.dfet.coach.feature.library.LibraryScreen
import kr.co.dfet.coach.feature.library.LibraryViewModel
import kr.co.dfet.coach.feature.me.MeScreen
import kr.co.dfet.coach.feature.player.PlayerPhase
import kr.co.dfet.coach.feature.player.PlayerScreen
import kr.co.dfet.coach.feature.player.PlayerViewModel
import kr.co.dfet.coach.feature.records.RecordsScreen
import kr.co.dfet.coach.feature.records.RecordsViewModel
import kr.co.dfet.coach.feature.today.TodayScreen
import kr.co.dfet.coach.feature.today.TodayViewModel
import kr.co.dfet.coach.ui.components.DfIcons
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.TutorialStep
import kr.co.dfet.coach.feature.tutorial.ProvideTutorialTargets
import kr.co.dfet.coach.feature.tutorial.TutorialOverlay
import kr.co.dfet.coach.feature.tutorial.TutorialTargets
import kr.co.dfet.coach.feature.tutorial.tutorialTarget
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.SystemBarIcons

/** 로그인 상태에 따라 첫 화면을 고른다: 로그인 → 기본 정보 → (동아대 메일 인증) → 앱. iOS `RootView`와 같다. */
@Composable
fun DfetApp(router: AppRouter, container: AppContainer) {
    val session by container.session.ui.collectAsStateWithLifecycle()
    // 로그인·저장은 화면이 바뀌어도 끊기지 않게 앱 범위에서 돌린다.
    val signOut: () -> Unit = {
        container.scope.launch {
            container.session.signOut()
            // 다음에 로그인하는 사람은 홈에서 시작한다.
            router.closeMe()
            router.select(AppTab.TODAY)
        }
    }
    // 앱을 열면 로딩 화면을 잠깐은 보여 주고 흐리게 넘긴다(로그인 화면으로는 바로). 화면을 돌려 다시 그려도 또 기다리지 않는다.
    var introDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LaunchMosaic.MINIMUM_MILLIS)
        introDone = true
    }
    val state = session.state
    val intro = state == SessionState.Loading || !introDone
    // 상태 표시줄 아이콘: 로딩·로그인은 어두운 화면. 로그인한 뒤에는 MainContent가 정한다.
    if (intro || state !is SessionState.Ready) SystemBarIcons(darkScreen = intro || state == SessionState.SignedOut)
    // 로그인 화면은 로딩 화면과 같은 무대(로고·사진 타일)에서 이어지므로 겹쳐 흐리지 않고 바로 바꾼다(겹치면 로고가 잠깐 흐려진다).
    Crossfade(
        targetState = intro,
        animationSpec = if (state == SessionState.SignedOut) snap() else tween(350),
        label = "launch",
    ) { intro ->
        if (intro) {
            LaunchScreen()
        } else {
            when (state) {
                SessionState.Loading -> LaunchScreen()
                SessionState.SignedOut -> LoginScreen(session) { request ->
                    container.scope.launch { container.session.signIn(request) }
                }
                is SessionState.Onboarding -> {
                    val onboarding: OnboardingViewModel = viewModel(
                        key = "onboarding-${state.user.uid}",
                        factory = OnboardingViewModel.factory(state.user.displayName),
                    )
                    val verification: EmailVerificationViewModel = viewModel(
                        key = "email-onboarding-${state.user.uid}",
                        factory = EmailVerificationViewModel.factory(container.emailVerifier),
                    )
                    OnboardingScreen(
                        onboarding, session, container.consentDocuments, verification,
                        requiresSchoolEmail = container.mode == AppContainer.Mode.LIVE,
                    ) { profile ->
                        container.scope.launch { container.session.completeOnboarding(profile) }
                    }
                }
                is SessionState.Ready -> if (container.mode == AppContainer.Mode.LIVE) {
                    // 동아대 메일을 인증한 회원만 앱을 쓴다(2026-12-21). 미리보기 데이터 빌드는 막지 않는다.
                    val gateVerification: EmailVerificationViewModel = viewModel(
                        key = "email-gate-${state.user.uid}",
                        factory = EmailVerificationViewModel.factory(container.emailVerifier),
                    )
                    key(state.user.uid) {
                        SchoolAccessGate(
                            verifier = container.emailVerifier,
                            verification = gateVerification,
                            message = session.message,
                            onSignOut = signOut,
                            onDeleteAccount = { container.scope.launch { container.session.deleteAccount() } },
                        ) {
                            MainContent(router, container, session, state.user, state.profile, signOut)
                        }
                    }
                } else {
                    MainContent(router, container, session, state.user, state.profile, signOut)
                }
                is SessionState.Offline -> OfflineScreen(
                    onRetry = { container.scope.launch { container.session.retry() } },
                    onSignOut = signOut,
                )
                SessionState.Misconfigured -> ConfigMissingScreen()
            }
        }
    }
}

/**
 * 로그인과 기본 정보를 마친 뒤의 세 탭(홈, 라이브러리, 분석). iOS `MainTabs`와 같다.
 * 탭 화면 상태는 회원마다 따로 둔다(다른 계정으로 다시 로그인해도 섞이지 않게).
 * 플레이어·알림 설정·내 정보·운동 기록은 탭 위에 전체 화면으로 열고, 라이브러리의 동작 상세·보관함 목록에서는 아래 탭을 숨긴다.
 */
@Composable
private fun MainContent(
    router: AppRouter,
    container: AppContainer,
    session: SessionUi,
    user: AuthUser,
    profile: MemberProfile,
    onSignOut: () -> Unit,
) {
    val state by router.state.collectAsStateWithLifecycle()
    val today: TodayViewModel = viewModel(key = "today-${user.uid}", factory = TodayViewModel.factory(container))
    val library: LibraryViewModel = viewModel(key = "library-${user.uid}", factory = LibraryViewModel.factory(container))
    val records: RecordsViewModel = viewModel(key = "records-${user.uid}", factory = RecordsViewModel.factory(container))
    val analysis: AnalysisViewModel = viewModel(key = "analysis-${user.uid}", factory = AnalysisViewModel.factory(container))
    val libraryState by library.state.collectAsStateWithLifecycle()

    // 로그인하거나 앱을 다시 열면 알림 예약을 오늘 기준으로 맞춘다.
    LaunchedEffect(user.uid) { container.alarmSync.resync() }
    // 스낵을 마치면 그 시간대 알림을 지운다.
    LaunchedEffect(state.playerClosed) { if (state.playerClosed > 0) container.alarmSync.resync() }
    // 탭에 들어오거나 플레이어·알림 설정·운동 기록이 닫히면 그 탭을 다시 읽는다(다른 화면에서 하트나 느낌을 바꿨을 수 있다).
    // 사용 기록(이슈 #226): 본 탭과 내 정보.
    LaunchedEffect(state.tab) { container.activity?.record(ActivityEvent(ActivityEvent.Kind.SCREEN_VIEW, screen = state.tab.screen)) }
    LaunchedEffect(state.meOpen) {
        if (state.meOpen) container.activity?.record(ActivityEvent(ActivityEvent.Kind.SCREEN_VIEW, screen = ActivityEvent.Screen.ME))
    }
    LaunchedEffect(state.tab, state.playerClosed, state.alarmSettingsClosed, state.recordsDay == null) {
        when (state.tab) {
            AppTab.TODAY -> today.load()
            AppTab.LIBRARY -> library.load()
            AppTab.ANALYSIS -> analysis.load()
        }
    }

    state.player?.let { request ->
        // 요청마다 새 플레이어 상태를 만든다(같은 운동을 다시 열어도 처음부터).
        val player: PlayerViewModel = viewModel(
            key = "player-${state.playerClosed}",
            factory = PlayerViewModel.factory(request, container),
        )
        // 플레이어는 어두운 화면, 완료 화면만 밝은 라임.
        val phase = player.state.collectAsStateWithLifecycle().value.phase
        SystemBarIcons(darkScreen = phase != PlayerPhase.DONE)
        PlayerScreen(
            viewModel = player,
            onClose = {
                player.closed()
                router.closePlayer()
            },
            // 라이브러리에서 연 동작 상세도 닫고 홈 첫 화면으로.
            onHome = {
                player.closed()
                library.open(null)
                library.openList(null)
                library.openPack(null)
                router.goHome()
            },
            onAlarmSettings = {
                player.closed()
                router.closePlayer(openAlarmSettings = true)
            },
        )
        return
    }

    if (state.alarmSettingsOpen) {
        SystemBarIcons(darkScreen = false)
        val alarm: AlarmSettingsViewModel = viewModel(
            key = "alarm-${state.alarmSettingsClosed}",
            factory = AlarmSettingsViewModel.factory(container),
        )
        AlarmSettingsScreen(viewModel = alarm, onBack = router::closeAlarmSettings)
        return
    }

    // 운동 기록: 열 때마다 그날(앞으로 올 날이면 오늘)부터 읽는다. 알림으로 스낵을 열면 닫힌다.
    state.recordsDay?.let { day ->
        SystemBarIcons(darkScreen = false)
        LaunchedEffect(day) { records.open(day) }
        BackHandler(onBack = router::closeRecords)
        RecordsScreen(viewModel = records, onBack = router::closeRecords)
        return
    }

    // 라이브러리의 동작 상세·보관함 목록·팩 상세에서만 아래 탭을 숨긴다.
    val detailOpen = state.tab == AppTab.LIBRARY &&
        (libraryState.selected != null || libraryState.openList != null || libraryState.openPack != null)
    // 이름 첫 글자(한 글자). 이모지처럼 두 칸짜리 글자도 자르지 않는다.
    SystemBarIcons(darkScreen = state.tab == AppTab.ANALYSIS)
    val initial = profile.name.trim().takeIf { it.isNotEmpty() }?.let { it.substring(0, it.offsetByCodePoints(0, 1)) }
    // 처음 들어온 회원에게 기능 안내를 한 번 보여 준다(이슈 #248). 홈 카드가 자리를 잡은 뒤에 띄운다.
    val tutorialTargets = remember(user.uid) { TutorialTargets() }
    LaunchedEffect(user.uid) {
        delay(800)
        router.startTutorialIfNeeded()
    }
    val catalog by produceState(emptyList<Exercise>(), user.uid) { value = container.snackRepository.exercises() }
    ProvideTutorialTargets(tutorialTargets) {
        Scaffold(
            containerColor = Color.White,
            // 화면마다 상태 표시줄 영역을 직접 다룬다.
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (!detailOpen) {
                    DfTabBar(state.tab, initial, dark = state.tab == AppTab.ANALYSIS, onSelect = router::select, onMe = router::openMe)
                }
            },
        ) { padding ->
            val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
            when (state.tab) {
                AppTab.TODAY -> TodayScreen(
                    viewModel = today,
                    onStart = router::startPlayer,
                    onAlarmSettings = router::openAlarmSettings,
                    onDay = router::openRecords,
                    onLibrary = { router.select(AppTab.LIBRARY) },
                    modifier = modifier,
                )
                AppTab.LIBRARY -> LibraryScreen(
                    viewModel = library,
                    onStart = router::startPlayer,
                    onRecords = router::openRecords,
                    modifier = modifier,
                )
                AppTab.ANALYSIS -> AnalysisScreen(viewModel = analysis, modifier = modifier)
            }
        }
    }
    state.tutorial?.let { step ->
        TutorialOverlay(step, tutorialTargets, catalog, onTap = router::tutorialTapped, onSkip = router::skipTutorial)
    }

    // 내 정보: 탭 위로 아래에서 올라오는 시트(iOS `.sheet`와 같다).
    if (state.meOpen) {
        // 알림 설정을 닫을 때마다 다시 읽는다.
        val alarmSummary = remember(state.alarmSettingsClosed) { container.alarmSettings.load().summary }
        val verification: EmailVerificationViewModel = viewModel(
            key = "email-me-${user.uid}",
            factory = EmailVerificationViewModel.factory(container.emailVerifier),
        )
        MeSheet(onClose = router::closeMe) { close ->
            MeScreen(
                profile = profile,
                session = session,
                verification = verification,
                consentDocuments = container.consentDocuments,
                alarmSummary = alarmSummary,
                onBack = close,
                onAlarmSettings = router::openAlarmSettings,
                onSignOut = onSignOut,
                onSaveProfile = { changed, onSaved ->
                    container.scope.launch { if (container.session.updateProfile(changed)) onSaved() }
                },
                onTutorial = router::restartTutorial,
                onDeleteAccount = {
                    container.scope.launch {
                        // 탈퇴하면 로그인 화면으로 바뀐다. 다음에 로그인하는 사람은 홈에서 시작한다.
                        if (container.session.deleteAccount()) {
                            router.closeMe()
                            router.select(AppTab.TODAY)
                        }
                    }
                },
                onClearMessage = container.session::clearMessage,
            )
        }
    }
}

/** 아래에서 끝까지 올라오는 흰 시트(위 모서리 둥글게). [content]는 시트를 내리며 닫는 함수를 받는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeSheet(onClose: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() } }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        // 상태 표시줄 아래에서 시작해 위로 어두운 바탕이 조금 보이게 한다(iOS 시트와 같다).
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 10.dp),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color.White,
        dragHandle = null,
        // 위·아래 여백은 안쪽 화면(MePageFrame)이 다룬다.
        contentWindowInsets = { WindowInsets(0) },
        // 뒤로 키는 시트가 바로 닫지 않는다: 하위 화면(정보 고치기·약관 문서)에서는 MeScreen이 첫 화면으로 돌리고,
        // 첫 화면에서만 아래 BackHandler가 시트를 닫는다(나중에 등록된 MeScreen 쪽이 먼저 받는다).
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        BackHandler(onBack = close)
        Box(Modifier.consumeWindowInsets(WindowInsets.statusBars)) { content(close) }
    }
}

/**
 * 아래 탭 3개(홈, 라이브러리, 분석)와 오른쪽 끝 내 정보 원형 버튼(이름 첫 글자). 고른 탭은 굵은 글씨 + 라임 점.
 * 밝은 화면은 잉크색, 어두운 분석 화면은 흰 글씨([dark]). iOS `DFTabBar`와 같다.
 */
@Composable
private fun DfTabBar(current: AppTab, initial: String?, dark: Boolean, onSelect: (AppTab) -> Unit, onMe: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().background(if (dark) DfColor.Black else Color.White)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color.White.copy(alpha = 0.1f) else DfColor.Line))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 10.dp, bottom = 4.dp),
        ) {
            AppTab.entries.forEach { tab ->
                val on = tab == current
                val color = when {
                    on -> if (dark) Color.White else DfColor.Ink
                    else -> if (dark) DfColor.OnDarkFaint else DfColor.TabInactive
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .tutorialTarget(
                            if (tab == AppTab.LIBRARY) TutorialStep.Target.LIBRARY_TAB else TutorialStep.Target.ANALYSIS_TAB,
                            active = tab != AppTab.TODAY,
                        )
                        .selectable(selected = on, role = Role.Tab) {
                            if (!on) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(tab)
                        },
                ) {
                    LineIconView(tab.icon, 24.dp, color, lineWidth = if (on) 2.2f else 1.8f)
                    Text(tab.label, color = color, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                    Canvas(Modifier.size(7.dp).alpha(if (on) 1f else 0f)) {
                        val radius = 2.5.dp.toPx()
                        drawCircle(DfColor.Lime, radius)
                        if (!dark) drawCircle(DfColor.Ink, radius, style = Stroke(1.5.dp.toPx()))
                    }
                }
            }
            MeButton(initial, dark, onMe)
        }
    }
}

/** 내 정보: 이름 첫 글자를 넣은 남색 원. 탭이 아니라 내 정보 화면을 연다. 이름이 없으면 사람 모양. */
@Composable
private fun MeButton(initial: String?, dark: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 72.dp, height = 50.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "내 정보" },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                // 기능 안내(이슈 #248)는 원 둘레만 비춘다.
                .tutorialTarget(TutorialStep.Target.ME_BUTTON)
                .background(if (dark) DfColor.NavySoft else DfColor.Navy, CircleShape),
        ) {
            if (initial != null) {
                Text(initial, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            } else {
                Icon(DfIcons.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private val AppTab.screen: ActivityEvent.Screen
    get() = when (this) {
        AppTab.TODAY -> ActivityEvent.Screen.HOME
        AppTab.LIBRARY -> ActivityEvent.Screen.LIBRARY
        AppTab.ANALYSIS -> ActivityEvent.Screen.ANALYSIS
    }

private val AppTab.icon: LineIcon
    get() = when (this) {
        AppTab.TODAY -> LineIcon.HOME
        AppTab.LIBRARY -> LineIcon.GRID
        AppTab.ANALYSIS -> LineIcon.CHART
    }
