package kr.co.dfet.coach.feature.account

import kotlin.math.ceil
import kotlin.math.pow

/**
 * 로딩 화면 사진 타일의 자리와 크기 계산(그리기와 떼어 시험한다). iOS `LaunchMosaic`과 같다. 길이는 모두 dp.
 * 화면 폭을 3칸으로 나눈 정사각형 칸을 맨 윗줄부터 채운다(맨 아랫줄은 화면 밖으로 조금 잘린다).
 * 아랫줄부터 한 줄씩 늦게, 같은 줄 안에서는 칸마다 조금씩 엇갈려 타일이 칸 가운데에서 커진다.
 */
class LaunchMosaic(val width: Float, val height: Float) {
    data class Tile(
        /** [TILE_IDS]에서 몇 번째 사진인지. */
        val photo: Int,
        /** 칸(틈 포함)의 왼쪽 끝. */
        val left: Float,
        /** 칸의 위쪽 끝. */
        val top: Float,
        /** 칸 한 변. */
        val side: Float,
        /** 지금 크기(0~1). 칸 가운데를 기준으로 커진다. */
        val scale: Float,
    )

    /** 칸 한 변. */
    val side: Float get() = width / COLUMNS

    val rows: Int get() = if (side > 0) ceil(height / side).toInt() else 0

    /** 마지막 타일이 다 커지는 때(초). */
    val finishTime: Float get() = START + maxOf(0, rows - 1) * ROW_DELAY + JITTER + GROW_TIME

    /** 그 순간 모든 칸의 타일(아직 안 나온 타일은 크기 0). */
    fun tiles(timeSeconds: Float): List<Tile> {
        val tiles = mutableListOf<Tile>()
        for (row in 0 until rows) {
            for (column in 0 until COLUMNS) {
                val index = row * COLUMNS + column
                val begin = START + (rows - 1 - row) * ROW_DELAY + OFFSETS[index % OFFSETS.size] * JITTER
                val progress = ((timeSeconds - begin) / GROW_TIME).coerceIn(0f, 1f)
                tiles += Tile(index % TILE_IDS.size, column * side, row * side, side, 1 - (1 - progress).pow(3))
            }
        }
        return tiles
    }

    companion object {
        /**
         * 로딩 화면 사진 36장(실제 스포츠 사진, 종목마다 하나). 그림은 `contracts/snack/splash/tile-<종목>.jpg`
         * (무료 사진을 사람 둘레로 정사각형으로 잘라 남색으로 물들인 것, 출처는 `contracts/snack/README.md`).
         */
        val PHOTO_IDS = listOf(
            "sprint", "basketball", "boxing", "surfing", "skateboard", "climbing", "cycling", "mtb", "soccer",
            "tennis", "volleyball", "beach-volleyball", "baseball", "hurdles", "high-jump", "pole-vault", "swimming",
            "rhythmic", "kettlebell", "diving", "rowing", "kayak", "ski", "snowboard", "figure-skating",
            "speed-skating", "martial-arts", "judo", "fencing", "badminton", "golf", "breakdance", "trail-running",
            "jump-rope", "parkour", "rugby",
        )

        /** 한 번 켤 때 쓰는 사진 수: 3칸 × 8줄까지 한 화면에 같은 사진이 두 번 나오지 않는다. */
        const val PER_LAUNCH = 24

        /**
         * 이번에 켠 앱의 타일 사진 차례(맨 윗줄 왼쪽부터): 36장에서 겹치지 않게 골라 섞는다.
         * 앱을 켤 때마다 달라지고, 로딩·로그인 화면은 같은 차례를 쓴다.
         */
        val TILE_IDS: List<String> = PHOTO_IDS.shuffled().take(PER_LAUNCH)

        fun fileName(photoId: String) = "tile-$photoId.jpg"

        /** 1번 로고(흰색, 투명 바탕). */
        const val LOGO_FILE = "splash-logo.png"

        /** 확인이 빨리 끝나도 이만큼은 보여 준다(타일이 화면을 다 채우는 시간). */
        const val MINIMUM_MILLIS = 1900L

        const val COLUMNS = 3

        /** 타일 사이 틈. */
        const val GAP = 2f

        /** 맨 아랫줄 타일이 커지기 시작하는 때(초, 로고가 나타나는 동안). */
        const val START = 0.2f

        /** 한 줄 위로 갈 때마다 늦어지는 시간. */
        const val ROW_DELAY = 0.15f

        /** 같은 줄 안에서 칸마다 엇갈리는 시간의 최대. */
        const val JITTER = 0.2f

        /** 타일 하나가 다 커지는 데 걸리는 시간. */
        const val GROW_TIME = 0.4f

        /** 칸마다 엇갈리는 정도(0~1, [JITTER]에 곱한다). 9칸마다 되풀이한다. */
        val OFFSETS = listOf(0f, 0.6f, 0.3f, 0.85f, 0.15f, 0.7f, 0.45f, 1f, 0.25f)

        /** 이때면 어느 휴대폰 화면(10줄까지)에서도 타일이 다 찬다. */
        const val SETTLE_SECONDS = 2.2f
    }
}
