package kr.co.dfet.coach.ui.components

/** 줄바꿈을 막는 보이지 않는 글자(U+2060 WORD JOINER). */
const val WORD_JOINER = '\u2060'

/** 이 글자 뒤에서는 줄을 바꿔도 된다(가운뎃점·빗금). iOS도 여기서 끊는다. */
private const val BREAK_AFTER = "·/"

/**
 * 한글이 낱말 중간에서 줄이 바뀌지 않게, 띄어쓰기 없이 붙은 글자 사이에 [WORD_JOINER]를 넣는다.
 * Android는 한글을 글자마다 끊을 수 있다고 보고, 낱말 단위 줄바꿈(LineBreak.WordBreak.Phrase)은 API 33 이상에서만 된다.
 * 이 방법은 모든 API 수준에서 같다. 한 줄에 다 안 들어가는 긴 낱말은 시스템이 그래도 끊는다.
 */
fun String.keepWords(): String {
    if (length < 2) return this
    val out = StringBuilder(length * 2)
    var previous = -1
    var index = 0
    while (index < length) {
        val codePoint = codePointAt(index)
        if (previous != -1 && joins(previous) && joins(codePoint) && previous.toChar() !in BREAK_AFTER) {
            out.append(WORD_JOINER)
        }
        out.appendCodePoint(codePoint)
        previous = codePoint
        index += Character.charCount(codePoint)
    }
    return out.toString()
}

private fun joins(codePoint: Int): Boolean = !Character.isWhitespace(codePoint) && codePoint != WORD_JOINER.code
