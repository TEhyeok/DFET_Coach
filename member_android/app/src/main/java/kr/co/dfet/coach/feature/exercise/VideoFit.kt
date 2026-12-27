package kr.co.dfet.coach.feature.exercise

import androidx.compose.ui.geometry.Size
import kotlin.math.min

/**
 * 동작 영상을 휴대폰마다 모양이 다른 영상 자리에 맞춘다. iOS `VideoFit`과 같다.
 * 새 규격(1920×1080)은 온몸과 표시가 가운데 4:5 안에 있다. 그 부분이 다 들어오는 한도에서 가장 크게 하고, 양옆 바탕이 남는 곳을 채운다.
 * 예전 규격(1280×720)은 양옆에도 몸이 있을 수 있어 영상 전체가 보이게 한다.
 */
object VideoFit {
    /** 새 규격 영상의 크기(픽셀). */
    val Standard = Size(1920f, 1080f)

    /** [area]의 가운데에 놓을 영상의 크기. 자리를 벗어난 바탕은 잘라 낸다. */
    fun size(video: Size, area: Size): Size {
        val ratio = video.width / video.height
        val mustSee = if (video == Standard) 4f / 5f else ratio
        val height = min(area.height, area.width / mustSee)
        return Size(height * ratio, height)
    }
}
