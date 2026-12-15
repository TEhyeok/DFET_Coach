package kr.co.dfet.coach.app

import kr.co.dfet.coach.domain.DeepLink
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** iOS `DeepLinkTests.testRouterOpensPlayerFromNotification`과 같은 경우를 검사한다. */
class AppRouterTest {
    @Test
    fun notificationClosesOpenScreensAndOpensThePlayerOnHome() {
        val router = AppRouter()
        router.select(AppTab.ANALYSIS)
        router.openMe()
        router.openRecords("2027-03-16")
        router.open(DeepLink.Player("2027-03-18", SnackSlot.MORNING))
        val state = router.state.value
        assertEquals(AppTab.TODAY, state.tab)
        assertFalse(state.meOpen)
        assertNull(state.recordsDay)
        assertEquals(
            PlayerRequest("2027-03-18", PlayerRequest.Target.Slot(SnackSlot.MORNING), SnackLog.Source.NOTIFICATION),
            state.player,
        )
    }

    @Test
    fun goHomeClosesRecordsAndPlayer() {
        val router = AppRouter()
        router.select(AppTab.LIBRARY)
        router.openRecords("2027-03-18")
        router.startPlayer("2027-03-18", "chair-squat")
        router.goHome()
        val state = router.state.value
        assertEquals(AppTab.TODAY, state.tab)
        assertNull(state.recordsDay)
        assertNull(state.player)
        assertEquals(1, state.playerClosed)
    }
}
