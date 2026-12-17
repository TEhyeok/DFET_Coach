import SwiftUI

extension View {
    /// 안내에서 비출 곳으로 적는다. `active`가 false면 적지 않는다(넘기는 카드 중 보고 있는 한 장만 적을 때).
    func tutorialTarget(_ target: TutorialStep.Target, active: Bool = true) -> some View {
        modifier(TutorialTargetModifier(target: target, active: active))
    }
}

private struct TutorialTargetModifier: ViewModifier {
    let target: TutorialStep.Target
    let active: Bool
    @Environment(AppRouter.self) private var router

    func body(content: Content) -> some View {
        content.onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { frame in
            if active { router.tutorial.frames[target] = frame }
        }
    }
}

/// 처음 들어온 회원 기능 안내(이슈 #248). 화면을 어둡게 하고 지금 단계가 짚는 곳만 밝게 비춘다.
/// 비춘 곳을 눌러야 다음으로 가고(누른 곳의 원래 동작은 하지 않는다), 말풍선에서 언제든 건너뛴다.
/// 컬렉션 단계는 가운데 카드에서 뒷면 카드를 눌러 뒤집어 본다. Android `TutorialOverlay`와 같다.
struct TutorialOverlay: View {
    @Environment(AppRouter.self) private var router
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private let size = TutorialCollection.size(ExerciseCatalog.bundled)

    var body: some View {
        if let step = router.tutorial.step {
            GeometryReader { geo in
                let origin = geo.frame(in: .global).origin
                let hole = step.target
                    .flatMap { router.tutorial.frames[$0] }
                    .map { $0.offsetBy(dx: -origin.x, dy: -origin.y).insetBy(dx: -6, dy: -6) }
                ZStack(alignment: .topLeading) {
                    dim(hole: hole, in: geo.size)
                    if step == .collection {
                        CollectionTeaser(step: step, size: size,
                                         onNext: { router.tutorialTapped() },
                                         onSkip: { router.skipTutorial() })
                            .padding(.horizontal, 20)
                            .frame(width: geo.size.width, height: geo.size.height)
                    } else {
                        if let hole {
                            ring(hole)
                        }
                        bubble(step, hole: hole, in: geo)
                    }
                }
            }
            .ignoresSafeArea()
            .transition(.opacity)
        }
    }

    /// 어두운 막과 비춘 구멍. 구멍을 누르면 다음 단계, 나머지는 눌러도 아무 일이 없다.
    private func dim(hole: CGRect?, in size: CGSize) -> some View {
        Path { path in
            path.addRect(CGRect(origin: .zero, size: size))
            if let hole { path.addRoundedRect(in: hole, cornerSize: CGSize(width: 22, height: 22)) }
        }
        .fill(Color.black.opacity(0.72), style: FillStyle(eoFill: true))
        .contentShape(Rectangle())
        .onTapGesture(coordinateSpace: .local) { point in
            if let hole, hole.contains(point) { router.tutorialTapped() }
        }
        .accessibilityHidden(true)
    }

    /// 구멍 둘레의 라임 테두리. 숨 쉬듯 커졌다 작아진다(동작 줄이기면 멈춘다).
    private func ring(_ hole: CGRect) -> some View {
        RoundedRectangle(cornerRadius: 22)
            .stroke(DFColor.lime, lineWidth: 3)
            .frame(width: hole.width, height: hole.height)
            .phaseAnimator(reduceMotion ? [false] : [false, true]) { content, phase in
                content.scaleEffect(phase ? 1.03 : 1).opacity(phase ? 0.55 : 1)
            } animation: { _ in .easeInOut(duration: 0.9) }
            .position(x: hole.midX, y: hole.midY)
            .allowsHitTesting(false)
    }

    /// 말풍선: 구멍 위나 아래 넓은 쪽에 둔다. 둘 다 좁으면 화면 위쪽.
    private func bubble(_ step: TutorialStep, hole: CGRect?, in geo: GeometryProxy) -> some View {
        let height: CGFloat = 196
        let top = geo.safeAreaInsets.top + 12
        let y: CGFloat
        if let hole {
            let above = hole.minY - 16 - top
            let below = geo.size.height - geo.safeAreaInsets.bottom - hole.maxY - 16
            if below >= height, below >= above {
                y = hole.maxY + 16
            } else if above >= height {
                y = hole.minY - 16 - height
            } else {
                y = top
            }
        } else {
            y = (geo.size.height - height) / 2
        }
        return TutorialBubble(step: step, size: size, onSkip: { router.skipTutorial() },
                              onNext: hole == nil ? { router.tutorialTapped() } : nil)
            .frame(height: height, alignment: .top)
            .padding(.horizontal, 20)
            .offset(y: y)
    }
}

/// 단계 번호, 제목, 글, 누를 곳 안내, 건너뛰기. 비출 곳을 못 찾으면 '다음' 버튼을 단다.
private struct TutorialBubble: View {
    let step: TutorialStep
    let size: (packs: Int, cards: Int)
    let onSkip: () -> Void
    let onNext: (() -> Void)?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            TutorialHeader(step: step, onSkip: onSkip)
            Text(step.title)
                .font(.system(size: 20, weight: .black))
                .kerning(-0.4)
                .foregroundStyle(DFColor.ink)
                .padding(.top, 8)
            Text(step.body(packs: size.packs, cards: size.cards))
                .font(.system(size: 14.5, weight: .medium))
                .foregroundStyle(DFColor.mute)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 6)
            if let onNext {
                Button("다음", action: onNext)
                    .buttonStyle(PrimaryButtonStyle())
                    .padding(.top, 14)
            } else {
                Text(step.hint)
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(DFColor.lime, in: Capsule())
                    .padding(.top, 14)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .shadow(color: .black.opacity(0.25), radius: 16, y: 6)
        .accessibilityElement(children: .contain)
    }
}

/// 맨 위 줄: '1/5'와 건너뛰기.
private struct TutorialHeader: View {
    let step: TutorialStep
    let onSkip: () -> Void

    var body: some View {
        HStack {
            Text("\(step.rawValue + 1)/\(TutorialStep.allCases.count)")
                .font(.system(size: 13, weight: .bold))
                .monospacedDigit()
                .foregroundStyle(DFColor.mute)
            Spacer(minLength: 0)
            Button("건너뛰기", action: onSkip)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(DFColor.mute)
                .frame(minHeight: 32)
        }
    }
}

/// 컬렉션 맛보기: 뒷면 카드 6장을 누르면 차례로 뒤집혀 흐린 사진과 이름 자리로 채워지고, 막대가 끝까지 찬다.
/// 사진은 흐리게 가리고 이름은 빈 막대라 어떤 동작인지는 보이지 않는다.
private struct CollectionTeaser: View {
    let step: TutorialStep
    let size: (packs: Int, cards: Int)
    let onNext: () -> Void
    let onSkip: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var turned = 0

    private let ids = TutorialCollection.teaserIDs(ExerciseCatalog.bundled)
    private var full: Bool { turned >= ids.count }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            TutorialHeader(step: step, onSkip: onSkip)
            Text(step.title)
                .font(.system(size: 22, weight: .black))
                .kerning(-0.4)
                .foregroundStyle(DFColor.ink)
                .padding(.top, 8)
            Text(step.body(packs: size.packs, cards: size.cards))
                .font(.system(size: 14.5, weight: .medium))
                .foregroundStyle(DFColor.mute)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 6)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
                ForEach(Array(ids.enumerated()), id: \.offset) { index, id in
                    TeaserCard(exerciseID: id, face: index < turned, reduceMotion: reduceMotion)
                }
            }
            .padding(.top, 16)
            .contentShape(Rectangle())
            .onTapGesture(perform: flip)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(full ? "다 모은 카드 \(ids.count)장, 동작은 가려져 있어요" : "뒷면 카드 \(ids.count)장")
            .accessibilityAddTraits(full ? [] : .isButton)
            .accessibilityAction { flip() }
            DFProgressBar(value: full ? size.cards : 0, total: size.cards, track: DFColor.border, tip: full)
                .animation(.easeOut(duration: 0.6), value: full)
                .padding(.top, 16)
            Text("모은 카드 \(full ? size.cards : 0)/\(size.cards)")
                .font(.system(size: 13, weight: .medium))
                .monospacedDigit()
                .foregroundStyle(DFColor.mute)
                .contentTransition(.numericText())
                .padding(.top, 8)
            if full {
                Button("다음", action: onNext)
                    .buttonStyle(PrimaryButtonStyle())
                    .padding(.top, 14)
            } else {
                Text(step.hint)
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(DFColor.lime, in: Capsule())
                    .padding(.top, 14)
            }
        }
        .padding(18)
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.hero))
        .shadow(color: .black.opacity(0.25), radius: 16, y: 6)
    }

    /// 한 장씩 차례로 뒤집는다.
    private func flip() {
        guard turned == 0 else { return }
        Task { @MainActor in
            for index in ids.indices {
                withAnimation(reduceMotion ? .easeOut(duration: 0.2) : .easeInOut(duration: 0.45)) { turned = index + 1 }
                try? await Task.sleep(for: .milliseconds(reduceMotion ? 40 : 110))
            }
        }
    }
}

/// 맛보기 카드 한 장. 뒷면은 수집 카드와 같은 남색 뒷면과 '?', 앞면은 흐린 사진 + 이름 자리 막대.
private struct TeaserCard: View {
    let exerciseID: String
    let face: Bool
    let reduceMotion: Bool

    var body: some View {
        ZStack {
            back.opacity(face ? 0 : 1)
            front
                .opacity(face ? 1 : 0)
                .rotation3DEffect(.degrees(reduceMotion ? 0 : 180), axis: (x: 0, y: 1, z: 0))
        }
        .aspectRatio(0.62, contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .rotation3DEffect(.degrees(face && !reduceMotion ? 180 : 0), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
    }

    private var back: some View {
        CardBack()
            .overlay {
                Text("?")
                    .font(.system(size: 26, weight: .heavy))
                    .foregroundStyle(Color.white.opacity(0.3))
            }
    }

    private var front: some View {
        VStack(alignment: .leading, spacing: 6) {
            PhotoFill(name: DFPhoto.move(exerciseID), alignment: .top)
                .blur(radius: 9, opaque: true)
                .overlay(DFColor.navy.opacity(0.25))
                .aspectRatio(4 / 5, contentMode: .fit)
                .clipped()
            VStack(alignment: .leading, spacing: 5) {
                Capsule().fill(DFColor.line).frame(height: 7).padding(.trailing, 14)
                Capsule().fill(DFColor.line).frame(width: 28, height: 6)
            }
            .padding(.horizontal, 8)
            Spacer(minLength: 0)
        }
        .background(Color.white)
        .overlay(alignment: .topTrailing) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 16, weight: .bold))
                .foregroundStyle(DFColor.ink, DFColor.lime)
                .padding(6)
        }
    }
}
