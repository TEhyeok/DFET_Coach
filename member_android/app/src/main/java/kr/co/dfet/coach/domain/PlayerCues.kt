package kr.co.dfet.coach.domain

/**
 * 플레이어 소리·음성 안내(이슈 #236). 영상은 소리 없이 돌고, 신호음과 음성은 앱이 따로 낸다.
 * 화면이 바뀔 때마다 이전 상태와 지금 상태를 견줘 낼 신호음과 음성 파일을 정한다.
 * 화면과 무관한 순수 계산이라 iOS `PlayerCues.swift`와 같은 규칙을 따른다.
 *
 * - 카운트다운: "아침 스낵을 시작하겠습니다."(운동 목록에서 연 동작은 "준비해 주세요.") + 첫 동작 이름
 * - 동작 시작: 시작 신호음 + "시작하세요." + 핵심 한마디(첫 세트만). 쉬지 않고 바로 이어지면 이름도.
 * - 한쪽씩 하는 동작(`sides == 2`): 세트 절반에서 신호음 + "반대쪽으로 바꿔 주세요."
 * - 마지막 3초: 초마다 짧은 신호음. 3초 남을 때 동작이면 "삼 초 남았습니다."(10초 이상 구간만), 쉬는 중이면 "셋, 둘, 하나."
 * - 쉬기: 쉬기 신호음 + "좋습니다. 잠시 쉬세요." + "다음 동작입니다." + 이름(같은 동작 다음 세트면 "한 세트 더 하겠습니다.")
 * - 끝: 완료 신호음 + "수고하셨습니다. 이번 스낵을 모두 마쳤습니다."
 */
object PlayerCues {
    /** 짧은 신호음. 파일은 `contracts/snack/sounds/beep-<이름>.wav`. */
    enum class Beep(val key: String) {
        TICK("tick"), START("start"), SIDE("side"), REST("rest"), DONE("done");

        val fileName: String get() = "beep-$key.wav"

        /** 같은 때 내는 진동(이슈 #238). 화면을 안 봐도 무슨 신호인지 손으로 구분되게 느낌을 나눈다. */
        val haptic: Haptic
            get() = when (this) {
                START -> Haptic.FIRM
                TICK -> Haptic.LIGHT
                SIDE -> Haptic.DOUBLE
                REST -> Haptic.SOFT
                DONE -> Haptic.SUCCESS
            }
    }

    /**
     * 신호마다 다른 진동: 시작은 또렷하게 한 번, 마지막 3초는 가볍게 톡, 반대쪽은 두 번 연달아, 쉬기는 부드럽게 한 번,
     * 끝은 성공 느낌으로 길게.
     */
    enum class Haptic { FIRM, LIGHT, DOUBLE, SOFT, SUCCESS }

    /** 한 번에 낼 소리. 음성은 차례로 이어 튼다. [timed]면 앞 음성이 아직 나오고 있을 때 음성을 틀지 않는다. */
    data class Cue(val beep: Beep? = null, val voice: List<String> = emptyList(), val timed: Boolean = false)

    enum class Stage { IDLE, COUNTDOWN, RUNNING, DONE }

    /** 견줄 상태: 플레이어 단계와 지금 구간. */
    data class Snapshot(val stage: Stage, val position: SnackRun.Position? = null)

    /** 마지막 3초 음성("삼 초 남았습니다.")을 넣는 가장 짧은 동작 구간(초). */
    const val LAST_SECONDS_VOICE_MIN_LENGTH = 10.0

    fun commonFile(name: String) = "common-$name.mp3"
    fun nameFile(exerciseId: String) = "move-$exerciseId-name.mp3"
    fun cueFile(exerciseId: String) = "move-$exerciseId-cue.mp3"

    /** 음성 파일 전부(공통 12 + 동작마다 이름·핵심 한마디). 앱에 넣을 파일 목록과 견줄 때 쓴다. */
    fun voiceFiles(catalog: List<Exercise>): List<String> =
        listOf(
            "snack-morning", "snack-lunch", "snack-afternoon", "ready", "countdown", "start", "switch-side",
            "last-3s", "rest", "next-move", "next-set", "done",
        ).map(::commonFile) + catalog.flatMap { listOf(nameFile(it.id), cueFile(it.id)) }

    /** [old]에서 [new]로 바뀔 때 낼 소리. 낼 것이 없으면 null. */
    fun cue(old: Snapshot, new: Snapshot, routine: Routine, slot: SnackSlot?): Cue? {
        val moves = routine.moves
        fun id(index: Int): String? = moves.getOrNull(index)?.exercise?.id

        if (new.stage == Stage.COUNTDOWN && old.stage != Stage.COUNTDOWN) {
            val opening = slot?.let { commonFile("snack-${it.key}") } ?: commonFile("ready")
            return Cue(voice = listOfNotNull(opening, id(0)?.let(::nameFile)))
        }
        if (new.stage == Stage.DONE && old.stage != Stage.DONE) {
            return Cue(Beep.DONE, listOf(commonFile("done")))
        }
        val position = new.position
        if (new.stage != Stage.RUNNING || position == null) return null
        val previous = if (old.stage == Stage.RUNNING) old.position else null

        if (old.stage == Stage.COUNTDOWN || previous?.segment != position.segment) {
            return when (val segment = position.segment) {
                is SnackRun.Segment.Move -> {
                    val voice = mutableListOf(commonFile("start"))
                    // 쉬는 시간 없이 바로 다음 동작으로 넘어오면 이름을 아직 말하지 않았다.
                    val before = previous?.segment
                    if (before is SnackRun.Segment.Move && before.index != segment.index) id(segment.index)?.let { voice += nameFile(it) }
                    if (segment.set == 1) id(segment.index)?.let { voice += cueFile(it) }
                    Cue(Beep.START, voice)
                }
                is SnackRun.Segment.Rest -> {
                    val voice = mutableListOf(commonFile("rest"))
                    if (segment.set > 1) {
                        voice += commonFile("next-set")
                    } else {
                        voice += commonFile("next-move")
                        id(segment.next)?.let { voice += nameFile(it) }
                    }
                    Cue(Beep.REST, voice)
                }
            }
        }

        previous ?: return null
        val seconds = position.secondsLeft
        if (seconds != previous.secondsLeft && seconds in 1..3) {
            val voice = when {
                seconds != 3 -> emptyList()
                position.segment is SnackRun.Segment.Rest -> listOf(commonFile("countdown"))
                position.length >= LAST_SECONDS_VOICE_MIN_LENGTH -> listOf(commonFile("last-3s"))
                else -> emptyList()
            }
            return Cue(Beep.TICK, voice, timed = true)
        }
        val segment = position.segment
        if (segment is SnackRun.Segment.Move && moves.getOrNull(segment.index)?.exercise?.sides == 2 &&
            previous.progress < 0.5 && position.progress >= 0.5
        ) {
            return Cue(Beep.SIDE, listOf(commonFile("switch-side")), timed = true)
        }
        return null
    }
}

/** 내 정보의 소리·음성 안내·진동 설정. 이 휴대폰에만 둔다. 처음에는 모두 켜져 있다. iOS `CueSettings`와 같다. */
data class CueSettings(val sound: Boolean = true, val voice: Boolean = true, val vibration: Boolean = true) {
    /** 내 정보 줄 오른쪽에 쓰는 짧은 상태: "모두 켬", "모두 끔", 또는 켠 것만("소리·진동"). */
    val summary: String
        get() {
            val on = listOfNotNull("소리".takeIf { sound }, "음성".takeIf { voice }, "진동".takeIf { vibration })
            return when (on.size) {
                3 -> "모두 켬"
                0 -> "모두 끔"
                else -> on.joinToString("·")
            }
        }
}
