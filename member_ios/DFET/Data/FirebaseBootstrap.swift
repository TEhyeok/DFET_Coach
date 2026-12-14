@preconcurrency import FirebaseAppCheck
@preconcurrency import FirebaseCore
import Foundation

/// Firebase를 켠다(ADR-019). 설정 파일 `GoogleService-Info.plist`은 커밋하지 않는다: 주인이 `member_ios/Config/`에
/// 두거나 CI가 시크릿으로 넣으면, 빌드 스크립트가 번들에 복사한다(project.yml). 값은 읽지도 출력하지도 않는다.
enum FirebaseBootstrap {
    static let configResource = "GoogleService-Info"

    static var hasConfigFile: Bool {
        Bundle.main.path(forResource: configResource, ofType: "plist") != nil
    }

    /// 설정 파일이 있으면 App Check → Firebase 순서로 켜고 true. 없으면 아무것도 하지 않고 false.
    static func configureIfPossible() -> Bool {
        guard hasConfigFile else { return false }
        if FirebaseApp.app() == nil {
            AppCheck.setAppCheckProviderFactory(appCheckProviderFactory())
            FirebaseApp.configure()
        }
        return true
    }

    /// 디버그 빌드는 App Check 디버그 토큰(콘솔에 찍힌 토큰을 Firebase에 등록), 릴리스는 App Attest.
    /// 트레이너 앱 FirebaseBootstrap과 같다. 아직 강제하지 않는다(DF-386).
    static func appCheckProviderFactory() -> AppCheckProviderFactory {
        #if DEBUG
        return AppCheckDebugProviderFactory()
        #else
        return AppAttestProviderFactory()
        #endif
    }
}

/// Firebase에는 `AppAttestProvider`만 있고 팩토리가 없다.
final class AppAttestProviderFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        AppAttestProvider(app: app)
    }
}
