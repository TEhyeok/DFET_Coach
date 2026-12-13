package kr.co.dfet.coach.app.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kr.co.dfet.coach.R
import kr.co.dfet.coach.app.AppContainer
import kr.co.dfet.coach.app.MainActivity
import kr.co.dfet.coach.domain.AlarmRequest
import kr.co.dfet.coach.domain.AlarmScheduler
import kr.co.dfet.coach.domain.AlarmSettings
import kr.co.dfet.coach.domain.AlarmSettingsStore

/** 알림 설정을 SharedPreferences에 JSON으로 둔다. */
class PrefsAlarmSettingsStore(context: Context) : AlarmSettingsStore {
    private val prefs = context.applicationContext.getSharedPreferences("snack_alarm_settings", Context.MODE_PRIVATE)

    override fun load(): AlarmSettings = AlarmSettings.decode(prefs.getString(KEY, null))

    override fun save(settings: AlarmSettings) {
        prefs.edit().putString(KEY, AlarmSettings.encode(settings)).apply()
    }

    private companion object {
        const val KEY = "settings"
    }
}

/**
 * AlarmManager로 알림을 예약한다. 정확한 시각 알람 권한(SCHEDULE_EXACT_ALARM)은 쓰지 않고
 * 5분 창 안에서 울리게 한다(휴대폰 절전 상태에서도 울림).
 */
class AndroidAlarmScheduler(context: Context) : AlarmScheduler {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("snack_alarm_scheduled", Context.MODE_PRIVATE)
    private val alarmManager = app.getSystemService(AlarmManager::class.java)

    override fun replace(requests: List<AlarmRequest>) {
        prefs.getStringSet(KEY, emptySet()).orEmpty().forEach { link -> alarmManager.cancel(pending(link, null, null)) }
        requests.forEach { r ->
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, r.fireAt.toEpochMilli(), WINDOW_MS, pending(r.link, r.title, r.body))
        }
        prefs.edit().putStringSet(KEY, requests.map { it.link }.toSet()).apply()
    }

    /** 같은 주소(data)면 같은 예약으로 본다. 그래서 지울 때는 글자가 없어도 된다. */
    private fun pending(link: String, title: String?, body: String?): PendingIntent {
        val intent = Intent(app, SnackAlarmReceiver::class.java)
            .setData(Uri.parse(link))
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_BODY, body)
        return PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        private const val KEY = "links"
        private const val WINDOW_MS = 5 * 60 * 1000L
    }
}

/** 예약한 시각에 알림을 띄운다. 누르면 `dfet://player?...`로 플레이어가 열린다. */
class SnackAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val link = intent.dataString ?: return
        val title = intent.getStringExtra(AndroidAlarmScheduler.EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(AndroidAlarmScheduler.EXTRA_BODY).orEmpty()
        SnackNotifications.show(context, link, title, body)
    }
}

/** 휴대폰을 다시 켜거나 앱이 업데이트되거나 시간대가 바뀌면 예약이 사라지므로 다시 맞춘다. */
class SnackRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                AppContainer.get(context).alarmSync.resync()
            } finally {
                result.finish()
            }
        }
    }
}

object SnackNotifications {
    private const val CHANNEL_ID = "snack"

    fun canPost(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "스낵 운동 알림", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "정한 시간에 짧은 운동을 알려 드려요."
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun show(context: Context, link: String, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(link), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val contentIntent = PendingIntent.getActivity(
            context, link.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_snack)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(context).notify(link.hashCode(), notification)
    }
}
