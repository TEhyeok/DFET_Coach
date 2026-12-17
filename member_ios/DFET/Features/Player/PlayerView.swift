import SwiftUI
import UIKit

/// 회원 #4 스낵 플레이어. GetSet 시안: 전체 화면 카운트다운 → 동작 진행(동작마다 타이머, 끝나면 저절로 다음) → 라임 완료 화면.
struct PlayerView: View {
    @State var model: PlayerModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @Environment(AppRouter.self) private var router
    @State private var confirmQuit = false
    @State private var resumeAfterDialog = false
    /// 신호음·음성 안내(이슈 #236). 내 정보의 '소리와 진동'에서 따로 끈다.
    @State private var sounds = CueSounds()
    @AppStorage(CueSettings.soundKey) private var soundOn = true
    @AppStorage(CueSettings.voiceKey) private var voiceOn = true
    @AppStorage(CueSettings.vibrationKey) private var vibrationOn = true

    var body: some View {
        ZStack {
            switch model.phase {
            case .loading:
                DFColor.black.ignoresSafeArea()
                ProgressView().tint(.white)
            case .notFound:
                notFound
            case .countdown:
                CountdownScreen(model: model, onClose: { dismiss() })
            case .running:
                RunScreen(model: model, onClose: askQuit)
            case .done:
                DoneScreen(
                    model: model,
                    onHome: {
                        router.goHome()
                        dismiss()
                    },
                    onAlarms: {
                        router.alarmSettingsAfterPlayer = true
                        dismiss()
                    }
                )
            }
        }
        .statusBarHidden(model.phase != .done)
        .task { await model.load() }
        .task(id: model.isTicking) { await tickWhileRunning() }
        .onChange(of: scenePhase) { _, phase in
            // 앱을 벗어나면 멈춘다. 돌아와서 '계속하기'를 누른다.
            if phase != .active { model.pause() }
        }
        .onAppear { UIApplication.shared.isIdleTimerDisabled = true }
        .onDisappear {
            UIApplication.shared.isIdleTimerDisabled = false
            sounds.stop()
            model.closed()
        }
        .onChange(of: model.cueSnapshot) { old, new in
            guard let routine = model.routine,
                  let cue = PlayerCues.cue(from: old, to: new, routine: routine, slot: model.slot) else { return }
            sounds.play(cue, sound: soundOn, voice: voiceOn)
        }
        .onChange(of: model.isPaused) { _, paused in
            if paused { sounds.stop() }
        }
        // 알림(alert)으로 띄운다: iOS 26에서 confirmationDialog는 팝오버로 떠 취소 쪽 버튼이 빠질 수 있다(내 정보에서 확인).
        .alert("운동을 그만할까요?", isPresented: $confirmQuit) {
            Button("그만하기", role: .destructive) { dismiss() }
            Button("계속하기", role: .cancel) {}
        } message: {
            Text("지금 그만두면 이번 스낵은 기록에 남지 않아요.")
        }
        .onChange(of: confirmQuit) { _, open in
            if !open, resumeAfterDialog { model.resume() }
        }
        // 햅틱: 카운트다운 숫자마다 톡, 시작에 쿵, 동작·쉬는 시간이 끝나기 3초 전부터 초마다 톡, 바뀔 때 쿵,
        // 멈춤·계속은 딸깍, 다 하면 성공, 저장 실패는 오류. 내 정보에서 진동을 끄면 모두 내지 않는다(이슈 #236).
        .sensoryFeedback(.impact(weight: .light), trigger: model.countdownNumber) { _, _ in
            vibrationOn && model.phase == .countdown
        }
        .sensoryFeedback(.impact(weight: .medium), trigger: model.phase == .running) { _, running in vibrationOn && running }
        .sensoryFeedback(.impact(weight: .light), trigger: model.finalSeconds) { _, seconds in vibrationOn && seconds > 0 }
        .sensoryFeedback(.impact(weight: .medium), trigger: model.segmentIndex) { _, _ in vibrationOn }
        .sensoryFeedback(.selection, trigger: model.isPaused) { _, _ in vibrationOn && model.phase == .running }
        .sensoryFeedback(.success, trigger: model.phase == .done) { _, _ in vibrationOn }
        .sensoryFeedback(.error, trigger: model.saveError != nil) { _, failed in vibrationOn && failed }
    }

    private var notFound: some View {
        VStack(spacing: 16) {
            Text("이 스낵을 찾지 못했어요. 홈에서 다시 열어 주세요.")
                .font(.system(size: 16, weight: .medium))
                .foregroundStyle(DFColor.onDark)
                .multilineTextAlignment(.center)
            Button("닫기") { dismiss() }
                .buttonStyle(LimeButtonStyle())
                .frame(width: 160)
        }
        .padding(DFSpace.l)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(DFColor.black.ignoresSafeArea())
    }

    private func askQuit() {
        resumeAfterDialog = !model.isPaused
        model.pause()
        confirmQuit = true
    }

    /// 0.1초마다 실제로 흐른 시간을 모델에 넘긴다. 멈추면(`isTicking` false) 이 작업이 끝난다.
    private func tickWhileRunning() async {
        guard model.isTicking else { return }
        let clock = ContinuousClock()
        var last = clock.now
        while !Task.isCancelled, model.isTicking {
            try? await Task.sleep(for: .milliseconds(100))
            if Task.isCancelled { break }
            let now = clock.now
            let elapsed = now - last
            last = now
            await model.tick(Double(elapsed.components.seconds) + Double(elapsed.components.attoseconds) / 1e18)
        }
    }
}

/// 위쪽 줄: 닫기(X)와 가운데 제목.
private struct PlayerHeader: View {
    let title: String
    let onClose: () -> Void
    var closeLabel = "닫기"

    var body: some View {
        HStack {
            Button(action: onClose) {
                Image(systemName: "xmark")
                    .font(.system(size: 19, weight: .semibold))
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel(closeLabel)
            Spacer()
            Text(title)
                .font(.system(size: 14, weight: .medium))
                .monospacedDigit()
                .foregroundStyle(DFColor.onNavyMuted)
            Spacer()
            Color.clear.frame(width: 44, height: 44)
        }
        .foregroundStyle(.white)
    }
}

// MARK: 카운트다운

private struct CountdownScreen: View {
    let model: PlayerModel
    let onClose: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            PlayerHeader(title: model.title, onClose: onClose)
            Spacer(minLength: 16)
            ZStack {
                Circle().stroke(Color.white.opacity(0.08), lineWidth: 6)
                Circle()
                    .trim(from: 0, to: CGFloat(model.countdownLeft / PlayerModel.countdownSeconds))
                    .stroke(DFColor.lime, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .animation(.linear(duration: 0.1), value: model.countdownLeft)
                Text("\(model.countdownNumber)")
                    .font(.system(size: 150, weight: .black))
                    .monospacedDigit()
                    .foregroundStyle(DFColor.lime)
                    .contentTransition(.numericText(countsDown: true))
                    .animation(.snappy, value: model.countdownNumber)
            }
            .frame(width: 240, height: 240)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(model.countdownNumber)초 뒤 시작")
            if let first = model.routine?.moves.first {
                Text("첫 동작 · 1/\(model.moveCount)")
                    .font(.system(size: 15, weight: .medium))
                    .foregroundStyle(DFColor.onNavyMuted)
                    .padding(.top, 34)
                Text(first.exercise.title)
                    .font(.system(size: 26, weight: .black))
                    .foregroundStyle(.white)
                    .padding(.top, 6)
            }
            Spacer(minLength: 16)
            if let first = model.routine?.moves.first {
                startCard(first)
            }
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 12)
        .background(DFGradient.countdown.ignoresSafeArea())
    }

    private func startCard(_ move: Routine.Move) -> some View {
        HStack(spacing: 14) {
            PhotoFill(name: DFPhoto.move(move.exercise.id))
                .frame(width: 44, height: 55)
                .clipShape(RoundedRectangle(cornerRadius: 10))
            VStack(alignment: .leading, spacing: 3) {
                Text("\(move.prescription) · \(move.levelLabel)")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(DFColor.onDarkFaint)
                Text(move.exercise.steps.first ?? move.exercise.title)
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(.white)
                    .lineLimit(2)
            }
            Spacer(minLength: 8)
            Button("바로 시작") { model.startNow() }
                .font(.system(size: 14, weight: .bold))
                .foregroundStyle(DFColor.lime)
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 16)
        .background(Color.white.opacity(0.06), in: RoundedRectangle(cornerRadius: DFRadius.tile))
    }
}

// MARK: 동작 진행

private struct RunScreen: View {
    let model: PlayerModel
    let onClose: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            progressBars
                .padding(.horizontal, 20)
                .padding(.top, 10)
            PlayerHeader(title: "\(model.name) · 남은 시간 \(model.remainingText)", onClose: onClose, closeLabel: "그만하기")
                .padding(.horizontal, 12)
            stage
            info.padding(.top, 18)
            nextRow.padding(.top, 20)
            controls.padding(.top, 12)
        }
        .background(DFColor.black.ignoresSafeArea())
    }

    /// 동작 영상(앱에 넣은 영상이 있는 동작) 또는 사진. 남는 높이를 모두 쓴다. 쉬는 동안은 다음 동작을 보여 준다.
    private var stage: some View {
        ZStack {
            figure
                // 사진과 흐린 양옆을 한 장으로 합친 뒤 흐리게 한다(따로 흐려지면 양옆만 더 어두워진다).
                .compositingGroup()
                .opacity(model.isPaused ? 0.45 : model.isResting ? 0.6 : 1)
            if model.isPaused || model.isResting {
                Text(model.isPaused ? "일시정지" : "휴식")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(Color.black.opacity(0.4), in: Capsule())
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        // 밝은 스튜디오 사진이 검은 화면에 띠처럼 걸리지 않게 둥근 카드로 넣는다.
        .clipShape(RoundedRectangle(cornerRadius: DFRadius.hero))
        .padding(.horizontal, 20)
        .padding(.top, 6)
        .animation(.easeOut(duration: 0.3), value: model.focusMove?.exercise.id)
    }

    @ViewBuilder
    private var figure: some View {
        if let move = model.focusMove {
            if let url = DFVideo.url(for: move.exercise, level: move.level) {
                // 일시정지하면 영상도 멈춘다(이슈 #218).
                ExerciseVideo(url: url, playing: !model.isPaused)
                    .id(move.exercise.id)
                    .transition(.opacity)
            } else {
                PhotoFit(name: DFPhoto.move(move.exercise.id))
                    .id(move.exercise.id)
                    .transition(.opacity)
            }
        }
    }

    private var progressBars: some View {
        HStack(spacing: 6) {
            ForEach(0..<model.moveCount, id: \.self) { index in
                GeometryReader { geometry in
                    Capsule().fill(Color.white.opacity(0.15))
                        .overlay(alignment: .leading) {
                            Capsule().fill(DFColor.lime)
                                .frame(width: geometry.size.width * CGFloat(model.run.moveProgress(index)))
                        }
                }
                .frame(height: 4)
            }
        }
        .accessibilityHidden(true)
    }

    private var info: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 6) {
                Text(caption)
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(DFColor.lime)
                if let move = model.focusMove {
                    Text(move.exercise.title)
                        .font(.system(size: 30, weight: .black))
                        .kerning(-0.8)
                        .foregroundStyle(.white)
                        .lineLimit(2)
                        .minimumScaleFactor(0.7)
                    Text(prescription(move))
                        .font(.system(size: 15, weight: .heavy))
                        .monospacedDigit()
                        .foregroundStyle(DFColor.lime)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                    if let level = move.levelText {
                        Text(level)
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(.white)
                            .lineLimit(1)
                            .minimumScaleFactor(0.8)
                    }
                }
                if let tip = model.tip {
                    Text(tip)
                        .font(.system(size: 15))
                        .foregroundStyle(DFColor.onNavyMuted)
                        .lineLimit(3)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 0)
            if let position = model.run.position {
                TimerRing(remaining: position.length > 0 ? position.remaining / position.length : 0,
                          seconds: position.secondsLeft, resting: model.isResting)
            }
        }
        .padding(.horizontal, 20)
    }

    /// "동작 1/3 · 세트 1/2 · 1단계". 쉬는 중이면 "휴식 · 다음 세트 2/2" 또는 "휴식 · 다음 동작 2/3".
    private var caption: String {
        let number = "\(model.focusIndex + 1)/\(model.moveCount)"
        guard let move = model.focusMove else { return "동작 \(number)" }
        let set = "\(model.focusSet)/\(move.sets)"
        if model.isResting { return model.focusSet > 1 ? "휴식 · 다음 세트 \(set)" : "휴식 · 다음 동작 \(number)" }
        return move.sets > 1 ? "동작 \(number) · 세트 \(set) · \(move.levelLabel)" : "동작 \(number) · \(move.levelLabel)"
    }

    /// "25초 × 2세트 · 휴식 15초". 뒤에 쉬는 시간이 없으면 쉬는 시간은 뺀다.
    private func prescription(_ move: Routine.Move) -> String {
        let rest = model.run.restSeconds
        return rest > 0 && model.upNext != .finish ? "\(move.prescription) · 휴식 \(rest)초" : move.prescription
    }

    @ViewBuilder
    private var nextRow: some View {
        HStack(spacing: 14) {
            switch model.upNext {
            case let .set(move, number):
                upNextRow(move, title: "\(move.exercise.title) · \(number)세트", amount: "\(move.seconds)초")
            case let .move(next):
                upNextRow(next, title: next.exercise.title, amount: next.prescription)
            case .finish:
                Image(systemName: "flag.checkered")
                    .font(.system(size: 20))
                    .foregroundStyle(DFColor.onDarkFaint)
                    .frame(width: 40, height: 40)
                VStack(alignment: .leading, spacing: 2) {
                    Text("마지막 동작")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(DFColor.onDarkFaint)
                    Text("이 동작을 마치면 끝이에요")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(.white)
                }
                Spacer(minLength: 0)
            }
        }
        .padding(.vertical, 16)
        .overlay(alignment: .top) {
            Rectangle().fill(Color.white.opacity(0.08)).frame(height: 1)
        }
        .padding(.horizontal, 20)
        .accessibilityElement(children: .combine)
    }

    /// 다음 세트나 다음 동작 한 줄: 사진, "다음 · 휴식 15초 뒤", 이름, 시간.
    @ViewBuilder
    private func upNextRow(_ move: Routine.Move, title: String, amount: String) -> some View {
        PhotoFill(name: DFPhoto.move(move.exercise.id))
            .frame(width: 40, height: 50)
            .clipShape(RoundedRectangle(cornerRadius: 10))
        VStack(alignment: .leading, spacing: 2) {
            Text(restText)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(DFColor.onDarkFaint)
            Text(title)
                .font(.system(size: 16, weight: .bold))
                .foregroundStyle(.white)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        Spacer(minLength: 8)
        Text(amount)
            .font(.system(size: 15, weight: .bold))
            .monospacedDigit()
            .foregroundStyle(DFColor.onDarkFaint)
    }

    private var restText: String {
        let rest = model.run.restSeconds
        return rest > 0 ? "다음 · 휴식 \(rest)초 뒤" : "다음"
    }

    private var skipLabel: String {
        if model.isResting { return "쉬는 시간 넘기기" }
        if case .set = model.upNext { return "다음 세트로 넘기기" }
        return "다음 동작으로 넘기기"
    }

    private var controls: some View {
        HStack(spacing: 10) {
            Button(action: onClose) {
                Image(systemName: "xmark")
                    .font(.system(size: 19, weight: .semibold))
                    .frame(width: 62, height: 62)
                    .background(Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: DFRadius.tile))
            }
            .foregroundStyle(.white)
            .accessibilityLabel("그만하기")
            Button {
                model.togglePause()
            } label: {
                Label(model.isPaused ? "계속하기" : "일시정지", systemImage: model.isPaused ? "play.fill" : "pause.fill")
                    .font(.system(size: 18, weight: .black))
            }
            .buttonStyle(LimeButtonStyle(height: 62, radius: DFRadius.tile))
            Button {
                Task { await model.skip() }
            } label: {
                Text("다음")
                    .font(.system(size: 13, weight: .bold))
                    .frame(width: 62, height: 62)
                    .background(Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: DFRadius.tile))
            }
            .foregroundStyle(.white)
            .accessibilityLabel(skipLabel)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
    }
}

/// 동작 타이머: 남은 비율만큼 라임 호, 가운데 남은 초. 쉬는 중이면 흰 호에 '휴식'.
private struct TimerRing: View {
    /// 1(시작) → 0(끝).
    let remaining: Double
    let seconds: Int
    var resting = false

    var body: some View {
        ZStack {
            Circle().stroke(Color.white.opacity(0.1), lineWidth: 7)
            Circle()
                .trim(from: 0, to: CGFloat(remaining))
                .stroke(resting ? Color.white.opacity(0.85) : DFColor.lime, style: StrokeStyle(lineWidth: 7, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .animation(.linear(duration: 0.1), value: remaining)
            VStack(spacing: -2) {
                Text("\(seconds)")
                    .font(.system(size: 44, weight: .black))
                    .monospacedDigit()
                    .contentTransition(.numericText(countsDown: true))
                Text(resting ? "휴식" : "초").font(.system(size: 12, weight: .medium)).foregroundStyle(DFColor.onNavyMuted)
            }
            .foregroundStyle(.white)
        }
        .frame(width: 118, height: 118)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(resting ? "휴식 \(seconds)초 남음" : "\(seconds)초 남음")
    }
}

// MARK: 완료

private struct DoneScreen: View {
    let model: PlayerModel
    let onHome: () -> Void
    let onAlarms: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                badge.padding(.top, 36)
                Text(titleText)
                    .font(.system(size: 30, weight: .black))
                    .kerning(-0.8)
                    .multilineTextAlignment(.center)
                    .foregroundStyle(DFColor.ink)
                    .padding(.top, 30)
                    .accessibilityAddTraits(.isHeader)
                if let routine = model.routine {
                    Text(routine.moves.map(\.exercise.title).joined(separator: ", ") + " · \(routine.minutes)분")
                        .font(.system(size: 15, weight: .medium))
                        .foregroundStyle(DFColor.onLime)
                        .multilineTextAlignment(.center)
                        .padding(.top, 10)
                }
                // 늦게 시작한 시간대 스낵은 기록만 남고 동작 카드는 열리지 않는다(이슈 #216).
                if model.opensCards == false {
                    Text(CardUnlock.lateText)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(DFColor.ink)
                        .multilineTextAlignment(.center)
                        .padding(.top, 10)
                }
                if let error = model.saveError {
                    VStack(spacing: 8) {
                        Text(error)
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(Color(hex: 0x8A1C12))
                            .multilineTextAlignment(.center)
                        Button("다시 저장") { Task { await model.retrySave() } }
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(DFColor.ink)
                    }
                    .padding(.top, 14)
                }
                // 이번 스낵으로 처음 연 동작 카드가 한 장씩 뒤집힌다(이슈 #207). 없으면 이 자리가 없다.
                if !model.newCards.isEmpty {
                    NewCards(cards: model.newCards).padding(.top, 24)
                }
                stats.padding(.top, 26)
                if let summary = model.summary {
                    weekRow(summary.week).padding(.top, 22)
                }
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 16)
        }
        .scrollBounceBehavior(.basedOnSize)
        .safeAreaInset(edge: .bottom, spacing: 0) { buttons }
        .background {
            ZStack(alignment: .top) {
                DFColor.lime.ignoresSafeArea()
                // 배지 가운데(위 여백 36 + 반지름 118)에서 한 번 터지는 옅은 색종이. 동작 줄이기를 켜면 없다.
                if !reduceMotion { ConfettiBurst(originY: 36 + 118) }
            }
        }
    }

    private var titleText: String {
        let first = model.slot.map { "\($0.label) 스낵 끝!" } ?? "\(model.routine?.title ?? "운동") 끝!"
        guard let summary = model.summary else { return first }
        let second = summary.streak >= 2 ? "\(summary.streak)일 연속이에요" : "좋은 시작이에요"
        return first + "\n" + second
    }

    private var badge: some View {
        let summary = model.summary
        let isSlot = model.slot != nil && (summary?.plannedSlots ?? 0) > 0
        let big = isSlot ? "\(summary?.doneSlots ?? 0)/\(summary?.plannedSlots ?? 0)" : "\(summary?.todayCount ?? 1)"
        return ZStack {
            Circle()
                .stroke(DFColor.ink.opacity(0.35), style: StrokeStyle(lineWidth: 2, dash: [4, 5]))
                .frame(width: 236, height: 236)
            Circle()
                .fill(DFColor.ink)
                .frame(width: 196, height: 196)
            VStack(spacing: 4) {
                Text(big)
                    .font(.system(size: 64, weight: .black))
                    .monospacedDigit()
                    .foregroundStyle(DFColor.lime)
                Text(isSlot ? "오늘 스낵" : "오늘 한 운동")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(.white)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(isSlot ? "오늘 스낵 \(big)" : "오늘 한 운동 \(big)번")
    }

    private var stats: some View {
        HStack(spacing: 0) {
            stat(model.activeText, "운동 시간")
            divider
            stat(model.summary.map { "\($0.streak)" } ?? "-", "연속 일수")
            divider
            stat(model.summary.map { "\($0.weekCount)" } ?? "-", "이번 주")
        }
        .padding(.vertical, 16)
        .background(DFColor.ink.opacity(0.06), in: RoundedRectangle(cornerRadius: DFRadius.tile))
    }

    private var divider: some View {
        Rectangle().fill(DFColor.ink.opacity(0.1)).frame(width: 1, height: 44)
    }

    private func stat(_ value: String, _ label: String) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.system(size: 24, weight: .black))
                .monospacedDigit()
                .foregroundStyle(DFColor.ink)
            Text(label)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(DFColor.onLimeMuted)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    private func weekRow(_ week: [SnackStats.Day]) -> some View {
        HStack(spacing: 0) {
            ForEach(week, id: \.key) { day in
                VStack(spacing: 7) {
                    weekDot(day)
                    Text(day.label)
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(DFColor.ink)
                }
                .frame(maxWidth: .infinity)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("\(day.label)요일 \(day.done ? "했어요" : "안 했어요")")
            }
        }
    }

    @ViewBuilder
    private func weekDot(_ day: SnackStats.Day) -> some View {
        ZStack {
            if day.isToday {
                Circle().stroke(DFColor.ink, lineWidth: 2).frame(width: 36, height: 36)
            }
            if day.done {
                Circle().fill(DFColor.ink).frame(width: day.isToday ? 28 : 32, height: day.isToday ? 28 : 32)
            } else {
                Circle()
                    .stroke(DFColor.ink.opacity(day.isToday ? 1 : 0.25), lineWidth: 1.5)
                    .frame(width: day.isToday ? 28 : 32, height: day.isToday ? 28 : 32)
            }
        }
        .frame(width: 36, height: 36)
    }

    private var buttons: some View {
        VStack(spacing: 4) {
            if let summary = model.summary, !summary.alarmsOn {
                Button(action: onAlarms) {
                    Label("운동 알림 받기", systemImage: "bell")
                }
                .buttonStyle(PrimaryButtonStyle())
                Button("홈으로", action: onHome)
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                    .frame(minHeight: 44)
            } else {
                if let next = model.summary?.next {
                    Label("\(next.time.text) \(next.slot.label) 스낵 알림이 와요", systemImage: "bell")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(DFColor.onLime)
                        .padding(.bottom, 8)
                }
                Button("홈으로", action: onHome)
                    .buttonStyle(PrimaryButtonStyle())
                    .padding(.bottom, 8)
            }
        }
        .padding(.horizontal, 20)
        .padding(.top, 8)
        .background(DFColor.lime)
    }
}

// MARK: 새 카드

/// 완료 화면 '새 카드 N장'(이슈 #207): 이번 스낵으로 처음 연 동작 카드가 뒷면(코드와 ?)에서 앞면(사진과 이름)으로
/// 한 장씩 뒤집히고, 앞면이 될 때마다 가볍게 톡. 동작 줄이기를 켜면 뒤집지 않고 앞면으로 보인다. Android `NewCards`와 같다.
private struct NewCards: View {
    /// 첫 카드가 돌기 전 기다림, 뒷면이 옆으로 눕기까지, 앞면이 돌아오기까지, 다음 카드까지(초).
    static let delay = 0.5
    static let half = 0.16
    static let back = 0.2
    static let gap = 0.12

    let cards: [Exercise]
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// 앞면으로 바뀐 카드 수(앞에서부터).
    @State private var opened = 0
    /// 지금 도는 카드와 그 y축 각도(도). 90도에서 앞면으로 바꾸고 -90도에서 0도로 돌아온다.
    @State private var turning: Int?
    @State private var angle = 0.0

    var body: some View {
        VStack(spacing: 12) {
            Text("새 카드 \(cards.count)장")
                .font(.system(size: 17, weight: .black))
                .foregroundStyle(DFColor.ink)
            HStack(alignment: .top, spacing: 8) {
                ForEach(Array(cards.enumerated()), id: \.element.id) { index, exercise in
                    CollectionCard(exercise: exercise, collected: reduceMotion || index < opened)
                        .rotation3DEffect(.degrees(index == turning ? angle : 0), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
                        .frame(maxWidth: 96)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("새 카드 \(cards.count)장, " + cards.map(\.title).joined(separator: ", "))
        .sensoryFeedback(.impact(weight: .light), trigger: opened) { old, new in new > old }
        .task { await flip() }
    }

    private func flip() async {
        guard !reduceMotion, await pause(Self.delay) else { return }
        for index in cards.indices {
            turning = index
            withAnimation(.easeIn(duration: Self.half)) { angle = 90 }
            guard await pause(Self.half) else { return }
            var instant = Transaction()
            instant.disablesAnimations = true
            withTransaction(instant) {
                opened = index + 1
                angle = -90
            }
            // 옆으로 누운 -90도를 한 번 그린 뒤 돌린다. 같은 순간에 돌리면 90도에서 거꾸로 돌아온다.
            guard await pause(0.02) else { return }
            withAnimation(.easeOut(duration: Self.back)) { angle = 0 }
            guard await pause(Self.back + Self.gap) else { return }
        }
        turning = nil
    }

    /// 기다렸으면 true. 화면이 사라져 작업이 취소되면 false.
    private func pause(_ seconds: Double) async -> Bool {
        (try? await Task.sleep(for: .seconds(seconds))) != nil
    }
}

// MARK: 완료 색종이

/// 완료 화면 뒤에서 배지 가운데부터 한 번 터지는 옅은 색종이(잉크·흰색, 2.6초). 누르기와 읽어 주기에서 빠진다.
/// 조각은 고정한 씨앗으로 만들어 Android `ConfettiBurst`와 같은 모양으로 터진다.
private struct ConfettiBurst: View {
    /// 터지는 곳: 화면 위(안전 영역 위쪽)에서부터의 거리.
    let originY: CGFloat
    @State private var start = Date.now
    @State private var finished = false

    var body: some View {
        if !finished {
            TimelineView(.animation) { context in
                Canvas { ctx, size in
                    let t = context.date.timeIntervalSince(start)
                    let origin = CGPoint(x: size.width / 2, y: originY)
                    for piece in ConfettiPiece.all { piece.draw(in: ctx, at: t, from: origin) }
                }
            }
            .allowsHitTesting(false)
            .accessibilityHidden(true)
            .task {
                try? await Task.sleep(for: .seconds(ConfettiPiece.duration))
                finished = true
            }
        }
    }
}

/// 색종이 한 조각. 위쪽 부채꼴로 튀어 올랐다가 공기 저항을 받으며 떨어지고, 흔들리고 돌며 뒤집힌다.
private struct ConfettiPiece: Sendable {
    static let duration = 2.6
    static let count = 40
    /// 단위는 pt·초. 끝 속도(gravity / drag)가 느려야 종이처럼 내려온다.
    static let gravity = 520.0
    static let drag = 2.4
    static let all: [ConfettiPiece] = {
        var random = SplitMix64(seed: 20_261_216)
        return (0..<count).map { _ in ConfettiPiece(&random) }
    }()

    let vx, vy, wobble, wobbleRate, spin, flipRate, phase, width, height: Double
    let round, white: Bool

    /// 뽑는 순서는 Android `ConfettiPiece`와 같아야 같은 모양이 나온다.
    private init(_ random: inout SplitMix64) {
        let angle = random.range(-165, -15) * .pi / 180
        let speed = random.range(260, 560)
        vx = cos(angle) * speed
        vy = sin(angle) * speed
        wobble = random.range(4, 10)
        wobbleRate = random.range(5, 9)
        spin = random.range(-6, 6)
        flipRate = random.range(4, 10)
        phase = random.range(0, 2 * .pi)
        width = random.range(5, 9)
        height = random.range(8, 13)
        round = random.unit() < 0.3
        white = random.unit() < 0.4
    }

    /// 처음 0.08초에 나타나고, 뒤쪽 45% 동안 사라진다.
    static func opacity(_ t: Double) -> Double {
        min(1, t / 0.08) * min(1, max(0, (duration - t) / (duration * 0.45)))
    }

    func draw(in context: GraphicsContext, at t: Double, from origin: CGPoint) {
        guard t > 0, t < Self.duration else { return }
        let decay = (1 - exp(-Self.drag * t)) / Self.drag
        let fall = Self.gravity / Self.drag
        let x = origin.x + vx * decay + sin(t * wobbleRate + phase) * wobble
        let y = origin.y + fall * t + (vy - fall) * decay
        var ctx = context
        ctx.opacity = Self.opacity(t)
        ctx.translateBy(x: x, y: y)
        ctx.rotate(by: .radians(spin * t + phase))
        ctx.scaleBy(x: 1, y: max(0.2, abs(cos(t * flipRate + phase))))
        let size = round ? CGSize(width: width, height: width) : CGSize(width: width, height: height)
        let rect = CGRect(x: -size.width / 2, y: -size.height / 2, width: size.width, height: size.height)
        ctx.fill(round ? Path(ellipseIn: rect) : Path(rect),
                 with: .color(white ? Color.white.opacity(0.75) : DFColor.ink.opacity(0.28)))
    }
}

/// 씨앗이 같으면 늘 같은 수를 내는 난수(SplitMix64). Android와 같은 계산이다.
private struct SplitMix64 {
    private var state: UInt64
    init(seed: UInt64) { state = seed }

    mutating func next() -> UInt64 {
        state &+= 0x9E37_79B9_7F4A_7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
        z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
        return z ^ (z >> 31)
    }

    /// 0 이상 1 미만.
    mutating func unit() -> Double { Double(next() >> 11) / 9_007_199_254_740_992 }

    mutating func range(_ from: Double, _ to: Double) -> Double { from + (to - from) * unit() }
}
