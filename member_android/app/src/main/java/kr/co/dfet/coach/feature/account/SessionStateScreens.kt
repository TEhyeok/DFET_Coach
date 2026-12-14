package kr.co.dfet.coach.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfLogo
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

internal val ErrorText = Color(0xFFB42318)

/** 로그인 상태를 확인하는 짧은 순간. 로그인 화면과 같은 어두운 바탕. */
@Composable
fun LaunchScreen() {
    LightStatusBarIcons()
    Column(
        Modifier.fillMaxSize().drawBehind { drawRect(DfBrush.homeTop(size.height)) },
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DfLogo(size = 34)
        CircularProgressIndicator(color = Color.White)
    }
}

/** 로그인은 남아 있는데 가입 정보를 읽지 못했다(인터넷 연결). */
@Composable
fun OfflineScreen(onRetry: () -> Unit, onSignOut: () -> Unit) {
    CenteredMessage(
        title = "정보를 불러오지 못했어요",
        detail = "인터넷 연결을 확인하고 다시 해 주세요.",
    ) {
        PrimaryButton("다시 시도", onClick = onRetry, modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = onSignOut) { Text("로그아웃", color = DfColor.TextSecondary) }
    }
}

/** 릴리스 빌드에 Firebase 설정 파일이 빠졌다(ADR-019). 미리보기 데이터로 대신하지 않는다. */
@Composable
fun ConfigMissingScreen() {
    CenteredMessage(title = "앱 설정이 빠져 있어요", detail = "이 빌드에는 서버 설정 파일이 없어요. 운영팀에 알려 주세요.")
}

@Composable
private fun CenteredMessage(title: String, detail: String, actions: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().background(DfColor.Background).systemBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = DfColor.TextSecondary, modifier = Modifier.size(40.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
        Text(detail, fontSize = 14.sp, color = DfColor.TextSecondary, textAlign = TextAlign.Center)
        actions()
    }
}

/** 화면 아래 큰 잉크(거의 검정) 버튼(다음·시작하기·다시 시도). iOS `PrimaryButtonStyle`과 같다. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    working: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !working,
        shape = DfShape.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = DfColor.Ink,
            contentColor = Color.White,
            disabledContainerColor = DfColor.Border,
            disabledContentColor = Color.White,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        if (working) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}
