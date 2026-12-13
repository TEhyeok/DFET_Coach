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

/** 운동 목록 거르기. iOS `LibraryFilter.swift`와 같은 규칙이다. 조건은 모두 AND. */
data class LibraryFilter(
    val query: String = "",
    val bodyPart: BodyPart? = null,
    val duration: DurationRange? = null,
    val difficulty: Difficulty? = null,
    val tag: ExerciseTag? = null,
    val favoritesOnly: Boolean = false,
) {
    val isEmpty: Boolean get() = this == LibraryFilter()

    fun apply(exercises: List<Exercise>, favorites: Set<String>): List<Exercise> {
        val q = query.trim()
        return exercises.filter { e ->
            (q.isEmpty() || e.title.contains(q, ignoreCase = true)) &&
                (bodyPart == null || e.bodyPart == bodyPart) &&
                (duration?.contains(e.durationMinutes) ?: true) &&
                (difficulty == null || e.difficulty == difficulty) &&
                (tag?.let { it in e.tags } ?: true) &&
                (!favoritesOnly || e.id in favorites)
        }
    }
}
