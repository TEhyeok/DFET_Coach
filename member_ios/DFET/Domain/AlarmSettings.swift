import Foundation

/// 회원 #8 운동 알림 설정. 처음에는 꺼져 있고(옵트인), 이용자가 켜야 알림이 온다.
/// 휴대폰마다 알림을 따로 예약하므로 기기에만 저장한다(가입 때 고른 값만 가입 정보 `alarmOptIn`에 남는다).
/// Android `AlarmSettings`와 같다.
struct AlarmSettings: Codable, Sendable, Equatable {
    var enabled = false
    var times: [SnackSlot: ClockTime] = AlarmSettings.defaultTimes
    var slotsOn: Set<SnackSlot> = Set(SnackSlot.allCases)
    /// 1(월) ~ 7(일). 기본은 평일.
    var weekdays: Set<Int> = [1, 2, 3, 4, 5]
    /// '오늘은 쉬기'를 켠 날(서울 날짜 키). 그날 남은 알림만 보내지 않는다.
    var restDate: String?

    static let defaultTimes: [SnackSlot: ClockTime] = [
        .morning: ClockTime(hour: 9, minute: 0),
        .lunch: ClockTime(hour: 12, minute: 30),
        .afternoon: ClockTime(hour: 16, minute: 0),
    ]

    func time(_ slot: SnackSlot) -> ClockTime { times[slot] ?? Self.defaultTimes[slot]! }

    func isResting(_ dateKey: String) -> Bool { restDate == dateKey }

    /// 내 정보 '운동 알림' 줄의 짧은 상태: 꺼져 있으면 '꺼짐', 켜져 있으면 켠 시간대('아침·점심·오후 켬'). Android `summary`와 같다.
    var summary: String {
        let on = SnackSlot.allCases.filter { slotsOn.contains($0) }
        guard enabled, !on.isEmpty else { return "꺼짐" }
        return on.map(\.label).joined(separator: "·") + " 켬"
    }
}

/// 알림 설정을 기기에 저장한다. 앱에서는 UserDefaults, 테스트에서는 메모리.
protocol AlarmSettingsStore: Sendable {
    func load() -> AlarmSettings
    func save(_ settings: AlarmSettings)
}

final class InMemoryAlarmSettingsStore: AlarmSettingsStore, @unchecked Sendable {
    private let lock = NSLock()
    private var value: AlarmSettings

    init(_ value: AlarmSettings = AlarmSettings()) { self.value = value }

    func load() -> AlarmSettings { lock.withLock { value } }
    func save(_ settings: AlarmSettings) { lock.withLock { value = settings } }
}

/// UserDefaults는 스레드에 안전하다.
final class UserDefaultsAlarmSettingsStore: AlarmSettingsStore, @unchecked Sendable {
    private let defaults: UserDefaults
    private let key = "snack.alarmSettings"

    init(defaults: UserDefaults = .standard) { self.defaults = defaults }

    func load() -> AlarmSettings {
        guard let data = defaults.data(forKey: key),
              let settings = try? JSONDecoder().decode(AlarmSettings.self, from: data) else { return AlarmSettings() }
        return settings
    }

    func save(_ settings: AlarmSettings) {
        defaults.set(try? JSONEncoder().encode(settings), forKey: key)
    }
}
