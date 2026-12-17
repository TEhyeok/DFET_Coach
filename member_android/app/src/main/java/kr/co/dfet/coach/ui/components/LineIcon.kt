package kr.co.dfet.coach.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp

/** 작은 선 아이콘(시안의 24 칸 SVG). 머티리얼 기본 아이콘에 없는 것만 그린다. FLAME만 채운 아이콘이다. */
enum class LineIcon { HOME, GRID, CHART, BELL, PAUSE, FLAG, FLAME }

/** 불꽃(연속 기록): Material Symbols Rounded 'local_fire_department' fill(Apache 2.0). 960 칸, y는 -960~0. */
private const val FLAME_PATH =
    "M160-400q0-113 67-217t184-182q22-15 45.5-1.5T480-760v52q0 34 23.5 57t57.5 23q17 0 32.5-7.5T621-657" +
        "q8-10 20.5-12.5T665-664q63 45 99 115t36 149q0 88-43 160.5T644-125q17-24 26.5-52.5T680-238" +
        "q0-40-15-75.5T622-377L480-516 339-377q-29 29-44 64t-15 75q0 32 9.5 60.5T316-125" +
        "q-70-42-113-114.5T160-400Zm320-4 85 83q17 17 26 38t9 45q0 49-35 83.5T480-120q-50 0-85-34.5T360-238" +
        "q0-23 9-44.5t26-38.5l85-83Z"

@Composable
fun LineIconView(icon: LineIcon, size: Dp, color: Color, modifier: Modifier = Modifier, lineWidth: Float = 2f) {
    val path: Path? = remember(icon) {
        when (icon) {
            LineIcon.HOME -> "M4 10.5 12 4l8 6.5V20h-5v-6H9v6H4z"
            LineIcon.CHART -> "M5 20V12M12 20V5M19 20v-5"
            LineIcon.BELL -> "M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z M10 21h4"
            // 체크무늬 깃발(iOS flag.checkered): 깃대 + 깃발 테두리. 칸 채우기는 아래 FLAG_CHECKS.
            LineIcon.FLAG -> "M5 21V3.5M5 4h14v10H5"
            LineIcon.FLAME -> FLAME_PATH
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
                // iOS pause.fill과 같은 굵기: 막대 두 개(폭 6, 높이 17).
                LineIcon.PAUSE -> listOf(4.5f, 13.5f).forEach { x ->
                    drawRoundRect(color, Offset(x, 3.5f), Size(6f, 17f), CornerRadius(2f), style = Fill)
                }
                LineIcon.FLAG -> path?.let {
                    drawPath(it, color, style = stroke)
                    FLAG_CHECKS.forEach { (x, y) -> drawRect(color, Offset(x, y), Size(3.5f, 5f), style = Fill) }
                }
                LineIcon.FLAME -> path?.let {
                    // 960 칸을 24 칸으로 줄이고 y를 0~960으로 옮긴다.
                    withTransform({
                        scale(24f / 960f, 24f / 960f, pivot = Offset.Zero)
                        translate(0f, 960f)
                    }) { drawPath(it, color, style = Fill) }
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

/** 체크무늬 깃발의 채운 칸(왼쪽 위 좌표). 14×10 깃발을 4×2 칸으로 나눠 엇갈리게 채운다. */
private val FLAG_CHECKS = listOf(5f to 4f, 12f to 4f, 8.5f to 9f, 15.5f to 9f)
