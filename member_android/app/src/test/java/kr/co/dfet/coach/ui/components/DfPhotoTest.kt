package kr.co.dfet.coach.ui.components

import java.io.File
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 사진 이름 규칙(iOS `DFPhoto`와 같다). 사진 파일은 공유 폴더 `contracts/snack/photos/`에 있다. */
class DfPhotoTest {
    @Test
    fun everyBundledExerciseHasAPhoto() {
        Fixtures.exercises.forEach { exercise ->
            assertTrue(exercise.id, File("../../contracts/snack/photos/${DfPhoto.move(exercise.id)}").isFile)
        }
    }

    @Test
    fun homePhotoFollowsTimeOfDay() {
        assertEquals("hero-home-morning.jpg", DfPhoto.home(ClockTime(6, 0)))
        assertEquals("hero-home-morning.jpg", DfPhoto.home(ClockTime(10, 59)))
        assertEquals("hero-home-lunch.jpg", DfPhoto.home(ClockTime(11, 0)))
        assertEquals("hero-home-lunch.jpg", DfPhoto.home(ClockTime(14, 59)))
        assertEquals("hero-home-afternoon.jpg", DfPhoto.home(ClockTime(15, 0)))
    }
}
