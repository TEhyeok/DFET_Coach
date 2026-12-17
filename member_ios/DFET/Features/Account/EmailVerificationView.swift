import SwiftUI

/// 이메일 인증 입력부(이슈 #225). 가입 마지막 단계와 내 정보 > 이메일 인증이 같이 쓴다.
/// 동아대 메일(donga.ac.kr)로 인증하면 학생·교직원으로, 다른 메일이면 일반으로 남는다.
struct EmailVerificationForm: View {
    @Bindable var model: EmailVerificationModel
    @FocusState private var focused: Field?

    private enum Field { case email, code }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            if let verified = model.verified {
                VerifiedCard(verification: verified)
            }
            switch model.stage {
            case .email: emailInput
            case .code: codeInput
            }
            if let message = model.message {
                Text(message).font(.subheadline).foregroundStyle(Color(hex: 0xB42318))
            }
        }
        .animation(.easeInOut(duration: 0.2), value: model.stage)
    }

    private var emailInput: some View {
        VStack(alignment: .leading, spacing: 10) {
            TextField(model.verified == nil ? "이메일 주소" : "다른 이메일 주소", text: $model.email)
                .textContentType(.emailAddress)
                .keyboardType(.emailAddress)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.send)
                .focused($focused, equals: .email)
                .onSubmit { send() }
                .modifier(InputBox(active: focused == .email))
            Button { send() } label: {
                if model.isWorking { ProgressView().tint(.white) } else { Text("인증번호 받기") }
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(!model.canSend)
        }
    }

    private var codeInput: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("\(model.sentTo ?? "")로 6자리 인증번호를 보냈어요. 10분 안에 넣어 주세요. 메일이 안 보이면 스팸함도 확인해 주세요.")
                .font(.subheadline)
                .foregroundStyle(DFColor.textSecondary)
            TextField("인증번호 6자리", text: $model.code)
                .textContentType(.oneTimeCode)
                .keyboardType(.numberPad)
                .font(.title3.monospacedDigit())
                .focused($focused, equals: .code)
                .modifier(InputBox(active: focused == .code))
            Button { Task { await model.confirm() } } label: {
                if model.isWorking { ProgressView().tint(.white) } else { Text("확인") }
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(!model.canConfirm)
            HStack {
                Button("주소 바꾸기") { model.changeEmail(); focused = .email }
                Spacer()
                Button("다시 보내기") { send() }.disabled(model.isWorking)
            }
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(DFColor.navy)
            .frame(minHeight: 44)
        }
        .onAppear { focused = .code }
    }

    /// 번호 화면의 '다시 보내기'도 같은 주소(`email`은 보낸 뒤에도 남아 있다)로 보낸다.
    private func send() {
        Task { await model.send() }
    }
}

/// 인증한 주소와 소속.
private struct VerifiedCard: View {
    let verification: EmailVerification

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "checkmark.seal.fill")
                .font(.title2)
                .foregroundStyle(DFColor.navy)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(verification.status).font(.body.weight(.bold)).foregroundStyle(DFColor.text)
                Text(verification.email).font(.subheadline).foregroundStyle(DFColor.textSecondary)
            }
            Spacer(minLength: 0)
        }
        .padding(16)
        .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.navy))
        .accessibilityElement(children: .combine)
    }
}

private struct InputBox: ViewModifier {
    let active: Bool

    func body(content: Content) -> some View {
        content
            .padding(.horizontal, 16)
            .frame(minHeight: 56)
            .background(DFColor.surface, in: RoundedRectangle(cornerRadius: DFRadius.card))
            .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(active ? DFColor.navy : DFColor.border))
    }
}

/// 내 정보 > 이메일 인증.
struct EmailVerificationScreen: View {
    @State var model: EmailVerificationModel

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                Text(EmailVerificationCopy.detail)
                    .font(.subheadline)
                    .foregroundStyle(DFColor.textSecondary)
                EmailVerificationForm(model: model)
            }
            .padding(20)
        }
        .background(Color.white)
        .navigationTitle("이메일 인증")
        .navigationBarTitleDisplayMode(.inline)
        .task { await model.loadCurrent() }
    }
}

enum EmailVerificationCopy {
    static let detail = "동아대학교 메일(donga.ac.kr)로 인증하면 학생·교직원 인증이 돼요. 학번 메일은 학생, 그 밖의 동아대 메일은 교직원이에요. 다른 메일로도 인증할 수 있어요."
}
