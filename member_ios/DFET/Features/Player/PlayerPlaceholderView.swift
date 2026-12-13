import SwiftUI

/// 회원 #4 운동 플레이어 자리. PR 2에서 영상 재생·완료·난이도 느낌을 붙인다.
struct PlayerPlaceholderView: View {
    let request: PlayerRequest
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: DFSpace.l) {
            Spacer()
            Image(systemName: "play.rectangle").font(.system(size: 56))
            Text("운동 플레이어").font(.title2.bold())
            Text("\(request.date) · \(request.slot.label)")
                .foregroundStyle(DFColor.onNavyMuted)
            Spacer()
            Button("닫기") { dismiss() }
                .font(.headline)
                .frame(maxWidth: .infinity, minHeight: 50)
                .foregroundStyle(DFColor.navy)
                .background(.white, in: RoundedRectangle(cornerRadius: DFRadius.button))
        }
        .foregroundStyle(.white)
        .padding(DFSpace.l)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(DFColor.navy)
    }
}
