import SwiftUI
import UIKit

/// 앱을 열고 로그인 상태를 확인하는 동안 보여 주는 화면. Android `LaunchScreen`과 같다.
/// 남색 무대(`LaunchStage`) 가운데에 1번 로고가 있고, 그 뒤로 스포츠 사진 타일이 아랫줄부터 커지며 화면을 채운다.
/// 시스템 시작 화면(남색 `LaunchBackground`)에서 그대로 이어진다.
struct LaunchView: View {
    /// 확인이 빨리 끝나도 이만큼은 보여 준다(타일이 화면을 다 채우는 시간).
    static let minimumDuration: Duration = .milliseconds(1900)

    var body: some View {
        LaunchStage()
            .ignoresSafeArea()
            .preferredColorScheme(.dark)
    }
}

/// 로딩 화면의 무대: 남색 바탕 가운데에 1번 로고(흰색 D-FET), 그 뒤로 남색으로 물들인 정사각형 스포츠 사진 타일이
/// 아랫줄부터 칸 가운데에서 작게 생겨 커지며 화면을 채운다(GetSet 로딩처럼). 로그인 화면도 이 무대를 깔고 로고만 위로 올린다.
/// 타일은 앱을 연 때(`LaunchMosaic.origin`)부터 세어, 로딩에서 로그인으로 바뀌어도 끊기지 않는다. Android `LaunchStage`와 같다.
struct LaunchStage: View {
    /// 로고 가운데 높이(이 뷰 위쪽에서 pt). nil이면 가운데.
    /// 바뀌면 0.25초 뒤 0.6초 동안 그리로 옮겨 간다(로그인 화면에서 로고가 위로 올라갈 때).
    var middle: CGFloat?

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var tiles = LaunchMosaic.tileIDs.map { DFPhoto.image(LaunchMosaic.fileName($0)) }
    @State private var logo = DFPhoto.image(LaunchMosaic.logoFileName)
    /// 로고가 옮겨 가는 길. `middle`이 바뀌면 `onChange`가 새로 적는다(적기 전 한 번은 바뀌기 전 모습을 그린다).
    @State private var move: Move
    /// 타일이 다 차고 로고도 멈췄으면 다시 그리지 않는다.
    @State private var settled = false

    init(middle: CGFloat? = nil) {
        self.middle = middle
        _move = State(initialValue: Move(from: middle, to: middle, since: .distantPast))
    }

    var body: some View {
        // 본문에서 읽어 둬야 길이 바뀔 때 다시 그린다(움직임 줄이기로 시계가 멈춰 있어도).
        let path = move
        // 움직임 줄이기를 켜면 타일이 다 찬 모습으로 두고, 로고도 바로 제자리로 간다.
        TimelineView(.animation(paused: reduceMotion || settled)) { timeline in
            let time = reduceMotion ? LaunchMosaic.settleTime : timeline.date.timeIntervalSince(LaunchMosaic.origin)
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
        // 타일이 다 차고 로고가 다 옮겨 간 뒤에 시계를 멈춘다. 로고가 다시 옮겨 가면 그동안만 다시 돈다.
        .task(id: path.since) {
            settled = false
            let end = max(LaunchMosaic.origin.addingTimeInterval(LaunchMosaic.settleTime), path.since.addingTimeInterval(0.6))
            let wait = end.timeIntervalSinceNow
            if wait > 0 { try? await Task.sleep(for: .seconds(wait + 0.05)) }
            if !Task.isCancelled { settled = true }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("D-FET")
    }

    /// 로고가 `from`에서 `to`로 `since`부터 옮겨 간다. nil은 가운데.
    private struct Move {
        let from: CGFloat?
        let to: CGFloat?
        let since: Date
    }

    private func stage(size: CGSize, middle: CGFloat, time: TimeInterval) -> some View {
        // 로고는 0.5초 동안 살짝 커지며 나타난다.
        let grow = 1 - pow(1 - min(1, time / 0.5), 3)
        let logoWidth = min(280, size.width - 72)
        let tiles = tiles
        let mosaic = LaunchMosaic(width: size.width, height: size.height)
        return ZStack {
            DFColor.deep
            DFGradient.homeTop.opacity(min(1, time / 0.5))
            Canvas { context, _ in
                for tile in mosaic.tiles(at: time) where tile.scale > 0 {
                    guard let image = tiles[tile.photo] else { continue }
                    // 칸 가운데를 기준으로 커진다. 칸 사이에는 바탕이 가늘게 보인다.
                    let side = (tile.cell.width - LaunchMosaic.gap) * tile.scale
                    context.draw(Image(uiImage: image),
                                 in: CGRect(x: tile.cell.midX - side / 2, y: tile.cell.midY - side / 2, width: side, height: side))
                }
                // 로고 뒤를 둥글게 어둡게 깔아 사진 위에서도 로고 글씨가 보이게 한다.
                let radius = logoWidth * 0.8
                var glow = context
                glow.translateBy(x: size.width / 2, y: middle)
                glow.scaleBy(x: 1, y: 0.42)
                glow.fill(Path(ellipseIn: CGRect(x: -radius, y: -radius, width: radius * 2, height: radius * 2)),
                          with: .radialGradient(Gradient(colors: [DFColor.deep.opacity(0.62), DFColor.deep.opacity(0)]),
                                                center: .zero, startRadius: 0, endRadius: radius))
            }
            if let logo {
                Image(uiImage: logo)
                    .resizable()
                    .scaledToFit()
                    .frame(width: logoWidth)
                    .scaleEffect(0.94 + 0.06 * grow)
                    .opacity(grow)
                    .position(x: size.width / 2, y: middle)
            }
        }
    }

    /// 로고가 옮겨 간 정도(0~1): `since`부터 0.6초 동안 부드럽게.
    private nonisolated static func progress(since: Date, now: Date) -> CGFloat {
        let progress = CGFloat(min(1, max(0, now.timeIntervalSince(since) / 0.6)))
        return progress * progress * (3 - 2 * progress)
    }
}

/// 로딩 화면 사진 타일의 자리와 크기 계산(그리기와 떼어 시험한다). Android `LaunchMosaic`과 같다.
/// 화면 폭을 3칸으로 나눈 정사각형 칸을 맨 윗줄부터 채운다(맨 아랫줄은 화면 밖으로 조금 잘린다).
/// 아랫줄부터 한 줄씩 늦게, 같은 줄 안에서는 칸마다 조금씩 엇갈려 타일이 칸 가운데에서 커진다.
struct LaunchMosaic {
    /// 로딩 화면 사진 36장(실제 스포츠 사진, 종목마다 하나). 그림은 `contracts/snack/splash/tile-<종목>.jpg`
    /// (무료 사진을 사람 둘레로 정사각형으로 잘라 남색으로 물들인 것, 출처는 `contracts/snack/README.md`).
    static let photoIDs = [
        "sprint", "basketball", "boxing", "surfing", "skateboard", "climbing", "cycling", "mtb", "soccer",
        "tennis", "volleyball", "beach-volleyball", "baseball", "hurdles", "high-jump", "pole-vault", "swimming",
        "rhythmic", "kettlebell", "diving", "rowing", "kayak", "ski", "snowboard", "figure-skating",
        "speed-skating", "martial-arts", "judo", "fencing", "badminton", "golf", "breakdance", "trail-running",
        "jump-rope", "parkour", "rugby",
    ]

    /// 한 번 켤 때 쓰는 사진 수: 3칸 × 8줄까지 한 화면에 같은 사진이 두 번 나오지 않는다.
    static let perLaunch = 24

    /// 이번에 켠 앱의 타일 사진 차례(맨 윗줄 왼쪽부터): 36장에서 겹치지 않게 골라 섞는다.
    /// 앱을 켤 때마다 달라지고, 로딩·로그인 화면은 같은 차례를 쓴다.
    static let tileIDs = Array(photoIDs.shuffled().prefix(perLaunch))

    static func fileName(_ photoID: String) -> String { "tile-\(photoID).jpg" }

    /// 1번 로고(흰색, 투명 바탕).
    static let logoFileName = "splash-logo.png"

    /// 타일 시각의 0초: 무대를 처음 그린 때(앱을 연 때). 로딩·로그인 화면이 같이 쓴다.
    static let origin = Date.now

    static let columns = 3
    /// 타일 사이 틈(pt).
    static let gap: CGFloat = 2
    /// 맨 아랫줄 타일이 커지기 시작하는 때(로고가 나타나는 동안).
    static let start: TimeInterval = 0.2
    /// 한 줄 위로 갈 때마다 늦어지는 시간.
    static let rowDelay: TimeInterval = 0.15
    /// 같은 줄 안에서 칸마다 엇갈리는 시간의 최대.
    static let jitter: TimeInterval = 0.2
    /// 타일 하나가 다 커지는 데 걸리는 시간.
    static let growTime: TimeInterval = 0.4
    /// 칸마다 엇갈리는 정도(0~1, `jitter`에 곱한다). 9칸마다 되풀이한다.
    static let offsets: [Double] = [0, 0.6, 0.3, 0.85, 0.15, 0.7, 0.45, 1, 0.25]
    /// 이때면 어느 휴대폰 화면(10줄까지)에서도 타일이 다 찬다.
    static let settleTime: TimeInterval = 2.2

    struct Tile: Equatable {
        /// `tileIDs`에서 몇 번째 사진인지.
        let photo: Int
        /// 칸(틈 포함).
        let cell: CGRect
        /// 지금 크기(0~1). 칸 가운데를 기준으로 커진다.
        let scale: CGFloat
    }

    let width: CGFloat
    let height: CGFloat

    /// 칸 한 변(pt).
    var side: CGFloat { width / CGFloat(Self.columns) }

    var rows: Int { side > 0 ? Int((height / side).rounded(.up)) : 0 }

    /// 마지막 타일이 다 커지는 때.
    var finishTime: TimeInterval {
        Self.start + Double(max(0, rows - 1)) * Self.rowDelay + Self.jitter + Self.growTime
    }

    /// 그 순간 모든 칸의 타일(아직 안 나온 타일은 크기 0).
    func tiles(at time: TimeInterval) -> [Tile] {
        var tiles: [Tile] = []
        for row in 0..<rows {
            for column in 0..<Self.columns {
                let index = row * Self.columns + column
                let begin = Self.start + Double(rows - 1 - row) * Self.rowDelay
                    + Self.offsets[index % Self.offsets.count] * Self.jitter
                let progress = min(1, max(0, (time - begin) / Self.growTime))
                tiles.append(Tile(photo: index % Self.tileIDs.count,
                                  cell: CGRect(x: CGFloat(column) * side, y: CGFloat(row) * side, width: side, height: side),
                                  scale: CGFloat(1 - pow(1 - progress, 3))))
            }
        }
        return tiles
    }
}
