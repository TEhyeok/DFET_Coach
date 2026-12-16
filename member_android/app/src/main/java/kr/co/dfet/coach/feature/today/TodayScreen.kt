package kr.co.dfet.coach.feature.today

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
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
import kr.co.dfet.coach.feature.library.CardBack
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfLogo
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.InkButton
import java.time.Duration
import java.time.Instant
import kotlin.math.abs

/**
 * 회원 #3 홈. 맨 위에 이번 주 달력, 그 아래 큰 제목(편성 몇 주차)과 오늘 한 스낵 수, 시간대별 스낵 카드를 옆으로 넘긴다.
 * 카드 위쪽은 그 스낵 동작 사진을 부채꼴로 펼친 묶음이다. 밝은 화면이라 강조는 잉크 버튼 하나. iOS `TodayView`와 같다.
 */
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onStart: (date: String, slot: SnackSlot) -> Unit,
    onAlarmSettings: () -> Unit,
    onDay: (dateKey: String) -> Unit,
    onLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 예정 스낵이 열리는 시각에 다시 읽어 카드를 연다. 화면이 꺼진 사이에 그 시각이 지났으면 앱으로 돌아올 때 읽는다.
    LaunchedEffect(state.nextUnlock) {
        val unlock = state.nextUnlock ?: return@LaunchedEffect
        delay(Duration.between(Instant.now(), unlock).toMillis().coerceAtLeast(0) + 1_000)
        viewModel.load()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (state.nextUnlock?.isAfter(Instant.now()) == false) viewModel.load()
    }
    TodayContent(state, onStart, onAlarmSettings, onDay, onLibrary, modifier)
}

@Composable
private fun TodayContent(
    state: TodayUiState,
    onStart: (String, SnackSlot) -> Unit,
    onAlarmSettings: () -> Unit,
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
        // 로고 줄. 내 정보는 탭 막대 오른쪽 원형 버튼으로 연다.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 24.dp, end = 12.dp),
        ) {
            DfLogo(height = 30.dp, color = DfColor.Ink)
        }
        WeekStrip(state, onDay, Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp))
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(DfColor.Line))
        state.programTitle?.let {
            Text(
                it,
                color = DfColor.Ink,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.8).sp,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp).semantics { heading() },
            )
        }
        if (state.states.isNotEmpty()) {
            Text(
                buildAnnotatedString {
                    append("오늘 스낵 ${state.states.size}개 중 ")
                    withStyle(SpanStyle(color = DfColor.Ink, fontWeight = FontWeight.Bold)) { append("${state.completedCount}개") }
                    append("를 했어요")
                },
                color = DfColor.Mute,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp),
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
            state.loaded -> EmptyCard(onLibrary, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp))
        }
        if (!state.alarmsOn) AlarmsOffRow(onAlarmSettings, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
    }
}

/**
 * 이번 주 월~일. 오늘은 회색 칸 안에 잉크 원과 오늘 스낵을 마친 만큼 찬 고리, 운동한 날은 운동 기록 달력처럼 잉크 원.
 * 누르면 그날 운동 기록을 연다.
 */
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
                    .then(
                        if (day.isToday) {
                            Modifier.padding(horizontal = 1.dp).background(DfColor.Background, RoundedCornerShape(14.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable(enabled = !future, role = Role.Button) { onDay(day.key) }
                    .semantics { contentDescription = description }
                    .padding(top = 8.dp, bottom = 4.dp),
            ) {
                Text(
                    day.label,
                    color = if (day.isToday) DfColor.Ink else DfColor.Mute,
                    fontSize = 13.sp,
                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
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
                // 회색 칸 위라 고리 바탕은 한 단계 진한 회색.
                drawCircle(DfColor.Border, radius = size.minDimension / 2 - inset, style = Stroke(stroke))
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
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 24.dp),
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top,
        ) { page ->
            val slot = state.states[page]
            SnackCard(slot) { onStart(slot.plan.slot) }
        }
        if (state.states.size > 1) PageDots(state.states.size, pager.currentPage)
    }
}

/** 넘기는 카드 아래 점. 보고 있는 카드는 긴 잉크 막대. */
@Composable
private fun PageDots(count: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    ) {
        repeat(count) { index ->
            val active = index == current
            val width by animateDpAsState(if (active) 18.dp else 6.dp, label = "page-dot")
            Box(Modifier.size(width = width, height = 6.dp).background(if (active) DfColor.Ink else DfColor.Border, DfShape.Pill))
        }
    }
}

/**
 * 시간대 스낵 카드 한 장: 회색 바탕 위쪽에 동작 사진 부채꼴, 아래 흰 카드에 시간대와 상태, 스낵 이름, 시간,
 * 동작 이름, 시작 버튼. 아직 시각이 안 된 스낵(예정)은 알림 시간까지 뒷면 카드와 여는 시각만 보이고 시작할 수 없다
 * (CHJ 2026-12-16 결정). iOS `SnackCard`와 같다.
 */
@Composable
private fun SnackCard(state: SlotState, onStart: () -> Unit) {
    val routine = state.plan.routine
    val locked = state.status == SlotStatus.UPCOMING
    Column(
        Modifier
            .fillMaxWidth()
            .background(DfColor.Background, DfShape.Hero)
            .border(1.dp, DfColor.Line, DfShape.Hero)
            .padding(16.dp),
    ) {
        SnackFan(routine.moves.map { it.exercise.id }, hidden = locked)
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.White, DfShape.Tile)
                .border(1.dp, DfColor.Line, DfShape.Tile)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${state.plan.slot.label} 스낵 · ${state.plan.time.text}",
                    color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StatusChip(state.status)
            }
            Text(
                if (locked) "${state.plan.time.text}에 열려요" else routine.title,
                color = DfColor.Ink, fontSize = 22.sp, fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                "${routine.durationText} · 동작 ${routine.moves.size}개",
                color = DfColor.Mute, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp),
            )
            Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(1.dp).background(DfColor.Line))
            // 카드마다 높이가 같게 두 줄 자리를 늘 잡는다.
            Text(
                if (locked) "알림 시간이 되면 어떤 동작인지 공개돼요." else routine.moves.joinToString(", ") { it.exercise.title },
                color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
            )
            InkButton(onClick = onStart, enabled = !locked, modifier = Modifier.padding(top = 12.dp)) {
                if (locked) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp).align(Alignment.CenterVertically))
                    Text("잠겨 있어요", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        if (state.status == SlotStatus.DONE) "한 번 더 하기" else "바로 시작",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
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
 * 스낵 동작 사진을 부채꼴로 편다(앞의 세 동작까지). 첫 동작이 가운데 맨 위, 다음 동작들은 양옆 뒤로 기운다.
 * 동작 이름은 카드 아래 줄에 있어 읽어 주지 않는다. [hidden]이면 사진 대신 뒷면 카드(아직 안 열린 스낵). iOS `SnackFan`과 같다.
 */
@Composable
private fun SnackFan(exerciseIds: List<String>, hidden: Boolean = false) {
    val ids = exerciseIds.take(3)
    Box(Modifier.fillMaxWidth().height(150.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        ids.forEachIndexed { index, id ->
            // 카드 자리: 가운데 0, 왼쪽 -1, 오른쪽 1. 두 장이면 가운데를 두고 반씩 벌린다.
            val spot = when (ids.size) {
                2 -> if (index == 0) -0.5f else 0.5f
                3 -> listOf(0f, -1f, 1f)[index]
                else -> 0f
            }
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .zIndex((ids.size - index).toFloat())
                    .offset(x = (60 * spot).dp, y = (6 * abs(spot)).dp)
                    .graphicsLayer { rotationZ = 8 * spot }
                    .size(width = 88.dp, height = 110.dp)
                    .shadow(8.dp, shape, ambientColor = DfColor.Ink.copy(alpha = 0.3f), spotColor = DfColor.Ink.copy(alpha = 0.3f))
                    .border(3.dp, Color.White, shape),
            ) {
                if (hidden) CardBack(Modifier.matchParentSize()) else PhotoFill(DfPhoto.move(id), Modifier.matchParentSize(), maxSidePx = 360)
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
            .heightIn(min = 56.dp)
            .clip(DfShape.Card)
            .background(DfColor.Background)
            .border(1.dp, DfColor.Line, DfShape.Card)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 10.dp),
    ) {
        Text(
            "알림을 켜면 스낵 시간에 알려 드려요", color = DfColor.Mute, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(
            "켜기", color = DfColor.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier
                .background(Color.White, DfShape.Pill)
                .border(1.dp, DfColor.Border, DfShape.Pill)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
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
            onDay = {},
            onLibrary = {},
        )
    }
}
