import CoreGraphics

/// 동작 영상을 휴대폰마다 모양이 다른 영상 자리에 맞춘다. Android `VideoFit`과 같다.
/// 새 규격(1920×1080)은 온몸과 표시가 가운데 4:5 안에 있다. 그 부분이 다 들어오는 한도에서 가장 크게 하고, 양옆 바탕이 남는 곳을 채운다.
/// 예전 규격(1280×720)은 양옆에도 몸이 있을 수 있어 영상 전체가 보이게 한다.
enum VideoFit {
    /// 새 규격 영상의 크기(픽셀).
    static let standard = CGSize(width: 1920, height: 1080)

    /// `area`의 가운데에 놓을 영상의 크기. 자리를 벗어난 바탕은 잘라 낸다.
    static func size(of video: CGSize, in area: CGSize) -> CGSize {
        let ratio = video.width / video.height
        let mustSee = video == standard ? 4.0 / 5.0 : ratio
        let height = min(area.height, area.width / mustSee)
        return CGSize(width: height * ratio, height: height)
    }
}
