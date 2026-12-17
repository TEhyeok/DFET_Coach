package kr.co.dfet.coach.feature.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.TutorialCollection
import kr.co.dfet.coach.domain.TutorialStep
import kr.co.dfet.coach.feature.library.CardBack
import kr.co.dfet.coach.feature.library.DfProgressBar
import kr.co.dfet.coach.ui.components.DfIcons
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.keepWords
import kr.co.dfet.coach.ui.components.rememberPhoto
import kr.co.dfet.coach.ui.theme.DfColor

/** 안내에서 비출 곳의 화면(루트 좌표) 위치. 각 화면이 [tutorialTarget]으로 적는다. */
class TutorialTargets {
    val frames = mutableStateMapOf<TutorialStep.Target, Rect>()
}

val LocalTutorialTargets = staticCompositionLocalOf<TutorialTargets?> { null }

/** 안내에서 비출 곳으로 적는다. [active]가 false면 적지 않는다(넘기는 카드 중 보고 있는 한 장만 적을 때). */
@Composable
fun Modifier.tutorialTarget(target: TutorialStep.Target, active: Boolean = true): Modifier {
    val targets = LocalTutorialTargets.current ?: return this
    return onGloballyPositioned { if (active) targets.frames[target] = it.boundsInRoot() }
}

/** 탭 화면들을 감싸 비출 곳을 모은다. */
@Composable
fun ProvideTutorialTargets(targets: TutorialTargets, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTutorialTargets provides targets, content = content)
}

/**
 * 처음 들어온 회원 기능 안내(이슈 #248). 화면을 어둡게 하고 지금 단계가 짚는 곳만 밝게 비춘다.
 * 비춘 곳을 눌러야 다음으로 가고(누른 곳의 원래 동작은 하지 않는다), 말풍선이나 뒤로 키로 언제든 건너뛴다.
 * 컬렉션 단계는 가운데 카드에서 뒷면 카드를 눌러 뒤집어 본다. iOS `TutorialOverlay`와 같다.
 */
@Composable
fun TutorialOverlay(
    step: TutorialStep,
    targets: TutorialTargets,
    catalog: List<Exercise>,
    onTap: () -> Unit,
    onSkip: () -> Unit,
) {
    BackHandler(onBack = onSkip)
    val density = LocalDensity.current
    val (packs, cards) = remember(catalog) { TutorialCollection.size(catalog) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val pad = with(density) { 6.dp.toPx() }
    val hole = step.target?.let { targets.frames[it] }?.translate(-origin)?.inflate(pad)
    val corner = with(density) { 22.dp.toPx() }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() },
    ) {
        // 어두운 막과 비춘 구멍. 구멍을 누르면 다음 단계, 나머지는 눌러도 아무 일이 없다(아래 화면으로 넘기지 않는다).
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .pointerInput(hole) { detectTapGestures { if (hole?.contains(it) == true) onTap() } }
                .clearAndSetSemantics {},
        ) {
            drawRect(Color.Black.copy(alpha = 0.72f))
            hole?.let { drawRoundRect(Color.Transparent, it.topLeft, it.size, CornerRadius(corner), blendMode = BlendMode.Clear) }
        }
        if (step == TutorialStep.COLLECTION) {
            CollectionTeaser(
                step, packs, cards, catalog, onNext = onTap, onSkip = onSkip,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 20.dp),
            )
            return@BoxWithConstraints
        }
        hole?.let { Ring(it, corner) }
        // 말풍선: 구멍 위나 아래 넓은 쪽에 둔다. 둘 다 좁으면 화면 위쪽.
        val height = with(density) { 196.dp.toPx() }
        val gap = with(density) { 16.dp.toPx() }
        val top = WindowInsets.statusBars.getTop(density) + with(density) { 12.dp.toPx() }
        val screen = with(density) { maxHeight.toPx() }
        val bottom = WindowInsets.navigationBars.getBottom(density)
        val y = if (hole != null) {
            val above = hole.top - gap - top
            val below = screen - bottom - hole.bottom - gap
            when {
                below >= height && below >= above -> hole.bottom + gap
                above >= height -> hole.top - gap - height
                else -> top
            }
        } else {
            (screen - height) / 2
        }
        TutorialBubble(
            step, packs, cards, onSkip = onSkip,
            onNext = if (hole == null) onTap else null,
            modifier = Modifier
                .offset { IntOffset(0, y.toInt()) }
                .padding(horizontal = 20.dp)
                .semantics { if (hole != null) onClick(label = step.hint) { onTap(); true } },
        )
    }
}

/** 구멍 둘레의 라임 테두리. 숨 쉬듯 커졌다 작아진다. */
@Composable
private fun Ring(hole: Rect, corner: Float) {
    val pulse by rememberInfiniteTransition(label = "tutorial-ring").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tutorial-ring-pulse",
    )
    val density = LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset(hole.left.toInt(), hole.top.toInt()) }
            .size(with(density) { hole.width.toDp() }, with(density) { hole.height.toDp() })
            .graphicsLayer {
                val scale = 1f + 0.03f * pulse
                scaleX = scale
                scaleY = scale
                alpha = 1f - 0.45f * pulse
            }
            .border(3.dp, DfColor.Lime, RoundedCornerShape(with(density) { corner.toDp() }))
            .clearAndSetSemantics {},
    )
}

/** 단계 번호, 제목, 글, 누를 곳 안내, 건너뛰기. 비출 곳을 못 찾으면 '다음' 버튼을 단다. */
@Composable
private fun TutorialBubble(
    step: TutorialStep,
    packs: Int,
    cards: Int,
    onSkip: () -> Unit,
    onNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(20.dp))
            .background(Color.White, RoundedCornerShape(20.dp))
            .padding(18.dp),
    ) {
        TutorialHeader(step, onSkip)
        Text(step.title.keepWords(), color = DfColor.Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 8.dp))
        Text(
            step.body(packs, cards).keepWords(),
            color = DfColor.Mute,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 21.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (onNext != null) NextButton(onNext, Modifier.padding(top = 14.dp)) else HintChip(step.hint, Modifier.padding(top = 14.dp))
    }
}

/** 맨 위 줄: '1/5'와 건너뛰기. */
@Composable
private fun TutorialHeader(step: TutorialStep, onSkip: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("${step.ordinal + 1}/${TutorialStep.entries.size}", color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(
            "건너뛰기",
            color = DfColor.Mute,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onSkip)
                .heightIn(min = 32.dp)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        )
    }
}

/** 누를 곳 안내(라임 알약). */
@Composable
private fun HintChip(text: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.background(DfColor.Lime, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(text, color = DfColor.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** 잉크색 큰 버튼(밝은 화면의 강조 하나). */
@Composable
private fun NextButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(DfColor.Ink)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text("다음", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * 컬렉션 맛보기: 뒷면 카드 6장을 누르면 차례로 뒤집혀 흐린 사진과 이름 자리로 채워지고, 막대가 끝까지 찬다.
 * 사진은 아주 작게 읽어 늘린 흐린 사진이고 이름은 빈 막대라 어떤 동작인지는 보이지 않는다.
 */
@Composable
private fun CollectionTeaser(
    step: TutorialStep,
    packs: Int,
    cards: Int,
    catalog: List<Exercise>,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ids = remember(catalog) { TutorialCollection.teaserIds(catalog) }
    var started by remember { mutableStateOf(false) }
    var turned by remember { mutableIntStateOf(0) }
    val full = ids.isNotEmpty() && turned >= ids.size
    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        for (index in ids.indices) {
            turned = index + 1
            delay(110)
        }
    }
    Column(
        modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(24.dp))
            .background(Color.White, RoundedCornerShape(24.dp))
            .padding(18.dp),
    ) {
        TutorialHeader(step, onSkip)
        Text(step.title.keepWords(), color = DfColor.Ink, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 8.dp))
        Text(
            step.body(packs, cards).keepWords(),
            color = DfColor.Mute,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 21.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .padding(top = 16.dp)
                .clickable(enabled = !started, role = Role.Button) { started = true }
                .clearAndSetSemantics {
                    contentDescription = if (full) "다 모은 카드 ${ids.size}장, 동작은 가려져 있어요" else "뒷면 카드 ${ids.size}장"
                    if (!started) onClick(label = step.hint) { started = true; true }
                },
        ) {
            ids.chunked(3).forEachIndexed { row, chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    chunk.forEachIndexed { column, id ->
                        TeaserCard(id, face = row * 3 + column < turned, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        val shown by animateFloatAsState(if (full) 1f else 0f, tween(600), label = "teaser-bar")
        DfProgressBar(
            value = (cards * shown).toInt(),
            total = cards,
            track = DfColor.Border,
            tip = full,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            "모은 카드 ${if (full) cards else 0}/$cards",
            color = DfColor.Mute,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (full) NextButton(onNext, Modifier.padding(top = 14.dp)) else HintChip(step.hint, Modifier.padding(top = 14.dp))
    }
}

/** 맛보기 카드 한 장. 뒷면은 수집 카드와 같은 남색 뒷면과 '?', 앞면은 흐린 사진 + 이름 자리 막대. */
@Composable
private fun TeaserCard(exerciseId: String, face: Boolean, modifier: Modifier = Modifier) {
    val angle by animateFloatAsState(if (face) 180f else 0f, tween(450, easing = FastOutSlowInEasing), label = "teaser-flip")
    val density = LocalDensity.current
    Box(
        modifier
            .aspectRatio(0.62f)
            .graphicsLayer {
                rotationY = angle
                cameraDistance = 12f * density.density
            }
            .clip(RoundedCornerShape(12.dp)),
    ) {
        if (angle <= 90f) {
            CardBack(Modifier.fillMaxSize())
            Text(
                "?",
                color = Color.White.copy(alpha = 0.3f),
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
                    .background(Color.White),
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(0.8f).background(DfColor.Navy)) {
                    // 아주 작게(몇 픽셀) 읽어 늘리면 흐려진다. Android 12 이상은 한 번 더 흐린다(그 아래는 blur가 안 된다).
                    rememberPhoto(DfPhoto.move(exerciseId), 3)?.let {
                        Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(10.dp))
                    }
                    Box(Modifier.fillMaxSize().background(DfColor.Navy.copy(alpha = 0.25f)))
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(16.dp)
                            .background(DfColor.Lime, RoundedCornerShape(50))
                            .border(1.5.dp, DfColor.Ink, RoundedCornerShape(50)),
                    ) {
                        androidx.compose.material3.Icon(
                            DfIcons.Check,
                            contentDescription = null,
                            tint = DfColor.Ink,
                            modifier = Modifier.padding(2.dp).fillMaxSize(),
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.fillMaxWidth().padding(end = 14.dp).height(7.dp).background(DfColor.Line, RoundedCornerShape(50)))
                    Box(Modifier.width(28.dp).height(6.dp).background(DfColor.Line, RoundedCornerShape(50)))
                }
            }
        }
    }
}
