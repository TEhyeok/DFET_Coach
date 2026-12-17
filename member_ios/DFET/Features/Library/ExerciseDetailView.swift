import SwiftUI

/// 회원 #6 동작 상세: 회색 바탕 위 사진 카드(영상이 생기면 영상), 코드와 팩, 이름, 처방 한 줄, 하트,
/// 난이도 단계 탭(처음에는 오늘 스낵의 단계), 하는 방법과 주의사항, 내 기록판, 아래 '이 동작 하기'(고른 단계로).
/// 하트는 바로 바뀌고, 저장에 실패하면 되돌아가며 안내를 보여 준다. Android `ExerciseDetailScreen`과 같다.
struct ExerciseDetailView: View {
    let exercise: Exercise
    /// 오늘 스낵에서 이 동작을 하는 단계. 오늘 스낵에 없으면 nil.
    let plannedLevel: Int?
    /// 내 기록. 안 해 본 동작이면 nil.
    let record: SnackInsights.MoveRecord?
    /// 기록을 불러오지 못했으면 내 기록판에 안내만 보여 준다.
    let recordFailed: Bool
    /// 오늘(yyyy-MM-dd). 내 기록판의 '3일 전'을 센다.
    let today: String
    @State private var isFavorite: Bool
    @State private var level: Int?
    @State private var saveFailed = false
    private let setFavorite: @MainActor (Bool) async -> Bool
    private let onStart: (Int?) -> Void

    init(exercise: Exercise, isFavorite: Bool, plannedLevel: Int?, record: SnackInsights.MoveRecord?, recordFailed: Bool,
         today: String, setFavorite: @escaping @MainActor (Bool) async -> Bool, onStart: @escaping (Int?) -> Void) {
        self.exercise = exercise
        self.plannedLevel = plannedLevel
        self.record = record
        self.recordFailed = recordFailed
        self.today = today
        _isFavorite = State(initialValue: isFavorite)
        _level = State(initialValue: MoveDetail.startLevel(exercise, planned: plannedLevel))
        self.setFavorite = setFavorite
        self.onStart = onStart
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                figure
                titleBlock.padding(.top, 20)
                if saveFailed {
                    Text("즐겨찾기를 저장하지 못했어요. 다시 눌러 주세요.")
                        .font(.system(size: 13))
                        .foregroundStyle(Color(hex: 0xB42318))
                        .padding(.top, 8)
                }
                if let levels = exercise.levels, let level, levels.indices.contains(level - 1) {
                    LevelSection(levels: levels, selected: level, planned: plannedLevel) { self.level = $0 }
                        .padding(.top, 24)
                        .sensoryFeedback(.selection, trigger: level)
                }
                ExerciseInstructions(exercise: exercise).padding(.top, 24)
                RecordBoard(record: record, failed: recordFailed, today: today).padding(.top, 24)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 24)
        }
        .background(Color.white)
        // 내비게이션 막대가 비쳐 올려 넘긴 사진이 시계·뒤로 단추와 겹친다. 그 자리를 흰색으로 덮는다(홈과 같은 방법).
        .overlay(alignment: .top) {
            Color.white
                .ignoresSafeArea(edges: .top)
                .frame(height: 0)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button { onStart(level) } label: {
                Label("이 동작 하기", systemImage: "play.fill")
            }
            .buttonStyle(PrimaryButtonStyle())
            .padding(.horizontal, 20)
            .padding(.top, 10)
            .padding(.bottom, 8)
            .background(Color.white)
        }
        .navigationBarTitleDisplayMode(.inline)
        .hidesTabBar()
    }

    /// 고른 단계의 영상이 있으면 영상(16:9, 소리 없이 되풀이), 없으면 회색 바탕 위에 사진 카드(4:5 전체, 잘리지 않게).
    @ViewBuilder
    private var figure: some View {
        if let url = DFVideo.url(for: exercise, level: level) {
            ExerciseVideo(url: url)
                .aspectRatio(16.0 / 9.0, contentMode: .fit)
                .clipShape(RoundedRectangle(cornerRadius: DFRadius.hero))
                .padding(.top, 8)
        } else {
            DFColor.background
                .frame(height: 300)
                .overlay {
                    PhotoFill(name: DFPhoto.move(exercise.id), alignment: .top)
                        .frame(width: 208, height: 260)
                        .clipShape(RoundedRectangle(cornerRadius: DFRadius.tile))
                        .overlay(RoundedRectangle(cornerRadius: DFRadius.tile).stroke(Color.white, lineWidth: 3))
                        .shadow(color: Color.black.opacity(0.18), radius: 14, y: 6)
                }
                .clipShape(RoundedRectangle(cornerRadius: DFRadius.hero))
                .padding(.top, 8)
        }
    }

    /// 코드와 팩('M02 몸 깨우기'), 큰 이름, 굵은 처방 한 줄, 상황 표시, 오른쪽에 하트.
    private var titleBlock: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 6) {
                if let line = MoveDetail.packLine(exercise) {
                    HStack(spacing: 8) {
                        if let code = exercise.code {
                            Text(code)
                                .font(.system(size: 12, weight: .heavy))
                                .monospacedDigit()
                                .foregroundStyle(.white)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(DFColor.navy, in: Capsule())
                        }
                        if let pack = ExercisePack.of(exercise) {
                            Text(pack.title)
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(DFColor.mute)
                        }
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(line)
                }
                Text(exercise.title)
                    .font(.system(size: 26, weight: .black))
                    .kerning(-0.6)
                    .foregroundStyle(DFColor.ink)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Text(MoveDetail.prescription(exercise))
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                    .fixedSize(horizontal: false, vertical: true)
                if let situation = MoveDetail.situation(exercise) {
                    Text(situation)
                        .font(.system(size: 13))
                        .foregroundStyle(DFColor.mute)
                }
            }
            Spacer(minLength: 0)
            Button {
                let on = !isFavorite
                isFavorite = on
                Task {
                    let saved = await setFavorite(on)
                    saveFailed = !saved
                    if !saved { isFavorite = !on }
                }
            } label: {
                Image(systemName: isFavorite ? "heart.fill" : "heart")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(DFColor.ink)
                    .frame(width: 44, height: 44)
                    .background(DFColor.background, in: RoundedRectangle(cornerRadius: 12))
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(isFavorite ? "즐겨찾기에서 빼기" : "즐겨찾기에 넣기")
            .sensoryFeedback(.impact(weight: .light), trigger: isFavorite)
        }
    }
}

/// 난이도 단계: 회색 바탕 위에서 고른 단계만 흰 칸인 1·2·3단계 탭, 그 아래 회색 상자에 그 단계에서 바꾸는 점.
/// 오늘 스낵의 단계면 상자 안에 라임 점과 한 줄로 알려 주고, 다른 단계를 고르면 오늘 단계를 회색 점과 알려 준다.
private struct LevelSection: View {
    let levels: [String]
    let selected: Int
    let planned: Int?
    let select: (Int) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("난이도 단계")
                .font(.system(size: 18, weight: .black))
                .foregroundStyle(DFColor.ink)
                .accessibilityAddTraits(.isHeader)
            HStack(spacing: 4) {
                ForEach(Array(levels.indices), id: \.self) { index in
                    let number = index + 1
                    let on = number == selected
                    Button { select(number) } label: {
                        Text("\(number)단계")
                            .font(.system(size: 15, weight: on ? .bold : .medium))
                            .foregroundStyle(on ? DFColor.ink : DFColor.mute)
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .background {
                                if on {
                                    RoundedRectangle(cornerRadius: 11)
                                        .fill(Color.white)
                                        .shadow(color: DFColor.ink.opacity(0.08), radius: 3, x: 0, y: 1)
                                }
                            }
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? [.isSelected] : [])
                }
            }
            .padding(3)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: 14))
            VStack(alignment: .leading, spacing: 6) {
                Text(levels[selected - 1])
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(DFColor.ink)
                    .fixedSize(horizontal: false, vertical: true)
                // 오늘 스낵의 단계가 있으면 어느 단계를 골라도 한 줄을 두어 상자 높이가 바뀌지 않게 한다.
                if let planned {
                    let here = selected == planned
                    HStack(spacing: 6) {
                        Circle().fill(here ? DFColor.lime : DFColor.border).frame(width: 6, height: 6)
                        Text(here ? "오늘 스낵에서 하는 단계예요." : "오늘 스낵은 \(planned)단계로 해요.")
                            .font(.system(size: 13))
                            .foregroundStyle(DFColor.mute)
                    }
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
            .accessibilityElement(children: .combine)
        }
    }
}

/// 내 기록판: 제목 아래 회색 카드에 처음 한 날, 마지막으로 한 날, 한 횟수, 줄 아래 최근 느낌(새것부터, 말로).
/// 안 해 본 동작이면 한 줄.
private struct RecordBoard: View {
    let record: SnackInsights.MoveRecord?
    let failed: Bool
    let today: String

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("내 기록")
                .font(.system(size: 18, weight: .black))
                .foregroundStyle(DFColor.ink)
                .accessibilityAddTraits(.isHeader)
            VStack(alignment: .leading, spacing: 14) {
                if failed {
                    note("기록을 불러오지 못했어요.")
                } else if let record {
                    HStack(alignment: .top, spacing: 8) {
                        stat("처음 한 날", MoveDetail.dayText(record.firstDate, today: today))
                        stat("마지막으로 한 날", MoveDetail.agoText(record.lastDate, today: today))
                        stat("한 횟수", "\(record.count)번")
                    }
                    Rectangle().fill(DFColor.border).frame(height: 1)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("최근 느낌 · 새것부터")
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(DFColor.mute)
                        Text(record.recentFeelings.isEmpty ? "남긴 느낌이 없어요." : record.recentFeelings.map(\.label).joined(separator: " · "))
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(record.recentFeelings.isEmpty ? DFColor.mute : DFColor.ink)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .accessibilityElement(children: .combine)
                } else {
                    note("아직 안 해 본 동작이에요.")
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        }
    }

    private func note(_ text: String) -> some View {
        Text(text).font(.system(size: 14)).foregroundStyle(DFColor.mute)
    }

    private func stat(_ label: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(DFColor.mute)
            Text(value)
                .font(.system(size: 17, weight: .heavy))
                .monospacedDigit()
                .foregroundStyle(DFColor.ink)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}
