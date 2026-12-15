package kr.co.dfet.coach.domain

/**
 * 라이브러리 운동팩: 동작 코드 첫 글자(동작 종류)로 묶은 다섯 묶음. iOS `ExercisePack`과 같다.
 * 동작이 늘어도 코드만 맞추면 그 팩에 들어간다(스트레칭 S07~S16 등).
 */
enum class ExercisePack(val title: String, val summary: String, val families: Set<Char>) {
    WAKE_UP("몸 깨우기", "굳은 목·어깨·허리를 1분씩 풀어요", setOf('M')),
    STRETCH("스트레칭", "앉거나 서서 부위별로 천천히 늘려요", setOf('S')),
    LOWER_STRENGTH("하체 근력", "의자·책상·벽을 짚고 다리 힘을 길러요", setOf('L')),
    UPPER_CORE("상체·몸통 근력", "벽·책상을 짚거나 앉아서 팔과 몸통 힘을 길러요", setOf('U', 'C')),
    WALK_BREATH("걷기·호흡", "제자리 걷기로 몸을 데우고 호흡으로 가라앉혀요", setOf('A', 'B'));

    /** 이 팩의 동작(동작 목록 순서). */
    fun exercises(catalog: List<Exercise>): List<Exercise> = catalog.filter { of(it) == this }

    companion object {
        /** 동작이 든 팩. 코드가 없거나 모르는 종류면 null. */
        fun of(exercise: Exercise): ExercisePack? {
            val family = exercise.code?.firstOrNull() ?: return null
            return entries.firstOrNull { family in it.families }
        }
    }
}
