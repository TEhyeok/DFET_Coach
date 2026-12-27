package kr.co.dfet.coach.feature.exercise

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 동작 영상이 휴대폰마다 다른 영상 자리에 맞는지. iOS `VideoFitTests`와 같은 값을 쓴다. */
class VideoFitTest {
    /** 플레이어의 영상 자리(폭, 높이) 어림값. */
    private val areas = listOf(
        // iPhone SE, 12·13 mini, 12~14·16e, 15·16, 17·16~18 Pro, 11·XR, Air, 15·16 Plus, 16~18 Pro Max
        Size(335f, 330f), Size(335f, 315f), Size(350f, 368f), Size(353f, 364f), Size(362f, 383f), Size(374f, 419f),
        Size(380f, 415f), Size(390f, 444f), Size(400f, 465f),
        // Galaxy S, A, S 플러스·울트라, A50대·FE, Pixel
        Size(320f, 315f), Size(320f, 335f), Size(344f, 381f), Size(372f, 441f), Size(372f, 458f),
        // 접는 휴대폰: Z 플립, 폴드 바깥, iPhone Duo 접은 화면, 폴드 펼친 화면, iPhone Duo 펼쳐서 세로·가로
        Size(320f, 373f), Size(283f, 329f), Size(426f, 315f), Size(579f, 365f), Size(629f, 492f), Size(456f, 533f),
    )

    @Test
    fun videoFillsEveryPhoneWithTheWholeBodyInside() {
        areas.forEach { area ->
            val video = VideoFit.size(VideoFit.Standard, area)
            assertTrue("$area", video.width >= area.width - 0.01f)
            assertEquals("$area", area.height, video.height, 0.01f)
            assertTrue("$area", video.height * 4 / 5 <= area.width + 0.01f)
        }
    }

    @Test
    fun wholeBodyStaysInsideAnyShape() {
        for (width in 200..1000 step 20) {
            for (height in 100..1000 step 20) {
                val area = Size(width.toFloat(), height.toFloat())
                val video = VideoFit.size(VideoFit.Standard, area)
                assertTrue("$area", video.height <= area.height + 0.01f)
                assertTrue("$area", video.height * 4 / 5 <= area.width + 0.01f)
            }
        }
    }

    @Test
    fun olderVideoIsShownWhole() {
        val video = VideoFit.size(Size(1280f, 720f), Size(362f, 383f))
        assertEquals(362f, video.width, 0.01f)
        assertEquals(203.6f, video.height, 0.1f)
    }
}
