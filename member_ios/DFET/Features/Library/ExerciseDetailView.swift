import SwiftUI

/// 회원 #6 운동 상세: 짧은 영상, 동작 설명, 난이도, 주의사항.
struct ExerciseDetailView: View {
    let exercise: Exercise
    let onStart: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    ExerciseVideo(url: exercise.videoURL)
                    VStack(alignment: .leading, spacing: 16) {
                        header
                        ExerciseInstructions(exercise: exercise)
                    }
                    .padding(.horizontal, DFSpace.l)
                }
            }
            Button(action: onStart) {
                Text("이 운동 하기").font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 52)
                    .foregroundStyle(.white)
                    .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.button))
            }
            .padding(DFSpace.l)
        }
        .navigationTitle(exercise.title)
        .navigationBarTitleDisplayMode(.inline)
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(exercise.title).font(.title2.bold())
            Text("\(exercise.durationMinutes)분").font(.subheadline).foregroundStyle(DFColor.textSecondary)
            FlowChips(exercise: exercise)
        }
    }
}

/// 난이도 + 부위·준비물·표시 칩.
struct FlowChips: View {
    let exercise: Exercise

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 6) {
                InfoChip(text: "\(exercise.difficulty.label) 단계", strong: true)
                ForEach(exercise.chips, id: \.self) { InfoChip(text: $0) }
            }
        }
    }
}
