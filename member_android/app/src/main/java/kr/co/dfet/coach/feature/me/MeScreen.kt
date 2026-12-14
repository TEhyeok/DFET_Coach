package kr.co.dfet.coach.feature.me

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.ui.theme.DfCard
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

/** 회원 #9 내 정보. 가입 정보, 운동 알림, 로그아웃. 정보 고치기·검사 신청·결과는 PR 6. iOS `MeView`와 같다. */
@Composable
fun MeScreen(
    profile: MemberProfile,
    onAlarmSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().background(DfColor.Background).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("내 정보", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
        DfCard {
            Text(profile.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
            profile.summary?.let {
                Text(it, fontSize = 14.sp, color = DfColor.TextSecondary, modifier = Modifier.padding(top = 4.dp))
            }
        }
        MeRow(Icons.Filled.Notifications, "운동 알림", onAlarmSettings)
        MeRow(Icons.AutoMirrored.Filled.ExitToApp, "로그아웃") { confirmSignOut = true }
        Text("정보 고치기, 검사 신청·결과는 다음 단계에서 만들어요.", fontSize = 14.sp, color = DfColor.TextSecondary)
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
                }) { Text("로그아웃", color = DfColor.Navy, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("취소", color = DfColor.TextSecondary) }
            },
            containerColor = DfColor.Surface,
        )
    }
}

@Composable
private fun MeRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(DfColor.Surface, DfShape.Card)
            .border(1.dp, DfColor.Border, DfShape.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = DfColor.Navy)
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DfColor.TextSecondary)
    }
}
