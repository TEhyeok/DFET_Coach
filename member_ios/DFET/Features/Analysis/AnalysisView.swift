import SwiftUI

/// 분석(어두운 화면). 위에서부터 이번 학기 막대와 지금까지 움직인 시간, 이번 주 스낵(평일 목표 15)과 모은 카드(라임),
/// 최근 14일 하루 스낵 수, 시간대별 완료율, 하루 평균과 연속 기록, 부위 균형, 앉아 있는 시간을 끊은 횟수.
/// 작은 이름표 아래 큰 숫자, 남색 칸, 강조는 라임 하나. Android `AnalysisScreen`과 같다.
struct AnalysisView: View {
    @State var model: AnalysisModel
    @Environment(AppRouter.self) private var router

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Text("분석")
                        .font(.system(size: 30, weight: .black))
                        .kerning(-0.8)
                        .foregroundStyle(.white)
                        .padding(.top, 12)
                        .accessibilityAddTraits(.isHeader)
                    if let error = model.loadError {
                        Text(error)
                            .font(.system(size: 14))
                            .foregroundStyle(DFColor.onNavyMuted)
                            .padding(.top, 12)
                    }
                    semester
                        .padding(.top, 18)
                    moved
                        .padding(.top, 26)
                    HStack(spacing: 12) {
                        tile("이번 주 스낵", value: model.weekSnacks, total: SnackInsights.weeklyTarget, unit: "번", highlight: false)
                        tile("모은 카드", value: model.collectedCount, total: model.catalog.count, unit: "장", highlight: true)
                    }
                    .padding(.top, 22)
                    recent
                        .padding(.top, 12)
                    slots
                        .padding(.top, 12)
                    HStack(spacing: 12) {
                        smallTile("하루 평균", value: SnackInsights.durationText(seconds: model.averageSeconds), note: "최근 14일")
                        smallTile("연속 기록", value: "\(model.streak)일", note: "주말은 쉬어도 돼요")
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 12)
                    bodyBalance
                        .padding(.top, 12)
                    breaks
                        .padding(.top, 12)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .scrollIndicators(.hidden)
            .background(DFColor.black)
            // 내비게이션 막대가 없어 위로 밀린 내용이 상태 표시줄 밑으로 지나간다. 그 자리를 바탕색으로 덮는다.
            .overlay(alignment: .top) {
                DFColor.black
                    .ignoresSafeArea(edges: .top)
                    .frame(height: 0)
            }
            .toolbar(.hidden, for: .navigationBar)
            .task(id: router.playerClosed) { await model.load() }
            .refreshable { await model.load() }
            .dfTabBar(dark: true)
        }
    }

    /// 이번 학기: 편성 몇 주차(홈 큰 제목과 같다)와 16주 막대.
    @ViewBuilder private var semester: some View {
        if let week = model.semesterWeek {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .firstTextBaseline) {
                    Text("이번 학기")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(DFColor.onNavyMuted)
                    Spacer(minLength: 8)
                    (Text("\(week)주차").foregroundStyle(Color.white)
                        + Text(" / \(model.semesterWeeks)주").foregroundStyle(DFColor.onDarkFaint))
                        .font(.system(size: 15, weight: .bold))
                        .monospacedDigit()
                }
                DFProgressBar(value: week, total: model.semesterWeeks, track: Color.white.opacity(0.12), fill: .white, height: 8)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("이번 학기 \(model.semesterWeeks)주 중 \(week)주차")
        }
    }

    /// 지금까지 움직인 시간: 마친 스낵과 운동 목록 기록 길이의 합.
    private var moved: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("지금까지 움직인 시간")
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(DFColor.onNavyMuted)
            Text(SnackInsights.durationText(seconds: model.movedSeconds))
                .font(.system(size: 42, weight: .black))
                .kerning(-1)
                .foregroundStyle(.white)
                .monospacedDigit()
        }
        .accessibilityElement(children: .combine)
    }

    /// 최근 14일: 하루 마친 시간대 스낵 수 막대. 세 번 다 한 날은 라임, 안 한 날은 바닥의 짧은 선.
    private var recent: some View {
        card {
            header("최근 14일", note: "하루 스낵 수")
            HStack(alignment: .bottom, spacing: 6) {
                ForEach(model.recentDays, id: \.date) { day in
                    dayBar(day)
                }
            }
            .padding(.top, 18)
        }
    }

    private func dayBar(_ day: SnackInsights.DayCount) -> some View {
        let goal = SnackSlot.allCases.count
        let maxHeight: CGFloat = 88
        let isToday = day.date == model.todayKey
        let weekdayIndex = DayKey.isoWeekday(day.date)
        let weekday = SnackStats.weekdayLabels[weekdayIndex - 1]
        let fill = day.count >= goal ? DFColor.lime : day.count > 0 ? DFColor.onDark : Color.white.opacity(0.14)
        let height = day.count > 0 ? max(10, maxHeight * CGFloat(min(day.count, goal)) / CGFloat(goal)) : 4
        return VStack(spacing: 8) {
            RoundedRectangle(cornerRadius: 5)
                .fill(fill)
                .frame(height: height)
                .frame(height: maxHeight, alignment: .bottom)
            Text(isToday ? "오늘" : weekday)
                .font(.system(size: 11, weight: isToday ? .bold : .medium))
                .foregroundStyle(isToday ? Color.white : weekdayIndex > 5 ? DFColor.onDarkFaint.opacity(0.6) : DFColor.onDarkFaint)
                .lineLimit(1)
                .fixedSize()
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(MoveDetail.dayText(day.date, today: model.todayKey)) \(weekday)요일 스낵 \(day.count)번")
    }

    /// 시간대별 완료율: 어제까지 최근 14일의 평일 중 그 시간대 스낵을 마친 날.
    private var slots: some View {
        let rates = model.slotRates
        let days = rates[.morning]?.days ?? 0
        return card {
            header("시간대별 완료율", note: days > 0 ? "평일 \(days)일 기준" : "아직 셀 날이 없어요")
            VStack(spacing: 14) {
                ForEach(SnackSlot.allCases) { slot in
                    let rate = rates[slot] ?? SnackInsights.SlotRate(done: 0, days: 0)
                    meterRow(slot.label, value: rate.done, total: rate.days,
                             text: rate.days > 0 ? "\(rate.percent)%" : "-", fill: .white)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("\(slot.label) 완료율 \(rate.percent)퍼센트, 평일 \(rate.days)일 중 \(rate.done)일")
                }
            }
            .padding(.top, 16)
        }
    }

    /// 부위 균형: 부위별 한 횟수. 가장 많이 한 부위만 흰색, 나머지는 옅게.
    private var bodyBalance: some View {
        let counts = model.bodyParts
        let top = counts.values.max() ?? 0
        return card {
            header("부위 균형", note: "동작 횟수")
            VStack(spacing: 14) {
                ForEach(BodyPart.allCases, id: \.self) { part in
                    let count = counts[part] ?? 0
                    meterRow(part.label, value: count, total: top, text: "\(count)",
                             fill: top > 0 && count == top ? .white : DFColor.onDarkFaint)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("\(part.label) \(count)번")
                }
            }
            .padding(.top, 16)
        }
    }

    /// 강조 칸: 앉아 있는 시간을 끊은 횟수(마친 기록 수).
    private var breaks: some View {
        let count = model.sittingBreaks
        return HStack(spacing: 12) {
            Group {
                if count > 0 {
                    Text("앉아 있는 시간을 ") + Text("\(count)번").foregroundStyle(DFColor.lime) + Text(" 끊었어요")
                } else {
                    Text("스낵 한 번이 앉아 있는 시간을 한 번 끊어요")
                }
            }
            .font(.system(size: 17, weight: .bold))
            .foregroundStyle(.white)
            Spacer(minLength: 0)
            Circle()
                .fill(DFColor.lime)
                .frame(width: 8, height: 8)
                .accessibilityHidden(true)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.tile).stroke(DFColor.lime.opacity(0.35)))
        .accessibilityElement(children: .combine)
    }

    /// 남색 칸: 작은 이름표, 그 아래 큰 숫자와 '/목표'.
    private func tile(_ label: String, value: Int, total: Int, unit: String, highlight: Bool) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(label)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(DFColor.onNavyMuted)
            (Text("\(value)").foregroundStyle(highlight ? DFColor.lime : Color.white)
                + Text("/\(total)")
                .font(.system(size: 18, weight: .bold))
                .foregroundStyle(DFColor.onDarkFaint))
                .font(.system(size: 36, weight: .black))
                .monospacedDigit()
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.tile).stroke(Color.white.opacity(0.08)))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(label) \(total)\(unit) 중 \(value)\(unit)")
    }

    /// 작은 남색 칸: 이름표, 숫자, 기준 한 줄.
    private func smallTile(_ label: String, value: String, note: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(DFColor.onNavyMuted)
            Text(value)
                .font(.system(size: 26, weight: .black))
                .foregroundStyle(.white)
                .monospacedDigit()
                .minimumScaleFactor(0.7)
                .lineLimit(1)
            Text(note)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(DFColor.onDarkFaint)
        }
        .padding(18)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.tile).stroke(Color.white.opacity(0.08)))
        .accessibilityElement(children: .combine)
    }

    /// 남색 묶음 칸.
    private func card<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 0, content: content)
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.tile))
            .overlay(RoundedRectangle(cornerRadius: DFRadius.tile).stroke(Color.white.opacity(0.08)))
    }

    /// 묶음 칸 제목과 오른쪽 기준 글자.
    private func header(_ title: String, note: String) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.system(size: 16, weight: .bold))
                .foregroundStyle(.white)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 8)
            Text(note)
                .font(.system(size: 13, weight: .medium))
                .foregroundStyle(DFColor.onDarkFaint)
        }
    }

    /// 이름, 막대, 오른쪽 값 한 줄.
    private func meterRow(_ label: String, value: Int, total: Int, text: String, fill: Color) -> some View {
        HStack(spacing: 14) {
            Text(label)
                .font(.system(size: 15, weight: .medium))
                .foregroundStyle(DFColor.onDark)
                .frame(width: 72, alignment: .leading)
            DFProgressBar(value: value, total: total, track: Color.white.opacity(0.12), fill: fill, height: 8)
            Text(text)
                .font(.system(size: 15, weight: .bold))
                .foregroundStyle(.white)
                .monospacedDigit()
                .frame(minWidth: 40, alignment: .trailing)
        }
    }
}

#Preview {
    AnalysisView(model: AnalysisModel(repository: PreviewSnackRepository()))
        .environment(AppRouter())
}
