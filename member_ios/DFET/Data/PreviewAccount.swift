import Foundation

/// Firebase 설정 파일 없이 화면을 볼 때 쓰는 가짜 로그인(디버그 빌드·SwiftUI 미리보기).
/// 어떤 버튼을 눌러도 같은 미리보기 회원으로 들어가고, 기기 밖으로 아무것도 보내지 않는다.
@MainActor
final class PreviewAuthService: AuthService {
    static let member = AuthUser(uid: "preview-member", email: "preview@example.test",
                                 displayName: "미리보기 회원", provider: .google)

    private(set) var currentUser: AuthUser?

    init(signedIn: Bool = false) {
        currentUser = signedIn ? Self.member : nil
    }

    func signIn(_ request: SignInRequest) async throws -> AuthUser {
        let user = AuthUser(uid: Self.member.uid, email: Self.member.email,
                            displayName: Self.member.displayName, provider: request.provider)
        currentUser = user
        return user
    }

    func signOut() throws {
        currentUser = nil
    }

    func reauthenticate() async throws {
        guard currentUser != nil else { throw SignInError.missingToken }
    }

    func deleteCurrentUser() async throws {
        currentUser = nil
    }
}

extension MemberProfile {
    static let preview = MemberProfile(name: "미리보기 회원", birthYear: 2004, affiliation: .student,
                                       optionalInfoVersion: ConsentVersion.optionalInfo, alarmOptIn: false)
}
