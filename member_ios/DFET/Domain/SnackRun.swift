import Foundation

/// 스낵 진행 시간표: 동작 → 쉬기 → 동작 … 순서로 흘러가고, 한 구간이 끝나면 저절로 다음 구간으로 넘어간다.
/// 화면과 무관한 순수 계산이라 Android `SnackRun.kt`와 같은 규칙을 따른다.
///
/// - 시간은 실제로 흐른 만큼 `advance`로 더한다. 일시정지 중에는 부르지 않는다.
/// - `skip`은 지금 구간을 끝내고 다음 구간 처음으로 간다. 마지막 구간이면 끝난다.
/// - 운동 시간(`activeSeconds`)은 실제로 흐른 시간만 센다(넘긴 구간의 남은 시간은 빼고).
struct SnackRun: Equatable, Sendable {
    enum Segment: Equatable, Sendable {
        /// 동작 index(0부터).
        case move(Int)
        /// 다음 동작 `next`를 기다리며 쉬는 시간.
        case rest(next: Int)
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

    let moveSeconds: [Int]
    let restSeconds: Int
    private(set) var elapsed: Double = 0
    private(set) var activeSeconds: Double = 0

    init(moveSeconds: [Int], restSeconds: Int) {
        self.moveSeconds = moveSeconds
        self.restSeconds = restSeconds
    }

    init(routine: Routine) {
        self.init(moveSeconds: routine.moves.map(\.seconds), restSeconds: routine.restSeconds)
    }

    /// 구간과 그 구간이 끝나는 때(처음부터 센 초).
    var segments: [(segment: Segment, end: Double)] {
        var result: [(segment: Segment, end: Double)] = []
        var end = 0.0
        for (index, seconds) in moveSeconds.enumerated() {
            if index > 0, restSeconds > 0 {
                end += Double(restSeconds)
                result.append((.rest(next: index), end))
            }
            end += Double(seconds)
            result.append((.move(index), end))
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

    /// 위쪽 진행 막대 한 칸: 동작 `index`를 얼마나 했는지(0 ~ 1).
    func moveProgress(_ index: Int) -> Double {
        var start = 0.0
        for item in segments {
            if item.segment == .move(index) {
                let length = item.end - start
                guard length > 0 else { return elapsed >= item.end ? 1 : 0 }
                return min(1, max(0, (elapsed - start) / length))
            }
            start = item.end
        }
        return 0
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
