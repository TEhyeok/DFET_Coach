package kr.co.dfet.coach.feature.account

import android.provider.Settings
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
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.pow
import kr.co.dfet.coach.ui.components.rememberPhoto
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.LightStatusBarIcons

/**
 * 앱을 열고 로그인 상태를 확인하는 동안 보여 주는 화면. iOS `LaunchView`와 같다.
 * 가운데에 1번 로고(흰색 D-FET)를 두고, 그 아래로 동작 실루엣이 왼쪽에서 오른쪽으로 지나가며
 * 가운데에 온 동작이 라임색으로 커진다. Android 12 이상은 시스템 시작 화면(남색)에서 그대로 이어진다.
 */
@Composable
fun LaunchScreen() {
    LightStatusBarIcons()
    val context = LocalContext.current
    // 애니메이션을 끈 기기는 첫 동작이 가운데에 온 모습에서 멈춘다.
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var time by remember { mutableFloatStateOf(if (still) LaunchParade.SPOTLIGHT_TIME else 0f) }
    if (!still) {
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            while (true) withFrameNanos { time = (it - start) / 1_000_000_000f }
        }
    }
    val figures = LaunchParade.FIGURE_IDS.map { rememberPhoto(LaunchParade.fileName(it), 512) }
    val logo = rememberPhoto(LaunchParade.LOGO_FILE, 1024)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(DfColor.Deep)
            .drawBehind { drawRect(DfBrush.homeTop(size.height), alpha = min(1f, time / 0.5f)) }
            .clearAndSetSemantics { contentDescription = "D-FET" },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // 동작 줄은 0.6초 동안 나타난다.
            val fade = min(1f, time / 0.6f)
            val baseline = size.height / 2 + 96.dp.toPx()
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
                    .offset(y = (-58).dp)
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
