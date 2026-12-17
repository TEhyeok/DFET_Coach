package kr.co.dfet.coach.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kr.co.dfet.coach.domain.PlayerCues.Beep
import kr.co.dfet.coach.domain.PlayerCues.Cue
import kr.co.dfet.coach.domain.PlayerCues.Snapshot
import kr.co.dfet.coach.domain.PlayerCues.Stage
import kr.co.dfet.coach.domain.SnackRun.Position
import kr.co.dfet.coach.domain.SnackRun.Segment

/** 플레이어 소리·음성 안내(이슈 #236). iOS `PlayerCuesTests`와 같은 경우를 검사한다. */
class PlayerCuesTest {
    private fun exercise(id: String, sides: Int? = null) =
        Exercise(id, id, 60, BodyPart.NECK_SHOULDER, Difficulty.EASY, sides = sides)

    /** 목(좌우 따로 40초) → 쉬기 10초 → 어깨(30초). */
    private val routine = Routine(
        "w01-morning", "몸 깨우기", 10,
        listOf(Routine.Move(exercise("neck", sides = 2), 40, 1), Routine.Move(exercise("roll"), 30, 1)),
    )

    private fun running(segment: Segment, remaining: Double, length: Double) =
        Snapshot(Stage.RUNNING, Position(segment, remaining, length))

    private fun cue(old: Snapshot, new: Snapshot, routine: Routine = this.routine, slot: SnackSlot? = SnackSlot.MORNING) =
        PlayerCues.cue(old, new, routine, slot)

    @Test
    fun countdownOpensTheSnackAndNamesTheFirstMove() {
        assertEquals(
            Cue(voice = listOf("common-snack-morning.mp3", "move-neck-name.mp3")),
            cue(Snapshot(Stage.IDLE), Snapshot(Stage.COUNTDOWN)),
        )
        // 운동 목록에서 연 동작은 "준비하세요."
        assertEquals(
            Cue(voice = listOf("common-ready.mp3", "move-neck-name.mp3")),
            cue(Snapshot(Stage.IDLE), Snapshot(Stage.COUNTDOWN), slot = null),
        )
    }

    @Test
    fun moveStartSaysStartAndTheKeyCue() {
        assertEquals(
            Cue(Beep.START, listOf("common-start.mp3", "move-neck-cue.mp3")),
            cue(Snapshot(Stage.COUNTDOWN), running(Segment.Move(0), 40.0, 40.0)),
        )
        assertEquals(
            Cue(Beep.START, listOf("common-start.mp3", "move-roll-cue.mp3")),
            cue(running(Segment.Rest(1), 0.05, 10.0), running(Segment.Move(1), 29.95, 30.0)),
        )
    }

    @Test
    fun oneSidedMoveSwitchesSidesAtHalf() {
        assertEquals(
            Cue(Beep.SIDE, listOf("common-switch-side.mp3"), timed = true),
            cue(running(Segment.Move(0), 20.05, 40.0), running(Segment.Move(0), 19.95, 40.0)),
        )
        // 한 번에 하는 동작은 반대쪽 안내가 없다.
        assertNull(cue(running(Segment.Move(1), 15.05, 30.0), running(Segment.Move(1), 14.95, 30.0)))
    }

    @Test
    fun lastThreeSecondsTickAndSpeakOnce() {
        assertEquals(
            Cue(Beep.TICK, listOf("common-last-3s.mp3"), timed = true),
            cue(running(Segment.Move(0), 3.05, 40.0), running(Segment.Move(0), 2.95, 40.0)),
        )
        assertEquals(
            Cue(Beep.TICK, emptyList(), timed = true),
            cue(running(Segment.Move(0), 2.05, 40.0), running(Segment.Move(0), 1.95, 40.0)),
        )
        // 쉬는 중 3초 전에는 "셋, 둘, 하나."
        assertEquals(
            Cue(Beep.TICK, listOf("common-countdown.mp3"), timed = true),
            cue(running(Segment.Rest(1), 3.05, 10.0), running(Segment.Rest(1), 2.95, 10.0)),
        )
        // 10초보다 짧은 동작 구간은 신호음만.
        val short = Routine("r", "t", 0, listOf(Routine.Move(exercise("roll"), 8)))
        assertEquals(
            Cue(Beep.TICK, emptyList(), timed = true),
            cue(running(Segment.Move(0), 3.05, 8.0), running(Segment.Move(0), 2.95, 8.0), short),
        )
        // 초가 바뀌지 않으면 아무것도 내지 않는다.
        assertNull(cue(running(Segment.Move(0), 2.9, 40.0), running(Segment.Move(0), 2.8, 40.0)))
    }

    @Test
    fun restNamesTheNextMoveOrTheNextSet() {
        assertEquals(
            Cue(Beep.REST, listOf("common-rest.mp3", "common-next-move.mp3", "move-roll-name.mp3")),
            cue(running(Segment.Move(0), 0.05, 40.0), running(Segment.Rest(1), 9.95, 10.0)),
        )
        val sets = Routine("r", "t", 15, listOf(Routine.Move(exercise("squat"), 30, sets = 2)))
        assertEquals(
            Cue(Beep.REST, listOf("common-rest.mp3", "common-next-set.mp3")),
            cue(running(Segment.Move(0), 0.05, 30.0), running(Segment.Rest(0, set = 2), 14.95, 15.0), sets),
        )
        // 둘째 세트는 핵심 한마디를 되풀이하지 않는다.
        assertEquals(
            Cue(Beep.START, listOf("common-start.mp3")),
            cue(running(Segment.Rest(0, set = 2), 0.05, 15.0), running(Segment.Move(0, set = 2), 29.95, 30.0), sets),
        )
    }

    @Test
    fun withoutRestTheNextMoveIsNamedAtItsStart() {
        val noRest = routine.copy(restSeconds = 0)
        assertEquals(
            Cue(Beep.START, listOf("common-start.mp3", "move-roll-name.mp3", "move-roll-cue.mp3")),
            cue(running(Segment.Move(0), 0.05, 40.0), running(Segment.Move(1), 29.95, 30.0), noRest),
        )
    }

    @Test
    fun doneSaysWellDone() {
        assertEquals(
            Cue(Beep.DONE, listOf("common-done.mp3")),
            cue(running(Segment.Move(1), 0.05, 30.0), Snapshot(Stage.DONE)),
        )
        assertNull(cue(Snapshot(Stage.DONE), Snapshot(Stage.DONE)))
    }

    @Test
    fun beepFilesAreBundledAndVoiceFilesBelongToTheScript() {
        val sounds = File("../../contracts/snack/sounds").listFiles().orEmpty().map { it.name }.toSet()
        assertEquals(Beep.entries.map { it.fileName }.toSet(), sounds)
        // 음성 파일은 목소리가 정해지면 넣는다. 넣은 파일은 모두 대본(공통 12 + 동작마다 이름·핵심 한마디)에 있어야 한다.
        val expected = PlayerCues.voiceFiles(Fixtures.exercises).toSet()
        assertEquals(12 + Fixtures.exercises.size * 2, expected.size)
        val voice = File("../../contracts/snack/voice").listFiles().orEmpty().map { it.name }.filter { it.endsWith(".mp3") }
        assertTrue((voice - expected).toString(), expected.containsAll(voice))
    }

    @Test
    fun sidesFlagMarksMovesDoneOneSideAtATime() {
        val sided = Fixtures.exercises.filter { it.sides == 2 }.mapNotNull { it.code }.toSet()
        assertEquals(
            setOf("M01", "M04", "M07", "S01", "S02", "S03", "S04", "S05", "S06", "S08", "S09", "S13", "S14", "S15", "L05", "L07"),
            sided,
        )
    }

    @Test
    fun settingsSummary() {
        assertEquals("모두 켬", CueSettings().summary)
        assertEquals("모두 끔", CueSettings(false, false, false).summary)
        assertEquals("소리·진동", CueSettings(voice = false).summary)
    }

    @Test
    fun eachBeepHasItsOwnVibration() {
        assertEquals(
            mapOf(
                Beep.START to PlayerCues.Haptic.FIRM,
                Beep.TICK to PlayerCues.Haptic.LIGHT,
                Beep.SIDE to PlayerCues.Haptic.DOUBLE,
                Beep.REST to PlayerCues.Haptic.SOFT,
                Beep.DONE to PlayerCues.Haptic.SUCCESS,
            ),
            Beep.entries.associateWith { it.haptic },
        )
    }
}
