import Foundation

/// 스낵 진행 시간표: 동작(세트) → 쉬기 → 동작(세트) … 순서로 흘러가고, 한 구간이 끝나면 저절로 다음 구간으로 넘어간다.
/// 동작마다 세트가 여럿이면 세트 사이에도 같은 시간만큼 쉰다.
/// 화면과 무관한 순수 계산이라 Android `SnackRun.kt`와 같은 규칙을 따른다.
///
/// - 시간은 실제로 흐른 만큼 `advance`로 더한다. 일시정지 중에는 부르지 않는다.
/// - `skip`은 지금 구간을 끝내고 다음 구간 처음으로 간다. 마지막 구간이면 끝난다.
/// - 운동 시간(`activeSeconds`)은 실제로 흐른 시간만 센다(넘긴 구간의 남은 시간은 빼고).
struct SnackRun: Equatable, Sendable {
    enum Segment: Equatable, Sendable {
        /// 동작 index(0부터)의 `set`번째 세트(1부터).
        case move(Int, set: Int = 1)
        /// 다음 구간(동작 `next`의 `set`번째 세트)을 기다리며 쉬는 시간.
        case rest(next: Int, set: Int = 1)
    }

    struct Position: Equatable, Sendable {
        let segment: Segment
        /// 이 구간에서 남은 초.
        let remaining: Double
        /// 이 구간의 길이(초).
        let length: Double

        /// 0(시작) ~ 1(끝).
        var progress: Double { length > 0 ? 1 - remaining / length : 1 }
        /// 화면에 보이는 남은 초(올림). 40초 구간은 40부터 1까지 보인다.
        var secondsLeft: Int { Int(remaining.rounded(.up)) }
    }

    /// 동작마다 한 세트 시간(초).
    let moveSeconds: [Int]
    let restSeconds: Int
    /// 동작마다 세트 수. 비었거나 모자라면 1세트.
    let moveSets: [Int]
    private(set) var elapsed: Double = 0
    private(set) var activeSeconds: Double = 0

    init(moveSeconds: [Int], restSeconds: Int, sets: [Int] = []) {
        self.moveSeconds = moveSeconds
        self.restSeconds = restSeconds
        self.moveSets = sets
    }

    init(routine: Routine) {
        self.init(moveSeconds: routine.moves.map(\.seconds), restSeconds: routine.restSeconds, sets: routine.moves.map(\.sets))
    }

    /// 동작 `index`의 세트 수(1 이상).
    func sets(of index: Int) -> Int {
        moveSets.indices.contains(index) ? max(1, moveSets[index]) : 1
    }

    /// 구간과 그 구간이 끝나는 때(처음부터 센 초).
    var segments: [(segment: Segment, end: Double)] {
        var result: [(segment: Segment, end: Double)] = []
        var end = 0.0
        for (index, seconds) in moveSeconds.enumerated() {
            for set in 1...sets(of: index) {
                if !result.isEmpty, restSeconds > 0 {
                    end += Double(restSeconds)
                    result.append((.rest(next: index, set: set), end))
                }
                end += Double(seconds)
                result.append((.move(index, set: set), end))
            }
        }
        return result
    }

    var total: Double { segments.last?.end ?? 0 }
    var isFinished: Bool { elapsed >= total }
    var remainingTotal: Double { max(0, total - elapsed) }

    /// 지금 구간. 끝났으면 nil.
    var position: Position? {
        var start = 0.0
        for item in segments {
            if item.end > elapsed {
                return Position(segment: item.segment, remaining: item.end - elapsed, length: item.end - start)
            }
            start = item.end
        }
        return nil
    }

    /// 위쪽 진행 막대 한 칸: 동작 `index`의 세트를 얼마나 했는지(0 ~ 1). 세트 사이 쉬는 시간은 세지 않는다.
    func moveProgress(_ index: Int) -> Double {
        var start = 0.0, length = 0.0, done = 0.0
        for item in segments {
            if case let .move(i, _) = item.segment, i == index {
                let part = item.end - start
                length += part
                done += min(part, max(0, elapsed - start))
            }
            start = item.end
        }
        return length > 0 ? min(1, done / length) : 0
    }

    mutating func advance(by seconds: Double) {
        guard seconds > 0, !isFinished else { return }
        let step = min(seconds, total - elapsed)
        elapsed += step
        activeSeconds += step
    }

    mutating func skip() {
        guard let end = segments.first(where: { $0.end > elapsed })?.end else { return }
        elapsed = end
    }
}
