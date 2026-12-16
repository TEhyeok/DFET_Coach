package kr.co.dfet.coach.feature.account

import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.SessionUi
import kr.co.dfet.coach.domain.SignInRequest
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

/**
 * 회원 #1 로그인. 로딩 화면 무대([LaunchStage]: 1번 로고와 동작 사진 타일)를 그대로 깔고,
 * 로고가 위쪽 빈 곳으로 올라가면서 아래에서 짙은 바탕 위에 글과 네 버튼(같은 크기)이 나타난다. 카카오·네이버는 PR 5에서 연다. iOS `LoginView`와 같다.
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
                    LoginButton("Google로 계속하기", DfColor.Ink, Color.White, enabled = ready) {
                        onSignIn(SignInRequest.GOOGLE)
                    }
                    LoginButton("Apple로 계속하기", Color.Black, Color.White, enabled = ready) { onSignIn(SignInRequest.APPLE) }
                    LoginButton("카카오로 계속하기", Color(0xFF191919), Color(0xFFFEE500), note = "준비 중", onClick = null)
                    LoginButton("네이버로 계속하기", Color.White, Color(0xFF03C75A), note = "준비 중", onClick = null)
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

/** 로그인 버튼 하나. [onClick]이 없으면 '준비 중'으로 흐리게 보인다. */
@Composable
private fun LoginButton(
    title: String,
    foreground: Color,
    background: Color,
    note: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)?,
) {
    val active = onClick != null
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (active) 1f else 0.5f)
            .clip(DfShape.Button)
            .background(background, DfShape.Button)
            .clickable(enabled = active && enabled, role = Role.Button) { onClick?.invoke() },
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = foreground)
        note?.let { Text(it, fontSize = 12.sp, color = foreground) }
    }
}

@Preview(heightDp = 760)
@Composable
private fun LoginPreview() {
    DfetTheme { LoginScreen(SessionUi(), onSignIn = {}) }
}
