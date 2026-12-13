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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kr.co.dfet.coach.feature.me.MeScreen
import kr.co.dfet.coach.feature.library.LibraryScreen
import kr.co.dfet.coach.feature.player.PlayerPlaceholderScreen
import kr.co.dfet.coach.feature.records.RecordsScreen
import kr.co.dfet.coach.feature.today.TodayScreen
import kr.co.dfet.coach.feature.today.TodayViewModel
import kr.co.dfet.coach.ui.theme.DfColor

@Composable
fun DfetApp(router: AppRouter, container: AppContainer) {
    val state by router.state.collectAsStateWithLifecycle()

    state.player?.let { request ->
        PlayerPlaceholderScreen(request = request, onClose = router::closePlayer)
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
                TodayScreen(
                    viewModel = today,
                    onStart = router::startPlayer,
                    onAlarmSettings = { router.select(AppTab.ME) }, // 알림 설정 화면은 PR 3에서 붙인다.
                    modifier = modifier,
                )
            }
            AppTab.LIBRARY -> LibraryScreen(modifier)
            AppTab.RECORDS -> RecordsScreen(modifier)
            AppTab.ME -> MeScreen(modifier)
        }
    }
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.TODAY -> Icons.Filled.Home
    AppTab.LIBRARY -> Icons.Filled.PlayArrow
    AppTab.RECORDS -> Icons.Filled.DateRange
    AppTab.ME -> Icons.Filled.Person
}

