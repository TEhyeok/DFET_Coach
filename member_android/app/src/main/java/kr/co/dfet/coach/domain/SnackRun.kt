package kr.co.dfet.coach.domain

/**
 * 스낵 진행 시간표: 동작(세트) → 쉬기 → 동작(세트) … 순서로 흘러가고, 한 구간이 끝나면 저절로 다음 구간으로 넘어간다.
 * 동작마다 세트가 여럿이면 세트 사이에도 같은 시간만큼 쉰다.
 * 화면과 무관한 순수 계산이라 iOS `SnackRun.swift`와 같은 규칙을 따른다.
 *
 * - 시간은 실제로 흐른 만큼 [advance]로 더한다. 일시정지 중에는 부르지 않는다.
 * - [skip]은 지금 구간을 끝내고 다음 구간 처음으로 간다. 마지막 구간이면 끝난다.
 * - 운동 시간([activeSeconds])은 실제로 흐른 시간만 센다(넘긴 구간의 남은 시간은 빼고).
 */
data class SnackRun(
    /** 동작마다 한 세트 시간(초). */
    val moveSeconds: List<Int>,
    val restSeconds: Int,
    val elapsed: Double = 0.0,
    val activeSeconds: Double = 0.0,
    /** 동작마다 세트 수. 비었거나 모자라면 1세트. */
    val moveSets: List<Int> = emptyList(),
) {
    constructor(routine: Routine) : this(
        routine.moves.map { it.seconds },
        routine.restSeconds,
        moveSets = routine.moves.map { it.sets },
    )

    sealed interface Segment {
        /** 동작 [index](0부터)의 [set]번째 세트(1부터). */
        data class Move(val index: Int, val set: Int = 1) : Segment

        /** 다음 구간(동작 [next]의 [set]번째 세트)을 기다리며 쉬는 시간. */
        data class Rest(val next: Int, val set: Int = 1) : Segment
    }

    /** 동작 [index]의 세트 수(1 이상). */
    fun sets(index: Int): Int = moveSets.getOrNull(index)?.coerceAtLeast(1) ?: 1

    data class Position(
        val segment: Segment,
        /** 이 구간에서 남은 초. */
        val remaining: Double,
        /** 이 구간의 길이(초). */
        val length: Double,
    ) {
        /** 0(시작) ~ 1(끝). */
        val progress: Double get() = if (length > 0) 1 - remaining / length else 1.0

        /** 화면에 보이는 남은 초(올림). 40초 구간은 40부터 1까지 보인다. */
        val secondsLeft: Int get() = kotlin.math.ceil(remaining).toInt()
    }

    /** 구간과 그 구간이 끝나는 때(처음부터 센 초). */
    val segments: List<Pair<Segment, Double>>
        get() {
            val result = mutableListOf<Pair<Segment, Double>>()
            var end = 0.0
            moveSeconds.forEachIndexed { index, seconds ->
                for (set in 1..sets(index)) {
                    if (result.isNotEmpty() && restSeconds > 0) {
                        end += restSeconds
                        result += Segment.Rest(index, set) to end
                    }
                    end += seconds
                    result += Segment.Move(index, set) to end
                }
            }
            return result
        }

    val total: Double get() = segments.lastOrNull()?.second ?: 0.0
    val isFinished: Boolean get() = elapsed >= total
    val remainingTotal: Double get() = maxOf(0.0, total - elapsed)

    /** 지금 구간. 끝났으면 null. */
    val position: Position?
        get() {
            var start = 0.0
            for ((segment, end) in segments) {
                if (end > elapsed) return Position(segment, end - elapsed, end - start)
                start = end
            }
            return null
        }

    /** 위쪽 진행 막대 한 칸: 동작 [index]의 세트를 얼마나 했는지(0 ~ 1). 세트 사이 쉬는 시간은 세지 않는다. */
    fun moveProgress(index: Int): Double {
        var start = 0.0
        var length = 0.0
        var done = 0.0
        for ((segment, end) in segments) {
            if (segment is Segment.Move && segment.index == index) {
                val part = end - start
                length += part
                done += minOf(part, maxOf(0.0, elapsed - start))
            }
            start = end
        }
        return if (length > 0) minOf(1.0, done / length) else 0.0
    }

    fun advance(seconds: Double): SnackRun {
        if (seconds <= 0 || isFinished) return this
        val step = minOf(seconds, total - elapsed)
        return copy(elapsed = elapsed + step, activeSeconds = activeSeconds + step)
    }

    fun skip(): SnackRun {
        val end = segments.firstOrNull { it.second > elapsed }?.second ?: return this
        return copy(elapsed = end)
    }
}
