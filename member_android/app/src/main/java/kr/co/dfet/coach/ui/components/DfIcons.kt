package kr.co.dfet.coach.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 앱에서 쓰는 아이콘 한 벌. iOS SF Symbols처럼 같은 굵기(24 칸에 1.8)의 둥근 선이다.
 * 재생·하트(켜짐)처럼 iOS도 채운 모양을 쓰는 곳만 채운다. `Icon(DfIcons.X, ...)`으로 쓰면 tint가 그대로 먹는다.
 * 쓰는 아이콘만 그려 넣어 material-icons-extended를 넣지 않는다(앱 크기).
 */
object DfIcons {
    val ChevronLeft = line("M15 5 8 12l7 7")
    val ChevronRight = line("M9 5l7 7-7 7")
    val ChevronDown = line("M6 9l6 6 6-6")
    val Close = line("M6 6l12 12M18 6 6 18")
    val Check = line("M5 12.5l4.5 4.5L19 7.5")
    val Search = line("M10.5 4a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13zM15.5 15.5 20 20")
    val Clear = line("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM9.5 9.5l5 5M14.5 9.5l-5 5")
    val Heart = line(HEART)
    val HeartFill = fill(HEART)
    val Person = line("M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20.5a7.5 7.5 0 0 1 15 0")
    val Document = line("M7 3h7l5 5v12a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM14 3v5h5M9.5 13h5M9.5 17h5")

    /** 로그아웃: 문 밖으로 나가는 화살표. */
    val SignOut = line("M10 4H6a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h4M15.5 8l4 4-4 4M19.5 12H9")
    /** 물음표 원(사용법 다시 보기). */
    val Help = line("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM9.6 9.4a2.5 2.5 0 1 1 3.4 2.4c-.6.3-1 .8-1 1.5v.6M12 16.8v.4")
    val Lock = line("M8 11V8a4 4 0 0 1 8 0v3M6.5 11h11a1 1 0 0 1 1 1v7.5a1 1 0 0 1-1 1h-11a1 1 0 0 1-1-1V12a1 1 0 0 1 1-1z")
    val Warning = line("M12 4.5 3 19.5h18zM12 10v4.5M12 17v.5")
    val Play = fill("M8 5.8v12.4a1 1 0 0 0 1.5.9l10-6.2a1 1 0 0 0 0-1.8l-10-6.2A1 1 0 0 0 8 5.8z")
}

private const val HEART = "M12 20s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7.2a4.3 4.3 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z"

private fun line(pathData: String): ImageVector = vector(pathData, filled = false)

private fun fill(pathData: String): ImageVector = vector(pathData, filled = true)

private fun vector(pathData: String, filled: Boolean): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = if (filled) 1f else 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
