import SwiftUI
import UIKit

/// 앱에 넣은 실사 사진. 파일은 `contracts/snack/photos/`에 있고 Android와 같은 이름을 쓴다.
enum DFPhoto {
    /// 동작 사진(세로 4:5).
    static func move(_ exerciseID: String) -> String { "move-\(exerciseID).jpg" }

    /// 로그인 바탕(세로 9:16).
    static let login = "hero-login.jpg"

    /// 번들에 있는 사진. 아직 없는 사진은 nil.
    static func image(_ name: String) -> UIImage? { UIImage(named: name) }
}

/// 사진으로 틀을 꽉 채운다(넘치는 쪽은 잘린다). 틀 크기는 쓰는 쪽이 정한다.
/// 사진이 아직 없으면 남색 바탕만 보인다.
struct PhotoFill: View {
    let name: String
    /// 넘칠 때 맞춰 둘 쪽.
    var alignment: Alignment = .center

    var body: some View {
        Rectangle()
            .fill(DFGradient.darkCard)
            .overlay(alignment: alignment) {
                if let image = DFPhoto.image(name) {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                        // 잘려 안 보이는 부분이 옆 카드의 누름을 가로채지 않게 한다.
                        .allowsHitTesting(false)
                }
            }
            .clipped()
            .accessibilityHidden(true)
    }
}

/// 같은 사진을 흐리게 늘려 깐 바탕(동작 상세 위쪽). 사진이 없으면 남색 바탕만 보인다. Android `PhotoBackdrop`과 같다.
struct PhotoBackdrop: View {
    let name: String

    var body: some View {
        Rectangle()
            .fill(DFGradient.darkCard)
            .overlay {
                if let image = DFPhoto.image(name) {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                        .blur(radius: 28, opaque: true)
                }
            }
            .clipped()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

/// 사진 전체가 보이게 넣고, 양옆에 남는 자리는 같은 사진을 흐리게 깔아 채운다(플레이어 무대).
/// 동작 사진은 밝은 스튜디오 바탕이라 흐린 가장자리가 바탕과 그대로 이어진다.
struct PhotoFit: View {
    let name: String

    var body: some View {
        if let image = DFPhoto.image(name) {
            Color.clear
                .overlay {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                        .blur(radius: 28, opaque: true)
                }
                .overlay {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFit()
                }
                .clipped()
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        } else {
            PhotoFill(name: name)
        }
    }
}
