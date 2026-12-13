import Foundation
import Observation

/// 회원 #8 운동 알림 설정. 바꿀 때마다 저장하고 알림 예약을 다시 맞춘다. Android `AlarmSettingsViewModel`과 같다.
@MainActor
@Observable
final class AlarmSettingsModel {
    private(set) var settings: AlarmSettings
    /// 휴대폰 설정에서 이 앱 알림이 막혀 있는지.
    private(set) var osBlocked = false

    /// 요일 버튼: 1(월) ~ 7(일).
    static let weekdays: [(Int, String)] = [(1, "월"), (2, "화"), (3, "수"), (4, "목"), (5, "금"), (6, "토"), (7, "일")]

    private let store: any AlarmSettingsStore
    private let sync: AlarmSync
    private let clock: @Sendable () -> Date
    private let requestPermission: @Sendable () async -> Bool
    private let checkBlocked: @Sendable () async -> Bool

    init(store: any AlarmSettingsStore, sync: AlarmSync,
         clock: @escaping @Sendable () -> Date = { Date() },
         requestPermission: @escaping @Sendable () async -> Bool = { await NotificationPermission.request() },
         checkBlocked: @escaping @Sendable () async -> Bool = { await NotificationPermission.isBlocked() }) {
        self.store = store
        self.sync = sync
        self.clock = clock
        self.requestPermission = requestPermission
        self.checkBlocked = checkBlocked
        settings = store.load()
    }

    var restToday: Bool { settings.isResting(DayKey.string(from: clock())) }

    func refreshPermission() async {
        osBlocked = await checkBlocked()
    }

    /// 켤 때 처음 한 번 휴대폰 알림 권한을 묻는다. 거절해도 설정은 켜 두고 안내를 띄운다.
    func setEnabled(_ on: Bool) async {
        if on {
            let granted = await requestPermission()
            osBlocked = !granted
        }
        await change { $0.enabled = on }
    }

    func setSlot(_ slot: SnackSlot, on: Bool) async {
        await change { if on { $0.slotsOn.insert(slot) } else { $0.slotsOn.remove(slot) } }
    }

    func setTime(_ slot: SnackSlot, _ time: ClockTime) async {
        await change { $0.times[slot] = time }
    }

    func toggleWeekday(_ day: Int) async {
        await change { if $0.weekdays.contains(day) { $0.weekdays.remove(day) } else { $0.weekdays.insert(day) } }
    }

    func setRestToday(_ on: Bool) async {
        let today = DayKey.string(from: clock())
        await change { $0.restDate = on ? today : nil }
    }

    private func change(_ transform: (inout AlarmSettings) -> Void) async {
        transform(&settings)
        store.save(settings)
        await sync.resync()
    }
}
