import AVFoundation
import SwiftUI
import UIKit

/// 앱에 넣은 동작 영상. 파일은 `contracts/snack/videos/`에 있고 Android와 같은 이름을 쓴다(이슈 #218).
enum DFVideo {
    /// 동작 영상 파일 이름(16:9, 소리 없음). 단계를 주면 그 단계만의 영상 `move-<id>-l<단계>.mp4`.
    static func move(_ exerciseID: String, level: Int? = nil) -> String {
        level.map { "move-\(exerciseID)-l\($0).mp4" } ?? "move-\(exerciseID).mp4"
    }

    /// 그 운동·단계의 영상. 그 단계만의 영상이 있으면 그것. 없으면 기본 영상(서버 주소 `videoURL`, 그다음 앱에 넣은 영상)을
    /// 쓰는데, 기본 영상이 그 단계의 자세일 때만(`Exercise.defaultVideoFits`). 아니면 nil이고 사진을 보인다.
    static func url(for exercise: Exercise, level: Int? = nil, in bundle: Bundle = .main) -> URL? {
        if let level, let own = bundle.url(forResource: "move-\(exercise.id)-l\(level)", withExtension: "mp4") {
            return own
        }
        guard exercise.defaultVideoFits(level: level) else { return nil }
        return exercise.videoURL ?? bundle.url(forResource: "move-\(exercise.id)", withExtension: "mp4")
    }
}

/// 동작 영상: 소리 없이 저절로 되풀이하고 재생 버튼·막대는 없다. 영상 전체가 보이게 넣고 남는 곳은 스튜디오 바탕색으로 채운다.
struct ExerciseVideo: UIViewRepresentable {
    let url: URL
    /// false면 멈춘다(플레이어를 일시정지했을 때).
    var playing = true

    func makeUIView(context: Context) -> LoopingVideoView {
        let view = LoopingVideoView()
        view.show(url, playing: playing)
        return view
    }

    func updateUIView(_ view: LoopingVideoView, context: Context) {
        view.show(url, playing: playing)
    }

    static func dismantleUIView(_ view: LoopingVideoView, coordinator: ()) {
        view.stop()
    }
}

/// `ExerciseVideo`가 쓰는 재생 화면. 앱이 뒤로 갔다 돌아오면 이어서 재생한다.
final class LoopingVideoView: UIView {
    override class var layerClass: AnyClass { AVPlayerLayer.self }

    private let player = AVQueuePlayer()
    private var looper: AVPlayerLooper?
    private var url: URL?
    private var playing = false

    override init(frame: CGRect) {
        super.init(frame: frame)
        setUp()
    }

    required init?(coder: NSCoder) {
        super.init(coder: coder)
        setUp()
    }

    private func setUp() {
        backgroundColor = UIColor(DFColor.studio)
        isAccessibilityElement = false
        player.isMuted = true
        // 동작 상세에서 영상이 도는 동안에도 화면은 평소처럼 꺼진다(플레이어 화면은 따로 켜 둔다).
        player.preventsDisplaySleepDuringVideoPlayback = false
        if let layer = layer as? AVPlayerLayer {
            layer.player = player
            layer.videoGravity = .resizeAspect
        }
        NotificationCenter.default.addObserver(
            self, selector: #selector(appBecameActive), name: UIApplication.didBecomeActiveNotification, object: nil
        )
    }

    func show(_ url: URL, playing: Bool) {
        if url != self.url {
            self.url = url
            looper?.disableLooping()
            player.removeAllItems()
            looper = AVPlayerLooper(player: player, templateItem: AVPlayerItem(url: url))
        }
        self.playing = playing
        if playing { player.play() } else { player.pause() }
    }

    func stop() {
        playing = false
        player.pause()
        looper?.disableLooping()
        looper = nil
        player.removeAllItems()
    }

    /// 앱이 뒤로 가면 시스템이 영상을 멈춘다. 돌아오면 멈추기 전처럼 다시 돌린다.
    @objc private func appBecameActive() {
        if playing { player.play() }
    }
}
