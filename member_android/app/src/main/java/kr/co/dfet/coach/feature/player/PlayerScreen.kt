package kr.co.dfet.coach.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kr.co.dfet.coach.domain.Routine
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.feature.exercise.ExerciseVideo
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.components.Pictogram
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.InkButton
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons
import kr.co.dfet.coach.ui.theme.LimeButton

/**
 * 회원 #4 스낵 플레이어. GetSet 시안: 전체 화면 카운트다운 → 동작 진행(동작마다 타이머, 끝나면 저절로 다음) → 라임 완료 화면.
 * iOS `PlayerView`와 같다. [onAlarmSettings]는 완료 화면의 '운동 알림 받기'(플레이어를 닫고 알림 설정을 연다).
 */
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onClose: () -> Unit, onAlarmSettings: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmQuit by remember { mutableStateOf(false) }
    var resumeAfterDialog by remember { mutableStateOf(false) }
    val askQuit = {
        resumeAfterDialog = !state.isPaused
        viewModel.pause()
        confirmQuit = true
    }
    val keepGoing = {
        confirmQuit = false
        if (resumeAfterDialog) viewModel.resume()
    }

    BackHandler { if (state.phase == PlayerPhase.RUNNING) askQuit() else onClose() }
    // 운동하는 동안 화면이 꺼지지 않게.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // 앱을 벗어나면 멈춘다. 돌아와서 '계속하기'를 누른다.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.pause() }
    // 0.1초마다 실제로 흐른 시간을 넘긴다. 멈추면(isTicking false) 이 작업이 끝난다.
    LaunchedEffect(state.isTicking) {
        if (!state.isTicking) return@LaunchedEffect
        var last = System.nanoTime()
        while (isActive) {
            delay(100)
            val now = System.nanoTime()
            viewModel.tick((now - last) / 1e9)
            last = now
        }
    }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state.segmentIndex) {
        if (state.segmentIndex > 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    LaunchedEffect(state.phase) {
        if (state.phase == PlayerPhase.DONE) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    when (state.phase) {
        PlayerPhase.LOADING -> {
            LightStatusBarIcons()
            Box(Modifier.fillMaxSize().background(DfColor.Black), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        }
        PlayerPhase.NOT_FOUND -> NotFound(onClose)
        PlayerPhase.COUNTDOWN -> CountdownScreen(state, onClose, viewModel::startNow)
        PlayerPhase.RUNNING -> RunScreen(state, onQuit = askQuit, onTogglePause = viewModel::togglePause, onSkip = viewModel::skip)
        PlayerPhase.DONE -> DoneScreen(state, onHome = onClose, onAlarms = onAlarmSettings, onRetry = viewModel::retrySave)
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = keepGoing,
            title = { Text("운동을 그만할까요?") },
            text = { Text("지금 그만두면 이번 스낵은 기록에 남지 않아요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmQuit = false
                    onClose()
                }) { Text("그만하기", color = Color(0xFFB42318), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = keepGoing) { Text("계속하기", color = DfColor.Ink) } },
            containerColor = Color.White,
        )
    }
}

@Composable
private fun NotFound(onClose: () -> Unit) {
    LightStatusBarIcons()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        modifier = Modifier.fillMaxSize().background(DfColor.Black).padding(20.dp),
    ) {
        Text(
            "이 스낵을 찾지 못했어요. 홈에서 다시 열어 주세요.",
            color = DfColor.OnDark,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        LimeButton(onClick = onClose, modifier = Modifier.width(160.dp)) {
            Text("닫기", fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** 위쪽 줄: 닫기(X)와 가운데 제목. */
@Composable
private fun PlayerHeader(title: String, onClose: () -> Unit, modifier: Modifier = Modifier, closeLabel: String = "닫기") {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Filled.Close, contentDescription = closeLabel, tint = Color.White)
        }
        Text(
            title,
            color = DfColor.OnNavyMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(44.dp))
    }
}

// 카운트다운

@Composable
private fun CountdownScreen(state: PlayerUiState, onClose: () -> Unit, onStartNow: () -> Unit) {
    LightStatusBarIcons()
    val first = state.routine?.moves?.firstOrNull()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(DfBrush.countdown(size, 520.dp.toPx())) }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
    ) {
        PlayerHeader(state.title, onClose)
        Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(240.dp)
                .clearAndSetSemantics { contentDescription = "${state.countdownNumber}초 뒤 시작" },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                ring(fraction = (state.countdownLeft / PlayerViewModel.COUNTDOWN_SECONDS).toFloat(), width = 6.dp.toPx())
            }
            Text(
                "${state.countdownNumber}",
                color = DfColor.Lime,
                fontSize = 150.sp,
                lineHeight = 150.sp,
                fontWeight = FontWeight.Black,
            )
        }
        if (first != null) {
            Text(
                "첫 동작 · 1/${state.moveCount}",
                color = DfColor.OnNavyMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 34.dp),
            )
            Text(
                first.exercise.title,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
        if (first != null) StartCard(first, onStartNow)
    }
}

@Composable
private fun StartCard(move: Routine.Move, onStartNow: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.06f), DfShape.Tile)
            .padding(start = 18.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
    ) {
        Pictogram(move.exercise.id, 34.dp, color = Color.White, lineWidth = 3.6f)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "${move.seconds}초 · ${move.exercise.difficulty.label}",
                color = DfColor.OnDarkFaint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                move.exercise.steps.firstOrNull() ?: move.exercise.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onStartNow) {
            Text("바로 시작", color = DfColor.Lime, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// 동작 진행

@Composable
private fun RunScreen(state: PlayerUiState, onQuit: () -> Unit, onTogglePause: () -> Unit, onSkip: () -> Unit) {
    LightStatusBarIcons()
    Column(Modifier.fillMaxSize().background(DfColor.Black)) {
        // 작은 화면에서도 아래 버튼이 늘 보이게, 위쪽만 스크롤한다.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Stage(state, onQuit)
            Info(state, Modifier.padding(top = 18.dp))
            NextRow(state, Modifier.padding(top = 20.dp))
        }
        Controls(state, onQuit, onTogglePause, onSkip, Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Stage(state: PlayerUiState, onQuit: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(DfBrush.stage).statusBarsPadding()) {
        ProgressBars(state, Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
        PlayerHeader(
            "${state.name} · 남은 시간 ${state.remainingText}",
            onQuit,
            Modifier.padding(horizontal = 12.dp),
            closeLabel = "그만하기",
        )
        Box(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
            Box(Modifier.fillMaxWidth().alpha(if (state.isPaused) 0.45f else 1f), contentAlignment = Alignment.TopCenter) {
                Figure(state.focusMove)
            }
            Text(
                if (state.focusMove?.exercise?.videoUrl == null) "영상 준비 중" else "시범 영상",
                color = DfColor.OnNavyMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(start = 20.dp)
                    .background(Color.White.copy(alpha = 0.1f), DfShape.Pill)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
            if (state.isPaused) {
                Text(
                    "일시정지",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.White.copy(alpha = 0.14f), DfShape.Pill)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Figure(move: Routine.Move?) {
    move ?: return
    val url = move.exercise.videoUrl
    if (url != null) {
        ExerciseVideo(url)
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 18.dp)) {
        Crossfade(targetState = move.exercise.id, animationSpec = tween(300), label = "pictogram") { id ->
            Pictogram(id, 210.dp, color = Color(0xFFE8EDF7), lineWidth = 2.2f)
        }
        Box(Modifier.width(270.dp).height(1.dp).background(Color.White.copy(alpha = 0.15f)))
    }
}

/** 위쪽 진행 막대: 동작마다 한 칸. */
@Composable
private fun ProgressBars(state: PlayerUiState, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth().clearAndSetSemantics {}) {
        repeat(state.moveCount) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(DfShape.Pill)
                    .background(Color.White.copy(alpha = 0.15f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(state.run.moveProgress(index).toFloat())
                        .background(DfColor.Lime),
                )
            }
        }
    }
}

@Composable
private fun Info(state: PlayerUiState, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(caption(state), color = DfColor.Lime, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            state.focusMove?.let { move ->
                Text(
                    move.exercise.title,
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            state.tip?.let { Text(it, color = DfColor.OnNavyMuted, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        }
        state.run.position?.let { position ->
            TimerRing(
                remaining = if (position.length > 0) (position.remaining / position.length).toFloat() else 0f,
                seconds = position.secondsLeft,
            )
        }
    }
}

private fun caption(state: PlayerUiState): String {
    val number = "${state.focusIndex + 1}/${state.moveCount}"
    if (state.isResting) return "쉬는 시간 · 다음 $number"
    val move = state.focusMove ?: return "동작 $number"
    return "동작 $number · ${move.exercise.difficulty.label}"
}

/** 동작 타이머: 남은 비율만큼 라임 호, 가운데 남은 초. */
@Composable
private fun TimerRing(remaining: Float, seconds: Int) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(118.dp)
            .clearAndSetSemantics { contentDescription = "${seconds}초 남음" },
    ) {
        Canvas(Modifier.fillMaxSize()) { ring(fraction = remaining, width = 7.dp.toPx(), track = Color.White.copy(alpha = 0.1f)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$seconds", color = Color.White, fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black)
            Text("초", color = DfColor.OnNavyMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** 원 둘레 바탕 + 12시부터 시계 방향으로 [fraction]만큼 라임 호. */
private fun DrawScope.ring(fraction: Float, width: Float, track: Color = Color.White.copy(alpha = 0.08f)) {
    val inset = width / 2
    val arcSize = Size(size.width - width, size.height - width)
    drawCircle(track, radius = (size.minDimension - width) / 2, style = Stroke(width))
    drawArc(
        DfColor.Lime,
        startAngle = -90f,
        sweepAngle = 360f * fraction.coerceIn(0f, 1f),
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = arcSize,
        style = Stroke(width, cap = StrokeCap.Round),
    )
}

@Composable
private fun NextRow(state: PlayerUiState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics(mergeDescendants = true) {},
        ) {
            val next = state.nextMove
            if (next != null) {
                Pictogram(next.exercise.id, 40.dp, color = DfColor.OnDarkFaint, lineWidth = 3.4f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val rest = state.run.restSeconds
                    Text(
                        if (rest > 0) "다음 · 휴식 ${rest}초 뒤" else "다음",
                        color = DfColor.OnDarkFaint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(next.exercise.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text("${next.seconds}초", color = DfColor.OnDarkFaint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            } else {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    LineIconView(LineIcon.FLAG, 20.dp, DfColor.OnDarkFaint)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("마지막 동작", color = DfColor.OnDarkFaint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("이 동작을 마치면 끝이에요", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Controls(
    state: PlayerUiState,
    onQuit: () -> Unit,
    onTogglePause: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
    ) {
        SquareButton(onQuit, "그만하기") { Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White) }
        LimeButton(onClick = onTogglePause, modifier = Modifier.weight(1f), height = 62.dp, shape = DfShape.Tile) {
            if (state.isPaused) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text("계속하기", fontSize = 18.sp, fontWeight = FontWeight.Black)
            } else {
                LineIconView(LineIcon.PAUSE, 20.dp, DfColor.Ink, Modifier.align(Alignment.CenterVertically))
                Text("일시정지", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }
        SquareButton(onSkip, if (state.isResting) "쉬는 시간 넘기기" else "다음 동작으로 넘기기") {
            Text("다음", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SquareButton(onClick: () -> Unit, label: String, size: Dp = 62.dp, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(DfShape.Tile)
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = label },
    ) { content() }
}

// 완료

@Composable
private fun DoneScreen(state: PlayerUiState, onHome: () -> Unit, onAlarms: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().background(DfColor.Lime).statusBarsPadding().navigationBarsPadding()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            Badge(state, Modifier.padding(top = 36.dp))
            Text(
                doneTitle(state),
                color = DfColor.Ink,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.8).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 30.dp).semantics { heading() },
            )
            state.routine?.let { routine ->
                Text(
                    routine.moves.joinToString(", ") { it.exercise.title } + " · ${routine.minutes}분",
                    color = DfColor.OnLime,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            state.saveError?.let { error ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 14.dp)) {
                    Text(
                        error,
                        color = Color(0xFF8A1C12),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onRetry) {
                        Text("다시 저장", color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Stats(state, Modifier.padding(top = 26.dp))
            state.summary?.let { WeekRow(it.week, Modifier.padding(top = 22.dp)) }
        }
        DoneButtons(state, onHome, onAlarms)
    }
}

private fun doneTitle(state: PlayerUiState): String {
    val first = state.slot?.let { "${it.label} 스낵 끝!" } ?: "${state.routine?.title ?: "운동"} 끝!"
    val summary = state.summary ?: return first
    val second = if (summary.streak >= 2) "${summary.streak}일 연속이에요" else "좋은 시작이에요"
    return first + "\n" + second
}

@Composable
private fun Badge(state: PlayerUiState, modifier: Modifier = Modifier) {
    val summary = state.summary
    val isSlot = state.slot != null && (summary?.plannedSlots ?: 0) > 0
    val big = if (isSlot) "${summary?.doneSlots ?: 0}/${summary?.plannedSlots ?: 0}" else "${summary?.todayCount ?: 1}"
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(236.dp)
            .clearAndSetSemantics { contentDescription = if (isSlot) "오늘 스낵 $big" else "오늘 한 운동 ${big}번" },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()), 0f)
            drawCircle(
                DfColor.Ink.copy(alpha = 0.35f),
                radius = (size.minDimension - 2.dp.toPx()) / 2,
                style = Stroke(2.dp.toPx(), pathEffect = dash),
            )
            drawCircle(DfColor.Ink, radius = 98.dp.toPx())
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(big, color = DfColor.Lime, fontSize = 64.sp, lineHeight = 66.sp, fontWeight = FontWeight.Black)
            Text(if (isSlot) "오늘 스낵" else "오늘 한 운동", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Stats(state: PlayerUiState, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(DfColor.Ink.copy(alpha = 0.06f), DfShape.Tile)
            .padding(vertical = 16.dp),
    ) {
        Stat(state.activeText, "운동 시간", Modifier.weight(1f))
        StatDivider()
        Stat(state.summary?.let { "${it.streak}" } ?: "-", "연속 일수", Modifier.weight(1f))
        StatDivider()
        Stat(state.summary?.let { "${it.weekCount}" } ?: "-", "이번 주", Modifier.weight(1f))
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.width(1.dp).height(44.dp).background(DfColor.Ink.copy(alpha = 0.1f)))
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Text(value, color = DfColor.Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text(label, color = DfColor.OnLimeMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun WeekRow(week: List<SnackStats.Day>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        week.forEach { day ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = "${day.label}요일 ${if (day.done) "했어요" else "안 했어요"}" },
            ) {
                WeekDot(day)
                Text(day.label, color = DfColor.Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WeekDot(day: SnackStats.Day) {
    Canvas(Modifier.size(36.dp)) {
        val dot = (if (day.isToday) 28.dp else 32.dp).toPx()
        if (day.isToday) {
            drawCircle(DfColor.Ink, radius = (size.minDimension - 2.dp.toPx()) / 2, style = Stroke(2.dp.toPx()))
        }
        if (day.done) {
            drawCircle(DfColor.Ink, radius = dot / 2)
        } else {
            val stroke = 1.5.dp.toPx()
            drawCircle(
                DfColor.Ink.copy(alpha = if (day.isToday) 1f else 0.25f),
                radius = (dot - stroke) / 2,
                style = Stroke(stroke),
            )
        }
    }
}

@Composable
private fun DoneButtons(state: PlayerUiState, onHome: () -> Unit, onAlarms: () -> Unit) {
    val summary = state.summary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp),
    ) {
        if (summary != null && !summary.alarmsOn) {
            InkButton(onClick = onAlarms) {
                LineIconView(LineIcon.BELL, 18.dp, Color.White, Modifier.align(Alignment.CenterVertically))
                Text("운동 알림 받기", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onHome, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("홈으로", color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            summary?.next?.let { next ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    LineIconView(LineIcon.BELL, 16.dp, DfColor.OnLime)
                    Text(
                        "${next.time.text} ${next.slot.label} 스낵 알림이 와요",
                        color = DfColor.OnLime,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            InkButton(onClick = onHome, modifier = Modifier.padding(bottom = 8.dp)) {
                Text("홈으로", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
