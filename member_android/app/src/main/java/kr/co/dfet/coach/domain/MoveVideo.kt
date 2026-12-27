package kr.co.dfet.coach.domain

/**
 * 앱에 넣은 동작 영상(이슈 #218). 파일은 `contracts/snack/videos/move-<운동 ID>.mp4`이고 assets 맨 위에 들어간다.
 * iOS `DFVideo`와 같은 이름 규칙이다.
 */
object MoveVideo {
    /** 동작 영상 파일 이름(16:9, 소리 없음). 단계를 주면 그 단계만의 영상 `move-<id>-l<단계>.mp4`. */
    fun fileName(exerciseId: String, level: Int? = null) =
        if (level == null) "move-$exerciseId.mp4" else "move-$exerciseId-l$level.mp4"

    /**
     * 그 운동·단계의 영상 주소. 그 단계만의 영상이 [bundled]에 있으면 그것. 없으면 기본 영상(서버 주소 [Exercise.videoUrl],
     * 그다음 앱에 넣은 영상)을 쓰는데, 기본 영상이 그 단계의 자세일 때만([Exercise.defaultVideoFits]).
     * 아니면 null이고 화면은 사진을 보인다.
     */
    fun uri(exercise: Exercise, bundled: Set<String>, level: Int? = null): String? {
        if (level != null) fileName(exercise.id, level).takeIf { it in bundled }?.let { return "asset:///$it" }
        if (!exercise.defaultVideoFits(level)) return null
        return exercise.videoUrl ?: fileName(exercise.id).takeIf { it in bundled }?.let { "asset:///$it" }
    }
}
