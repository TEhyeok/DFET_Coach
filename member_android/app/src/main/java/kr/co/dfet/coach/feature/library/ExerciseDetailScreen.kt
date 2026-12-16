package kr.co.dfet.coach.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.Difficulty
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.ExercisePack
import kr.co.dfet.coach.domain.ExerciseTag
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.domain.MoveDetail
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.feature.exercise.ExerciseInstructions
import kr.co.dfet.coach.feature.exercise.ExerciseVideo
import kr.co.dfet.coach.feature.exercise.rememberMoveVideo
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.InkButton

/**
 * 회원 #6 동작 상세: 회색 바탕 위 사진 카드(영상이 생기면 영상), 코드와 팩, 이름, 처방 한 줄, 하트,
 * 난이도 단계 탭(처음에는 이번 주 스낵의 단계 [plannedLevel]), 하는 방법과 주의사항, 내 기록판, 아래 '이 동작 하기'(고른 단계로).
 * 하트는 바로 바뀌고, 저장에 실패하면 되돌아가며 [favoriteSaveFailed] 안내를 보여 준다. iOS `ExerciseDetailView`와 같다.
 */
@Composable
fun ExerciseDetailScreen(
    exercise: Exercise,
    isFavorite: Boolean,
    plannedLevel: Int?,
    record: SnackInsights.MoveRecord?,
    recordFailed: Boolean,
    today: String,
    onFavoriteChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onStart: (level: Int?) -> Unit,
    modifier: Modifier = Modifier,
    favoriteSaveFailed: Boolean = false,
) {
    var level by rememberSaveable(exercise.id, plannedLevel) { mutableStateOf(MoveDetail.startLevel(exercise, plannedLevel)) }
    Column(modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Ink)
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Figure(exercise)
            TitleBlock(exercise, isFavorite, onFavoriteChange, Modifier.padding(top = 20.dp))
            if (favoriteSaveFailed) {
                Text(
                    "즐겨찾기를 저장하지 못했어요. 다시 눌러 주세요.",
                    color = Color(0xFFB42318),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            level?.takeIf { it in 1..exercise.levels.size }?.let { selected ->
                LevelSection(exercise.levels, selected, plannedLevel, onSelect = { level = it }, modifier = Modifier.padding(top = 24.dp))
            }
            ExerciseInstructions(exercise, Modifier.padding(top = 24.dp))
            RecordBoard(record, recordFailed, today, Modifier.padding(top = 24.dp))
        }
        InkButton(onClick = { onStart(level) }, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text("이 동작 하기", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 영상이 있으면 영상(16:9, 소리 없이 되풀이), 없으면 회색 바탕 위에 사진 카드(4:5 전체, 잘리지 않게). */
@Composable
private fun Figure(exercise: Exercise) {
    val video = rememberMoveVideo(exercise)
    if (video != null) {
        ExerciseVideo(video, Modifier.padding(top = 8.dp).fillMaxWidth().aspectRatio(16f / 9f).clip(DfShape.Hero))
        return
    }
    val photo = DfPhoto.move(exercise.id)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(300.dp).clip(DfShape.Hero).background(DfColor.Background),
    ) {
        PhotoFill(
            photo,
            Modifier
                .size(width = 208.dp, height = 260.dp)
                .shadow(14.dp, DfShape.Tile)
                .border(3.dp, Color.White, DfShape.Tile),
            alignment = Alignment.TopCenter,
        )
    }
}

/** 코드와 팩('M02 몸 깨우기'), 큰 이름, 굵은 처방 한 줄, 상황 표시, 오른쪽에 하트. */
@Composable
private fun TitleBlock(exercise: Exercise, isFavorite: Boolean, onFavoriteChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.Top, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MoveDetail.packLine(exercise)?.let { line ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clearAndSetSemantics { contentDescription = line },
                ) {
                    exercise.code?.let { code ->
                        Text(
                            code,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.background(DfColor.Navy, DfShape.Pill).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    ExercisePack.of(exercise)?.let { pack ->
                        Text(pack.title, color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Text(
                exercise.title,
                color = DfColor.Ink,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp,
                lineHeight = 32.sp,
                modifier = Modifier.semantics { heading() },
            )
            Text(MoveDetail.prescription(exercise), color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            MoveDetail.situation(exercise)?.let { Text(it, color = DfColor.Mute, fontSize = 13.sp) }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                // 하트 칸은 44dp로 그리고, 누르는 곳은 다른 단추처럼 48dp를 지킨다.
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(DfColor.Background)
                .clickable(role = Role.Button) {
                    haptic.performHapticFeedback(if (isFavorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                    onFavoriteChange(!isFavorite)
                }
                .semantics { contentDescription = if (isFavorite) "즐겨찾기에서 빼기" else "즐겨찾기에 넣기" },
        ) {
            Icon(
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = DfColor.Ink,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * 난이도 단계: 회색 바탕 위에서 고른 단계만 흰 칸인 1·2·3단계 탭, 그 아래 회색 상자에 그 단계에서 바꾸는 점.
 * 이번 주 스낵의 단계면 상자 안에 라임 점과 한 줄로 알려 주고, 다른 단계를 고르면 이번 주 단계를 회색 점과 알려 준다.
 * iOS `LevelSection`과 같다.
 */
@Composable
private fun LevelSection(levels: List<String>, selected: Int, planned: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "난이도 단계",
            color = DfColor.Ink,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(DfColor.Background, RoundedCornerShape(14.dp))
                .padding(3.dp)
                .selectableGroup(),
        ) {
            val segment = RoundedCornerShape(11.dp)
            levels.indices.forEach { index ->
                val number = index + 1
                val on = number == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .then(if (on) Modifier.shadow(2.dp, segment).background(Color.White, segment) else Modifier)
                        .clip(segment)
                        .selectable(selected = on, role = Role.Tab) {
                            if (!on) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(number)
                        },
                ) {
                    Text(
                        "${number}단계",
                        color = if (on) DfColor.Ink else DfColor.Mute,
                        fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(DfColor.Background, DfShape.Card)
                .padding(16.dp)
                .semantics(mergeDescendants = true) {},
        ) {
            Text(levels[selected - 1], color = DfColor.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            // 이번 주 스낵의 단계가 있으면 어느 단계를 골라도 한 줄을 두어 상자 높이가 바뀌지 않게 한다.
            planned?.let { plannedLevel ->
                val here = selected == plannedLevel
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(6.dp).background(if (here) DfColor.Lime else DfColor.Border, CircleShape))
                    Text(
                        if (here) "이번 주 스낵에서 하는 단계예요." else "이번 주 스낵은 ${plannedLevel}단계로 해요.",
                        color = DfColor.Mute,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

/**
 * 내 기록판: 제목 아래 회색 카드에 처음 한 날, 마지막으로 한 날, 한 횟수, 줄 아래 최근 느낌(새것부터, 말로).
 * 안 해 본 동작이면 한 줄. iOS `RecordBoard`와 같다.
 */
@Composable
private fun RecordBoard(record: SnackInsights.MoveRecord?, failed: Boolean, today: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("내 기록", color = DfColor.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, modifier = Modifier.semantics { heading() })
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().background(DfColor.Background, DfShape.Tile).padding(16.dp),
        ) {
            when {
                failed -> Text("기록을 불러오지 못했어요.", color = DfColor.Mute, fontSize = 14.sp)
                record == null -> Text("아직 안 해 본 동작이에요.", color = DfColor.Mute, fontSize = 14.sp)
                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Stat("처음 한 날", MoveDetail.dayText(record.firstDate, today), Modifier.weight(1f))
                        Stat("마지막으로 한 날", MoveDetail.agoText(record.lastDate, today), Modifier.weight(1f))
                        Stat("한 횟수", "${record.count}번", Modifier.weight(1f))
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(DfColor.Border))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
                        Text("최근 느낌 · 새것부터", color = DfColor.Mute, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        val feelings = record.recentFeelings
                        Text(
                            if (feelings.isEmpty()) "남긴 느낌이 없어요." else feelings.joinToString(" · ") { it.label },
                            color = if (feelings.isEmpty()) DfColor.Mute else DfColor.Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(label, color = DfColor.Mute, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(value, color = DfColor.Ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Preview(widthDp = 390, heightDp = 1400)
@Composable
private fun ExerciseDetailPreview() {
    val exercise = Exercise(
        "shoulder-roll", "어깨 으쓱·뒤로 돌리기", 60, BodyPart.NECK_SHOULDER, Difficulty.EASY,
        tags = listOf(ExerciseTag.AT_DESK, ExerciseTag.QUIET, ExerciseTag.NO_EQUIPMENT),
        steps = listOf("바르게 앉아요.", "어깨를 귀 쪽으로 올려요.", "뒤로 크게 돌려 내려요."),
        caution = "아프면 바로 멈춰요.",
        code = "M02",
        levels = listOf("작게 돌리기", "크게 돌리기", "크게 돌리며 날개뼈 모으기"),
    )
    DfetTheme {
        ExerciseDetailScreen(
            exercise = exercise,
            isFavorite = true,
            plannedLevel = 2,
            record = SnackInsights.MoveRecord("2027-03-15", "2027-03-16", 2, listOf(Feeling.HARD, Feeling.EASY)),
            recordFailed = false,
            today = "2027-03-18",
            onFavoriteChange = {},
            onBack = {},
            onStart = {},
        )
    }
}
