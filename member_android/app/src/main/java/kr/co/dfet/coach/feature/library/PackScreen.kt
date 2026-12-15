package kr.co.dfet.coach.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.Difficulty
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.ExercisePack
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme

/**
 * 라이브러리 운동팩 카드: 이름과 동작 수, 한 줄 설명, 모은 비율 막대, 오른쪽에 모은 동작 사진 카드 부채꼴.
 * 하나도 모으지 않은 팩은 사진 대신 뒷면 카드. iOS `PackCard`와 같다. [collected]는 이 팩에서 모은 동작(동작 목록 순서).
 */
@Composable
fun PackCard(pack: ExercisePack, total: Int, collected: List<String>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(DfShape.Tile)
            .background(DfColor.Background)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "${pack.title}, ${total}개 중 ${collected.size}개 모음" }
            .padding(18.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pack.title, color = DfColor.Ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "${total}개",
                    color = DfColor.Mute,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.border(1.dp, DfColor.Border, DfShape.Pill).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Text(pack.summary, color = DfColor.Mute, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
            DfProgressBar(collected.size, total, track = DfColor.Border, modifier = Modifier.padding(top = 16.dp))
            Text(
                "모은 카드 ${collected.size}/$total",
                color = DfColor.Mute,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        FannedCards(if (collected.isEmpty()) List(3) { FanFace.Back(null) } else collected.take(3).map { FanFace.Photo(it) })
    }
}

/** 부채꼴 카드 한 장: 동작 사진, 또는 뒷면(코드를 적으면 맨 위 카드에 물음표). iOS `FannedCards.Face`와 같다. */
sealed interface FanFace {
    data class Photo(val exerciseId: String) : FanFace

    data class Back(val code: String?) : FanFace
}

/**
 * 팩 카드와 보관함 카드 오른쪽: 카드를 부채꼴로 겹친다(최대 3장, 마지막이 맨 위).
 * 뒷면에 코드를 적으면 맨 위 카드에 물음표를 둔다(보관함 '아직 안 해 본 동작'). iOS `FannedCards`와 같다.
 */
@Composable
fun FannedCards(faces: List<FanFace>) {
    val count = faces.size
    Box(Modifier.size(width = 104.dp, height = 100.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        faces.forEachIndexed { index, face ->
            // 한 장이면 살짝 기울이고, 여러 장이면 -10도에서 8도까지 고르게 편다.
            val angle = if (count == 1) 4f else -10f + 18f * index / (count - 1)
            val shift = if (count == 1) 0f else -20f + 40f * index / (count - 1)
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier
                    .offset(x = shift.dp)
                    .graphicsLayer { rotationZ = angle }
                    .size(width = 60.dp, height = 75.dp)
                    .shadow(5.dp, shape)
                    .border(2.dp, Color.White, shape),
            ) {
                when (face) {
                    is FanFace.Photo ->
                        PhotoFill(DfPhoto.move(face.exerciseId), Modifier.matchParentSize(), alignment = Alignment.TopCenter, maxSidePx = 240)
                    is FanFace.Back -> {
                        CardBack(Modifier.matchParentSize())
                        if (face.code != null) {
                            // 팩 상세의 뒷면 카드와 같은 모양을 작게: 왼쪽 위 코드, 맨 위 카드만 가운데 물음표.
                            if (index == count - 1) {
                                Text(
                                    "?",
                                    color = Color.White.copy(alpha = 0.3f),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                            Text(
                                face.code,
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 아직 모으지 않은 카드의 뒷면: 남색 바탕에 흐린 D-FET 무늬. 넓은 카드(내 정보)는 [sparse]로 글자 사이를 넓혀
 * 가로를 채우고, 위에 올린 이름이 묻히지 않게 한다. iOS `CardBack`과 같다.
 */
@Composable
fun CardBack(modifier: Modifier = Modifier, sparse: Boolean = false) {
    Box(modifier.background(DfColor.Navy).clipToBounds().clearAndSetSemantics {}) {
        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).padding(top = 4.dp),
        ) {
            repeat(18) { row ->
                Text(
                    if (sparse) "D-FET ·           ".repeat(8) else "D-FET   ".repeat(6),
                    color = Color.White.copy(alpha = 0.07f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset(x = if (row % 2 == 0) (-6).dp else if (sparse) (-40).dp else (-26).dp),
                )
            }
        }
    }
}

/**
 * 가는 진행 막대(기본은 밝은 화면의 남색 5dp, 분석은 어두운 화면 색과 8dp). 하나라도 모았으면 10dp는 채운다.
 * [tip]이면 채운 끝을 라임으로 찍는다(화면의 강조 하나). iOS `DFProgressBar`와 같다.
 */
@Composable
fun DfProgressBar(
    value: Int,
    total: Int,
    track: Color,
    modifier: Modifier = Modifier,
    fill: Color = DfColor.Navy,
    height: Dp = 5.dp,
    tip: Boolean = false,
) {
    val ratio = if (total > 0) (value.toFloat() / total).coerceIn(0f, 1f) else 0f
    Box(modifier.fillMaxWidth().height(height).clip(DfShape.Pill).background(track).clearAndSetSemantics {}) {
        if (value > 0) {
            Box(Modifier.widthIn(min = 10.dp).fillMaxWidth(ratio).fillMaxHeight().clip(DfShape.Pill).background(fill)) {
                if (tip) Box(Modifier.align(Alignment.CenterEnd).width(10.dp).fillMaxHeight().clip(DfShape.Pill).background(DfColor.Lime))
            }
        }
    }
}

/** 팩 상세: 팩 이름과 모은 비율, '모은 카드만' 스위치, 3열 수집 카드. 카드를 누르면 동작 상세. iOS `PackView`와 같다. */
@Composable
fun PackScreen(
    pack: ExercisePack,
    exercises: List<Exercise>,
    collected: Set<String>,
    onBack: () -> Unit,
    onOpen: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
) {
    var collectedOnly by rememberSaveable(pack) { mutableStateOf(false) }
    val collectedCount = exercises.count { it.id in collected }
    val shown = if (collectedOnly) exercises.filter { it.id in collected } else exercises
    Column(modifier.fillMaxSize().background(DfColor.Background).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Ink)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 4.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pack.title,
                            color = DfColor.Ink,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.8).sp,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(DfShape.Pill)
                                .toggleable(value = collectedOnly, role = Role.Switch) { collectedOnly = it }
                                .padding(start = 8.dp),
                        ) {
                            Text("모은 카드만", color = DfColor.Mute, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Switch(
                                checked = collectedOnly,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(checkedTrackColor = DfColor.Ink, checkedBorderColor = DfColor.Ink),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                    Text(
                        "${exercises.size}개 중 ${collectedCount}개 모음",
                        color = DfColor.Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    DfProgressBar(collectedCount, exercises.size, track = DfColor.Border, tip = true, modifier = Modifier.padding(top = 10.dp))
                }
            }
            if (shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "아직 모은 카드가 없어요. 동작을 한 번 하면 사진 카드로 바뀌어요.",
                        color = DfColor.Mute,
                        fontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth().background(Color.White, DfShape.Card).padding(16.dp),
                    )
                }
            }
            items(shown, key = { it.id }) { exercise ->
                CollectionCard(exercise, exercise.id in collected, onClick = { onOpen(exercise) })
            }
        }
    }
}

/**
 * 팩 상세의 수집 카드(3열): 모은 동작은 코드·사진·이름·부위, 아직인 동작은 남색 뒷면에 코드와 물음표만.
 * 뒷면만 보고는 무슨 동작인지 모르게 하고(CHJ 의견), 눌러서 상세를 여는 건 모은 카드와 같다. iOS `CollectionCard`와 같다.
 */
@Composable
private fun CollectionCard(exercise: Exercise, collected: Boolean, onClick: () -> Unit) {
    // 뒷면은 읽어 줄 때도 이름을 빼고 코드만.
    val description = if (collected) {
        "${listOfNotNull(exercise.code, exercise.title).joinToString(" ")}, ${exercise.bodyPart.label}, 모은 카드"
    } else {
        listOfNotNull(exercise.code, "아직 안 모은 카드").joinToString(", ")
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        if (!collected) CardBack(Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().then(if (collected) Modifier.background(Color.White) else Modifier)) {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f)) {
                if (collected) {
                    PhotoFill(DfPhoto.move(exercise.id), Modifier.matchParentSize(), alignment = Alignment.TopCenter, maxSidePx = 360)
                } else {
                    Text(
                        "?",
                        color = Color.White.copy(alpha = 0.3f),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                exercise.code?.let { code ->
                    Text(
                        code,
                        color = if (collected) DfColor.Ink else Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .padding(8.dp)
                            .then(if (collected) Modifier.background(Color.White, DfShape.Pill) else Modifier)
                            .padding(horizontal = if (collected) 7.dp else 0.dp, vertical = 3.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().height(62.dp).padding(start = 9.dp, end = 9.dp, top = 8.dp)) {
                if (collected) {
                    Text(
                        exercise.title,
                        color = DfColor.Ink,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        exercise.bodyPart.label,
                        color = DfColor.Mute,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun PackPreview() {
    val ex = { id: String, title: String, code: String -> Exercise(id, title, 60, BodyPart.NECK_SHOULDER, Difficulty.EASY, code = code) }
    val moves = listOf(
        ex("neck-shoulder-stretch", "목 옆 늘리기", "M01"),
        ex("shoulder-roll", "어깨 으쓱·뒤로 돌리기", "M02"),
        ex("arm-circle", "팔 크게 돌리기", "M03"),
        ex("wall-angel", "벽 천사", "M08"),
    )
    DfetTheme {
        PackScreen(ExercisePack.WAKE_UP, moves, setOf("shoulder-roll", "arm-circle"), onBack = {}, onOpen = {})
    }
}
