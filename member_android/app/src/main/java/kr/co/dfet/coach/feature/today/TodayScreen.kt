package kr.co.dfet.coach.feature.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.Difficulty
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.Routine
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SlotState
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.domain.TodayPlanner
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfLogo
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.InkButton

/**
 * 회원 #3 홈. 맨 위에 이번 주 달력, 그 아래 큰 제목(편성 몇 주차), 시간대별 스낵 카드를 옆으로 넘긴다.
 * 카드 위쪽은 그 스낵 동작들의 사진 카드 묶음이다. 밝은 화면이라 강조는 잉크 버튼 하나. iOS `TodayView`와 같다.
 */
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onStart: (date: String, slot: SnackSlot) -> Unit,
    onAlarmSettings: () -> Unit,
    onMe: () -> Unit,
    onDay: (dateKey: String) -> Unit,
    onLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TodayContent(state, onStart, onAlarmSettings, onMe, onDay, onLibrary, modifier)
}

@Composable
private fun TodayContent(
    state: TodayUiState,
    onStart: (String, SnackSlot) -> Unit,
    onAlarmSettings: () -> Unit,
    onMe: () -> Unit,
    onDay: (String) -> Unit,
    onLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 24.dp, end = 12.dp),
        ) {
            DfLogo(size = 26, color = DfColor.Ink)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onMe, modifier = Modifier.semantics { contentDescription = "내 정보" }) {
                LineIconView(LineIcon.GEAR, 24.dp, DfColor.Ink, lineWidth = 1.8f)
            }
        }
        WeekStrip(state, onDay, Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp))
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(DfColor.Line))
        state.programTitle?.let {
            Text(
                it,
                color = DfColor.Ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp).semantics { heading() },
            )
        }
        state.loadError?.let {
            Text(
                it, color = DfColor.Mute, fontSize = 14.sp,
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp)
                    .fillMaxWidth()
                    .background(DfColor.Background, DfShape.Card)
                    .padding(16.dp),
            )
        }
        when {
            state.states.isNotEmpty() -> SnackCards(state) { slot -> onStart(state.dateKey, slot) }
            state.loaded -> EmptyCard(onLibrary, Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp))
        }
        if (!state.alarmsOn) AlarmsOffRow(onAlarmSettings, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp))
    }
}

/** 이번 주 월~일. 오늘은 잉크 원과 오늘 스낵을 마친 만큼 찬 고리, 운동한 날은 기록 탭 달력처럼 잉크 원. 누르면 기록 탭에서 그날을 연다. */
@Composable
private fun WeekStrip(state: TodayUiState, onDay: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        state.week.forEach { day ->
            val future = day.key > state.dateKey
            val number = day.key.takeLast(2).toInt()
            val description = when {
                day.isToday -> "오늘 ${day.label}요일 ${number}일, 스낵 ${state.states.size}개 중 ${state.completedCount}개를 했어요"
                day.done -> "${day.label}요일 ${number}일, 운동했어요"
                else -> "${day.label}요일 ${number}일"
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = !future, role = Role.Button) { onDay(day.key) }
                    .semantics { contentDescription = description },
            ) {
                Text(
                    day.label, color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clearAndSetSemantics {},
                )
                DayNumber(day, number, future, state.todayProgress)
            }
        }
    }
}

@Composable
private fun DayNumber(day: SnackStats.Day, number: Int, future: Boolean, todayProgress: Float) {
    Box(Modifier.size(46.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (day.isToday) {
            Canvas(Modifier.size(44.dp)) {
                val stroke = 3.dp.toPx()
                val inset = stroke / 2
                drawCircle(DfColor.Line, radius = size.minDimension / 2 - inset, style = Stroke(stroke))
                if (todayProgress > 0f) {
                    drawArc(
                        DfColor.Ink,
                        startAngle = -90f,
                        sweepAngle = 360f * todayProgress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
        }
        val filled = day.isToday || day.done
        Box(
            Modifier.size(34.dp).background(if (filled) DfColor.Ink else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$number",
                color = when {
                    filled -> Color.White
                    future -> DfColor.TabInactive
                    else -> DfColor.Ink
                },
                fontSize = 16.sp,
                fontWeight = if (day.isToday) FontWeight.Black else FontWeight.SemiBold,
            )
        }
    }
}

/** 시간대 스낵 카드를 옆으로 넘긴다. 처음에는 지금 할 스낵(없으면 마지막 카드)을 보여 준다. */
@Composable
private fun SnackCards(state: TodayUiState, onStart: (SnackSlot) -> Unit) {
    val focus = state.states.indexOfFirst { it.plan.slot == state.focusedSlot }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = focus) { state.states.size }
    // 다시 불러와 지금 할 스낵이 바뀌면(스낵을 마치고 돌아옴) 그 카드로 옮긴다.
    LaunchedEffect(focus) { if (pager.currentPage != focus) pager.scrollToPage(focus) }
    HorizontalPager(
        state = pager,
        // 카드 그림자가 잘리지 않게 위아래로 띄운다.
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
        pageSpacing = 12.dp,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.padding(top = 4.dp),
    ) { page ->
        val slot = state.states[page]
        SnackCard(slot) { onStart(slot.plan.slot) }
    }
}

/** 시간대 스낵 카드 한 장: 동작 사진 묶음, 시간대·스낵 이름과 상태, 동작 칸, 시간, 한 줄 안내, 시작 버튼. */
@Composable
private fun SnackCard(state: SlotState, onStart: () -> Unit) {
    val routine = state.plan.routine
    val done = state.status == SlotStatus.DONE
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(10.dp, DfShape.Hero, ambientColor = DfColor.Ink.copy(alpha = 0.25f), spotColor = DfColor.Ink.copy(alpha = 0.25f))
            .background(Color.White, DfShape.Hero)
            .border(1.dp, DfColor.Line, DfShape.Hero)
            .padding(18.dp),
    ) {
        MoveDeck(routine.moves.map { it.exercise })
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "${state.plan.slot.label} 스낵 · ${state.plan.time.text}",
                    color = DfColor.Mute, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
                Text(
                    routine.title, color = DfColor.Ink, fontSize = 21.sp, fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            StatusChip(state.status)
        }
        // 동작마다 한 칸. 다 하면 모두 찬다.
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 14.dp).fillMaxWidth().clearAndSetSemantics {},
        ) {
            routine.moves.forEach {
                Box(Modifier.weight(1f).height(6.dp).background(if (done) DfColor.Ink else DfColor.Line, DfShape.Pill))
            }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth()) {
            Text(
                if (done) "다 했어요" else "시작 전", color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${routine.durationText} · 동작 ${routine.moves.size}개",
                color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            )
        }
        Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(1.dp).background(DfColor.Line))
        Text(
            TodayPlanner.cardLine(state),
            color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
        )
        InkButton(onClick = onStart, modifier = Modifier.padding(top = 14.dp)) {
            Text(if (done) "한 번 더 하기" else "바로 시작", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 카드 오른쪽 위 상태: 지금은 잉크, 완료는 라임, 예정·지나감은 회색. */
@Composable
private fun StatusChip(status: SlotStatus) {
    val (foreground, background) = when (status) {
        SlotStatus.NOW -> Color.White to DfColor.Ink
        SlotStatus.DONE -> DfColor.Ink to DfColor.Lime
        SlotStatus.UPCOMING, SlotStatus.MISSED -> DfColor.ChipMutedText to DfColor.ChipMuted
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.background(background, DfShape.Pill).padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        if (status == SlotStatus.DONE) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = foreground, modifier = Modifier.size(12.dp))
        }
        Text(status.label, color = foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * 스낵 동작 사진 카드 묶음(모아 둔 카드처럼 겹쳐 쌓는다). 첫 동작은 사진과 이름이 다 보이고,
 * 뒤 동작들은 오른쪽으로 겹쳐 쌓여 사진 가운데 띠만 보인다. 높이는 너비의 3/4. iOS `MoveDeck`과 같다.
 */
@Composable
private fun MoveDeck(exercises: List<Exercise>) {
    val description = "동작 ${exercises.size}개: " + exercises.joinToString(", ") { it.title }
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(4f / 3f).clearAndSetSemantics { contentDescription = description },
    ) {
        // 뒤 카드가 앞 카드 밑으로 들어가는 너비.
        val overlap = 14.dp
        val front = maxWidth * 0.48f
        val photoHeight = front * 5f / 4f
        val labelHeight = maxHeight - photoHeight
        // 동작이 적으면 띠가 앞 카드만큼 넓어지지 않게 한다.
        val slice = minOf((maxWidth - front) / maxOf(exercises.size - 1, 1), front - overlap)
        exercises.forEachIndexed { index, exercise ->
            if (index == 0) {
                DeckCard(exercise, front, photoHeight, labelHeight, label = true, Modifier.zIndex(exercises.size.toFloat()))
            } else {
                DeckCard(
                    exercise, slice + overlap, photoHeight, labelHeight, label = false,
                    Modifier.offset(x = front - overlap + slice * (index - 1)).zIndex((exercises.size - index).toFloat()),
                )
            }
        }
    }
}

@Composable
private fun DeckCard(
    exercise: Exercise,
    width: Dp,
    photoHeight: Dp,
    labelHeight: Dp,
    label: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .width(width)
            // 밝은 스튜디오 사진끼리 겹쳐도 카드 경계가 보이게 옅은 그림자.
            .shadow(3.dp, shape, ambientColor = DfColor.Ink.copy(alpha = 0.3f), spotColor = DfColor.Ink.copy(alpha = 0.3f))
            .clip(shape)
            .background(Color.White)
            .border(1.dp, DfColor.Line, shape),
    ) {
        PhotoFill(DfPhoto.move(exercise.id), Modifier.size(width, photoHeight))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.size(width, labelHeight).padding(horizontal = 6.dp),
        ) {
            if (label) {
                Text(
                    exercise.title, color = DfColor.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(exercise.bodyPart.label, color = DfColor.Mute, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun EmptyCard(onLibrary: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(Color.White, DfShape.Hero)
            .border(1.dp, DfColor.Line, DfShape.Hero)
            .padding(20.dp),
    ) {
        Text("오늘 정해진 스낵이 없어요", color = DfColor.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text("라이브러리에서 해 볼 동작을 골라 봐요.", color = DfColor.Mute, fontSize = 14.sp)
        InkButton(onClick = onLibrary, modifier = Modifier.padding(top = 10.dp)) {
            Text("라이브러리 보기", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AlarmsOffRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(DfShape.Card)
            .background(DfColor.Background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        LineIconView(LineIcon.BELL, 18.dp, DfColor.Ink)
        Text(
            "알림을 켜면 스낵 시간에 알려 드려요", color = DfColor.Mute, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text("켜기", color = DfColor.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TodayPreview() {
    val ex = { id: String, title: String, sec: Int, part: BodyPart, d: Difficulty -> Exercise(id, title, sec, part, d) }
    val squat = ex("chair-squat", "의자 스쿼트", 180, BodyPart.LOWER_BODY, Difficulty.NORMAL)
    val calf = ex("calf-raise", "까치발 들기", 60, BodyPart.LOWER_BODY, Difficulty.EASY)
    val march = ex("march-in-place", "제자리 걷기", 240, BodyPart.FULL_BODY, Difficulty.EASY)
    val lower = Routine("lower-body", "하체 깨우기", 10, listOf(Routine.Move(squat, 50), Routine.Move(calf, 50), Routine.Move(march, 50)))
    val plans = listOf(
        SlotPlan(SnackSlot.MORNING, ClockTime(9, 0), Routine.single(march)),
        SlotPlan(SnackSlot.LUNCH, ClockTime(12, 30), lower),
        SlotPlan(SnackSlot.AFTERNOON, ClockTime(16, 0), Routine.single(calf)),
    )
    val now = ClockTime(12, 30)
    val logs = listOf(SnackLog("2027-03-18", SnackSlot.MORNING, sessionId = "wake-up", completed = true))
    val states = TodayPlanner.states(plans, logs, now)
    DfetTheme {
        TodayContent(
            state = TodayUiState(
                dateKey = "2027-03-18",
                now = now,
                states = states,
                loaded = true,
                alarmsOn = true,
                week = SnackStats.week("2027-03-18", setOf("2027-03-15", "2027-03-16", "2027-03-18")),
                programTitle = "3주차 목요일",
                focusedSlot = TodayPlanner.focusSlot(states),
            ),
            onStart = { _, _ -> },
            onAlarmSettings = {},
            onMe = {},
            onDay = {},
            onLibrary = {},
        )
    }
}
