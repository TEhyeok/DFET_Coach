package kr.co.dfet.coach.feature.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import kr.co.dfet.coach.domain.CueSettings
import kr.co.dfet.coach.domain.PlayerCues

/**
 * 플레이어의 신호음과 음성 안내를 낸다(이슈 #236). 무엇을 낼지는 [PlayerCues]가 정한다. iOS `CueSounds`와 같다.
 *
 * - 벨소리 모드가 무음·진동이면 소리를 내지 않는다(진동은 설정대로).
 * - 음성이 나오는 동안 듣던 음악은 잠깐 줄였다가(오디오 포커스 MAY_DUCK) 끝나면 돌려놓는다.
 * - 파일은 iOS와 같은 이름으로 assets 맨 위에 있다. 신호음은 `contracts/snack/sounds/`, 음성은 `contracts/snack/voice/`.
 *   음성 파일이 아직 없으면 그 줄은 건너뛴다(신호음만 난다).
 */
class CueSounds(context: Context) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val beepAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val voiceAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(voiceAttributes)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(beepAttributes).build()
    private val files: Set<String> = app.assets.list("").orEmpty().toSet()
    private val beeps: Map<PlayerCues.Beep, Int> = PlayerCues.Beep.entries
        .filter { it.fileName in files }
        .associateWith { beep -> app.assets.openFd(beep.fileName).use { pool.load(it, 1) } }
    private val queue = ArrayDeque<String>()
    private var player: MediaPlayer? = null
    private var focused = false

    /** 음성이 나오는 중인지. */
    val isSpeaking: Boolean get() = player != null

    private val silenced: Boolean get() = audio.ringerMode != AudioManager.RINGER_MODE_NORMAL

    fun play(cue: PlayerCues.Cue, sound: Boolean, voice: Boolean) {
        if (silenced) return
        if (sound) cue.beep?.let(beeps::get)?.let { pool.play(it, 1f, 1f, 1, 0, 1f) }
        if (!voice || cue.voice.isEmpty() || (cue.timed && isSpeaking)) return
        // 앞 음성이 남아 있으면 그 뒤에 잇는다(카운트다운이 짧아 시작 안내가 첫 동작까지 이어진다).
        queue += cue.voice.filter { it in files }
        if (player == null) next()
    }

    private fun next() {
        player?.release()
        player = null
        val name = queue.removeFirstOrNull()
        if (name == null) {
            if (focused) audio.abandonAudioFocusRequest(focus)
            focused = false
            return
        }
        val next = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(voiceAttributes)
                app.assets.openFd(name).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                setOnCompletionListener { next() }
                prepare()
            }
        }.getOrNull() ?: return next()
        if (!focused) focused = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        player = next
        next.start()
    }

    /** 일시정지·닫기: 나오던 음성을 멈추고 남은 음성을 지운다. */
    fun stop() {
        queue.clear()
        player?.run {
            setOnCompletionListener(null)
            stop()
        }
        next()
    }

    fun release() {
        stop()
        pool.release()
    }
}

/** 소리와 진동 설정을 이 휴대폰에 둔다(SharedPreferences). iOS는 UserDefaults의 같은 이름 키를 쓴다. */
object CuePrefs {
    private const val FILE = "player_cues"

    fun load(context: Context): CueSettings {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return CueSettings(
            sound = prefs.getBoolean("player.cue.sound", true),
            voice = prefs.getBoolean("player.cue.voice", true),
            vibration = prefs.getBoolean("player.cue.vibration", true),
        )
    }

    fun save(context: Context, settings: CueSettings) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("player.cue.sound", settings.sound)
            .putBoolean("player.cue.voice", settings.voice)
            .putBoolean("player.cue.vibration", settings.vibration)
            .apply()
    }
}
