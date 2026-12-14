package kr.co.dfet.coach.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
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

/** 회원 #1 로그인. 네 버튼을 같은 크기로 둔다. 카카오·네이버는 PR 5에서 연다. iOS `LoginView`와 같다. */
@Composable
fun LoginScreen(ui: SessionUi, onSignIn: (SignInRequest) -> Unit) {
    Box(Modifier.fillMaxSize().background(DfColor.Background).systemBarsPadding().padding(20.dp)) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            Text("D-FET", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = DfColor.Navy)
            Spacer(Modifier.height(10.dp))
            Text("정한 시간에 짧게, 스낵 운동", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text)
            Spacer(Modifier.height(6.dp))
            Text("알림이 오면 자리에서 2~3분만 움직여요.", fontSize = 14.sp, color = DfColor.TextSecondary)
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val ready = !ui.working
                LoginButton("Google로 계속하기", DfColor.Text, Color.White, border = DfColor.Border, enabled = ready) {
                    onSignIn(SignInRequest.GOOGLE)
                }
                LoginButton("Apple로 계속하기", Color.White, Color.Black, enabled = ready) { onSignIn(SignInRequest.APPLE) }
                LoginButton("카카오로 계속하기", Color(0xFF191919), Color(0xFFFEE500), note = "준비 중", onClick = null)
                LoginButton("네이버로 계속하기", Color.White, Color(0xFF03C75A), note = "준비 중", onClick = null)
            }
            ui.message?.let {
                Text(it, fontSize = 14.sp, color = ErrorText, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            }
            Text(
                "처음 로그인하면 이름과 약관 동의를 받아요.",
                fontSize = 13.sp,
                color = DfColor.TextSecondary,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        if (ui.working) CircularProgressIndicator(color = DfColor.Navy, modifier = Modifier.align(Alignment.Center))
    }
}

/** 로그인 버튼 하나. [onClick]이 없으면 '준비 중'으로 흐리게 보인다. */
@Composable
private fun LoginButton(
    title: String,
    foreground: Color,
    background: Color,
    border: Color? = null,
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
            .then(if (border != null) Modifier.border(1.dp, border, DfShape.Button) else Modifier)
            .clickable(enabled = active && enabled, role = Role.Button) { onClick?.invoke() },
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = foreground)
        note?.let { Text(it, fontSize = 12.sp, color = foreground) }
    }
}

@Preview(showBackground = true, heightDp = 760)
@Composable
private fun LoginPreview() {
    DfetTheme { LoginScreen(SessionUi(), onSignIn = {}) }
}
