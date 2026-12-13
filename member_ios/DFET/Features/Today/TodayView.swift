import SwiftUI

/// 회원 #3 오늘. 와이어프레임 Main 화면을 따른다.
struct TodayView: View {
    @State var model: TodayModel
    @Environment(AppRouter.self) private var router

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: DFSpace.m) {
                    header
                    if let error = model.loadError {
                        DFCard { Text(error).font(.subheadline).foregroundStyle(DFColor.textSecondary) }
                    }
                    if let hero = model.hero { heroCard(hero) }
                    if model.alarmsOn { slotList } else { alarmsOffCard }
                }
                .padding(DFSpace.l)
            }
            .background(DFColor.background)
            .toolbar(.hidden, for: .navigationBar)
            .task(id: [router.playerClosed, router.alarmSettingsClosed]) { await model.load() }
            .refreshable { await model.load() }
        }
    }

    private var header: some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 2) {
                Text(model.dateTitle).font(.footnote).foregroundStyle(DFColor.textSecondary)
                Text("오늘의 스낵 운동").font(.title2.bold()).foregroundStyle(DFColor.text)
                    .accessibilityAddTraits(.isHeader)
            }
            Spacer()
            Button {
                router.alarmSettingsOpen = true
            } label: {
                Image(systemName: "bell")
                    .font(.system(size: 18))
                    .frame(width: 44, height: 44)
                    .background(DFColor.surface, in: Circle())
                    .overlay(Circle().stroke(DFColor.border))
            }
            .foregroundStyle(DFColor.text)
            .accessibilityLabel("알림 설정")
        }
    }

    private func heroCard(_ state: SlotState) -> some View {
        let plan = state.plan
        let badge = state.status == .now ? "지금" : "다음"
        return VStack(alignment: .leading, spacing: DFSpace.m) {
            HStack(alignment: .top, spacing: DFSpace.m) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("\(badge) · \(plan.slot.label) \(plan.time.text)")
                        .font(.caption.weight(.semibold))
                        .padding(.horizontal, 10).padding(.vertical, 3)
                        .foregroundStyle(DFColor.navy)
                        .background(.white, in: Capsule())
                    Text(plan.exercise.title).font(.title3.bold())
                    Text(plan.exercise.summary).font(.subheadline).foregroundStyle(DFColor.onNavyMuted)
                }
                Spacer(minLength: 0)
                RoundedRectangle(cornerRadius: 14)
                    .fill(DFColor.navySoft)
                    .frame(width: 84, height: 84)
                    .overlay(Image(systemName: "play.fill").font(.title2))
                    .accessibilityHidden(true)
            }
            Button {
                router.startPlayer(date: model.dateKey, slot: plan.slot)
            } label: {
                Text("시작하기").font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 50)
                    .foregroundStyle(DFColor.navy)
                    .background(.white, in: RoundedRectangle(cornerRadius: DFRadius.button))
            }
        }
        .foregroundStyle(.white)
        .padding(18)
        .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.hero))
    }

    private var slotList: some View {
        VStack(alignment: .leading, spacing: DFSpace.s) {
            DFCard {
                Text("오늘 알림 \(model.states.count)번").font(.headline)
                    .padding(.bottom, 6)
                ForEach(model.states) { state in
                    Divider().overlay(DFColor.divider)
                    slotRow(state)
                }
            }
            if let next = model.nextAlarm {
                Text("다음 알림은 \(next.slot.label) \(next.time.text)이에요. 알림을 누르면 그 운동 영상이 바로 열려요.")
                    .font(.footnote).foregroundStyle(DFColor.textSecondary)
                    .padding(.horizontal, 4)
            }
        }
    }

    private func slotRow(_ state: SlotState) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading) {
                Text(state.plan.slot.label)
                Text(state.plan.time.text)
            }
            .font(.footnote).foregroundStyle(DFColor.textSecondary)
            .frame(width: 44, alignment: .leading)
            VStack(alignment: .leading, spacing: 0) {
                Text(state.plan.exercise.title).font(.subheadline.weight(.semibold))
                Text("\(state.plan.exercise.durationMinutes)분 · \(state.plan.exercise.difficulty.label)")
                    .font(.footnote).foregroundStyle(DFColor.textSecondary)
            }
            Spacer()
            StatusChip(status: state.status)
        }
        .padding(.vertical, 10)
        .accessibilityElement(children: .combine)
    }

    private var alarmsOffCard: some View {
        DFCard {
            VStack(alignment: .leading, spacing: 10) {
                Text("운동 알림이 꺼져 있어요").font(.headline)
                Text("정한 시간에 짧은 운동을 알려 드려요. 하루 최대 3번이고, 언제든 끌 수 있어요.")
                    .font(.subheadline).foregroundStyle(DFColor.textSecondary)
                Button("알림 켜기") { router.alarmSettingsOpen = true }
                    .font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .foregroundStyle(.white)
                    .background(DFColor.navy, in: RoundedRectangle(cornerRadius: 12))
            }
            .padding(.vertical, 6)
        }
    }
}

#Preview {
    TodayView(model: TodayModel(repository: PreviewSnackRepository(),
                                alarmSettings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))))
        .environment(AppRouter())
}
