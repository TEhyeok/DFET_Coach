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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
 * 남색 무대([LaunchStage]) 가운데에 1번 로고가 있고 그 아래로 동작 실루엣이 지나간다.
 * Android 12 이상은 시스템 시작 화면(남색)에서 그대로 이어진다.
 */
@Composable
fun LaunchScreen() {
    LightStatusBarIcons()
    LaunchStage(Modifier.fillMaxSize())
}

/**
 * 로딩 화면의 무대: 남색 바탕, 1번 로고(흰색 D-FET), 그 아래 가는 줄 위로 동작 실루엣이 왼쪽에서 오른쪽으로 지나가며
 * 가운데에 온 동작이 라임색으로 커진다. 로그인 화면도 이 무대를 깔고 로고 묶음만 위로 올린다.
 * 동작 자리는 앱을 연 뒤 처음 그린 때([StageClock])부터 세어, 로딩에서 로그인으로 바뀌어도 끊기지 않는다. iOS `LaunchStage`와 같다.
 *
 * @param middle 로고 묶음의 기준 높이(이 무대 위쪽에서 px). 로고 가운데는 이보다 58dp 위, 동작이 딛는 줄은 96dp 아래.
 *   null이면 가운데. 바뀌면 0.25초 뒤 0.6초 동안 그리로 옮겨 간다(로그인 화면에서 로고 묶음이 위로 올라갈 때).
 */
@Composable
fun LaunchStage(modifier: Modifier = Modifier, middle: Float? = null) {
    val context = LocalContext.current
    // 애니메이션을 끈 기기는 첫 동작이 가운데에 온 모습에서 멈춘다.
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var time by remember { mutableFloatStateOf(if (still) LaunchParade.SPOTLIGHT_TIME else StageClock.seconds(System.nanoTime())) }
    if (!still) {
        LaunchedEffect(Unit) {
            while (true) withFrameNanos { time = StageClock.seconds(it) }
        }
    }
    val figures = LaunchParade.FIGURE_IDS.map { rememberPhoto(LaunchParade.fileName(it), 512) }
    val logo = rememberPhoto(LaunchParade.LOGO_FILE, 1024)
    BoxWithConstraints(
        modifier
            .background(DfColor.Deep)
            .drawBehind { drawRect(DfBrush.homeTop(size.height), alpha = min(1f, time / 0.5f)) }
            .clearAndSetSemantics { contentDescription = "D-FET" },
    ) {
        val height = constraints.maxHeight.toFloat()
        // 로고 묶음을 가운데에서 옮긴 거리(px). 애니메이션을 끈 기기는 바로 옮긴다.
        val shift = animateFloatAsState(
            targetValue = if (middle == null) 0f else middle - height / 2,
            animationSpec = tween(600, delayMillis = 250, easing = Easing { it * it * (3 - 2 * it) }),
            label = "middle",
        )
        Canvas(Modifier.fillMaxSize()) {
            // 동작 줄은 0.6초 동안 나타난다.
            val fade = min(1f, time / 0.6f)
            val baseline = size.height / 2 + shift.value + 96.dp.toPx()
            // 동작이 딛는 가는 줄(양끝으로 갈수록 흐려진다).
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.White.copy(alpha = 0f), 0.3f to Color.White.copy(alpha = 0.16f),
                    0.7f to Color.White.copy(alpha = 0.16f), 1f to Color.White.copy(alpha = 0f),
                ),
                topLeft = Offset(0f, baseline + 8.dp.toPx()),
                size = Size(size.width, 1.dp.toPx()),
                alpha = fade,
            )
            val parade = LaunchParade(figures.map { (it?.width ?: 0) * LaunchParade.DP_PER_PIXEL })
            parade.placements(size.width / density, time).forEach { spot ->
                val image = figures[spot.index] ?: return@forEach
                val grow = 1 + LaunchParade.POP * spot.highlight
                // 그림 1px을 화면 px로. 아래(발) 가운데를 기준으로 커진다.
                val pixel = LaunchParade.DP_PER_PIXEL * grow * density
                val left = (spot.x + parade.widths[spot.index] * (1 - grow) / 2) * density
                translate(left, baseline - image.height * pixel) {
                    scale(pixel, pixel, pivot = Offset.Zero) {
                        drawImage(
                            image,
                            alpha = spot.alpha * fade,
                            colorFilter = ColorFilter.tint(lerp(Color.White, DfColor.Lime, spot.highlight)),
                        )
                    }
                }
            }
        }
        logo?.let {
            Image(
                it,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(0, (shift.value - 58.dp.toPx()).roundToInt()) }
                    .width(minOf(280.dp, maxWidth - 72.dp))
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

/** 로딩·로그인 화면이 같이 쓰는 동작 줄 시각. 무대를 처음 그린 때가 0초다(iOS `LaunchParade.origin`). */
private object StageClock {
    private var origin: Long? = null

    /** [nanos](System.nanoTime 기준, 프레임 시각도 같다)가 0초에서 몇 초 뒤인지. 처음 부르면 그때가 0초가 된다. */
    fun seconds(nanos: Long): Float {
        val start = origin ?: nanos.also { origin = it }
        return maxOf(0f, (nanos - start) / 1_000_000_000f)
    }
}
