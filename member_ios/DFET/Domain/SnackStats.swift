import Foundation

/// 완료 화면의 이번 주·연속 일수. 화면과 무관한 순수 계산이라 Android `SnackStats.kt`와 같은 규칙을 따른다.
enum SnackStats {
    /// 연속 일수를 셀 때 불러오는 기록 범위: 오늘을 포함한 최근 4주.
    static let lookbackDays = 28

    static let weekdayLabels = ["월", "화", "수", "목", "금", "토", "일"]

    struct Day: Equatable, Sendable {
        let key: String
        let label: String
        let done: Bool
        let isToday: Bool
    }

    /// 완료한 기록이 하나라도 있는 날(운동 목록에서 한 것도 센다).
    static func doneDays(_ logs: [SnackLog]) -> Set<String> {
        Set(logs.filter(\.completed).map(\.date))
    }

    /// 오늘이 든 주의 월요일.
    static func weekStart(todayKey: String) -> String {
        DayKey.plusDays(todayKey, 1 - DayKey.isoWeekday(todayKey))
    }

    /// 오늘이 든 주(월~일) 7칸.
    static func week(todayKey: String, doneDays: Set<String>) -> [Day] {
        let monday = weekStart(todayKey: todayKey)
        return weekdayLabels.enumerated().map { index, label in
            let key = DayKey.plusDays(monday, index)
            return Day(key: key, label: label, done: doneDays.contains(key), isToday: key == todayKey)
        }
    }

    /// 이번 주(월요일~오늘)에 마친 스낵·운동 수.
    static func weekCount(todayKey: String, logs: [SnackLog]) -> Int {
        let monday = weekStart(todayKey: todayKey)
        return logs.filter { $0.completed && $0.date >= monday && $0.date <= todayKey }.count
    }

    /// 연속 일수: 오늘부터 거꾸로, 운동한 날이 끊기지 않고 이어진 날 수.
    /// - 오늘 아직 안 했으면 어제부터 센다(오늘은 아직 끝나지 않았다).
    /// - 토·일에 쉰 날은 끊긴 것으로 보지 않고 건너뛴다(학교 일정). 주말에 한 날은 센다.
    /// - `since`보다 앞선 날은 보지 않는다(불러온 기록 범위).
    static func streak(todayKey: String, doneDays: Set<String>, since: String) -> Int {
        var count = 0
        var day = doneDays.contains(todayKey) ? todayKey : DayKey.plusDays(todayKey, -1)
        while day >= since {
            if doneDays.contains(day) {
                count += 1
            } else if DayKey.isoWeekday(day) <= 5 {
                break
            }
            day = DayKey.plusDays(day, -1)
        }
        return count
    }
}
