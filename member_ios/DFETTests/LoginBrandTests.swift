import UIKit
import XCTest
@testable import DFET

/// 로그인 화면 Google 버튼의 G 로고. 이름으로 읽어 빠져도 빌드가 깨지지 않으므로 시험으로 지킨다.
final class LoginBrandTests: XCTestCase {
    func testGoogleLogoIsBundledAtTwentyFourPoints() throws {
        let logo = try XCTUnwrap(UIImage(named: "GoogleG"))
        XCTAssertEqual(logo.size, CGSize(width: 24, height: 24))
    }
}
