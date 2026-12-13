import SwiftUI

/// 1차 와이어프레임의 색·간격. Android `ui/theme/DfetTheme.kt`와 같은 값이다.
/// 디자인 방향이 정해지면 이 파일만 바꾼다.
enum DFColor {
    static let navy = Color(hex: 0x1F2A5A)
    static let navySoft = Color(hex: 0x3A4577)
    static let onNavyMuted = Color(hex: 0xD5DAEA)
    static let background = Color(hex: 0xF4F5F7)
    static let surface = Color.white
    static let text = Color(hex: 0x1F2328)
    static let textSecondary = Color(hex: 0x5B6270)
    static let border = Color(hex: 0xD0D4DB)
    static let divider = Color(hex: 0xE4E7EC)
    static let chipMuted = Color(hex: 0xE4E7EC)
    static let chipMutedText = Color(hex: 0x4A5160)
}

enum DFSpace {
    static let xs: CGFloat = 4
    static let s: CGFloat = 8
    static let m: CGFloat = 14
    static let l: CGFloat = 20
}

enum DFRadius {
    static let card: CGFloat = 16
    static let hero: CGFloat = 20
    static let button: CGFloat = 14
}

extension Color {
    init(hex: UInt32) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: 1
        )
    }
}

/// 흰 바탕 + 테두리 카드.
struct DFCard<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) { content }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
            .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.border, lineWidth: 1))
    }
}

/// 상태 칩(완료·지금·예정).
struct StatusChip: View {
    let status: SlotStatus

    var body: some View {
        Text(status.label)
            .font(.caption.weight(.semibold))
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .foregroundStyle(foreground)
            .background(background, in: Capsule())
            .overlay(Capsule().stroke(status == .now ? DFColor.navy : .clear, lineWidth: 1.5))
    }

    private var foreground: Color {
        switch status {
        case .done: .white
        case .now: DFColor.navy
        case .upcoming, .missed: DFColor.chipMutedText
        }
    }

    private var background: Color {
        switch status {
        case .done: DFColor.navy
        case .now: .clear
        case .upcoming, .missed: DFColor.chipMuted
        }
    }
}
