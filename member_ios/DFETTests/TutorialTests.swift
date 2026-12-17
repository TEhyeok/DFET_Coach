import XCTest
@testable import DFET

/// 처음 들어온 회원 기능 안내(이슈 #248). Android `TutorialTest`와 같다.
@MainActor
final class TutorialTests: XCTestCase {
    /// 테스트마다 빈 저장소.
    private func freshDefaults(_ name: String = #function) -> UserDefaults {
        let suite = "TutorialTests.\(name)"
        let defaults = UserDefaults(suiteName: suite)!
        defaults.removePersistentDomain(forName: suite)
        return defaults
    }

    func testStartsOnceAndWalksFiveSteps() {
        let defaults = freshDefaults()
        let router = AppRouter(tutorial: Tutorial(defaults: defaults))
        router.tutorial.startIfNeeded()
        XCTAssertEqual(router.tutorial.step, .snack)

        router.tutorialTapped()
        XCTAssertEqual(router.tutorial.step, .library)
        XCTAssertEqual(router.selectedTab, .today)
        XCTAssertNil(router.player, "스낵 카드를 눌러도 플레이어는 열지 않는다")

        router.tutorialTapped()
        XCTAssertEqual(router.selectedTab, .library)
        XCTAssertEqual(router.tutorial.step, .collection)

        router.tutorialTapped()
        XCTAssertEqual(router.tutorial.step, .analysis)

        router.tutorialTapped()
        XCTAssertEqual(router.selectedTab, .analysis)
        XCTAssertEqual(router.tutorial.step, .me)

        router.tutorialTapped()
        XCTAssertNil(router.tutorial.step)
        XCTAssertEqual(router.selectedTab, .today)
        XCTAssertFalse(router.meOpen, "내 정보 원을 눌러도 시트는 열지 않는다")
        XCTAssertTrue(router.tutorial.done)

        // 다시 들어와도 뜨지 않는다(같은 기기).
        let again = Tutorial(defaults: defaults)
        again.startIfNeeded()
        XCTAssertNil(again.step)
    }

    func testSkipSavesAndGoesHome() {
        let defaults = freshDefaults()
        let router = AppRouter(tutorial: Tutorial(defaults: defaults))
        router.tutorial.startIfNeeded()
        router.tutorialTapped()
        router.tutorialTapped()
        XCTAssertEqual(router.selectedTab, .library)
        router.skipTutorial()
        XCTAssertNil(router.tutorial.step)
        XCTAssertEqual(router.selectedTab, .today)
        XCTAssertTrue(Tutorial(defaults: defaults).done)
    }

    func testRestartFromMe() {
        let defaults = freshDefaults()
        let router = AppRouter(tutorial: Tutorial(defaults: defaults))
        router.tutorial.finish()
        router.selectedTab = .analysis
        router.meOpen = true
        router.restartTutorial()
        XCTAssertFalse(router.meOpen)
        XCTAssertEqual(router.selectedTab, .today)
        XCTAssertEqual(router.tutorial.step, .snack)
    }

    func testCollectionSizeAndTeaserComeFromCatalog() {
        let catalog = ExerciseCatalog.bundled
        let size = TutorialCollection.size(catalog)
        XCTAssertEqual(size.packs, ExercisePack.allCases.count)
        XCTAssertEqual(size.cards, ExercisePack.allCases.reduce(0) { $0 + $1.exercises(in: catalog).count })
        XCTAssertEqual(TutorialStep.collection.body(packs: size.packs, cards: size.cards),
                       "운동팩 \(size.packs)개, 카드 \(size.cards)장. 어떤 동작인지는 직접 해야 보여요.")

        let ids = TutorialCollection.teaserIDs(catalog)
        XCTAssertEqual(ids.count, 6)
        XCTAssertEqual(Set(ids).count, 6)
        for pack in ExercisePack.allCases {
            XCTAssertTrue(ids.contains { id in pack.exercises(in: catalog).contains { $0.id == id } }, pack.title)
        }
    }
}
