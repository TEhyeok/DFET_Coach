package kr.co.dfet.coach.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 동작 영상 이름 규칙과 앱에 넣은 영상(이슈 #218). iOS `MoveVideoTests`와 같다. 파일은 공유 폴더 `contracts/snack/videos/`에 있다. */
class MoveVideoTest {
    /** 앱에 넣은 영상이 있는 동작. 폴더와 `contracts/snack/README.md` 표가 같아야 한다. */
    private val expected = setOf("neck-shoulder-stretch", "shoulder-roll", "ankle-circle", "seated-knee-raise", "chair-squat")

    @Test
    fun fileNameFollowsTheExerciseId() {
        assertEquals("move-chair-squat.mp4", MoveVideo.fileName("chair-squat"))
    }

    @Test
    fun serverVideoComesFirstThenTheBundledFile() {
        val id = expected.sorted().first()
        val move = Fixtures.exercises.first { it.id == id }
        val bundled = setOf(MoveVideo.fileName(id))
        assertEquals("asset:///move-$id.mp4", MoveVideo.uri(move, bundled))
        assertEquals("https://example.com/$id.mp4", MoveVideo.uri(move.copy(videoUrl = "https://example.com/$id.mp4"), bundled))
        assertNull(MoveVideo.uri(move, emptySet()))
    }

    @Test
    fun bundledVideosAreTheExpectedCatalogMoves() {
        val files = File("../../contracts/snack/videos").listFiles().orEmpty().map { it.name }.filter { it.endsWith(".mp4") }.toSet()
        assertEquals(expected.map(MoveVideo::fileName).toSet(), files)
        val ids = Fixtures.exercises.map { it.id }.toSet()
        assertTrue((expected - ids).toString(), ids.containsAll(expected))
    }
}
