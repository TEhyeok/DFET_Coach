package kr.co.dfet.coach.feature

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kr.co.dfet.coach.domain.AlarmSettings
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.ExercisePack
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.domain.Fixtures
import kr.co.dfet.coach.domain.InMemoryAlarmSettingsStore
import kr.co.dfet.coach.domain.LibraryFilter
import kr.co.dfet.coach.domain.PreviewSnackRepository
import kr.co.dfet.coach.domain.SnackInsights
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.feature.analysis.AnalysisViewModel
import kr.co.dfet.coach.feature.library.LibraryViewModel
import kr.co.dfet.coach.feature.library.StorageList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** 라이브러리 보관함·운동팩과 분석 탭이 기록 전체에서 세는 값. iOS `StorageAndAnalysisTests`와 같은 경우를 검사한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class StorageAndAnalysisTest {
    private val clock = { Instant.ofEpochSecond(1_805_338_800) } // 2027-03-18(목) 12:00 KST

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    /**
     * 저절로 채우는 기록 없이, 이번 주 기록 넷만 둔다.
     * 'w01-morning' 스낵은 어깨 돌리기·팔 돌리기·발목 돌리기·기지개 켜기 네 동작이다.
     */
    private suspend fun repository() = PreviewSnackRepository(
        Fixtures.exercises, Fixtures.sessions, Fixtures.program, InMemoryAlarmSettingsStore(AlarmSettings(enabled = true)),
        seedDays = { false },
    ).apply {
        save(SnackLog("2027-03-15", SnackSlot.MORNING, sessionId = "w01-morning", completed = true, feeling = Feeling.EASY))
        save(SnackLog("2027-03-16", SnackSlot.MORNING, sessionId = "w01-morning", completed = true, feeling = Feeling.HARD))
        // 건너뛴 스낵은 세지 않는다.
        save(SnackLog("2027-03-17", SnackSlot.LUNCH, sessionId = "w01-lunch", completed = false))
        // 운동 목록 기록: 모은 카드와 운동 기록 수에는 들고, 이번 주 스낵에는 들지 않는다.
        save(
            SnackLog(
                "2027-03-17", null, exerciseId = "chair-squat", completed = true, feeling = Feeling.OKAY,
                source = SnackLog.Source.LIBRARY, entryId = "entry-1",
            ),
        )
    }

    @Test
    fun storageCountsAndLists() = runTest {
        val vm = LibraryViewModel(repository(), clock)
        vm.load()
        val state = vm.state.value
        assertNull(state.logsError)
        assertEquals(3, state.doneCount)
        // 운동 기록 카드의 이번 주 월~금: 월·화 스낵, 수요일은 운동 목록 기록(건너뛴 점심은 빼도 남는다), 목요일이 오늘.
        val week = state.weekdays(vm.dateKey)
        assertEquals(listOf("월", "화", "수", "목", "금"), week.map { it.label })
        assertEquals(listOf(true, true, true, false, false), week.map { it.done })
        assertEquals(listOf("2027-03-18"), week.filter { it.isToday }.map { it.key })
        // 동작 목록 순서. 미리보기 저장소의 기본 즐겨찾기 둘 가운데 안 해 본 벽 짚고 팔굽혀펴기는 공개하지 않는다.
        assertEquals(listOf("chair-squat"), state.exercises(StorageList.FAVORITES).map { it.id })
        // 마지막 느낌이 '어려워요'인 스낵의 네 동작. 의자 스쿼트는 '적당해요'.
        assertEquals(
            listOf("shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach"),
            state.exercises(StorageList.HARD).map { it.id },
        )
    }

    @Test
    fun listAndSearchShowOnlyTheMovesDoneSoFar() = runTest {
        val vm = LibraryViewModel(repository(), clock)
        assertFalse(vm.state.value.historyLoaded)
        vm.load()
        val state = vm.state.value
        assertTrue(state.historyLoaded)
        // 목록 순서(몸 깨우기 동작, 기지개 켜기, 의자에서 일어나 앉기). 건너뛴 점심 스낵의 동작은 없다.
        assertEquals(listOf("shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach", "chair-squat"), state.visible.map { it.id })
        assertEquals(5, state.sections.flatMap { it.exercises }.size)
        // 안 해 본 동작은 이름으로 찾아도, 즐겨찾기여도 나오지 않는다.
        vm.setFilter(LibraryFilter(query = "스쿼트"))
        assertEquals(emptyList<String>(), vm.state.value.visible.map { it.id })
        vm.setFilter(LibraryFilter(favoritesOnly = true))
        assertEquals(listOf("chair-squat"), vm.state.value.visible.map { it.id })
    }

    @Test
    fun packsShowTheCollectedCardsInCatalogOrder() = runTest {
        val vm = LibraryViewModel(repository(), clock)
        vm.load()
        val state = vm.state.value
        val collected = state.collectedIds
        assertEquals(5, collected.size)
        val perPack = ExercisePack.entries.map { pack -> pack.exercises(state.all).map { it.id }.filter { it in collected } }
        // 몸 깨우기·스트레칭·하체 근력·상체·몸통 근력·걷기 순서.
        assertEquals(
            listOf(listOf("shoulder-roll", "arm-circle", "ankle-circle"), listOf("overhead-reach"), listOf("chair-squat"), emptyList(), emptyList()),
            perPack,
        )
    }

    @Test
    fun moveDetailShowsMyRecordAndTodaysLevel() = runTest {
        val vm = LibraryViewModel(repository(), clock)
        vm.load()
        val state = vm.state.value
        // 어깨 돌리기는 아침 스낵 두 번(15일 '쉬웠어요', 16일 '어려워요'). 느낌은 새것부터.
        assertEquals(
            SnackInsights.MoveRecord("2027-03-15", "2027-03-16", 2, listOf(Feeling.HARD, Feeling.EASY)),
            state.record("shoulder-roll"),
        )
        assertEquals(1, state.record("chair-squat")?.count)
        assertNull(state.record("wall-push-up"))
        // 오늘(3주차 목요일)은 복습 날이라 2주차 스낵을 한다. 모두 1단계이고, 벽 짚고 팔굽혀펴기와 의자에서 일어나 앉기는
        // 점심 스낵에 있다. 어깨 돌리기는 3주차 아침 스낵에만 있어 오늘 단계가 없다.
        assertEquals(1, state.plannedLevels["wall-push-up"])
        assertEquals(1, state.plannedLevels["chair-squat"])
        assertNull(state.plannedLevels["shoulder-roll"])
    }

    @Test
    fun moveDetailStartsAtThisWeeksLevel() = runTest {
        // 2027-04-14(수) 12:00 KST, 7주차: 아침 스낵의 어깨 돌리기가 2단계.
        val vm = LibraryViewModel(repository()) { Instant.ofEpochSecond(1_807_671_600) }
        vm.load()
        val state = vm.state.value
        assertEquals(2, state.startLevel(state.all.first { it.id == "shoulder-roll" }))
        assertEquals(1, state.startLevel(state.all.first { it.id == "chair-squat" }))
    }

    @Test
    fun analysisCountsWeekSnacksAndCollectedCards() = runTest {
        val vm = AnalysisViewModel(repository(), clock)
        vm.load()
        val state = vm.state.value
        assertNull(state.loadError)
        assertEquals(2, state.weekSnacks)
        assertEquals(5, state.collectedCount)
        assertEquals(Fixtures.exercises.size, state.catalog.size)
    }

    @Test
    fun analysisShowsTimeRatesAndBodyBalance() = runTest {
        val vm = AnalysisViewModel(repository(), clock)
        vm.load()
        val state = vm.state.value
        // 아침 스낵 두 번(2분 40초씩) + 의자에서 일어나 앉기 1분 = 6분 20초. 첫 기록 15일부터 나흘 평균 1분 35초.
        assertEquals(380, state.movedSeconds)
        assertEquals(95, state.averageSeconds)
        // 최근 14일(3월 5일~18일): 15·16일에 아침 스낵 하나씩. 건너뛴 점심과 운동 목록 기록은 그래프에 없다.
        assertEquals("2027-03-05", state.recentDays.first().date)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 0, 0), state.recentDays.map { it.count })
        // 어제까지 평일 사흘(15~17일) 중 아침 이틀.
        assertEquals(SnackInsights.SlotRate(2, 3), state.slotRates[SnackSlot.MORNING])
        assertEquals(SnackInsights.SlotRate(0, 3), state.slotRates[SnackSlot.LUNCH])
        // 오늘은 아직이라 어제부터: 17·16·15일, 주말은 건너뛰고 12일(금)에서 끊긴다.
        assertEquals(3, state.streak)
        // 어깨 돌리기·팔 돌리기 두 번씩(목·어깨 4), 발목 돌리기 두 번과 의자 한 번(하체 3), 기지개 켜기 두 번(전신 2).
        assertEquals(
            mapOf(BodyPart.NECK_SHOULDER to 4, BodyPart.BACK to 0, BodyPart.LOWER_BODY to 3, BodyPart.UPPER_BODY to 0, BodyPart.FULL_BODY to 2),
            state.bodyParts,
        )
        assertEquals(3, state.sittingBreaks)
    }

    @Test
    fun lateSnackCountsAsARecordButOpensNoCards() = runTest {
        // 16일 오후 스낵(w01-afternoon 네 동작)을 알림 시각 30분이 지나 시작해 끝냈다(이슈 #216).
        val repo = repository().apply {
            save(
                SnackLog(
                    "2027-03-16", SnackSlot.AFTERNOON, sessionId = "w01-afternoon", completed = true, feeling = Feeling.HARD,
                    onTime = false,
                ),
            )
        }
        val vm = LibraryViewModel(repo, clock)
        vm.load()
        val state = vm.state.value
        // 기록(마친 수, 동작 기록)에는 든다.
        assertEquals(4, state.doneCount)
        assertEquals(1, state.record("wrist-stretch")?.count)
        // 카드는 열지 않는다: 동작 목록, 모은 카드, 어려웠던 동작에 없다.
        assertEquals(listOf("shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach", "chair-squat"), state.visible.map { it.id })
        assertFalse("wrist-stretch" in state.collectedIds)
        assertEquals(
            listOf("shoulder-roll", "arm-circle", "ankle-circle", "overhead-reach"),
            state.exercises(StorageList.HARD).map { it.id },
        )
        val analysis = AnalysisViewModel(repo, clock)
        analysis.load()
        assertEquals(3, analysis.state.value.weekSnacks)
        assertEquals(5, analysis.state.value.collectedCount)
    }
}
