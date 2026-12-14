import SwiftUI

/// 동작 그림(선 그림). 영상이 들어오기 전까지 카드·플레이어에서 동작을 보여 준다.
/// 좌표는 시안 SVG(64×64)를 그대로 옮겼고, Android `ui/components/Pictogram.kt`와 같다.
enum PictogramKind: CaseIterable, Sendable {
    case squat, overheadStretch, wallPush, calfRaise, march, twist, shoulderRoll, standing

    /// 운동 ID → 그림. 모르는 운동은 서 있는 그림.
    init(exerciseID: String) {
        self = switch exerciseID {
        case "chair-squat": .squat
        case "neck-shoulder-stretch": .overheadStretch
        case "wall-push-up": .wallPush
        case "calf-raise": .calfRaise
        case "march-in-place": .march
        case "seated-back-twist": .twist
        case "shoulder-roll": .shoulderRoll
        default: .standing
        }
    }

    struct Figure {
        let head: CGPoint
        /// 몸·팔·다리(M, L, Q 절대 좌표).
        let body: String
        /// 점선(벽, 돌리는 방향).
        var dashed: String?
        var dash: [CGFloat] = []
    }

    var figure: Figure {
        switch self {
        case .squat:
            Figure(head: CGPoint(x: 30, y: 13), body: "M30 18 L27 33 L38 37 L36 52 M27 33 L18 40 L22 52 M29 22 L44 24")
        case .overheadStretch:
            Figure(head: CGPoint(x: 35, y: 13), body: "M32 18 L32 38 M32 38 L26 54 M32 38 L38 54 M32 22 L24 30 L33 13 M32 22 L42 32")
        case .wallPush:
            Figure(head: CGPoint(x: 46, y: 14), body: "M43 19 L22 46 L18 56 M22 46 L26 56 M40 23 L54 22 M37 27 L54 30",
                   dashed: "M56 8 L56 58", dash: [3, 4])
        case .calfRaise:
            Figure(head: CGPoint(x: 32, y: 10),
                   body: "M32 15 L32 36 M32 20 L24 30 M32 20 L40 30 M32 36 L28 50 L29 56 M32 36 L36 50 L37 56 M22 60 L42 60")
        case .march:
            Figure(head: CGPoint(x: 32, y: 10), body: "M32 15 L32 34 M32 20 L22 28 M32 20 L42 14 M32 34 L42 36 L40 46 M32 34 L30 56")
        case .twist:
            Figure(head: CGPoint(x: 32, y: 10), body: "M32 15 L32 36 M20 22 L44 26 M32 36 L26 56 M32 36 L38 56",
                   dashed: "M14 30 Q32 40 50 30", dash: [2, 4])
        case .shoulderRoll:
            Figure(head: CGPoint(x: 32, y: 10), body: "M32 15 L32 36 M32 20 L25 33 M32 20 L39 33 M32 36 L27 56 M32 36 L37 56",
                   dashed: "M23 25 Q21 15 29 15 M41 25 Q43 15 35 15", dash: [2, 3])
        case .standing:
            Figure(head: CGPoint(x: 32, y: 10), body: "M32 15 L32 36 M32 20 L25 33 M32 20 L39 33 M32 36 L27 56 M32 36 L37 56")
        }
    }
}

struct Pictogram: View {
    let kind: PictogramKind
    var color: Color = DFColor.navy
    /// 64 칸 기준 선 굵기. 작게 그릴수록 굵게(34pt ≈ 3.6, 58pt ≈ 3, 270pt ≈ 2.2).
    var lineWidth: CGFloat = 3

    init(kind: PictogramKind, color: Color = DFColor.navy, lineWidth: CGFloat = 3) {
        self.kind = kind
        self.color = color
        self.lineWidth = lineWidth
    }

    init(exerciseID: String, color: Color = DFColor.navy, lineWidth: CGFloat = 3) {
        self.init(kind: PictogramKind(exerciseID: exerciseID), color: color, lineWidth: lineWidth)
    }

    var body: some View {
        Canvas { context, size in
            let scale = min(size.width, size.height) / 64
            context.translateBy(x: (size.width - 64 * scale) / 2, y: (size.height - 64 * scale) / 2)
            let figure = kind.figure
            let width = lineWidth * scale
            let solid = StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round)
            let head = CGRect(x: (figure.head.x - 5) * scale, y: (figure.head.y - 5) * scale, width: 10 * scale, height: 10 * scale)
            context.stroke(Path(ellipseIn: head), with: .color(color), style: solid)
            context.stroke(Self.path(figure.body, scale: scale), with: .color(color), style: solid)
            if let dashed = figure.dashed {
                let style = StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round, dash: figure.dash.map { $0 * scale })
                context.stroke(Self.path(dashed, scale: scale), with: .color(color), style: style)
            }
        }
        .accessibilityHidden(true)
    }

    /// 그림 데이터가 쓰는 SVG 명령(M, L, Q 절대 좌표)만 읽는다.
    nonisolated static func path(_ data: String, scale: CGFloat) -> Path {
        var tokens: [String] = []
        var current = ""
        for character in data {
            if character.isLetter || character == " " || character == "," {
                if !current.isEmpty { tokens.append(current) }
                current = character.isLetter ? String(character) : ""
                if character.isLetter {
                    tokens.append(current)
                    current = ""
                }
            } else {
                current.append(character)
            }
        }
        if !current.isEmpty { tokens.append(current) }

        var path = Path()
        var command = "M"
        var index = 0
        func number() -> CGFloat {
            defer { index += 1 }
            return index < tokens.count ? CGFloat(Double(tokens[index]) ?? 0) * scale : 0
        }
        while index < tokens.count {
            let token = tokens[index]
            if let first = token.first, first.isLetter {
                command = token
                index += 1
                continue
            }
            switch command {
            case "M":
                let point = CGPoint(x: number(), y: number())
                path.move(to: point)
                command = "L"
            case "L":
                path.addLine(to: CGPoint(x: number(), y: number()))
            case "Q":
                let control = CGPoint(x: number(), y: number())
                path.addQuadCurve(to: CGPoint(x: number(), y: number()), control: control)
            default:
                index += 1
            }
        }
        return path
    }
}

/// 홈 위쪽에 옅게 깔리는 동작 그림 무늬.
struct PictogramPattern: View {
    var color: Color = .white.opacity(0.063)

    var body: some View {
        let kinds = PictogramKind.allCases
        VStack(spacing: 10) {
            ForEach(0..<6, id: \.self) { row in
                HStack(spacing: 12) {
                    ForEach(0..<6, id: \.self) { column in
                        Pictogram(kind: kinds[(row * 6 + column + row) % kinds.count], color: color, lineWidth: 2.4)
                            .frame(width: 56, height: 56)
                    }
                }
            }
        }
        .fixedSize()
        .rotationEffect(.degrees(-8))
        .accessibilityHidden(true)
    }
}
