package kr.co.dfet.coach.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kr.co.dfet.coach.domain.AuthUser
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.SessionState
import kr.co.dfet.coach.domain.SessionUi
import kr.co.dfet.coach.feature.account.ConfigMissingScreen
import kr.co.dfet.coach.feature.account.LaunchScreen
import kr.co.dfet.coach.feature.account.LoginScreen
import kr.co.dfet.coach.feature.account.OfflineScreen
import kr.co.dfet.coach.feature.account.OnboardingScreen
import kr.co.dfet.coach.feature.account.OnboardingViewModel
import kr.co.dfet.coach.feature.me.MeScreen
import kr.co.dfet.coach.feature.alarm.AlarmSettingsScreen
import kr.co.dfet.coach.feature.alarm.AlarmSettingsViewModel
import kr.co.dfet.coach.feature.library.LibraryScreen
import kr.co.dfet.coach.feature.library.LibraryViewModel
import kr.co.dfet.coach.feature.player.PlayerScreen
import kr.co.dfet.coach.feature.player.PlayerViewModel
import kr.co.dfet.coach.feature.records.RecordsScreen
import kr.co.dfet.coach.feature.records.RecordsViewModel
import kr.co.dfet.coach.feature.today.TodayScreen
import kr.co.dfet.coach.feature.today.TodayViewModel
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.theme.DfColor

/** 로그인 상태에 따라 첫 화면을 고른다: 로그인 → 기본 정보 → 앱. iOS `RootView`와 같다. */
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
    when (val state = session.state) {
        SessionState.Loading -> LaunchScreen()
        SessionState.SignedOut -> LoginScreen(session) { request ->
            container.scope.launch { container.session.signIn(request) }
        }
        is SessionState.Onboarding -> {
            val onboarding: OnboardingViewModel = viewModel(
                key = "onboarding-${state.user.uid}",
                factory = OnboardingViewModel.factory(state.user.displayName),
            )
            OnboardingScreen(onboarding, session, container.consentDocuments) { profile ->
                container.scope.launch { container.session.completeOnboarding(profile) }
            }
        }
        is SessionState.Ready -> MainContent(router, container, session, state.user, state.profile, signOut)
        is SessionState.Offline -> OfflineScreen(
            onRetry = { container.scope.launch { container.session.retry() } },
            onSignOut = signOut,
        )
        SessionState.Misconfigured -> ConfigMissingScreen()
    }
}

/**
 * 로그인과 기본 정보를 마친 뒤의 세 탭(홈, 라이브러리, 기록). iOS `MainTabs`와 같다.
 * 탭 화면 상태는 회원마다 따로 둔다(다른 계정으로 다시 로그인해도 섞이지 않게).
 * 플레이어·알림 설정·내 정보는 탭 위에 전체 화면으로 열고, 탭 안의 동작 상세에서는 아래 탭을 숨긴다.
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
    val todayState by today.state.collectAsStateWithLifecycle()
    val libraryState by library.state.collectAsStateWithLifecycle()

    // 로그인하거나 앱을 다시 열면 알림 예약을 오늘 기준으로 맞춘다.
    LaunchedEffect(user.uid) { container.alarmSync.resync() }
    // 스낵을 마치면 그 시간대 알림을 지운다.
    LaunchedEffect(state.playerClosed) { if (state.playerClosed > 0) container.alarmSync.resync() }
    // 탭에 들어오거나 플레이어·알림 설정이 닫히면 그 탭을 다시 읽는다(다른 탭에서 하트를 바꿨을 수 있다).
    LaunchedEffect(state.tab, state.playerClosed, state.alarmSettingsClosed) {
        when (state.tab) {
            AppTab.TODAY -> today.load()
            AppTab.LIBRARY -> library.load()
            AppTab.RECORDS -> records.load()
        }
    }
    // 홈 즐겨찾기의 '전체 보기': 라이브러리를 즐겨찾기만 보이게 연다.
    LaunchedEffect(state.pendingFavoritesOnly) {
        if (state.pendingFavoritesOnly) {
            library.showFavoritesOnly()
            router.favoritesShown()
        }
    }

    state.player?.let { request ->
        // 요청마다 새 플레이어 상태를 만든다(같은 운동을 다시 열어도 처음부터).
        val player: PlayerViewModel = viewModel(
            key = "player-${state.playerClosed}",
            factory = PlayerViewModel.factory(request, container),
        )
        PlayerScreen(
            viewModel = player,
            onClose = { router.closePlayer() },
            // 라이브러리·홈에서 연 동작 상세도 닫고 홈 첫 화면으로.
            onHome = {
                today.open(null)
                library.open(null)
                router.goHome()
            },
            onAlarmSettings = { router.closePlayer(openAlarmSettings = true) },
        )
        return
    }

    if (state.alarmSettingsOpen) {
        val alarm: AlarmSettingsViewModel = viewModel(
            key = "alarm-${state.alarmSettingsClosed}",
            factory = AlarmSettingsViewModel.factory(container),
        )
        AlarmSettingsScreen(viewModel = alarm, onBack = router::closeAlarmSettings)
        return
    }

    if (state.meOpen) {
        BackHandler(onBack = router::closeMe)
        MeScreen(
            profile = profile,
            session = session,
            consentDocuments = container.consentDocuments,
            onBack = router::closeMe,
            onAlarmSettings = router::openAlarmSettings,
            onSignOut = onSignOut,
            onSaveProfile = { changed, onSaved ->
                container.scope.launch { if (container.session.updateProfile(changed)) onSaved() }
            },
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
        return
    }

    val detailOpen = when (state.tab) {
        AppTab.TODAY -> todayState.selected != null
        AppTab.LIBRARY -> libraryState.selected != null
        AppTab.RECORDS -> false
    }
    Scaffold(
        containerColor = Color.White,
        // 화면마다 상태 표시줄을 직접 다룬다(홈은 남색이 위까지 올라간다).
        contentWindowInsets = WindowInsets(0),
        bottomBar = { if (!detailOpen) DfTabBar(state.tab, router::select) },
    ) { padding ->
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        when (state.tab) {
            AppTab.TODAY -> TodayScreen(
                viewModel = today,
                onStart = router::startPlayer,
                onStartExercise = router::startPlayer,
                onAlarmSettings = router::openAlarmSettings,
                onMe = router::openMe,
                onShowFavorites = router::showFavorites,
                modifier = modifier,
            )
            AppTab.LIBRARY -> LibraryScreen(viewModel = library, onStart = router::startPlayer, modifier = modifier)
            AppTab.RECORDS -> RecordsScreen(viewModel = records, modifier = modifier)
        }
    }
}

/** 아래 탭 3개(홈, 라이브러리, 기록). 고른 탭은 잉크색 굵은 글씨 + 라임 점. iOS `DFTabBar`와 같다. */
@Composable
private fun DfTabBar(current: AppTab, onSelect: (AppTab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(DfColor.Line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 10.dp, bottom = 4.dp)) {
            AppTab.entries.forEach { tab ->
                val on = tab == current
                val color = if (on) DfColor.Ink else DfColor.TabInactive
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .selectable(selected = on, role = Role.Tab) { onSelect(tab) },
                ) {
                    LineIconView(tab.icon, 24.dp, color, lineWidth = if (on) 2.2f else 1.8f)
                    Text(tab.label, color = color, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                    Canvas(Modifier.size(7.dp).alpha(if (on) 1f else 0f)) {
                        val radius = 2.5.dp.toPx()
                        drawCircle(DfColor.Lime, radius)
                        drawCircle(DfColor.Ink, radius, style = Stroke(1.5.dp.toPx()))
                    }
                }
            }
        }
    }
}

private val AppTab.icon: LineIcon
    get() = when (this) {
        AppTab.TODAY -> LineIcon.HOME
        AppTab.LIBRARY -> LineIcon.GRID
        AppTab.RECORDS -> LineIcon.CHART
    }
