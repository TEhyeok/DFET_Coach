import SwiftUI

/// 회원 #6 동작 상세: 동작 사진(영상이 생기면 영상), 시간·난이도·표시, 하는 방법, 주의사항. 하트로 즐겨찾기.
struct ExerciseDetailView: View {
    let exercise: Exercise
    @State private var isFavorite: Bool
    @State private var saveFailed = false
    private let setFavorite: @MainActor (Bool) async -> Bool
    private let onStart: () -> Void

    init(exercise: Exercise, isFavorite: Bool,
         setFavorite: @escaping @MainActor (Bool) async -> Bool, onStart: @escaping () -> Void) {
        self.exercise = exercise
        _isFavorite = State(initialValue: isFavorite)
        self.setFavorite = setFavorite
        self.onStart = onStart
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                figure
                Text(exercise.title)
                    .font(.system(size: 26, weight: .black))
                    .kerning(-0.6)
                    .foregroundStyle(DFColor.ink)
                    .padding(.top, 20)
                    .accessibilityAddTraits(.isHeader)
                FlowChips(exercise: exercise).padding(.top, 10)
                if saveFailed {
                    Text("즐겨찾기를 저장하지 못했어요. 다시 눌러 주세요.")
                        .font(.system(size: 13))
                        .foregroundStyle(Color(hex: 0xB42318))
                        .padding(.top, 8)
                }
                ExerciseInstructions(exercise: exercise).padding(.top, 22)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 24)
        }
        .background(Color.white)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button(action: onStart) {
                Label("이 동작 하기", systemImage: "play.fill")
            }
            .buttonStyle(PrimaryButtonStyle())
            .padding(.horizontal, 20)
            .padding(.top, 10)
            .padding(.bottom, 8)
            .background(Color.white)
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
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
                        .foregroundStyle(DFColor.ink)
                }
                .accessibilityLabel(isFavorite ? "즐겨찾기에서 빼기" : "즐겨찾기에 넣기")
            }
        }
        .hidesTabBar()
    }

    @ViewBuilder
    private var figure: some View {
        if let url = exercise.videoURL {
            ExerciseVideo(url: url)
                .clipShape(RoundedRectangle(cornerRadius: DFRadius.hero))
        } else {
            // 동작이 잘리지 않게 사진 전체(4:5)를 보여 준다.
            PhotoFill(name: DFPhoto.move(exercise.id))
                .aspectRatio(4 / 5, contentMode: .fit)
                .clipShape(RoundedRectangle(cornerRadius: DFRadius.hero))
                .padding(.top, 8)
        }
    }
}

/// 시간 + 난이도 + 부위·준비물·표시 칩.
struct FlowChips: View {
    let exercise: Exercise

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 6) {
                InfoChip(text: "\(exercise.durationMinutes)분", strong: true)
                InfoChip(text: exercise.difficulty.label)
                ForEach(exercise.chips, id: \.self) { InfoChip(text: $0) }
            }
        }
    }
}
