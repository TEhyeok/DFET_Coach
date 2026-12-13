import Foundation

/// 앱이 여는 주소. 알림을 누르면 `dfet://player?date=2027-03-18&slot=lunch`가 들어온다.
enum DeepLink: Equatable, Sendable {
    case player(date: String, slot: SnackSlot)

    static let scheme = "dfet"

    init?(url: URL) {
        guard url.scheme == Self.scheme,
              let components = URLComponents(url: url, resolvingAgainstBaseURL: false),
              components.host == "player" else { return nil }
        let items = components.queryItems ?? []
        guard let date = items.first(where: { $0.name == "date" })?.value, DayKey.isValid(date),
              let slotRaw = items.first(where: { $0.name == "slot" })?.value,
              let slot = SnackSlot(rawValue: slotRaw) else { return nil }
        self = .player(date: date, slot: slot)
    }

    var url: URL {
        switch self {
        case let .player(date, slot):
            var c = URLComponents()
            c.scheme = Self.scheme
            c.host = "player"
            c.queryItems = [URLQueryItem(name: "date", value: date), URLQueryItem(name: "slot", value: slot.rawValue)]
            return c.url!
        }
    }
}
