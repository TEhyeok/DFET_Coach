import SwiftUI

/// GetSet 시안(남색·검정 + 라임)의 색·간격. Android `ui/theme/DfetTheme.kt`와 같은 값이다.
/// 화면마다 강조는 하나만: 어두운 화면은 라임 버튼, 밝은 화면은 잉크(거의 검정) 버튼.
enum DFColor {
    static let navy = Color(hex: 0x141F3A)
    static let navySoft = Color(hex: 0x22345F)
    /// 홈 위쪽이 시작하는 밝은 남색.
    static let navyTop = Color(hex: 0x1B2A52)
    static let deep = Color(hex: 0x0E1730)
    static let black = Color(hex: 0x05070D)
    static let lime = Color(hex: 0xC6FF3D)
    static let ink = Color(hex: 0x0E1424)
    static let mute = Color(hex: 0x6B7385)
    static let line = Color(hex: 0xE6E9EF)
    /// 어두운 바탕 위 글자: 보조, 칸 안, 흐린 순.
    static let onNavyMuted = Color(hex: 0xAEB8D0)
    static let onDark = Color(hex: 0xDDE3F0)
    static let onDarkFaint = Color(hex: 0x8E99B3)
    static let tabInactive = Color(hex: 0x9AA1B0)
    /// 완료 화면(라임 바탕) 위 보조 글자.
    static let onLime = Color(hex: 0x2C3550)
    static let onLimeMuted = Color(hex: 0x3A4560)

    static let background = Color(hex: 0xF4F5F8)
    static let surface = Color.white
    static let text = ink
    static let textSecondary = mute
    static let border = Color(hex: 0xD9DDE5)
    static let divider = line
    static let chipMuted = Color(hex: 0xECEEF2)
    static let chipMutedText = Color(hex: 0x4A5160)
}

/// 시안의 그라데이션. 각도는 CSS 값을 옮겼다.
enum DFGradient {
    /// 홈 위쪽(160°).
    static var homeTop: LinearGradient {
        LinearGradient(stops: [.init(color: DFColor.navyTop, location: 0),
                               .init(color: DFColor.deep, location: 0.55),
                               .init(color: DFColor.black, location: 1)],
                       startPoint: UnitPoint(x: 0.33, y: 0), endPoint: UnitPoint(x: 0.67, y: 1))
    }

    /// 홈 오늘의 스낵 카드(135°).
    static var heroCard: LinearGradient {
        LinearGradient(stops: [.init(color: DFColor.navySoft, location: 0),
                               .init(color: Color(hex: 0x111A33), location: 0.5),
                               .init(color: DFColor.black, location: 1)],
                       startPoint: .topLeading, endPoint: .bottomTrailing)
    }

    /// 사진·영상 자리 바탕(150°).
    static var darkCard: LinearGradient {
        LinearGradient(colors: [DFColor.navySoft, DFColor.black],
                       startPoint: UnitPoint(x: 0.25, y: 0), endPoint: UnitPoint(x: 0.75, y: 1))
    }

    /// 카운트다운 바탕(가운데가 밝다).
    static var countdown: RadialGradient {
        RadialGradient(stops: [.init(color: DFColor.navySoft, location: 0),
                               .init(color: DFColor.deep, location: 0.45),
                               .init(color: DFColor.black, location: 1)],
                       center: UnitPoint(x: 0.5, y: 0.42), startRadius: 0, endRadius: 520)
    }
}

enum DFSpace {
    static let xs: CGFloat = 4
    static let s: CGFloat = 8
    static let m: CGFloat = 14
    static let l: CGFloat = 20
}

enum DFRadius {
    static let card: CGFloat = 16
    static let tile: CGFloat = 20
    static let hero: CGFloat = 24
    static let button: CGFloat = 16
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

/// 아래 변이 오른쪽으로 올라가는 사각형(홈 위쪽 어두운 면).
struct SlantedBottom: Shape {
    var slant: CGFloat = 46

    func path(in rect: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: rect.minX, y: rect.minY))
            p.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
            p.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - slant))
            p.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
            p.closeSubpath()
        }
    }
}

/// "D-FET." 글자 로고(점은 라임).
struct DFLogo: View {
    var size: CGFloat = 22
    var color: Color = .white

    var body: some View {
        (Text("D-FET").foregroundStyle(color) + Text(".").foregroundStyle(DFColor.lime))
            .font(.system(size: size, weight: .black))
            .kerning(-0.5)
            .accessibilityLabel("D-FET")
    }
}

/// 정보 칩(시간·난이도·부위·준비물·표시). `strong`은 시간처럼 먼저 볼 것.
struct InfoChip: View {
    let text: String
    var strong = false

    var body: some View {
        Text(text)
            .font(.system(size: 13, weight: strong ? .bold : .medium))
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .foregroundStyle(strong ? .white : DFColor.chipMutedText)
            .background(strong ? DFColor.ink : DFColor.background, in: Capsule())
    }
}

/// 영상 자리. 주소가 없으면 '영상 준비 중'을 보여 준다.
struct VideoPlaceholder: View {
    var height: CGFloat = 220

    var body: some View {
        Rectangle()
            .fill(DFGradient.darkCard)
            .frame(height: height)
            .overlay {
                VStack(spacing: 8) {
                    Image(systemName: "play.rectangle").font(.system(size: 36))
                    Text("운동 영상 준비 중").font(.footnote)
                }
                .foregroundStyle(DFColor.onNavyMuted)
            }
            .accessibilityElement(children: .combine)
    }
}

/// 동작 순서(1, 2, 3), 난이도 단계, 주의사항.
struct ExerciseInstructions: View {
    let exercise: Exercise

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            VStack(alignment: .leading, spacing: 10) {
                Text("이렇게 해요").font(.system(size: 18, weight: .black)).foregroundStyle(DFColor.ink)
                ForEach(Array(exercise.steps.enumerated()), id: \.offset) { index, step in
                    HStack(alignment: .top, spacing: 10) {
                        Text("\(index + 1)")
                            .font(.system(size: 13, weight: .black))
                            .foregroundStyle(.white)
                            .frame(width: 24, height: 24)
                            .background(DFColor.ink, in: Circle())
                        Text(step).font(.system(size: 15)).foregroundStyle(DFColor.ink)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
            if let levels = exercise.levels, !levels.isEmpty {
                VStack(alignment: .leading, spacing: 10) {
                    Text("난이도 단계").font(.system(size: 18, weight: .black)).foregroundStyle(DFColor.ink)
                    ForEach(Array(levels.enumerated()), id: \.offset) { index, level in
                        HStack(alignment: .firstTextBaseline, spacing: 10) {
                            Text("\(index + 1)단계")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(DFColor.ink)
                                .padding(.horizontal, 9)
                                .padding(.vertical, 4)
                                .background(DFColor.background, in: Capsule())
                            Text(level).font(.system(size: 15)).foregroundStyle(DFColor.ink)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .accessibilityElement(children: .combine)
                    }
                }
            }
            if let caution = exercise.caution {
                Label(caution, systemImage: "exclamationmark.triangle")
                    .font(.system(size: 14))
                    .foregroundStyle(Color(hex: 0x7A3B00))
                    .padding(.horizontal, 14).padding(.vertical, 12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(hex: 0xFFF1E5), in: RoundedRectangle(cornerRadius: 12))
            }
        }
    }
}

/// 밝은 화면의 큰 버튼(잉크 바탕). 어두운 화면의 라임 버튼은 `LimeButtonStyle`.
struct PrimaryButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 17, weight: .bold))
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(isEnabled ? DFColor.ink : DFColor.border, in: RoundedRectangle(cornerRadius: DFRadius.button))
            .opacity(configuration.isPressed ? 0.85 : 1)
            .animation(.easeOut(duration: 0.2), value: configuration.isPressed)
    }
}

/// 어두운 화면의 큰 라임 버튼(바로 시작, 일시정지).
struct LimeButtonStyle: ButtonStyle {
    var height: CGFloat = 54
    var radius: CGFloat = DFRadius.button

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 17, weight: .black))
            .foregroundStyle(DFColor.ink)
            .frame(maxWidth: .infinity, minHeight: height)
            .background(DFColor.lime, in: RoundedRectangle(cornerRadius: radius))
            .opacity(configuration.isPressed ? 0.85 : 1)
            .animation(.easeOut(duration: 0.2), value: configuration.isPressed)
    }
}
