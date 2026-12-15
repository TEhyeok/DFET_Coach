import Foundation

/// 회원 #7 운동 기록 계산: 달력 칸과 그날 기록 줄. 화면과 무관한 순수 계산이라 Android `RecordsCalendar.kt`와 같은 규칙을 따른다.
/// 달은 "yyyy-MM", 날짜는 서울 기준 "yyyy-MM-dd" 키로 다룬다.
enum RecordsCalendar {
    /// 달력 한 칸. 첫 주 앞과 마지막 주 뒤의 빈칸은 `key`가 nil.
    struct Cell: Equatable, Sendable, Identifiable {
        let index: Int
        let key: String?
        let day: Int
        let done: Bool
        let isToday: Bool
        let isFuture: Bool

        var id: Int { index }
    }

    /// 그날 기록 한 줄.
    struct Entry: Equatable, Sendable, Identifiable {
        let id: String
        let log: SnackLog
        /// 스낵 이름이나 운동 이름.
        let title: String
        /// "아침 스낵 · 2분", "라이브러리 · 1분". 건너뛴 기록이면 " · 건너뜀"이 붙는다.
        let detail: String
        /// 사진을 보여 줄 운동(스낵이면 첫 동작).
        let exerciseID: String?

        /// 다 한 기록만 느낌을 남긴다. 문서 ID가 없는 기록(옛 형식)은 고칠 수 없다.
        var canSetFeeling: Bool { log.completed && log.documentID != nil }
    }

    /// "2027-03-18" → "2027-03"
    static func month(of dateKey: String) -> String { String(dateKey.prefix(7)) }

    static func firstDay(_ month: String) -> String { month + "-01" }

    static func lastDay(_ month: String) -> String { DayKey.plusDays(firstDay(plusMonths(month, 1)), -1) }

    static func plusMonths(_ month: String, _ months: Int) -> String {
        let (year, number) = parts(month)
        let total = year * 12 + (number - 1) + months
        return String(format: "%04d-%02d", total / 12, total % 12 + 1)
    }

    /// "2027년 3월"
    static func title(_ month: String) -> String {
        let (year, number) = parts(month)
        return "\(year)년 \(number)월"
    }

    /// "3월 18일 목요일"
    static func dayTitle(_ key: String) -> String {
        let numbers = key.split(separator: "-").compactMap { Int($0) }
        let weekday = SnackStats.weekdayLabels[DayKey.isoWeekday(key) - 1]
        return "\(numbers[1])월 \(numbers[2])일 \(weekday)요일"
    }

    /// 월요일부터 시작하는 달력 칸. 7칸씩 끊어 그리면 된다.
    static func cells(month: String, todayKey: String, doneDays: Set<String>) -> [Cell] {
        let first = firstDay(month)
        let leading = DayKey.isoWeekday(first) - 1
        let count = DayKey.daysBetween(first, lastDay(month)) + 1
        var cells = (0..<leading).map(blank)
        for day in 1...count {
            let key = DayKey.plusDays(first, day - 1)
            cells.append(Cell(index: cells.count, key: key, day: day, done: doneDays.contains(key),
                              isToday: key == todayKey, isFuture: key > todayKey))
        }
        while cells.count % 7 != 0 { cells.append(blank(cells.count)) }
        return cells
    }

    /// 그 달에 마친 스낵·운동 수.
    static func monthCount(_ logs: [SnackLog], month: String) -> Int {
        logs.filter { $0.completed && $0.date.hasPrefix(month + "-") }.count
    }

    /// 달을 바꿨을 때 고를 날: 오늘이 든 달이면 오늘, 아니면 그 달에 마지막으로 운동한 날, 없으면 1일.
    static func defaultDay(month: String, todayKey: String, doneDays: Set<String>) -> String {
        if self.month(of: todayKey) == month { return todayKey }
        return doneDays.filter { $0.hasPrefix(month + "-") && $0 <= todayKey }.max() ?? firstDay(month)
    }

    /// 그날 기록 줄: 시간대 스낵(아침 → 점심 → 오후) 다음에 라이브러리에서 한 운동.
    static func entries(_ logs: [SnackLog], catalog: [Exercise], sessions: [SnackSession]) -> [Entry] {
        let exercises = Dictionary(catalog.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let slotOrder = Dictionary(uniqueKeysWithValues: SnackSlot.allCases.enumerated().map { ($1, $0) })
        let sorted = logs.enumerated().sorted { a, b in
            let left = a.element.slot.flatMap { slotOrder[$0] } ?? SnackSlot.allCases.count
            let right = b.element.slot.flatMap { slotOrder[$0] } ?? SnackSlot.allCases.count
            return left == right ? a.offset < b.offset : left < right
        }
        return sorted.map { index, log in
            let skipped = log.completed ? "" : " · 건너뜀"
            let id = log.documentID ?? "\(log.date)-\(index)"
            if let slot = log.slot {
                let session = sessions.first { $0.id == log.sessionID }
                let routine = session?.routine(exercises: exercises)
                let minutes = routine.map { " · \($0.minutes)분" } ?? ""
                return Entry(id: id, log: log, title: session?.title ?? "\(slot.label) 스낵",
                             detail: "\(slot.label) 스낵\(minutes)\(skipped)",
                             exerciseID: session?.moves.first?.exerciseID)
            }
            let exercise = log.exerciseID.flatMap { exercises[$0] }
            let minutes = exercise.map { " · \($0.durationMinutes)분" } ?? ""
            return Entry(id: id, log: log, title: exercise?.title ?? "운동",
                         detail: "라이브러리\(minutes)\(skipped)", exerciseID: log.exerciseID)
        }
    }

    private static func parts(_ month: String) -> (year: Int, month: Int) {
        let numbers = month.split(separator: "-").compactMap { Int($0) }
        return (numbers[0], numbers[1])
    }

    private static func blank(_ index: Int) -> Cell {
        Cell(index: index, key: nil, day: 0, done: false, isToday: false, isFuture: false)
    }
}
