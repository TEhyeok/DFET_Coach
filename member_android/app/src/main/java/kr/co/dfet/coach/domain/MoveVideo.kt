package kr.co.dfet.coach.domain

/**
 * 앱에 넣은 동작 영상(이슈 #218). 파일은 `contracts/snack/videos/move-<운동 ID>.mp4`이고 assets 맨 위에 들어간다.
 * iOS `DFVideo`와 같은 이름 규칙이다.
 */
object MoveVideo {
    /** 동작 영상 파일 이름(16:9, 소리 없음). */
    fun fileName(exerciseId: String) = "move-$exerciseId.mp4"

    /**
     * 그 운동의 영상 주소: 서버 주소([Exercise.videoUrl])가 있으면 그것, 없으면 앱에 넣은 영상([bundled]에 이름이 있을 때).
     * 둘 다 없으면 null이고 화면은 사진을 보인다.
     */
    fun uri(exercise: Exercise, bundled: Set<String>): String? =
        exercise.videoUrl ?: fileName(exercise.id).takeIf { it in bundled }?.let { "asset:///$it" }
}
