package kr.co.dfet.coach.feature.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.MoveDetail
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.feature.library.DfProgressBar
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

/**
 * 분석(어두운 화면). 위에서부터 이번 학기 막대와 지금까지 움직인 시간, 이번 주 스낵(평일 목표 15)과 모은 카드(라임),
 * 최근 14일 하루 스낵 수, 시간대별 완료율, 하루 평균과 연속 기록, 부위 균형, 앉아 있는 시간을 끊은 횟수.
 * 작은 이름표 아래 큰 숫자, 남색 칸, 강조는 라임 하나. iOS `AnalysisView`와 같다. 탭에 들어올 때 다시 읽는 건 `DfetApp`이 한다.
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
        state.semesterWeek?.let { week -> Semester(week, state.semesterWeeks, Modifier.padding(top = 18.dp)) }
        Moved(state.movedSeconds, Modifier.padding(top = 26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 22.dp).fillMaxWidth()) {
            NumberTile("이번 주 스낵", state.weekSnacks, SnackInsights.WEEKLY_TARGET, "번", highlight = false, modifier = Modifier.weight(1f))
            NumberTile("모은 카드", state.collectedCount, state.catalog.size, "장", highlight = true, modifier = Modifier.weight(1f))
        }
        Recent(state.recentDays, state.todayKey, Modifier.padding(top = 12.dp))
        Slots(state.slotRates, Modifier.padding(top = 12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(IntrinsicSize.Min),
        ) {
            SmallTile("하루 평균", SnackInsights.durationText(state.averageSeconds), "최근 14일", Modifier.weight(1f).fillMaxHeight())
            SmallTile("연속 기록", "${state.streak}일", "주말은 쉬어도 돼요", Modifier.weight(1f).fillMaxHeight())
        }
        BodyBalance(state.bodyParts, Modifier.padding(top = 12.dp))
        Breaks(state.sittingBreaks, Modifier.padding(top = 12.dp))
    }
}

/** 이번 학기: 편성 몇 주차(홈 큰 제목과 같다)와 16주 막대. */
@Composable
private fun Semester(week: Int, weeks: Int, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "이번 학기 ${weeks}주 중 ${week}주차" },
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                "이번 학기",
                color = DfColor.OnNavyMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White)) { append("${week}주차") }
                    withStyle(SpanStyle(color = DfColor.OnDarkFaint)) { append(" / ${weeks}주") }
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.alignByBaseline(),
            )
        }
        DfProgressBar(week, weeks, track = Color.White.copy(alpha = 0.12f), fill = Color.White, height = 8.dp)
    }
}

/** 지금까지 움직인 시간: 마친 스낵과 운동 목록 기록 길이의 합. */
@Composable
private fun Moved(seconds: Int, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text("지금까지 움직인 시간", color = DfColor.OnNavyMuted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(
            SnackInsights.durationText(seconds),
            color = Color.White,
            fontSize = 42.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp,
        )
    }
}

/** 최근 14일: 하루 마친 시간대 스낵 수 막대. 세 번 다 한 날은 라임, 안 한 날은 바닥의 짧은 선. */
@Composable
private fun Recent(days: List<SnackInsights.DayCount>, todayKey: String, modifier: Modifier = Modifier) {
    AnalysisCard(modifier) {
        CardHeader("최근 14일", "하루 스낵 수")
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(top = 18.dp).fillMaxWidth(),
        ) {
            days.forEach { day -> DayBar(day, todayKey, Modifier.weight(1f)) }
        }
    }
}

private val BarMaxHeight = 88.dp

@Composable
private fun DayBar(day: SnackInsights.DayCount, todayKey: String, modifier: Modifier = Modifier) {
    val goal = SnackSlot.entries.size
    val isToday = day.date == todayKey
    val weekdayIndex = DayKey.isoWeekday(day.date)
    val weekday = SnackStats.weekdayLabels[weekdayIndex - 1]
    val fill = when {
        day.count >= goal -> DfColor.Lime
        day.count > 0 -> DfColor.OnDark
        else -> Color.White.copy(alpha = 0.14f)
    }
    val height = if (day.count > 0) maxOf(10.dp, BarMaxHeight * minOf(day.count, goal) / goal) else 4.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "${MoveDetail.dayText(day.date, todayKey)} ${weekday}요일 스낵 ${day.count}번"
        },
    ) {
        Box(Modifier.fillMaxWidth().height(BarMaxHeight), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(5.dp)).background(fill))
        }
        Text(
            if (isToday) "오늘" else weekday,
            color = when {
                isToday -> Color.White
                weekdayIndex > 5 -> DfColor.OnDarkFaint.copy(alpha = 0.6f)
                else -> DfColor.OnDarkFaint
            },
            fontSize = 11.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentWidth(unbounded = true),
        )
    }
}

/** 시간대별 완료율: 어제까지 최근 14일의 평일 중 그 시간대 스낵을 마친 날. */
@Composable
private fun Slots(rates: Map<SnackSlot, SnackInsights.SlotRate>, modifier: Modifier = Modifier) {
    val days = rates[SnackSlot.MORNING]?.days ?: 0
    AnalysisCard(modifier) {
        CardHeader("시간대별 완료율", if (days > 0) "평일 ${days}일 기준" else "아직 셀 날이 없어요")
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 16.dp)) {
            SnackSlot.entries.forEach { slot ->
                val rate = rates[slot] ?: SnackInsights.SlotRate(0, 0)
                MeterRow(
                    slot.label,
                    rate.done,
                    rate.days,
                    text = if (rate.days > 0) "${rate.percent}%" else "-",
                    fill = Color.White,
                    description = "${slot.label} 완료율 ${rate.percent}퍼센트, 평일 ${rate.days}일 중 ${rate.done}일",
                )
            }
        }
    }
}

/** 부위 균형: 부위별 한 횟수. 가장 많이 한 부위만 흰색, 나머지는 옅게. */
@Composable
private fun BodyBalance(counts: Map<BodyPart, Int>, modifier: Modifier = Modifier) {
    val top = counts.values.maxOrNull() ?: 0
    AnalysisCard(modifier) {
        CardHeader("부위 균형", "동작 횟수")
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 16.dp)) {
            BodyPart.entries.forEach { part ->
                val count = counts[part] ?: 0
                MeterRow(
                    part.label,
                    count,
                    top,
                    text = "$count",
                    fill = if (top > 0 && count == top) Color.White else DfColor.OnDarkFaint,
                    description = "${part.label} ${count}번",
                )
            }
        }
    }
}

/** 강조 칸: 앉아 있는 시간을 끊은 횟수(마친 기록 수). */
@Composable
private fun Breaks(count: Int, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(DfColor.Navy, DfShape.Tile)
            .border(1.dp, DfColor.Lime.copy(alpha = 0.35f), DfShape.Tile)
            .padding(20.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            if (count > 0) {
                buildAnnotatedString {
                    append("앉아 있는 시간을 ")
                    withStyle(SpanStyle(color = DfColor.Lime)) { append("${count}번") }
                    append(" 끊었어요")
                }
            } else {
                AnnotatedString("스낵 한 번이 앉아 있는 시간을 한 번 끊어요")
            },
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.size(8.dp).clip(CircleShape).background(DfColor.Lime))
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

/** 작은 남색 칸: 이름표, 숫자, 기준 한 줄. */
@Composable
private fun SmallTile(label: String, value: String, note: String, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .background(DfColor.Navy, DfShape.Tile)
            .border(1.dp, Color.White.copy(alpha = 0.08f), DfShape.Tile)
            .padding(18.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, color = DfColor.OnNavyMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Text(note, color = DfColor.OnDarkFaint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** 남색 묶음 칸. */
@Composable
private fun AnalysisCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(DfColor.Navy, DfShape.Tile)
            .border(1.dp, Color.White.copy(alpha = 0.08f), DfShape.Tile)
            .padding(18.dp),
        content = content,
    )
}

/** 묶음 칸 제목과 오른쪽 기준 글자. */
@Composable
private fun CardHeader(title: String, note: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() },
        )
        Text(
            note,
            color = DfColor.OnDarkFaint,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 8.dp).alignByBaseline(),
        )
    }
}

/** 이름, 막대, 오른쪽 값 한 줄. */
@Composable
private fun MeterRow(label: String, value: Int, total: Int, text: String, fill: Color, description: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
    ) {
        Text(label, color = DfColor.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(72.dp))
        DfProgressBar(value, total, track = Color.White.copy(alpha = 0.12f), fill = fill, height = 8.dp, modifier = Modifier.weight(1f))
        Text(
            text,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 40.dp),
        )
    }
}

@Preview(widthDp = 390, heightDp = 1600)
@Composable
private fun AnalysisPreview() {
    DfetTheme {
        AnalysisContent(AnalysisUiState("2027-03-18", semesterWeek = 3, semesterWeeks = 16), onRetry = {})
    }
}
