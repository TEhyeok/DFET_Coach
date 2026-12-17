package kr.co.dfet.coach.domain

import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToLong

/** 사용 기록 한 줄(이슈 #226). 서울 DB `activityEvents`, 형식은 `contracts/snack/activity.schema.json`. iOS `ActivityEvent`와 같다. */
data class ActivityEvent(
    val kind: Kind,
    val screen: Screen? = null,
    /** 스낵: 시간대 스낵이면 시간대(`morning`), 운동 하나면 운동 ID. */
    val targetId: String? = null,
    /** 앞에 있던 초(session_end), 플레이어에 있던 초(snack_complete, snack_quit). */
    val seconds: Long? = null,
) {
    enum class Kind(val key: String) {
        LOGIN("login"),
        SESSION_START("session_start"),
        SESSION_END("session_end"),
        SCREEN_VIEW("screen_view"),
        SNACK_START("snack_start"),
        SNACK_COMPLETE("snack_complete"),
        SNACK_QUIT("snack_quit"),
    }

    /** 탭과 내 정보. */
    enum class Screen(val key: String) { HOME("home"), LIBRARY("library"), ANALYSIS("analysis"), ME("me") }

    /** 문서 필드. 서버 시각 `at`은 저장소가 붙인다. */
    fun fields(uid: String, day: String, appVersion: String, sessionId: String): Map<String, Any> = buildMap {
        put("uid", uid)
        put("type", kind.key)
        put("day", day)
        put("platform", "android")
        put("appVersion", appVersion)
        put("sessionId", sessionId)
        screen?.let { put("screen", it.key) }
        targetId?.let { put("targetId", it.take(64)) }
        seconds?.let { put("seconds", it.coerceIn(0, MAX_SECONDS)) }
    }

    companion object {
        const val MAX_SECONDS = 86_400L

        fun secondsBetween(from: Instant, to: Instant): Long = (Duration.between(from, to).toMillis() / 1000.0).roundToLong()
    }
}

/**
 * 사용 기록을 남긴다. 로그인하지 않았으면 남기지 않는다. 쓰기는 기다리지 않는다(실패해도 앱 동작은 그대로).
 * - 앱을 앞으로 가져오면 새 [sessionId]로 session_start, 뒤로 보내면 앞에 있던 초로 session_end.
 * - 로그인하면 login, 그 앱 사용에서 session_start를 아직 못 남겼으면(로그인 전에 열었으면) 이어서 남긴다.
 * 메인 스레드에서 부른다. iOS `ActivityLog`와 같다.
 */
class ActivityLog(
    private val currentUid: () -> String?,
    private val appVersion: String,
    private val now: () -> Instant = Instant::now,
    private val write: (Map<String, Any>) -> Unit,
) {
    var sessionId: String = UUID.randomUUID().toString()
        private set
    private var foregroundAt: Instant? = null
    private var sessionStartRecorded = false

    fun record(event: ActivityEvent) {
        val uid = currentUid() ?: return
        if (event.kind == ActivityEvent.Kind.SESSION_START) sessionStartRecorded = true
        write(event.fields(uid, DayKey.of(now()), appVersion, sessionId))
    }

    fun enterForeground() {
        if (foregroundAt != null) return
        sessionId = UUID.randomUUID().toString()
        foregroundAt = now()
        sessionStartRecorded = false
        record(ActivityEvent(ActivityEvent.Kind.SESSION_START))
    }

    fun enterBackground() {
        val started = foregroundAt ?: return
        foregroundAt = null
        record(ActivityEvent(ActivityEvent.Kind.SESSION_END, seconds = ActivityEvent.secondsBetween(started, now())))
    }

    fun signedIn() {
        record(ActivityEvent(ActivityEvent.Kind.LOGIN))
        if (foregroundAt != null && !sessionStartRecorded) record(ActivityEvent(ActivityEvent.Kind.SESSION_START))
    }
}
