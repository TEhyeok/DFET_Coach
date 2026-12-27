import AVFoundation
import SwiftUI
import UIKit

/// 앱에 넣은 동작 영상. 파일은 `contracts/snack/videos/`에 있고 Android와 같은 이름을 쓴다(이슈 #218).
enum DFVideo {
    /// 동작 영상 파일 이름(16:9, 소리 없음).
    static func move(_ exerciseID: String) -> String { "move-\(exerciseID).mp4" }

    /// 그 운동의 영상: 서버 주소(`videoURL`)가 있으면 그것, 없으면 앱에 넣은 영상. 둘 다 없으면 nil(사진을 보인다).
    static func url(for exercise: Exercise, in bundle: Bundle = .main) -> URL? {
        exercise.videoURL ?? bundle.url(forResource: "move-\(exercise.id)", withExtension: "mp4")
    }
}

/// 동작 영상: 소리 없이 저절로 되풀이하고 재생 버튼·막대는 없다. 휴대폰마다 다른 자리에 저절로 맞추고(`VideoFit`) 남는 곳은 스튜디오 바탕색으로 채운다.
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
    private let player = AVQueuePlayer()
    private let video = AVPlayerLayer()
    private var videoSize = VideoFit.standard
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
        clipsToBounds = true
        isAccessibilityElement = false
        player.isMuted = true
        // 동작 상세에서 영상이 도는 동안에도 화면은 평소처럼 꺼진다(플레이어 화면은 따로 켜 둔다).
        player.preventsDisplaySleepDuringVideoPlayback = false
        video.player = player
        layer.addSublayer(video)
        NotificationCenter.default.addObserver(
            self, selector: #selector(appBecameActive), name: UIApplication.didBecomeActiveNotification, object: nil
        )
    }

    /// 자리의 크기가 바뀔 때마다(휴대폰 종류, 접고 펼치기) 영상을 다시 맞춘다.
    override func layoutSubviews() {
        super.layoutSubviews()
        let size = VideoFit.size(of: videoSize, in: bounds.size)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        video.frame = CGRect(
            x: (bounds.width - size.width) / 2, y: (bounds.height - size.height) / 2, width: size.width, height: size.height
        )
        CATransaction.commit()
    }

    func show(_ url: URL, playing: Bool) {
        if url != self.url {
            self.url = url
            looper?.disableLooping()
            player.removeAllItems()
            looper = AVPlayerLooper(player: player, templateItem: AVPlayerItem(url: url))
            Task { [weak self] in
                guard let size = await Self.pixelSize(of: url), size.height > 0, let self, self.url == url else { return }
                self.videoSize = size
                self.setNeedsLayout()
            }
        }
        self.playing = playing
        if playing { player.play() } else { player.pause() }
    }

    /// 영상 파일의 가로·세로(픽셀). 읽지 못하면 nil.
    private nonisolated static func pixelSize(of url: URL) async -> CGSize? {
        let track = try? await AVURLAsset(url: url).loadTracks(withMediaType: .video).first
        return try? await track?.load(.naturalSize)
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
