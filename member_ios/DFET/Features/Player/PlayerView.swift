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
                    onHome: { dismiss() },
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
        .onDisappear { UIApplication.shared.isIdleTimerDisabled = false }
        .confirmationDialog("운동을 그만할까요?", isPresented: $confirmQuit, titleVisibility: .visible) {
            Button("그만하기", role: .destructive) { dismiss() }
            Button("계속하기", role: .cancel) {}
        } message: {
            Text("지금 그만두면 이번 스낵은 기록에 남지 않아요.")
        }
        .onChange(of: confirmQuit) { _, open in
            if !open, resumeAfterDialog { model.resume() }
        }
        .sensoryFeedback(.impact(weight: .medium), trigger: model.segmentIndex)
        .sensoryFeedback(.success, trigger: model.phase == .done)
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
            Pictogram(exerciseID: move.exercise.id, color: .white, lineWidth: 3.6)
                .frame(width: 34, height: 34)
            VStack(alignment: .leading, spacing: 3) {
                Text("\(move.seconds)초 · \(move.exercise.difficulty.label)")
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
            stage
            info.padding(.top, 18)
            nextRow.padding(.top, 20)
            Spacer(minLength: 12)
            controls
        }
        .background(DFColor.black.ignoresSafeArea())
    }

    private var stage: some View {
        VStack(spacing: 0) {
            progressBars
                .padding(.horizontal, 20)
                .padding(.top, 10)
            PlayerHeader(title: "\(model.name) · 남은 시간 \(model.remainingText)", onClose: onClose, closeLabel: "그만하기")
                .padding(.horizontal, 12)
            ZStack(alignment: .topLeading) {
                figure
                    .frame(maxWidth: .infinity)
                    .opacity(model.isPaused ? 0.45 : 1)
                Text(model.focusMove?.exercise.videoURL == nil ? "영상 준비 중" : "시범 영상")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundStyle(DFColor.onNavyMuted)
                    .padding(.horizontal, 9)
                    .padding(.vertical, 4)
                    .background(Color.white.opacity(0.1), in: Capsule())
                    .padding(.leading, 20)
                if model.isPaused {
                    Text("일시정지")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .background(Color.white.opacity(0.14), in: Capsule())
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .frame(maxHeight: 300)
        }
        .background(DFGradient.stage.ignoresSafeArea(edges: .top))
    }

    @ViewBuilder
    private var figure: some View {
        if let move = model.focusMove {
            if let url = move.exercise.videoURL {
                ExerciseVideo(url: url)
            } else {
                VStack(spacing: 0) {
                    Pictogram(exerciseID: move.exercise.id, color: Color(hex: 0xE8EDF7), lineWidth: 2.2)
                        .frame(width: 210, height: 210)
                        .id(move.exercise.id)
                        .transition(.opacity)
                    Rectangle()
                        .fill(Color.white.opacity(0.15))
                        .frame(width: 270, height: 1)
                }
                .padding(.top, 18)
                .animation(.easeOut(duration: 0.3), value: move.exercise.id)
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
                          seconds: position.secondsLeft)
            }
        }
        .padding(.horizontal, 20)
    }

    private var caption: String {
        let number = "\(model.focusIndex + 1)/\(model.moveCount)"
        if model.isResting { return "쉬는 시간 · 다음 \(number)" }
        guard let move = model.focusMove else { return "동작 \(number)" }
        return "동작 \(number) · \(move.exercise.difficulty.label)"
    }

    @ViewBuilder
    private var nextRow: some View {
        HStack(spacing: 14) {
            if let next = model.nextMove {
                Pictogram(exerciseID: next.exercise.id, color: DFColor.onDarkFaint, lineWidth: 3.4)
                    .frame(width: 40, height: 40)
                VStack(alignment: .leading, spacing: 2) {
                    Text(restText)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(DFColor.onDarkFaint)
                    Text(next.exercise.title)
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(.white)
                }
                Spacer(minLength: 8)
                Text("\(next.seconds)초")
                    .font(.system(size: 15, weight: .bold))
                    .monospacedDigit()
                    .foregroundStyle(DFColor.onDarkFaint)
            } else {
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

    private var restText: String {
        let rest = model.run.restSeconds
        return rest > 0 ? "다음 · 휴식 \(rest)초 뒤" : "다음"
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
            .accessibilityLabel(model.isResting ? "쉬는 시간 넘기기" : "다음 동작으로 넘기기")
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 8)
    }
}

/// 동작 타이머: 남은 비율만큼 라임 호, 가운데 남은 초.
private struct TimerRing: View {
    /// 1(시작) → 0(끝).
    let remaining: Double
    let seconds: Int

    var body: some View {
        ZStack {
            Circle().stroke(Color.white.opacity(0.1), lineWidth: 7)
            Circle()
                .trim(from: 0, to: CGFloat(remaining))
                .stroke(DFColor.lime, style: StrokeStyle(lineWidth: 7, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .animation(.linear(duration: 0.1), value: remaining)
            VStack(spacing: -2) {
                Text("\(seconds)")
                    .font(.system(size: 44, weight: .black))
                    .monospacedDigit()
                    .contentTransition(.numericText(countsDown: true))
                Text("초").font(.system(size: 12, weight: .medium)).foregroundStyle(DFColor.onNavyMuted)
            }
            .foregroundStyle(.white)
        }
        .frame(width: 118, height: 118)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(seconds)초 남음")
    }
}

// MARK: 완료

private struct DoneScreen: View {
    let model: PlayerModel
    let onHome: () -> Void
    let onAlarms: () -> Void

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
        .background(DFColor.lime.ignoresSafeArea())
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
