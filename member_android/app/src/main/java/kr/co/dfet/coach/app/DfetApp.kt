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

@Composable
fun DfetApp(router: AppRouter, container: AppContainer) {
    val state by router.state.collectAsStateWithLifecycle()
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
                val today: TodayViewModel = viewModel(factory = TodayViewModel.factory(container))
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
                val library: LibraryViewModel = viewModel(factory = LibraryViewModel.factory(container))
                LibraryScreen(viewModel = library, onStart = router::startPlayer, modifier = modifier)
            }
            AppTab.RECORDS -> RecordsScreen(modifier)
            AppTab.ME -> MeScreen(onAlarmSettings = router::openAlarmSettings, modifier = modifier)
        }
    }
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.TODAY -> Icons.Filled.Home
    AppTab.LIBRARY -> Icons.Filled.PlayArrow
    AppTab.RECORDS -> Icons.Filled.DateRange
    AppTab.ME -> Icons.Filled.Person
}

