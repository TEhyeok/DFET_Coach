import SwiftUI

/// 회원 #3 홈. 맨 위에 옆으로 넘기는 주간 달력(아래 손잡이나 오른쪽 위 달 버튼을 누르면 달력이 펼쳐진다),
/// 그 아래 큰 제목(오늘 날짜와 요일)과 오늘 한 스낵 수, 시간대별 스낵 카드를 옆으로 넘긴다.
/// 카드 위쪽은 그 스낵 동작 사진을 부채꼴로 펼친 묶음이다. 밝은 화면이라 강조는 잉크 버튼 하나.
struct TodayView: View {
    @State var model: TodayModel
    /// 주간 달력에서 누른 날의 운동 기록을 열 때마다 새로 만든다.
    let records: (String) -> RecordsModel
    @Environment(AppRouter.self) private var router
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// 스낵 카드 넘기기에서 보고 있는 카드.
    @State private var position: SnackSlot?
    /// 주간 달력에서 누른 날. 있으면 그날 운동 기록이 열려 있다.
    @State private var recordsDay: String?
    /// 주간 달력에서 보고 있는 주(그 주 월요일). 처음에는 이번 주.
    @State private var weekPage: String?
    /// 펼친 달력이 보여 주는 달("yyyy-MM"). nil이면 접혀 있다.
    @State private var openMonth: String?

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
                    grabber
                    Rectangle().fill(DFColor.line).frame(height: 1)
                    if let title = model.dayTitle {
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
            .sensoryFeedback(.selection, trigger: position) { old, new in old != nil && new != nil }
            .dfTabBar()
        }
        // 탭 막대까지 덮는다.
        .overlay(alignment: .top) { calendarOverlay }
        .animation(reduceMotion ? .easeOut(duration: 0.15) : .spring(response: 0.34, dampingFraction: 0.86),
                   value: openMonth == nil)
        .sensoryFeedback(.impact(weight: .light), trigger: openMonth == nil) { _, closed in !closed }
    }

    // MARK: 위쪽

    /// 로고 줄과 오른쪽 달 버튼(보고 있는 주의 달, 누르면 달력을 펼친다). 내 정보는 탭 막대 오른쪽 원형 버튼으로 연다.
    private var header: some View {
        HStack {
            DFLogo(height: 30, color: DFColor.ink)
            Spacer()
            if !model.dateKey.isEmpty {
                Button { openCalendar() } label: {
                    HStack(spacing: 4) {
                        Text("\(Self.monthNumber(visibleMonth))월")
                        Image(systemName: "chevron.down").font(.system(size: 11, weight: .bold))
                    }
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                    .padding(.horizontal, 14)
                    .frame(height: 34)
                    .background(DFColor.background, in: Capsule())
                    .frame(minHeight: 44)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("\(RecordsCalendar.title(visibleMonth)) 달력 펼치기")
            }
        }
        .frame(height: 44)
    }

    /// 주간 달력에서 보고 있는 주의 달(그 주 목요일이 든 달).
    private var visibleMonth: String {
        let monday = weekPage ?? model.weeks.last?.monday ?? SnackStats.weekStart(todayKey: model.dateKey)
        return RecordsCalendar.month(of: DayKey.plusDays(monday, 3))
    }

    private static func monthNumber(_ month: String) -> Int { Int(month.suffix(2)) ?? 0 }

    /// 월~일 한 주씩 옆으로 넘긴다(기록이 시작된 주부터 이번 주까지, 처음에는 이번 주).
    private var weekStrip: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 0) {
                ForEach(model.weeks) { week in
                    weekRow(week.days)
                        .containerRelativeFrame(.horizontal)
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $weekPage)
        .scrollIndicators(.hidden)
        .defaultScrollAnchor(.trailing)
        // 처음 읽었을 때나 날이 바뀌어 주가 늘면 이번 주로 둔다.
        .task(id: model.weeks.last?.id) {
            if weekPage == nil || !model.weeks.contains(where: { $0.id == weekPage }) { weekPage = model.weeks.last?.id }
        }
        .sensoryFeedback(.selection, trigger: weekPage) { old, new in old != nil && new != nil }
    }

    /// 주간 달력 아래 손잡이: 누르거나 아래로 끌면 달력이 펼쳐진다.
    private var grabber: some View {
        Capsule()
            .fill(DFColor.border)
            .frame(width: 36, height: 5)
            .frame(maxWidth: .infinity)
            .frame(height: 24)
            .contentShape(Rectangle())
            .onTapGesture { openCalendar() }
            .highPriorityGesture(
                DragGesture(minimumDistance: 8).onEnded { value in
                    if value.translation.height > 16 { openCalendar() }
                }
            )
            .accessibilityElement()
            .accessibilityLabel("달력 펼치기")
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { openCalendar() }
    }

    /// 한 주(월~일). 오늘은 회색 칸 안에 잉크 원과 오늘 스낵을 마친 만큼 찬 고리, 운동한 날은 운동 기록 달력처럼 잉크 원.
    /// 누르면 그날 운동 기록을 연다.
    private func weekRow(_ days: [SnackStats.Day]) -> some View {
        HStack(spacing: 0) {
            ForEach(days, id: \.key) { day in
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
        // 주를 넘기면 다른 달도 보이므로 달까지 읽어 준다.
        let date = RecordsCalendar.dayTitle(day.key)
        if day.isToday {
            return "오늘 \(date), 스낵 \(model.states.count)개 중 \(model.completedCount)개를 했어요"
        }
        return day.done ? "\(date), 운동했어요" : date
    }

    private static func dayOfMonth(_ key: String) -> Int { Int(key.suffix(2)) ?? 0 }

    // MARK: 펼친 달력

    private func openCalendar() {
        guard !model.dateKey.isEmpty else { return }
        openMonth = visibleMonth
    }

    private func closeCalendar() { openMonth = nil }

    /// 펼친 달력에서 고른 날: 달력을 접고 주간 달력을 그 주로 옮긴 뒤 그날 운동 기록을 연다.
    private func pick(_ key: String) {
        closeCalendar()
        weekPage = SnackStats.weekStart(todayKey: key)
        recordsDay = key
    }

    @ViewBuilder
    private var calendarOverlay: some View {
        ZStack(alignment: .top) {
            if openMonth != nil {
                Color.black.opacity(0.35)
                    .ignoresSafeArea()
                    .onTapGesture { closeCalendar() }
                    .accessibilityHidden(true)
                    .transition(.opacity)
            }
            if let month = openMonth {
                MonthCard(
                    month: month,
                    cells: model.monthCells(month),
                    count: model.monthCount(month),
                    streak: model.streak,
                    canGoBack: month > model.firstMonth,
                    canGoForward: month < RecordsCalendar.month(of: model.dateKey),
                    onMonth: { delta in openMonth = RecordsCalendar.plusMonths(month, delta) },
                    onDay: pick,
                    onClose: closeCalendar
                )
                .padding(.horizontal, 12)
                .padding(.top, 6)
                .transition(reduceMotion ? .opacity : .move(edge: .top).combined(with: .opacity))
            }
        }
    }

    // MARK: 스낵 카드

    @ViewBuilder
    private var cards: some View {
        if !model.states.isEmpty {
            VStack(spacing: 16) {
                ScrollView(.horizontal) {
                    HStack(spacing: 12) {
                        ForEach(model.states) { state in
                            SnackCard(state: state, opened: model.openedSlots.contains(state.plan.slot)) {
                                router.startPlayer(date: model.dateKey, slot: state.plan.slot)
                            }
                            .containerRelativeFrame(.horizontal)
                            // 기능 안내(이슈 #248)는 보고 있는 카드 한 장을 비춘다.
                            .tutorialTarget(.snackCards, active: state.plan.slot == (position ?? model.focusedSlot))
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
                .tutorialTarget(.snackCards)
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
/// 동작 이름, 시작 버튼. 알림 시각 30분 안에 시작해 끝낸 스낵(`opened`)만 동작 사진과 이름(앞면)을 보여 주고,
/// 나머지는 뒷면이다("완료 안 한 거는 카드 안 본 거로", 이슈 #216: 늦게 끝내면 기록만 남는다). 아직 시각이 안 된
/// 스낵(예정)은 여는 시각만 보이고 시작할 수 없다(CHJ 2026-12-16 결정). Android `SnackCard`와 같다.
private struct SnackCard: View {
    let state: SlotState
    let opened: Bool
    let start: () -> Void

    var body: some View {
        let routine = state.plan.routine
        let locked = state.status == .upcoming
        let revealed = state.status == .done && opened
        VStack(spacing: 0) {
            SnackFan(exerciseIDs: routine.moves.map(\.exercise.id), hidden: !revealed)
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
                Text(revealed ? routine.moves.map(\.exercise.title).joined(separator: ", ")
                     : state.status == .done ? CardUnlock.lateText
                     : CardUnlock.hint(state.plan.time))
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

/// 주간 달력을 펼친 달력: 위에 연속 기록과 닫기, 달 넘기기와 그 달 운동 횟수, 운동한 날(잉크 원)·오늘(고리).
/// 날을 누르면 그날 운동 기록을 연다. 바깥이나 X를 누르면 접힌다. Android `MonthCard`와 같다.
private struct MonthCard: View {
    let month: String
    let cells: [RecordsCalendar.Cell]
    let count: Int
    let streak: Int
    let canGoBack: Bool
    let canGoForward: Bool
    let onMonth: (Int) -> Void
    let onDay: (String) -> Void
    let onClose: () -> Void

    var body: some View {
        VStack(spacing: 10) {
            HStack(spacing: 6) {
                Image(systemName: "flame.fill")
                    .padding(.leading, 6)
                    .font(.system(size: 17, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                (Text("\(streak)일").font(.system(size: 20, weight: .black))
                    + Text(" 연속 운동").font(.system(size: 14, weight: .bold)))
                    .foregroundStyle(DFColor.ink)
                Spacer(minLength: 8)
                Button(action: onClose) {
                    Image(systemName: "xmark")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(DFColor.ink)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("달력 닫기")
            }
            .accessibilityElement(children: .contain)
            HStack {
                monthButton("chevron.left", label: "이전 달", enabled: canGoBack, delta: -1)
                Spacer()
                VStack(spacing: 2) {
                    Text(RecordsCalendar.title(month))
                        .font(.system(size: 17, weight: .black))
                        .foregroundStyle(DFColor.ink)
                    Text("\(count)번 운동했어요")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(DFColor.mute)
                }
                .accessibilityElement(children: .combine)
                Spacer()
                monthButton("chevron.right", label: "다음 달", enabled: canGoForward, delta: 1)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 7), spacing: 2) {
                ForEach(SnackStats.weekdayLabels, id: \.self) { label in
                    Text(label)
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(DFColor.mute)
                        .frame(height: 20)
                        .accessibilityHidden(true)
                }
                ForEach(cells) { cell in
                    dayCell(cell)
                }
            }
        }
        .padding(.horizontal, 12)
        .padding(.top, 4)
        .padding(.bottom, 14)
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.hero))
        .shadow(color: Color.black.opacity(0.14), radius: 24, x: 0, y: 10)
        .accessibilityAddTraits(.isModal)
        .accessibilityAction(.escape, onClose)
        .sensoryFeedback(.selection, trigger: month)
    }

    private func monthButton(_ icon: String, label: String, enabled: Bool, delta: Int) -> some View {
        Button { onMonth(delta) } label: {
            Image(systemName: icon)
                .font(.system(size: 16, weight: .bold))
                .foregroundStyle(enabled ? DFColor.ink : DFColor.border)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityLabel(label)
    }

    /// 운동한 날은 잉크 원에 흰 숫자, 오늘은 바깥 잉크 고리. 앞으로 올 날은 누를 수 없다.
    @ViewBuilder
    private func dayCell(_ cell: RecordsCalendar.Cell) -> some View {
        if let key = cell.key {
            Button { onDay(key) } label: {
                Text("\(cell.day)")
                    .font(.system(size: 15, weight: cell.done || cell.isToday ? .bold : .medium))
                    .monospacedDigit()
                    .foregroundStyle(cell.done ? .white : cell.isFuture ? DFColor.tabInactive : DFColor.ink)
                    .frame(width: 34, height: 34)
                    .background {
                        if cell.done { Circle().fill(DFColor.ink) }
                    }
                    .overlay {
                        if cell.isToday { Circle().strokeBorder(DFColor.ink, lineWidth: 2).frame(width: 42, height: 42) }
                    }
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(cell.isFuture)
            .accessibilityLabel(RecordsCalendar.dayTitle(key) + (cell.isToday ? ", 오늘" : "") + (cell.done ? ", 운동한 날" : ""))
        } else {
            Color.clear.frame(height: 44).accessibilityHidden(true)
        }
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
/// 동작 이름은 카드 아래 줄에 있어 읽어 주지 않는다. `hidden`이면 사진 대신 뒷면 카드(아직 끝내지 않은 스낵).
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
