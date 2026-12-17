package kr.co.dfet.coach.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 동작 영상 이름 규칙과 앱에 넣은 영상(이슈 #218). iOS `MoveVideoTests`와 같다. 파일은 공유 폴더 `contracts/snack/videos/`에 있다. */
class MoveVideoTest {
    /** 앱에 넣은 영상이 있는 동작. 폴더와 `contracts/snack/README.md` 표가 같아야 한다. */
    private val expected = setOf("neck-shoulder-stretch", "shoulder-roll", "ankle-circle", "seated-knee-raise", "chair-squat",
        "seated-back-twist", "seated-cat-cow", "wrist-stretch", "side-stretch", "overhead-reach", "calf-raise", "wall-push-up", "w-raise")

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
    fun levelVideoComesFirstAndTheDefaultOnlyForItsLevels() {
        // 목 옆 늘리기 기본 영상은 1단계 자세(고개만). 2단계(손으로 당기기)는 단계 영상이 없으면 사진.
        val neck = Fixtures.exercises.first { it.id == "neck-shoulder-stretch" }
        assertEquals(listOf(1), neck.videoLevels)
        val bundled = setOf(MoveVideo.fileName(neck.id))
        assertEquals("asset:///move-neck-shoulder-stretch.mp4", MoveVideo.uri(neck, bundled, level = 1))
        assertNull(MoveVideo.uri(neck, bundled, level = 2))
        assertEquals("asset:///move-neck-shoulder-stretch.mp4", MoveVideo.uri(neck, bundled))
        assertNull(MoveVideo.uri(neck.copy(videoUrl = "https://example.com/neck.mp4"), bundled, level = 2))
        val withLevel2 = bundled + MoveVideo.fileName(neck.id, level = 2)
        assertEquals("move-neck-shoulder-stretch-l2.mp4", MoveVideo.fileName(neck.id, level = 2))
        assertEquals("asset:///move-neck-shoulder-stretch-l2.mp4", MoveVideo.uri(neck, withLevel2, level = 2))
        // videoLevels가 없는 동작은 기본 영상이 모든 단계에 맞는다.
        val shoulder = Fixtures.exercises.first { it.id == "shoulder-roll" }
        assertNull(shoulder.videoLevels)
        assertEquals("asset:///move-shoulder-roll.mp4", MoveVideo.uri(shoulder, setOf(MoveVideo.fileName(shoulder.id)), level = 3))
    }

    @Test
    fun hamstringStretchHasOnlyALevel2Video() {
        // S04 영상은 2단계 자세(뒤꿈치만 바닥)라 단계 영상으로만 넣었다(이슈 #250). 1단계는 사진.
        val files = File("../../contracts/snack/videos").listFiles().orEmpty().map { it.name }.toSet()
        val move = Fixtures.exercises.first { it.id == "seated-hamstring-stretch" }
        assertEquals(listOf(1), move.videoLevels)
        assertEquals("asset:///move-seated-hamstring-stretch-l2.mp4", MoveVideo.uri(move, files, level = 2))
        assertNull(MoveVideo.uri(move, files, level = 1))
    }

    @Test
    fun levelVideoFilesBelongToCatalogMovesAndLevels() {
        val files = File("../../contracts/snack/videos").listFiles().orEmpty().map { it.name }
        val byId = Fixtures.exercises.associateBy { it.id }
        files.mapNotNull { Regex("""move-(.+)-l([1-3])\.mp4""").matchEntire(it) }.forEach { m ->
            val move = byId[m.groupValues[1]]
            assertTrue(m.value, move != null && move.levels.size >= m.groupValues[2].toInt())
        }
    }

    @Test
    fun bundledVideosAreTheExpectedCatalogMoves() {
        val files = File("../../contracts/snack/videos").listFiles().orEmpty().map { it.name }
            .filter { it.endsWith(".mp4") && !Regex("""-l[1-3]\.mp4$""").containsMatchIn(it) }.toSet()
        assertEquals(expected.map { MoveVideo.fileName(it) }.toSet(), files)
        val ids = Fixtures.exercises.map { it.id }.toSet()
        assertTrue((expected - ids).toString(), ids.containsAll(expected))
    }
}
