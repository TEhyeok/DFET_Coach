import Foundation

/// 사용 기록 한 줄(이슈 #226). 서울 DB `activityEvents`, 형식은 `contracts/snack/activity.schema.json`.
/// Android `ActivityEvent`와 같은 키·값을 만든다.
struct ActivityEvent: Equatable, Sendable {
    enum Kind: String, Sendable, CaseIterable {
        case login
        case sessionStart = "session_start"
        case sessionEnd = "session_end"
        case screenView = "screen_view"
        case snackStart = "snack_start"
        case snackComplete = "snack_complete"
        case snackQuit = "snack_quit"
    }

    /// 탭과 내 정보.
    enum Screen: String, Sendable {
        case home, library, analysis, me

        init(_ tab: AppTab) {
            switch tab {
            case .today: self = .home
            case .library: self = .library
            case .analysis: self = .analysis
            }
        }
    }

    let kind: Kind
    var screen: Screen?
    /// 스낵: 시간대 스낵이면 시간대(`morning`), 운동 하나면 운동 ID.
    var targetID: String?
    /// 앞에 있던 초(session_end), 플레이어에 있던 초(snack_complete, snack_quit).
    var seconds: Int?

    static let maxSeconds = 86_400

    /// 문서 필드. 서버 시각 `at`은 저장소가 붙인다.
    func fields(uid: String, day: String, appVersion: String, sessionID: String) -> [String: Any] {
        var fields: [String: Any] = [
            "uid": uid,
            "type": kind.rawValue,
            "day": day,
            "platform": "ios",
            "appVersion": appVersion,
            "sessionId": sessionID,
        ]
        if let screen { fields["screen"] = screen.rawValue }
        if let targetID { fields["targetId"] = String(targetID.prefix(64)) }
        if let seconds { fields["seconds"] = min(max(0, seconds), Self.maxSeconds) }
        return fields
    }
}

/// 사용 기록을 남긴다. 로그인하지 않았으면 남기지 않는다. 쓰기는 기다리지 않는다(실패해도 앱 동작은 그대로).
/// - 앱을 앞으로 가져오면 새 `sessionID`로 session_start, 뒤로 보내면 앞에 있던 초로 session_end.
/// - 로그인하면 login, 그 앱 사용에서 session_start를 아직 못 남겼으면(로그인 전에 열었으면) 이어서 남긴다.
@MainActor
final class ActivityLog {
    private let currentUID: () -> String?
    private let appVersion: String
    private let now: () -> Date
    private let write: ([String: Any]) -> Void

    private(set) var sessionID = UUID().uuidString
    private var foregroundAt: Date?
    private var sessionStartRecorded = false

    init(currentUID: @escaping () -> String?, appVersion: String = ActivityLog.bundleVersion,
         now: @escaping () -> Date = { Date() }, write: @escaping ([String: Any]) -> Void) {
        self.currentUID = currentUID
        self.appVersion = appVersion
        self.now = now
        self.write = write
    }

    /// "2.1.0 (5)"
    nonisolated static var bundleVersion: String {
        let info = Bundle.main.infoDictionary ?? [:]
        let short = info["CFBundleShortVersionString"] as? String ?? "0"
        let build = info["CFBundleVersion"] as? String ?? "0"
        return String("\(short) (\(build))".prefix(32))
    }

    func record(_ event: ActivityEvent) {
        guard let uid = currentUID() else { return }
        if event.kind == .sessionStart { sessionStartRecorded = true }
        write(event.fields(uid: uid, day: DayKey.string(from: now()), appVersion: appVersion, sessionID: sessionID))
    }

    func enterForeground() {
        guard foregroundAt == nil else { return }
        sessionID = UUID().uuidString
        foregroundAt = now()
        sessionStartRecorded = false
        record(ActivityEvent(kind: .sessionStart))
    }

    func enterBackground() {
        guard let started = foregroundAt else { return }
        foregroundAt = nil
        record(ActivityEvent(kind: .sessionEnd, seconds: Int(now().timeIntervalSince(started).rounded())))
    }

    func signedIn() {
        record(ActivityEvent(kind: .login))
        if foregroundAt != nil, !sessionStartRecorded { record(ActivityEvent(kind: .sessionStart)) }
    }
}
