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
