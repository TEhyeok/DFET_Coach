import SwiftUI

/// 회원 #8 운동 알림 설정. 와이어프레임 '운동 알림'을 따른다.
struct AlarmSettingsView: View {
    @State var model: AlarmSettingsModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.openURL) private var openURL

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: DFSpace.m) {
                    switchCard("운동 알림 받기", note: "정한 시간에 짧은 운동을 알려 드려요. 하루 최대 3번이에요.",
                               isOn: binding(model.settings.enabled) { await model.setEnabled($0) })
                    if model.settings.enabled && model.osBlocked { blockedCard }
                    if model.settings.enabled {
                        sectionTitle("알림 시간")
                        timeList
                        sectionTitle("요일")
                        weekdayRow
                        switchCard("오늘은 쉬기", note: "오늘 남은 알림만 보내지 않아요. 내일은 다시 와요.",
                                   isOn: binding(model.restToday) { await model.setRestToday($0) })
                    } else {
                        Text("알림을 켜면 아침·점심·오후 중에서 시간을 고를 수 있어요.")
                            .font(.subheadline).foregroundStyle(DFColor.textSecondary).padding(.horizontal, 4)
                    }
                    Text("알림에는 운동 이름과 시간만 보여요. 기록이나 검사 결과 같은 건강 정보는 넣지 않아요. 알림은 언제든 끌 수 있어요.")
                        .font(.footnote).foregroundStyle(DFColor.textSecondary)
                        .padding(.horizontal, 4).padding(.top, 8)
                }
                .padding(.horizontal, DFSpace.l)
                .padding(.vertical, 16)
            }
            .background(DFColor.background)
            .navigationTitle("운동 알림")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("닫기") { dismiss() }
                }
            }
            .task { await model.refreshPermission() }
            // 휴대폰 설정에서 돌아오면 다시 확인한다.
            .onChange(of: scenePhase) { _, phase in
                if phase == .active { Task { await model.refreshPermission() } }
            }
        }
        .tint(DFColor.navy)
    }

    private func binding(_ value: Bool, _ set: @escaping @MainActor (Bool) async -> Void) -> Binding<Bool> {
        Binding(get: { value }, set: { newValue in Task { await set(newValue) } })
    }

    private func sectionTitle(_ text: String) -> some View {
        Text(text).font(.subheadline.weight(.bold)).foregroundStyle(DFColor.chipMutedText).padding(.horizontal, 4)
    }

    private func switchCard(_ title: String, note: String, isOn: Binding<Bool>) -> some View {
        Toggle(isOn: isOn) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.headline).foregroundStyle(DFColor.text)
                Text(note).font(.footnote).foregroundStyle(DFColor.textSecondary)
            }
        }
        .tint(DFColor.navy)
        .padding(16)
        .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.border))
    }

    private var blockedCard: some View {
        let warn = Color(hex: 0x7A3B00)
        return VStack(alignment: .leading, spacing: 8) {
            Text("휴대폰 설정에서 D-FET 알림이 꺼져 있어요.").font(.subheadline.weight(.semibold))
            Text("여기서 켜도 휴대폰 설정에서 막혀 있으면 알림이 오지 않아요.").font(.footnote)
            Button("휴대폰 설정 열기") {
                if let url = URL(string: UIApplication.openNotificationSettingsURLString) { openURL(url) }
            }
            .font(.subheadline.weight(.semibold))
            .padding(.horizontal, 14).frame(minHeight: 40)
            .background(.white, in: RoundedRectangle(cornerRadius: 10))
            .overlay(RoundedRectangle(cornerRadius: 10).stroke(warn))
        }
        .foregroundStyle(warn)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16).padding(.vertical, 14)
        .background(Color(hex: 0xFFF1E5), in: RoundedRectangle(cornerRadius: 14))
    }

    private var timeList: some View {
        VStack(spacing: 0) {
            ForEach(Array(SnackSlot.allCases.enumerated()), id: \.element) { index, slot in
                if index > 0 { Divider() }
                HStack(spacing: 12) {
                    Text(slot.label).font(.body.weight(.semibold)).foregroundStyle(DFColor.text)
                    Spacer()
                    DatePicker("\(slot.label) 시간", selection: timeBinding(slot), displayedComponents: .hourAndMinute)
                        .labelsHidden()
                        .environment(\.timeZone, DayKey.timeZone)
                    Toggle("\(slot.label) 알림", isOn: binding(model.settings.slotsOn.contains(slot)) {
                        await model.setSlot(slot, on: $0)
                    })
                    .labelsHidden()
                    .tint(DFColor.navy)
                }
                .padding(.vertical, 8)
            }
        }
        .padding(.horizontal, 16)
        .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.border))
    }

    /// DatePicker는 Date를 다루므로 아무 날(오늘)의 그 시각으로 바꿔 쓴다.
    private func timeBinding(_ slot: SnackSlot) -> Binding<Date> {
        Binding(
            get: { DayKey.date(DayKey.string(from: Date()), at: model.settings.time(slot)) },
            set: { date in Task { await model.setTime(slot, DayKey.clockTime(date)) } }
        )
    }

    private var weekdayRow: some View {
        HStack(spacing: 6) {
            ForEach(AlarmSettingsModel.weekdays, id: \.0) { day, label in
                let on = model.settings.weekdays.contains(day)
                Button {
                    Task { await model.toggleWeekday(day) }
                } label: {
                    Text(label).font(.subheadline.weight(.semibold))
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .foregroundStyle(on ? .white : DFColor.chipMutedText)
                        .background(on ? DFColor.navy : DFColor.surface, in: RoundedRectangle(cornerRadius: 12))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(on ? DFColor.navy : DFColor.border))
                }
                .accessibilityLabel("\(label)요일")
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
        .sensoryFeedback(.selection, trigger: model.settings.weekdays)
    }
}
