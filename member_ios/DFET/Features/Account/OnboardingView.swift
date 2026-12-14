import SwiftUI

/// 회원 #2 기본 정보. 질문 하나씩 넘기고, 넘어갈 때 0.25초 동안 옆으로 민다.
struct OnboardingView: View {
    @State var model: OnboardingModel
    @Environment(SessionModel.self) private var session
    @FocusState private var nameFocused: Bool
    @State private var forward = true

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            header
            ZStack(alignment: .topLeading) {
                stepContent
                    .id(model.step)
                    .transition(.asymmetric(
                        insertion: .move(edge: forward ? .trailing : .leading).combined(with: .opacity),
                        removal: .move(edge: forward ? .leading : .trailing).combined(with: .opacity)
                    ))
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .clipped()
            footer
        }
        .padding(DFSpace.l)
        .background(DFColor.background)
        .onAppear { nameFocused = model.step == .name }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Button {
                    move(forward: false)
                } label: {
                    Image(systemName: "chevron.left").font(.title3.weight(.semibold))
                        .frame(width: 44, height: 44, alignment: .leading)
                }
                .foregroundStyle(DFColor.text)
                .opacity(model.step == .name ? 0 : 1)
                .disabled(model.step == .name)
                .accessibilityLabel("이전")
                Spacer()
                Text("\(model.stepNumber)/\(model.stepCount)")
                    .font(.subheadline.monospacedDigit())
                    .foregroundStyle(DFColor.textSecondary)
            }
            ProgressView(value: Double(model.stepNumber), total: Double(model.stepCount))
                .tint(DFColor.navy)
                .animation(.easeInOut(duration: 0.25), value: model.step)
        }
        .padding(.bottom, 28)
    }

    @ViewBuilder
    private var stepContent: some View {
        switch model.step {
        case .name: nameStep
        case .birthYear: birthYearStep
        case .affiliation: affiliationStep
        case .consent: consentStep
        }
    }

    private var nameStep: some View {
        VStack(alignment: .leading, spacing: 16) {
            title("이름을 알려 주세요", detail: "운동 기록에 이 이름이 보여요.")
            TextField("이름", text: $model.name)
                .textContentType(.name)
                .submitLabel(.next)
                .focused($nameFocused)
                .onSubmit { move(forward: true) }
                .font(.title3)
                .padding(.horizontal, 16)
                .frame(minHeight: 56)
                .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
                .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(nameFocused ? DFColor.navy : DFColor.border))
            Text("\(model.name.trimmingCharacters(in: .whitespacesAndNewlines).count)/\(OnboardingRules.nameMaxLength)")
                .font(.caption.monospacedDigit())
                .foregroundStyle(DFColor.textSecondary)
                .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }

    private var birthYearStep: some View {
        VStack(alignment: .leading, spacing: 16) {
            title("태어난 해를 골라 주세요", detail: "고르지 않아도 돼요.", optional: true)
            Picker("출생 연도", selection: $model.birthYear) {
                Text("고르지 않음").tag(Int?.none)
                ForEach(model.birthYears, id: \.self) { year in
                    Text(verbatim: "\(year)년").tag(Int?.some(year))
                }
            }
            .pickerStyle(.wheel)
            .frame(maxWidth: .infinity)
            .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
        }
    }

    private var affiliationStep: some View {
        VStack(alignment: .leading, spacing: 16) {
            title("소속을 골라 주세요", detail: "고르지 않아도 돼요. 다시 누르면 선택이 풀려요.", optional: true)
            ForEach(Affiliation.allCases) { option in
                let selected = model.affiliation == option
                Button {
                    model.affiliation = selected ? nil : option
                } label: {
                    HStack {
                        Text(option.label).font(.body.weight(.semibold))
                        Spacer()
                        Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                            .foregroundStyle(selected ? DFColor.navy : DFColor.border)
                    }
                    .foregroundStyle(DFColor.text)
                    .padding(.horizontal, 16)
                    .frame(minHeight: 56)
                    .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
                    .overlay(RoundedRectangle(cornerRadius: DFRadius.card)
                        .stroke(selected ? DFColor.navy : DFColor.border, lineWidth: selected ? 1.5 : 1))
                }
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
        }
    }

    private var consentStep: some View {
        VStack(alignment: .leading, spacing: 16) {
            title("약관에 동의해 주세요", detail: "필수 항목에 동의해야 시작할 수 있어요.")
            VStack(spacing: 0) {
                CheckRow(title: "모두 동의해요", bold: true, isOn: model.allAgreed) { model.setAllAgreed(!model.allAgreed) }
                Divider().overlay(DFColor.divider)
                CheckRow(tag: "필수", title: "이용약관 동의", isOn: model.agreedTerms) { model.agreedTerms.toggle() }
                CheckRow(tag: "필수", title: "개인정보 수집·이용 동의", isOn: model.agreedPrivacy) { model.agreedPrivacy.toggle() }
                CheckRow(tag: "선택", title: "운동 알림 받기", detail: "처음에는 꺼져 있어요. 켜면 정한 시간에 알림이 와요.",
                         isOn: model.alarmOptIn) { model.alarmOptIn.toggle() }
            }
            .padding(.horizontal, 16)
            .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
            .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.border))
            Text("혈액·장 검사에 필요한 건강 정보는 지금 받지 않아요. 검사를 신청할 때 따로 동의를 받아요.")
                .font(.footnote)
                .foregroundStyle(DFColor.textSecondary)
        }
    }

    private var footer: some View {
        VStack(spacing: 10) {
            if let message = session.message {
                Text(message).font(.subheadline).foregroundStyle(Color(hex: 0xB42318)).multilineTextAlignment(.center)
            }
            Button {
                if model.isLastStep { finish() } else { move(forward: true) }
            } label: {
                if session.isWorking { ProgressView().tint(.white) } else { Text(model.isLastStep ? "시작하기" : "다음") }
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(!model.canContinue || session.isWorking)
        }
        .padding(.top, 12)
    }

    private func title(_ text: String, detail: String, optional: Bool = false) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                Text(text).font(.title2.bold()).foregroundStyle(DFColor.text)
                if optional { InfoChip(text: "선택") }
            }
            Text(detail).font(.subheadline).foregroundStyle(DFColor.textSecondary)
        }
    }

    private func move(forward: Bool) {
        self.forward = forward
        withAnimation(.easeInOut(duration: 0.25)) {
            if forward { model.next() } else { model.back() }
        }
        nameFocused = model.step == .name
    }

    private func finish() {
        guard let profile = model.profile else { return }
        Task { _ = await session.completeOnboarding(profile) }
    }
}

/// 동의 한 줄. 줄 전체를 누르면 바뀐다.
private struct CheckRow: View {
    var tag: String?
    let title: String
    var detail: String?
    var bold = false
    let isOn: Bool
    let toggle: () -> Void

    var body: some View {
        Button(action: toggle) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: isOn ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(isOn ? DFColor.navy : DFColor.border)
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        if let tag {
                            Text("[\(tag)]").font(.subheadline.weight(.semibold))
                                .foregroundStyle(tag == "필수" ? DFColor.navy : DFColor.textSecondary)
                        }
                        Text(title).font(bold ? .body.weight(.bold) : .subheadline).foregroundStyle(DFColor.text)
                    }
                    if let detail { Text(detail).font(.caption).foregroundStyle(DFColor.textSecondary) }
                }
                Spacer(minLength: 0)
            }
            .padding(.vertical, 14)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

#Preview {
    OnboardingView(model: OnboardingModel(suggestedName: "미리보기 회원"))
        .environment(SessionModel(auth: PreviewAuthService(signedIn: true), profiles: InMemoryProfileStore()))
}
