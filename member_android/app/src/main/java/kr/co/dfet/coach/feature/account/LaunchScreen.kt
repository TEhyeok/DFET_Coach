package kr.co.dfet.coach.feature.account

import android.provider.Settings
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kr.co.dfet.coach.ui.components.rememberPhoto
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

/**
 * 앱을 열고 로그인 상태를 확인하는 동안 보여 주는 화면. iOS `LaunchView`와 같다.
 * 남색 무대([LaunchStage]) 가운데에 1번 로고가 있고, 그 뒤로 스포츠 사진 타일이 아랫줄부터 커지며 화면을 채운다.
 * Android 12 이상은 시스템 시작 화면(남색)에서 그대로 이어진다.
 */
@Composable
fun LaunchScreen() {
    LightStatusBarIcons()
    LaunchStage(Modifier.fillMaxSize())
}

/**
 * 로딩 화면의 무대: 남색 바탕 가운데에 1번 로고(흰색 D-FET), 그 뒤로 남색으로 물들인 정사각형 스포츠 사진 타일이
 * 아랫줄부터 칸 가운데에서 작게 생겨 커지며 화면을 채운다(GetSet 로딩처럼). 로그인 화면도 이 무대를 깔고 로고만 위로 올린다.
 * 타일은 앱을 연 뒤 처음 그린 때([StageClock])부터 세어, 로딩에서 로그인으로 바뀌어도 끊기지 않는다. iOS `LaunchStage`와 같다.
 *
 * @param middle 로고 가운데 높이(이 무대 위쪽에서 px). null이면 가운데.
 *   바뀌면 0.25초 뒤 0.6초 동안 그리로 옮겨 간다(로그인 화면에서 로고가 위로 올라갈 때).
 */
@Composable
fun LaunchStage(modifier: Modifier = Modifier, middle: Float? = null) {
    val context = LocalContext.current
    // 애니메이션을 끈 기기는 타일이 다 찬 모습으로 둔다.
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var time by remember { mutableFloatStateOf(if (still) LaunchMosaic.SETTLE_SECONDS else StageClock.seconds(System.nanoTime())) }
    // 타일이 다 차면 다시 그리지 않는다(로고가 옮겨 가는 것은 따로 움직인다).
    LaunchedEffect(Unit) {
        while (time < LaunchMosaic.SETTLE_SECONDS) withFrameNanos { time = StageClock.seconds(it) }
    }
    val tiles = LaunchMosaic.TILE_IDS.map { rememberPhoto(LaunchMosaic.fileName(it), 384) }
    val logo = rememberPhoto(LaunchMosaic.LOGO_FILE, 1024)
    BoxWithConstraints(
        modifier
            .background(DfColor.Deep)
            .drawBehind { drawRect(DfBrush.homeTop(size.height), alpha = min(1f, time / 0.5f)) }
            .clearAndSetSemantics { contentDescription = "D-FET" },
    ) {
        val height = constraints.maxHeight.toFloat()
        // 로고를 가운데에서 옮긴 거리(px). 애니메이션을 끈 기기는 바로 옮긴다.
        val shift = animateFloatAsState(
            targetValue = if (middle == null) 0f else middle - height / 2,
            animationSpec = tween(600, delayMillis = 250, easing = Easing { it * it * (3 - 2 * it) }),
            label = "middle",
        )
        val logoWidth = minOf(280.dp, maxWidth - 72.dp)
        Canvas(Modifier.fillMaxSize()) {
            LaunchMosaic(size.width / density, size.height / density).tiles(time).forEach { tile ->
                val image = tiles[tile.photo] ?: return@forEach
                if (tile.scale <= 0f) return@forEach
                // 칸 가운데를 기준으로 커진다. 칸 사이에는 바탕이 가늘게 보인다.
                val side = (tile.side - LaunchMosaic.GAP) * tile.scale * density
                val pixel = side / image.width
                translate((tile.left + tile.side / 2) * density - side / 2, (tile.top + tile.side / 2) * density - side / 2) {
                    scale(pixel, pixel, pivot = Offset.Zero) { drawImage(image) }
                }
            }
            // 로고 뒤를 둥글게 어둡게 깔아 사진 위에서도 로고 글씨가 보이게 한다.
            val center = Offset(size.width / 2, size.height / 2 + shift.value)
            val radius = logoWidth.toPx() * 0.8f
            scale(1f, 0.42f, pivot = center) {
                drawCircle(
                    Brush.radialGradient(listOf(DfColor.Deep.copy(alpha = 0.62f), DfColor.Deep.copy(alpha = 0f)), center, radius),
                    radius,
                    center,
                )
            }
        }
        logo?.let {
            Image(
                it,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(0, shift.value.roundToInt()) }
                    .width(logoWidth)
                    .graphicsLayer {
                        // 로고는 0.5초 동안 살짝 커지며 나타난다.
                        val grow = 1 - (1 - min(1f, time / 0.5f)).pow(3)
                        alpha = grow
                        scaleX = 0.94f + 0.06f * grow
                        scaleY = 0.94f + 0.06f * grow
                    },
            )
        }
    }
}

/** 로딩·로그인 화면이 같이 쓰는 타일 시각. 무대를 처음 그린 때가 0초다(iOS `LaunchMosaic.origin`). */
private object StageClock {
    private var origin: Long? = null

    /** [nanos](System.nanoTime 기준, 프레임 시각도 같다)가 0초에서 몇 초 뒤인지. 처음 부르면 그때가 0초가 된다. */
    fun seconds(nanos: Long): Float {
        val start = origin ?: nanos.also { origin = it }
        return maxOf(0f, (nanos - start) / 1_000_000_000f)
    }
}
