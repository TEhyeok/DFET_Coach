package kr.co.dfet.coach.app

import android.app.Activity
import java.lang.ref.WeakReference

/** 로그인 창을 띄울 지금 화면. MainActivity가 앞에 나올 때 넣고, 없어질 때 뺀다. */
object CurrentActivity {
    private var ref: WeakReference<Activity>? = null

    fun get(): Activity? = ref?.get()

    fun set(activity: Activity) {
        ref = WeakReference(activity)
    }

    fun clear(activity: Activity) {
        if (ref?.get() === activity) ref = null
    }
}
