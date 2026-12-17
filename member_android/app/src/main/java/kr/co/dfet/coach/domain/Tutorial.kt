package kr.co.dfet.coach.domain

/**
 * 처음 들어온 회원에게 한 번 보여 주는 기능 안내(이슈 #248). 화면을 어둡게 하고 한 곳만 비춘 뒤,
 * 그곳을 눌러야 다음 단계로 간다. 컬렉션 단계만 가운데 카드(뒷면 카드를 눌러 뒤집기)다. iOS `TutorialStep`과 같다.
 */
enum class TutorialStep(val target: Target?, val title: String, val hint: String) {
    SNACK(Target.SNACK_CARDS, "하루 세 번, 스낵 카드", "카드를 눌러 보세요"),
    LIBRARY(Target.LIBRARY_TAB, "모은 카드는 라이브러리에", "라이브러리를 눌러 보세요"),
    COLLECTION(null, "다 모으면 이렇게 채워져요", "카드를 눌러 뒤집어 보세요"),
    ANALYSIS(Target.ANALYSIS_TAB, "분석에서 한 주를 한눈에", "분석을 눌러 보세요"),
    ME(Target.ME_BUTTON, "알림 시간은 내 정보에서", "눌러서 안내 마치기");

    /** 비출 곳. 컬렉션 맛보기는 비추지 않고 가운데 카드로 보인다. */
    enum class Target { SNACK_CARDS, LIBRARY_TAB, ANALYSIS_TAB, ME_BUTTON }

    /** 안내 글. 팩·카드 수는 번들 동작 목록에서 센다. */
    fun body(packs: Int, cards: Int): String = when (this) {
        SNACK -> "알림이 오면 이 카드로 2~3분 움직여요. 알림 시각 30분 안에 시작해 끝까지 하면 동작 카드가 열려요."
        LIBRARY -> "연 카드는 운동팩에 모이고, 모은 동작은 언제든 다시 해 볼 수 있어요."
        COLLECTION -> "운동팩 ${packs}개, 카드 ${cards}장. 어떤 동작인지는 직접 해야 보여요."
        ANALYSIS -> "이번 주 몇 번 했는지, 몸 어디를 많이 썼는지 보여 줘요."
        ME -> "아침·점심·오후 알림 시각을 수업 시간에 맞게 바꿀 수 있어요."
    }

    val next: TutorialStep? get() = entries.getOrNull(ordinal + 1)
}

/** 안내를 본 적 있는지(기기에만). 앱에서는 SharedPreferences, 테스트에서는 메모리. */
interface TutorialStore {
    val done: Boolean
    fun markDone()
}

class InMemoryTutorialStore(override var done: Boolean = false) : TutorialStore {
    override fun markDone() {
        done = true
    }
}

/** 컬렉션 맛보기에 쓰는 수. iOS `TutorialCollection`과 같다. */
object TutorialCollection {
    /** 운동팩 수와 팩에 드는 카드 수. */
    fun size(catalog: List<Exercise>): Pair<Int, Int> =
        ExercisePack.entries.size to catalog.count { ExercisePack.of(it) != null }

    /** 맛보기 카드 6장: 팩마다 첫 동작, 모자라면 앞에서부터 채운다. 사진은 흐리게 가려 어떤 동작인지 안 보인다. */
    fun teaserIds(catalog: List<Exercise>, count: Int = 6): List<String> {
        val ids = ExercisePack.entries.mapNotNull { it.exercises(catalog).firstOrNull()?.id }.toMutableList()
        for (exercise in catalog) {
            if (ids.size >= count) break
            if (exercise.id !in ids && ExercisePack.of(exercise) != null) ids += exercise.id
        }
        return ids.take(count)
    }
}
