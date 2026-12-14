package kr.co.dfet.coach.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor

/** 앱에 넣은 실사 사진. 파일은 `contracts/snack/photos/`(assets 맨 위)에 있고 iOS와 같은 이름을 쓴다. */
object DfPhoto {
    /** 동작 사진(세로 4:5). */
    fun move(exerciseId: String) = "move-$exerciseId.jpg"

    /** 홈 위쪽 사진(가로 2:1, 얼굴이 오른쪽). 지금 시각에 맞춰 11시 전은 아침, 15시 전은 점심, 그 뒤는 오후 사진. */
    fun home(time: ClockTime): String {
        val slot = when {
            time.hour < 11 -> SnackSlot.MORNING
            time.hour < 15 -> SnackSlot.LUNCH
            else -> SnackSlot.AFTERNOON
        }
        return "hero-home-${slot.key}.jpg"
    }

    /** 로그인 바탕(세로 9:16). */
    const val LOGIN = "hero-login.jpg"
}

/**
 * 사진으로 틀을 꽉 채운다(넘치는 쪽은 잘린다). 틀 크기는 쓰는 쪽이 정한다.
 * 사진이 아직 없으면 남색 바탕만 보인다. [maxSidePx]보다 크게는 읽지 않는다(작은 칸은 작게 읽어 메모리를 아낀다).
 */
@Composable
fun PhotoFill(name: String, modifier: Modifier = Modifier, alignment: Alignment = Alignment.Center, maxSidePx: Int = 720) {
    val photo = rememberPhoto(name, maxSidePx)
    Box(modifier.clipToBounds().background(DfBrush.darkCard).clearAndSetSemantics {}) {
        photo?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, alignment = alignment, modifier = Modifier.matchParentSize())
        }
    }
}

/** 사진 전체가 보이게 넣고, 양옆에 남는 자리는 같은 사진을 흐리게 깔아 채운다(플레이어 무대). 흐림은 Android 12부터. */
@Composable
fun PhotoFit(name: String, modifier: Modifier = Modifier) {
    val photo = rememberPhoto(name, 1350)
    Box(modifier.clipToBounds().background(DfBrush.darkCard).clearAndSetSemantics {}) {
        photo?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().blur(28.dp))
            Box(Modifier.matchParentSize().background(DfColor.Black.copy(alpha = 0.45f)))
            Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize())
        }
    }
}

/** 번들에 그 사진이 있는지(홈·로그인 사진처럼 아직 없을 수 있는 것). */
@Composable
fun rememberPhotoExists(name: String): Boolean {
    val context = LocalContext.current.applicationContext
    return remember(name) { PhotoCache.exists(context, name) }
}

/** assets의 사진을 백그라운드에서 읽는다. 없으면 null. */
@Composable
private fun rememberPhoto(name: String, maxSidePx: Int): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val photo by produceState(PhotoCache.get(name, maxSidePx), name, maxSidePx) {
        if (value == null) value = withContext(Dispatchers.IO) { PhotoCache.load(context, name, maxSidePx) }
    }
    return photo
}

/** 한 번 읽은 사진을 기억해 둔다(최대 약 48MB). 크기는 2의 거듭제곱으로 줄여 [maxSidePx] 이상으로 읽는다. */
private object PhotoCache {
    private val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    /** assets 맨 위 파일 이름들(처음 한 번 읽는다). */
    private var names: Set<String>? = null

    fun exists(context: Context, name: String): Boolean {
        val all = names ?: (context.assets.list("")?.toSet() ?: emptySet()).also { names = it }
        return name in all
    }

    fun get(name: String, maxSidePx: Int): ImageBitmap? = cache.get("$name@$maxSidePx")

    fun load(context: Context, name: String, maxSidePx: Int): ImageBitmap? {
        get(name, maxSidePx)?.let { return it }
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(name).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSidePx) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.assets.open(name).use { BitmapFactory.decodeStream(it, null, options) }
                ?.asImageBitmap()
                ?.also { cache.put("$name@$maxSidePx", it) }
        } catch (e: IOException) {
            null
        }
    }
}
