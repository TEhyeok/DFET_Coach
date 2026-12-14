package kr.co.dfet.coach.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kr.co.dfet.coach.ui.theme.DfColor

/**
 * 동작 그림(선 그림). 영상이 들어오기 전까지 카드·플레이어에서 동작을 보여 준다.
 * 좌표는 시안 SVG(64×64)를 그대로 옮겼고, iOS `DesignSystem/Pictogram.swift`와 같다.
 */
enum class PictogramKind(
    val headX: Float,
    val headY: Float,
    /** 몸·팔·다리(SVG 경로). */
    val body: String,
    /** 점선(벽, 돌리는 방향). */
    val dashed: String? = null,
    val dash: FloatArray = floatArrayOf(),
) {
    SQUAT(30f, 13f, "M30 18 L27 33 L38 37 L36 52 M27 33 L18 40 L22 52 M29 22 L44 24"),
    OVERHEAD_STRETCH(35f, 13f, "M32 18 L32 38 M32 38 L26 54 M32 38 L38 54 M32 22 L24 30 L33 13 M32 22 L42 32"),
    WALL_PUSH(46f, 14f, "M43 19 L22 46 L18 56 M22 46 L26 56 M40 23 L54 22 M37 27 L54 30", "M56 8 L56 58", floatArrayOf(3f, 4f)),
    CALF_RAISE(32f, 10f, "M32 15 L32 36 M32 20 L24 30 M32 20 L40 30 M32 36 L28 50 L29 56 M32 36 L36 50 L37 56 M22 60 L42 60"),
    MARCH(32f, 10f, "M32 15 L32 34 M32 20 L22 28 M32 20 L42 14 M32 34 L42 36 L40 46 M32 34 L30 56"),
    TWIST(32f, 10f, "M32 15 L32 36 M20 22 L44 26 M32 36 L26 56 M32 36 L38 56", "M14 30 Q32 40 50 30", floatArrayOf(2f, 4f)),
    SHOULDER_ROLL(
        32f, 10f, "M32 15 L32 36 M32 20 L25 33 M32 20 L39 33 M32 36 L27 56 M32 36 L37 56",
        "M23 25 Q21 15 29 15 M41 25 Q43 15 35 15", floatArrayOf(2f, 3f),
    ),
    STANDING(32f, 10f, "M32 15 L32 36 M32 20 L25 33 M32 20 L39 33 M32 36 L27 56 M32 36 L37 56"),
    ;

    companion object {
        /** 운동 ID → 그림. 모르는 운동은 서 있는 그림. */
        fun of(exerciseId: String): PictogramKind = when (exerciseId) {
            "chair-squat" -> SQUAT
            "neck-shoulder-stretch" -> OVERHEAD_STRETCH
            "wall-push-up" -> WALL_PUSH
            "calf-raise" -> CALF_RAISE
            "march-in-place" -> MARCH
            "seated-back-twist" -> TWIST
            "shoulder-roll" -> SHOULDER_ROLL
            else -> STANDING
        }
    }
}

/** 64 칸 그림을 [size]에 맞춰 그린다. [lineWidth]는 64 칸 기준(작게 그릴수록 굵게: 34dp ≈ 3.6, 58dp ≈ 3, 270dp ≈ 2.2). */
@Composable
fun Pictogram(
    kind: PictogramKind,
    size: Dp,
    modifier: Modifier = Modifier,
    color: Color = DfColor.Navy,
    lineWidth: Float = 3f,
) {
    val paths = remember(kind) {
        Triple(
            PathParser().parsePathString(kind.body).toPath(),
            kind.dashed?.let { PathParser().parsePathString(it).toPath() },
            kind.dash,
        )
    }
    Canvas(modifier.size(size).clearAndSetSemantics {}) {
        inViewBox(64f) {
            val stroke = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(color, radius = 5f, center = Offset(kind.headX, kind.headY), style = stroke)
            drawPath(paths.first, color, style = stroke)
            paths.second?.let { dashed ->
                drawPath(
                    dashed, color,
                    style = Stroke(
                        width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(paths.third, 0f),
                    ),
                )
            }
        }
    }
}

@Composable
fun Pictogram(exerciseId: String, size: Dp, modifier: Modifier = Modifier, color: Color = DfColor.Navy, lineWidth: Float = 3f) =
    Pictogram(PictogramKind.of(exerciseId), size, modifier, color, lineWidth)

/** 홈·로그인 위쪽에 옅게 깔리는 동작 그림 무늬. */
@Composable
fun PictogramPattern(modifier: Modifier = Modifier, color: Color = Color.White.copy(alpha = 0.063f)) {
    val kinds = PictogramKind.entries
    Column(modifier.rotate(-8f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(6) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(6) { column ->
                    Pictogram(kinds[(row * 6 + column + row) % kinds.size], 56.dp, color = color, lineWidth = 2.4f)
                }
            }
        }
    }
}

/** 작은 선 아이콘(시안의 24 칸 SVG). 머티리얼 기본 아이콘에 없는 것만 그린다. */
enum class LineIcon { HOME, GRID, CHART, BELL, GEAR, PAUSE, FLAG }

@Composable
fun LineIconView(icon: LineIcon, size: Dp, color: Color, modifier: Modifier = Modifier, lineWidth: Float = 2f) {
    val path: Path? = remember(icon) {
        when (icon) {
            LineIcon.HOME -> "M4 10.5 12 4l8 6.5V20h-5v-6H9v6H4z"
            LineIcon.CHART -> "M5 20V12M12 20V5M19 20v-5"
            LineIcon.BELL -> "M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z M10 21h4"
            LineIcon.GEAR -> "M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3M5.3 5.3l2.1 2.1M16.6 16.6l2.1 2.1M5.3 18.7l2.1-2.1M16.6 7.4l2.1-2.1"
            LineIcon.FLAG -> "M6 21V4M6 4h11l-2 4 2 4H6"
            LineIcon.GRID, LineIcon.PAUSE -> null
        }?.let { PathParser().parsePathString(it).toPath() }
    }
    Canvas(modifier.size(size).clearAndSetSemantics {}) {
        inViewBox(24f) {
            val stroke = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (icon) {
                LineIcon.GRID -> listOf(4f to 4f, 13f to 4f, 4f to 13f, 13f to 13f).forEach { (x, y) ->
                    drawRoundRect(color, Offset(x, y), Size(7f, 7f), CornerRadius(2f), style = stroke)
                }
                LineIcon.PAUSE -> listOf(6f, 14f).forEach { x ->
                    drawRoundRect(color, Offset(x, 5f), Size(4f, 14f), CornerRadius(1f), style = Fill)
                }
                LineIcon.GEAR -> {
                    drawCircle(color, radius = 3.2f, center = Offset(12f, 12f), style = stroke)
                    path?.let { drawPath(it, color, style = stroke) }
                }
                else -> path?.let { drawPath(it, color, style = stroke) }
            }
        }
    }
}

/** [box] 칸 좌표계로 그린다(가운데 맞춤, 정사각). */
private fun DrawScope.inViewBox(box: Float, block: DrawScope.() -> Unit) {
    val factor = minOf(size.width, size.height) / box
    val dx = (size.width - box * factor) / 2f
    val dy = (size.height - box * factor) / 2f
    withTransform({
        translate(dx, dy)
        scale(factor, factor, pivot = Offset.Zero)
    }) { block() }
}
