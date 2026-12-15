package kr.co.dfet.coach.feature.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

/**
 * 분석(어두운 화면). 작은 이름표 아래 큰 숫자: 이번 주 스낵(평일 목표 15)과 모은 카드(라임, 화면의 강조 하나). iOS `AnalysisView`와 같다.
 * 학기 진행, 움직인 시간, 최근 14일, 시간대별 완료율, 부위 균형은 다음 단계에서 더한다. 탭에 들어올 때 다시 읽는 건 `DfetApp`이 한다.
 */
@Composable
fun AnalysisScreen(viewModel: AnalysisViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LightStatusBarIcons()
    AnalysisContent(state, onRetry = viewModel::load, modifier = modifier)
}

@Composable
private fun AnalysisContent(state: AnalysisUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(DfColor.Black)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
    ) {
        Text(
            "분석",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.8).sp,
            modifier = Modifier.padding(top = 12.dp).semantics { heading() },
        )
        state.loadError?.let { error ->
            Text(error, color = DfColor.OnNavyMuted, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("다시 불러오기", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 20.dp).fillMaxWidth()) {
            NumberTile("이번 주 스낵", state.weekSnacks, SnackInsights.WEEKLY_TARGET, "번", highlight = false, modifier = Modifier.weight(1f))
            NumberTile("모은 카드", state.collectedCount, state.catalog.size, "장", highlight = true, modifier = Modifier.weight(1f))
        }
    }
}

/** 남색 칸: 작은 이름표, 그 아래 큰 숫자와 '/목표'. */
@Composable
private fun NumberTile(label: String, value: Int, total: Int, unit: String, highlight: Boolean, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .background(DfColor.Navy, DfShape.Tile)
            .border(1.dp, Color.White.copy(alpha = 0.08f), DfShape.Tile)
            .padding(18.dp)
            .clearAndSetSemantics { contentDescription = "$label $total$unit 중 $value$unit" },
    ) {
        Text(label, color = DfColor.OnNavyMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = if (highlight) DfColor.Lime else Color.White)) { append("$value") }
                withStyle(SpanStyle(color = DfColor.OnDarkFaint, fontSize = 18.sp, fontWeight = FontWeight.Bold)) { append("/$total") }
            },
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun AnalysisPreview() {
    DfetTheme {
        AnalysisContent(AnalysisUiState("2027-03-18"), onRetry = {})
    }
}
