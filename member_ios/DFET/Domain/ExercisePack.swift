import Foundation

/// 라이브러리 운동팩: 동작 코드 첫 글자(동작 종류)로 묶은 다섯 묶음. Android `ExercisePack`과 같다.
/// 동작이 늘어도 코드만 맞추면 그 팩에 들어간다(스트레칭 S07~S16 등).
enum ExercisePack: String, CaseIterable, Hashable, Sendable {
    case wakeUp, stretch, lowerStrength, upperCore, walkBreath

    var title: String {
        switch self {
        case .wakeUp: "몸 깨우기"
        case .stretch: "스트레칭"
        case .lowerStrength: "하체 근력"
        case .upperCore: "상체·몸통 근력"
        case .walkBreath: "걷기·호흡"
        }
    }

    /// 팩 카드의 한 줄 설명.
    var summary: String {
        switch self {
        case .wakeUp: "굳은 목·어깨·허리를 1분씩 풀어요"
        case .stretch: "앉거나 서서 부위별로 천천히 늘려요"
        case .lowerStrength: "의자·책상·벽을 짚고 다리 힘을 길러요"
        case .upperCore: "벽·책상을 짚거나 앉아서 팔과 몸통 힘을 길러요"
        case .walkBreath: "제자리 걷기로 몸을 데우고 호흡으로 가라앉혀요"
        }
    }

    /// 이 팩에 드는 동작 코드 첫 글자.
    var families: Set<Character> {
        switch self {
        case .wakeUp: ["M"]
        case .stretch: ["S"]
        case .lowerStrength: ["L"]
        case .upperCore: ["U", "C"]
        case .walkBreath: ["A", "B"]
        }
    }

    /// 동작이 든 팩. 코드가 없거나 모르는 종류면 nil.
    static func of(_ exercise: Exercise) -> ExercisePack? {
        guard let family = exercise.code?.first else { return nil }
        return allCases.first { $0.families.contains(family) }
    }

    /// 이 팩의 동작(동작 목록 순서).
    func exercises(in catalog: [Exercise]) -> [Exercise] {
        catalog.filter { Self.of($0) == self }
    }
}
