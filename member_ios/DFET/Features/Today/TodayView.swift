import SwiftUI

/// 회원 #3 홈. 맨 위에 이번 주 달력, 그 아래 큰 제목(편성 몇 주차)과 오늘 한 스낵 수, 시간대별 스낵 카드를 옆으로 넘긴다.
/// 카드 위쪽은 그 스낵 동작 사진을 부채꼴로 펼친 묶음이다. 밝은 화면이라 강조는 잉크 버튼 하나.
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
                        .padding(.top, 6)
                    Rectangle().fill(DFColor.line).frame(height: 1)
                        .padding(.top, 12)
                    if let title = model.programTitle {
                        Text(title)
                            .font(.system(size: 28, weight: .black))
                            .kerning(-0.8)
                            .foregroundStyle(DFColor.ink)
                            .padding(.horizontal, 24)
                            .padding(.top, 24)
                            .accessibilityAddTraits(.isHeader)
                    }
                    if !model.states.isEmpty {
                        (Text("오늘 스낵 \(model.states.count)개 중 ")
                            + Text("\(model.completedCount)개").fontWeight(.bold).foregroundStyle(DFColor.ink)
                            + Text("를 했어요"))
                            .font(.system(size: 15, weight: .medium))
                            .foregroundStyle(DFColor.mute)
                            .padding(.horizontal, 24)
                            .padding(.top, 6)
                    }
                    if let error = model.loadError {
                        Text(error).font(.system(size: 14)).foregroundStyle(DFColor.mute)
                            .padding(16)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
                            .padding(.horizontal, 20)
                            .padding(.top, 14)
                    }
                    cards.padding(.top, 20)
                    if !model.alarmsOn {
                        alarmsOffRow
                            .padding(.horizontal, 20)
                            .padding(.top, 16)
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
            // 예정 스낵이 열리는 시각에 다시 읽어 카드를 연다.
            .task(id: model.nextUnlock) {
                guard let unlock = model.nextUnlock else { return }
                try? await Task.sleep(for: .seconds(max(0, unlock.timeIntervalSinceNow) + 1))
                if !Task.isCancelled { await model.load() }
            }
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
            DFLogo(height: 30, color: DFColor.ink)
            Spacer()
        }
        .frame(height: 44)
    }

    /// 이번 주 월~일. 오늘은 회색 칸 안에 잉크 원과 오늘 스낵을 마친 만큼 찬 고리, 운동한 날은 운동 기록 달력처럼 잉크 원.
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
                            .font(.system(size: 13, weight: day.isToday ? .bold : .medium))
                            .foregroundStyle(day.isToday ? DFColor.ink : DFColor.mute)
                        dayNumber(day, future: future)
                    }
                    .padding(.top, 8)
                    .padding(.bottom, 4)
                    .frame(maxWidth: .infinity)
                    .background {
                        if day.isToday {
                            RoundedRectangle(cornerRadius: 14).fill(DFColor.background)
                                .padding(.horizontal, 1)
                        }
                    }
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
                        // 회색 칸 위라 고리 바탕은 한 단계 진한 회색.
                        Circle().stroke(DFColor.border, lineWidth: 3)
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
            VStack(spacing: 16) {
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
                }
                .contentMargins(.horizontal, 24, for: .scrollContent)
                .scrollTargetBehavior(.viewAligned)
                .scrollPosition(id: $position)
                .scrollIndicators(.hidden)
                .scrollClipDisabled()
                // 카드가 자리를 잡은 뒤에 옮긴다. 카드와 같은 갱신에서 주면 처음 열 때 첫 카드에 머문다.
                .task(id: model.focusedSlot) { position = model.focusedSlot }
                if model.states.count > 1 {
                    pageDots
                }
            }
        } else if model.loaded {
            emptyCard
                .padding(.horizontal, 20)
        }
    }

    /// 넘기는 카드 아래 점. 보고 있는 카드는 긴 잉크 막대.
    private var pageDots: some View {
        let current = position ?? model.focusedSlot
        return HStack(spacing: 6) {
            ForEach(model.states) { state in
                let active = state.plan.slot == current
                Capsule()
                    .fill(active ? DFColor.ink : DFColor.border)
                    .frame(width: active ? 18 : 6, height: 6)
            }
        }
        .frame(maxWidth: .infinity)
        .animation(.easeOut(duration: 0.2), value: current)
        .accessibilityHidden(true)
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
                Text("알림을 켜면 스낵 시간에 알려 드려요")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundStyle(DFColor.mute)
                Spacer(minLength: 0)
                Text("켜기")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(Color.white, in: Capsule())
                    .overlay { Capsule().strokeBorder(DFColor.border) }
            }
            .padding(.leading, 16)
            .padding(.trailing, 10)
            .frame(minHeight: 56)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
            .overlay { RoundedRectangle(cornerRadius: DFRadius.card).strokeBorder(DFColor.line) }
        }
        .buttonStyle(.plain)
    }
}

/// 시간대 스낵 카드 한 장: 회색 바탕 위쪽에 동작 사진 부채꼴, 아래 흰 카드에 시간대와 상태, 스낵 이름, 시간,
/// 동작 이름, 시작 버튼. 아직 시각이 안 된 스낵(예정)은 알림 시간까지 뒷면 카드와 여는 시각만 보이고 시작할 수 없다
/// (CHJ 2026-12-16 결정). Android `SnackCard`와 같다.
private struct SnackCard: View {
    let state: SlotState
    let start: () -> Void

    var body: some View {
        let routine = state.plan.routine
        let locked = state.status == .upcoming
        VStack(spacing: 0) {
            SnackFan(exerciseIDs: routine.moves.map(\.exercise.id), hidden: locked)
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 8) {
                    Text("\(state.plan.slot.label) 스낵 · \(state.plan.time.text)")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(DFColor.mute)
                    Spacer(minLength: 0)
                    StatusChip(status: state.status)
                }
                Text(locked ? "\(state.plan.time.text)에 열려요" : routine.title)
                    .font(.system(size: 22, weight: .black))
                    .kerning(-0.4)
                    .foregroundStyle(DFColor.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    .padding(.top, 10)
                Text("\(routine.durationText) · 동작 \(routine.moves.count)개")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundStyle(DFColor.mute)
                    .padding(.top, 4)
                Rectangle().fill(DFColor.line).frame(height: 1)
                    .padding(.top, 14)
                // 카드마다 높이가 같게 두 줄 자리를 늘 잡는다.
                Text(locked ? "알림 시간이 되면 어떤 동작인지 공개돼요." : routine.moves.map(\.exercise.title).joined(separator: ", "))
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(DFColor.mute)
                    .lineLimit(2, reservesSpace: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.top, 12)
                if locked {
                    Button {} label: { Label("잠겨 있어요", systemImage: "lock.fill") }
                        .buttonStyle(PrimaryButtonStyle())
                        .disabled(true)
                        .padding(.top, 12)
                } else {
                    Button(state.status == .done ? "한 번 더 하기" : "바로 시작", action: start)
                        .buttonStyle(PrimaryButtonStyle())
                        .padding(.top, 12)
                }
            }
            .padding(16)
            .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.tile))
            .overlay { RoundedRectangle(cornerRadius: DFRadius.tile).strokeBorder(DFColor.line) }
        }
        .padding(16)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.hero))
        .overlay { RoundedRectangle(cornerRadius: DFRadius.hero).strokeBorder(DFColor.line) }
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

/// 스낵 동작 사진을 부채꼴로 편다(앞의 세 동작까지). 첫 동작이 가운데 맨 위, 다음 동작들은 양옆 뒤로 기운다.
/// 동작 이름은 카드 아래 줄에 있어 읽어 주지 않는다. `hidden`이면 사진 대신 뒷면 카드(아직 안 열린 스낵).
private struct SnackFan: View {
    let exerciseIDs: [String]
    var hidden = false

    var body: some View {
        let ids = Array(exerciseIDs.prefix(3))
        ZStack {
            ForEach(Array(ids.enumerated()), id: \.offset) { index, id in
                let spot = Self.spot(index, of: ids.count)
                Group {
                    if hidden { CardBack() } else { PhotoFill(name: DFPhoto.move(id)) }
                }
                .frame(width: 88, height: 110)
                .clipShape(RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white, lineWidth: 3))
                .shadow(color: DFColor.ink.opacity(0.12), radius: 8, x: 0, y: 4)
                .rotationEffect(.degrees(Double(8 * spot)))
                .offset(x: 60 * spot, y: 6 * abs(spot))
                .zIndex(Double(ids.count - index))
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: 150)
        .accessibilityHidden(true)
    }

    /// 카드 자리: 가운데 0, 왼쪽 -1, 오른쪽 1. 두 장이면 가운데를 두고 반씩 벌린다.
    static func spot(_ index: Int, of count: Int) -> CGFloat {
        switch count {
        case 2: index == 0 ? -0.5 : 0.5
        case 3: [0, -1, 1][index]
        default: 0
        }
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
