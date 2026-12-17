import CoreGraphics
import Foundation
import Observation

/// 처음 들어온 회원에게 한 번 보여 주는 기능 안내(이슈 #248). 화면을 어둡게 하고 한 곳만 비춘 뒤,
/// 그곳을 눌러야 다음 단계로 간다. 컬렉션 단계만 가운데 카드(뒷면 카드를 눌러 뒤집기)다. Android `TutorialStep`과 같다.
enum TutorialStep: Int, CaseIterable, Sendable {
    case snack, library, collection, analysis, me

    /// 비출 곳. 컬렉션 맛보기는 비추지 않고 가운데 카드로 보인다.
    enum Target: Hashable, Sendable {
        case snackCards, libraryTab, analysisTab, meButton
    }

    var target: Target? {
        switch self {
        case .snack: .snackCards
        case .library: .libraryTab
        case .collection: nil
        case .analysis: .analysisTab
        case .me: .meButton
        }
    }

    var title: String {
        switch self {
        case .snack: "하루 세 번, 스낵 카드"
        case .library: "모은 카드는 라이브러리에"
        case .collection: "다 모으면 이렇게 채워져요"
        case .analysis: "분석에서 한 주를 한눈에"
        case .me: "알림 시간은 내 정보에서"
        }
    }

    /// 안내 글. 팩·카드 수는 번들 동작 목록에서 센다.
    func body(packs: Int, cards: Int) -> String {
        switch self {
        case .snack: "알림이 오면 이 카드로 2~3분 움직여요. 알림 시각 30분 안에 시작해 끝까지 하면 동작 카드가 열려요."
        case .library: "연 카드는 운동팩에 모이고, 모은 동작은 언제든 다시 해 볼 수 있어요."
        case .collection: "운동팩 \(packs)개, 카드 \(cards)장. 어떤 동작인지는 직접 해야 보여요."
        case .analysis: "이번 주 몇 번 했는지, 몸 어디를 많이 썼는지 보여 줘요."
        case .me: "아침·점심·오후 알림 시각을 수업 시간에 맞게 바꿀 수 있어요."
        }
    }

    /// 무엇을 누르면 넘어가는지.
    var hint: String {
        switch self {
        case .snack: "카드를 눌러 보세요"
        case .library: "라이브러리를 눌러 보세요"
        case .collection: "카드를 눌러 뒤집어 보세요"
        case .analysis: "분석을 눌러 보세요"
        case .me: "눌러서 안내 마치기"
        }
    }

    var next: TutorialStep? { TutorialStep(rawValue: rawValue + 1) }
}

/// 안내 진행과 '본 적 있음' 저장(기기에만). 비출 곳의 화면 위치는 각 화면이 `frames`에 적는다.
@Observable
final class Tutorial {
    static let doneKey = "dfet.tutorial.v1.done"

    /// 보이고 있는 단계. nil이면 안내가 없다.
    private(set) var step: TutorialStep?
    /// 비출 곳의 화면(전체 좌표) 위치.
    var frames: [TutorialStep.Target: CGRect] = [:]

    @ObservationIgnored private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    var done: Bool { defaults.bool(forKey: Self.doneKey) }

    /// 처음 들어왔을 때만 시작한다.
    func startIfNeeded() {
        guard !done, step == nil else { return }
        step = .snack
    }

    /// 내 정보의 '사용법 다시 보기'.
    func restart() {
        step = .snack
    }

    /// 지금 단계를 마치고 다음으로. 마지막이면 끝낸다.
    func advance() {
        guard let step else { return }
        if let next = step.next {
            self.step = next
        } else {
            finish()
        }
    }

    /// 끝내거나 건너뛴다. 다시 뜨지 않는다.
    func finish() {
        step = nil
        defaults.set(true, forKey: Self.doneKey)
    }
}

/// 컬렉션 맛보기에 쓰는 수. Android `TutorialCollection`과 같다.
enum TutorialCollection {
    /// 운동팩 수와 팩에 드는 카드 수.
    static func size(_ catalog: [Exercise]) -> (packs: Int, cards: Int) {
        (ExercisePack.allCases.count, catalog.filter { ExercisePack.of($0) != nil }.count)
    }

    /// 맛보기 카드 6장: 팩마다 첫 동작, 모자라면 앞에서부터 채운다. 사진은 흐리게 가려 어떤 동작인지 안 보인다.
    static func teaserIDs(_ catalog: [Exercise], count: Int = 6) -> [String] {
        var ids = ExercisePack.allCases.compactMap { $0.exercises(in: catalog).first?.id }
        for exercise in catalog where ids.count < count && !ids.contains(exercise.id) && ExercisePack.of(exercise) != nil {
            ids.append(exercise.id)
        }
        return Array(ids.prefix(count))
    }
}
