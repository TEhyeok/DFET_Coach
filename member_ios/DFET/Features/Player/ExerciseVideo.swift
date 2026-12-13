import AVKit
import SwiftUI

/// 운동 영상. 주소가 없으면 자리 표시를 보여 준다. 영상이 들어오면(콘텐츠 준비 뒤) 여기서 그대로 재생된다.
struct ExerciseVideo: View {
    let url: URL?
    @State private var player: AVPlayer?

    var body: some View {
        Group {
            if let player {
                VideoPlayer(player: player).frame(height: 220)
            } else {
                VideoPlaceholder()
            }
        }
        .onAppear {
            if player == nil, let url { player = AVPlayer(url: url) }
        }
        .onDisappear { player?.pause() }
    }
}
