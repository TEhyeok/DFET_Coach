package kr.co.dfet.coach.feature.today

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.Difficulty
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.LibraryTab
import kr.co.dfet.coach.domain.Routine
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SlotState
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.TodayPlanner
import kr.co.dfet.coach.feature.library.ExerciseDetailScreen
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.components.Pictogram
import kr.co.dfet.coach.ui.components.PictogramPattern
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfLogo
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons
import kr.co.dfet.coach.ui.theme.LimeButton

/** 회원 #3 홈. GetSet 시안: 어두운 위쪽(인사말·시간대) → 오늘의 스낵 카드(바로 시작) → 나의 즐겨찾기. iOS `TodayView`와 같다. */
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onStart: (date: String, slot: SnackSlot) -> Unit,
    onStartExercise: (date: String, exerciseId: String) -> Unit,
    onAlarmSettings: () -> Unit,
    onMe: () -> Unit,
    onShowFavorites: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.selected?.let { exercise ->
        BackHandler { viewModel.open(null) }
        ExerciseDetailScreen(
            exercise = exercise,
            isFavorite = state.favorites.any { it.id == exercise.id },
            onFavoriteChange = { on -> viewModel.setFavorite(exercise, on) },
            onBack = { viewModel.open(null) },
            onStart = { onStartExercise(state.dateKey, exercise.id) },
            modifier = modifier,
            favoriteSaveFailed = state.favoriteSaveFailed,
        )
        return
    }
    TodayContent(
        state = state,
        onStart = onStart,
        onOpen = viewModel::open,
        onAlarmSettings = onAlarmSettings,
        onMe = onMe,
        onShowFavorites = onShowFavorites,
        onOrder = viewModel::setFavoriteOrder,
        modifier = modifier,
    )
}

@Composable
private fun TodayContent(
    state: TodayUiState,
    onStart: (String, SnackSlot) -> Unit,
    onOpen: (Exercise) -> Unit,
    onAlarmSettings: () -> Unit,
    onMe: () -> Unit,
    onShowFavorites: () -> Unit,
    onOrder: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    LightStatusBarIcons()
    Column(modifier.fillMaxSize().background(Color.White)) {
        // 위 막대: 상태 표시줄까지 남색(iOS 내비게이션 막대와 같다). 스크롤해도 남는다.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(DfColor.NavyTop)
                .statusBarsPadding()
                .height(52.dp)
                .padding(start = 24.dp, end = 12.dp),
        ) {
            DfLogo()
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onMe, modifier = Modifier.semantics { contentDescription = "내 정보" }) {
                LineIconView(LineIcon.GEAR, 24.dp, Color.White, lineWidth = 1.8f)
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Box {
                HomeBackdrop(
                    Modifier
                        .matchParentSize()
                        .overflowBottom(64.dp),
                )
                Greeting(state)
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                state.loadError?.let {
                    Text(
                        it, color = DfColor.Mute, fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth().background(DfColor.Background, DfShape.Card).padding(16.dp),
                    )
                }
                state.hero?.let { hero -> HeroCard(hero, state.heroCaption) { onStart(state.dateKey, hero.plan.slot) } }
                if (!state.alarmsOn) AlarmsOffRow(onAlarmSettings, Modifier.padding(top = 12.dp))
                Favorites(state, onOpen, onShowFavorites, onOrder, Modifier.padding(top = 30.dp, bottom = 24.dp))
            }
        }
    }
}

@Composable
private fun Greeting(state: TodayUiState) {
    val greeting = state.greeting
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 26.dp)) {
        Text(state.dateTitle, color = DfColor.OnNavyMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Text(
            buildAnnotatedString {
                append(greeting.title + "\n")
                withStyle(SpanStyle(color = DfColor.Lime)) { append(greeting.highlight) }
                append(greeting.rest)
            },
            color = Color.White,
            fontSize = 28.sp,
            lineHeight = 35.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.8).sp,
            modifier = Modifier.padding(top = 6.dp).semantics { heading() },
        )
        if (state.states.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 14.dp)) {
                state.states.forEach { SlotPill(it) }
            }
        }
    }
}

@Composable
private fun SlotPill(state: SlotState) {
    val now = state.status == SlotStatus.NOW
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .alpha(if (state.status == SlotStatus.MISSED) 0.55f else 1f)
            .background(if (now) Color.White else Color.White.copy(alpha = 0.08f), DfShape.Pill)
            .padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp)
            .clearAndSetSemantics {
                contentDescription = "${state.plan.slot.label} ${state.plan.time.text} ${state.status.label}"
            },
    ) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            when (state.status) {
                SlotStatus.DONE -> {
                    Box(Modifier.size(16.dp).background(DfColor.Lime, CircleShape))
                    Icon(Icons.Filled.Check, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(11.dp))
                }
                SlotStatus.NOW -> {
                    Box(Modifier.size(16.dp).border(1.5.dp, DfColor.Ink, CircleShape))
                    Box(Modifier.size(7.dp).background(DfColor.Ink, CircleShape))
                }
                SlotStatus.UPCOMING, SlotStatus.MISSED ->
                    Box(Modifier.size(16.dp).background(Color.White.copy(alpha = 0.13f), CircleShape))
            }
        }
        Text(
            state.plan.time.text,
            color = if (now) DfColor.Ink else DfColor.OnNavyMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun HeroCard(state: SlotState, caption: String?, onStart: () -> Unit) {
    val routine = state.plan.routine
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(20.dp, DfShape.Hero, ambientColor = DfColor.Deep, spotColor = DfColor.Deep)
            .background(DfBrush.heroCard, DfShape.Hero)
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                caption?.let { Text(it, color = DfColor.Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                Text(routine.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            Text(
                buildAnnotatedString {
                    append("${routine.minutes}")
                    withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)) { append("분") }
                },
                color = DfColor.Lime,
                fontSize = 56.sp,
                lineHeight = 56.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.offset(y = (-8).dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 14.dp)) {
            routine.moves.forEach { move -> MoveTile(move.exercise, Modifier.weight(1f)) }
        }
        LimeButton(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text("바로 시작", fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun MoveTile(exercise: Exercise, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 7.dp),
    ) {
        Pictogram(exercise.id, 34.dp, color = DfColor.OnDark, lineWidth = 3.6f)
        Text(
            exercise.title, color = DfColor.OnDark, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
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

@Composable
private fun Favorites(
    state: TodayUiState,
    onOpen: (Exercise) -> Unit,
    onShowAll: () -> Unit,
    onOrder: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "나의 즐겨찾기", color = DfColor.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                "전체 보기", color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(DfShape.Pill).clickable(onClick = onShowAll).padding(8.dp),
            )
        }
        if (state.favorites.isEmpty()) {
            Text(
                "라이브러리에서 하트를 누른 동작이 여기에 모여요.", color = DfColor.Mute, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().background(DfColor.Background, DfShape.Card).padding(16.dp),
            )
            return@Column
        }
        SegmentedPills(state.favoriteOrder, onOrder)
        state.sortedFavorites.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { FavoriteCard(it, { onOpen(it) }, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FavoriteCard(exercise: Exercise, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(DfShape.Card)
            .background(Color.White)
            .border(1.dp, DfColor.Line, DfShape.Card)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Pictogram(exercise.id, 40.dp, color = DfColor.Navy, lineWidth = 3.4f)
            Text(
                exercise.title, color = DfColor.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
            )
            Text("${exercise.bodyPart.label} · ${exercise.durationMinutes}분", color = DfColor.Mute, fontSize = 12.sp)
        }
        Icon(
            Icons.Filled.Favorite, contentDescription = null, tint = DfColor.Ink,
            modifier = Modifier.align(Alignment.TopEnd).size(16.dp),
        )
    }
}

/** 둥근 바탕 위 세 칸 고르기(부위·상황·시간). 고른 칸은 잉크색. */
@Composable
private fun SegmentedPills(selected: LibraryTab, onSelect: (LibraryTab) -> Unit) {
    Row(Modifier.fillMaxWidth().background(DfColor.Background, DfShape.Pill).padding(4.dp)) {
        LibraryTab.entries.forEach { tab ->
            val on = tab == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
                    .clip(DfShape.Pill)
                    .background(if (on) DfColor.Ink else Color.Transparent)
                    .clickable { onSelect(tab) },
            ) {
                Text(
                    tab.shortLabel,
                    color = if (on) Color.White else DfColor.Mute,
                    fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

/** 홈 위쪽 어두운 면: 그라데이션 + 옅은 동작 그림 무늬, 아래 변은 비스듬하다. */
@Composable
private fun HomeBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(SlantedBottomShape(46.dp))
            .drawBehind { drawRect(DfBrush.homeTop(size.height)) },
    ) {
        PictogramPattern(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset(x = (-24).dp, y = (-8).dp),
        )
    }
}

/** 아래 변이 오른쪽으로 올라가는 사각형. */
private class SlantedBottomShape(private val slant: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val drop = with(density) { slant.toPx() }
        return Outline.Generic(
            Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height - drop)
                lineTo(0f, size.height)
                close()
            },
        )
    }
}

/** 크기는 그대로 두고 아래로 [extra]만큼 더 그린다(카드 윗부분이 어두운 면에 걸치게). */
private fun Modifier.overflowBottom(extra: Dp): Modifier = layout { measurable, constraints ->
    val extraPx = extra.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minHeight = constraints.minHeight + extraPx, maxHeight = constraints.maxHeight + extraPx),
    )
    layout(placeable.width, (placeable.height - extraPx).coerceAtLeast(0)) { placeable.place(0, 0) }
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
    DfetTheme {
        TodayContent(
            state = TodayUiState(
                dateKey = "2027-03-18",
                dateTitle = "3월 18일 목요일",
                now = now,
                states = TodayPlanner.states(plans, logs, now),
                alarmsOn = true,
                favorites = listOf(squat, calf),
            ),
            onStart = { _, _ -> },
            onOpen = {},
            onAlarmSettings = {},
            onMe = {},
            onShowFavorites = {},
            onOrder = {},
        )
    }
}
