import Foundation

/// 운동 기록에서 모은 카드, 동작별 내 기록, 분석 숫자를 낸다. 화면과 무관한 순수 계산이라
/// Android `SnackInsights.kt`와 같은 규칙을 따른다. 건너뛴 기록(`completed == false`)은 세지 않는다.
enum SnackInsights {
    /// 이번 주 스낵 목표: 평일마다 세 번.
    static let weeklyTarget = 15
    /// 동작별 최근 느낌은 이만큼까지.
    static let recentFeelingLimit = 5
    /// 시간대별 완료율을 보는 기간: 어제까지 최근 14일(평일 10일).
    static let rateWindowDays = 14
    /// 분석 '최근 14일' 그래프와 하루 평균을 보는 기간: 오늘을 포함한 최근 14일.
    static let chartDays = 14
    /// 기록 전체(보관함·분석)를 읽기 시작하는 날. 회원 앱은 2026년 12월부터 기록을 쌓았다.
    static let historyStart = "2026-12-01"

    /// 동작 하나의 내 기록.
    struct MoveRecord: Equatable, Sendable {
        let firstDate: String
        let lastDate: String
        let count: Int
        /// 새것부터 최대 `recentFeelingLimit`개. 스낵 기록의 느낌은 그 스낵 전체에 대한 느낌이다.
        let recentFeelings: [Feeling]
    }

    /// 그날 마친 시간대 스낵 수.
    struct DayCount: Equatable, Sendable {
        let date: String
        let count: Int
    }

    /// 시간대 하나의 완료율: 기간 안 평일(`days`) 중 그 시간대 스낵을 마친 날(`done`).
    struct SlotRate: Equatable, Sendable {
        let done: Int
        let days: Int

        /// 반올림한 백분율. 셀 날이 없으면 0.
        var percent: Int { days == 0 ? 0 : Int((Double(done) * 100 / Double(days)).rounded()) }
    }

    /// 마친 기록 하나에 든 동작: 운동 목록 기록은 그 운동, 시간대 스낵은 그 스낵의 동작(같은 동작은 한 번).
    static func exerciseIDs(of log: SnackLog, sessions: [String: SnackSession]) -> [String] {
        if let id = log.exerciseID { return [id] }
        guard let id = log.sessionID, let session = sessions[id] else { return [] }
        var seen = Set<String>()
        return session.moves.map(\.exerciseID).filter { seen.insert($0).inserted }
    }

    /// 오래된 것부터. 같은 날은 아침·점심·오후, 시간대 없는 운동 목록 기록은 그 뒤(같으면 받은 순서).
    static func chronological(_ logs: [SnackLog]) -> [SnackLog] {
        func rank(_ slot: SnackSlot?) -> Int {
            slot.flatMap { SnackSlot.allCases.firstIndex(of: $0) } ?? SnackSlot.allCases.count
        }
        return logs.enumerated()
            .sorted { ($0.element.date, rank($0.element.slot), $0.offset) < ($1.element.date, rank($1.element.slot), $1.offset) }
            .map(\.element)
    }

    /// 동작별 내 기록(키: 운동 ID). 한 번이라도 마친 동작만 들어 있다.
    static func moveRecords(logs: [SnackLog], sessions: [SnackSession]) -> [String: MoveRecord] {
        let byID = Dictionary(sessions.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        var records: [String: MoveRecord] = [:]
        for log in chronological(logs.filter(\.completed)) {
            for id in exerciseIDs(of: log, sessions: byID) {
                let old = records[id]
                let feelings = (log.feeling.map { [$0] } ?? []) + (old?.recentFeelings ?? [])
                records[id] = MoveRecord(
                    firstDate: old?.firstDate ?? log.date,
                    lastDate: log.date,
                    count: (old?.count ?? 0) + 1,
                    recentFeelings: Array(feelings.prefix(recentFeelingLimit))
                )
            }
        }
        return records
    }

    /// 모은 카드: 목록 순서대로, 기록이 있는 운동. 목록에서 빠진 운동의 기록은 세지 않는다.
    static func collected(_ records: [String: MoveRecord], in catalog: [Exercise]) -> [Exercise] {
        catalog.filter { records[$0.id] != nil }
    }

    /// 모은 카드: 카드를 연 기록(`SnackLog.opensCards`)에 든 운동, 목록 순서대로. 늦게 한 시간대 스낵은 기록만 남고
    /// 카드를 열지 않는다(이슈 #216).
    static func collected(logs: [SnackLog], sessions: [SnackSession], in catalog: [Exercise]) -> [Exercise] {
        collected(moveRecords(logs: logs.filter(\.opensCards), sessions: sessions), in: catalog)
    }

    /// 이번 스낵으로 처음 여는 카드(이슈 #207): 이 스낵 동작 가운데 카드를 연 기록(`SnackLog.opensCards`)에 없던 동작을
    /// 스낵 순서대로 한 번씩. `logs`는 이번 기록을 저장하기 전에 읽은 기록이라, 같은 날 같은 시간대를 다시 하면 새 카드가 없다.
    static func newCards(moveIDs: [String], before logs: [SnackLog], sessions: [SnackSession]) -> [String] {
        let opened = moveRecords(logs: logs.filter(\.opensCards), sessions: sessions)
        var seen = Set<String>()
        return moveIDs.filter { opened[$0] == nil && seen.insert($0).inserted }
    }

    /// 보관함 '어려웠던 동작': 가장 최근에 남긴 느낌이 '어려워요'인 동작(목록 순서).
    static func hardMoves(_ records: [String: MoveRecord], in catalog: [Exercise]) -> [Exercise] {
        catalog.filter { records[$0.id]?.recentFeelings.first == .hard }
    }

    /// 기록 하나의 움직인 시간(초): 시간대 스낵은 플레이어와 같은 길이(동작 초 + 동작 사이 쉬는 초),
    /// 운동 목록 기록은 그 운동 길이. 실제 걸린 시간은 남기지 않아 계획된 길이다. 모르는 스낵·운동은 0.
    static func movedSeconds(of log: SnackLog, sessions: [String: SnackSession], exercises: [String: Exercise]) -> Int {
        if let id = log.exerciseID { return exercises[id]?.durationSeconds ?? 0 }
        return log.sessionID.flatMap { sessions[$0] }?.routine(exercises: exercises)?.totalSeconds ?? 0
    }

    /// 마친 기록 전체의 움직인 시간(초).
    static func totalMovedSeconds(logs: [SnackLog], sessions: [SnackSession], catalog: [Exercise]) -> Int {
        let byID = Dictionary(sessions.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let exercises = Dictionary(catalog.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        return logs.filter(\.completed).reduce(0) { $0 + movedSeconds(of: $1, sessions: byID, exercises: exercises) }
    }

    /// 오늘을 포함한 최근 `days`일의 하루 평균 움직인 시간(초, 반올림). 첫 기록 날보다 앞선 날은 나누는 날에서 빼요
    /// (막 시작한 사람의 평균이 낮게 나오지 않게). 주말도 하루로 센다. 기록이 없으면 0.
    static func averageMovedSeconds(todayKey: String, days: Int, logs: [SnackLog],
                                    sessions: [SnackSession], catalog: [Exercise]) -> Int {
        guard let first = logs.map(\.date).min(), first <= todayKey else { return 0 }
        let start = max(first, DayKey.plusDays(todayKey, -(days - 1)))
        let span = DayKey.daysBetween(start, todayKey) + 1
        let total = totalMovedSeconds(logs: logs.filter { $0.date >= start && $0.date <= todayKey },
                                      sessions: sessions, catalog: catalog)
        return Int((Double(total) / Double(span)).rounded())
    }

    /// 분석의 시간 글자: "2시간 14분", "6분 26초", "45초". 한 시간이 넘으면 초는 뺀다. 0은 "0분".
    static func durationText(seconds: Int) -> String {
        let hours = seconds / 3600, minutes = seconds % 3600 / 60, rest = seconds % 60
        if hours > 0 { return minutes == 0 ? "\(hours)시간" : "\(hours)시간 \(minutes)분" }
        if minutes == 0 && rest > 0 { return "\(rest)초" }
        return rest == 0 ? "\(minutes)분" : "\(minutes)분 \(rest)초"
    }

    /// 이번 주 월~금에 마친 시간대 스낵 수. 운동 목록 기록과 주말은 빼요(목표 15 = 평일 3번).
    static func weekSnackCount(todayKey: String, logs: [SnackLog]) -> Int {
        let monday = SnackStats.weekStart(todayKey: todayKey)
        let last = min(DayKey.plusDays(monday, 4), todayKey)
        return logs.filter { $0.completed && $0.slot != nil && $0.date >= monday && $0.date <= last }.count
    }

    /// 오늘까지 최근 `days`일, 날짜별 마친 시간대 스낵 수(오래된 날부터).
    static func dailySnackCounts(todayKey: String, days: Int, logs: [SnackLog]) -> [DayCount] {
        (0..<days).reversed().map { back in
            let date = DayKey.plusDays(todayKey, -back)
            return DayCount(date: date, count: logs.filter { $0.completed && $0.slot != nil && $0.date == date }.count)
        }
    }

    /// 시간대별 완료율. 기간은 어제까지 최근 `rateWindowDays`일의 평일이되, 첫 기록 날보다 앞은 빼요.
    /// 오늘은 아직 끝나지 않아 넣지 않는다. 셀 날이 없으면 모두 0/0.
    static func slotRates(todayKey: String, logs: [SnackLog]) -> [SnackSlot: SlotRate] {
        let end = DayKey.plusDays(todayKey, -1)
        var weekdays = Set<String>()
        if let first = logs.map(\.date).min() {
            var day = max(first, DayKey.plusDays(todayKey, -rateWindowDays))
            while day <= end {
                if DayKey.isoWeekday(day) <= 5 { weekdays.insert(day) }
                day = DayKey.plusDays(day, 1)
            }
        }
        return Dictionary(uniqueKeysWithValues: SnackSlot.allCases.map { slot in
            let done = Set(logs.filter { $0.completed && $0.slot == slot && weekdays.contains($0.date) }.map(\.date))
            return (slot, SlotRate(done: done.count, days: weekdays.count))
        })
    }

    /// 부위별 한 횟수: 동작별 한 횟수를 그 동작의 부위로 묶은 합. 다섯 부위가 모두 들어 있다(0 포함).
    static func bodyPartCounts(_ records: [String: MoveRecord], catalog: [Exercise]) -> [BodyPart: Int] {
        var counts = Dictionary(uniqueKeysWithValues: BodyPart.allCases.map { ($0, 0) })
        for exercise in catalog {
            counts[exercise.bodyPart, default: 0] += records[exercise.id]?.count ?? 0
        }
        return counts
    }
}
