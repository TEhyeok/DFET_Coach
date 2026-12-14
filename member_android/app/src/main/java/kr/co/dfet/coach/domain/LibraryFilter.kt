package kr.co.dfet.coach.domain

/** 운동 목록의 '시간' 거르기. */
enum class DurationRange(val label: String) {
    UP_TO_2("2분 이하"),
    FROM_3_TO_4("3~4분"),
    FROM_5("5분 이상");

    fun contains(minutes: Int): Boolean = when (this) {
        UP_TO_2 -> minutes <= 2
        FROM_3_TO_4 -> minutes in 3..4
        FROM_5 -> minutes >= 5
    }
}

/** 운동 목록의 찾는 길: 부위별, 상황별, 시간별. 한 번에 하나만 고른다. */
enum class LibraryTab(val label: String, val shortLabel: String) {
    BODY_PART("부위별", "부위"),
    SITUATION("상황별", "상황"),
    DURATION("시간별", "시간");

    /** 홈 즐겨찾기를 이 기준으로 줄 세운다. 같으면 이름순. */
    fun sorted(exercises: List<Exercise>): List<Exercise> {
        fun key(e: Exercise): Int = when (this) {
            BODY_PART -> e.bodyPart.ordinal
            SITUATION -> e.tags.minOfOrNull { it.ordinal } ?: ExerciseTag.entries.size
            DURATION -> e.durationSeconds
        }
        return exercises.sortedWith(compareBy<Exercise>({ key(it) }, { it.title }))
    }
}

/** 운동 목록 거르기. iOS `LibraryFilter.swift`와 같은 규칙이다. 조건은 모두 AND. */
data class LibraryFilter(
    val query: String = "",
    val bodyPart: BodyPart? = null,
    val duration: DurationRange? = null,
    val tag: ExerciseTag? = null,
    val favoritesOnly: Boolean = false,
) {
    fun apply(exercises: List<Exercise>, favorites: Set<String>): List<Exercise> {
        val q = query.trim()
        return exercises.filter { e ->
            (q.isEmpty() || e.title.contains(q, ignoreCase = true)) &&
                (bodyPart == null || e.bodyPart == bodyPart) &&
                (duration?.contains(e.durationMinutes) ?: true) &&
                (tag?.let { it in e.tags } ?: true) &&
                (!favoritesOnly || e.id in favorites)
        }
    }

    /** 찾는 길(탭)을 바꿀 때: 고른 칩만 지우고 검색어와 즐겨찾기는 둔다. */
    fun withoutChips(): LibraryFilter = LibraryFilter(query = query, favoritesOnly = favoritesOnly)
}
