import AVFoundation
import UIKit

/// 플레이어의 신호음과 음성 안내를 낸다(이슈 #236). 무엇을 낼지는 `PlayerCues`가 정한다.
///
/// - 오디오 세션은 `.ambient`: 무음 스위치를 켜면 소리가 나지 않고, 사용자가 듣던 음악은 멈추지 않고 함께 나온다.
/// - 파일은 Android와 같은 이름으로 번들 맨 위에 있다. 신호음은 `contracts/snack/sounds/`, 음성은 `contracts/snack/voice/`.
///   음성 파일이 아직 없으면 그 줄은 건너뛴다(신호음만 난다).
@MainActor
final class CueSounds {
    private let bundle: Bundle
    private var beeps: [PlayerCues.Beep: AVAudioPlayer] = [:]
    private let voice = AVQueuePlayer()

    init(bundle: Bundle = .main) {
        self.bundle = bundle
        try? AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default)
        for beep in PlayerCues.Beep.allCases {
            guard let url = bundle.url(forResource: "beep-\(beep.rawValue)", withExtension: "wav"),
                  let player = try? AVAudioPlayer(contentsOf: url) else { continue }
            player.prepareToPlay()
            beeps[beep] = player
        }
    }

    /// 음성이 나오는 중인지.
    var isSpeaking: Bool { voice.currentItem != nil }

    func play(_ cue: PlayerCues.Cue, sound: Bool, voice speak: Bool) {
        guard sound || speak else { return }
        try? AVAudioSession.sharedInstance().setActive(true)
        if sound, let beep = cue.beep, let player = beeps[beep] {
            player.currentTime = 0
            player.play()
        }
        guard speak, !cue.voice.isEmpty, !(cue.timed && isSpeaking) else { return }
        // 앞 음성이 남아 있으면 그 뒤에 잇는다(카운트다운이 짧아 시작 안내가 첫 동작까지 이어진다).
        for name in cue.voice {
            let base = (name as NSString).deletingPathExtension
            guard let url = bundle.url(forResource: base, withExtension: "mp3") else { continue }
            voice.insert(AVPlayerItem(url: url), after: nil)
        }
        voice.play()
    }

    /// 신호마다 다른 진동(이슈 #238).
    func vibrate(_ haptic: PlayerCues.Haptic) {
        switch haptic {
        case .firm: UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
        case .light: UIImpactFeedbackGenerator(style: .light).impactOccurred()
        case .soft: UIImpactFeedbackGenerator(style: .soft).impactOccurred()
        case .success: UINotificationFeedbackGenerator().notificationOccurred(.success)
        case .double:
            let generator = UIImpactFeedbackGenerator(style: .medium)
            generator.impactOccurred()
            Task { @MainActor in
                try? await Task.sleep(for: .milliseconds(120))
                generator.impactOccurred()
            }
        }
    }

    /// 일시정지·닫기: 나오던 음성을 멈추고 남은 음성을 지운다.
    func stop() {
        voice.pause()
        voice.removeAllItems()
    }
}
