package kr.co.dfet.coach.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import kr.co.dfet.coach.domain.DeepLink
import kr.co.dfet.coach.ui.theme.DfetTheme

class MainActivity : ComponentActivity() {
    private val router: AppRouter by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            DfetTheme {
                DfetApp(router = router, container = AppContainer.get(this))
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        DeepLink.parse(intent?.dataString)?.let(router::open)
    }
}
