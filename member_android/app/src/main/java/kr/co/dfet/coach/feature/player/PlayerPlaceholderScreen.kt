package kr.co.dfet.coach.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.app.PlayerRequest
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

/** 회원 #4 운동 플레이어 자리. PR 2에서 영상 재생·완료·난이도 느낌을 붙인다. */
@Composable
fun PlayerPlaceholderScreen(request: PlayerRequest, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DfColor.Navy)
            .safeDrawingPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
        Text("운동 플레이어", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("${request.date} · ${request.slot.label}", color = DfColor.OnNavyMuted)
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onClose,
            shape = DfShape.Button,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DfColor.Navy),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
        ) { Text("닫기", fontWeight = FontWeight.Bold) }
    }
}
