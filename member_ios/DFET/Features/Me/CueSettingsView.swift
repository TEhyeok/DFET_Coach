import SwiftUI

/// 내 정보 → 소리와 진동(이슈 #236). 운동하는 동안의 신호음, 음성 안내, 진동을 따로 끈다. 이 휴대폰에만 저장한다.
struct CueSettingsView: View {
    @AppStorage(CueSettings.soundKey) private var sound = true
    @AppStorage(CueSettings.voiceKey) private var voice = true
    @AppStorage(CueSettings.vibrationKey) private var vibration = true

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                CueToggleRow(title: "소리", detail: "시작·쉬기·끝과 마지막 3초에 짧은 신호음", isOn: $sound)
                CueToggleRow(title: "음성 안내", detail: "동작 이름과 핵심 한마디, 반대쪽·쉬기 안내", isOn: $voice)
                CueToggleRow(title: "진동", detail: "동작이 바뀔 때와 마지막 3초", isOn: $vibration)
                Text("무음 모드에서는 소리와 음성이 나오지 않아요. 듣던 음악은 멈추지 않아요.")
                    .font(.system(size: 13))
                    .foregroundStyle(DFColor.mute)
                    .padding(.top, 4)
            }
            .padding(20)
        }
        .background(Color.white)
        .navigationTitle("소리와 진동")
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct CueToggleRow: View {
    let title: String
    let detail: String
    @Binding var isOn: Bool

    var body: some View {
        Toggle(isOn: $isOn) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 16, weight: .semibold)).foregroundStyle(DFColor.ink)
                Text(detail).font(.system(size: 13)).foregroundStyle(DFColor.mute)
            }
        }
        .tint(DFColor.ink)
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .frame(minHeight: 56)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .sensoryFeedback(.selection, trigger: isOn)
    }
}
