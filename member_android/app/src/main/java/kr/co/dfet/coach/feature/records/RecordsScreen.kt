package kr.co.dfet.coach.feature.records

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.domain.RecordsCalendar
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

private val ErrorRed = Color(0xFFB42318)

/**
 * 회원 #7 운동 기록(라이브러리 보관함, 홈 주간 달력에서 탭 위에 연다). 위에서부터 이번 주(남색 카드, 강조는 라임 숫자 하나),
 * 달력(운동한 날은 잉크 원), 고른 날의 기록과 느낌. iOS `RecordsView`와 같다. 열 때 그날부터 읽는 건 `DfetApp`이 한다.
 */
@Composable
fun RecordsScreen(viewModel: RecordsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Ink)
            }
            Text("운동 기록", color = DfColor.Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            state.loadError?.let { error ->
                Column(
                    Modifier.padding(top = 16.dp).fillMaxWidth().background(DfColor.Background, DfShape.Card).padding(16.dp),
                ) {
                    Text(error, color = DfColor.Mute, fontSize = 14.sp)
                    TextButton(onClick = viewModel::load, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text("다시 불러오기", color = DfColor.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            WeekCard(state, Modifier.padding(top = 16.dp))
            MonthCalendar(state, onMonth = viewModel::showMonth, onSelect = viewModel::select, modifier = Modifier.padding(top = 20.dp))
            SelectedDay(state, onFeeling = viewModel::setFeeling, modifier = Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
private fun WeekCard(state: RecordsUiState, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth().background(DfBrush.heroCard, DfShape.Tile).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("이번 주", color = DfColor.OnNavyMuted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("연속 ${state.streak}일", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = DfColor.Lime)) { append("${state.weekCount}번") }
                append(" 운동했어요")
            },
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.6).sp,
        )
        Row(Modifier.fillMaxWidth()) {
            state.week.forEach { day ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics { contentDescription = "${day.label}요일 ${if (day.done) "운동했어요" else "안 했어요"}" },
                ) {
                    WeekDot(day)
                    Text(
                        day.label,
                        color = if (day.isToday) Color.White else DfColor.OnNavyMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** 운동한 날은 라임 원에 체크, 안 한 날은 흐린 테두리(오늘은 흰 테두리). */
@Composable
private fun WeekDot(day: SnackStats.Day) {
    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
        if (day.done) {
            Box(Modifier.size(30.dp).background(DfColor.Lime, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(18.dp))
            }
        } else {
            Canvas(Modifier.size(30.dp)) {
                val stroke = 1.5.dp.toPx()
                drawCircle(
                    Color.White.copy(alpha = if (day.isToday) 1f else 0.25f),
                    radius = (size.minDimension - stroke) / 2,
                    style = Stroke(stroke),
                )
            }
        }
    }
}

@Composable
private fun MonthCalendar(
    state: RecordsUiState,
    onMonth: (Long) -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().background(DfColor.Background, DfShape.Tile).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onMonth(-1)
            }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 달", tint = DfColor.Ink)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            ) {
                Text(state.monthTitle, color = DfColor.Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                Text("${state.monthCount}번 운동했어요", color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            IconButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onMonth(1)
            }, enabled = state.canShowNextMonth) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "다음 달",
                    tint = if (state.canShowNextMonth) DfColor.Ink else DfColor.Border,
                )
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            SnackStats.weekdayLabels.forEach { label ->
                Box(Modifier.weight(1f).height(20.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = DfColor.Mute, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        state.cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { cell -> DayCell(cell, cell.key == state.selectedKey, onSelect, Modifier.weight(1f)) }
            }
        }
    }
}

/** 운동한 날은 잉크 원에 흰 숫자, 고른 날은 바깥 잉크 고리(작은 점은 잘 안 보였다), 오늘은 굵은 숫자. */
@Composable
private fun DayCell(cell: RecordsCalendar.Cell, selected: Boolean, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val key = cell.key
    if (key == null) {
        Spacer(modifier.height(46.dp))
        return
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 46.dp)
            .selectable(selected = selected, enabled = !cell.isFuture, role = Role.Button) {
                if (!selected) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onSelect(key)
            }
            .semantics { contentDescription = RecordsCalendar.dayTitle(key) + if (cell.done) ", 운동한 날" else "" },
    ) {
        if (selected) Box(Modifier.size(42.dp).border(2.dp, DfColor.Ink, CircleShape))
        val circle = if (cell.done) Modifier.background(DfColor.Ink, CircleShape) else Modifier
        Box(Modifier.size(34.dp).then(circle).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Text(
                "${cell.day}",
                color = when {
                    cell.done -> Color.White
                    cell.isFuture -> DfColor.TabInactive
                    else -> DfColor.Ink
                },
                fontSize = 15.sp,
                fontWeight = if (cell.done || cell.isToday || selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun SelectedDay(
    state: RecordsUiState,
    onFeeling: (RecordsCalendar.Entry, Feeling) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        Text(
            state.selectedTitle,
            color = DfColor.Ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.semantics { heading() },
        )
        state.feelingError?.let { Text(it, color = ErrorRed, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        val entries = state.entries
        if (entries.isEmpty()) {
            Text(
                if (state.selectedKey == state.todayKey) "오늘은 아직 기록이 없어요." else "이날은 기록이 없어요.",
                color = DfColor.Mute,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().background(DfColor.Background, DfShape.Card).padding(16.dp),
            )
        } else {
            entries.forEach { entry -> EntryRow(entry, onFeeling) }
        }
    }
}

@Composable
private fun EntryRow(entry: RecordsCalendar.Entry, onFeeling: (RecordsCalendar.Entry, Feeling) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, DfShape.Card)
            .border(1.dp, DfColor.Line, DfShape.Card)
            .padding(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            PhotoFill(
                DfPhoto.move(entry.exerciseId.orEmpty()),
                Modifier.size(width = 44.dp, height = 55.dp).clip(RoundedCornerShape(10.dp)),
                maxSidePx = 160,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    entry.title,
                    color = DfColor.Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(entry.detail, color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        if (entry.canSetFeeling) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.semantics { contentDescription = "느낌" },
            ) {
                Feeling.entries.forEach { feeling -> FeelingChip(feeling, entry.log.feeling == feeling) { onFeeling(entry, feeling) } }
            }
        }
    }
}

@Composable
private fun FeelingChip(feeling: Feeling, on: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 44.dp)
            .selectable(selected = on, role = Role.RadioButton) {
                if (!on) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            },
    ) {
        Text(
            feeling.label,
            color = if (on) Color.White else DfColor.Ink,
            fontSize = 13.sp,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier
                .background(if (on) DfColor.Ink else DfColor.Background, DfShape.Pill)
                .heightIn(min = 34.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}
