import Foundation

/// 플레이어 소리·음성 안내(이슈 #236). 영상은 소리 없이 돌고, 신호음과 음성은 앱이 따로 낸다.
/// 화면이 바뀔 때마다 이전 상태와 지금 상태를 견줘 낼 신호음과 음성 파일을 정한다.
/// 화면과 무관한 순수 계산이라 Android `PlayerCues.kt`와 같은 규칙을 따른다.
///
/// - 카운트다운: "아침 스낵을 시작하겠습니다."(운동 목록에서 연 동작은 "준비해 주세요.") + 첫 동작 이름
/// - 동작 시작: 시작 신호음 + "시작하세요." + 핵심 한마디(첫 세트만). 쉬지 않고 바로 이어지면 이름도.
/// - 한쪽씩 하는 동작(`sides == 2`): 세트 절반에서 신호음 + "반대쪽으로 바꿔 주세요."
/// - 마지막 3초: 초마다 짧은 신호음. 3초 남을 때 동작이면 "삼 초 남았습니다."(10초 이상 구간만), 쉬는 중이면 "셋, 둘, 하나."
/// - 쉬기: 쉬기 신호음 + "좋습니다. 잠시 쉬세요." + "다음 동작입니다." + 이름(같은 동작 다음 세트면 "한 세트 더 하겠습니다.")
/// - 끝: 완료 신호음 + "수고하셨습니다. 이번 스낵을 모두 마쳤습니다."
enum PlayerCues {
    /// 짧은 신호음. 파일은 `contracts/snack/sounds/beep-<이름>.wav`.
    enum Beep: String, CaseIterable, Sendable {
        case tick, start, side, rest, done

        var fileName: String { "beep-\(rawValue).wav" }

        /// 같은 때 내는 진동(이슈 #238). 화면을 안 봐도 무슨 신호인지 손으로 구분되게 느낌을 나눈다.
        var haptic: Haptic {
            switch self {
            case .start: .firm
            case .tick: .light
            case .side: .double
            case .rest: .soft
            case .done: .success
            }
        }
    }

    /// 신호마다 다른 진동: 시작은 또렷하게 한 번, 마지막 3초는 가볍게 톡, 반대쪽은 두 번 연달아, 쉬기는 부드럽게 한 번,
    /// 끝은 성공 느낌으로 길게.
    enum Haptic: Equatable, Sendable {
        case firm, light, double, soft, success
    }

    /// 한 번에 낼 소리. 음성은 차례로 이어 튼다.
    struct Cue: Equatable, Sendable {
        var beep: Beep?
        var voice: [String] = []
        /// 시각에 맞춰야 하는 음성("셋, 둘, 하나." 등). 앞 음성이 아직 나오고 있으면 틀지 않는다.
        var timed = false
    }

    enum Stage: Equatable, Sendable {
        case idle, countdown, running, done
    }

    /// 견줄 상태: 플레이어 단계와 지금 구간.
    struct Snapshot: Equatable, Sendable {
        var stage: Stage
        var position: SnackRun.Position?
    }

    /// 마지막 3초 음성("삼 초 남았습니다.")을 넣는 가장 짧은 동작 구간(초).
    static let lastSecondsVoiceMinLength = 10.0

    static func commonFile(_ name: String) -> String { "common-\(name).mp3" }
    static func nameFile(_ exerciseID: String) -> String { "move-\(exerciseID)-name.mp3" }
    static func cueFile(_ exerciseID: String) -> String { "move-\(exerciseID)-cue.mp3" }

    /// 음성 파일 전부(공통 12 + 동작마다 이름·핵심 한마디). 앱에 넣을 파일 목록과 견줄 때 쓴다.
    static func voiceFiles(catalog: [Exercise]) -> [String] {
        let common = ["snack-morning", "snack-lunch", "snack-afternoon", "ready", "countdown", "start", "switch-side",
                      "last-3s", "rest", "next-move", "next-set", "done"].map(commonFile)
        return common + catalog.flatMap { [nameFile($0.id), cueFile($0.id)] }
    }

    /// `old`에서 `new`로 바뀔 때 낼 소리. 낼 것이 없으면 nil.
    static func cue(from old: Snapshot, to new: Snapshot, routine: Routine, slot: SnackSlot?) -> Cue? {
        let moves = routine.moves
        func moveID(_ index: Int) -> String? { moves.indices.contains(index) ? moves[index].exercise.id : nil }

        if new.stage == .countdown, old.stage != .countdown {
            let opening = slot.map { commonFile("snack-\($0.rawValue)") } ?? commonFile("ready")
            return Cue(voice: [opening] + [moveID(0).map(nameFile)].compactMap { $0 })
        }
        if new.stage == .done, old.stage != .done {
            return Cue(beep: .done, voice: [commonFile("done")])
        }
        guard new.stage == .running, let position = new.position else { return nil }
        let previous = old.stage == .running ? old.position : nil

        if old.stage == .countdown || previous?.segment != position.segment {
            switch position.segment {
            case let .move(index, set):
                var voice = [commonFile("start")]
                // 쉬는 시간 없이 바로 다음 동작으로 넘어오면 이름을 아직 말하지 않았다.
                if case let .move(before, _)? = previous?.segment, before != index, let id = moveID(index) {
                    voice.append(nameFile(id))
                }
                if set == 1, let id = moveID(index) { voice.append(cueFile(id)) }
                return Cue(beep: .start, voice: voice)
            case let .rest(next, set):
                var voice = [commonFile("rest")]
                if set > 1 {
                    voice.append(commonFile("next-set"))
                } else {
                    voice.append(commonFile("next-move"))
                    if let id = moveID(next) { voice.append(nameFile(id)) }
                }
                return Cue(beep: .rest, voice: voice)
            }
        }

        guard let previous else { return nil }
        let seconds = position.secondsLeft
        if seconds != previous.secondsLeft, (1...3).contains(seconds) {
            var voice: [String] = []
            if seconds == 3 {
                switch position.segment {
                case .move where position.length >= lastSecondsVoiceMinLength: voice = [commonFile("last-3s")]
                case .rest: voice = [commonFile("countdown")]
                case .move: break
                }
            }
            return Cue(beep: .tick, voice: voice, timed: true)
        }
        if case let .move(index, _) = position.segment, moves.indices.contains(index), moves[index].exercise.sides == 2,
           previous.progress < 0.5, position.progress >= 0.5 {
            return Cue(beep: .side, voice: [commonFile("switch-side")], timed: true)
        }
        return nil
    }
}

/// 내 정보의 소리·음성 안내·진동 설정. 이 휴대폰에만 둔다(UserDefaults). 처음에는 모두 켜져 있다.
enum CueSettings {
    static let soundKey = "player.cue.sound"
    static let voiceKey = "player.cue.voice"
    static let vibrationKey = "player.cue.vibration"

    /// 내 정보 줄 오른쪽에 쓰는 짧은 상태: "모두 켬", "모두 끔", 또는 켠 것만("소리·진동").
    static func summary(sound: Bool, voice: Bool, vibration: Bool) -> String {
        let on = [(sound, "소리"), (voice, "음성"), (vibration, "진동")].filter(\.0).map(\.1)
        if on.count == 3 { return "모두 켬" }
        if on.isEmpty { return "모두 끔" }
        return on.joined(separator: "·")
    }
}
