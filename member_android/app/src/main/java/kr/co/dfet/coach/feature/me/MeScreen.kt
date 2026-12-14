package kr.co.dfet.coach.feature.me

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

/** 회원 #9 내 정보(홈 오른쪽 위 톱니바퀴). 가입 정보, 운동 알림, 로그아웃. 정보 고치기·검사 신청·결과는 PR 6. iOS `MeView`와 같다. */
@Composable
fun MeScreen(
    profile: MemberProfile,
    onBack: () -> Unit,
    onAlarmSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Ink)
            }
            Text(
                "내 정보", color = DfColor.Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().background(DfBrush.heroCard, DfShape.Tile).padding(20.dp),
            ) {
                Text(profile.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                profile.summary?.let { Text(it, color = DfColor.OnNavyMuted, fontSize = 14.sp) }
            }
            MeRow({ LineIconView(LineIcon.BELL, 20.dp, DfColor.Ink) }, "운동 알림", onAlarmSettings)
            MeRow(
                { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(22.dp)) },
                "로그아웃",
            ) { confirmSignOut = true }
            Text(
                "정보 고치기, 검사 신청·결과는 다음 단계에서 만들어요.",
                color = DfColor.Mute,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("로그아웃할까요?") },
            text = { Text("이 휴대폰의 운동 알림도 꺼져요. 기록은 계정에 남아 있어요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text("로그아웃", color = Color(0xFFB42318), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("취소", color = DfColor.Ink) }
            },
            containerColor = Color.White,
        )
    }
}

@Composable
private fun MeRow(icon: @Composable () -> Unit, title: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(DfShape.Card)
            .background(DfColor.Background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Text(title, color = DfColor.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DfColor.TabInactive)
    }
}
