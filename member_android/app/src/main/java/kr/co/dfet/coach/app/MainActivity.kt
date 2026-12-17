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
        router.tutorialStore = PrefsTutorialStore(this)
        if (savedInstanceState == null) handle(intent)
        // 남아 있는 로그인을 확인한다(처음 한 번만 실제로 읽는다).
        container.scope.launch { container.session.start() }
        setContent {
            DfetTheme {
                DfetApp(router = router, container = container)
            }
        }
    }

    /** 사용 기록(이슈 #226): 앞으로 가져온 때와 뒤로 보낸 때(쓴 시간). 로그인하지 않았으면 남기지 않는다. */
    override fun onStart() {
        super.onStart()
        container.activity?.enterForeground()
    }

    override fun onStop() {
        // 화면을 돌려 다시 만들 때는 앱을 떠난 게 아니다.
        if (!isChangingConfigurations) container.activity?.enterBackground()
        super.onStop()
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
