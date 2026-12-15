import SwiftUI

/// 라이브러리 운동팩 카드: 이름과 동작 수, 한 줄 설명, 모은 비율 막대, 오른쪽에 모은 동작 사진 카드 부채꼴.
/// 하나도 모으지 않은 팩은 사진 대신 뒷면 카드. Android `PackCard`와 같다.
struct PackCard: View {
    let pack: ExercisePack
    let total: Int
    /// 이 팩에서 모은 동작(동작 목록 순서).
    let collected: [String]

    var body: some View {
        HStack(alignment: .center, spacing: 10) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 8) {
                    Text(pack.title)
                        .font(.system(size: 19, weight: .heavy))
                        .foregroundStyle(DFColor.ink)
                    Text("\(total)개")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(DFColor.mute)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .overlay(Capsule().stroke(DFColor.border, lineWidth: 1))
                }
                Text(pack.summary)
                    .font(.system(size: 13.5))
                    .foregroundStyle(DFColor.mute)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 6)
                DFProgressBar(value: collected.count, total: total, track: DFColor.border)
                    .padding(.top, 16)
                Text("모은 카드 \(collected.count)/\(total)")
                    .font(.system(size: 13, weight: .medium))
                    .monospacedDigit()
                    .foregroundStyle(DFColor.mute)
                    .padding(.top, 8)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            FannedCards(exerciseIDs: Array(collected.prefix(3)))
        }
        .padding(18)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(pack.title), \(total)개 중 \(collected.count)개 모음")
        .accessibilityAddTraits(.isButton)
    }
}

/// 팩 카드와 보관함 카드 오른쪽: 카드를 부채꼴로 겹친다(최대 3장, 마지막이 맨 위).
/// 뒷면에 코드를 적으면 맨 위 카드에 물음표를 둔다(보관함 '아직 안 해 본 동작'). Android `FannedCards`와 같다.
struct FannedCards: View {
    enum Face: Hashable {
        case photo(String)
        case back(code: String?)
    }

    let faces: [Face]

    /// 팩 카드: 모은 동작 사진, 하나도 없으면 뒷면 카드 셋.
    init(exerciseIDs: [String]) {
        faces = exerciseIDs.isEmpty ? Array(repeating: .back(code: nil), count: 3) : exerciseIDs.map { .photo($0) }
    }

    init(faces: [Face]) {
        self.faces = faces
    }

    var body: some View {
        let count = faces.count
        ZStack {
            ForEach(Array(faces.enumerated()), id: \.offset) { index, face in
                Group {
                    switch face {
                    case .photo(let id):
                        PhotoFill(name: DFPhoto.move(id), alignment: .top)
                    case .back(let code):
                        CardBack().overlay {
                            if let code {
                                codedBack(code, isTop: index == count - 1)
                            }
                        }
                    }
                }
                .frame(width: 60, height: 75)
                .clipShape(RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.white, lineWidth: 2))
                .shadow(color: Color.black.opacity(0.12), radius: 5, y: 3)
                .rotationEffect(.degrees(Self.angle(index, of: count)))
                .offset(x: Self.offset(index, of: count))
            }
        }
        .frame(width: 104, height: 100)
        .accessibilityHidden(true)
    }

    /// 뒷면 왼쪽 위에 코드, 맨 위 카드에만 가운데 물음표(팩 상세의 뒷면 카드와 같은 모양을 작게).
    private func codedBack(_ code: String, isTop: Bool) -> some View {
        ZStack(alignment: .topLeading) {
            Color.clear
            if isTop {
                Text("?")
                    .font(.system(size: 20, weight: .heavy))
                    .foregroundStyle(Color.white.opacity(0.3))
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            Text(code)
                .font(.system(size: 9, weight: .heavy))
                .monospacedDigit()
                .foregroundStyle(Color.white.opacity(0.6))
                .padding(6)
        }
    }

    /// 한 장이면 살짝 기울이고, 여러 장이면 -10도에서 8도까지 고르게 편다.
    static func angle(_ index: Int, of count: Int) -> Double {
        count == 1 ? 4 : -10 + 18 * Double(index) / Double(count - 1)
    }

    static func offset(_ index: Int, of count: Int) -> CGFloat {
        count == 1 ? 0 : -20 + 40 * CGFloat(index) / CGFloat(count - 1)
    }
}

/// 아직 모으지 않은 카드의 뒷면: 남색 바탕에 흐린 D-FET 무늬. 넓은 카드(내 정보)는 `sparse`로 글자 사이를 넓혀
/// 가로를 채우고, 위에 올린 이름이 묻히지 않게 한다.
struct CardBack: View {
    var sparse = false

    var body: some View {
        DFColor.navy
            .overlay(alignment: .topLeading) {
                VStack(alignment: .leading, spacing: 7) {
                    ForEach(0..<18, id: \.self) { row in
                        Text(sparse ? String(repeating: "D-FET ·           ", count: 8) : String(repeating: "D-FET   ", count: 6))
                            .font(.system(size: 10, weight: .heavy))
                            .foregroundStyle(Color.white.opacity(0.07))
                            .fixedSize()
                            .offset(x: row.isMultiple(of: 2) ? -6 : sparse ? -40 : -26)
                    }
                }
                .padding(.top, 4)
            }
            .clipped()
            .accessibilityHidden(true)
    }
}

/// 가는 진행 막대(기본은 밝은 화면의 남색 5pt, 분석은 어두운 화면 색과 8pt). 하나라도 모았으면 10pt는 채운다.
/// `tip`이면 채운 끝을 라임으로 찍는다(화면의 강조 하나). Android `DfProgressBar`와 같다.
struct DFProgressBar: View {
    let value: Int
    let total: Int
    var track: Color = DFColor.line
    var fill: Color = DFColor.navy
    var height: CGFloat = 5
    var tip = false

    var body: some View {
        GeometryReader { geo in
            let ratio = total > 0 ? min(1, CGFloat(value) / CGFloat(total)) : 0
            let width = geo.size.width * ratio
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                if value > 0 {
                    Capsule().fill(fill).frame(width: max(width, 10))
                    if tip {
                        Capsule().fill(DFColor.lime).frame(width: 10).offset(x: max(width, 10) - 10)
                    }
                }
            }
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }
}

/// 팩 상세: 팩 이름과 모은 비율, '모은 카드만' 스위치, 3열 수집 카드. 카드를 누르면 동작 상세.
struct PackView: View {
    let pack: ExercisePack
    /// 이 팩의 동작(동작 목록 순서).
    let exercises: [Exercise]
    let collected: Set<String>
    @State private var collectedOnly = false

    private var collectedCount: Int { exercises.filter { collected.contains($0.id) }.count }
    private var shown: [Exercise] { collectedOnly ? exercises.filter { collected.contains($0.id) } : exercises }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .center, spacing: 12) {
                    Text(pack.title)
                        .font(.system(size: 30, weight: .black))
                        .kerning(-0.8)
                        .foregroundStyle(DFColor.ink)
                        .accessibilityAddTraits(.isHeader)
                    Spacer(minLength: 0)
                    Toggle(isOn: $collectedOnly) {
                        Text("모은 카드만")
                            .font(.system(size: 14, weight: .medium))
                            .foregroundStyle(DFColor.mute)
                    }
                    .toggleStyle(.switch)
                    .tint(DFColor.ink)
                    .fixedSize()
                }
                .padding(.top, 4)
                Text("\(exercises.count)개 중 \(collectedCount)개 모음")
                    .font(.system(size: 15, weight: .bold))
                    .monospacedDigit()
                    .foregroundStyle(DFColor.ink)
                    .padding(.top, 14)
                DFProgressBar(value: collectedCount, total: exercises.count, track: DFColor.border, tip: true)
                    .padding(.top, 10)
                if shown.isEmpty {
                    Text("아직 모은 카드가 없어요. 동작을 한 번 하면 사진 카드로 바뀌어요.")
                        .font(.system(size: 15))
                        .foregroundStyle(DFColor.mute)
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.card))
                        .padding(.top, 20)
                }
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
                    ForEach(shown) { exercise in
                        NavigationLink(value: LibraryRoute.exercise(exercise)) {
                            CollectionCard(exercise: exercise, collected: collected.contains(exercise.id))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.top, 20)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 24)
        }
        .background(DFColor.background)
        .navigationBarTitleDisplayMode(.inline)
        .hidesTabBar()
    }
}

/// 팩 상세의 수집 카드(3열): 모은 동작은 코드·사진·이름·부위, 아직인 동작은 남색 뒷면에 코드와 물음표만.
/// 뒷면만 보고는 무슨 동작인지 모르게 하고(CHJ 의견), 눌러서 상세를 여는 건 모은 카드와 같다.
struct CollectionCard: View {
    let exercise: Exercise
    let collected: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Group {
                if collected {
                    PhotoFill(name: DFPhoto.move(exercise.id), alignment: .top)
                } else {
                    Text("?")
                        .font(.system(size: 30, weight: .heavy))
                        .foregroundStyle(Color.white.opacity(0.3))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .aspectRatio(4 / 5, contentMode: .fit)
            .overlay(alignment: .topLeading) {
                if let code = exercise.code {
                    Text(code)
                        .font(.system(size: 11, weight: .heavy))
                        .monospacedDigit()
                        .foregroundStyle(collected ? DFColor.ink : Color.white.opacity(0.6))
                        .padding(.horizontal, collected ? 7 : 0)
                        .padding(.vertical, 3)
                        .background(collected ? Color.white : Color.clear, in: Capsule())
                        .padding(8)
                }
            }
            VStack(alignment: .leading, spacing: 2) {
                if collected {
                    Text(exercise.title)
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(DFColor.ink)
                        .lineLimit(2)
                        .minimumScaleFactor(0.9)
                    Text(exercise.bodyPart.label)
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(DFColor.mute)
                }
            }
            .padding(.horizontal, 9)
            .padding(.top, 8)
            .frame(maxWidth: .infinity, minHeight: 62, maxHeight: 62, alignment: .topLeading)
        }
        .background {
            if collected { Color.white } else { CardBack() }
        }
        .clipShape(RoundedRectangle(cornerRadius: 14))
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
        .accessibilityAddTraits(.isButton)
    }

    /// 뒷면은 읽어 줄 때도 이름을 빼고 코드만.
    private var accessibilityText: String {
        guard collected else { return [exercise.code, "아직 안 모은 카드"].compactMap { $0 }.joined(separator: ", ") }
        let name = [exercise.code, exercise.title].compactMap { $0 }.joined(separator: " ")
        return "\(name), \(exercise.bodyPart.label), 모은 카드"
    }
}

#Preview("팩 상세") {
    let catalog = ExerciseCatalog.bundled
    return NavigationStack {
        PackView(pack: .wakeUp, exercises: ExercisePack.wakeUp.exercises(in: catalog), collected: ["shoulder-roll", "arm-circle", "ankle-circle"])
    }
}
