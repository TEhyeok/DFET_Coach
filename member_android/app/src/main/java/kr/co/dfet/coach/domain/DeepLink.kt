package kr.co.dfet.coach.domain

import java.net.URI
import java.net.URLDecoder

/** 앱이 여는 주소. 알림을 누르면 `dfet://player?date=2027-03-18&slot=lunch`가 들어온다. */
sealed interface DeepLink {
    data class Player(val date: String, val slot: SnackSlot) : DeepLink {
        override fun toUri(): String = "$SCHEME://player?date=$date&slot=${slot.key}"
    }

    fun toUri(): String

    companion object {
        const val SCHEME = "dfet"

        fun parse(uri: String?): DeepLink? {
            if (uri == null) return null
            val parsed = runCatching { URI(uri) }.getOrNull() ?: return null
            if (parsed.scheme != SCHEME || parsed.host != "player") return null
            val query = parsed.rawQuery.orEmpty().split('&').mapNotNull { pair ->
                val parts = pair.split('=', limit = 2)
                if (parts.size == 2) parts[0] to URLDecoder.decode(parts[1], "UTF-8") else null
            }.toMap()
            val date = query["date"]?.takeIf { DayKey.isValid(it) } ?: return null
            val slot = SnackSlot.fromKey(query["slot"]) ?: return null
            return Player(date, slot)
        }
    }
}
