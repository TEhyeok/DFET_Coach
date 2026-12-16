import SwiftUI
import UIKit

/// 앱을 열고 로그인 상태를 확인하는 동안 보여 주는 화면. Android `LaunchScreen`과 같다.
/// 남색 무대(`LaunchStage`) 가운데에 1번 로고가 있고 그 아래로 동작 실루엣이 지나간다.
/// 시스템 시작 화면(남색 `LaunchBackground`)에서 그대로 이어진다.
struct LaunchView: View {
    /// 확인이 빨리 끝나도 이만큼은 보여 준다(동작 두세 개가 가운데를 지나는 시간).
    static let minimumDuration: Duration = .milliseconds(1800)

    var body: some View {
        LaunchStage()
            .ignoresSafeArea()
            .preferredColorScheme(.dark)
    }
}

/// 로딩 화면의 무대: 남색 바탕, 1번 로고(흰색 D-FET), 그 아래 가는 줄 위로 동작 실루엣이 왼쪽에서 오른쪽으로 지나가며
/// 가운데에 온 동작이 라임색으로 커진다. 로그인 화면도 이 무대를 깔고 로고 묶음만 위로 올린다.
/// 동작 자리는 앱을 연 때(`LaunchParade.origin`)부터 세어, 로딩에서 로그인으로 바뀌어도 끊기지 않는다. Android `LaunchStage`와 같다.
struct LaunchStage: View {
    /// 로고 묶음의 기준 높이(이 뷰 위쪽에서 pt). 로고 가운데는 이보다 58pt 위, 동작이 딛는 줄은 96pt 아래. nil이면 가운데.
    /// 바뀌면 0.25초 뒤 0.6초 동안 그리로 옮겨 간다(로그인 화면에서 로고 묶음이 위로 올라갈 때).
    var middle: CGFloat?

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var figures = LaunchParade.figureIDs.map { DFPhoto.image(LaunchParade.fileName($0)) }
    @State private var logo = DFPhoto.image(LaunchParade.logoFileName)
    /// 로고 묶음이 옮겨 가는 길. `middle`이 바뀌면 `onChange`가 새로 적는다(적기 전 한 번은 바뀌기 전 모습을 그린다).
    @State private var move: Move

    init(middle: CGFloat? = nil) {
        self.middle = middle
        _move = State(initialValue: Move(from: middle, to: middle, since: .distantPast))
    }

    var body: some View {
        // 본문에서 읽어 둬야 길이 바뀔 때 다시 그린다(움직임 줄이기로 시계가 멈춰 있어도).
        let path = move
        // 움직임 줄이기를 켜면 첫 동작이 가운데에 온 모습에서 멈추고, 로고 묶음도 바로 제자리로 간다.
        TimelineView(.animation(paused: reduceMotion)) { timeline in
            let time = reduceMotion ? LaunchParade.spotlightTime : timeline.date.timeIntervalSince(LaunchParade.origin)
            let progress = reduceMotion ? 1 : Self.progress(since: path.since, now: timeline.date)
            GeometryReader { proxy in
                let from = path.from ?? proxy.size.height / 2
                let to = path.to ?? proxy.size.height / 2
                stage(size: proxy.size, middle: from + (to - from) * progress, time: time)
            }
        }
        .onChange(of: middle) { old, new in
            move = Move(from: old, to: new, since: Date.now.addingTimeInterval(0.25))
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("D-FET")
    }

    /// 로고 묶음이 `from`에서 `to`로 `since`부터 옮겨 간다. nil은 가운데.
    private struct Move {
        let from: CGFloat?
        let to: CGFloat?
        let since: Date
    }

    private func stage(size: CGSize, middle: CGFloat, time: TimeInterval) -> some View {
        let baseline = middle + 96
        // 로고는 0.5초 동안 살짝 커지며 나타나고, 동작 줄은 0.6초 동안 나타난다.
        let grow = 1 - pow(1 - min(1, time / 0.5), 3)
        let fade = min(1, time / 0.6)
        let figures = figures
        let parade = LaunchParade(sizes: figures.map { image -> CGSize in
            guard let image else { return .zero }
            return CGSize(width: image.size.width * LaunchParade.pointsPerPixel,
                          height: image.size.height * LaunchParade.pointsPerPixel)
        })
        let line = Gradient(stops: [.init(color: .white.opacity(0), location: 0),
                                    .init(color: .white.opacity(0.16), location: 0.3),
                                    .init(color: .white.opacity(0.16), location: 0.7),
                                    .init(color: .white.opacity(0), location: 1)])
        return ZStack {
            DFColor.deep
            DFGradient.homeTop.opacity(min(1, time / 0.5))
            Canvas { context, canvasSize in
                // 동작이 딛는 가는 줄(양끝으로 갈수록 흐려진다).
                var ground = context
                ground.opacity = fade
                ground.fill(Path(CGRect(x: 0, y: baseline + 8, width: canvasSize.width, height: 1)),
                            with: .linearGradient(line, startPoint: CGPoint(x: 0, y: baseline),
                                                  endPoint: CGPoint(x: canvasSize.width, y: baseline)))
                for spot in parade.placements(width: canvasSize.width, time: time) {
                    guard let image = figures[spot.index] else { continue }
                    let base = parade.sizes[spot.index]
                    let scale = 1 + LaunchParade.pop * spot.highlight
                    // 아래(발) 가운데를 기준으로 커진다.
                    let rect = CGRect(x: spot.x + base.width * (1 - scale) / 2, y: baseline - base.height * scale,
                                      width: base.width * scale, height: base.height * scale)
                    var figure = context.resolve(Image(uiImage: image).renderingMode(.template))
                    figure.shading = .color(Self.tint(spot.highlight))
                    var layer = context
                    layer.opacity = Double(spot.opacity) * fade
                    layer.draw(figure, in: rect)
                }
            }
            if let logo {
                Image(uiImage: logo)
                    .resizable()
                    .scaledToFit()
                    .frame(width: min(280, size.width - 72))
                    .scaleEffect(0.94 + 0.06 * grow)
                    .opacity(grow)
                    .position(x: size.width / 2, y: middle - 58)
            }
        }
    }

    /// 로고 묶음이 옮겨 간 정도(0~1): `since`부터 0.6초 동안 부드럽게.
    private nonisolated static func progress(since: Date, now: Date) -> CGFloat {
        let progress = CGFloat(min(1, max(0, now.timeIntervalSince(since) / 0.6)))
        return progress * progress * (3 - 2 * progress)
    }

    /// 흰색에서 라임(#C6FF3D)으로, 가운데에 온 정도만큼.
    private nonisolated static func tint(_ highlight: CGFloat) -> Color {
        Color(red: 1 - (1 - 198.0 / 255) * highlight, green: 1, blue: 1 - (1 - 61.0 / 255) * highlight)
    }
}

/// 로딩 화면 동작 줄의 자리 계산(그리기와 떼어 시험한다). Android `LaunchParade`와 같다.
struct LaunchParade {
    /// 가운데를 지나는 차례. 그림은 `contracts/snack/splash/splash-<운동 ID>.png`(동작 사진에서 사람만 오린 흰 실루엣).
    static let figureIDs = [
        "step-jack", "reverse-lunge", "squat", "fast-march", "side-stretch", "skater-step", "arm-circle",
        "hip-hinge", "standing-cross-crunch", "desk-push-up", "overhead-reach", "single-leg-balance",
        "standing-quad-stretch", "side-leg-raise", "march-in-place", "stair-climb", "w-raise", "wall-push-up",
    ]

    static func fileName(_ exerciseID: String) -> String { "splash-\(exerciseID).png" }

    /// 1번 로고(흰색, 투명 바탕).
    static let logoFileName = "splash-logo.png"

    /// 동작 줄 시각의 0초: 무대를 처음 그린 때(앱을 연 때). 로딩·로그인 화면이 같이 쓴다.
    static let origin = Date.now

    /// 그림 1px의 크기(pt). 서 있는 사람(약 365px)이 80pt쯤 된다.
    static let pointsPerPixel: CGFloat = 0.22
    /// 그림 사이 간격(pt).
    static let gap: CGFloat = 22
    /// 1초에 움직이는 거리(pt).
    static let speed: CGFloat = 80
    /// 가운데에서 이 거리 안으로 들어오면 라임색으로 커지기 시작한다(pt).
    static let spotlightRadius: CGFloat = 90
    /// 가운데에 온 그림이 커지는 비율.
    static let pop: CGFloat = 0.18
    /// 첫 그림이 가운데에 오는 때(로고와 줄이 다 나타난 뒤).
    static let spotlightTime: TimeInterval = 0.6
    /// 화면 왼쪽 밖에서 들어올 여유(pt).
    static let margin: CGFloat = 80

    struct Placement: Equatable {
        let index: Int
        /// 커지기 전 그림의 왼쪽 끝(pt, 화면 왼쪽이 0).
        let x: CGFloat
        /// 가운데에 온 정도(0~1). 1이면 라임색으로 가장 크다.
        let highlight: CGFloat
        /// 가운데에서 멀수록 흐리고 화면 양끝에서 사라진다(0~1).
        let opacity: CGFloat
    }

    /// 그림 크기(pt). `figureIDs`와 같은 차례.
    let sizes: [CGSize]

    /// 그 순간 화면 폭 안에 그릴 그림들. 줄은 오른쪽으로 흐르고, 한 바퀴를 돌면 같은 모습이 된다.
    func placements(width: CGFloat, time: TimeInterval) -> [Placement] {
        guard let first = sizes.first else { return [] }
        let lap = sizes.reduce(0) { $0 + $1.width + Self.gap }
        let travel = Self.speed * CGFloat(time - Self.spotlightTime)
        var placements: [Placement] = []
        // 첫 그림의 오른쪽 끝을 0으로 두고 다음 그림은 그 왼쪽에 둔다. 줄이 오른쪽으로 흐르니 차례대로 가운데를 지난다.
        var rightEdge: CGFloat = 0
        for (index, size) in sizes.enumerated() {
            let base = rightEdge - size.width
            rightEdge = base - Self.gap
            var x = Self.wrap(base + width / 2 + first.width / 2 + Self.margin + travel, lap) - Self.margin
            while x < width {
                if x + size.width * (1 + Self.pop) > 0 {
                    let distance = abs(x + size.width / 2 - width / 2)
                    let near = max(0, 1 - distance / Self.spotlightRadius)
                    let highlight = near * near * (3 - 2 * near)
                    let edge = min(1, max(0, 3 * (1 - distance / (width / 2 + 20))))
                    placements.append(Placement(index: index, x: x, highlight: highlight,
                                                opacity: (0.26 + 0.74 * highlight) * edge))
                }
                x += lap
            }
        }
        return placements
    }

    private static func wrap(_ value: CGFloat, _ length: CGFloat) -> CGFloat {
        let rest = value.truncatingRemainder(dividingBy: length)
        return rest < 0 ? rest + length : rest
    }
}
