package kr.co.dfet.coach.app

import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.SnackRepository
import java.time.Instant

/** 의존성을 한곳에서 만든다. PR 4에서 Firestore 저장소로 바꾼다. */
class AppContainer(
    val snackRepository: SnackRepository,
    val clock: () -> Instant = Instant::now,
) {
    companion object {
        val preview = AppContainer(PreviewSnackRepository())
    }
}
