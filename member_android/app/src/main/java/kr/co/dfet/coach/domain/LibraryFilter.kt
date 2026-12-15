package kr.co.dfet.coach.domain

/** 운동 목록의 '시간' 거르기. */
enum class DurationRange(val label: String) {
    UP_TO_1("1분"),
    TWO("2분"),
    FROM_3("3분 이상");

    fun contains(minutes: Int): Boolean = when (this) {
        UP_TO_1 -> minutes <= 1
        TWO -> minutes == 2
        FROM_3 -> minutes >= 3
    }
}

/** 운동 목록의 찾는 길: 부위별, 상황별, 시간별. 한 번에 하나만 고른다. */
enum class LibraryTab(val label: String) {
    BODY_PART("부위별"),
    SITUATION("상황별"),
    DURATION("시간별"),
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

    /** 검색어를 넣었거나 즐겨찾기만 볼 때. 이때는 운동팩을 숨기고 목록만 보여 준다. */
    val isSearching: Boolean get() = query.isNotBlank() || favoritesOnly

    /** 무엇이든 거르고 있을 때(목록 제목이 '전체 동작'이 아니라 '찾은 동작'). */
    val isActive: Boolean get() = isSearching || bodyPart != null || duration != null || tag != null
}

/** 전체 동작 목록의 첫 글자 머리글(ㄱ~ㅎ). iOS `LibraryIndex`와 같다. */
object LibraryIndex {
    data class Section(val initial: String, val exercises: List<Exercise>)

    /** 첫 소리 19개를 머리글 14개로: 된소리는 예사소리에 묶는다(ㄲ → ㄱ). */
    private val INITIALS = listOf("ㄱ", "ㄱ", "ㄴ", "ㄷ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅂ", "ㅅ", "ㅅ", "ㅇ", "ㅈ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ")

    /** 한글로 시작하지 않는 이름의 머리글. 목록 맨 끝에 둔다. */
    const val OTHER = "#"

    fun initial(title: String): String {
        val first = title.firstOrNull() ?: return OTHER
        if (first !in '\uAC00'..'\uD7A3') return OTHER
        return INITIALS[(first - '\uAC00') / 588]
    }

    /** 이름 가나다순으로 늘어놓고 머리글마다 묶는다. 한글이 아닌 이름은 맨 끝 '#'. */
    fun sections(exercises: List<Exercise>): List<Section> =
        exercises
            .sortedWith(compareBy<Exercise> { initial(it.title) == OTHER }.thenBy { it.title })
            .groupBy { initial(it.title) }
            .map { (initial, list) -> Section(initial, list) }
}
