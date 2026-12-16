package kr.co.dfet.coach.feature.account

import kotlin.math.abs

/** 로딩 화면 동작 줄의 자리 계산(그리기와 떼어 시험한다). iOS `LaunchParade`와 같다. 길이는 모두 dp. */
class LaunchParade(
    /** 그림 폭(dp). [FIGURE_IDS]와 같은 차례. */
    val widths: List<Float>,
) {
    data class Placement(
        val index: Int,
        /** 커지기 전 그림의 왼쪽 끝(화면 왼쪽이 0). */
        val x: Float,
        /** 가운데에 온 정도(0~1). 1이면 라임색으로 가장 크다. */
        val highlight: Float,
        /** 가운데에서 멀수록 흐리고 화면 양끝에서 사라진다(0~1). */
        val alpha: Float,
    )

    /** 그 순간 화면 폭 안에 그릴 그림들. 줄은 오른쪽으로 흐르고, 한 바퀴를 돌면 같은 모습이 된다. */
    fun placements(width: Float, timeSeconds: Float): List<Placement> {
        val first = widths.firstOrNull() ?: return emptyList()
        val lap = widths.sumOf { (it + GAP).toDouble() }.toFloat()
        val travel = SPEED * (timeSeconds - SPOTLIGHT_TIME)
        val placements = mutableListOf<Placement>()
        // 첫 그림의 오른쪽 끝을 0으로 두고 다음 그림은 그 왼쪽에 둔다. 줄이 오른쪽으로 흐르니 차례대로 가운데를 지난다.
        var rightEdge = 0f
        widths.forEachIndexed { index, w ->
            val base = rightEdge - w
            rightEdge = base - GAP
            var x = wrap(base + width / 2 + first / 2 + MARGIN + travel, lap) - MARGIN
            while (x < width) {
                if (x + w * (1 + POP) > 0) {
                    val distance = abs(x + w / 2 - width / 2)
                    val near = (1 - distance / SPOTLIGHT_RADIUS).coerceAtLeast(0f)
                    val highlight = near * near * (3 - 2 * near)
                    val edge = (3 * (1 - distance / (width / 2 + 20))).coerceIn(0f, 1f)
                    placements += Placement(index, x, highlight, (0.26f + 0.74f * highlight) * edge)
                }
                x += lap
            }
        }
        return placements
    }

    companion object {
        /** 가운데를 지나는 차례. 그림은 `contracts/snack/splash/splash-<운동 ID>.png`(동작 사진에서 사람만 오린 흰 실루엣). */
        val FIGURE_IDS = listOf(
            "step-jack", "reverse-lunge", "squat", "fast-march", "side-stretch", "skater-step", "arm-circle",
            "hip-hinge", "standing-cross-crunch", "desk-push-up", "overhead-reach", "single-leg-balance",
            "standing-quad-stretch", "side-leg-raise", "march-in-place", "stair-climb", "w-raise", "wall-push-up",
        )

        fun fileName(exerciseId: String) = "splash-$exerciseId.png"

        /** 1번 로고(흰색, 투명 바탕). */
        const val LOGO_FILE = "splash-logo.png"

        /** 확인이 빨리 끝나도 이만큼은 보여 준다(동작 두세 개가 가운데를 지나는 시간). */
        const val MINIMUM_MILLIS = 1800L

        /** 그림 1px의 크기(dp). 서 있는 사람(약 365px)이 80dp쯤 된다. */
        const val DP_PER_PIXEL = 0.22f

        /** 그림 사이 간격. */
        const val GAP = 22f

        /** 1초에 움직이는 거리. */
        const val SPEED = 80f

        /** 가운데에서 이 거리 안으로 들어오면 라임색으로 커지기 시작한다. */
        const val SPOTLIGHT_RADIUS = 90f

        /** 가운데에 온 그림이 커지는 비율. */
        const val POP = 0.18f

        /** 첫 그림이 가운데에 오는 때(초, 로고와 줄이 다 나타난 뒤). */
        const val SPOTLIGHT_TIME = 0.6f

        /** 화면 왼쪽 밖에서 들어올 여유. */
        const val MARGIN = 80f

        private fun wrap(value: Float, length: Float): Float {
            val rest = value % length
            return if (rest < 0) rest + length else rest
        }
    }
}
