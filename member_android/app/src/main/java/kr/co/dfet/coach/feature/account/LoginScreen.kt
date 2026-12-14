package kr.co.dfet.coach.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.SessionUi
import kr.co.dfet.coach.domain.SignInRequest
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.components.rememberPhotoExists
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfLogo
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

/** 회원 #1 로그인. 위쪽은 실사 사진, 아래쪽 짙은 남색 위에 로고와 네 버튼(같은 크기)을 둔다. 카카오·네이버는 PR 5에서 연다. iOS `LoginView`와 같다. */
@Composable
fun LoginScreen(ui: SessionUi, onSignIn: (SignInRequest) -> Unit) {
    LightStatusBarIcons()
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .drawBehind { drawRect(DfBrush.homeTop(size.height)) },
    ) {
        if (rememberPhotoExists(DfPhoto.LOGIN)) {
            PhotoFill(DfPhoto.LOGIN, Modifier.matchParentSize(), maxSidePx = 1920)
            // 위쪽은 상태 표시줄 아이콘이 보이게 살짝, 아래쪽(로고·버튼 자리)으로 갈수록 짙게.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to DfColor.Deep.copy(alpha = 0.6f),
                            0.12f to DfColor.Deep.copy(alpha = 0.1f),
                            0.45f to DfColor.Deep.copy(alpha = 0.55f),
                            0.72f to DfColor.Black.copy(alpha = 0.94f),
                        ),
                    ),
            )
        }
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            DfLogo(size = 40)
            Spacer(Modifier.height(10.dp))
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
