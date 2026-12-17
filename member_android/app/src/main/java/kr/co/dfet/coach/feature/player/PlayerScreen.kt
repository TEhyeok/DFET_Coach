package kr.co.dfet.coach.feature.player

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kr.co.dfet.coach.domain.CardUnlock
import kr.co.dfet.coach.domain.PlayerCues
import kr.co.dfet.coach.domain.Routine
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.feature.exercise.ExerciseVideo
import kr.co.dfet.coach.feature.exercise.rememberMoveVideo
import kr.co.dfet.coach.ui.components.DfIcons
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.components.PhotoFit
import kr.co.dfet.coach.ui.components.keepWords
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.InkButton
import kr.co.dfet.coach.ui.theme.LimeButton

/**
 * 회원 #4 스낵 플레이어. GetSet 시안: 전체 화면 카운트다운 → 동작 진행(동작마다 타이머, 끝나면 저절로 다음) → 라임 완료 화면.
 * iOS `PlayerView`와 같다. [onHome]은 완료 화면의 '홈으로'(홈 탭 첫 화면으로 간다),
 * [onAlarmSettings]는 완료 화면의 '운동 알림 받기'(플레이어를 닫고 알림 설정을 연다).
 */
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onClose: () -> Unit, onHome: () -> Unit, onAlarmSettings: () -> Unit) {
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
    // 신호음·음성 안내(이슈 #236). 내 정보의 '소리와 진동'에서 따로 끈다.
    val context = LocalContext.current
    val cueSettings = remember { CuePrefs.load(context) }
    val sounds = remember { CueSounds(context) }
    DisposableEffect(sounds) { onDispose { sounds.release() } }
    // 햅틱: 카운트다운 숫자마다 톡, 멈춤·계속은 딸깍, 저장 실패는 거절. 시작·마지막 3초·반대쪽·쉬기·끝은 신호와 함께
    // 신호마다 다른 진동을 낸다([PlayerCues.Haptic], 이슈 #238). iOS PlayerView와 같은 자리. 진동을 끄면 모두 내지 않는다.
    val hapticFeedback = LocalHapticFeedback.current
    val vibrate: (HapticFeedbackType) -> Unit = { if (cueSettings.vibration) hapticFeedback.performHapticFeedback(it) }
    val hapticScope = rememberCoroutineScope()
    val vibrateCue: (PlayerCues.Haptic) -> Unit = { haptic ->
        when (haptic) {
            PlayerCues.Haptic.FIRM -> vibrate(HapticFeedbackType.LongPress)
            PlayerCues.Haptic.LIGHT -> vibrate(HapticFeedbackType.SegmentTick)
            PlayerCues.Haptic.SOFT -> vibrate(HapticFeedbackType.SegmentFrequentTick)
            PlayerCues.Haptic.SUCCESS -> vibrate(HapticFeedbackType.Confirm)
            PlayerCues.Haptic.DOUBLE -> hapticScope.launch {
                vibrate(HapticFeedbackType.VirtualKey)
                delay(120)
                vibrate(HapticFeedbackType.VirtualKey)
            }
        }
    }
    val lastCue = remember { arrayOf(PlayerCues.Snapshot(PlayerCues.Stage.IDLE)) }
    SideEffect {
        val now = state.cueSnapshot
        if (now != lastCue[0]) {
            state.routine?.let { routine ->
                PlayerCues.cue(lastCue[0], now, routine, state.slot)?.let { cue ->
                    sounds.play(cue, cueSettings.sound, cueSettings.voice)
                    cue.beep?.let { vibrateCue(it.haptic) }
                }
            }
            lastCue[0] = now
        }
    }
    LaunchedEffect(state.isPaused) { if (state.isPaused) sounds.stop() }
    LaunchedEffect(state.countdownNumber) {
        if (state.phase == PlayerPhase.COUNTDOWN) vibrate(HapticFeedbackType.SegmentTick)
    }
    var wasPaused by remember { mutableStateOf(state.isPaused) }
    LaunchedEffect(state.isPaused) {
        if (state.isPaused != wasPaused && state.phase == PlayerPhase.RUNNING) {
            vibrate(if (state.isPaused) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        }
        wasPaused = state.isPaused
    }
    LaunchedEffect(state.saveError != null) {
        if (state.saveError != null) vibrate(HapticFeedbackType.Reject)
    }

    when (state.phase) {
        PlayerPhase.LOADING -> {
            Box(Modifier.fillMaxSize().background(DfColor.Black), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        }
        PlayerPhase.NOT_FOUND -> NotFound(onClose)
        PlayerPhase.COUNTDOWN -> CountdownScreen(state, onClose, viewModel::startNow)
        PlayerPhase.RUNNING -> RunScreen(state, onQuit = askQuit, onTogglePause = viewModel::togglePause, onSkip = viewModel::skip)
        PlayerPhase.DONE -> DoneScreen(state, onHome = onHome, onAlarms = onAlarmSettings, onRetry = viewModel::retrySave)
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
            Icon(DfIcons.Close, contentDescription = closeLabel, tint = Color.White)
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
                first.exercise.title.keepWords(),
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
        PhotoFill(DfPhoto.move(move.exercise.id), Modifier.size(44.dp, 55.dp).clip(RoundedCornerShape(10.dp)), maxSidePx = 240)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "${move.prescription} · ${move.levelLabel}",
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
    Column(Modifier.fillMaxSize().background(DfColor.Black).statusBarsPadding()) {
        ProgressBars(state, Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
        PlayerHeader(
            "${state.name} · 남은 시간 ${state.remainingText}",
            onQuit,
            Modifier.padding(horizontal = 12.dp),
            closeLabel = "그만하기",
        )
        Stage(state, Modifier.weight(1f))
        Info(state, Modifier.padding(top = 18.dp))
        NextRow(state, Modifier.padding(top = 20.dp))
        Controls(state, onQuit, onTogglePause, onSkip, Modifier.padding(top = 12.dp))
    }
}

/** 동작 사진(영상이 생기면 영상). 남는 높이를 모두 쓴다. 쉬는 동안은 다음 동작을 보여 준다. */
@Composable
private fun Stage(state: PlayerUiState, modifier: Modifier = Modifier) {
    // 밝은 스튜디오 사진이 검은 화면에 띠처럼 걸리지 않게 둥근 카드로 넣는다.
    Box(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 6.dp).clip(DfShape.Hero)) {
        val dim = when {
            state.isPaused -> 0.45f
            state.isResting -> 0.6f
            else -> 1f
        }
        Box(Modifier.matchParentSize().alpha(dim), contentAlignment = Alignment.Center) {
            Figure(state.focusMove, playing = !state.isPaused)
        }
        if (state.isPaused || state.isResting) {
            Text(
                if (state.isPaused) "일시정지" else "휴식",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.4f), DfShape.Pill)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** 동작 영상(앱에 넣은 영상이 있는 동작) 또는 사진. 일시정지하면 영상도 멈춘다(이슈 #218). */
@Composable
private fun Figure(move: Routine.Move?, playing: Boolean) {
    move ?: return
    val video = rememberMoveVideo(move.exercise, move.level)
    if (video != null) {
        ExerciseVideo(video, Modifier.fillMaxSize(), playing)
        return
    }
    Crossfade(targetState = move.exercise.id, animationSpec = tween(300), label = "photo", modifier = Modifier.fillMaxSize()) { id ->
        PhotoFit(DfPhoto.move(id), Modifier.fillMaxSize())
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
            Text(caption(state), color = DfColor.Lime, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            state.focusMove?.let { move ->
                Text(
                    move.exercise.title.keepWords(),
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(prescription(state, move), color = DfColor.Lime, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                move.levelText?.let { level ->
                    Text(level, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            state.tip?.let { Text(it, color = DfColor.OnNavyMuted, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        }
        state.run.position?.let { position ->
            TimerRing(
                remaining = if (position.length > 0) (position.remaining / position.length).toFloat() else 0f,
                seconds = position.secondsLeft,
                resting = state.isResting,
            )
        }
    }
}

/** "동작 1/3 · 세트 1/2 · 1단계". 쉬는 중이면 "휴식 · 다음 세트 2/2" 또는 "휴식 · 다음 동작 2/3". iOS와 같다. */
private fun caption(state: PlayerUiState): String {
    val number = "${state.focusIndex + 1}/${state.moveCount}"
    val move = state.focusMove ?: return "동작 $number"
    val set = "${state.focusSet}/${move.sets}"
    if (state.isResting) return if (state.focusSet > 1) "휴식 · 다음 세트 $set" else "휴식 · 다음 동작 $number"
    return if (move.sets > 1) "동작 $number · 세트 $set · ${move.levelLabel}" else "동작 $number · ${move.levelLabel}"
}

/** "25초 × 2세트 · 휴식 15초". 뒤에 쉬는 시간이 없으면 쉬는 시간은 뺀다. */
private fun prescription(state: PlayerUiState, move: Routine.Move): String {
    val rest = state.run.restSeconds
    return if (rest > 0 && state.upNext != UpNext.Finish) "${move.prescription} · 휴식 ${rest}초" else move.prescription
}

/** 동작 타이머: 남은 비율만큼 라임 호, 가운데 남은 초. 쉬는 중이면 흰 호에 '휴식'. */
@Composable
private fun TimerRing(remaining: Float, seconds: Int, resting: Boolean = false) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(118.dp)
            .clearAndSetSemantics { contentDescription = if (resting) "휴식 ${seconds}초 남음" else "${seconds}초 남음" },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            ring(
                fraction = remaining,
                width = 7.dp.toPx(),
                track = Color.White.copy(alpha = 0.1f),
                color = if (resting) Color.White.copy(alpha = 0.85f) else DfColor.Lime,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$seconds", color = Color.White, fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black)
            Text(if (resting) "휴식" else "초", color = DfColor.OnNavyMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** 원 둘레 바탕 + 12시부터 시계 방향으로 [fraction]만큼 호(기본 라임). */
private fun DrawScope.ring(fraction: Float, width: Float, track: Color = Color.White.copy(alpha = 0.08f), color: Color = DfColor.Lime) {
    val inset = width / 2
    val arcSize = Size(size.width - width, size.height - width)
    drawCircle(track, radius = (size.minDimension - width) / 2, style = Stroke(width))
    drawArc(
        color,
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
            when (val next = state.upNext) {
                is UpNext.NextSet -> UpNextRow(state, next.move, "${next.move.exercise.title} · ${next.number}세트", "${next.move.seconds}초")
                is UpNext.NextMove -> UpNextRow(state, next.move, next.move.exercise.title, next.move.prescription)
                UpNext.Finish -> FinishRow()
            }
        }
    }
}

/** 다음 세트나 다음 동작 한 줄: 사진, "다음 · 휴식 15초 뒤", 이름, 시간. */
@Composable
private fun RowScope.UpNextRow(state: PlayerUiState, move: Routine.Move, title: String, amount: String) {
    PhotoFill(DfPhoto.move(move.exercise.id), Modifier.size(40.dp, 50.dp).clip(RoundedCornerShape(10.dp)), maxSidePx = 240)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val rest = state.run.restSeconds
        Text(
            if (rest > 0) "다음 · 휴식 ${rest}초 뒤" else "다음",
            color = DfColor.OnDarkFaint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text(amount, color = DfColor.OnDarkFaint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun RowScope.FinishRow() {
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        LineIconView(LineIcon.FLAG, 20.dp, DfColor.OnDarkFaint)
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("마지막 동작", color = DfColor.OnDarkFaint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text("이 동작을 마치면 끝이에요", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
        SquareButton(onQuit, "그만하기") { Icon(DfIcons.Close, contentDescription = null, tint = Color.White) }
        LimeButton(onClick = onTogglePause, modifier = Modifier.weight(1f), height = 62.dp, shape = DfShape.Tile) {
            if (state.isPaused) {
                Icon(DfIcons.Play, contentDescription = null)
                Text("계속하기", fontSize = 18.sp, fontWeight = FontWeight.Black)
            } else {
                LineIconView(LineIcon.PAUSE, 24.dp, DfColor.Ink, Modifier.align(Alignment.CenterVertically))
                Text("일시정지", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }
        val skipLabel = when {
            state.isResting -> "쉬는 시간 넘기기"
            state.upNext is UpNext.NextSet -> "다음 세트로 넘기기"
            else -> "다음 동작으로 넘기기"
        }
        SquareButton(onSkip, skipLabel) {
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
    Box(Modifier.fillMaxSize().background(DfColor.Lime)) {
        // 배지 가운데(위 여백 36 + 반지름 118)에서 한 번 터지는 옅은 색종이. 기기에서 애니메이션을 끄면 없다.
        ConfettiBurst(originY = 36.dp + 118.dp, modifier = Modifier.fillMaxSize().statusBarsPadding())
        DoneContent(state, onHome, onAlarms, onRetry)
    }
}

@Composable
private fun DoneContent(state: PlayerUiState, onHome: () -> Unit, onAlarms: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            Badge(state, Modifier.padding(top = 36.dp))
            Text(
                doneTitle(state).keepWords(),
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
                    (routine.moves.joinToString(", ") { it.exercise.title } + " · ${routine.minutes}분").keepWords(),
                    color = DfColor.OnLime,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            // 늦게 시작한 시간대 스낵은 기록만 남고 동작 카드는 열리지 않는다(이슈 #216).
            if (state.opensCards == false) {
                Text(
                    CardUnlock.LATE_TEXT,
                    color = DfColor.Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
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
            // 이번 스낵으로 처음 연 동작 카드가 한 장씩 뒤집힌다(이슈 #207). 없으면 이 자리가 없다.
            if (state.newCards.isNotEmpty()) NewCards(state.newCards, Modifier.padding(top = 24.dp))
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

/**
 * 완료 화면 뒤에서 배지 가운데부터 한 번 터지는 옅은 색종이(잉크·흰색, 2.6초). 기기 설정에서 애니메이션을 끄면(배율 0)
 * 그리지 않는다. 읽어 주기에서 빠진다. 조각은 고정한 씨앗으로 만들어 iOS `ConfettiBurst`와 같은 모양으로 터진다.
 */
@Composable
private fun ConfettiBurst(originY: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animationsOn = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val time = remember { Animatable(0f) }
    var finished by remember { mutableStateOf(!animationsOn) }
    LaunchedEffect(Unit) {
        if (finished) return@LaunchedEffect
        time.animateTo(ConfettiPiece.DURATION.toFloat(), tween((ConfettiPiece.DURATION * 1000).toInt(), easing = LinearEasing))
        finished = true
    }
    if (finished) return
    Canvas(modifier.clearAndSetSemantics {}) {
        val origin = Offset(size.width / 2, originY.toPx())
        val t = time.value.toDouble()
        ConfettiPiece.all.forEach { it.draw(this, t, origin) }
    }
}

/** 색종이 한 조각. 위쪽 부채꼴로 튀어 올랐다가 공기 저항을 받으며 떨어지고, 흔들리고 돌며 뒤집힌다. 단위는 dp·초. */
private class ConfettiPiece(random: SplitMix64) {
    // 뽑는 순서는 iOS `ConfettiPiece`와 같아야 같은 모양이 나온다.
    private val angle = random.range(-165.0, -15.0) * PI / 180
    private val speed = random.range(260.0, 560.0)
    private val vx = cos(angle) * speed
    private val vy = sin(angle) * speed
    private val wobble = random.range(4.0, 10.0)
    private val wobbleRate = random.range(5.0, 9.0)
    private val spin = random.range(-6.0, 6.0)
    private val flipRate = random.range(4.0, 10.0)
    private val phase = random.range(0.0, 2 * PI)
    private val width = random.range(5.0, 9.0)
    private val height = random.range(8.0, 13.0)
    private val round = random.unit() < 0.3
    private val white = random.unit() < 0.4

    fun draw(scope: DrawScope, t: Double, origin: Offset) {
        if (t <= 0.0 || t >= DURATION) return
        val decay = (1 - exp(-DRAG * t)) / DRAG
        val fall = GRAVITY / DRAG
        with(scope) {
            val x = origin.x + ((vx * decay + sin(t * wobbleRate + phase) * wobble) * density).toFloat()
            val y = origin.y + ((fall * t + (vy - fall) * decay) * density).toFloat()
            val w = (width * density).toFloat()
            val h = ((if (round) width else height) * density).toFloat()
            val color = if (white) Color.White.copy(alpha = 0.75f) else DfColor.Ink.copy(alpha = 0.28f)
            val alpha = opacity(t).toFloat()
            withTransform({
                translate(x, y)
                rotate(((spin * t + phase) * 180 / PI).toFloat(), pivot = Offset.Zero)
                scale(1f, max(0.2, abs(cos(t * flipRate + phase))).toFloat(), pivot = Offset.Zero)
            }) {
                if (round) {
                    drawOval(color, Offset(-w / 2, -h / 2), Size(w, h), alpha = alpha)
                } else {
                    drawRect(color, Offset(-w / 2, -h / 2), Size(w, h), alpha = alpha)
                }
            }
        }
    }

    companion object {
        const val DURATION = 2.6
        private const val COUNT = 40

        /** 끝 속도(GRAVITY / DRAG)가 느려야 종이처럼 내려온다. */
        private const val GRAVITY = 520.0
        private const val DRAG = 2.4

        val all: List<ConfettiPiece> by lazy {
            val random = SplitMix64(20_261_216uL)
            List(COUNT) { ConfettiPiece(random) }
        }

        /** 처음 0.08초에 나타나고, 뒤쪽 45% 동안 사라진다. */
        fun opacity(t: Double): Double = min(1.0, t / 0.08) * min(1.0, max(0.0, (DURATION - t) / (DURATION * 0.45)))
    }
}

/** 씨앗이 같으면 늘 같은 수를 내는 난수(SplitMix64). iOS와 같은 계산이다. */
private class SplitMix64(private var state: ULong) {
    fun next(): ULong {
        state += 0x9E3779B97F4A7C15uL
        var z = state
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
        return z xor (z shr 31)
    }

    /** 0 이상 1 미만. */
    fun unit(): Double = (next() shr 11).toDouble() / 9_007_199_254_740_992.0

    fun range(from: Double, to: Double): Double = from + (to - from) * unit()
}

