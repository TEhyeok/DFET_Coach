package kr.co.dfet.coach.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 하루 세 번의 스낵 운동 시간대. [key]는 iOS·Firestore와 같은 저장 값이다. */
@Serializable
enum class SnackSlot(val key: String, val label: String) {
    @SerialName("morning") MORNING("morning", "아침"),
    @SerialName("lunch") LUNCH("lunch", "점심"),
    @SerialName("afternoon") AFTERNOON("afternoon", "오후");

    companion object {
        fun fromKey(key: String?): SnackSlot? = entries.firstOrNull { it.key == key }
    }
}

@Serializable
enum class Difficulty(val key: String, val label: String) {
    @SerialName("easy") EASY("easy", "쉬움"),
    @SerialName("normal") NORMAL("normal", "보통"),
    @SerialName("hard") HARD("hard", "어려움"),
}

@Serializable
enum class BodyPart(val label: String) {
    @SerialName("neckShoulder") NECK_SHOULDER("목·어깨"),
    @SerialName("back") BACK("허리·몸통"),
    @SerialName("lowerBody") LOWER_BODY("하체"),
    @SerialName("upperBody") UPPER_BODY("상체"),
    @SerialName("fullBody") FULL_BODY("전신"),
}

/** 학교에서 하기 좋은지 알려 주는 표시. */
@Serializable
enum class ExerciseTag(val label: String) {
    @SerialName("atDesk") AT_DESK("자리에서"),
    @SerialName("quiet") QUIET("조용히"),
    @SerialName("noEquipment") NO_EQUIPMENT("준비물 없음"),
}

/**
 * 운동 하나. 형식은 `contracts/snack/exercise.schema.json`.
 * [videoUrl]은 서버에 둔 영상이 생기면 채운다. 비어 있으면 앱에 넣은 영상([MoveVideo]), 그것도 없으면 사진을 보인다.
 */
@Serializable
data class Exercise(
    val id: String,
    val title: String,
    val durationSeconds: Int,
    val bodyPart: BodyPart,
    val difficulty: Difficulty,
    val equipment: String? = null,
    val tags: List<ExerciseTag> = emptyList(),
    val steps: List<String> = emptyList(),
    val caution: String? = null,
    val videoUrl: String? = null,
    val thumbnailUrl: String? = null,
    /** 프로그램 초안의 동작 번호(M01 등). */
    val code: String? = null,
    /** 난이도 1·2·3단계에서 바꾸는 점(쉬운 것부터). */
    val levels: List<String> = emptyList(),
    /** 운동 목록에서 이 동작 하나만 할 때 세트 수. 없으면 1세트. [durationSeconds]를 세트 수로 나눠 한 세트 시간으로 쓴다. */
    val sets: Int? = null,
    /** 기본 영상([videoUrl], `move-<id>.mp4`)이 보여 주는 단계. null이면 모든 단계. */
    val videoLevels: List<Int>? = null,
    /** 2면 좌우를 따로 한다(한 세트 절반에서 "반대쪽으로 바꿔 주세요."). 없으면 한 번에. */
    val sides: Int? = null,
) {
    /** 기본 영상이 그 단계의 자세인지. 단계를 모르면(null) 맞는다고 본다. */
    fun defaultVideoFits(level: Int?): Boolean = level == null || videoLevels == null || level in videoLevels

    val durationMinutes: Int get() = maxOf(1, Math.round(durationSeconds / 60.0).toInt())

    /** 그 단계(1~3)에서 바꾸는 점. 단계가 없거나 범위 밖이면 null. */
    fun levelText(level: Int?): String? = level?.let { levels.getOrNull(it - 1) }

    /** "3분 · 하체 · 보통 · 의자 필요" */
    val summary: String
        get() = listOfNotNull("${durationMinutes}분", bodyPart.label, difficulty.label, equipment).joinToString(" · ")
}

/** 운동을 마친 뒤 고르는 느낌. 안 골라도 된다. */
enum class Feeling(val key: String, val label: String) {
    EASY("easy", "쉬웠어요"),
    OKAY("okay", "적당해요"),
    HARD("hard", "어려워요"),
}

/** 하루 중 시각(시·분). */
@Serializable
data class ClockTime(val hour: Int, val minute: Int) : Comparable<ClockTime> {
    val minutesOfDay: Int get() = hour * 60 + minute

    /** "12:30" */
    val text: String get() = "%02d:%02d".format(hour, minute)

    override fun compareTo(other: ClockTime): Int = minutesOfDay.compareTo(other.minutesOfDay)
}

/** 스낵 한 번에 하는 동작 묶음. 형식은 `contracts/snack/session.schema.json`. */
@Serializable
data class SnackSession(
    val id: String,
    val title: String,
    val restSeconds: Int,
    val moves: List<Move>,
) {
    /**
     * [level]은 이 스낵에서 하는 난이도 단계(1~3). 없으면 단계를 보여 주지 않는다.
     * [sets]는 세트 수(없으면 1). [seconds]는 한 세트 시간이고, 세트 사이에도 restSeconds만큼 쉰다.
     */
    @Serializable
    data class Move(val exerciseId: String, val seconds: Int, val level: Int? = null, val sets: Int? = null)

    /** 운동 정보를 붙인다. 목록에 없는 운동은 빼고, 남는 동작이 없으면 null. */
    fun routine(exercises: Map<String, Exercise>): Routine? {
        val resolved = moves.mapNotNull { move ->
            exercises[move.exerciseId]?.let { Routine.Move(it, move.seconds, move.level, (move.sets ?: 1).coerceAtLeast(1)) }
        }
        return if (resolved.isEmpty()) null else Routine(id, title, restSeconds, resolved)
    }
}

/** 실제로 할 동작 순서. 시간대 스낵이면 편성의 동작 묶음, 운동 목록에서 열면 운동 하나. */
data class Routine(
    val id: String,
    val title: String,
    val restSeconds: Int,
    val moves: List<Move>,
) {
    /** [seconds]는 한 세트 시간(초), [level]은 난이도 단계(1~3, 운동 목록에서 연 운동 하나는 null), [sets]는 세트 수(1 이상). */
    data class Move(val exercise: Exercise, val seconds: Int, val level: Int? = null, val sets: Int = 1) {
        /** "2단계". 단계가 없으면 운동의 난이도("보통"). */
        val levelLabel: String get() = level?.let { "${it}단계" } ?: exercise.difficulty.label

        /** 그 단계에서 바꾸는 점. */
        val levelText: String? get() = exercise.levelText(level)

        /** "25초 × 2세트" */
        val prescription: String get() = "${seconds}초 × ${sets}세트"
    }

    /** 세트 시간의 합 + 세트·동작 사이 쉬는 시간. */
    val totalSeconds: Int
        get() = moves.sumOf { it.seconds * it.sets } + restSeconds * maxOf(0, moves.sumOf { it.sets } - 1)

    val minutes: Int get() = maxOf(1, Math.round(totalSeconds / 60.0).toInt())

    /** "2분 30초": 반올림하지 않은 전체 시간(플레이어에 보이는 시간과 같다). */
    val durationText: String
        get() {
            val m = totalSeconds / 60
            val s = totalSeconds % 60
            return when {
                s == 0 -> "${m}분"
                m == 0 -> "${s}초"
                else -> "${m}분 ${s}초"
            }
        }

    companion object {
        /** 운동 목록에서 연 운동 하나를 여러 세트로 할 때 세트 사이 쉬는 시간(초). */
        const val SINGLE_REST_SECONDS = 15

        /** 운동 목록에서 연 운동 하나: 그 운동의 시간을 세트 수로 나눠 하고, 세트 사이에 쉰다. [level]은 동작 상세에서 고른 단계. */
        fun single(exercise: Exercise, level: Int? = null): Routine {
            val sets = (exercise.sets ?: 1).coerceAtLeast(1)
            val seconds = Math.round(exercise.durationSeconds.toDouble() / sets).toInt()
            return Routine(
                exercise.id,
                exercise.title,
                if (sets > 1) SINGLE_REST_SECONDS else 0,
                listOf(Move(exercise, seconds, level, sets)),
            )
        }
    }
}

/** 오늘 한 시간대의 편성: 언제, 어떤 스낵. */
data class SlotPlan(val slot: SnackSlot, val time: ClockTime, val routine: Routine)

/**
 * 날짜(yyyy-MM-dd)와 시간대 하나에 대한 실천 기록. Firestore `users/{uid}/snackLogs/{date}_{slot}`.
 * 시간대 기록은 스낵([sessionId])을 남긴다. 운동 목록에서 따로 한 운동은 시간대가 없어 [slot]이 null이고,
 * 운동([exerciseId])을 남기며 앱이 만든 [entryId](UUID)로 저장한다.
 */
data class SnackLog(
    val date: String,
    val slot: SnackSlot?,
    val sessionId: String? = null,
    val exerciseId: String? = null,
    val completed: Boolean,
    val feeling: Feeling? = null,
    val source: Source = Source.TODAY,
    /** 시간대 없는 기록의 문서 ID. */
    val entryId: String? = null,
    /**
     * 시간대 스낵을 그 시간대 알림 시각부터 30분 안에 시작해 끝냈는지([CardUnlock]). 그날 한 번 제시간에 한 시간대는
     * 다시 해도 true로 남는다. 운동 목록 기록과 이 규칙 전에 쌓인 기록은 null.
     */
    val onTime: Boolean? = null,
) {
    /** 이 기록이 동작 카드를 여는지: 마친 기록이고, 늦게 한 시간대 스낵(onTime == false)이 아니면 연다. */
    val opensCards: Boolean get() = completed && onTime != false

    enum class Source(val key: String) {
        NOTIFICATION("notification"),
        TODAY("today"),
        LIBRARY("library");

        companion object {
            fun fromKey(key: String?): Source? = entries.firstOrNull { it.key == key }
        }
    }

    /** 시간대 기록은 `{date}_{slot}`이라 같은 날 같은 시간대를 덮어쓴다. 운동 목록 기록은 [entryId]. */
    val documentId: String? get() = slot?.let { "${date}_${it.key}" } ?: entryId

    companion object {
        fun newEntryId(): String = java.util.UUID.randomUUID().toString()
    }
}
