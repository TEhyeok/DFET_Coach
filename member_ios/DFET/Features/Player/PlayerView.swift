import SwiftUI

/// 회원 #4 운동 플레이어. 와이어프레임 Player·Done 화면을 따른다.
struct PlayerView: View {
    @State var model: PlayerModel
    @Environment(\.dismiss) private var dismiss
    @Environment(AppRouter.self) private var router

    var body: some View {
        VStack(spacing: 0) {
            header
            switch model.phase {
            case .loading:
                ProgressView().frame(maxHeight: .infinity)
            case .notFound:
                Text("이 운동을 찾지 못했어요. 오늘 화면에서 다시 열어 주세요.")
                    .font(.subheadline).foregroundStyle(DFColor.textSecondary)
                    .multilineTextAlignment(.center).padding(DFSpace.l)
                    .frame(maxHeight: .infinity)
            case .ready, .done:
                if let exercise = model.exercise { content(exercise) }
            }
        }
        .background(DFColor.surface)
        .task { await model.load() }
        .sheet(isPresented: .constant(model.phase == .done)) {
            DoneSheet(model: model, onConfirm: { dismiss() }, onRecords: {
                router.selectedTab = .records
                dismiss()
            })
            .presentationDetents([.large])
            .interactiveDismissDisabled()
        }
    }

    private var header: some View {
        HStack {
            Button { dismiss() } label: {
                Image(systemName: "xmark").font(.title3).frame(width: 44, height: 44)
            }
            .accessibilityLabel("닫기")
            Spacer()
            Text(model.headerTitle).font(.subheadline.weight(.semibold))
            Spacer()
            Color.clear.frame(width: 44, height: 44)
        }
        .foregroundStyle(DFColor.text)
        .padding(.horizontal, 8)
    }

    private func content(_ exercise: Exercise) -> some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    ExerciseVideo(url: exercise.videoURL)
                    VStack(alignment: .leading, spacing: 16) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(exercise.title).font(.title2.bold())
                            FlowChips(exercise: exercise)
                        }
                        ExerciseInstructions(exercise: exercise)
                    }
                    .padding(.horizontal, DFSpace.l)
                }
            }
            footer
        }
    }

    private var footer: some View {
        VStack(spacing: 8) {
            if let error = model.saveError {
                Text(error).font(.footnote).foregroundStyle(.red)
            }
            HStack(spacing: 10) {
                Button {
                    Task { if await model.skip() { dismiss() } }
                } label: {
                    Text("건너뛰기").font(.headline)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .foregroundStyle(DFColor.text)
                        .overlay(RoundedRectangle(cornerRadius: DFRadius.button).stroke(Color(hex: 0xA9AFBA)))
                }
                Button {
                    Task { await model.complete() }
                } label: {
                    Text("완료했어요").font(.headline)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .foregroundStyle(.white)
                        .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.button))
                }
            }
            Text("영상을 끝까지 보지 않아도 직접 완료를 누를 수 있어요.")
                .font(.footnote).foregroundStyle(DFColor.textSecondary)
        }
        .padding(.horizontal, DFSpace.l)
        .padding(.top, 12)
        .padding(.bottom, 8)
        .overlay(alignment: .top) { Divider() }
    }
}

/// 완료 화면: 오늘 몇 번째인지, 느낌 고르기, 다음 알림.
struct DoneSheet: View {
    let model: PlayerModel
    let onConfirm: () -> Void
    let onRecords: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            Image(systemName: "checkmark")
                .font(.title2.bold())
                .foregroundStyle(.white)
                .frame(width: 56, height: 56)
                .background(DFColor.navy, in: Circle())
                .padding(.top, 24)
                .accessibilityHidden(true)
            Text(model.doneTitle).font(.title3.bold()).padding(.top, 12)
            Text("오늘 \(model.completedToday)번째 운동이에요. 기록에 저장했어요.")
                .font(.subheadline).foregroundStyle(DFColor.textSecondary).padding(.top, 4)

            VStack(alignment: .leading, spacing: 10) {
                Text("운동은 어땠나요?").font(.headline)
                HStack(spacing: 8) {
                    ForEach(Feeling.allCases, id: \.self) { option in
                        feelingButton(option)
                    }
                }
                Text("남긴 느낌은 기록에 함께 저장돼요. 안 골라도 괜찮아요.")
                    .font(.footnote).foregroundStyle(DFColor.textSecondary)
            }
            .padding(.top, 22)

            if let next = model.nextAlarm {
                HStack(spacing: 12) {
                    Image(systemName: "bell").foregroundStyle(DFColor.navy).accessibilityHidden(true)
                    Text("다음 알림 \(next.slot.label) \(next.time.text) · \(next.exercise.title) \(next.exercise.durationMinutes)분")
                        .font(.subheadline)
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 14).padding(.vertical, 12)
                .background(DFColor.background, in: RoundedRectangle(cornerRadius: 12))
                .padding(.top, 18)
            }

            Button(action: onConfirm) {
                Text("확인").font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 52)
                    .foregroundStyle(.white)
                    .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.button))
            }
            .padding(.top, 18)
            Button("기록 보기", action: onRecords)
                .font(.subheadline)
                .frame(minHeight: 44)
                .foregroundStyle(DFColor.navy)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, DFSpace.l)
    }

    private func feelingButton(_ option: Feeling) -> some View {
        let on = model.feeling == option
        return Button {
            Task { await model.choose(option) }
        } label: {
            Text(option.label).font(.subheadline.weight(.semibold))
                .frame(maxWidth: .infinity, minHeight: 52)
                .foregroundStyle(on ? .white : DFColor.text)
                .background(on ? DFColor.navy : DFColor.surface, in: RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(on ? DFColor.navy : Color(hex: 0xA9AFBA), lineWidth: 1.5))
        }
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}
