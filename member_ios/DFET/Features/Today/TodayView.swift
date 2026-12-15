import SwiftUI

/// 회원 #3 홈. 맨 위에 이번 주 달력, 그 아래 큰 제목(편성 몇 주차), 시간대별 스낵 카드를 옆으로 넘긴다.
/// 카드 위쪽은 그 스낵 동작들의 사진 카드 묶음이다. 밝은 화면이라 강조는 잉크 버튼 하나.
struct TodayView: View {
    @State var model: TodayModel
    /// 주간 달력에서 누른 날의 운동 기록을 열 때마다 새로 만든다.
    let records: (String) -> RecordsModel
    @Environment(AppRouter.self) private var router
    /// 스낵 카드 넘기기에서 보고 있는 카드.
    @State private var position: SnackSlot?
    /// 주간 달력에서 누른 날. 있으면 그날 운동 기록이 열려 있다.
    @State private var recordsDay: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    header
                        .padding(.leading, 24)
                        .padding(.trailing, 12)
                    weekStrip
                        .padding(.horizontal, 12)
                        .padding(.top, 10)
                    Rectangle().fill(DFColor.line).frame(height: 1)
                        .padding(.top, 12)
                    if let title = model.programTitle {
                        Text(title)
                            .font(.system(size: 24, weight: .black))
                            .kerning(-0.6)
                            .foregroundStyle(DFColor.ink)
                            .padding(.horizontal, 24)
                            .padding(.top, 22)
                            .accessibilityAddTraits(.isHeader)
                    }
                    if let error = model.loadError {
                        Text(error).font(.system(size: 14)).foregroundStyle(DFColor.mute)
                            .padding(16)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
                            .padding(.horizontal, 20)
                            .padding(.top, 14)
                    }
                    cards.padding(.top, 4)
                    if !model.alarmsOn {
                        alarmsOffRow
                            .padding(.horizontal, 20)
                            .padding(.top, 8)
                    }
                }
                .padding(.bottom, 24)
            }
            .scrollIndicators(.hidden)
            .background(Color.white)
            // 내비게이션 막대가 없어 위로 밀린 내용이 상태 표시줄 밑으로 지나간다. 그 자리를 흰색으로 덮는다.
            .overlay(alignment: .top) {
                Color.white
                    .ignoresSafeArea(edges: .top)
                    .frame(height: 0)
            }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(item: $recordsDay) { day in
                RecordsView(model: records(day))
            }
            .task(id: [router.playerClosed, router.alarmSettingsClosed]) { await model.load() }
            .refreshable { await model.load() }
            // 완료 화면의 '홈으로': 열어 둔 운동 기록을 닫는다.
            .onChange(of: router.homeRequests) { recordsDay = nil }
            .dfTabBar()
        }
    }

    // MARK: 위쪽

    /// 로고 줄. 내 정보는 탭 막대 오른쪽 원형 버튼으로 연다.
    private var header: some View {
        HStack {
            DFLogo(size: 26, color: DFColor.ink)
            Spacer()
        }
        .frame(height: 44)
    }

    /// 이번 주 월~일. 오늘은 잉크 원과 오늘 스낵을 마친 만큼 찬 고리, 운동한 날은 운동 기록 달력처럼 잉크 원.
    /// 누르면 그날 운동 기록을 연다.
    private var weekStrip: some View {
        HStack(spacing: 0) {
            ForEach(model.week, id: \.key) { day in
                let future = day.key > model.dateKey
                Button {
                    recordsDay = day.key
                } label: {
                    VStack(spacing: 6) {
                        Text(day.label)
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(DFColor.mute)
                        dayNumber(day, future: future)
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .disabled(future)
                .accessibilityLabel(dayLabel(day))
            }
        }
    }

    private func dayNumber(_ day: SnackStats.Day, future: Bool) -> some View {
        Text("\(Self.dayOfMonth(day.key))")
            .font(.system(size: 16, weight: day.isToday ? .black : .semibold))
            .monospacedDigit()
            .foregroundStyle(day.isToday || day.done ? Color.white : future ? DFColor.tabInactive : DFColor.ink)
            .frame(width: 34, height: 34)
            .background {
                if day.isToday || day.done {
                    Circle().fill(DFColor.ink)
                }
            }
            .overlay {
                if day.isToday {
                    ZStack {
                        Circle().stroke(DFColor.line, lineWidth: 3)
                        // 아직 한 스낵이 없으면 둥근 끝이 점으로 남지 않게 그리지 않는다.
                        if model.todayProgress > 0 {
                            Circle()
                                .trim(from: 0, to: model.todayProgress)
                                .stroke(DFColor.ink, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                                .rotationEffect(.degrees(-90))
                        }
                    }
                    .frame(width: 44, height: 44)
                }
            }
            .frame(width: 46, height: 46)
    }

    private func dayLabel(_ day: SnackStats.Day) -> String {
        let date = "\(day.label)요일 \(Self.dayOfMonth(day.key))일"
        if day.isToday {
            return "오늘 \(date), 스낵 \(model.states.count)개 중 \(model.completedCount)개를 했어요"
        }
        return day.done ? "\(date), 운동했어요" : date
    }

    private static func dayOfMonth(_ key: String) -> Int { Int(key.suffix(2)) ?? 0 }

    // MARK: 스낵 카드

    @ViewBuilder
    private var cards: some View {
        if !model.states.isEmpty {
            ScrollView(.horizontal) {
                HStack(spacing: 12) {
                    ForEach(model.states) { state in
                        SnackCard(state: state) {
                            router.startPlayer(date: model.dateKey, slot: state.plan.slot)
                        }
                        .containerRelativeFrame(.horizontal)
                    }
                }
                .scrollTargetLayout()
                // 카드 그림자가 잘리지 않게 위아래로 띄운다.
                .padding(.vertical, 14)
            }
            .contentMargins(.horizontal, 32, for: .scrollContent)
            .scrollTargetBehavior(.viewAligned)
            .scrollPosition(id: $position)
            .scrollIndicators(.hidden)
            .scrollClipDisabled()
            // 카드가 자리를 잡은 뒤에 옮긴다. 카드와 같은 갱신에서 주면 처음 열 때 첫 카드에 머문다.
            .task(id: model.focusedSlot) { position = model.focusedSlot }
        } else if model.loaded {
            emptyCard
                .padding(.horizontal, 20)
                .padding(.top, 14)
        }
    }

    private var emptyCard: some View {
        VStack(spacing: 8) {
            Text("오늘 정해진 스낵이 없어요")
                .font(.system(size: 18, weight: .black))
                .foregroundStyle(DFColor.ink)
            Text("라이브러리에서 해 볼 동작을 골라 봐요.")
                .font(.system(size: 14))
                .foregroundStyle(DFColor.mute)
            Button("라이브러리 보기") { router.selectedTab = .library }
                .buttonStyle(PrimaryButtonStyle())
                .padding(.top, 10)
        }
        .padding(20)
        .frame(maxWidth: .infinity)
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.hero))
        .overlay { RoundedRectangle(cornerRadius: DFRadius.hero).strokeBorder(DFColor.line) }
    }

    private var alarmsOffRow: some View {
        Button {
            router.alarmSettingsOpen = true
        } label: {
            HStack(spacing: 10) {
                Image(systemName: "bell").font(.system(size: 15, weight: .semibold))
                Text("알림을 켜면 스낵 시간에 알려 드려요")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundStyle(DFColor.mute)
                Spacer(minLength: 0)
                Text("켜기").font(.system(size: 14, weight: .bold))
            }
            .foregroundStyle(DFColor.ink)
            .padding(.horizontal, 16)
            .frame(minHeight: 50)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
        }
        .buttonStyle(.plain)
    }
}

/// 시간대 스낵 카드 한 장: 동작 사진 묶음, 시간대·스낵 이름과 상태, 동작 칸, 시간, 한 줄 안내, 시작 버튼.
private struct SnackCard: View {
    let state: SlotState
    let start: () -> Void

    var body: some View {
        let routine = state.plan.routine
        let done = state.status == .done
        VStack(alignment: .leading, spacing: 0) {
            MoveDeck(exercises: routine.moves.map(\.exercise))
            HStack(alignment: .center, spacing: 8) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("\(state.plan.slot.label) 스낵 · \(state.plan.time.text)")
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(DFColor.mute)
                    Text(routine.title)
                        .font(.system(size: 21, weight: .black))
                        .kerning(-0.4)
                        .foregroundStyle(DFColor.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
                Spacer(minLength: 0)
                StatusChip(status: state.status)
            }
            .padding(.top, 16)
            // 동작마다 한 칸. 다 하면 모두 찬다.
            HStack(spacing: 4) {
                ForEach(routine.moves.indices, id: \.self) { _ in
                    Capsule().fill(done ? DFColor.ink : DFColor.line).frame(height: 6)
                }
            }
            .padding(.top, 14)
            .accessibilityHidden(true)
            HStack {
                Text(done ? "다 했어요" : "시작 전")
                Spacer()
                Text("\(routine.durationText) · 동작 \(routine.moves.count)개")
            }
            .font(.system(size: 13, weight: .medium))
            .foregroundStyle(DFColor.mute)
            .padding(.top, 8)
            Rectangle().fill(DFColor.line).frame(height: 1)
                .padding(.top, 16)
            Text(TodayPlanner.cardLine(state))
                .font(.system(size: 15, weight: .medium))
                .foregroundStyle(DFColor.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity)
                .padding(.top, 16)
            Button(done ? "한 번 더 하기" : "바로 시작", action: start)
                .buttonStyle(PrimaryButtonStyle())
                .padding(.top, 14)
        }
        .padding(18)
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.hero))
        .overlay { RoundedRectangle(cornerRadius: DFRadius.hero).strokeBorder(DFColor.line) }
        .shadow(color: DFColor.ink.opacity(0.07), radius: 16, x: 0, y: 6)
    }
}

/// 카드 오른쪽 위 상태: 지금은 잉크, 완료는 라임, 예정·지나감은 회색.
private struct StatusChip: View {
    let status: SlotStatus

    var body: some View {
        HStack(spacing: 3) {
            if status == .done {
                Image(systemName: "checkmark").font(.system(size: 10, weight: .black))
            }
            Text(status.label)
        }
        .font(.system(size: 12, weight: .bold))
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .foregroundStyle(status == .now ? Color.white : status == .done ? DFColor.ink : DFColor.chipMutedText)
        .background(status == .now ? DFColor.ink : status == .done ? DFColor.lime : DFColor.chipMuted, in: Capsule())
    }
}

/// 스낵 동작 사진 카드 묶음(모아 둔 카드처럼 겹쳐 쌓는다). 첫 동작은 사진과 이름이 다 보이고,
/// 뒤 동작들은 오른쪽으로 겹쳐 쌓여 사진 가운데 띠만 보인다. 높이는 너비의 3/4.
struct MoveDeck: View {
    let exercises: [Exercise]
    /// 뒤 카드가 앞 카드 밑으로 들어가는 너비.
    private let overlap: CGFloat = 14

    var body: some View {
        GeometryReader { geo in
            let width = geo.size.width
            let front = (width * 0.48).rounded()
            let photoHeight = (front * 5 / 4).rounded()
            let labelHeight = geo.size.height - photoHeight
            // 동작이 적으면 띠가 앞 카드만큼 넓어지지 않게 한다.
            let slice = min((width - front) / CGFloat(max(exercises.count - 1, 1)), front - overlap)
            ZStack(alignment: .topLeading) {
                ForEach(Array(exercises.enumerated()), id: \.offset) { index, exercise in
                    if index == 0 {
                        card(exercise, width: front, photoHeight: photoHeight, labelHeight: labelHeight, label: true)
                            .zIndex(Double(exercises.count))
                    } else {
                        card(exercise, width: slice + overlap, photoHeight: photoHeight, labelHeight: labelHeight, label: false)
                            .offset(x: front - overlap + slice * CGFloat(index - 1))
                            .zIndex(Double(exercises.count - index))
                    }
                }
            }
        }
        .aspectRatio(4 / 3, contentMode: .fit)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("동작 \(exercises.count)개: " + exercises.map(\.title).joined(separator: ", "))
    }

    private func card(_ exercise: Exercise, width: CGFloat, photoHeight: CGFloat, labelHeight: CGFloat,
                      label: Bool) -> some View {
        VStack(spacing: 0) {
            PhotoFill(name: DFPhoto.move(exercise.id))
                .frame(width: width, height: photoHeight)
            VStack(spacing: 2) {
                if label {
                    Text(exercise.title)
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(DFColor.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                    Text(exercise.bodyPart.label)
                        .font(.system(size: 10, weight: .medium))
                        .foregroundStyle(DFColor.mute)
                }
            }
            .padding(.horizontal, 6)
            .frame(width: width, height: labelHeight)
            .background(Color.white)
        }
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay { RoundedRectangle(cornerRadius: 12).strokeBorder(DFColor.line) }
        // 밝은 스튜디오 사진끼리 겹쳐도 카드 경계가 보이게 오른쪽(아래 카드 쪽)으로 옅은 그림자.
        .shadow(color: DFColor.ink.opacity(0.10), radius: 3, x: 2, y: 0)
    }
}

#Preview {
    let repository = PreviewSnackRepository()
    return TodayView(model: TodayModel(repository: repository,
                                       alarmSettings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))),
                     records: { day in RecordsModel(repository: repository, day: day) })
        .environment(AppRouter())
        .environment(SessionModel(auth: PreviewAuthService(signedIn: true), profiles: InMemoryProfileStore()))
}
