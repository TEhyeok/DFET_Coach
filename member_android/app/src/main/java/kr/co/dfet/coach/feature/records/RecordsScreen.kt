package kr.co.dfet.coach.feature.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

/** 회원 #7 기록. 달력·주간 기록·느낌 남기기는 PR 6에서 만든다. iOS `RecordsView`와 같다. */
@Composable
fun RecordsScreen(modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Text(
            "기록",
            color = DfColor.Ink,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.8).sp,
            modifier = Modifier.padding(top = 12.dp).semantics { heading() },
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().background(DfColor.Background, DfShape.Tile).padding(20.dp),
        ) {
            LineIconView(LineIcon.CHART, 26.dp, DfColor.Navy)
            Text("주간 기록과 달력은 다음 단계에서 만들어요.", color = DfColor.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "스낵을 마칠 때마다 기록은 계정에 저장되고 있어요. 완료 화면에서 연속 일수와 이번 주 횟수를 볼 수 있어요.",
                color = DfColor.Mute,
                fontSize = 14.sp,
            )
        }
    }
}
