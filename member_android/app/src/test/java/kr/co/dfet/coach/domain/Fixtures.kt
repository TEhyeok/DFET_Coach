package kr.co.dfet.coach.domain

import java.io.File

/** 공유 계약의 운동 예시(`contracts/snack/fixtures/exercises.json`). 단위 테스트는 app/ 폴더에서 돈다. */
object Fixtures {
    val exercises: List<Exercise> by lazy {
        ExerciseCatalog.decode(File("../../contracts/snack/fixtures/exercises.json").readText())
    }
}
