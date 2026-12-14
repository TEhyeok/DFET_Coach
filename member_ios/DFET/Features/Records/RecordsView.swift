import SwiftUI

/// 회원 #7 기록. 위에서부터 이번 주(남색 카드, 강조는 라임 숫자 하나), 달력(운동한 날은 잉크 원), 고른 날의 기록과 느낌.
struct RecordsView: View {
    @State var model: RecordsModel
    @Environment(AppRouter.self) private var router

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Text("기록")
                        .font(.system(size: 30, weight: .black))
                        .kerning(-0.8)
                        .foregroundStyle(DFColor.ink)
                        .padding(.top, 12)
                        .accessibilityAddTraits(.isHeader)
                    if let error = model.loadError {
                        Text(error)
                            .font(.system(size: 14))
                            .foregroundStyle(DFColor.mute)
                            .padding(16)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
                            .padding(.top, 16)
                    }
                    weekCard.padding(.top, 16)
                    calendar.padding(.top, 20)
                    day.padding(.top, 24)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .background(Color.white)
            // 내비게이션 막대가 없어 위로 밀린 카드가 상태 표시줄 밑으로 지나간다. 그 자리를 흰색으로 덮는다.
            .overlay(alignment: .top) {
                Color.white
                    .ignoresSafeArea(edges: .top)
                    .frame(height: 0)
            }
            .toolbar(.hidden, for: .navigationBar)
            .task(id: router.playerClosed) { await model.load() }
            .refreshable { await model.load() }
            .dfTabBar()
        }
    }

    // MARK: 이번 주

    private var weekCard: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .firstTextBaseline) {
                Text("이번 주")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(DFColor.onNavyMuted)
                Spacer()
                Text("연속 \(model.streak)일")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.white)
            }
            (Text("\(model.weekCount)번").foregroundStyle(DFColor.lime) + Text(" 운동했어요").foregroundStyle(.white))
                .font(.system(size: 28, weight: .black))
                .kerning(-0.6)
            HStack(spacing: 0) {
                ForEach(model.week, id: \.key) { day in
                    VStack(spacing: 7) {
                        weekDot(day)
                        Text(day.label)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(day.isToday ? .white : DFColor.onNavyMuted)
                    }
                    .frame(maxWidth: .infinity)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("\(day.label)요일 \(day.done ? "운동했어요" : "안 했어요")")
                }
            }
        }
        .padding(20)
        .background(DFGradient.heroCard, in: RoundedRectangle(cornerRadius: DFRadius.tile))
    }

    private func weekDot(_ day: SnackStats.Day) -> some View {
        ZStack {
            if day.done {
                Circle().fill(DFColor.lime)
                Image(systemName: "checkmark")
                    .font(.system(size: 12, weight: .black))
                    .foregroundStyle(DFColor.ink)
            } else {
                Circle().stroke(Color.white.opacity(day.isToday ? 1 : 0.25), lineWidth: 1.5)
            }
        }
        .frame(width: 30, height: 30)
    }

    // MARK: 달력

    private var calendar: some View {
        VStack(spacing: 12) {
            HStack {
                monthButton("chevron.left", label: "이전 달", enabled: true, delta: -1)
                Spacer()
                VStack(spacing: 2) {
                    Text(model.monthTitle)
                        .font(.system(size: 17, weight: .black))
                        .foregroundStyle(DFColor.ink)
                    Text("\(model.monthCount)번 운동했어요")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(DFColor.mute)
                }
                .accessibilityElement(children: .combine)
                Spacer()
                monthButton("chevron.right", label: "다음 달", enabled: model.canShowNextMonth, delta: 1)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 7), spacing: 4) {
                ForEach(SnackStats.weekdayLabels, id: \.self) { label in
                    Text(label)
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(DFColor.mute)
                        .frame(height: 20)
                        .accessibilityHidden(true)
                }
                ForEach(model.cells) { cell in
                    dayCell(cell)
                }
            }
        }
        .padding(14)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.tile))
    }

    private func monthButton(_ icon: String, label: String, enabled: Bool, delta: Int) -> some View {
        Button {
            Task { await model.showMonth(delta) }
        } label: {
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

    /// 운동한 날은 잉크 원에 흰 숫자, 오늘은 잉크 테두리, 고른 날은 아래 라임 점(탭 막대의 고른 표시와 같다).
    @ViewBuilder
    private func dayCell(_ cell: RecordsCalendar.Cell) -> some View {
        if let key = cell.key {
            let selected = key == model.selectedKey
            Button {
                model.select(key)
            } label: {
                VStack(spacing: 3) {
                    Text("\(cell.day)")
                        .font(.system(size: 15, weight: cell.done || cell.isToday || selected ? .bold : .medium))
                        .monospacedDigit()
                        .foregroundStyle(cell.done ? .white : cell.isFuture ? DFColor.tabInactive : DFColor.ink)
                        .frame(width: 34, height: 34)
                        .background {
                            if cell.done { Circle().fill(DFColor.ink) }
                        }
                        .overlay {
                            if cell.isToday, !cell.done { Circle().stroke(DFColor.ink, lineWidth: 1.5) }
                        }
                    Circle()
                        .fill(DFColor.lime)
                        .frame(width: 6, height: 6)
                        .overlay(Circle().stroke(DFColor.ink, lineWidth: 1.5))
                        .opacity(selected ? 1 : 0)
                }
                .frame(maxWidth: .infinity, minHeight: 46)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(cell.isFuture)
            .accessibilityLabel(RecordsCalendar.dayTitle(key) + (cell.done ? ", 운동한 날" : ""))
            .accessibilityAddTraits(selected ? .isSelected : [])
        } else {
            Color.clear.frame(height: 46).accessibilityHidden(true)
        }
    }

    // MARK: 고른 날

    private var day: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(model.selectedTitle)
                .font(.system(size: 20, weight: .black))
                .kerning(-0.4)
                .foregroundStyle(DFColor.ink)
                .accessibilityAddTraits(.isHeader)
            if let error = model.feelingError {
                Text(error)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Color(hex: 0xB42318))
            }
            if model.entries.isEmpty {
                Text(model.selectedKey == model.todayKey ? "오늘은 아직 기록이 없어요." : "이날은 기록이 없어요.")
                    .font(.system(size: 15))
                    .foregroundStyle(DFColor.mute)
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
            } else {
                ForEach(model.entries) { entry in
                    entryRow(entry)
                }
            }
        }
    }

    private func entryRow(_ entry: RecordsCalendar.Entry) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                PhotoFill(name: DFPhoto.move(entry.exerciseID ?? ""))
                    .frame(width: 44, height: 55)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                VStack(alignment: .leading, spacing: 3) {
                    Text(entry.title)
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(DFColor.ink)
                        .lineLimit(2)
                    Text(entry.detail)
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(DFColor.mute)
                }
                Spacer(minLength: 0)
            }
            .accessibilityElement(children: .combine)
            if entry.canSetFeeling {
                HStack(spacing: 6) {
                    ForEach(Feeling.allCases, id: \.self) { feeling in
                        feelingChip(entry, feeling)
                    }
                }
                .accessibilityElement(children: .contain)
                .accessibilityLabel("느낌")
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.line))
    }

    private func feelingChip(_ entry: RecordsCalendar.Entry, _ feeling: Feeling) -> some View {
        let on = entry.log.feeling == feeling
        return Button {
            Task { await model.setFeeling(entry, feeling) }
        } label: {
            Text(feeling.label)
                .font(.system(size: 13, weight: on ? .bold : .medium))
                .foregroundStyle(on ? .white : DFColor.ink)
                .padding(.horizontal, 12)
                .frame(minHeight: 34)
                .background(on ? DFColor.ink : DFColor.background, in: Capsule())
                .padding(.vertical, 5)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

#Preview {
    RecordsView(model: RecordsModel(repository: PreviewSnackRepository()))
        .environment(AppRouter())
}
