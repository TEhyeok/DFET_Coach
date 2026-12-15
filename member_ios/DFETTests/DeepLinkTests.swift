import XCTest
@testable import DFET

final class DeepLinkTests: XCTestCase {
    func testParsesPlayerLink() {
        let link = DeepLink(url: URL(string: "dfet://player?date=2027-03-18&slot=lunch")!)
        XCTAssertEqual(link, .player(date: "2027-03-18", slot: .lunch))
    }

    func testRoundTrip() {
        let link = DeepLink.player(date: "2027-03-18", slot: .afternoon)
        XCTAssertEqual(DeepLink(url: link.url), link)
    }

    func testRejectsBadInput() {
        let bad = [
            "https://player?date=2027-03-18&slot=lunch",
            "dfet://other?date=2027-03-18&slot=lunch",
            "dfet://player?date=2027-3-18&slot=lunch",
            "dfet://player?date=2027-03-18&slot=night",
            "dfet://player?slot=lunch",
        ]
        for text in bad {
            XCTAssertNil(DeepLink(url: URL(string: text)!), text)
        }
    }

    @MainActor
    func testRouterOpensPlayerFromNotification() {
        let router = AppRouter()
        router.selectedTab = .analysis
        router.meOpen = true
        router.open(URL(string: "dfet://player?date=2027-03-18&slot=morning")!)
        XCTAssertEqual(router.selectedTab, .today)
        XCTAssertFalse(router.meOpen)
        XCTAssertEqual(router.player, PlayerRequest(date: "2027-03-18", target: .slot(.morning), source: .notification))
    }

    func testDayKeyUsesSeoulTime() {
        // 2027-03-17 15:30 UTC = 2027-03-18 00:30 KST
        let date = Date(timeIntervalSince1970: 1_805_297_400)
        XCTAssertEqual(DayKey.string(from: date), "2027-03-18")
    }
}
