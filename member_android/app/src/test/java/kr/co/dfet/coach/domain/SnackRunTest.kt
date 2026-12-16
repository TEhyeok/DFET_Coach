package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** iOS `SnackRunTests`와 같은 경우를 검사한다. 동작 40초 × 3, 쉬기 10초. */
class SnackRunTest {
    private val start = SnackRun(listOf(40, 40, 40), 10)

    @Test
    fun timelineAlternatesMovesAndRests() {
        assertEquals(
            listOf(
                SnackRun.Segment.Move(0) to 40.0, SnackRun.Segment.Rest(1) to 50.0, SnackRun.Segment.Move(1) to 90.0,
                SnackRun.Segment.Rest(2) to 100.0, SnackRun.Segment.Move(2) to 140.0,
            ),
            start.segments,
        )
        assertEquals(140.0, start.total, 0.0)
        assertEquals(SnackRun.Position(SnackRun.Segment.Move(0), 40.0, 40.0), start.position)
        assertEquals(40, start.position?.secondsLeft)
    }

    @Test
    fun movesOnByItselfWhenASegmentEnds() {
        val run = start.advance(14.5)
        assertEquals(26, run.position?.secondsLeft)
        val rest = run.advance(25.5)
        assertEquals(SnackRun.Segment.Rest(1), rest.position?.segment)
        assertEquals(10, rest.position?.secondsLeft)
        assertEquals(1.0, rest.moveProgress(0), 0.0)
        assertEquals(0.0, rest.moveProgress(1), 0.0)
        assertEquals(SnackRun.Segment.Move(1), rest.advance(10.0).position?.segment)
    }

    @Test
    fun skipJumpsToTheNextSegmentWithoutCountingTheSkippedTime() {
        val run = start.advance(5.0).skip()
        assertEquals(SnackRun.Segment.Rest(1), run.position?.segment)
        assertEquals(5.0, run.activeSeconds, 0.0)
        assertEquals(100.0, run.remainingTotal, 0.0)
    }

    @Test
    fun finishesAtTheEndAndStopsCounting() {
        val run = start.advance(200.0)
        assertTrue(run.isFinished)
        assertNull(run.position)
        assertEquals(140.0, run.activeSeconds, 0.0)
        val skippedToEnd = start.skip().skip().skip().skip().skip()
        assertTrue(skippedToEnd.isFinished)
        assertEquals(skippedToEnd, skippedToEnd.skip())
    }

    @Test
    fun setsRepeatAMoveWithRestBetweenSets() {
        // 동작 0은 20초 × 2세트, 동작 1은 30초 × 1세트, 쉬기 10초. iOS SnackRunTests와 같다.
        val run = SnackRun(listOf(20, 30), 10, moveSets = listOf(2))
        assertEquals(
            listOf(
                SnackRun.Segment.Move(0, 1) to 20.0, SnackRun.Segment.Rest(0, 2) to 30.0, SnackRun.Segment.Move(0, 2) to 50.0,
                SnackRun.Segment.Rest(1, 1) to 60.0, SnackRun.Segment.Move(1, 1) to 90.0,
            ),
            run.segments,
        )
        assertEquals(2, run.sets(0))
        assertEquals(1, run.sets(1))
        // 진행 막대는 세트 시간만 센다: 1세트를 다 하고 쉬는 중이면 절반.
        assertEquals(0.5, run.advance(25.0).moveProgress(0), 0.0)
        assertEquals(0.75, run.advance(40.0).moveProgress(0), 0.0)
        assertEquals(1.0, run.advance(50.0).moveProgress(0), 0.0)
        assertEquals(SnackRun.Segment.Move(0, 2), run.advance(30.0).position?.segment)
    }

    @Test
    fun noRestMeansMovesFollowEachOther() {
        val run = SnackRun(listOf(30, 30), 0)
        assertEquals(listOf(SnackRun.Segment.Move(0) to 30.0, SnackRun.Segment.Move(1) to 60.0), run.segments)
        assertFalse(run.advance(30.0).isFinished)
        assertEquals(0.5, run.advance(15.0).moveProgress(0), 0.0)
    }
}
