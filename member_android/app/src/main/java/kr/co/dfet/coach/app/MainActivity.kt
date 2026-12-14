package kr.co.dfet.coach.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kr.co.dfet.coach.domain.DeepLink
import kr.co.dfet.coach.ui.theme.DfetTheme

class MainActivity : ComponentActivity() {
    private val router: AppRouter by viewModels()
    private val container: AppContainer get() = AppContainer.get(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        // 남아 있는 로그인을 확인한다(처음 한 번만 실제로 읽는다).
        container.scope.launch { container.session.start() }
        setContent {
            DfetTheme {
                DfetApp(router = router, container = container)
            }
        }
    }

    /** 앱을 열 때마다 알림 예약을 오늘 기준으로 다시 맞춘다(예약은 14일치). 로그인 전에는 알림이 없다. */
    override fun onResume() {
        super.onResume()
        CurrentActivity.set(this)
        if (container.session.ui.value.profile != null) lifecycleScope.launch { container.alarmSync.resync() }
    }

    override fun onDestroy() {
        CurrentActivity.clear(this)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        DeepLink.parse(intent?.dataString)?.let(router::open)
    }
}
