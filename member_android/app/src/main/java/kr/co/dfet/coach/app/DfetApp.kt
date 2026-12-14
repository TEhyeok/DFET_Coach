package kr.co.dfet.coach.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kr.co.dfet.coach.domain.AuthUser
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.SessionState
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
import kr.co.dfet.coach.feature.today.TodayScreen
import kr.co.dfet.coach.feature.today.TodayViewModel
import kr.co.dfet.coach.ui.theme.DfColor

/** 로그인 상태에 따라 첫 화면을 고른다: 로그인 → 기본 정보 → 앱. iOS `RootView`와 같다. */
@Composable
fun DfetApp(router: AppRouter, container: AppContainer) {
    val session by container.session.ui.collectAsStateWithLifecycle()
    // 로그인·저장은 화면이 바뀌어도 끊기지 않게 앱 범위에서 돌린다.
    val signOut: () -> Unit = {
        container.scope.launch {
            container.session.signOut()
            // 다음에 로그인하는 사람은 오늘 탭에서 시작한다.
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
        is SessionState.Ready -> MainContent(router, container, state.user, state.profile, signOut)
        is SessionState.Offline -> OfflineScreen(
            onRetry = { container.scope.launch { container.session.retry() } },
            onSignOut = signOut,
        )
        SessionState.Misconfigured -> ConfigMissingScreen()
    }
}

/** 로그인과 기본 정보를 마친 뒤의 네 탭. 화면 상태는 회원마다 따로 둔다(다른 계정으로 다시 로그인해도 섞이지 않게). */
@Composable
private fun MainContent(
    router: AppRouter,
    container: AppContainer,
    user: AuthUser,
    profile: MemberProfile,
    onSignOut: () -> Unit,
) {
    val state by router.state.collectAsStateWithLifecycle()
    // 로그인하거나 앱을 다시 열면 알림 예약을 오늘 기준으로 맞춘다.
    LaunchedEffect(user.uid) { container.alarmSync.resync() }
    // 운동을 마치거나 건너뛰면 그 시간대 알림을 지운다.
    LaunchedEffect(state.playerClosed) { if (state.playerClosed > 0) container.alarmSync.resync() }

    state.player?.let { request ->
        // 요청마다 새 플레이어 상태를 만든다(같은 운동을 다시 열어도 처음부터).
        val player: PlayerViewModel = viewModel(
            key = "player-${state.playerClosed}",
            factory = PlayerViewModel.factory(request, container),
        )
        PlayerScreen(
            viewModel = player,
            onClose = { router.closePlayer() },
            onRecords = { router.closePlayer(goTo = AppTab.RECORDS) },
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

    Scaffold(
        containerColor = DfColor.Background,
        bottomBar = {
            NavigationBar(containerColor = DfColor.Surface) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = state.tab == tab,
                        onClick = { router.select(tab) },
                        icon = { Icon(tab.icon(), contentDescription = null) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DfColor.Navy,
                            selectedTextColor = DfColor.Navy,
                            indicatorColor = DfColor.Divider,
                            unselectedIconColor = DfColor.TextSecondary,
                            unselectedTextColor = DfColor.TextSecondary,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (state.tab) {
            AppTab.TODAY -> {
                val today: TodayViewModel = viewModel(key = "today-${user.uid}", factory = TodayViewModel.factory(container))
                // 플레이어·알림 설정이 닫히면 다시 읽는다.
                LaunchedEffect(state.playerClosed, state.alarmSettingsClosed) {
                    if (state.playerClosed + state.alarmSettingsClosed > 0) today.load()
                }
                TodayScreen(
                    viewModel = today,
                    onStart = router::startPlayer,
                    onAlarmSettings = router::openAlarmSettings,
                    modifier = modifier,
                )
            }
            AppTab.LIBRARY -> {
                val library: LibraryViewModel = viewModel(
                    key = "library-${user.uid}",
                    factory = LibraryViewModel.factory(container),
                )
                LibraryScreen(viewModel = library, onStart = router::startPlayer, modifier = modifier)
            }
            AppTab.RECORDS -> RecordsScreen(modifier)
            AppTab.ME -> MeScreen(
                profile = profile,
                onAlarmSettings = router::openAlarmSettings,
                onSignOut = onSignOut,
                modifier = modifier,
            )
        }
    }
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.TODAY -> Icons.Filled.Home
    AppTab.LIBRARY -> Icons.Filled.PlayArrow
    AppTab.RECORDS -> Icons.Filled.DateRange
    AppTab.ME -> Icons.Filled.Person
}

