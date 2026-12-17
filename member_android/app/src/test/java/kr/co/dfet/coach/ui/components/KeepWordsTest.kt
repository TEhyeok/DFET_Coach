package kr.co.dfet.coach.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** 한글 낱말 단위 줄바꿈 도우미(이슈 #223). 보기 쉽게 WORD JOINER를 '+'로 바꿔 비교한다. */
class KeepWordsTest {
    private fun shown(text: String) = text.keepWords().replace(WORD_JOINER, '+')

    @Test
    fun joinsLettersInsideAWordOnly() {
        assertEquals("발+뒤+꿈+치 들+기", shown("발뒤꿈치 들기"))
    }

    @Test
    fun allowsABreakAfterTheMiddleDotButNotBeforeIt() {
        assertEquals("어+깨 으+쓱+·뒤+로 돌+리+기", shown("어깨 으쓱·뒤로 돌리기"))
    }

    @Test
    fun keepsLineBreaksAndSpacesAsBreakPoints() {
        assertEquals("아+침 스+낵 끝+!\n1+3+일", shown("아침 스낵 끝!\n13일"))
    }

    @Test
    fun leavesShortTextAndJoinedTextAlone() {
        assertEquals("", "".keepWords())
        assertEquals("a", "a".keepWords())
        val once = "팔 크게".keepWords()
        assertEquals(once, once.keepWords())
    }

    @Test
    fun doesNotSplitSurrogatePairs() {
        assertEquals("🔥+일", shown("🔥일"))
    }

    @Test
    fun removingTheJoinersGivesTheOriginalText() {
        val text = "팔 크게 돌리기, 엉덩이 접기, 제자리 빠르게 걷기, 발뒤꿈치 들기 · 3분"
        assertEquals(text, text.keepWords().replace(WORD_JOINER.toString(), ""))
    }
}
