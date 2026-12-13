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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

/** 회원 #9 내 정보. 지금은 알림 설정으로 가는 줄만 있다. 나머지는 PR 6. */
@Composable
fun MeScreen(onAlarmSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(DfColor.Background).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("내 정보", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(DfColor.Surface, DfShape.Card)
                .border(1.dp, DfColor.Border, DfShape.Card)
                .clickable(onClick = onAlarmSettings)
                .padding(horizontal = 16.dp),
        ) {
            Icon(Icons.Filled.Notifications, contentDescription = null, tint = DfColor.Navy)
            Text("운동 알림", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DfColor.TextSecondary)
        }
        Text("기본 정보, 검사 신청·결과는 다음 단계에서 만들어요.", fontSize = 14.sp, color = DfColor.TextSecondary)
    }
}
