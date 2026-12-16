package kr.co.dfet.coach.feature.account

import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.R
import kr.co.dfet.coach.domain.SessionUi
import kr.co.dfet.coach.domain.SignInRequest
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

/**
 * 회원 #1 로그인. 로딩 화면 무대([LaunchStage]: 1번 로고와 스포츠 사진 타일)를 그대로 깔고,
 * 로고가 위쪽 빈 곳으로 올라가면서 아래에서 짙은 바탕 위에 글과 Google·Apple 로그인 버튼이 나타난다.
 * 두 버튼은 각 회사의 공식 버튼 모양을 따른다. 카카오·네이버는 CHJ가 일단 빼라고 해서(2026-12-16) 넣지 않았다. iOS `LoginView`와 같다.
 */
@Composable
fun LoginScreen(ui: SessionUi, onSignIn: (SignInRequest) -> Unit) {
    LightStatusBarIcons()
    // 로고가 놓일 빈 곳(상태 표시줄 아래부터 글·버튼 묶음 위까지, 화면 위쪽에서 px). 재기 전에는 null.
    var open by remember { mutableStateOf<Rect?>(null) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    // 로고가 올라가는 것과 같은 때(0.25초 뒤 0.6초 동안) 글·버튼 묶음이 24dp 아래에서 올라오며 나타난다.
    val appear = animateFloatAsState(if (shown) 1f else 0f, tween(600, delayMillis = 250, easing = EaseOut), label = "login")
    // 글·버튼 뒤 짙은 바탕은 아래 시스템 막대 뒤까지 깐다.
    val bottomBar = WindowInsets.systemBars.getBottom(LocalDensity.current).toFloat()
    Box(Modifier.fillMaxSize()) {
        // 처음에는 로딩 화면처럼 가운데에 있다가, 글·버튼 묶음이 나타날 때 빈 곳의 가운데로 올라간다.
        LaunchStage(Modifier.fillMaxSize(), middle = open?.takeIf { shown }?.center?.y)
        Column(Modifier.fillMaxSize().systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { open = it.boundsInRoot() })
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = appear.value
                        translationY = (1 - appear.value) * 24.dp.toPx()
                    }
                    .drawBehind {
                        // 글·버튼 뒤를 짙은 남색으로 깔아 사진 타일 위에서도 잘 보이게 한다(위 120dp는 점점 짙어진다).
                        val fade = 120.dp.toPx()
                        drawRect(
                            Brush.verticalGradient(listOf(DfColor.Deep.copy(alpha = 0f), DfColor.Deep.copy(alpha = 0.94f)), -fade, 0f),
                            topLeft = Offset(0f, -fade),
                            size = Size(size.width, fade),
                        )
                        drawRect(DfColor.Deep.copy(alpha = 0.94f), size = Size(size.width, size.height + bottomBar))
                    }
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("정한 시간에 짧게, 스낵 운동", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Text("알림이 오면 자리에서 2~3분만 움직여요.", fontSize = 15.sp, color = DfColor.OnNavyMuted)
                Spacer(Modifier.height(36.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val ready = !ui.working
                    GoogleButton(enabled = ready) { onSignIn(SignInRequest.GOOGLE) }
                    AppleButton(enabled = ready) { onSignIn(SignInRequest.APPLE) }
                }
                val message = ui.message
                val notice = ui.notice
                if (message != null) {
                    Text(message, fontSize = 14.sp, color = Color(0xFFFFB4AB), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                } else if (notice != null) {
                    // 탈퇴를 마쳤다는 알림(실패가 아니라 흰 글씨).
                    Text(notice, fontSize = 14.sp, color = DfColor.OnDark, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                }
                Text(
                    "처음 로그인하면 이름과 약관 동의를 받아요.",
                    fontSize = 13.sp,
                    color = DfColor.OnNavyMuted,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
        if (ui.working) CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
    }
}

/** 로그인 버튼 높이. Apple 버튼 글자는 높이의 43%(Apple 시스템 버튼과 같은 비율), Google 버튼은 기본 높이 40을 1.2배로 키웠다. iOS와 같다. */
private val ButtonHeight = 48.dp

/**
 * Google 공식 로그인 버튼(밝은 테마, 알약 모양): 흰 바탕, 1dp #747775 안쪽 테두리, 표준 색 G 로고, #1F1F1F 글자.
 * 기본 크기(높이 40, 로고 20, 글자 14, 로고와 글자 사이 10)를 1.2배로 키웠다. G 로고(`google_g_logo`)는 Google의
 * signin-assets.zip(브랜드 가이드라인 자료)에 든 그림을 그대로 쓴다. 문구는 가이드라인의 'Google 계정으로 계속'. iOS `GoogleButton`과 같다.
 */
@Composable
private fun GoogleButton(enabled: Boolean, onClick: () -> Unit) {
    // 글자는 버튼 높이에 맞춘 크기라 글자 크기 설정을 따라 커지지 않는다(Apple 버튼과 같게).
    val textSize = with(LocalDensity.current) { (ButtonHeight * 0.35f).toSp() }
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(ButtonHeight)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, Color(0xFF747775), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Image(painterResource(R.drawable.google_g_logo), contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text("Google 계정으로 계속하기", fontSize = textSize, fontWeight = FontWeight.Medium, color = Color(0xFF1F1F1F))
    }
}

/**
 * Apple 공식 로그인 버튼(흰색, 알약 모양)과 같게: 흰 바탕에 검은 Apple 로고와 "Apple로 계속하기".
 * 로고는 Apple Design Resources의 왼쪽 정렬 Medium 파일(`apple_logo_left_medium_black`, 높이 44에 로고와 양옆 여백 포함)을
 * 버튼 높이에 맞춰 그대로 쓰고, 글자는 버튼 높이의 43%다. iOS는 Apple 시스템 버튼을 쓴다.
 */
@Composable
private fun AppleButton(enabled: Boolean, onClick: () -> Unit) {
    val textSize = with(LocalDensity.current) { (ButtonHeight * 0.43f).toSp() }
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(ButtonHeight)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Image(
            painterResource(R.drawable.apple_logo_left_medium_black),
            contentDescription = null,
            modifier = Modifier.size(width = ButtonHeight * (31f / 44f), height = ButtonHeight),
        )
        Text("Apple로 계속하기", fontSize = textSize, fontWeight = FontWeight.Medium, color = Color.Black)
        // 로고 파일 왼쪽 여백(44 중 7.75)만큼 오른쪽에도 두어 로고와 글자 묶음이 가운데에 오게 한다.
        Spacer(Modifier.width(ButtonHeight * (7.75f / 44f)))
    }
}

@Preview(heightDp = 760)
@Composable
private fun LoginPreview() {
    DfetTheme { LoginScreen(SessionUi(), onSignIn = {}) }
}
