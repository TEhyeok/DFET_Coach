package kr.co.dfet.coach.app

import kr.co.dfet.coach.domain.ExercisePack
import kr.co.dfet.coach.domain.Fixtures
import kr.co.dfet.coach.domain.InMemoryTutorialStore
import kr.co.dfet.coach.domain.TutorialCollection
import kr.co.dfet.coach.domain.TutorialStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 처음 들어온 회원 기능 안내(이슈 #248). iOS `TutorialTests`와 같은 경우를 검사한다. */
class TutorialTest {
    private fun router(store: InMemoryTutorialStore = InMemoryTutorialStore()) = AppRouter().also { it.tutorialStore = store }

    @Test
    fun startsOnceAndWalksFiveSteps() {
        val store = InMemoryTutorialStore()
        val router = router(store)
        router.startTutorialIfNeeded()
        assertEquals(TutorialStep.SNACK, router.state.value.tutorial)

        router.tutorialTapped()
        assertEquals(TutorialStep.LIBRARY, router.state.value.tutorial)
        assertEquals(AppTab.TODAY, router.state.value.tab)
        assertNull("스낵 카드를 눌러도 플레이어는 열지 않는다", router.state.value.player)

        router.tutorialTapped()
        assertEquals(AppTab.LIBRARY, router.state.value.tab)
        assertEquals(TutorialStep.COLLECTION, router.state.value.tutorial)

        router.tutorialTapped()
        assertEquals(TutorialStep.ANALYSIS, router.state.value.tutorial)

        router.tutorialTapped()
        assertEquals(AppTab.ANALYSIS, router.state.value.tab)
        assertEquals(TutorialStep.ME, router.state.value.tutorial)

        router.tutorialTapped()
        assertNull(router.state.value.tutorial)
        assertEquals(AppTab.TODAY, router.state.value.tab)
        assertFalse("내 정보 원을 눌러도 시트는 열지 않는다", router.state.value.meOpen)
        assertTrue(store.done)

        // 다시 들어와도 뜨지 않는다(같은 기기).
        val again = router(store)
        again.startTutorialIfNeeded()
        assertNull(again.state.value.tutorial)
    }

    @Test
    fun skipSavesAndGoesHome() {
        val store = InMemoryTutorialStore()
        val router = router(store)
        router.startTutorialIfNeeded()
        router.tutorialTapped()
        router.tutorialTapped()
        assertEquals(AppTab.LIBRARY, router.state.value.tab)
        router.skipTutorial()
        assertNull(router.state.value.tutorial)
        assertEquals(AppTab.TODAY, router.state.value.tab)
        assertTrue(store.done)
    }

    @Test
    fun restartFromMe() {
        val router = router(InMemoryTutorialStore(done = true))
        router.select(AppTab.ANALYSIS)
        router.openMe()
        router.restartTutorial()
        assertFalse(router.state.value.meOpen)
        assertEquals(AppTab.TODAY, router.state.value.tab)
        assertEquals(TutorialStep.SNACK, router.state.value.tutorial)
    }

    @Test
    fun doesNotStartOverAPlayerOpenedFromANotification() {
        val router = router()
        router.startPlayer("2027-03-18", kr.co.dfet.coach.domain.SnackSlot.MORNING)
        router.startTutorialIfNeeded()
        assertNull(router.state.value.tutorial)
    }

    @Test
    fun collectionSizeAndTeaserComeFromCatalog() {
        val catalog = Fixtures.exercises
        val (packs, cards) = TutorialCollection.size(catalog)
        assertEquals(ExercisePack.entries.size, packs)
        assertEquals(ExercisePack.entries.sumOf { it.exercises(catalog).size }, cards)
        assertEquals("운동팩 ${packs}개, 카드 ${cards}장. 어떤 동작인지는 직접 해야 보여요.", TutorialStep.COLLECTION.body(packs, cards))

        val ids = TutorialCollection.teaserIds(catalog)
        assertEquals(6, ids.size)
        assertEquals(6, ids.toSet().size)
        ExercisePack.entries.forEach { pack ->
            assertTrue(pack.title, ids.any { id -> pack.exercises(catalog).any { it.id == id } })
        }
    }
}
